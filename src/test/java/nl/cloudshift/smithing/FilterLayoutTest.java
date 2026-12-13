package nl.cloudshift.smithing;

import java.awt.Rectangle;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class FilterLayoutTest
{
    @Test public void searchIncludesMetalAndShortLabels()
    {
        assertTrue(FilterLayout.matches("adamant platebody", "Adamant platebody", "Plate body"));
        assertTrue(FilterLayout.matches("PLATE BODY", "Adamant platebody", "Platebody"));
        assertTrue(FilterLayout.matches("  platebody   adamant ", "Adamant platebody", "Platebody"));
        assertFalse(FilterLayout.matches("rune platebody", "Adamant platebody", "Platebody"));
        assertTrue(FilterLayout.matches("arrowtips", "Adamant arrowtips", "Arrowtips"));
        assertTrue(FilterLayout.matches("", "Adamant platebody", "Platebody"));
        assertTrue(FilterLayout.matches("platebody", "Adamant platebody", "<col=ff0000>Platebody</col>"));
    }

    @Test public void oneResultOccupiesWholeArea()
    {
        Rectangle area = new Rectangle(12, 40, 440, 290);
        assertEquals(area, FilterLayout.cells(area, 1, true).get(0));
        Rectangle icon = FilterLayout.icon(area, true);
        assertTrue(icon.width > 250);
        assertTrue(icon.height > 200);
        assertTrue(area.contains(icon));
    }

    @Test public void everySupportedResultCountFitsWithoutOverlap()
    {
        for (int count = 1; count <= 30; count++)
        {
            Rectangle area = new Rectangle(14, 42, 440, 290);
            List<Rectangle> cells = FilterLayout.cells(area, count, true);
            assertEquals(count, cells.size());
            for (int i = 0; i < count; i++)
            {
                assertTrue(area.contains(cells.get(i)));
                assertTrue(cells.get(i).contains(FilterLayout.icon(cells.get(i), true)));
                for (int j = 0; j < i; j++) { assertFalse(cells.get(i).intersects(cells.get(j))); }
            }
        }
    }

    @Test public void smallModeKeepsNativeIconSize()
    {
        Rectangle cell = FilterLayout.cells(new Rectangle(0, 0, 440, 290), 1, false).get(0);
        assertEquals(36, FilterLayout.icon(cell, false).width);
        assertEquals(32, FilterLayout.icon(cell, false).height);
        assertTrue(FilterLayout.cells(cell, 0, true).isEmpty());
    }
}
