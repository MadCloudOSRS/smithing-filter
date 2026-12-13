package nl.cloudshift.smithing;

import net.runelite.client.config.ConfigManager;

final class MetalSearchMemory
{
    private MetalSearchMemory() { }
    static String key(int barId) { return "metalSearch_" + barId; }

    static String load(ConfigManager manager, int barId, String legacySearch)
    {
        String value = manager.getConfiguration(SmithingFilterConfig.GROUP, key(barId));
        if (value != null) { return value; } // Empty is a saved value, not a missing value.
        String initialized = manager.getConfiguration(SmithingFilterConfig.GROUP, "metalMemoryInitialized");
        value = initialized == null ? legacySearch : "";
        manager.setConfiguration(SmithingFilterConfig.GROUP, "metalMemoryInitialized", "true");
        save(manager, barId, value);
        return value;
    }

    static void save(ConfigManager manager, int barId, String query)
    {
        if (barId > 0) { manager.setConfiguration(SmithingFilterConfig.GROUP, key(barId), query); }
    }
}
