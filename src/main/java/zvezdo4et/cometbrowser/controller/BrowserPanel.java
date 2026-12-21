package zvezdo4et.cometbrowser.controller;

import com.sun.jna.Pointer;
import zvezdo4et.cometbrowser.model.BrowserProfile;
import zvezdo4et.cometbrowser.model.TabSession;
import zvezdo4et.cometbrowser.service.*;
import zvezdo4et.cometbrowser.util.Icons;
import zvezdo4et.cometbrowser.util.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.RoundRectangle2D;
import java.io.File;
import java.util.function.Consumer;
import java.util.logging.Logger;

public class BrowserPanel extends JPanel {

    private static final Logger LOG = Logger.getLogger(BrowserPanel.class.getName());

    public static final String HOME_URL = "comet://home";

    private static final String ICON_BACK = "\u2190";
    private static final String ICON_FORWARD = "\u2192";
    private static final String ICON_RELOAD = "\u21BB";
    private static final String ICON_STOP = "\u2715";
    private static final String ICON_HOME = "\u2302";

    private static final Font NAV_FONT  = Theme.FONT_ICON.deriveFont(17f);
    private static final Font STAR_FONT = Theme.FONT_ICON.deriveFont(21f);

    private static final String CARD_BLANK = "blank";
    private static final String CARD_HOME  = "home";
    private static final String CARD_WEB   = "web";

    private final CardLayout cards = new CardLayout();

    private final TabSession session;
    private final BrowserProfile profile;

    private Consumer<String> onOpenNewTab;

    private WebView2Panel webView;

    private JTextField addressBar;
    private JButton backBtn;
    private JButton forwardBtn;
    private JButton reloadBtn;
    private JButton starBtn;
    private JProgressBar progressBar;

    private JPanel contentArea;
    private HomePanel homePanel;

    private String title = "Новая вкладка";
    private Consumer<String> onTitleChange;
    private boolean disposed = false;

    private boolean webViewInitScheduled = false;
    private boolean webViewCreationPending = false;
    private String pendingInitialUrl;
    private boolean backgrounded = false;

    public BrowserPanel(TabSession session, BrowserProfile profile) {
        this.session = session;
        this.profile = profile;
        setLayout(new BorderLayout());
        setBackground(Theme.colors().VOID);
        buildToolbar();

        contentArea = new JPanel(cards);
        contentArea.setOpaque(true);
        contentArea.setBackground(Theme.colors().VOID);

        // Пустая карточка нужна, чтобы при старте с сайтом не мигала главная
        JPanel blank = new JPanel();
        blank.setBackground(Theme.colors().VOID);
        contentArea.add(blank, CARD_BLANK);

        // HomePanel создаём СРАЗУ и один раз — она не может "не загрузиться"
        try {
            homePanel = new HomePanel(this::navigateTo);
        } catch (Throwable t) {
            LOG.severe("[BrowserPanel] HomePanel failed: " + t);
            JLabel fail = new JLabel("Не удалось загрузить главную. Введите адрес сверху.", SwingConstants.CENTER);
            fail.setForeground(Theme.colors().DIM);
            JPanel fallback = new JPanel(new BorderLayout());
            fallback.setBackground(Theme.colors().VOID);
            fallback.add(fail);
            contentArea.add(fallback, CARD_HOME);
        }
        if (homePanel != null) {
            contentArea.add(homePanel, CARD_HOME);
        }

        add(contentArea, BorderLayout.CENTER);

        String startUrl = session.getUrl();
        if (startUrl == null || startUrl.isBlank() || startUrl.equals(HOME_URL)) {
            showHome();
        } else {
            cards.show(contentArea, CARD_BLANK);
            updateStarState();
        }
        LOG.fine("[BrowserPanel] Created session=" + session.getId() + " profile=" + profile.getId());
    }

    public void setOnOpenNewTab(Consumer<String> cb) {
        this.onOpenNewTab = cb;
    }

    @Override
    public void addNotify() {
        super.addNotify();
        if (!webViewInitScheduled && webView == null) {
            String startUrl = session.getUrl();
            if (startUrl != null && !startUrl.isBlank() && !startUrl.equals(HOME_URL)) {
                webViewInitScheduled = true;
                SwingUtilities.invokeLater(() -> initWebView(startUrl));
            }
        }
    }

    private void buildToolbar() {
        JPanel toolbar = new JPanel(new BorderLayout(6, 0)) {
            @Override
            protected void paintComponent(Graphics g) {
                g.setColor(Theme.colors().NEBULA);
                g.fillRect(0, 0, getWidth(), getHeight());
                g.setColor(Theme.colors().BORDER);
                g.fillRect(0, getHeight() - 1, getWidth(), 1);
            }
        };
        toolbar.setOpaque(false);
        toolbar.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
        toolbar.setPreferredSize(new Dimension(0, 44));

        backBtn = makeNavBtn(ICON_BACK, "Назад", -1);
        forwardBtn = makeNavBtn(ICON_FORWARD, "Вперёд", 1);
        reloadBtn = makeNavBtn(ICON_RELOAD, "Обновить", 0);
        JButton homeBtn = makeNavBtn(ICON_HOME, "Домой", 0);

        backBtn.setEnabled(false);
        forwardBtn.setEnabled(false);

        backBtn.addActionListener(e -> {
            if (webView != null) webView.goBack();
        });
        forwardBtn.addActionListener(e -> {
            if (webView != null) webView.goForward();
        });
        reloadBtn.addActionListener(e -> {
            if (Boolean.TRUE.equals(reloadBtn.getClientProperty("stopping"))) {
                if (webView != null) webView.stop();
            } else {
                if (webView != null) webView.reload();
            }
        });
        homeBtn.addActionListener(e -> goHome());

        addressBar = new JTextField() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(hasFocus() ? Theme.colors().NEBULA : Theme.colors().CRATER);
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 8, 8));
                g2.setColor(hasFocus() ? Theme.colors().COMET : Theme.colors().BORDER);
                g2.draw(new RoundRectangle2D.Float(0, 0, getWidth() - 1, getHeight() - 1, 8, 8));
                if (getText().isEmpty() && !hasFocus()) {
                    g2.setFont(Theme.FONT_REGULAR);
                    g2.setColor(Theme.colors().DIM);
                    FontMetrics fm = g2.getFontMetrics();
                    g2.drawString("Поиск или адрес сайта", 12,
                            (getHeight() + fm.getAscent() - fm.getDescent()) / 2);
                }
                g2.dispose();
                super.paintComponent(g);
            }

            @Override
            public Cursor getCursor() {
                return Cursor.getPredefinedCursor(Cursor.TEXT_CURSOR);
            }
        };
        addressBar.setOpaque(false);
        addressBar.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 42));
        addressBar.setFont(Theme.FONT_REGULAR);
        addressBar.setForeground(Theme.colors().STARDUST);
        addressBar.setCaretColor(Theme.colors().STARDUST);
        addressBar.setCursor(Cursor.getPredefinedCursor(Cursor.TEXT_CURSOR));
        addressBar.setPreferredSize(new Dimension(0, 32));

        String displayUrl = session.getUrl();
        addressBar.setText(HOME_URL.equals(displayUrl) ? "" : (displayUrl != null ? displayUrl : ""));

        addressBar.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) {
                    navigateTo(addressBar.getText().trim());
                }
            }
        });

        addressBar.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (webView != null) {
                    webView.lowerNativeFocusSync();
                }
                addressBar.requestFocusInWindow();
                SwingUtilities.invokeLater(() -> {
                    addressBar.getCaret().setVisible(true);
                    addressBar.getCaret().setSelectionVisible(true);
                    addressBar.repaint();
                });
            }
        });

        addressBar.addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                SwingUtilities.invokeLater(() -> {
                    addressBar.selectAll();
                    addressBar.getCaret().setVisible(true);
                    addressBar.getCaret().setBlinkRate(500);
                });
                addressBar.repaint();
            }

            @Override
            public void focusLost(FocusEvent e) {
                addressBar.setSelectionStart(0);
                addressBar.setSelectionEnd(0);
                addressBar.repaint();
            }
        });

        JPanel navBtns = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        navBtns.setOpaque(false);
        navBtns.add(backBtn);
        navBtns.add(forwardBtn);
        navBtns.add(reloadBtn);
        navBtns.add(homeBtn);

        JLayeredPane addressLayer = new JLayeredPane() {
            @Override public void doLayout() {
                int w = getWidth(), h = getHeight();
                addressBar.setBounds(0, 0, w, h);
                starBtn.setBounds(w - 34, (h - 30) / 2, 30, 30);
            }
        };
        addressLayer.setOpaque(false);
        addressLayer.setPreferredSize(new Dimension(0, 34));

        starBtn = new JButton("\u2606") {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                boolean filled = Boolean.TRUE.equals(getClientProperty("bookmarked"));
                Color c = filled
                        ? new Color(0xFB, 0xBF, 0x24)
                        : (getModel().isRollover() ? Theme.colors().STARDUST : Theme.colors().DIM);
                g2.setColor(c);
                g2.setFont(STAR_FONT);
                String txt = filled ? "\u2605" : "\u2606";
                FontMetrics fm = g2.getFontMetrics();
                java.awt.geom.Rectangle2D b = fm.getStringBounds(txt, g2);
                float tx = (float) ((getWidth() - b.getWidth()) / 2.0);
                float ty = (float) ((getHeight() - b.getHeight()) / 2.0 - b.getY());
                g2.drawString(txt, tx, ty);
                g2.dispose();
            }
        };
        starBtn.setBorderPainted(false);
        starBtn.setContentAreaFilled(false);
        starBtn.setFocusPainted(false);
        starBtn.setOpaque(false);
        starBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        starBtn.setToolTipText("Добавить в закладки");
        starBtn.addActionListener(e -> toggleBookmark());

        addressLayer.add(addressBar, JLayeredPane.DEFAULT_LAYER);
        addressLayer.add(starBtn, JLayeredPane.PALETTE_LAYER);

        toolbar.add(navBtns, BorderLayout.WEST);
        toolbar.add(addressLayer, BorderLayout.CENTER);

        progressBar = new JProgressBar() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setColor(Theme.colors().VOID);
                g2.fillRect(0, 0, getWidth(), getHeight());
                if (isIndeterminate() || getValue() > 0) {
                    g2.setColor(Theme.colors().COMET);
                    int w = isIndeterminate() ? getWidth() / 3
                            : (int) (getWidth() * getValue() / 100.0);
                    g2.fillRect(0, 0, w, getHeight());
                }
                g2.dispose();
            }
        };
        progressBar.setPreferredSize(new Dimension(0, 2));
        progressBar.setBorderPainted(false);
        progressBar.setVisible(false);

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(toolbar, BorderLayout.CENTER);
        top.add(progressBar, BorderLayout.SOUTH);

        add(top, BorderLayout.NORTH);

        removeSpaceBindings(toolbar);
        removeSpaceBindings(navBtns);
        removeSpaceBindings(backBtn);
        removeSpaceBindings(forwardBtn);
        removeSpaceBindings(reloadBtn);
        removeSpaceBindings(homeBtn);

        updateStarState();
    }

    private static void removeSpaceBindings(JComponent c) {
        Action noop = new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
            }
        };
        c.getActionMap().put("comet.noop", noop);
        KeyStroke[] blocked = {
                KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0),
                KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0, true),
                KeyStroke.getKeyStroke(KeyEvent.VK_UP, 0),
                KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0),
                KeyStroke.getKeyStroke(KeyEvent.VK_LEFT, 0),
                KeyStroke.getKeyStroke(KeyEvent.VK_RIGHT, 0)
        };
        for (int map : new int[]{
                JComponent.WHEN_FOCUSED,
                JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT,
                JComponent.WHEN_IN_FOCUSED_WINDOW}) {
            InputMap im = c.getInputMap(map);
            for (KeyStroke ks : blocked) im.put(ks, "comet.noop");
        }
    }

    private JButton makeNavBtn(String text, String tooltip, int arrowDir) {
        JButton btn = new JButton(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Color bg = (getModel().isRollover() && isEnabled()) ? Theme.colors().BORDER : Theme.colors().CRATER;
                g2.setColor(bg);
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 8, 8));
                Color fg = isEnabled()
                        ? (getModel().isRollover() ? Theme.colors().TAIL : Theme.colors().STARDUST)
                        : Theme.colors().DIM;
                String t = getText();
                if (arrowDir != 0) {
                    Icons.arrow(g2, getWidth(), getHeight(), arrowDir, 12f, 1.6f, fg);
                } else if (ICON_STOP.equals(t)) {
                    Icons.cross(g2, getWidth(), getHeight(), 10f, 1.5f, fg);
                } else {
                    g2.setColor(fg);
                    g2.setFont(NAV_FONT);
                    FontMetrics fm = g2.getFontMetrics();
                    java.awt.geom.Rectangle2D b = fm.getStringBounds(t, g2);
                    float tx = (float) ((getWidth() - b.getWidth()) / 2.0);
                    float ty = (float) ((getHeight() - b.getHeight()) / 2.0 - b.getY());
                    g2.drawString(t, tx, ty);
                }
                g2.dispose();
            }
        };
        btn.setPreferredSize(new Dimension(32, 32));
        btn.setBorderPainted(false);
        btn.setContentAreaFilled(false);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setFont(NAV_FONT);
        btn.setToolTipText(tooltip);
        removeSpaceBindings(btn);
        return btn;
    }

    private void setReloadStopping(boolean stopping) {
        reloadBtn.putClientProperty("stopping", stopping);
        reloadBtn.setText(stopping ? ICON_STOP : ICON_RELOAD);
        reloadBtn.setToolTipText(stopping ? "Остановить" : "Обновить");
        reloadBtn.repaint();
    }

    private void updateStarState() {
        if (starBtn == null) return;
        String url = session.getUrl();
        boolean homeOrEmpty = url == null || url.isBlank() || url.equals(HOME_URL);
        starBtn.setVisible(!homeOrEmpty);
        if (!homeOrEmpty) {
            boolean bookmarked = BookmarkManager.getInstance().isBookmarked(url);
            starBtn.putClientProperty("bookmarked", bookmarked);
            starBtn.setToolTipText(bookmarked ? "Удалить из закладок" : "Добавить в закладки");
            starBtn.repaint();
        }
    }

    private void toggleBookmark() {
        String url = session.getUrl();
        if (url == null || url.isBlank() || url.equals(HOME_URL)) return;
        String name = (title == null || title.isBlank() || title.equals("Новая вкладка")) ? null : title;
        BookmarkManager.getInstance().toggleBookmark(name, url);
        updateStarState();
        if (homePanel != null) homePanel.refreshBookmarks();
        LOG.fine("[BrowserPanel] Bookmark toggled for " + url);
    }

    private void showHome() {
        session.setUrl(HOME_URL);
        addressBar.setText("");
        title = "Новая вкладка";
        if (onTitleChange != null) onTitleChange.accept(title);
        SessionPersistenceService.getInstance().updateSession(session);

        cards.show(contentArea, CARD_HOME);         // Canvas остаётся в иерархии, его HWND жив
        if (webView != null) webView.setShown(false); // нативку прячем отдельно, один раз
        if (homePanel != null) homePanel.refreshBookmarks();

        updateStarState();
        backBtn.setEnabled(false);
        forwardBtn.setEnabled(false);
    }

    private void goHome() {
        if (webView != null) webView.stop();
        showHome();
    }

    private void showWebView() {
        if (webView == null) return;
        if (webView.getParent() != contentArea) {
            contentArea.add(webView, CARD_WEB);      // добавляем ровно один раз
        }
        cards.show(contentArea, CARD_WEB);
        webView.setShown(true);
    }

    private void initWebView(String url) {
        if (disposed) return;

        if (webView != null) {
            webView.navigate(url);
            showWebView();
            updateStarState();
            LOG.fine("[BrowserPanel] WebView2 navigate, session=" + session.getId() + " url=" + url);
            return;
        }

        pendingInitialUrl = url;

        if (webViewCreationPending) return;

        webViewCreationPending = true;
        progressBar.setIndeterminate(true);
        progressBar.setVisible(true);
        setReloadStopping(true);

        WebViewEnvironmentManager.getInstance().getOrCreateEnvironmentAsync(profile, sharedEnv -> {
            webViewCreationPending = false;
            if (disposed) return;

            if (sharedEnv == null) {
                LOG.warning("[BrowserPanel] Environment creation failed for profile=" + profile.getId());
                progressBar.setVisible(false);
                setReloadStopping(false);
                Timer retry = new Timer(1000, ev -> initWebView(url));
                retry.setRepeats(false);
                retry.start();
                return;
            }

            createWebView(sharedEnv, pendingInitialUrl);
        });
    }

    private void createWebView(Pointer sharedEnv, String url) {
        String userDataFolder = profile.getDataDir() + File.separator + "webview2";
        new File(userDataFolder).mkdirs();

        webView = new WebView2Panel(userDataFolder, url, sharedEnv);
        webView.setPreferredSize(new Dimension(800, 600));

        webView.setOnTitleChanged(t -> {
            if (t == null || t.isBlank()) return;
            title = t;
            session.setTitle(t);
            SessionPersistenceService.getInstance().updateSession(session);
            if (onTitleChange != null) onTitleChange.accept(t);
        });

        webView.setOnUrlChanged(u -> {
            addressBar.setText(u);
            session.setUrl(u);
            SessionPersistenceService.getInstance().updateSession(session);
            updateNavButtons();
            updateStarState();
        });

        webView.setOnLoadingChanged(isLoading -> {
            progressBar.setIndeterminate(isLoading);
            progressBar.setVisible(isLoading);
            setReloadStopping(isLoading);
            if (!isLoading) {
                updateNavButtons();
            }
        });

        webView.setOnNewWindowRequested(newUrl -> {
            if (newUrl == null || newUrl.isBlank()) return;
            if (onOpenNewTab != null) {
                onOpenNewTab.accept(newUrl);
            }
        });

        webView.setDownloadsFolder(SettingsManager.getInstance().getDownloadsFolder());
        webView.setDownloadListener(new WebView2Panel.DownloadListener() {
            @Override
            public void onStarted(String url, String filePath, long totalBytes) {
                LOG.info("[BrowserPanel] Download started: " + url + " -> " + filePath);
                DownloadManager.getInstance().startNativeDownload(url, filePath, totalBytes);
            }

            @Override
            public void onProgress(String filePath, long bytesReceived, long totalBytes) {
                DownloadManager.getInstance().updateProgress(filePath, bytesReceived, totalBytes);
            }

            @Override
            public void onStateChanged(String filePath, int state) {
                DownloadManager.getInstance().updateState(filePath, state);
            }
        });

        webView.setBackgroundState(backgrounded);

        showWebView();
        updateStarState();
        LOG.fine("[BrowserPanel] WebView2 initialized, session=" + session.getId()
                + " url=" + url);
    }

    public void setBackgrounded(boolean backgrounded) {
        this.backgrounded = backgrounded;
        if (webView != null) {
            webView.setBackgroundState(backgrounded);
        }
    }

    public boolean isBackgrounded() {
        return backgrounded;
    }

    public void resumeWebViewAfterResize() {
        if (webView != null) webView.forceResize();
    }

    private void updateNavButtons() {
        if (webView == null) return;
        webView.queryNavState((b, f) -> {
            backBtn.setEnabled(b);
            forwardBtn.setEnabled(f);
        });
    }

    public void navigateTo(String input) {
        if (input == null || input.isBlank()) return;

        if (input.equals(HOME_URL)) {
            goHome();
            return;
        }

        String url = resolveUrl(input);
        LOG.fine("[BrowserPanel] Navigate to: " + url);

        addressBar.setText(url);
        webViewInitScheduled = true;

        if (webView != null) {
            showWebView();
            webView.navigate(url);
        } else {
            initWebView(url);
        }

        session.setUrl(url);
        SessionPersistenceService.getInstance().updateSession(session);
        updateStarState();
    }

    public static String resolveUrl(String input) {
        if (input == null || input.isBlank()) return input;
        input = input.strip();

        if (input.startsWith("http://") || input.startsWith("https://")
                || input.startsWith("file://")) {
            return input;
        }

        if (looksLikeLocalPath(input)) {
            try {
                File f = new File(input);
                if (f.exists()) {
                    return f.toURI().toString();
                }
            } catch (Exception ignored) {
            }
            try {
                return new File(input).toURI().toString();
            } catch (Exception ignored) {
            }
        }

        if (input.contains(".") && !input.contains(" ")) {
            return "https://" + input;
        }

        return buildSearchUrl(input);
    }

    private static boolean looksLikeLocalPath(String s) {
        if (s.startsWith("/")) return true;
        if (s.startsWith("\\\\")) return true;
        if (s.length() >= 2 && s.charAt(1) == ':') return true;
        return false;
    }

    private static String buildSearchUrl(String query) {
        String engine = SettingsManager.getInstance().getSearchEngine();
        String encoded = java.net.URLEncoder.encode(query,
                java.nio.charset.StandardCharsets.UTF_8);
        return switch (engine) {
            case "yandex" -> "https://yandex.ru/search/?text=" + encoded;
            case "duckduckgo" -> "https://duckduckgo.com/?q=" + encoded;
            case "bing" -> "https://www.bing.com/search?q=" + encoded;
            default -> "https://www.google.com/search?q=" + encoded;
        };
    }

    public void setOnTitleChange(Consumer<String> cb) {
        this.onTitleChange = cb;
    }

    public String getTitle() {
        return title;
    }

    public TabSession getSession() {
        return session;
    }

    public void forceRefreshWebView() {
        if (webView != null) {
            webView.forceResize();
        }
    }

    public void dispose() {
        if (disposed) return;
        disposed = true;
        LOG.info("[BrowserPanel] Disposing session=" + session.getId());
        if (webView != null) {
            webView.dispose();
            webView = null;
        }
    }
}