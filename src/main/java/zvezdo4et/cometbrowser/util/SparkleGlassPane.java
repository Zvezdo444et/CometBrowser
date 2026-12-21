package zvezdo4et.cometbrowser.util;

import javax.swing.*;
import java.awt.*;

public class SparkleGlassPane extends JPanel {
    private Rectangle targetBounds;
    private Rectangle lastDirty;
    private int frame = 0;

    // Заранее посчитанные параметры звёзд — раньше new Random(...) создавался 6 раз КАЖДЫЙ кадр
    private static final double[] BASE_ANGLE = new double[6];
    private static final double[] SPEED = new double[6];
    static {
        for (int i = 0; i < 6; i++) {
            java.util.Random r = new java.util.Random(i * 7919L);
            BASE_ANGLE[i] = r.nextDouble() * Math.PI * 2;
            SPEED[i] = 0.05 + r.nextDouble() * 0.05;
        }
    }

    public SparkleGlassPane() {
        setLayout(null);
        setOpaque(false);
    }

    /** Пропускаем мышь сквозь стекло — иначе оно воруёт клики у окна. */
    @Override
    public boolean contains(int x, int y) {
        return false;
    }

    public void setSparkleData(Rectangle bounds, int frame) {
        Rectangle old = lastDirty;
        this.targetBounds = bounds;
        this.frame = frame;
        if (bounds == null) {
            if (old != null) repaint(old);
            lastDirty = null;
            return;
        }
        Rectangle dirty = new Rectangle(bounds.x - 20, bounds.y - 20, bounds.width + 40, bounds.height + 40);
        if (old != null) dirty = dirty.union(old);
        lastDirty = new Rectangle(bounds.x - 20, bounds.y - 20, bounds.width + 40, bounds.height + 40);
        repaint(dirty);                          // перерисовываем ТОЛЬКО область вокруг вкладки
    }

    @Override
    protected void paintComponent(Graphics g) {
        if (targetBounds == null) return;
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int x = targetBounds.x, y = targetBounds.y,
                w = targetBounds.width, h = targetBounds.height;

        for (int i = 0; i < 6; i++) {
            double angle = BASE_ANGLE[i] + frame * SPEED[i];
            double cx = x + w / 2.0 + Math.cos(angle) * (w / 2.0 + 10);
            double cy = y + h / 2.0 + Math.sin(angle) * (h / 2.0 + 10);

            double pulse = (Math.sin(frame * 0.18 + i) + 1) / 2.0;
            double outerRadius = 3 + pulse * 4;
            int alpha = 90 + (int) (pulse * 165);

            g2.setColor(new Color(
                    Theme.colors().TAIL.getRed(), Theme.colors().TAIL.getGreen(), Theme.colors().TAIL.getBlue(),
                    Math.min(255, Math.max(0, alpha))));
            drawStar(g2, cx, cy, outerRadius, angle);
        }
        g2.dispose();
    }

    private void drawStar(Graphics2D g2, double cx, double cy, double outerRadius, double angle) {
        double innerRadius = outerRadius * 0.45;
        java.awt.geom.Path2D.Double star = new java.awt.geom.Path2D.Double();
        for (int i = 0; i < 10; i++) {
            double radius = (i % 2 == 0) ? outerRadius : innerRadius;
            double a = angle + (Math.PI * i) / 5 - Math.PI / 2;
            double px = cx + Math.cos(a) * radius;
            double py = cy + Math.sin(a) * radius;
            if (i == 0) star.moveTo(px, py);
            else star.lineTo(px, py);
        }
        star.closePath();
        g2.fill(star);
    }
}