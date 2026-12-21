package zvezdo4et.cometbrowser.controller;

import zvezdo4et.cometbrowser.service.DownloadManager;
import zvezdo4et.cometbrowser.util.Icons;
import zvezdo4et.cometbrowser.util.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;

public class TitleBarPanel {

    public interface Callbacks {
        void onSettings();

        void onDownloads(JButton anchorButton);

        void onMinimize();

        void onToggleMaximize();

        void onClose();

        void onDragStart(Point pointInTitleBar);

        void onDragMove(MouseEvent e);

        int resizeEdgeAt(Point pointInTitleBar);
    }

    private static final Font ICON_FONT_16 = Theme.FONT_ICON.deriveFont(16f);

    private static final int KIND_MIN = 0, KIND_MAX = 1, KIND_CLOSE = 2;

    private final JPanel titleBar;
    private final JButton maximizeBtn;
    private final JButton downloadsBtn;

    public TitleBarPanel(JComponent centerComponent, Callbacks callbacks) {
        titleBar = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                g.setColor(Theme.colors().VOID);
                g.fillRect(0, 0, getWidth(), getHeight());
                g.setColor(Theme.colors().BORDER);
                g.fillRect(0, getHeight() - 1, getWidth(), 1);
            }
        };
        titleBar.setOpaque(false);
        titleBar.setPreferredSize(new Dimension(0, 44));

        JButton settingsBtn = makeIconButton("\u2699", "Настройки");
        settingsBtn.addActionListener(e -> callbacks.onSettings());

        downloadsBtn = makeIconButton("\u2193", "Загрузки");
        downloadsBtn.addActionListener(e -> callbacks.onDownloads(downloadsBtn));

        JButton minBtn = makeWindowButton(KIND_MIN, false);
        minBtn.addActionListener(e -> callbacks.onMinimize());

        maximizeBtn = makeWindowButton(KIND_MAX, false);
        maximizeBtn.addActionListener(e -> callbacks.onToggleMaximize());

        JButton closeBtn = makeWindowButton(KIND_CLOSE, true);
        closeBtn.addActionListener(e -> callbacks.onClose());

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        controls.setOpaque(false);
        controls.add(settingsBtn);
        controls.add(downloadsBtn);
        controls.add(minBtn);
        controls.add(maximizeBtn);
        controls.add(closeBtn);

        JLabel logo = new JLabel(zvezdo4et.cometbrowser.util.CometIcon.at(28));
        logo.setBorder(BorderFactory.createEmptyBorder(0, 9, 0, 6));
        logo.setToolTipText("CometBrowser");
        titleBar.add(logo, BorderLayout.WEST);
        titleBar.add(centerComponent, BorderLayout.CENTER);
        titleBar.add(controls, BorderLayout.EAST);

        // Драг окна должен работать отовсюду в верхнем ряду: клики уходят глубоким компонентам
        // (скроллпан с «орбитами», панель кнопок), а Swing не всплывает к родителю —
        // слушатель только на самой titleBar никогда не срабатывал от этих областей.
        MouseAdapter dragAdapter = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                Point p = SwingUtilities.convertPoint((Component) e.getSource(), e.getPoint(), titleBar);
                if (callbacks.resizeEdgeAt(p) != 0) return;
                callbacks.onDragStart(p);
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() != 2 || !SwingUtilities.isLeftMouseButton(e)) return;
                Point p = SwingUtilities.convertPoint((Component) e.getSource(), e.getPoint(), titleBar);
                if (callbacks.resizeEdgeAt(p) != 0) return;
                callbacks.onToggleMaximize();
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                Point p = SwingUtilities.convertPoint((Component) e.getSource(), e.getPoint(), titleBar);
                MouseEvent converted = new MouseEvent(titleBar, e.getID(), e.getWhen(), e.getModifiers(),
                        p.x, p.y, e.getClickCount(), e.isPopupTrigger());
                callbacks.onDragMove(converted);
            }
        };
        attachDragRecursively(titleBar, dragAdapter);
    }

    /** Вешает драг на компонент и всех потомков, кроме кнопок и скроллбаров (у них своя работа). */
    private static void attachDragRecursively(Component c, MouseAdapter adapter) {
        if (c instanceof JButton || c instanceof JScrollBar) return;
        c.addMouseListener(adapter);
        c.addMouseMotionListener(adapter);
        if (c instanceof Container container) {
            for (Component child : container.getComponents()) {
                attachDragRecursively(child, adapter);
            }
        }
    }

    public JComponent getView() {
        return titleBar;
    }

    public JButton getDownloadsButton() {
        return downloadsBtn;
    }

    public void setMaximized(boolean maximized) {
        maximizeBtn.putClientProperty("restored", maximized);
        maximizeBtn.repaint();
    }

    private JButton makeIconButton(String icon, String tooltip) {
        JButton btn = new JButton(icon) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Color bg = getModel().isRollover() ? Theme.colors().BORDER : Theme.colors().CRATER;
                g2.setColor(bg);
                g2.fill(new RoundRectangle2D.Float(4, 7, getWidth() - 8, getHeight() - 14, 8, 8));
                g2.setColor(Theme.colors().STARDUST);
                g2.setFont(ICON_FONT_16);
                FontMetrics fm = g2.getFontMetrics();
                java.awt.geom.Rectangle2D b = fm.getStringBounds(getText(), g2);
                float tx = (float) ((getWidth() - b.getWidth()) / 2.0);
                float ty = (float) ((getHeight() - b.getHeight()) / 2.0 - b.getY());
                g2.drawString(getText(), tx, ty);
                // Кольцо прогресса на кнопке «Загрузки»
                int p = DownloadManager.getInstance().getActiveProgress();
                if (p != -2 && "\u2193".equals(getText())) {
                    g2.setColor(Theme.colors().COMET);
                    g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    int d = Math.min(getWidth(), getHeight()) - 14;
                    int sweep = p < 0 ? 90 : (int) (360 * p / 100.0);
                    g2.drawArc((getWidth() - d) / 2, (getHeight() - d) / 2, d, d, 90, -sweep);
                }
                g2.dispose();
            }
        };
        btn.setPreferredSize(new Dimension(38, 44));
        btn.setBorderPainted(false);
        btn.setContentAreaFilled(false);
        btn.setFocusable(false);
        btn.setToolTipText(tooltip);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    private JButton makeWindowButton(int kind, boolean isClose) {
        JButton btn = new JButton() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Color bg;
                if (getModel().isRollover()) {
                    bg = isClose ? Theme.colors().ALERT : Theme.colors().BORDER;
                } else {
                    bg = Theme.colors().CRATER;
                }
                g2.setColor(bg);
                g2.fillRect(0, 0, getWidth(), getHeight());
                Color fg = (isClose && getModel().isRollover()) ? Theme.colors().VOID : Theme.colors().STARDUST;
                switch (kind) {
                    case KIND_MIN   -> Icons.minus(g2, getWidth(), getHeight(), 10f, 1.3f, fg);
                    case KIND_MAX   -> {
                        if (Boolean.TRUE.equals(getClientProperty("restored"))) {
                            // состояние «восстановить» — два квадрата со смещением
                            g2.setColor(fg);
                            g2.setStroke(new BasicStroke(1.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                            double s = 8, cx = getWidth() / 2.0, cy = getHeight() / 2.0;
                            g2.draw(new java.awt.geom.Rectangle2D.Double(cx - s / 2 - 2, cy - s / 2 - 2, s, s));
                            g2.draw(new java.awt.geom.Rectangle2D.Double(cx - s / 2 + 2, cy - s / 2 + 2, s, s));
                        } else {
                            Icons.square(g2, getWidth(), getHeight(), 9f, 1.3f, fg);
                        }
                    }
                    case KIND_CLOSE -> Icons.cross(g2, getWidth(), getHeight(), 10f, 1.4f, fg);
                    default -> { }
                }
                g2.dispose();
            }
        };
        btn.setPreferredSize(new Dimension(46, 44));
        btn.setBorderPainted(false);
        btn.setContentAreaFilled(false);
        btn.setFocusable(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }
}