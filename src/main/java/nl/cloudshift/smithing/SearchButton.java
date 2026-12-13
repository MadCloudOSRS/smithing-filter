package nl.cloudshift.smithing;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import net.runelite.api.SpriteID;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetType;

final class SearchButton
{
    private final List<Widget> parts = new ArrayList<>();

    void clear(Widget root)
    {
        Widget[] children = root == null ? null : root.getChildren();
        if (children != null)
        {
            children = children.clone();
            for (Widget part : parts)
            {
                int index = part.getIndex();
                if (index >= 0 && index < children.length && children[index] == part) { children[index] = null; }
            }
            root.setChildren(children);
        }
        parts.clear();
    }

    void decorate(Widget root, Widget button, boolean pressed)
    {
        clear(root);
        Rectangle bounds = WidgetGeometry.inRoot(button, root);
        // These are the game's v2_stone_button_out/in sprite families. Choose
        // our own state; the All quantity button can be selected independently.
        int first = pressed ? SpriteID.EQUIPMENT_BUTTON_METAL_CORNER_TOP_LEFT_HOVERED
            : SpriteID.WORLD_MAP_BUTTON_METAL_CORNER_TOP_LEFT;
        int fill = pressed ? SpriteID.RESIZEABLE_MODE_SIDE_PANEL_BACKGROUND : SpriteID.DIALOG_BACKGROUND_BRIGHTER;
        graphic(root, fill, bounds, 1, 1, bounds.width - 2, bounds.height - 2);
        int corner = 9, right = bounds.width - corner, bottom = bounds.height - corner;
        graphic(root, first, bounds, 0, 0, corner, corner);
        graphic(root, first + 1, bounds, right, 0, corner, corner);
        graphic(root, first + 2, bounds, 0, bottom, corner, corner);
        graphic(root, first + 3, bounds, right, bottom, corner, corner);
        graphic(root, first + 4, bounds, 0, corner, corner, bounds.height - 18);
        graphic(root, first + 5, bounds, corner, 0, bounds.width - 18, corner);
        graphic(root, first + 6, bounds, right, corner, corner, bounds.height - 18);
        graphic(root, first + 7, bounds, corner, bottom, bounds.width - 18, corner);
        int width = Math.min(29, Math.max(1, bounds.width - 6));
        int height = Math.max(1, width * 22 / 29);
        Widget magnifier = graphic(root, SpriteID.BANK_SEARCH, bounds, (bounds.width - width) / 2,
            (bounds.height - height) / 2, width, height);
        magnifier.setSpriteTiling(false);
    }

    private Widget graphic(Widget root, int sprite, Rectangle origin, int x, int y, int width, int height)
    {
        Widget part = create(root);
        part.setSpriteId(sprite);
        part.setSpriteTiling(true);
        WidgetGeometry.placeInRoot(part, root, new Rectangle(origin.x + x, origin.y + y,
            Math.max(1, width), Math.max(1, height)));
        return part;
    }

    private Widget create(Widget root)
    {
        // Siblings keep the hit area on the real search widget. Dynamic layer widgets
        // share their parent's packed ID; nesting a layer can recurse in game drawing.
        Widget part = root.createChild(-1, WidgetType.GRAPHIC);
        parts.add(part);
        return part;
    }
}
