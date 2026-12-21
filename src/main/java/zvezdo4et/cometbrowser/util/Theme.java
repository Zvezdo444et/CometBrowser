package zvezdo4et.cometbrowser.util;

import java.awt.*;
import java.io.InputStream;
import java.util.logging.Logger;

public final class Theme {

    private static final Logger LOG = Logger.getLogger(Theme.class.getName());

    public enum Palette {
        MIDNIGHT("Полночь", 0x0B1020, 0x121B30, 0x1C2944, 0x304160, 0x84B9FF, 0xAB9BFF,
                0xEDF3FF, 0xA4B5D1, 0xFF8997, 0x422131, 0x203C67, 0x223E73),
        SUNSET("Закат", 0x1D1420, 0x2C202E, 0x412D3C, 0x624051, 0xFFB27A, 0xFF8C99,
                0xFFF2E9, 0xD7B5C4, 0xFF929F, 0x512433, 0x603542, 0x763A4B);

        public final String label;
        public final Color VOID, NEBULA, CRATER, BORDER, COMET, TAIL, STARDUST, DIM,
                ALERT, ALERT_BG, ACTIVE_BG, GLOW;

        Palette(String label, int base, int surface, int field, int border, int accent, int tail,
                int text, int muted, int alert, int danger, int active, int glow) {
            this.label = label;
            VOID = new Color(base);
            NEBULA = new Color(surface);
            CRATER = new Color(field);
            BORDER = new Color(border);
            COMET = new Color(accent);
            TAIL = new Color(tail);
            STARDUST = new Color(text);
            DIM = new Color(muted);
            ALERT = new Color(alert);
            ALERT_BG = new Color(danger);
            ACTIVE_BG = new Color(active);
            GLOW = new Color(glow);
        }

        public static Palette fromId(String id) {
            return SUNSET.name().equals(id) ? SUNSET : MIDNIGHT;
        }
    }

    private static Palette current = Palette.MIDNIGHT;
    public static final Color TRANSPARENT = new Color(0, 0, 0, 0);

    public static Palette colors() { return current; }

    /** Change chrome in place on the EDT. Never recreate WebView2 or the tab models. */
    public static void apply(Palette next) {
        if (next == current) return;
        Palette old = current;
        current = next;
        // Match only the actual palette instances. Profile and bookmark colours are independent.
        var replacements = new java.util.IdentityHashMap<Color, Color>();
        replacements.put(old.VOID, next.VOID);
        replacements.put(old.NEBULA, next.NEBULA);
        replacements.put(old.CRATER, next.CRATER);
        replacements.put(old.BORDER, next.BORDER);
        replacements.put(old.COMET, next.COMET);
        replacements.put(old.TAIL, next.TAIL);
        replacements.put(old.STARDUST, next.STARDUST);
        replacements.put(old.DIM, next.DIM);
        replacements.put(old.ALERT, next.ALERT);
        replacements.put(old.ALERT_BG, next.ALERT_BG);
        replacements.put(old.ACTIVE_BG, next.ACTIVE_BG);
        replacements.put(old.GLOW, next.GLOW);
        for (Window w : Window.getWindows()) {
            if (!w.isDisplayable()) continue;
            recolor(w, replacements);
            w.repaint();
        }
    }

    private static void recolor(Component c, java.util.Map<Color, Color> colors) {
        if (c.isForegroundSet() && colors.containsKey(c.getForeground()))
            c.setForeground(colors.get(c.getForeground()));
        if (c.isBackgroundSet() && colors.containsKey(c.getBackground()))
            c.setBackground(colors.get(c.getBackground()));
        if (c instanceof javax.swing.text.JTextComponent field && colors.containsKey(field.getCaretColor()))
            field.setCaretColor(colors.get(field.getCaretColor()));
        if (c instanceof Container parent)
            for (Component child : parent.getComponents()) recolor(child, colors);
    }

    public static Font FONT_REGULAR;
    public static Font FONT_BOLD;
    public static Font FONT_SMALL;
    public static Font FONT_TITLE;
    public static Font FONT_ICON;
    public static Font FONT_ICON_SMALL;

    static {
        Font base = loadTekturFont();
        FONT_REGULAR = base.deriveFont(Font.PLAIN, 13f);
        FONT_BOLD = base.deriveFont(Font.BOLD, 13f);
        FONT_SMALL = base.deriveFont(Font.PLAIN, 11f);
        FONT_TITLE = base.deriveFont(Font.BOLD, 15f);

        Font icon = resolveIconFont();
        FONT_ICON = icon.deriveFont(Font.PLAIN, 14f);
        FONT_ICON_SMALL = icon.deriveFont(Font.PLAIN, 11f);

        // Keep standard Swing surfaces consistent with the custom browser controls.
        for (String key : new String[]{"Label", "Button", "ToggleButton", "OptionPane", "TextField",
                "TextArea", "Menu", "MenuItem", "ComboBox", "CheckBox", "List", "FileChooser",
                "TabbedPane", "Table", "Tree", "PopupMenu", "ToolTip"}) {
            javax.swing.UIManager.put(key + ".font", new javax.swing.plaf.FontUIResource(FONT_REGULAR));
        }
        javax.swing.UIManager.put("ToolTip.font", new javax.swing.plaf.FontUIResource(FONT_SMALL));
        javax.swing.UIManager.put("OptionPane.messageFont", FONT_REGULAR);
        javax.swing.UIManager.put("OptionPane.buttonFont", FONT_REGULAR);
    }

    private static Font loadTekturFont() {
        Font variable = loadFontResource("/fonts/Tektur-VariableFont_wght.ttf");
        if (variable != null) {
            LOG.info("Loaded Tektur variable font");
            GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(variable);
            return variable;
        }

        Font regular = loadFontResource("/fonts/Tektur-Regular.ttf");
        if (regular != null) {
            LOG.info("Loaded Tektur Regular font");
            Font bold = loadFontResource("/fonts/Tektur-Bold.ttf");
            if (bold != null) GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(bold);
            Font medium = loadFontResource("/fonts/Tektur-Medium.ttf");
            if (medium != null) GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(medium);
            GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(regular);
            return regular;
        }

        LOG.warning("Tektur font not found in resources, falling back to system font");
        return resolveCyrillicFont();
    }

    private static Font loadFontResource(String resourcePath) {
        try (InputStream in = Theme.class.getResourceAsStream(resourcePath)) {
            if (in == null) return null;
            return Font.createFont(Font.TRUETYPE_FONT, in);
        } catch (Exception e) {
            LOG.warning("Failed to load font from " + resourcePath + ": " + e.getMessage());
            return null;
        }
    }

    private static Font resolveCyrillicFont() {
        java.util.Set<String> available = new java.util.HashSet<>(java.util.Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));

        String[] candidates = {
                "Segoe UI", "Inter", "Roboto", "Noto Sans", "Arial", "Tahoma", "Dialog"
        };

        for (String name : candidates) {
            if (available.contains(name)) {
                Font f = new Font(name, Font.PLAIN, 13);
                if (f.canDisplay('А') && f.canDisplay('я')) {
                    LOG.info("UI font fallback: " + name);
                    return f;
                }
            }
        }
        return new Font("Dialog", Font.PLAIN, 13);
    }

    private static Font resolveIconFont() {
        java.util.Set<String> available = new java.util.HashSet<>(java.util.Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));

        String[] candidates = {
                "Segoe UI Symbol", "Segoe UI Emoji", "Apple Symbols", "Symbola", "Dialog"
        };

        for (String name : candidates) {
            if (available.contains(name)) {
                LOG.info("Icon font: " + name);
                return new Font(name, Font.PLAIN, 13);
            }
        }
        return new Font("Dialog", Font.PLAIN, 13);
    }

    private Theme() {
    }
}
