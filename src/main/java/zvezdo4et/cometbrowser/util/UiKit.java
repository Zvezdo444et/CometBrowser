package zvezdo4et.cometbrowser.util;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Ellipse2D;

public final class UiKit {

    private UiKit() {
    }

    public static JPanel makeDot(Color color) {
        return new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(color);
                g2.fill(new Ellipse2D.Float(0, (getHeight() - 10) / 2f, 10, 10));
                g2.dispose();
            }

            @Override
            public Dimension getPreferredSize() {
                return new Dimension(10, 14);
            }
        };
    }
}