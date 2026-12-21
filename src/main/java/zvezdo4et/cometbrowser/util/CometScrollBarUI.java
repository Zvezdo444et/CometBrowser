package zvezdo4et.cometbrowser.util;

import javax.swing.*;
import javax.swing.plaf.basic.BasicScrollBarUI;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;

public class CometScrollBarUI extends BasicScrollBarUI {

    @Override
    protected void configureScrollBarColors() {
        this.thumbColor = Theme.colors().BORDER;
        this.trackColor = Theme.TRANSPARENT;
    }

    @Override
    protected JButton createDecreaseButton(int orientation) {
        return zeroButton();
    }

    @Override
    protected JButton createIncreaseButton(int orientation) {
        return zeroButton();
    }

    private JButton zeroButton() {
        JButton b = new JButton();
        b.setPreferredSize(new Dimension(0, 0));
        b.setMinimumSize(new Dimension(0, 0));
        b.setMaximumSize(new Dimension(0, 0));
        return b;
    }

    @Override
    protected void paintTrack(Graphics g, JComponent c, Rectangle trackBounds) {
    }

    @Override
    protected void paintThumb(Graphics g, JComponent c, Rectangle thumbBounds) {
        if (thumbBounds.isEmpty() || !c.isEnabled()) return;
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(isThumbRollover() ? Theme.colors().TAIL : Theme.colors().BORDER);

        boolean horizontal = c instanceof JScrollBar sb && sb.getOrientation() == JScrollBar.HORIZONTAL;
        if (horizontal) {
            g2.fill(new RoundRectangle2D.Float(
                    thumbBounds.x, thumbBounds.y + 1,
                    thumbBounds.width, thumbBounds.height - 2,
                    6, 6));
        } else {
            g2.fill(new RoundRectangle2D.Float(
                    thumbBounds.x + 1, thumbBounds.y,
                    thumbBounds.width - 2, thumbBounds.height,
                    6, 6));
        }
        g2.dispose();
    }

    public static void apply(JScrollBar bar, int thickness) {
        bar.setUI(new CometScrollBarUI());
        bar.setOpaque(false);
        if (bar.getOrientation() == JScrollBar.HORIZONTAL) {
            bar.setPreferredSize(new Dimension(0, thickness));
        } else {
            bar.setPreferredSize(new Dimension(thickness, 0));
        }
    }
}