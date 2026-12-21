package zvezdo4et.cometbrowser.controller;

import zvezdo4et.cometbrowser.UpdateChecker;
import zvezdo4et.cometbrowser.native_.GpuDetector;
import zvezdo4et.cometbrowser.service.SettingsManager;
import zvezdo4et.cometbrowser.util.Theme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.io.File;
import java.util.logging.Logger;

public class SettingsDialog extends JDialog {

    private static final Logger LOG = Logger.getLogger(SettingsDialog.class.getName());

    private final Theme.Palette initialTheme = Theme.colors();
    private boolean saved;

    @Override public void dispose() {
        if (!saved) Theme.apply(initialTheme);
        super.dispose();
    }

    private JToggleButton themeChoice(Theme.Palette palette) {
        JToggleButton choice = new JToggleButton(palette.label) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int w = getWidth(), h = getHeight();
                g2.setColor(palette.VOID);
                g2.fillRoundRect(0, 0, w, h, 18, 18);
                g2.setColor(isSelected() ? palette.COMET
                        : (hasFocus() || getModel().isRollover()) ? palette.DIM : palette.BORDER);
                g2.setStroke(new BasicStroke(isSelected() || hasFocus() ? 2f : 1f));
                g2.drawRoundRect(1, 1, w - 3, h - 3, 17, 17);
                g2.setPaint(new GradientPaint(14, 8, palette.TAIL, 42, 38, palette.COMET));
                g2.fillOval(15, h / 2 - 11, 22, 22);
                if (palette == Theme.Palette.MIDNIGHT) {
                    g2.setColor(palette.VOID);
                    g2.fillOval(22, h / 2 - 14, 19, 19);
                } else {
                    g2.setColor(palette.VOID);
                    g2.fillRect(14, h / 2 + 3, 25, 2);
                    g2.fillRect(14, h / 2 + 7, 25, 2);
                }
                g2.setFont(Theme.FONT_BOLD);
                g2.setColor(palette.STARDUST);
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(getText(), 49, (h + fm.getAscent() - fm.getDescent()) / 2);
                g2.setColor(isSelected() ? palette.COMET : palette.BORDER);
                g2.drawOval(w - 30, h / 2 - 7, 14, 14);
                if (isSelected()) g2.fillOval(w - 26, h / 2 - 3, 7, 7);
                g2.dispose();
            }
        };
        choice.setSelected(palette == initialTheme);
        choice.setOpaque(false);
        choice.setBorderPainted(false);
        choice.setContentAreaFilled(false);
        choice.setPreferredSize(new Dimension(194, 48));
        choice.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        choice.addActionListener(e -> Theme.apply(palette));
        return choice;
    }

    public SettingsDialog(Frame owner) {
        super(owner, "Настройки", true);
        setUndecorated(true);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setBackground(new Color(0, 0, 0, 0));
        build();
        pack();
        setMinimumSize(new Dimension(460, getHeight()));
        setLocationRelativeTo(owner);
    }

    private void build() {
        JPanel root = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Theme.colors().NEBULA);
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 16, 16));
                g2.setColor(Theme.colors().BORDER);
                g2.draw(new RoundRectangle2D.Float(0, 0, getWidth() - 1, getHeight() - 1, 16, 16));
                g2.dispose();
            }
        };
        root.setOpaque(false);

        JLabel title = new JLabel("Настройки");
        title.setFont(Theme.FONT_BOLD.deriveFont(14f));
        title.setForeground(Theme.colors().STARDUST);
        title.setBorder(new EmptyBorder(16, 24, 0, 24));
        root.add(title, BorderLayout.NORTH);

        JPanel content = new JPanel() {
            @Override public Dimension getPreferredSize() {
                Dimension size = super.getPreferredSize();
                if (getParent() instanceof JViewport view && view.getExtentSize().width > 0) {
                    size.width = view.getExtentSize().width;
                }
                return size;
            }
        };
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setOpaque(false);
        content.setBorder(new EmptyBorder(16, 24, 8, 24));

        content.add(makeLabel("Тема оформления"));
        content.add(Box.createVerticalStrut(6));
        JPanel options = new JPanel(new GridLayout(1, 2, 10, 0));
        options.setAlignmentX(LEFT_ALIGNMENT);
        options.setOpaque(false);
        options.setMaximumSize(new Dimension(Integer.MAX_VALUE, 48));
        ButtonGroup themes = new ButtonGroup();
        for (Theme.Palette palette : Theme.Palette.values()) {
            JToggleButton choice = themeChoice(palette);
            themes.add(choice);
            options.add(choice);
        }
        content.add(options);
        content.add(Box.createVerticalStrut(16));

        JLabel dlLabel = makeLabel("Папка загрузок");
        content.add(dlLabel);
        content.add(Box.createVerticalStrut(4));

        JPanel dlRow = new JPanel(new BorderLayout(8, 0));
        dlRow.setOpaque(false);
        dlRow.setAlignmentX(LEFT_ALIGNMENT);
        dlRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));

        JTextField dlField = makeField(SettingsManager.getInstance().getDownloadsFolder());
        JButton dlBrowse = makeButton("Обзор", false);
        dlBrowse.setPreferredSize(new Dimension(80, 36));
        dlBrowse.addActionListener(e -> {
            JFileChooser fc = new JFileChooser(dlField.getText());
            fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
            if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                dlField.setText(fc.getSelectedFile().getAbsolutePath());
            }
        });
        dlRow.add(dlField, BorderLayout.CENTER);
        dlRow.add(dlBrowse, BorderLayout.EAST);
        content.add(dlRow);
        content.add(Box.createVerticalStrut(16));

        JLabel searchLabel = makeLabel("Поисковая система");
        content.add(searchLabel);
        content.add(Box.createVerticalStrut(4));

        String[] engines = {"google", "yandex", "duckduckgo", "bing"};
        JComboBox<String> engineBox = new JComboBox<>(engines);
        engineBox.setUI(new javax.swing.plaf.basic.BasicComboBoxUI() {
            @Override protected JButton createArrowButton() {
                JButton arrow = new JButton("▾");
                arrow.setForeground(Theme.colors().STARDUST);
                arrow.setBorder(null);
                arrow.setFont(Theme.FONT_ICON);
                arrow.setContentAreaFilled(false);
                return arrow;
            }
        });
        engineBox.setBorder(new EmptyBorder(4, 8, 4, 6));
        engineBox.setSelectedItem(SettingsManager.getInstance().getSearchEngine());
        engineBox.setFont(Theme.FONT_REGULAR);
        engineBox.setForeground(Theme.colors().STARDUST);
        engineBox.setBackground(Theme.colors().CRATER);
        engineBox.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        engineBox.setAlignmentX(LEFT_ALIGNMENT);
        content.add(engineBox);
        content.add(Box.createVerticalStrut(16));

        JLabel gpuLabel = makeLabel("Графика");
        content.add(gpuLabel);
        content.add(Box.createVerticalStrut(4));

        boolean hasDedicatedGpu = GpuDetector.hasDedicatedGpu();

        JCheckBox gpuCheck = new JCheckBox("Аппаратное ускорение на дискретной видеокарте");
        gpuCheck.setOpaque(false);
        gpuCheck.setForeground(hasDedicatedGpu ? Theme.colors().STARDUST : Theme.colors().DIM);
        gpuCheck.setFont(Theme.FONT_REGULAR);
        gpuCheck.setFocusPainted(false);
        gpuCheck.setAlignmentX(LEFT_ALIGNMENT);
        gpuCheck.setEnabled(hasDedicatedGpu);
        gpuCheck.setSelected(hasDedicatedGpu && SettingsManager.getInstance().isHardwareAccelerationEnabled());
        gpuCheck.setCursor(Cursor.getPredefinedCursor(
                hasDedicatedGpu ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
        content.add(gpuCheck);
        content.add(Box.createVerticalStrut(4));

        JLabel gpuNote = new JLabel(hasDedicatedGpu
                ? "Изменение применится после перезапуска браузера."
                : "Дискретная видеокарта не найдена. Работает встроенная графика.");
        gpuNote.setFont(Theme.FONT_SMALL);
        gpuNote.setForeground(Theme.colors().DIM);
        gpuNote.setAlignmentX(LEFT_ALIGNMENT);
        content.add(gpuNote);
        content.add(Box.createVerticalStrut(16));

        JLabel logsLabel = makeLabel("Папка журналов");
        content.add(logsLabel);
        content.add(Box.createVerticalStrut(4));

        String logsPath = zvezdo4et.cometbrowser.util.UserDataDirUtil.getAppDataDir()
                + File.separator + "logs";
        JLabel logsPath2 = new JLabel(logsPath);
        logsPath2.setToolTipText(logsPath);
        logsPath2.setFont(Theme.FONT_SMALL);
        int lineHeight = logsPath2.getPreferredSize().height;
        logsPath2.setMinimumSize(new Dimension(0, lineHeight));
        logsPath2.setPreferredSize(new Dimension(360, lineHeight));
        logsPath2.setMaximumSize(new Dimension(Integer.MAX_VALUE, lineHeight));
        logsPath2.setForeground(Theme.colors().DIM);
        logsPath2.setAlignmentX(LEFT_ALIGNMENT);
        content.add(logsPath2);

        JButton openLogs = makeButton("Открыть папку журналов", false);
        openLogs.setPreferredSize(new Dimension(208, 34));
        openLogs.setMaximumSize(new Dimension(208, 34));
        openLogs.setAlignmentX(LEFT_ALIGNMENT);
        openLogs.addActionListener(e -> {
            try {
                Desktop.getDesktop().open(new File(logsPath));
            } catch (Exception ex) {
                LOG.warning("Cannot open logs folder: " + ex.getMessage());
            }
        });
        content.add(Box.createVerticalStrut(6));
        content.add(openLogs);

        JScrollPane viewport = new JScrollPane(content, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        viewport.setBorder(null);
        viewport.setOpaque(false);
        viewport.getViewport().setOpaque(false);
        viewport.getVerticalScrollBar().setUnitIncrement(18);
        zvezdo4et.cometbrowser.util.CometScrollBarUI.apply(viewport.getVerticalScrollBar(), 7);
        Dimension size = content.getPreferredSize();
        Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        viewport.setPreferredSize(new Dimension(528,
                Math.min(size.height, Math.max(220, screen.height - 155))));
        root.add(viewport, BorderLayout.CENTER);

        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 12));
        btnRow.setOpaque(false);
        btnRow.setBorder(new EmptyBorder(0, 24, 8, 24));

        JButton save = makeButton("Сохранить", true);
        JButton cancel = makeButton("Отмена", false);

        save.addActionListener(e -> {
            SettingsManager.getInstance().setDownloadsFolder(dlField.getText().trim());
            SettingsManager.getInstance().setSearchEngine((String) engineBox.getSelectedItem());
            if (hasDedicatedGpu) {
                SettingsManager.getInstance().setHardwareAccelerationEnabled(gpuCheck.isSelected());
            }
            SettingsManager.getInstance().setThemeId(Theme.colors().name());
            saved = true;
            LOG.info("[SettingsDialog] Settings saved by user");
            dispose();
        });
        cancel.addActionListener(e -> dispose());

        JButton updates = makeButton("Проверить обновления", false);
        updates.setPreferredSize(new Dimension(185, 36));
        updates.addActionListener(e -> UpdateChecker.check(this, true));
        btnRow.add(updates);
        btnRow.add(cancel);
        btnRow.add(save);
        root.add(btnRow, BorderLayout.SOUTH);

        getRootPane().registerKeyboardAction(
                e2 -> dispose(),
                KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);

        setContentPane(root);
        attachDialogDrag(root);
    }

    /** Диалог недекорирован — перетаскиваем мышью за пустые области и подписи (поля/кнопки исключены). */
    private void attachDialogDrag(Component c) {
        MouseAdapter drag = new MouseAdapter() {
            private Point pressScreen;
            private Point pressOffset;

            @Override
            public void mousePressed(MouseEvent e) {
                if (!SwingUtilities.isLeftMouseButton(e)) return;
                pressScreen = e.getLocationOnScreen();
                Point loc = getLocation();
                pressOffset = new Point(pressScreen.x - loc.x, pressScreen.y - loc.y);
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (pressOffset == null) return;
                Point cur = e.getLocationOnScreen();
                setLocation(cur.x - pressOffset.x, cur.y - pressOffset.y);
            }
        };
        attachDragRecursively(c, drag);
    }

    private void attachDragRecursively(Component c, MouseAdapter drag) {
        if (c instanceof AbstractButton
                || c instanceof javax.swing.text.JTextComponent
                || c instanceof JComboBox
                || c instanceof JScrollBar) {
            return;
        }
        c.addMouseListener(drag);
        c.addMouseMotionListener(drag);
        if (c instanceof Container container) {
            for (Component child : container.getComponents()) {
                attachDragRecursively(child, drag);
            }
        }
    }

    private JLabel makeLabel(String text) {
        JLabel l = new JLabel(text);
        l.setForeground(Theme.colors().DIM);
        l.setFont(Theme.FONT_SMALL);
        l.setAlignmentX(LEFT_ALIGNMENT);
        return l;
    }

    private JTextField makeField(String text) {
        JTextField f = new JTextField(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(hasFocus() ? Theme.colors().NEBULA : Theme.colors().CRATER);
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 8, 8));
                g2.setColor(hasFocus() ? Theme.colors().COMET : Theme.colors().BORDER);
                g2.draw(new RoundRectangle2D.Float(0, 0, getWidth() - 1, getHeight() - 1, 8, 8));
                g2.dispose();
                super.paintComponent(g);
            }
        };
        f.setColumns(22);
        f.setOpaque(false);
        f.setFont(Theme.FONT_REGULAR);
        f.setForeground(Theme.colors().STARDUST);
        f.setCaretColor(Theme.colors().COMET);
        f.setCursor(Cursor.getPredefinedCursor(Cursor.TEXT_CURSOR));
        f.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
        f.setAlignmentX(LEFT_ALIGNMENT);
        return f;
    }

    private JButton makeButton(String text, boolean primary) {
        JButton btn = new JButton(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Color bg = primary
                        ? (getModel().isRollover() ? Theme.colors().TAIL : Theme.colors().COMET)
                        : (getModel().isRollover() ? Theme.colors().CRATER : Theme.colors().NEBULA);
                g2.setColor(bg);
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 8, 8));
                if (!primary) {
                    g2.setColor(Theme.colors().BORDER);
                    g2.draw(new RoundRectangle2D.Float(0, 0, getWidth() - 1, getHeight() - 1, 8, 8));
                }
                g2.setColor(primary ? Theme.colors().VOID : Theme.colors().STARDUST);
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
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setPreferredSize(new Dimension(primary ? 110 : 90, 36));
        btn.setFont(Theme.FONT_REGULAR);
        return btn;
    }
}