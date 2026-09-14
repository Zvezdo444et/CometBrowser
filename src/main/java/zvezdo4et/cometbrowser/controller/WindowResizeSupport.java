package zvezdo4et.cometbrowser.controller;

import javax.swing.*;
import java.awt.*;
import java.awt.event.AWTEventListener;
import java.awt.event.MouseEvent;
import java.util.function.BooleanSupplier;

public class WindowResizeSupport {

    private static final int RESIZE_MARGIN = 6;

    private final Frame frame;
    private final BooleanSupplier isMaximized;
    private final Runnable onResizeStart;
    private final Runnable onResizeEnd;
    private final Runnable onBoundsSettled;

    private final AWTEventListener listener = this::handleEvent;
    private int activeEdge = 0;
    private boolean resizing = false;
    private Rectangle startBounds;
    private Point startScreenPoint;

    public WindowResizeSupport(Frame frame, BooleanSupplier isMaximized,
                               Runnable onResizeStart, Runnable onResizeEnd,
                               Runnable onBoundsSettled) {
        this.frame = frame;
        this.isMaximized = isMaximized;
        this.onResizeStart = onResizeStart;
        this.onResizeEnd = onResizeEnd;
        this.onBoundsSettled = onBoundsSettled;
    }

    public void install() {
        Toolkit.getDefaultToolkit().addAWTEventListener(listener,
                AWTEvent.MOUSE_EVENT_MASK | AWTEvent.MOUSE_MOTION_EVENT_MASK);
    }

    public void uninstall() {
        Toolkit.getDefaultToolkit().removeAWTEventListener(listener);
    }

    public int computeResizeEdge(Point framePoint) {
        if (isMaximized.getAsBoolean()) return 0;
        int w = frame.getWidth();
        int h = frame.getHeight();
        if (framePoint.x < -RESIZE_MARGIN || framePoint.y < -RESIZE_MARGIN
                || framePoint.x > w + RESIZE_MARGIN || framePoint.y > h + RESIZE_MARGIN) {
            return 0;
        }
        int edge = 0;
        if (framePoint.x <= RESIZE_MARGIN) edge |= 1;
        if (framePoint.x >= w - RESIZE_MARGIN) edge |= 2;
        if (framePoint.y <= RESIZE_MARGIN) edge |= 4;
        if (framePoint.y >= h - RESIZE_MARGIN) edge |= 8;
        return edge;
    }

    public Cursor cursorForEdge(int edge) {
        return switch (edge) {
            case 1 -> Cursor.getPredefinedCursor(Cursor.W_RESIZE_CURSOR);
            case 2 -> Cursor.getPredefinedCursor(Cursor.E_RESIZE_CURSOR);
            case 4 -> Cursor.getPredefinedCursor(Cursor.N_RESIZE_CURSOR);
            case 8 -> Cursor.getPredefinedCursor(Cursor.S_RESIZE_CURSOR);
            case 5 -> Cursor.getPredefinedCursor(Cursor.NW_RESIZE_CURSOR);
            case 6 -> Cursor.getPredefinedCursor(Cursor.NE_RESIZE_CURSOR);
            case 9 -> Cursor.getPredefinedCursor(Cursor.SW_RESIZE_CURSOR);
            case 10 -> Cursor.getPredefinedCursor(Cursor.SE_RESIZE_CURSOR);
            default -> Cursor.getDefaultCursor();
        };
    }

    private void handleEvent(AWTEvent event) {
        if (!(event instanceof MouseEvent me)) return;
        Object src = me.getSource();
        if (!(src instanceof Component comp)) return;
        if (SwingUtilities.getWindowAncestor(comp) != frame) return;

        switch (me.getID()) {
            case MouseEvent.MOUSE_PRESSED -> {
                if (!SwingUtilities.isLeftMouseButton(me)) return;
                Point framePoint = SwingUtilities.convertPoint(comp, me.getPoint(), frame);
                int edge = computeResizeEdge(framePoint);
                if (edge != 0) {
                    resizing = true;
                    activeEdge = edge;
                    startBounds = frame.getBounds();
                    startScreenPoint = me.getLocationOnScreen();
                    if (onResizeStart != null) onResizeStart.run();
                }
            }
            case MouseEvent.MOUSE_DRAGGED -> {
                if (resizing && startBounds != null && startScreenPoint != null) {
                    Point cur = me.getLocationOnScreen();
                    int dx = cur.x - startScreenPoint.x;
                    int dy = cur.y - startScreenPoint.y;
                    int x = startBounds.x, y = startBounds.y;
                    int w = startBounds.width, h = startBounds.height;
                    Dimension min = frame.getMinimumSize();

                    if ((activeEdge & 1) != 0) {
                        int newW = Math.max(min.width, startBounds.width - dx);
                        x = startBounds.x + (startBounds.width - newW);
                        w = newW;
                    }
                    if ((activeEdge & 2) != 0) {
                        w = Math.max(min.width, startBounds.width + dx);
                    }
                    if ((activeEdge & 4) != 0) {
                        int newH = Math.max(min.height, startBounds.height - dy);
                        y = startBounds.y + (startBounds.height - newH);
                        h = newH;
                    }
                    if ((activeEdge & 8) != 0) {
                        h = Math.max(min.height, startBounds.height + dy);
                    }

                    frame.setBounds(x, y, w, h);
                }
            }
            case MouseEvent.MOUSE_RELEASED -> {
                if (resizing) {
                    resizing = false;
                    activeEdge = 0;
                    startBounds = null;
                    startScreenPoint = null;
                    if (onResizeEnd != null) onResizeEnd.run();
                    if (onBoundsSettled != null) onBoundsSettled.run();
                }
            }
            case MouseEvent.MOUSE_MOVED -> {
                if (!resizing) {
                    Point framePoint = SwingUtilities.convertPoint(comp, me.getPoint(), frame);
                    int edge = computeResizeEdge(framePoint);
                    frame.setCursor(cursorForEdge(edge));
                }
            }
            default -> {
            }
        }
    }
}