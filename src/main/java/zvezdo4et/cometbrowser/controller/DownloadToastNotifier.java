package zvezdo4et.cometbrowser.controller;

import zvezdo4et.cometbrowser.service.DownloadManager;
import zvezdo4et.cometbrowser.util.Theme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;

public class DownloadToastNotifier {

    private final Window owner;
    private final Runnable onClicked;

    public DownloadToastNotifier(Window owner, Runnable onClicked) {
        this.owner = owner;
        this.onClicked = onClicked;
    }

    public void show(DownloadManager.DownloadEntry entry, Component anchor) {
        JWindow toast = new JWindow(owner);
        toast.setBackground(new Color(0, 0, 0, 0));
        try {
            toast.setOpacity(1f);
        } catch (Exception ignored) {
        }

        JPanel panel = new JPanel(new BorderLayout(10, 0)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Theme.colors().NEBULA);
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 12, 12));
                g2.setColor(Theme.colors().BORDER);
                g2.draw(new RoundRectangle2D.Float(0, 0, getWidth() - 1, getHeight() - 1, 12, 12));
                g2.dispose();
            }
        };
        panel.setOpaque(false);
        panel.setBorder(new EmptyBorder(12, 14, 12, 16));
        panel.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        JLabel icon = new JLabel("\u2193");
        icon.setFont(Theme.FONT_ICON.deriveFont(18f));
        icon.setForeground(Theme.colors().COMET);
        icon.setBorder(new EmptyBorder(0, 0, 0, 4));

        JPanel textCol = new JPanel();
        textCol.setLayout(new BoxLayout(textCol, BoxLayout.Y_AXIS));
        textCol.setOpaque(false);

        JLabel headline = new JLabel("Загрузка началась");
        headline.setFont(Theme.FONT_SMALL);
        headline.setForeground(Theme.colors().DIM);
        headline.setAlignmentX(Component.LEFT_ALIGNMENT);

        String name = (entry.filename == null || entry.filename.isBlank()) ? "Файл" : entry.filename;
        JLabel nameLbl = new JLabel(name);
        nameLbl.setFont(Theme.FONT_REGULAR);
        nameLbl.setForeground(Theme.colors().STARDUST);
        nameLbl.setAlignmentX(Component.LEFT_ALIGNMENT);

        textCol.add(headline);
        textCol.add(Box.createVerticalStrut(2));
        textCol.add(nameLbl);

        panel.add(icon, BorderLayout.WEST);
        panel.add(textCol, BorderLayout.CENTER);

        toast.setContentPane(panel);
        toast.pack();
        int width = Math.max(260, toast.getWidth());
        toast.setSize(width, toast.getHeight());

        if (anchor != null && anchor.isShowing()) {
            try {
                Point loc = anchor.getLocationOnScreen();
                int x = loc.x + anchor.getWidth() - toast.getWidth();
                int y = loc.y + anchor.getHeight() + 6;
                toast.setLocation(x, y);
            } catch (IllegalComponentStateException ex) {
                toast.setLocationRelativeTo(owner);
            }
        } else {
            toast.setLocationRelativeTo(owner);
        }

        toast.setVisible(true);

        Timer autoClose = new Timer(3400, null);
        autoClose.setRepeats(false);
        autoClose.addActionListener(e -> fadeOutAndDispose(toast));

        panel.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                autoClose.stop();
                fadeOutAndDispose(toast);
                if (onClicked != null) onClicked.run();
            }
        });

        autoClose.start();
    }

    private void fadeOutAndDispose(JWindow toast) {
        if (!toast.isDisplayable()) return;
        Timer fade = new Timer(30, null);
        float[] opacity = {1f};
        fade.addActionListener(e -> {
            opacity[0] -= 0.09f;
            if (opacity[0] <= 0f) {
                fade.stop();
                toast.dispose();
            } else {
                try {
                    toast.setOpacity(Math.max(0f, opacity[0]));
                } catch (Exception ex) {
                    fade.stop();
                    toast.dispose();
                }
            }
        });
        fade.start();
    }
}