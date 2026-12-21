package zvezdo4et.cometbrowser.controller;

import zvezdo4et.cometbrowser.model.BrowserProfile;
import zvezdo4et.cometbrowser.native_.NativeResizeHook;
import zvezdo4et.cometbrowser.native_.WebView2Thread;
import zvezdo4et.cometbrowser.service.*;
import zvezdo4et.cometbrowser.util.SparkleGlassPane;
import zvezdo4et.cometbrowser.util.Theme;
import zvezdo4et.cometbrowser.util.UiDialogs;
import zvezdo4et.cometbrowser.util.CometIcon;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.*;
import java.io.File;
import java.util.List;
import java.util.logging.Logger;

public class MainWindow extends JFrame {

    private static final Logger LOG = Logger.getLogger(MainWindow.class.getName());

    private JLabel statusLabel;
    private JPanel bottomPanel;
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
    private SparkleGlassPane sparkleGlassPane;
    private DownloadsPanel downloadsPanel;
    private long downloadsClosedAt = 0;

    private static final int RESIZE_MARGIN = 6;
    private JPanel frameRoot;
    private NativeResizeHook nativeResizeHook;

    public MainWindow() {
        this(null);
    }

    public MainWindow(String startupTarget) {
        super("CometBrowser");
        setIconImages(CometIcon.images());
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

        getContentPane().setBackground(Theme.colors().VOID);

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
                () -> { },                                              // onResizeStart: ничего не прячем
                () -> tabStripController.resumeForegroundAfterResize(), // onResizeEnd
                () -> SettingsManager.getInstance().saveWindowBounds(getBounds(), false));
        // windowResizeSupport.install() НЕ вызываем: ресайзом занимается NativeResizeHook (§3.4),
        // computeResizeEdge по-прежнему нужен TitleBarPanel (запрет drag окна от краёв)

        DownloadManager.getInstance().addStartListener(entry ->
                SwingUtilities.invokeLater(() -> openDownloadsPanel(true)));
        DownloadManager.getInstance().addListener(() ->
                SwingUtilities.invokeLater(() -> titleBarPanel.getDownloadsButton().repaint()));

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

        // Нативный ресайз (§3.4): окно должно быть показано, чтобы HWND существовал
        SwingUtilities.invokeLater(() ->
                nativeResizeHook = NativeResizeHook.install(this, RESIZE_MARGIN, () -> isMaximized));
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
                openDownloadsPanel(false);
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
        statusLabel.setForeground(Theme.colors().DIM);
        statusLabel.setBorder(new EmptyBorder(2, 12, 2, 12));
        statusLabel.setOpaque(true);
        statusLabel.setBackground(Theme.colors().VOID);

        statusClearTimer = new Timer(3000, e -> {
            statusLabel.setText(" ");
            setStatusBarVisible(false);
        });
        statusClearTimer.setRepeats(false);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setOpaque(false);
        bottom.add(statusLabel, BorderLayout.WEST);
        bottomPanel = bottom;
        bottom.setVisible(false);   // пустая полоса статуса не занимает место внизу окна

        frameRoot = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                g.setColor(Theme.colors().VOID);
                g.fillRect(0, 0, getWidth(), getHeight());
                if (!isMaximized) {                       // тонкая обводка окна
                    g.setColor(Theme.colors().BORDER);
                    g.drawRect(0, 0, getWidth() - 1, getHeight() - 1);
                }
            }
        };
        applyFrameBorder();
        frameRoot.add(titleBarPanel.getView(), BorderLayout.NORTH);
        frameRoot.add(tabStripController.getView(), BorderLayout.CENTER);
        frameRoot.add(bottom, BorderLayout.SOUTH);
        setContentPane(frameRoot);

        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(event -> {
            if (event.getID() == KeyEvent.KEY_PRESSED
                    && event.getKeyCode() == KeyEvent.VK_SPACE) {
                Component owner = KeyboardFocusManager
                        .getCurrentKeyboardFocusManager().getFocusOwner();
                if (!(owner instanceof javax.swing.text.JTextComponent)
                        && !(owner instanceof AbstractButton)
                        && !(owner instanceof Canvas)) {
                    event.consume();
                    return true;
                }
            }
            return false;
        });
    }

    private void applyFrameBorder() {
        int m = isMaximized ? 0 : RESIZE_MARGIN;
        frameRoot.setBorder(new EmptyBorder(m, m, m, m));
        frameRoot.revalidate();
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

        setBounds(x, y, w, h);
        isMaximized = true;
        applyFrameBorder();
        titleBarPanel.setMaximized(true);
        SettingsManager.getInstance().saveWindowBounds(normalBounds, true);
        tabStripController.resumeForegroundAfterResize();
        LOG.info("[MainWindow] Maximized to " + x + "," + y + " " + w + "x" + h);
    }

    private void restoreFromMaximize() {
        if (normalBounds != null) setBounds(normalBounds);
        isMaximized = false;
        applyFrameBorder();
        titleBarPanel.setMaximized(false);
        SettingsManager.getInstance().saveWindowBounds(getBounds(), false);
        tabStripController.resumeForegroundAfterResize();
    }

    private void openDownloadsPanel(boolean peek) {
        if (downloadsPanel != null && downloadsPanel.isDisplayable()) {
            if (!peek) downloadsPanel.dispose();           // клик по кнопке — закрыть (toggle)
            return;
        }
        // клик по кнопке закрыл панель через потерю фокуса за миг до этого — не открывать её снова
        if (!peek && System.nanoTime() - downloadsClosedAt < 250_000_000L) return;

        downloadsPanel = new DownloadsPanel(this, titleBarPanel.getDownloadsButton());
        downloadsPanel.addWindowListener(new WindowAdapter() {
            @Override public void windowClosed(WindowEvent e) {
                downloadsClosedAt = System.nanoTime();
                downloadsPanel = null;
            }
        });
        downloadsPanel.setVisible(true);
        if (peek) downloadsPanel.peek(5000);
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
        setStatus("Орбита переименована в «" + profile.getName() + "».");
    }

    private void onProfileDeleteRequested(BrowserProfile profile) {
        List<BrowserProfile> all = ProfileManager.getInstance().getAllProfiles();
        if (all.size() <= 1) {
            setStatus("Нельзя удалить последнюю орбиту.");
            return;
        }

        if (!all.contains(profile)) return;
        long tabCount = SessionPersistenceService.getInstance().getActiveSessions().stream()
                .filter(s -> profile.getId().equals(s.getProfileId())).count();
        if (!UiDialogs.confirmOrbitDeletion(this, profile.getName(), tabCount)) return;

        // A modal dialog runs a nested event loop. Verify the target again before closing any tabs.
        ProfileManager manager = ProfileManager.getInstance();
        if (manager.getProfile(profile.getId()) != profile || manager.getAllProfiles().size() <= 1) return;
        boolean deletingCurrent = profile.getId().equals(selectedProfileId);
        tabStripController.removeProfileTabs(profile.getId());
        WebViewEnvironmentManager.getInstance().destroyEnvironment(profile.getId());

        try {
            WebView2Thread.getInstance().submit(() -> null);
        } catch (Exception ignored) {
        }

        ProfileManager.getInstance().deleteProfile(profile.getId());

        List<BrowserProfile> remaining = ProfileManager.getInstance().getAllProfiles();
        if (deletingCurrent) {
            int index = Math.min(all.indexOf(profile), remaining.size() - 1);
            selectedProfileId = remaining.get(index).getId();
        }
        profileBarController.rebuild();
        profileBarController.setSelectedProfileId(selectedProfileId);
        if (deletingCurrent) onProfileSelected(selectedProfileId);
        setStatus("Орбита «" + profile.getName() + "» удалена.");
        LOG.info("[MainWindow] Deleted profile=" + profile.getId());
    }

    private void saveLastActive(String profileId, String sessionId) {
        if (profileId == null) return;
        SettingsManager.getInstance().saveLastActive(profileId, sessionId);
    }

    private void setStatus(String text) {
        statusLabel.setText(text);
        setStatusBarVisible(true);
        statusClearTimer.restart();
    }

    private void setStatusBarVisible(boolean visible) {
        if (bottomPanel == null || bottomPanel.isVisible() == visible) return;
        bottomPanel.setVisible(visible);
        if (frameRoot != null) frameRoot.revalidate();
    }

    private void onExit() {
        setVisible(false);   // окно исчезает сразу, ожидание WebView2 уже без видимого окна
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

        awaitWebViewShutdown(8000);

        SessionPersistenceService.getInstance().saveAll();
        ProfileManager.getInstance().saveAll();
        SettingsManager.getInstance().save();

        zvezdo4et.cometbrowser.util.AppLogger.shutdown();
        dispose();
        System.exit(0);
    }

    /**
     * Ждёт, пока процессы msedgewebview2.exe наших профилей завершатся.
     * Release окружения возвращает управление сразу, а запись куки на диск
     * происходит в процессе WebView2 уже после — без ожидания System.exit(0)
     * убивал JVM раньше, и сессии на сайтах терялись.
     */
    private void awaitWebViewShutdown(long timeoutMs) {
        List<String> folders = ProfileManager.getInstance().getAllProfiles().stream()
                .map(p -> (p.getDataDir() + File.separator + "webview2").toLowerCase())
                .toList();
        if (folders.isEmpty()) return;
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            boolean alive = ProcessHandle.allProcesses().anyMatch(ph ->
                    ph.info().command().map(c -> c.toLowerCase().endsWith("msedgewebview2.exe")).orElse(false)
                            && ph.info().commandLine()
                            .map(cl -> {
                                String l = cl.toLowerCase();
                                return folders.stream().anyMatch(l::contains);
                            })
                            .orElse(false));
            if (!alive) return;
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
        LOG.warning("[MainWindow] WebView2 processes still alive after " + timeoutMs
                + "ms, exiting anyway");
    }
}