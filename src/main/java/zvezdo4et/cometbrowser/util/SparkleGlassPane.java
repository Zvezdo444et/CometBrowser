package zvezdo4et.cometbrowser.util;

import javax.swing.*;
import java.awt.*;

public class SparkleGlassPane extends JPanel {
    private Rectangle targetBounds;
    private int frame = 0;

    public SparkleGlassPane() {
        setLayout(null);
    }

    public void setSparkleData(Rectangle bounds, int frame) {
        this.targetBounds = bounds;
        this.frame = frame;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        if (targetBounds == null) return;
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int x = targetBounds.x, y = targetBounds.y,
                w = targetBounds.width, h = targetBounds.height;

        for (int i = 0; i < 6; i++) {
            java.util.Random r = new java.util.Random(i * 7919L);
            double baseAngle = r.nextDouble() * Math.PI * 2;
            double speed = 0.05 + r.nextDouble() * 0.05;
            double angle = baseAngle + frame * speed;
            double cx = x + w / 2.0 + Math.cos(angle) * (w / 2.0 + 10);
            double cy = y + h / 2.0 + Math.sin(angle) * (h / 2.0 + 10);

            double pulse = (Math.sin(frame * 0.18 + i) + 1) / 2.0;
            double outerRadius = 3 + pulse * 4;
            int alpha = 90 + (int) (pulse * 165);

            g2.setColor(new Color(
                    Theme.TAIL.getRed(), Theme.TAIL.getGreen(), Theme.TAIL.getBlue(),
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