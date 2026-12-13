package nl.cloudshift.smithing;

import java.awt.Rectangle;
import net.runelite.api.widgets.Widget;

/** Only presentation fields owned by this plugin; never touches actions or listeners. */
final class WidgetState
{
    final Widget widget;
    final boolean hidden;
    final int x, y, width, height, xp, yp, wm, hm, xa, ya;

    WidgetState(Widget w)
    {
        widget = w; hidden = w.isSelfHidden();
        x = w.getOriginalX(); y = w.getOriginalY();
        width = w.getOriginalWidth(); height = w.getOriginalHeight();
        xp = w.getXPositionMode(); yp = w.getYPositionMode();
        wm = w.getWidthMode(); hm = w.getHeightMode();
        xa = w.getXTextAlignment(); ya = w.getYTextAlignment();
    }

    void restore()
    {
        widget.setHidden(hidden);
        widget.setOriginalX(x); widget.setOriginalY(y);
        widget.setOriginalWidth(width); widget.setOriginalHeight(height);
        widget.setXPositionMode(xp); widget.setYPositionMode(yp);
        widget.setWidthMode(wm); widget.setHeightMode(hm);
        widget.setXTextAlignment(xa); widget.setYTextAlignment(ya);
        widget.revalidate();
    }

    static void place(Widget w, Rectangle r)
    {
        w.setXPositionMode(0); w.setYPositionMode(0);
        w.setWidthMode(0); w.setHeightMode(0);
        w.setOriginalX(r.x); w.setOriginalY(r.y);
        w.setOriginalWidth(r.width); w.setOriginalHeight(r.height);
        w.revalidate();
    }
}
