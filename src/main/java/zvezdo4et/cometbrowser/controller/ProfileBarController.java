package zvezdo4et.cometbrowser.controller;

import zvezdo4et.cometbrowser.model.BrowserProfile;
import zvezdo4et.cometbrowser.service.ProfileManager;
import zvezdo4et.cometbrowser.util.CometScrollBarUI;
import zvezdo4et.cometbrowser.util.Theme;
import zvezdo4et.cometbrowser.util.UiDialogs;
import zvezdo4et.cometbrowser.util.UiKit;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class ProfileBarController {

    private static final String ICON_CLOSE_TAB = "\u2715";


    private final JPanel profileBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 6));
    private final JScrollPane scrollPane;
    private final Window dialogOwner;
    private final Consumer<String> onProfileSelected;
    private final Consumer<BrowserProfile> onProfileCreated;
    private final Consumer<BrowserProfile> onProfileDeleteRequested;
    private final Consumer<BrowserProfile> onProfileRenamed;

    private String selectedProfileId;

    public ProfileBarController(Window dialogOwner,
                                Consumer<String> onProfileSelected,
                                Consumer<BrowserProfile> onProfileCreated,
                                Consumer<BrowserProfile> onProfileDeleteRequested,
                                Consumer<BrowserProfile> onProfileRenamed) {
        this.dialogOwner = dialogOwner;
        this.onProfileSelected = onProfileSelected;
        this.onProfileCreated = onProfileCreated;
        this.onProfileDeleteRequested = onProfileDeleteRequested;
        this.onProfileRenamed = onProfileRenamed;

        profileBar.setOpaque(false);
        scrollPane = new JScrollPane(profileBar,
                JScrollPane.VERTICAL_SCROLLBAR_NEVER,
                JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        scrollPane.setOpaque(false);
        scrollPane.getViewport().setOpaque(false);
        scrollPane.setBorder(null);
        CometScrollBarUI.apply(scrollPane.getHorizontalScrollBar(), 6);
        scrollPane.addMouseWheelListener(e -> {
            JScrollBar h = scrollPane.getHorizontalScrollBar();
            h.setValue(h.getValue() + e.getWheelRotation() * 24);
        });
    }

    public JComponent getView() {
        return scrollPane;
    }

    public String getSelectedProfileId() {
        return selectedProfileId;
    }

    public void setSelectedProfileId(String profileId) {
        this.selectedProfileId = profileId;
        for (Component c : profileBar.getComponents()) c.repaint();
    }

    public void rebuild() {
        profileBar.removeAll();

        List<BrowserProfile> profiles = ProfileManager.getInstance().getAllProfiles();
        for (BrowserProfile profile : profiles) {
            profileBar.add(buildProfileButton(profile));
        }

        JButton addBtn = makeTextButton("+ Орбита");
        addBtn.addActionListener(e -> showAddProfileDialog());
        profileBar.add(addBtn);

        if (!profiles.isEmpty() && selectedProfileId == null) {
            selectedProfileId = profiles.get(0).getId();
        }

        profileBar.revalidate();
        profileBar.repaint();

        installDragSupport();
    }

    private void installDragSupport() {
        for (Component c : profileBar.getComponents()) {
            if (!(c instanceof JPanel profileBtn)) continue;
            Object pid = profileBtn.getClientProperty("profileId");
            if (pid == null) continue;

            MouseAdapter dragAdapter = new MouseAdapter() {
                private Point pressPoint;
                private boolean dragging = false;

                @Override
                public void mousePressed(MouseEvent e) {
                    Point local = SwingUtilities.convertPoint((Component) e.getSource(), e.getPoint(), profileBtn);
                    if (SwingUtilities.getDeepestComponentAt(profileBtn, local.x, local.y) instanceof JButton) return;
                    pressPoint = SwingUtilities.convertPoint((Component) e.getSource(), e.getPoint(), profileBar);
                    dragging = false;
                }

                @Override
                public void mouseDragged(MouseEvent e) {
                    if (pressPoint == null) return;
                    Point p = SwingUtilities.convertPoint((Component) e.getSource(), e.getPoint(), profileBar);
                    if (!dragging && Math.abs(p.x - pressPoint.x) > 6) dragging = true;
                    if (dragging) {
                        profileBtn.putClientProperty("dragging", true);
                        int insertIdx = getProfileInsertIndex(p.x);
                        int currentIdx = getProfileComponentIndex(profileBtn);
                        Component[] comps = profileBar.getComponents();
                        int addBtnIdx = comps.length - 1;
                        if (insertIdx > addBtnIdx) insertIdx = addBtnIdx;
                        if (insertIdx >= 0 && insertIdx != currentIdx && insertIdx != currentIdx + 1) {
                            profileBar.remove(profileBtn);
                            int target = insertIdx > currentIdx ? insertIdx - 1 : insertIdx;
                            if (target >= addBtnIdx) target = addBtnIdx - 1;
                            profileBar.add(profileBtn, target);
                            profileBar.revalidate();
                            profileBar.repaint();
                        } else {
                            profileBar.repaint();
                        }
                    }
                }

                @Override
                public void mouseReleased(MouseEvent e) {
                    if (dragging) {
                        profileBtn.putClientProperty("dragging", false);
                        profileBar.repaint();
                        saveProfileOrder();
                    } else {
                        Point pInBtn = SwingUtilities.convertPoint((Component) e.getSource(), e.getPoint(), profileBtn);
                        Component deepest = SwingUtilities.getDeepestComponentAt(profileBtn, pInBtn.x, pInBtn.y);
                        if (deepest instanceof JButton) {
                            dragging = false;
                            pressPoint = null;
                            return;
                        }
                        if (SwingUtilities.isLeftMouseButton(e)) {
                            String profileId = (String) profileBtn.getClientProperty("profileId");
                            if (profileId != null && !profileId.equals(selectedProfileId)) {
                                selectedProfileId = profileId;
                                for (Component c : profileBar.getComponents()) c.repaint();
                                onProfileSelected.accept(profileId);
                            }
                        }
                    }
                    dragging = false;
                    pressPoint = null;
                }

                @Override
                public void mouseClicked(MouseEvent e) {
                    if (dragging) return;
                    Point pInBtn = SwingUtilities.convertPoint((Component) e.getSource(), e.getPoint(), profileBtn);
                    Component deepest = SwingUtilities.getDeepestComponentAt(profileBtn, pInBtn.x, pInBtn.y);
                    if (deepest instanceof JButton) return;
                    if (e.getClickCount() >= 2) {
                        String profileId = (String) profileBtn.getClientProperty("profileId");
                        if (profileId != null) {
                            BrowserProfile profile = ProfileManager.getInstance().getProfile(profileId);
                            if (profile != null) showRenameProfileDialog(profile);
                        }
                    }
                }

                private int getProfileComponentIndex(Component comp) {
                    Component[] comps = profileBar.getComponents();
                    for (int i = 0; i < comps.length; i++) if (comps[i] == comp) return i;
                    return -1;
                }

                private int getProfileInsertIndex(int x) {
                    Component[] comps = profileBar.getComponents();
                    for (int i = 0; i < comps.length; i++) {
                        Rectangle b = comps[i].getBounds();
                        if (x < b.x + b.width / 2) return i;
                    }
                    return comps.length;
                }
            };

            attachDragListenerRecursively(profileBtn, dragAdapter);
        }
    }

    private void attachDragListenerRecursively(Component c, MouseAdapter adapter) {
        if (c instanceof JButton) return;
        c.addMouseListener(adapter);
        c.addMouseMotionListener(adapter);
        if (c instanceof Container container)
            for (Component child : container.getComponents())
                attachDragListenerRecursively(child, adapter);
    }

    private void saveProfileOrder() {
        List<String> orderedIds = new ArrayList<>();
        for (Component c : profileBar.getComponents()) {
            if (c instanceof JPanel panel) {
                Object pid = panel.getClientProperty("profileId");
                if (pid instanceof String id) orderedIds.add(id);
            }
        }
        if (!orderedIds.isEmpty()) ProfileManager.getInstance().reorderProfiles(orderedIds);
    }

    private JPanel buildProfileButton(BrowserProfile profile) {
        JPanel btn = new JPanel(new BorderLayout(4, 0)) {
            boolean hovered = false;

            {
                addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseEntered(MouseEvent e) {
                        hovered = true;
                        repaint();
                    }

                    @Override
                    public void mouseExited(MouseEvent e) {
                        Point p = e.getPoint();
                        SwingUtilities.convertPointToScreen(p, (Component) e.getSource());
                        try {
                            Point loc = getLocationOnScreen();
                            if (!new Rectangle(loc.x, loc.y, getWidth(), getHeight()).contains(p)) {
                                hovered = false;
                                repaint();
                            }
                        } catch (IllegalComponentStateException ex) {
                            hovered = false;
                        }
                    }
                });
            }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                boolean isDragging = Boolean.TRUE.equals(getClientProperty("dragging"));
                Color bg = (isDragging || profile.getId().equals(selectedProfileId)) ? Theme.colors().ACTIVE_BG
                        : hovered ? Theme.colors().CRATER : Theme.colors().NEBULA;
                g2.setColor(bg);
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 18, 18));
                if (isDragging) {
                    g2.setColor(Theme.colors().TAIL);
                    g2.setStroke(new BasicStroke(1.5f));
                    g2.draw(new RoundRectangle2D.Float(0, 0, getWidth() - 1, getHeight() - 1, 18, 18));
                } else if (profile.getId().equals(selectedProfileId)) {
                    g2.setColor(Theme.colors().COMET);
                    g2.draw(new RoundRectangle2D.Float(0, 0, getWidth() - 1, getHeight() - 1, 18, 18));
                }
                g2.dispose();
            }
        };
        btn.setOpaque(false);
        btn.setBorder(new EmptyBorder(4, 10, 4, 8));
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        Color dotColor;
        try {
            dotColor = Color.decode(profile.getAvatarColor());
        } catch (Exception ex) {
            dotColor = Theme.colors().COMET;
        }

        JPanel dot = UiKit.makeDot(dotColor);
        JLabel nameLbl = new JLabel();
        nameLbl.putClientProperty("html.disable", true);
        nameLbl.setText(profile.getName());
        nameLbl.setFont(Theme.FONT_REGULAR);
        nameLbl.setForeground(Theme.colors().STARDUST);
        nameLbl.setToolTipText("Орбита «" + profile.getName() + "» · Двойной клик — переименовать");
        Dimension textSize = nameLbl.getPreferredSize();
        if (textSize.width > 168) nameLbl.setPreferredSize(new Dimension(168, textSize.height));
        nameLbl.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        JButton deleteBtn = new JButton(ICON_CLOSE_TAB) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(getModel().isRollover() ? Theme.colors().ALERT : Theme.colors().DIM);
                g2.setFont(Theme.FONT_ICON_SMALL);
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(getText(),
                        (getWidth() - fm.stringWidth(getText())) / 2,
                        (getHeight() + fm.getAscent() - fm.getDescent()) / 2);
                g2.dispose();
            }
        };
        deleteBtn.setPreferredSize(new Dimension(18, 18));
        deleteBtn.setBorderPainted(false);
        deleteBtn.setContentAreaFilled(false);
        deleteBtn.setFocusPainted(false);
        deleteBtn.setFocusable(false);
        deleteBtn.setVisible(false);
        deleteBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        deleteBtn.setToolTipText("Удалить орбиту «" + profile.getName() + "»…");
        deleteBtn.getAccessibleContext().setAccessibleName(deleteBtn.getToolTipText());
        deleteBtn.addActionListener(e -> onProfileDeleteRequested.accept(profile));

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        left.setOpaque(false);
        left.add(dot);
        left.add(nameLbl);

        btn.add(left, BorderLayout.CENTER);
        // Keep adjacent orbits stationary when the delete action appears.
        JPanel slot = new JPanel(new BorderLayout());
        slot.setOpaque(false);
        slot.setPreferredSize(new Dimension(18, 18));
        slot.add(deleteBtn);
        btn.add(slot, BorderLayout.EAST);

        MouseAdapter hoverListener = new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                deleteBtn.setVisible(ProfileManager.getInstance().getAllProfiles().size() > 1);
                btn.repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                Point p = e.getPoint();
                SwingUtilities.convertPointToScreen(p, (Component) e.getSource());
                try {
                    Point loc = btn.getLocationOnScreen();
                    if (!new Rectangle(loc.x, loc.y, btn.getWidth(), btn.getHeight()).contains(p)) {
                        deleteBtn.setVisible(false);
                        btn.repaint();
                    }
                } catch (IllegalComponentStateException ex) {
                    deleteBtn.setVisible(false);
                }
            }
        };
        btn.addMouseListener(hoverListener);
        slot.addMouseListener(hoverListener);
        left.addMouseListener(hoverListener);
        dot.addMouseListener(hoverListener);
        nameLbl.addMouseListener(hoverListener);
        deleteBtn.addMouseListener(hoverListener);

        btn.putClientProperty("profileId", profile.getId());
        return btn;
    }

    private JButton makeTextButton(String text) {
        JButton btn = new JButton(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(getModel().isRollover() ? Theme.colors().CRATER : Theme.colors().NEBULA);
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 18, 18));
                g2.setColor(Theme.colors().DIM);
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
        btn.setFont(Theme.FONT_REGULAR);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    private void showAddProfileDialog() {
        JDialog dialog = UiDialogs.createDialog(dialogOwner, "Новая орбита");
        JTextField field = UiDialogs.createField("");

        JPanel content = new JPanel();
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setOpaque(false);
        content.setBorder(new EmptyBorder(16, 24, 8, 24));

        JLabel lbl = new JLabel("Название орбиты");
        lbl.setForeground(Theme.colors().DIM);
        lbl.setFont(Theme.FONT_SMALL);
        lbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        content.add(lbl);
        content.add(Box.createVerticalStrut(6));
        field.setAlignmentX(Component.LEFT_ALIGNMENT);
        field.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        content.add(field);

        JButton addBtn = UiDialogs.createButton("Создать", true);
        JButton cancelBtn = UiDialogs.createButton("Отмена", false);

        addBtn.addActionListener(e -> {
            String name = field.getText().trim();
            if (!name.isBlank()) {
                BrowserProfile profile = ProfileManager.getInstance().createProfile(name);
                rebuild();
                selectedProfileId = profile.getId();
                for (Component c : profileBar.getComponents()) c.repaint();
                onProfileCreated.accept(profile);
            }
            dialog.dispose();
        });
        cancelBtn.addActionListener(e -> dialog.dispose());
        field.addActionListener(e -> addBtn.doClick());

        UiDialogs.show(dialog, content, new JButton[]{addBtn, cancelBtn});
    }

    private void showRenameProfileDialog(BrowserProfile profile) {
        JDialog dialog = UiDialogs.createDialog(dialogOwner, "Переименовать орбиту");
        JTextField field = UiDialogs.createField(profile.getName());

        JPanel content = new JPanel();
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setOpaque(false);
        content.setBorder(new EmptyBorder(16, 24, 8, 24));

        JLabel lbl = new JLabel("Новое название");
        lbl.setForeground(Theme.colors().DIM);
        lbl.setFont(Theme.FONT_SMALL);
        lbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        content.add(lbl);
        content.add(Box.createVerticalStrut(6));
        field.setAlignmentX(Component.LEFT_ALIGNMENT);
        field.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        content.add(field);

        JButton saveBtn = UiDialogs.createButton("Сохранить", true);
        JButton cancelBtn = UiDialogs.createButton("Отмена", false);

        saveBtn.addActionListener(e -> {
            String name = field.getText().trim();
            if (!name.isBlank() && !name.equals(profile.getName())) {
                ProfileManager.getInstance().renameProfile(profile.getId(), name);
                rebuild();
                onProfileRenamed.accept(profile);
            }
            dialog.dispose();
        });
        cancelBtn.addActionListener(e -> dialog.dispose());
        field.addActionListener(e -> saveBtn.doClick());

        UiDialogs.show(dialog, content, new JButton[]{saveBtn, cancelBtn});
    }
}