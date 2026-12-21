package zvezdo4et.cometbrowser.util;

import java.awt.*;
import java.awt.geom.Line2D;

public final class Icons {
    private Icons() {}

    private static Graphics2D prep(Graphics g, Color c, float stroke) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g2.setColor(c);
        g2.setStroke(new BasicStroke(stroke, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        return g2;
    }

    /** Крестик ровно в центре компонента w×h; size — размер самого крестика. */
    public static void cross(Graphics g, int w, int h, float size, float stroke, Color c) {
        Graphics2D g2 = prep(g, c, stroke);
        double cx = w / 2.0, cy = h / 2.0, r = size / 2.0;
        g2.draw(new Line2D.Double(cx - r, cy - r, cx + r, cy + r));
        g2.draw(new Line2D.Double(cx - r, cy + r, cx + r, cy - r));
        g2.dispose();
    }

    public static void minus(Graphics g, int w, int h, float size, float stroke, Color c) {
        Graphics2D g2 = prep(g, c, stroke);
        double cx = w / 2.0, cy = h / 2.0, r = size / 2.0;
        g2.draw(new Line2D.Double(cx - r, cy, cx + r, cy));
        g2.dispose();
    }

    public static void plus(Graphics g, int w, int h, float size, float stroke, Color c) {
        Graphics2D g2 = prep(g, c, stroke);
        double cx = w / 2.0, cy = h / 2.0, r = size / 2.0;
        g2.draw(new Line2D.Double(cx - r, cy, cx + r, cy));
        g2.draw(new Line2D.Double(cx, cy - r, cx, cy + r));
        g2.dispose();
    }

    public static void square(Graphics g, int w, int h, float size, float stroke, Color c) {
        Graphics2D g2 = prep(g, c, stroke);
        double s = size, x = (w - s) / 2.0, y = (h - s) / 2.0;
        g2.draw(new java.awt.geom.Rectangle2D.Double(x, y, s, s));
        g2.dispose();
    }

    /** Стрелка: dir = -1 влево, +1 вправо. */
    public static void arrow(Graphics g, int w, int h, int dir, float size, float stroke, Color c) {
        Graphics2D g2 = prep(g, c, stroke);
        double cx = w / 2.0, cy = h / 2.0, r = size / 2.0;
        g2.draw(new Line2D.Double(cx - r * dir, cy, cx + r * dir, cy));                       // древко
        g2.draw(new Line2D.Double(cx + r * dir, cy, cx + r * dir - r * 0.6 * dir, cy - r * 0.6));
        g2.draw(new Line2D.Double(cx + r * dir, cy, cx + r * dir - r * 0.6 * dir, cy + r * 0.6));
        g2.dispose();
    }
}
