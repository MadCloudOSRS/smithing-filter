package nl.cloudshift.smithing;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.image.BufferedImage;
import java.util.Collections;
import net.runelite.api.widgets.Widget;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class SmithingFilterOverlayTest
{
    private static BufferedImage sprite()
    {
        BufferedImage image = new BufferedImage(36, 32, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setColor(Color.GREEN); g.fillRect(0, 0, 36, 32); g.dispose();
        return image;
    }

    @Test public void staleProductCanvasCacheCannotMoveIconOutsideTheSmithingWindow()
    {
        SmithingFilterPlugin plugin = mock(SmithingFilterPlugin.class);
        Widget root = mock(Widget.class), button = mock(Widget.class), source = mock(Widget.class);
        when(root.getBounds()).thenReturn(new Rectangle(100, 60, 500, 320));
        // The video's bad frame: the product cache retains its old lower-right origin.
        when(button.getBounds()).thenReturn(new Rectangle(430, 270, 438, 275));
        when(source.getItemId()).thenReturn(1123);
        Rectangle content = new Rectangle(6, 36, 438, 275);
        Rectangle icon = new Rectangle(90, 8, 250, 220);
        SmithingFilterPlugin.Icon item = new SmithingFilterPlugin.Icon(button, source, 1123, 1, content, icon, sprite());
        when(plugin.getRenderFrame()).thenReturn(new SmithingFilterPlugin.RenderFrame(root, content, Collections.singletonList(item)));
        BufferedImage result = new BufferedImage(1000, 700, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = result.createGraphics();
        new SmithingFilterOverlay(plugin).render(g); g.dispose();
        assertEquals(Color.GREEN.getRGB(), result.getRGB(100 + 6 + 90 + 10, 60 + 36 + 8 + 10));
        assertEquals(0, result.getRGB(650, 400));
        verify(button, never()).getBounds();
        assertPixelsInside(result, new Rectangle(106, 96, 438, 275));
    }

    @Test public void paintingHardClipsToRootContentAndCellAndPreservesCallerClip()
    {
        SmithingFilterPlugin plugin = mock(SmithingFilterPlugin.class);
        Widget root = mock(Widget.class), button = mock(Widget.class), source = mock(Widget.class);
        when(root.getBounds()).thenReturn(new Rectangle(80, 40, 200, 150));
        when(source.getItemId()).thenReturn(1123);
        Rectangle content = new Rectangle(10, 30, 150, 100), cell = new Rectangle(20, 40, 70, 60);
        SmithingFilterPlugin.Icon item = new SmithingFilterPlugin.Icon(button, source, 1123, 1, cell,
            new Rectangle(-100, -100, 400, 400), sprite());
        when(plugin.getRenderFrame()).thenReturn(new SmithingFilterPlugin.RenderFrame(root, content, Collections.singletonList(item)));
        BufferedImage result = new BufferedImage(400, 300, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = result.createGraphics();
        Rectangle original = new Rectangle(0, 0, 400, 300); g.setClip(original);
        new SmithingFilterOverlay(plugin).render(g);
        Shape after = g.getClip(); g.dispose();
        assertEquals(original, after.getBounds());
        assertPixelsInside(result, new Rectangle(100, 80, 70, 60));
        assertEquals(Color.GREEN.getRGB(), result.getRGB(110, 90));
    }

    @Test public void hiddenRootOrChangedRecipeCannotPaintAnOldFrame()
    {
        SmithingFilterPlugin plugin = mock(SmithingFilterPlugin.class);
        Widget root = mock(Widget.class), button = mock(Widget.class), source = mock(Widget.class);
        when(root.getBounds()).thenReturn(new Rectangle(0, 0, 300, 200));
        when(root.isHidden()).thenReturn(true);
        SmithingFilterPlugin.Icon item = new SmithingFilterPlugin.Icon(button, source, 1123, 1,
            new Rectangle(0, 0, 200, 150), new Rectangle(0, 0, 100, 100), sprite());
        when(plugin.getRenderFrame()).thenReturn(new SmithingFilterPlugin.RenderFrame(root,
            new Rectangle(0, 0, 200, 150), Collections.singletonList(item)));
        BufferedImage result = new BufferedImage(300, 200, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = result.createGraphics(); new SmithingFilterOverlay(plugin).render(g);
        when(root.isHidden()).thenReturn(false); when(source.getItemId()).thenReturn(1211);
        new SmithingFilterOverlay(plugin).render(g); g.dispose();
        assertPixelsInside(result, new Rectangle());
    }

    private static void assertPixelsInside(BufferedImage image, Rectangle allowed)
    {
        for (int y = 0; y < image.getHeight(); y++)
        {
            for (int x = 0; x < image.getWidth(); x++)
            {
                if ((image.getRGB(x, y) >>> 24) != 0 && !allowed.contains(x, y))
                {
                    fail("Painted outside allowed region at " + x + "," + y);
                }
            }
        }
    }
}
