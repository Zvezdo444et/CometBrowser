package zvezdo4et.cometbrowser.controller;

import zvezdo4et.cometbrowser.model.BrowserProfile;
import zvezdo4et.cometbrowser.model.TabSession;
import zvezdo4et.cometbrowser.service.ProfileManager;
import zvezdo4et.cometbrowser.service.SessionPersistenceService;
import zvezdo4et.cometbrowser.service.SettingsManager;
import zvezdo4et.cometbrowser.util.CometScrollBarUI;
import zvezdo4et.cometbrowser.util.Icons;
import zvezdo4et.cometbrowser.util.SparkleGlassPane;
import zvezdo4et.cometbrowser.util.Theme;

import javax.swing.*;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.*;
import java.util.List;
import java.util.*;
import java.util.function.BiConsumer;
import java.util.logging.Logger;

public class TabStripController {

    private static final Logger LOG = Logger.getLogger(TabStripController.class.getName());
    private static final int MAX_TAB_TEXT_WIDTH = 200;
    private static final int TAB_GAP = 4;

    private final CardLayout cardLayout = new CardLayout();
    private final JPanel profileCards = new JPanel(cardLayout) {
        @Override
        protected void paintComponent(Graphics g) {
            g.setColor(Theme.colors().VOID);
            g.fillRect(0, 0, getWidth(), getHeight());
            super.paintComponent(g);
        }
    };

    private final Map<String, TabStrip> profileTabs = new HashMap<>();
    private final Map<String, BrowserPanel> tabPanels = new HashMap<>();
    private final SparkleGlassPane sparkleGlassPane;
    private final BiConsumer<String, String> onActiveChanged;

    private BrowserPanel foregroundPanel;
    private String currentProfileId;

    public TabStripController(SparkleGlassPane sparkleGlassPane, BiConsumer<String, String> onActiveChanged) {
        this.sparkleGlassPane = sparkleGlassPane;
        this.onActiveChanged = onActiveChanged;
        profileCards.setOpaque(true);
        profileCards.setBackground(Theme.colors().VOID);
    }

    public JComponent getView() {
        return profileCards;
    }

    public void ensureProfileTabs(String profileId) {
        if (profileId == null || profileTabs.containsKey(profileId)) return;
        BrowserProfile profile = ProfileManager.getInstance().getProfile(profileId);
        if (profile == null) return;

        TabStrip ts = new TabStrip(() -> openNewTabForProfile(profileId));
        profileTabs.put(profileId, ts);
        profileCards.add(ts.root, profileId);

        String lastSession = SettingsManager.getInstance().getLastSessionId();

        List<TabSession> sessions = SessionPersistenceService.getInstance().getActiveSessions();
        boolean any = false;
        for (TabSession session : sessions) {
            if (!profileId.equals(session.getProfileId())) continue;
            openTabForSession(ts, session, profile);
            any = true;
        }

        if (!any) {
            openNewTab(profileId, ts);
        } else if (lastSession != null && ts.headers.containsKey(lastSession)) {
            selectTab(ts, lastSession);
        }
    }

    public void switchToProfile(String profileId) {
        if (profileId == null) return;
        currentProfileId = profileId;
        ensureProfileTabs(profileId);
        cardLayout.show(profileCards, profileId);
        profileCards.validate();
        profileCards.repaint();

        TabStrip ts = profileTabs.get(profileId);
        BrowserPanel bp = (ts != null && ts.selectedSessionId != null)
                ? tabPanels.get(ts.selectedSessionId) : null;
        setForegroundPanel(bp);

        refreshProfilePanels(ts);
    }

    public void openNewTabForProfile(String profileId) {
        TabStrip ts = profileTabs.get(profileId);
        if (ts != null) openNewTab(profileId, ts);
    }

    public void openStartupTarget(String profileId, String target) {
        if (target == null || target.isBlank() || profileId == null) return;
        TabStrip ts = profileTabs.get(profileId);
        BrowserProfile profile = ProfileManager.getInstance().getProfile(profileId);
        if (ts == null || profile == null) return;

        String resolved = BrowserPanel.resolveUrl(target);
        TabSession session = SessionPersistenceService.getInstance()
                .createSession(profile.getId(), resolved, "Новая вкладка");
        openTabForSession(ts, session, profile);
    }

    public void removeProfileTabs(String profileId) {
        for (Iterator<Map.Entry<String, BrowserPanel>> it = tabPanels.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<String, BrowserPanel> entry = it.next();
            BrowserPanel bp = entry.getValue();
            if (profileId.equals(bp.getSession().getProfileId())) {
                bp.dispose();
                if (bp == foregroundPanel) foregroundPanel = null;
                it.remove();
            }
        }
        // Include saved tabs of orbits that have not been opened since startup.
        SessionPersistenceService sessions = SessionPersistenceService.getInstance();
        for (TabSession tab : sessions.getActiveSessions()) {
            if (profileId.equals(tab.getProfileId())) sessions.closeSession(tab.getId());
        }
        TabStrip ts = profileTabs.remove(profileId);
        if (ts != null) profileCards.remove(ts.root);
    }

    public void saveAllTabOrders() {
        for (TabStrip ts : profileTabs.values()) saveTabOrder(ts);
    }

    public void disposeAll() {
        for (BrowserPanel p : tabPanels.values()) p.dispose();
    }

    public void resumeForegroundAfterResize() {
        if (foregroundPanel != null) foregroundPanel.resumeWebViewAfterResize();
    }

    public String getSelectedSessionId(String profileId) {
        TabStrip ts = profileTabs.get(profileId);
        return ts != null ? ts.selectedSessionId : null;
    }

    private void setForegroundPanel(BrowserPanel bp) {
        if (foregroundPanel == bp) {
            if (bp != null) bp.setBackgrounded(false);
            return;
        }
        if (foregroundPanel != null) foregroundPanel.setBackgrounded(true);
        foregroundPanel = bp;
        if (bp != null) bp.setBackgrounded(false);
    }

    private void selectTab(TabStrip ts, String sessionId) {
        ts.select(sessionId);
        BrowserPanel bp = tabPanels.get(sessionId);
        setForegroundPanel(bp);
        if (bp != null) bp.forceRefreshWebView();       // один раз; debounce внутри склеит повторы
    }

    private void refreshProfilePanels(TabStrip ts) {
        if (ts == null) return;
        BrowserPanel fg = ts.selectedSessionId != null ? tabPanels.get(ts.selectedSessionId) : null;
        if (fg != null) fg.forceRefreshWebView();       // только активная вкладка, не все
    }

    private void openNewTab(String profileId, TabStrip ts) {
        BrowserProfile profile = ProfileManager.getInstance().getProfile(profileId);
        if (profile == null) return;
        TabSession session = SessionPersistenceService.getInstance()
                .createSession(profile.getId(), BrowserPanel.HOME_URL, "Новая вкладка");
        openTabForSession(ts, session, profile);
    }

    private String profileIdOf(TabStrip ts) {
        for (Map.Entry<String, TabStrip> e : profileTabs.entrySet())
            if (e.getValue() == ts) return e.getKey();
        return currentProfileId;
    }

    private void openTabForSession(TabStrip ts, TabSession session, BrowserProfile profile) {
        BrowserPanel panel = new BrowserPanel(session, profile);

        panel.setOnOpenNewTab(url -> {
            if (url == null || url.isBlank()) return;
            BrowserProfile p = ProfileManager.getInstance().getProfile(profileIdOf(ts));
            if (p == null) return;
            TabSession newSession = SessionPersistenceService.getInstance()
                    .createSession(p.getId(), url, "Новая вкладка");
            openTabForSession(ts, newSession, p);
            LOG.info("[TabStripController] Popup redirected to new tab: " + url);
        });

        JPanel header = createHeader(ts, session, profile);
        panel.setOnTitleChange(t -> SwingUtilities.invokeLater(() -> updateHeaderTitle(header, t)));

        ts.headerRow.add(header, ts.headerRow.getComponentCount() - 1);
        ts.contentHost.add(panel, session.getId());
        ts.headers.put(session.getId(), header);
        ts.headerRow.revalidate();
        ts.headerRow.repaint();

        tabPanels.put(session.getId(), panel);
        selectTab(ts, session.getId());
        onActiveChanged.accept(profile.getId(), session.getId());
        LOG.info("[TabStripController] Opened tab session=" + session.getId() + " profile=" + profile.getId());
    }

    private void closeTabAt(TabStrip ts, String sessionId) {
        JPanel header = ts.headers.remove(sessionId);
        if (header != null) ts.headerRow.remove(header);

        BrowserPanel panel = tabPanels.remove(sessionId);
        if (panel != null) {
            ts.contentHost.remove(panel);
            panel.dispose();
        }
        SessionPersistenceService.getInstance().closeSession(sessionId);

        String profileId = profileIdOf(ts);
        if (ts.headers.isEmpty()) {
            openNewTab(profileId, ts);
        } else if (sessionId.equals(ts.selectedSessionId)) {
            String next = ts.headers.keySet().iterator().next();
            selectTab(ts, next);
            onActiveChanged.accept(profileId, next);
        }

        saveTabOrder(ts);
        ts.headerRow.revalidate();
        ts.headerRow.repaint();
    }

    private void saveTabOrder(TabStrip ts) {
        int count = ts.headerRow.getComponentCount() - 1;
        for (int i = 0; i < count; i++) {
            Component c = ts.headerRow.getComponent(i);
            Object sid = ((JComponent) c).getClientProperty("sessionId");
            if (sid instanceof String sessionId) {
                BrowserPanel bp = tabPanels.get(sessionId);
                if (bp != null) {
                    bp.getSession().setTabOrder(i);
                    SessionPersistenceService.getInstance().updateSession(bp.getSession());
                }
            }
        }
    }

    private JPanel createHeader(TabStrip ts, TabSession session, BrowserProfile profile) {
        Color dotColor;
        try {
            dotColor = Color.decode(profile.getAvatarColor());
        } catch (Exception ex) {
            dotColor = Theme.colors().COMET;
        }

        TabHeaderPanel header = new TabHeaderPanel() {
            @Override
            public Dimension getPreferredSize() {
                Dimension d = super.getPreferredSize();
                return new Dimension(Math.min(d.width, MAX_TAB_TEXT_WIDTH), 34);
            }
        };
        header.putClientProperty("sessionId", session.getId());
        header.setBorder(new EmptyBorder(2, 8, 2, 4));

        JPanel dot = zvezdo4et.cometbrowser.util.UiKit.makeDot(dotColor);

        JLabel titleLbl = new JLabel();
        titleLbl.setFont(Theme.FONT_SMALL);
        titleLbl.setForeground(Theme.colors().STARDUST);
        header.titleLabel = titleLbl;

        int reservedWidth = dot.getPreferredSize().width + 16 + 8;
        int availableWidth = MAX_TAB_TEXT_WIDTH - reservedWidth;
        titleLbl.setText(elideText(titleLbl, session.getTitle(), availableWidth));
        titleLbl.setToolTipText(session.getTitle());

        JButton closeBtn = new JButton() {
            @Override
            protected void paintComponent(Graphics g) {
                if (getModel().isRollover()) {                         // круглая подложка при наведении — как в Chrome
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(Theme.colors().BORDER);
                    g2.fillOval(0, 0, getWidth(), getHeight());
                    g2.dispose();
                }
                Icons.cross(g, getWidth(), getHeight(), 7f, 1.4f,
                        getModel().isRollover() ? Theme.colors().ALERT : Theme.colors().DIM);
            }
        };
        closeBtn.setPreferredSize(new Dimension(18, 18));
        closeBtn.setMinimumSize(new Dimension(18, 18));
        closeBtn.setMaximumSize(new Dimension(18, 18));
        closeBtn.setBorderPainted(false);
        closeBtn.setContentAreaFilled(false);
        closeBtn.setFocusPainted(false);
        closeBtn.setFocusable(false);
        closeBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        closeBtn.addActionListener(e -> closeTabAt(ts, session.getId()));

        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.X_AXIS));
        dot.setAlignmentY(Component.CENTER_ALIGNMENT);
        titleLbl.setAlignmentY(Component.CENTER_ALIGNMENT);
        left.add(dot);
        left.add(Box.createHorizontalStrut(6));
        left.add(titleLbl);

        header.add(left, BorderLayout.CENTER);
        // ВАЖНО: не кладём кнопку в BorderLayout.EAST напрямую — он растянет её на всю высоту вкладки.
        JPanel closeHolder = new JPanel(new GridBagLayout());          // GridBag центрирует и не растягивает
        closeHolder.setOpaque(false);
        closeHolder.add(closeBtn);
        header.add(closeHolder, BorderLayout.EAST);

        MouseAdapter dragSelect = new MouseAdapter() {
            private Point pressPoint;
            private boolean dragging;
            private int dragOffsetX;
            private List<Component> order;
            private int trackMinX;

            @Override
            public void mousePressed(MouseEvent e) {
                pressPoint = SwingUtilities.convertPoint((Component) e.getSource(), e.getPoint(), ts.headerRow);
                dragOffsetX = pressPoint.x - header.getX();
                dragging = false;
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (pressPoint == null) return;
                Point p = SwingUtilities.convertPoint((Component) e.getSource(), e.getPoint(), ts.headerRow);

                if (!dragging && Math.abs(p.x - pressPoint.x) > 6) {
                    dragging = true;
                    order = new ArrayList<>();
                    int count = ts.headerRow.getComponentCount() - 1;
                    for (int i = 0; i < count; i++) {
                        order.add(ts.headerRow.getComponent(i));
                    }
                    trackMinX = order.isEmpty() ? header.getX() : order.get(0).getX();
                }

                if (dragging && order != null && !order.isEmpty()) {
                    int totalWidth = 0;
                    for (Component c : order) totalWidth += c.getWidth() + TAB_GAP;
                    totalWidth -= TAB_GAP;

                    int maxX = trackMinX + Math.max(0, totalWidth - header.getWidth());
                    int newX = Math.max(trackMinX, Math.min(maxX, p.x - dragOffsetX));
                    header.setBounds(newX, header.getY(), header.getWidth(), header.getHeight());

                    List<Component> others = new ArrayList<>(order);
                    others.remove(header);

                    int[] starts = new int[others.size()];
                    int x = trackMinX;
                    for (int i = 0; i < others.size(); i++) {
                        starts[i] = x;
                        x += others.get(i).getWidth() + TAB_GAP;
                    }

                    double pointerX = p.x;
                    int targetIndexInOthers = others.size();
                    for (int i = 0; i < others.size(); i++) {
                        int mid = starts[i] + others.get(i).getWidth() / 2;
                        if (pointerX < mid) {
                            targetIndexInOthers = i;
                            break;
                        }
                    }

                    List<Component> newOrder = new ArrayList<>(others);
                    newOrder.add(targetIndexInOthers, header);

                    if (!newOrder.equals(order)) {
                        order = newOrder;

                        int xx = trackMinX;
                        for (Component c : order) {
                            if (c != header) {
                                Rectangle to = new Rectangle(xx, header.getY(), c.getWidth(), c.getHeight());
                                if (!c.getBounds().equals(to)) {
                                    animateSlide(c, c.getBounds(), to);
                                }
                            }
                            xx += c.getWidth() + TAB_GAP;
                        }
                    }
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (dragging) {
                    if (order != null && !order.isEmpty()) {
                        int xx = trackMinX;
                        Rectangle target = header.getBounds();
                        for (Component c : order) {
                            if (c == header) {
                                target = new Rectangle(xx, header.getY(), header.getWidth(), header.getHeight());
                            }
                            xx += c.getWidth() + TAB_GAP;
                        }
                        Rectangle dragPos = header.getBounds();
                        animateSlide(header, dragPos, target);

                        Component plus = ts.headerRow.getComponent(ts.headerRow.getComponentCount() - 1);
                        ts.headerRow.removeAll();
                        for (Component c : order) ts.headerRow.add(c);
                        ts.headerRow.add(plus);
                    }
                    saveTabOrder(ts);
                    ts.headerRow.revalidate();
                    ts.headerRow.repaint();
                } else {
                    Point pInHeader = SwingUtilities.convertPoint((Component) e.getSource(), e.getPoint(), header);
                    Component deepest = SwingUtilities.getDeepestComponentAt(header, pInHeader.x, pInHeader.y);
                    boolean onClose = deepest == closeBtn || deepest == closeHolder
                            || (deepest != null && SwingUtilities.isDescendingFrom(deepest, closeHolder));
                    if (!onClose && SwingUtilities.isLeftMouseButton(e)) {
                        selectTab(ts, session.getId());
                        onActiveChanged.accept(profileIdOf(ts), session.getId());
                    }
                }
                pressPoint = null;
                dragging = false;
                order = null;
            }

            @Override
            public void mouseEntered(MouseEvent e) {
                header.hovered = true;
                header.repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                Point p = e.getPoint();
                SwingUtilities.convertPointToScreen(p, (Component) e.getSource());
                try {
                    Point loc = header.getLocationOnScreen();
                    if (!new Rectangle(loc.x, loc.y, header.getWidth(), header.getHeight()).contains(p)) {
                        header.hovered = false;
                        header.repaint();
                    }
                } catch (IllegalComponentStateException ex) {
                    header.hovered = false;
                    header.repaint();
                }
            }
        };

        attachHeaderListenerRecursively(header, dragSelect, closeHolder);
        attachSparkle(header);
        return header;
    }

    private void attachSparkle(TabHeaderPanel header) {
        MouseAdapter sparkleAdapter = new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                if (header.sparkleTimer != null && header.sparkleTimer.isRunning()) return;
                int[] frame = {0};
                header.sparkleTimer = new Timer(40, ev -> {
                    if (!header.isDisplayable()) {
                        if (header.sparkleTimer != null) {
                            header.sparkleTimer.stop();
                            header.sparkleTimer = null;
                        }
                        if (sparkleGlassPane != null) sparkleGlassPane.setSparkleData(null, 0);
                        return;
                    }
                    frame[0]++;
                    if (sparkleGlassPane == null) return;
                    Point o = SwingUtilities.convertPoint(header, 0, 0, sparkleGlassPane);
                    sparkleGlassPane.setSparkleData(new Rectangle(o.x, o.y, header.getWidth(), header.getHeight()), frame[0]);
                });
                header.sparkleTimer.start();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                Point p = e.getPoint();
                Component src = (Component) e.getSource();
                Point onHeader = SwingUtilities.convertPoint(src, p, header);
                if (onHeader.x < 0 || onHeader.y < 0
                        || onHeader.x >= header.getWidth() || onHeader.y >= header.getHeight()) {
                    if (header.sparkleTimer != null) {
                        header.sparkleTimer.stop();
                        header.sparkleTimer = null;
                    }
                    if (sparkleGlassPane != null) sparkleGlassPane.setSparkleData(null, 0);
                }
            }
        };

        attachSparkleRecursively(header, sparkleAdapter);
    }

    private void attachSparkleRecursively(Component c, MouseAdapter adapter) {
        c.addMouseListener(adapter);
        if (c instanceof Container container) {
            for (Component child : container.getComponents()) {
                attachSparkleRecursively(child, adapter);
            }
        }
    }

    private void attachHeaderListenerRecursively(Component c, MouseAdapter listener, Component excluded) {
        if (c == excluded) return;
        c.addMouseListener(listener);
        c.addMouseMotionListener(listener);
        if (c instanceof Container container)
            for (Component child : container.getComponents())
                attachHeaderListenerRecursively(child, listener, excluded);
    }

    private void animateSlide(Component c, Rectangle from, Rectangle to) {
        if (c instanceof JComponent jc) {
            Object existing = jc.getClientProperty("cometSlideTimer");
            if (existing instanceof Timer existingTimer) {
                existingTimer.stop();
            }
        }

        long start = System.currentTimeMillis();
        Timer t = new Timer(15, null);
        t.addActionListener(e -> {
            float p = Math.min(1f, (System.currentTimeMillis() - start) / 140f);
            int x = (int) (from.x + (to.x - from.x) * p);
            c.setBounds(x, to.y, to.width, to.height);
            if (p >= 1f) {
                t.stop();
                if (c instanceof JComponent jc2) {
                    jc2.putClientProperty("cometSlideTimer", null);
                }
            }
        });
        if (c instanceof JComponent jc) {
            jc.putClientProperty("cometSlideTimer", t);
        }
        t.start();
    }

    private void updateHeaderTitle(Component headerComp, String title) {
        if (!(headerComp instanceof TabHeaderPanel header)) return;
        int reservedWidth = 10 + 16 + 8;
        int availableWidth = MAX_TAB_TEXT_WIDTH - reservedWidth;
        header.titleLabel.setText(elideText(header.titleLabel, title, availableWidth));
        header.titleLabel.setToolTipText(title);
    }

    private String elideText(JLabel label, String text, int maxWidth) {
        if (text == null) return "";
        FontMetrics fm = label.getFontMetrics(label.getFont());
        if (fm.stringWidth(text) <= maxWidth) return text;
        String ellipsis = "…";
        int ellipsisWidth = fm.stringWidth(ellipsis);
        int width = ellipsisWidth;
        int i = 0;
        while (i < text.length()) {
            int cw = fm.charWidth(text.charAt(i));
            if (width + cw > maxWidth) break;
            width += cw;
            i++;
        }
        return text.substring(0, Math.max(0, i)) + ellipsis;
    }

    private class TabHeaderPanel extends JPanel {
        JLabel titleLabel;
        boolean selected;
        boolean hovered;
        Timer sparkleTimer;

        TabHeaderPanel() {
            super(new BorderLayout(4, 0));
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color bg = selected ? Theme.colors().CRATER : hovered ? Theme.colors().CRATER : Theme.colors().VOID;
            g2.setColor(bg);
            g2.fill(new java.awt.geom.RoundRectangle2D.Float(1, 2, getWidth() - 2, getHeight() - 4, 6, 6));
            if (selected) {
                g2.setColor(Theme.colors().COMET);
                g2.fillRoundRect(12, getHeight() - 4, getWidth() - 24, 2, 2, 2);
            }
            g2.dispose();
            super.paintComponent(g);
        }

        @Override
        public void removeNotify() {
            if (sparkleTimer != null) {
                sparkleTimer.stop();
                sparkleTimer = null;
            }
            if (sparkleGlassPane != null) {
                sparkleGlassPane.setSparkleData(null, 0);
            }
            super.removeNotify();
        }
    }

    private static class TabStrip {
        final JPanel root = new JPanel(new BorderLayout());
        final JPanel headerRow = new JPanel(new FlowLayout(FlowLayout.LEFT, TAB_GAP, 4));
        final JScrollPane headerScroll;
        final JPanel contentHost = new JPanel(new CardLayout());
        final Map<String, JPanel> headers = new LinkedHashMap<>();
        String selectedSessionId;

        TabStrip(Runnable onPlusClicked) {
            headerRow.setOpaque(false);

            headerScroll = new JScrollPane(headerRow,
                    JScrollPane.VERTICAL_SCROLLBAR_NEVER,
                    JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
            headerScroll.setOpaque(false);
            headerScroll.getViewport().setOpaque(false);
            headerScroll.setBorder(null);
            headerScroll.setPreferredSize(new Dimension(0, 42));
            CometScrollBarUI.apply(headerScroll.getHorizontalScrollBar(), 6);
            headerScroll.addMouseWheelListener(e -> {
                JScrollBar h = headerScroll.getHorizontalScrollBar();
                h.setValue(h.getValue() + e.getWheelRotation() * 24);
            });

            contentHost.setOpaque(true);
            contentHost.setBackground(Theme.colors().VOID);

            JLabel plusLbl = new JLabel("+") {
                @Override
                protected void paintComponent(Graphics g) {
                    Icons.plus(g, getWidth(), getHeight(), 10f, 1.5f, getForeground());
                }
            };
            plusLbl.setForeground(Theme.colors().DIM);
            plusLbl.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            plusLbl.setPreferredSize(new Dimension(33, 34));
            plusLbl.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    onPlusClicked.run();
                }

                @Override
                public void mouseEntered(MouseEvent e) {
                    plusLbl.setForeground(Theme.colors().STARDUST);
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    plusLbl.setForeground(Theme.colors().DIM);
                }
            });
            headerRow.add(plusLbl);

            root.setOpaque(false);
            root.add(headerScroll, BorderLayout.NORTH);
            root.add(contentHost, BorderLayout.CENTER);
        }

        void select(String sessionId) {
            if (sessionId == null || !headers.containsKey(sessionId)) return;
            selectedSessionId = sessionId;
            for (Map.Entry<String, JPanel> entry : headers.entrySet()) {
                if (entry.getValue() instanceof TabHeaderPanel thp) {
                    thp.selected = entry.getKey().equals(sessionId);
                    thp.repaint();
                }
            }
            ((CardLayout) contentHost.getLayout()).show(contentHost, sessionId);
        }
    }
}