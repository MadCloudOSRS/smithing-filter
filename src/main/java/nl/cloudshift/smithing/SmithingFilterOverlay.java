package nl.cloudshift.smithing;

import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import javax.inject.Inject;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

public class SmithingFilterOverlay extends Overlay
{
    private final SmithingFilterPlugin plugin;

    @Inject SmithingFilterOverlay(SmithingFilterPlugin plugin)
    {
        this.plugin = plugin;
        setPosition(OverlayPosition.DYNAMIC);
        setLayer(OverlayLayer.MANUAL);
        drawAfterInterface(InterfaceID.SMITHING);
    }

    @Override public Dimension render(Graphics2D graphics)
    {
        SmithingFilterPlugin.RenderFrame frame = plugin.getRenderFrame();
        if (frame.root == null || frame.root.isHidden() || frame.icons.isEmpty()) { return null; }
        // Only the root's origin is read after the interface draw. Product bounds
        // are captured before drawing, not read from a stale hidden-widget cache.
        Rectangle root = frame.root.getBounds();
        if (root.x < 0 || root.y < 0 || root.width <= 0 || root.height <= 0) { return null; }
        Rectangle content = new Rectangle(frame.content);
        content.translate(root.x, root.y);
        content = content.intersection(root);
        Graphics2D g = (Graphics2D) graphics.create();
        try
        {
            g.clip(content);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            for (SmithingFilterPlugin.Icon icon : frame.icons)
            {
                if (icon.button.isHidden() || icon.source.getItemId() != icon.itemId) { continue; }
                Rectangle cell = new Rectangle(icon.cell);
                cell.translate(root.x, root.y);
                Rectangle destination = new Rectangle(icon.local);
                destination.translate(cell.x, cell.y);
                Graphics2D clipped = (Graphics2D) g.create();
                try
                {
                    clipped.clip(cell);
                    // Sprites were prepared before painting. No image generation or
                    // mutation of the native rasterizer occurs in this render hook.
                    clipped.drawImage(icon.sprite, destination.x, destination.y,
                        destination.width, destination.height, null);
                }
                finally { clipped.dispose(); }
            }
        }
        finally { g.dispose(); }
        return null;
    }
}
