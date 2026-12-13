package nl.cloudshift.smithing;

import java.util.ArrayList;
import java.util.List;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetType;

/** A recipe's dynamic children vary by game revision and last-made highlight. */
final class SmithingProduct
{
    final Widget button, image, name, bars;
    final List<Widget> backgrounds;

    private SmithingProduct(Widget button, Widget image, Widget name, Widget bars, List<Widget> backgrounds)
    {
        this.button = button; this.image = image; this.name = name; this.bars = bars;
        this.backgrounds = backgrounds;
    }

    boolean isMakeable()
    {
        // Native smithing_item paints disabled/under-level names black and names
        // of available recipes white. Its bar label is green only with enough bars.
        return name != null && bars != null && name.getTextColor() == 0xffffff
            && bars.getTextColor() == 0x00ff00;
    }

    static SmithingProduct read(Widget button)
    {
        if (button == null) { return null; }
        Widget[] children = button.getDynamicChildren();
        if (children == null) { return null; }
        Widget image = null, name = null, bars = null;
        List<Widget> backgrounds = new ArrayList<>();
        for (Widget child : children)
        {
            if (child == null) { continue; }
            int type = child.getType();
            if ((type == WidgetType.GRAPHIC || type == WidgetType.MODEL) && child.getItemId() >= 0)
            {
                image = child;
            }
            else if (type == WidgetType.TEXT)
            {
                String text = child.getText();
                String plain = text == null ? "" : text.replaceAll("<[^>]*>", "").trim();
                if (plain.matches("(?i)\\d+\\s+bars?")) { bars = child; }
                else if (!plain.isEmpty() && name == null) { name = child; }
            }
            else if (type == WidgetType.RECTANGLE) { backgrounds.add(child); }
        }
        return image == null ? null : new SmithingProduct(button, image, name, bars, backgrounds);
    }
}
