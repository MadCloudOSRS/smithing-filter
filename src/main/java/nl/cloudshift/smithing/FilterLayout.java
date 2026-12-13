package nl.cloudshift.smithing;

import java.awt.Rectangle;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class FilterLayout
{
    private FilterLayout() { }

    static String normalize(String value)
    {
        return Normalizer.normalize(value == null ? "" : value.replaceAll("<[^>]*>", ""),
            Normalizer.Form.NFKC).toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
    }

    static boolean matches(String query, String itemName, String label)
    {
        // Item name includes metal. Adding the short label permits the game's aliases,
        // e.g. "arrowtips" for "Adamant arrowtips" and "2h" for "2h sword".
        String haystack = normalize(itemName) + normalize(label);
        for (String token : (query == null ? "" : query.trim()).split("\\s+"))
        {
            if (!haystack.contains(normalize(token))) { return false; }
        }
        return true;
    }

    static List<Rectangle> cells(Rectangle area, int count, boolean expand)
    {
        List<Rectangle> result = new ArrayList<>();
        if (count <= 0 || area.width <= 0 || area.height <= 0) { return result; }
        int columns = 1;
        if (expand)
        {
            double best = -1;
            for (int c = 1; c <= count; c++)
            {
                int rows = (count + c - 1) / c;
                double score = Math.min((area.width / (double)c - 8) / 36,
                    (area.height / (double)rows - 32) / 32);
                if (score > best) { best = score; columns = c; }
            }
        }
        else { columns = Math.max(1, area.width / 76); }
        int rows = (count + columns - 1) / columns;
        for (int i = 0; i < count; i++)
        {
            int c = i % columns, r = i / columns;
            int x = expand ? area.x + c * area.width / columns : area.x + c * 76;
            int y = expand ? area.y + r * area.height / rows : area.y + r * Math.min(62, area.height / rows);
            int w = expand ? (c + 1) * area.width / columns - c * area.width / columns : Math.min(76, area.width);
            int h = expand ? (r + 1) * area.height / rows - r * area.height / rows : Math.min(62, area.height / rows);
            result.add(new Rectangle(x, y, w, h));
        }
        return result;
    }

    static Rectangle icon(Rectangle cell, boolean expand)
    {
        double scale = expand ? Math.max(0.1, Math.min((cell.width - 8) / 36.0, (cell.height - 32) / 32.0)) : 1;
        int w = Math.max(1, (int)(36 * scale)), h = Math.max(1, (int)(32 * scale));
        return new Rectangle(cell.x + (cell.width - w) / 2,
            cell.y + Math.max(0, (cell.height - 28 - h) / 2), w, h);
    }
}
