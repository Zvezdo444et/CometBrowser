package zvezdo4et.cometbrowser.util;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.Optional;

public final class UiDialogs {

    private UiDialogs() {
    }

    public static JDialog createDialog(Window owner, String title) {
        JDialog dialog;
        if (owner instanceof Frame f) {
            dialog = new JDialog(f, title, true);
        } else if (owner instanceof Dialog d) {
            dialog = new JDialog(d, title, true);
        } else {
            dialog = new JDialog((Frame) null, title, true);
        }
        dialog.setUndecorated(true);
        dialog.setBackground(new Color(0, 0, 0, 0));
        return dialog;
    }

    public static JTextField createField(String initialText) {
        JTextField field = new JTextField(initialText) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(hasFocus() ? Theme.NEBULA : Theme.CRATER);
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 8, 8));
                g2.setColor(hasFocus() ? Theme.COMET : Theme.BORDER);
                g2.draw(new RoundRectangle2D.Float(0, 0, getWidth() - 1, getHeight() - 1, 8, 8));
                g2.dispose();
                super.paintComponent(g);
            }

            @Override
            public Cursor getCursor() {
                return Cursor.getPredefinedCursor(Cursor.TEXT_CURSOR);
            }
        };
        field.setOpaque(false);
        field.setFont(Theme.FONT_REGULAR);
        field.setForeground(Theme.STARDUST);
        field.setCaretColor(Theme.COMET);
        field.setCursor(Cursor.getPredefinedCursor(Cursor.TEXT_CURSOR));
        field.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
        field.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override
            public void focusGained(java.awt.event.FocusEvent e) {
                field.repaint();
            }

            @Override
            public void focusLost(java.awt.event.FocusEvent e) {
                field.setSelectionStart(0);
                field.setSelectionEnd(0);
                field.repaint();
            }
        });
        return field;
    }

    public static JButton createButton(String text, boolean primary) {
        JButton btn = new JButton(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Color bg = primary
                        ? (getModel().isRollover() ? Theme.TAIL : Theme.COMET)
                        : (getModel().isRollover() ? Theme.CRATER : Theme.NEBULA);
                g2.setColor(bg);
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 8, 8));
                if (!primary) {
                    g2.setColor(Theme.BORDER);
                    g2.draw(new RoundRectangle2D.Float(0, 0, getWidth() - 1, getHeight() - 1, 8, 8));
                }
                g2.setColor(primary ? Color.WHITE : Theme.STARDUST);
                g2.setFont(Theme.FONT_REGULAR);
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(getText(),
                        (getWidth() - fm.stringWidth(getText())) / 2,
                        (getHeight() + fm.getAscent() - fm.getDescent()) / 2);
                g2.dispose();
            }
        };
        btn.setBorderPainted(false);
        btn.setContentAreaFilled(false);
        btn.setFocusPainted(false);
        btn.setFocusable(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setPreferredSize(new Dimension(primary ? 110 : 90, 36));
        btn.setFont(Theme.FONT_REGULAR);
        return btn;
    }

    public static void show(JDialog dialog, JPanel content, JButton[] buttons) {
        JPanel root = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Theme.NEBULA);
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 16, 16));
                g2.setColor(Theme.BORDER);
                g2.draw(new RoundRectangle2D.Float(0, 0, getWidth() - 1, getHeight() - 1, 16, 16));
                g2.dispose();
            }
        };
        root.setOpaque(false);

        JLabel titleLbl = new JLabel(dialog.getTitle());
        titleLbl.setFont(Theme.FONT_BOLD.deriveFont(14f));
        titleLbl.setForeground(Theme.STARDUST);
        titleLbl.setBorder(new EmptyBorder(16, 24, 0, 24));

        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 12));
        btnRow.setOpaque(false);
        btnRow.setBorder(new EmptyBorder(0, 24, 8, 24));
        for (JButton b : buttons) btnRow.add(b);

        root.add(titleLbl, BorderLayout.NORTH);
        root.add(content, BorderLayout.CENTER);
        root.add(btnRow, BorderLayout.SOUTH);

        dialog.setContentPane(root);
        dialog.pack();
        dialog.setMinimumSize(new Dimension(340, dialog.getHeight()));

        Window owner = dialog.getOwner();
        if (owner != null && owner.isVisible()) {
            Point ownerLoc = owner.getLocation();
            Dimension ownerSize = owner.getSize();
            Dimension dlgSize = dialog.getSize();
            dialog.setLocation(
                    ownerLoc.x + (ownerSize.width - dlgSize.width) / 2,
                    ownerLoc.y + (ownerSize.height - dlgSize.height) / 2
            );
        } else {
            dialog.setLocationRelativeTo(null);
        }

        dialog.getRootPane().registerKeyboardAction(
                e -> dialog.dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);

        SwingUtilities.invokeLater(() -> findFirstField(root).ifPresent(c -> {
            c.requestFocusInWindow();
            if (c instanceof JTextField f) f.selectAll();
        }));

        dialog.setVisible(true);
    }

    private static Optional<Component> findFirstField(Container container) {
        for (Component c : container.getComponents()) {
            if (c instanceof JTextField) return Optional.of(c);
            if (c instanceof Container sub) {
                Optional<Component> found = findFirstField(sub);
                if (found.isPresent()) return found;
            }
        }
        return Optional.empty();
    }
}