package nl.cloudshift.smithing;

import java.awt.Rectangle;
import net.runelite.api.widgets.Widget;

/** Geometry available before the first draw; canvas locations are only a render cache. */
final class WidgetGeometry
{
    private WidgetGeometry() { }

    static Rectangle inRoot(Widget target, Widget root)
    {
        if (target == null || root == null) { return null; }
        int x = 0, y = 0;
        Widget current = target;
        for (int depth = 0; depth < 32; depth++)
        {
            if (current == root) { return new Rectangle(x, y, target.getWidth(), target.getHeight()); }
            x += current.getRelativeX();
            y += current.getRelativeY();
            Widget parent = current.getParent();
            if (parent == null) { return null; }
            x -= parent.getScrollX();
            y -= parent.getScrollY();
            current = parent;
        }
        return null;
    }

    static void placeInRoot(Widget widget, Widget root, Rectangle bounds)
    {
        Widget parent = widget.getParent();
        Rectangle parentBounds = inRoot(parent, root);
        if (parentBounds == null) { return; }
        Rectangle relative = new Rectangle(bounds);
        relative.translate(-parentBounds.x + parent.getScrollX(), -parentBounds.y + parent.getScrollY());
        WidgetState.place(widget, relative);
    }
}
