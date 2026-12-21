package zvezdo4et.cometbrowser.controller;

import zvezdo4et.cometbrowser.service.DownloadManager;
import zvezdo4et.cometbrowser.service.DownloadManager.DownloadEntry;
import zvezdo4et.cometbrowser.util.CometScrollBarUI;
import zvezdo4et.cometbrowser.util.Theme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.RoundRectangle2D;
import java.util.IdentityHashMap;
import java.util.Map;

public class DownloadsPanel extends JDialog {

    private static final int WIDTH = 464;
    private static final int HEADER_H = 44, FOOTER_H = 44, MIN_LIST_H = 90;

    private final Component anchor;
    private final Map<DownloadEntry, Row> rows = new IdentityHashMap<>();
    private final ListPanel list = new ListPanel();
    private final JScrollPane scroll;
    private final Runnable listener = () -> SwingUtilities.invokeLater(this::sync);
    private final AWTEventListener outsideClick = this::onAwtEvent;
    private Timer autoHide;
    private boolean userEngaged = false;

    public DownloadsPanel(Frame owner, Component anchor) {
        super(owner, "Загрузки", false);
        this.anchor = anchor;
        setUndecorated(true);
        setBackground(new Color(0, 0, 0, 0));
        setFocusableWindowState(true);

        JPanel root = new JPanel(new BorderLayout()) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Theme.colors().NEBULA);
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 14, 14));
                g2.setColor(Theme.colors().BORDER);
                g2.draw(new RoundRectangle2D.Float(0, 0, getWidth() - 1, getHeight() - 1, 14, 14));
                g2.dispose();
            }
        };
        root.setOpaque(false);

        JLabel title = new JLabel("Загрузки");
        title.setFont(Theme.FONT_BOLD);
        title.setForeground(Theme.colors().STARDUST);
        title.setBorder(new EmptyBorder(14, 18, 6, 18));
        title.setPreferredSize(new Dimension(0, HEADER_H));
        root.add(title, BorderLayout.NORTH);

        list.setOpaque(false);
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        list.setBorder(new EmptyBorder(4, 12, 4, 12));

        scroll = new JScrollPane(list, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);   // горизонтальной прокрутки нет — ширина по окну
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(null);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        CometScrollBarUI.apply(scroll.getVerticalScrollBar(), 8);
        root.add(scroll, BorderLayout.CENTER);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 8));
        footer.setOpaque(false);
        footer.setPreferredSize(new Dimension(0, FOOTER_H));
        JButton openFolder = flatBtn("Открыть папку");
        openFolder.addActionListener(e -> DownloadManager.getInstance().openDownloadsFolder());
        footer.add(openFolder);
        root.add(footer, BorderLayout.SOUTH);
        setContentPane(root);

        getRootPane().registerKeyboardAction(e -> dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);

        // 1) потеря фокуса — клик по сайту (нативное окно WebView2) или в другое приложение
        addWindowFocusListener(new WindowAdapter() {
            @Override public void windowLostFocus(WindowEvent e) {
                // небольшая задержка, чтобы не закрыться из-за внутренней смены фокуса
                Timer t = new Timer(80, ev -> { if (!isActive()) dispose(); });
                t.setRepeats(false);
                t.start();
            }
        });
        // 2) клик в любом Swing-компоненте главного окна
        Toolkit.getDefaultToolkit().addAWTEventListener(outsideClick, AWTEvent.MOUSE_EVENT_MASK);

        DownloadManager.getInstance().addListener(listener);   // ОДИН объект — его же и удаляем
        sync();
        layoutAndPosition();
    }

    /** Режим «показать на несколько секунд, как Chrome при старте загрузки». */
    public void peek(int millis) {
        autoHide = new Timer(millis, e -> {
            if (userEngaged || isPointerInside()) { autoHide.restart(); return; }   // мышь над панелью — не закрываем
            dispose();
        });
        autoHide.setRepeats(false);
        autoHide.start();
    }

    private boolean isPointerInside() {
        PointerInfo pi = MouseInfo.getPointerInfo();
        return pi != null && getBounds().contains(pi.getLocation());
    }

    private void onAwtEvent(AWTEvent ev) {
        if (!(ev instanceof MouseEvent me) || me.getID() != MouseEvent.MOUSE_PRESSED) return;
        Object src = me.getSource();
        if (src instanceof Component c) {
            if (SwingUtilities.getWindowAncestor(c) == this) { userEngaged = true; return; }  // клик внутри — не закрывать авто
            if (c == anchor) return;                    // кнопку-якорь обрабатывает MainWindow (toggle)
        }
        dispose();
    }

    @Override
    public void dispose() {
        Toolkit.getDefaultToolkit().removeAWTEventListener(outsideClick);
        DownloadManager.getInstance().removeListener(listener);
        if (autoHide != null) autoHide.stop();
        super.dispose();
    }

    /** Синхронизирует строки со списком загрузок. Существующие строки только обновляются. */
    private void sync() {
        boolean structure = false;
        var current = DownloadManager.getInstance().getDownloads();
        if (rows.size() != current.size() || (current.isEmpty() && list.getComponentCount() == 0)) {
            structure = true;
            list.removeAll();
            rows.clear();
            if (current.isEmpty()) {
                JLabel empty = new JLabel("Нет загрузок");
                empty.setForeground(Theme.colors().DIM);
                empty.setFont(Theme.FONT_REGULAR);
                empty.setBorder(new EmptyBorder(24, 6, 24, 6));
                list.add(empty);
            }
            for (DownloadEntry e : current) {
                Row r = new Row(e);
                rows.put(e, r);
                list.add(r);
                list.add(Box.createVerticalStrut(4));
            }
        }
        for (Map.Entry<DownloadEntry, Row> en : rows.entrySet()) en.getValue().update();
        if (structure) {
            list.revalidate();
            layoutAndPosition();
        }
        list.repaint();
    }

    private void layoutAndPosition() {
        Window owner = getOwner();
        Rectangle screen = (owner != null ? owner.getGraphicsConfiguration() : getGraphicsConfiguration()).getBounds();
        int maxH = Math.max(220, Math.min(480, screen.height - 140));     // НЕ вылезаем за экран
        int listH = list.getPreferredSize().height + 8;
        int h = HEADER_H + FOOTER_H + Math.max(MIN_LIST_H, listH);
        h = Math.min(h, maxH);
        setSize(WIDTH, h);
        position();
    }

    private void position() {
        Point p;
        try {
            Point a = anchor.getLocationOnScreen();
            p = new Point(a.x + anchor.getWidth() - getWidth(), a.y + anchor.getHeight() + 6);
        } catch (IllegalComponentStateException ex) {
            setLocationRelativeTo(getOwner());
            return;
        }
        Rectangle b = (getOwner() != null ? getOwner().getBounds() : new Rectangle(0, 0, 1280, 800));
        p.x = Math.max(b.x + 6, Math.min(p.x, b.x + b.width - getWidth() - 6));
        p.y = Math.max(b.y + 6, Math.min(p.y, b.y + b.height - getHeight() - 6));
        setLocation(p);
    }

    // ---------- строка загрузки ----------
    private class Row extends JPanel {
        private final DownloadEntry e;
        private final JLabel name = new JLabel();
        private final JLabel status = new JLabel();
        private final JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        private int percent = -2;
        private boolean finished;

        Row(DownloadEntry e) {
            this.e = e;
            setOpaque(false);
            setLayout(new BorderLayout(8, 4));
            setBorder(new EmptyBorder(8, 8, 8, 8));
            setAlignmentX(LEFT_ALIGNMENT);

            name.setFont(Theme.FONT_REGULAR);
            name.setForeground(Theme.colors().STARDUST);
            name.putClientProperty("html.disable", true);
            name.setText(e.filename);
            status.setFont(Theme.FONT_SMALL);
            status.setForeground(Theme.colors().DIM);

            JPanel info = new JPanel();
            info.setOpaque(false);
            info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));
            info.add(name);
            info.add(Box.createVerticalStrut(3));
            info.add(status);
            add(info, BorderLayout.CENTER);

            actions.setOpaque(false);
            actions.setBorder(new EmptyBorder(3, 0, 3, 0));
            JButton open = flatBtn("Открыть");
            open.setPreferredSize(new Dimension(84, 28));
            open.addActionListener(ev -> DownloadManager.getInstance().openFile(e));
            actions.add(open);
            JButton folder = flatBtn("", true);
            folder.setPreferredSize(new Dimension(32, 28));
            folder.setToolTipText("Показать в папке");
            folder.getAccessibleContext().setAccessibleName("Показать в папке");
            folder.addActionListener(ev -> {
                if (!DownloadManager.getInstance().revealFile(e)) {
                    status.setForeground(Theme.colors().ALERT);
                    status.setText("Папка недоступна");
                }
            });
            actions.add(folder);
            actions.setVisible(false);
            add(actions, BorderLayout.EAST);

            add(new ProgressStrip(), BorderLayout.SOUTH);
            name.setToolTipText(e.filename);
            name.setMinimumSize(new Dimension(0, name.getPreferredSize().height));
        }

        @Override public Dimension getMaximumSize() {
            return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
        }

        @Override public Dimension getMinimumSize() {
            return new Dimension(0, getPreferredSize().height);
        }

        void update() {
            percent = e.getPercent();
            if (e.failed) {
                status.setForeground(Theme.colors().ALERT);
                status.setText("Ошибка: " + e.error);
            } else if (e.done) {
                status.setForeground(Theme.colors().DIM);
                status.setText("Готово — " + fmt(Math.max(e.bytesReceived, e.totalBytes)));
            } else if (percent >= 0) {
                String eta = e.eta();
                status.setText(percent + "% · " + fmt(e.bytesReceived) + " из " + fmt(e.totalBytes)
                        + (e.speedBps > 1 ? " · " + fmt((long) e.speedBps) + "/с" : "")
                        + (eta.isEmpty() ? "" : " · осталось " + eta));
            } else {
                status.setText("Загрузка… " + fmt(e.bytesReceived));
            }
            status.setToolTipText(status.getText());
            if (!status.isMinimumSizeSet()) status.setMinimumSize(new Dimension(0, status.getPreferredSize().height));
            boolean nowFinished = e.done && !e.failed;
            if (nowFinished != finished) { finished = nowFinished; actions.setVisible(finished); revalidate(); }
            repaint();
        }

        private class ProgressStrip extends JComponent {
            ProgressStrip() { setPreferredSize(new Dimension(0, 4)); }
            @Override protected void paintComponent(Graphics g) {
                if (e.done || e.failed) return;                 // у завершённых полосы нет
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setColor(Theme.colors().CRATER);
                g2.fillRoundRect(0, 0, getWidth(), 4, 4, 4);
                g2.setColor(Theme.colors().COMET);
                if (percent >= 0) {
                    g2.fillRoundRect(0, 0, getWidth() * percent / 100, 4, 4, 4);
                } else {                                          // неизвестный размер — бегущий отрезок
                    int w = getWidth() / 4;
                    int x = (int) ((System.currentTimeMillis() / 6) % (getWidth() + w)) - w;
                    g2.fillRoundRect(Math.max(0, x), 0, Math.min(w, getWidth() - Math.max(0, x)), 4, 4, 4);
                }
                g2.dispose();
            }
        }
    }

    // Панель, ширина которой всегда равна ширине окна просмотра — так нет горизонтального вылезания
    private static class ListPanel extends JPanel implements Scrollable {
        public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 16; }
        public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return Math.max(32, r.height - 24); }
        public boolean getScrollableTracksViewportWidth() { return true; }
        public boolean getScrollableTracksViewportHeight() { return false; }
    }

    private static String fmt(long bytes) {
        if (bytes < 0) return "?";
        if (bytes < 1024) return bytes + " Б";
        if (bytes < 1024 * 1024) return String.format("%.1f КБ", bytes / 1024.0);
        if (bytes < 1024L * 1024 * 1024) return String.format("%.1f МБ", bytes / (1024.0 * 1024.0));
        return String.format("%.2f ГБ", bytes / (1024.0 * 1024.0 * 1024.0));
    }

    private static JButton flatBtn(String text) {
        return flatBtn(text, false);
    }

    private static JButton flatBtn(String text, boolean folderIcon) {
        JButton btn = new JButton(text) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(getModel().isRollover() || hasFocus() ? Theme.colors().CRATER : Theme.colors().NEBULA);
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 8, 8));
                g2.setColor(Theme.colors().BORDER);
                g2.draw(new RoundRectangle2D.Float(0, 0, getWidth() - 1, getHeight() - 1, 8, 8));
                g2.setColor(Theme.colors().STARDUST);
                if (folderIcon) {
                    g2.translate((getWidth() - 18) / 2, (getHeight() - 16) / 2);
                    g2.setColor(getModel().isRollover() ? Theme.colors().COMET : Theme.colors().STARDUST);
                    g2.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    var folder = new java.awt.geom.Path2D.Float();
                    folder.moveTo(1, 13);
                    folder.lineTo(1, 3);
                    folder.quadTo(1, 1, 3, 1);
                    folder.lineTo(7, 1);
                    folder.lineTo(9, 3.5);
                    folder.lineTo(15, 3.5);
                    folder.quadTo(17, 3.5, 17, 5.5);
                    folder.lineTo(17, 13);
                    folder.quadTo(17, 15, 15, 15);
                    folder.lineTo(3, 15);
                    folder.quadTo(1, 15, 1, 13);
                    folder.closePath();
                    g2.draw(folder);
                    g2.drawLine(1, 6, 17, 6);
                    g2.dispose();
                    return;
                }
                g2.setFont(Theme.FONT_REGULAR);
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(getText(), (getWidth() - fm.stringWidth(getText())) / 2,
                        (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
                g2.dispose();
            }
        };
        btn.setBorderPainted(false);
        btn.setContentAreaFilled(false);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setPreferredSize(new Dimension(120, 28));
        return btn;
    }
}
