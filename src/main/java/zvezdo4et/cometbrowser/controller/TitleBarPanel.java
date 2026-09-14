package zvezdo4et.cometbrowser.controller;

import zvezdo4et.cometbrowser.util.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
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

    private final JPanel titleBar;
    private final JButton maximizeBtn;
    private final JButton downloadsBtn;

    public TitleBarPanel(JComponent centerComponent, Callbacks callbacks) {
        titleBar = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                g.setColor(Theme.VOID);
                g.fillRect(0, 0, getWidth(), getHeight());
                g.setColor(Theme.BORDER);
                g.fillRect(0, getHeight() - 1, getWidth(), 1);
            }
        };
        titleBar.setOpaque(false);
        titleBar.setPreferredSize(new Dimension(0, 44));

        JButton settingsBtn = makeIconButton("\u2699", "Настройки");
        settingsBtn.addActionListener(e -> callbacks.onSettings());

        downloadsBtn = makeIconButton("\u2193", "Загрузки");
        downloadsBtn.addActionListener(e -> callbacks.onDownloads(downloadsBtn));

        JButton minBtn = makeWindowButton("\u2212", false);
        minBtn.addActionListener(e -> callbacks.onMinimize());

        maximizeBtn = makeWindowButton("\u25A1", false);
        maximizeBtn.addActionListener(e -> callbacks.onToggleMaximize());

        JButton closeBtn = makeWindowButton("\u2715", true);
        closeBtn.addActionListener(e -> callbacks.onClose());

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        controls.setOpaque(false);
        controls.add(settingsBtn);
        controls.add(downloadsBtn);
        controls.add(minBtn);
        controls.add(maximizeBtn);
        controls.add(closeBtn);

        titleBar.add(centerComponent, BorderLayout.CENTER);
        titleBar.add(controls, BorderLayout.EAST);

        titleBar.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (callbacks.resizeEdgeAt(e.getPoint()) != 0) return;
                callbacks.onDragStart(e.getPoint());
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) callbacks.onToggleMaximize();
            }
        });
        titleBar.addMouseMotionListener(new MouseMotionAdapter() {
            @Override
            public void mouseDragged(MouseEvent e) {
                callbacks.onDragMove(e);
            }
        });
    }

    public JComponent getView() {
        return titleBar;
    }

    public JButton getDownloadsButton() {
        return downloadsBtn;
    }

    public void setMaximized(boolean maximized) {
        maximizeBtn.setText(maximized ? "\u2750" : "\u25A1");
    }

    private JButton makeIconButton(String icon, String tooltip) {
        JButton btn = new JButton(icon) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Color bg = getModel().isRollover() ? Theme.BORDER : Theme.CRATER;
                g2.setColor(bg);
                g2.fill(new RoundRectangle2D.Float(4, 7, getWidth() - 8, getHeight() - 14, 8, 8));
                g2.setColor(Theme.STARDUST);
                g2.setFont(Theme.FONT_ICON.deriveFont(16f));
                FontMetrics fm = g2.getFontMetrics();
                int tx = (getWidth() - fm.stringWidth(getText())) / 2;
                int ty = (getHeight() + fm.getAscent() - fm.getDescent()) / 2;
                g2.drawString(getText(), tx, ty);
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

    private JButton makeWindowButton(String text, boolean isClose) {
        JButton btn = new JButton(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Color bg;
                if (getModel().isRollover()) {
                    bg = isClose ? Theme.ALERT : Theme.BORDER;
                } else {
                    bg = Theme.CRATER;
                }
                g2.setColor(bg);
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.setColor((isClose && getModel().isRollover()) ? Color.WHITE : Theme.STARDUST);
                g2.setFont(Theme.FONT_ICON.deriveFont(14f));
                FontMetrics fm = g2.getFontMetrics();
                int tx = (getWidth() - fm.stringWidth(getText())) / 2;
                int ty = (getHeight() + fm.getAscent() - fm.getDescent()) / 2;
                g2.drawString(getText(), tx, ty);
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