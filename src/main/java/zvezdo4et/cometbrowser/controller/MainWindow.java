package zvezdo4et.cometbrowser.controller;

import zvezdo4et.cometbrowser.model.BrowserProfile;
import zvezdo4et.cometbrowser.native_.WebView2Thread;
import zvezdo4et.cometbrowser.service.*;
import zvezdo4et.cometbrowser.util.SparkleGlassPane;
import zvezdo4et.cometbrowser.util.Theme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.*;
import java.util.List;
import java.util.logging.Logger;

public class MainWindow extends JFrame {

    private static final Logger LOG = Logger.getLogger(MainWindow.class.getName());

    private JLabel statusLabel;
    private Timer statusClearTimer;

    private String selectedProfileId;
    private String pendingStartupTarget;

    private Rectangle normalBounds;
    private boolean isMaximized = false;
    private Point dragOffset;

    private TitleBarPanel titleBarPanel;
    private ProfileBarController profileBarController;
    private TabStripController tabStripController;
    private WindowResizeSupport windowResizeSupport;
    private DownloadToastNotifier downloadToastNotifier;
    private SparkleGlassPane sparkleGlassPane;
    private DownloadsPanel downloadsPanel;

    public MainWindow() {
        this(null);
    }

    public MainWindow(String startupTarget) {
        super("CometBrowser");
        this.pendingStartupTarget = startupTarget;
        setUndecorated(true);
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);

        Rectangle savedBounds = SettingsManager.getInstance().getWindowBounds();
        if (savedBounds != null) {
            setBounds(savedBounds);
        } else {
            setSize(1280, 800);
            setLocationRelativeTo(null);
        }
        setMinimumSize(new Dimension(600, 450));

        getContentPane().setBackground(Theme.VOID);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                onExit();
            }
        });

        sparkleGlassPane = new SparkleGlassPane();
        sparkleGlassPane.setOpaque(false);

        buildUI();

        setGlassPane(sparkleGlassPane);
        sparkleGlassPane.setVisible(true);

        windowResizeSupport = new WindowResizeSupport(this, () -> isMaximized,
                () -> tabStripController.suspendForegroundForResize(),
                () -> tabStripController.resumeForegroundAfterResize(),
                () -> SettingsManager.getInstance().saveWindowBounds(getBounds(), false));
        windowResizeSupport.install();

        downloadToastNotifier = new DownloadToastNotifier(this, this::openDownloadsPanel);
        DownloadManager.getInstance().addStartListener(entry ->
                SwingUtilities.invokeLater(() ->
                        downloadToastNotifier.show(entry, titleBarPanel.getDownloadsButton())));

        profileBarController.rebuild();

        String lastProfile = SettingsManager.getInstance().getLastProfileId();
        List<BrowserProfile> profiles = ProfileManager.getInstance().getAllProfiles();
        boolean found = false;
        if (lastProfile != null) {
            for (BrowserProfile p : profiles) {
                if (p.getId().equals(lastProfile)) {
                    selectedProfileId = p.getId();
                    found = true;
                    break;
                }
            }
        }
        if (!found && !profiles.isEmpty()) selectedProfileId = profiles.get(0).getId();

        profileBarController.setSelectedProfileId(selectedProfileId);
        tabStripController.switchToProfile(selectedProfileId);

        if (SettingsManager.getInstance().isWindowMaximized()) {
            SwingUtilities.invokeLater(this::maximizeToScreenBounds);
        }

        if (pendingStartupTarget != null && !pendingStartupTarget.isBlank()) {
            SwingUtilities.invokeLater(this::openPendingStartupTarget);
        }
    }

    private void openPendingStartupTarget() {
        String target = pendingStartupTarget;
        pendingStartupTarget = null;
        if (target == null || target.isBlank()) return;
        tabStripController.openStartupTarget(selectedProfileId, target);
        LOG.info("[MainWindow] Opened startup target: " + target);
    }

    private void buildUI() {
        setLayout(new BorderLayout());

        tabStripController = new TabStripController(sparkleGlassPane, this::saveLastActive);

        profileBarController = new ProfileBarController(this,
                this::onProfileSelected,
                this::onProfileCreated,
                this::onProfileDeleteRequested,
                this::onProfileRenamed);

        titleBarPanel = new TitleBarPanel(profileBarController.getView(), new TitleBarPanel.Callbacks() {
            @Override
            public void onSettings() {
                SettingsDialog dlg = new SettingsDialog(MainWindow.this);
                dlg.setVisible(true);
            }

            @Override
            public void onDownloads(JButton anchorButton) {
                openDownloadsPanel();
            }

            @Override
            public void onMinimize() {
                setExtendedState(JFrame.ICONIFIED);
            }

            @Override
            public void onToggleMaximize() {
                toggleMaximize();
            }

            @Override
            public void onClose() {
                onExit();
            }

            @Override
            public void onDragStart(Point pointInTitleBar) {
                dragOffset = pointInTitleBar;
            }

            @Override
            public void onDragMove(MouseEvent e) {
                if (dragOffset == null) return;
                if (isMaximized) restoreFromMaximize();
                Point loc = getLocation();
                setLocation(loc.x + e.getX() - dragOffset.x, loc.y + e.getY() - dragOffset.y);
            }

            @Override
            public int resizeEdgeAt(Point pointInTitleBar) {
                if (windowResizeSupport == null) return 0;
                Point framePoint = SwingUtilities.convertPoint(titleBarPanel.getView(), pointInTitleBar, MainWindow.this);
                return windowResizeSupport.computeResizeEdge(framePoint);
            }
        });

        statusLabel = new JLabel(" ");
        statusLabel.setFont(Theme.FONT_SMALL);
        statusLabel.setForeground(Theme.DIM);
        statusLabel.setBorder(new EmptyBorder(2, 12, 2, 12));
        statusLabel.setOpaque(true);
        statusLabel.setBackground(Theme.VOID);

        statusClearTimer = new Timer(3000, e -> statusLabel.setText(" "));
        statusClearTimer.setRepeats(false);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setOpaque(false);
        bottom.add(statusLabel, BorderLayout.WEST);

        add(titleBarPanel.getView(), BorderLayout.NORTH);
        add(tabStripController.getView(), BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);

        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(event -> {
            if (event.getID() == KeyEvent.KEY_PRESSED
                    && event.getKeyCode() == KeyEvent.VK_SPACE) {
                Component owner = KeyboardFocusManager
                        .getCurrentKeyboardFocusManager().getFocusOwner();
                if (!(owner instanceof javax.swing.text.JTextComponent)
                        && !(owner instanceof Canvas)) {
                    event.consume();
                    return true;
                }
            }
            return false;
        });
    }

    private void toggleMaximize() {
        if (isMaximized) restoreFromMaximize();
        else maximizeToScreenBounds();
    }

    private void maximizeToScreenBounds() {
        normalBounds = getBounds();
        GraphicsConfiguration gc = getGraphicsConfiguration();
        if (gc == null)
            gc = GraphicsEnvironment.getLocalGraphicsEnvironment()
                    .getDefaultScreenDevice().getDefaultConfiguration();

        Rectangle screenBounds = gc.getBounds();
        Insets screenInsets = Toolkit.getDefaultToolkit().getScreenInsets(gc);

        int x = screenBounds.x + screenInsets.left;
        int y = screenBounds.y + screenInsets.top;
        int w = screenBounds.width - screenInsets.left - screenInsets.right;
        int h = screenBounds.height - screenInsets.top - screenInsets.bottom;

        tabStripController.suspendForegroundForResize();
        setBounds(x, y, w, h);
        isMaximized = true;
        titleBarPanel.setMaximized(true);
        SettingsManager.getInstance().saveWindowBounds(normalBounds, true);
        tabStripController.resumeForegroundAfterResize();
        LOG.info("[MainWindow] Maximized to " + x + "," + y + " " + w + "x" + h);
    }

    private void restoreFromMaximize() {
        tabStripController.suspendForegroundForResize();
        if (normalBounds != null) setBounds(normalBounds);
        isMaximized = false;
        titleBarPanel.setMaximized(false);
        SettingsManager.getInstance().saveWindowBounds(getBounds(), false);
        tabStripController.resumeForegroundAfterResize();
    }

    private void openDownloadsPanel() {
        if (downloadsPanel != null && downloadsPanel.isDisplayable()) {
            downloadsPanel.dispose();
            return;
        }
        downloadsPanel = new DownloadsPanel(this, titleBarPanel.getDownloadsButton());
        downloadsPanel.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                downloadsPanel = null;
            }
        });
        downloadsPanel.setVisible(true);
    }

    private void onProfileSelected(String profileId) {
        selectedProfileId = profileId;
        tabStripController.switchToProfile(profileId);
        saveLastActive(profileId, tabStripController.getSelectedSessionId(profileId));
    }

    private void onProfileCreated(BrowserProfile profile) {
        selectedProfileId = profile.getId();
        tabStripController.switchToProfile(selectedProfileId);
        LOG.info("[MainWindow] Created profile=" + profile.getId() + " name=" + profile.getName());
    }

    private void onProfileRenamed(BrowserProfile profile) {
        setStatus("Планета переименована в «" + profile.getName() + "».");
    }

    private void onProfileDeleteRequested(BrowserProfile profile) {
        List<BrowserProfile> all = ProfileManager.getInstance().getAllProfiles();
        if (all.size() <= 1) {
            setStatus("Нельзя удалить последнюю планету.");
            return;
        }

        tabStripController.removeProfileTabs(profile.getId());
        WebViewEnvironmentManager.getInstance().destroyEnvironment(profile.getId());

        try {
            WebView2Thread.getInstance().submit(() -> null);
        } catch (Exception ignored) {
        }

        ProfileManager.getInstance().deleteProfile(profile.getId());

        List<BrowserProfile> remaining = ProfileManager.getInstance().getAllProfiles();
        selectedProfileId = remaining.get(0).getId();
        profileBarController.rebuild();
        profileBarController.setSelectedProfileId(selectedProfileId);
        tabStripController.switchToProfile(selectedProfileId);
        setStatus("Планета «" + profile.getName() + "» удалена.");
        LOG.info("[MainWindow] Deleted profile=" + profile.getId());
    }

    private void saveLastActive(String profileId, String sessionId) {
        if (profileId == null) return;
        SettingsManager.getInstance().saveLastActive(profileId, sessionId);
    }

    private void setStatus(String text) {
        statusLabel.setText(text);
        statusClearTimer.restart();
    }

    private void onExit() {
        LOG.info("[MainWindow] Exiting...");

        windowResizeSupport.uninstall();

        SettingsManager.getInstance().saveWindowBounds(
                isMaximized ? normalBounds : getBounds(), isMaximized);
        saveLastActive(selectedProfileId, tabStripController.getSelectedSessionId(selectedProfileId));

        tabStripController.saveAllTabOrders();
        tabStripController.disposeAll();

        WebViewEnvironmentManager.getInstance().destroyAll();

        try {
            WebView2Thread.getInstance().submit(() -> null);
        } catch (Exception ignored) {
        }

        SessionPersistenceService.getInstance().saveAll();
        ProfileManager.getInstance().saveAll();
        SettingsManager.getInstance().save();

        zvezdo4et.cometbrowser.util.AppLogger.shutdown();
        dispose();
        System.exit(0);
    }
}