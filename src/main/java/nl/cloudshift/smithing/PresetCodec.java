package nl.cloudshift.smithing;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/** Readable settings format: Name=query; Another name=another query. */
final class PresetCodec
{
    private PresetCodec() { }

    static LinkedHashMap<String, String> read(String text)
    {
        LinkedHashMap<String, String> result = new LinkedHashMap<>();
        if (text == null) { return result; }
        for (String entry : text.split("[;\\r\\n]+"))
        {
            int split = entry.indexOf('=');
            if (split <= 0) { continue; }
            String name = entry.substring(0, split).trim();
            String query = entry.substring(split + 1).trim();
            if (!name.isEmpty()) { put(result, name, query); }
        }
        return result;
    }

    static void put(Map<String, String> presets, String name, String query)
    {
        name = name.trim(); query = query.trim();
        if (name.isEmpty() || name.matches("(?s).*[;=\\r\\n].*") || query.matches("(?s).*[;\\r\\n].*"))
        {
            throw new IllegalArgumentException("Preset names cannot contain ; or =, and searches cannot contain ;");
        }
        String existing = null;
        for (String key : presets.keySet()) { if (key.equalsIgnoreCase(name)) { existing = key; break; } }
        if (existing != null) { presets.put(existing, query); }
        else { presets.put(name, query); }
    }

    static String write(Map<String, String> presets)
    {
        return presets.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue()).collect(Collectors.joining("; "));
    }
}
