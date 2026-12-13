package nl.cloudshift.smithing;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;

@ConfigGroup(SmithingFilterConfig.GROUP)
public interface SmithingFilterConfig extends Config
{
    String GROUP = "smithingfilter";

    @ConfigItem(keyName = "search", name = "Saved search", position = 0,
        description = "Item name to show; saved automatically. Empty shows all. Example: adamant platebody")
    default String search() { return ""; }

    @ConfigItem(keyName = "expand", name = "Expand icons to fit", position = 1,
        description = "Expand matching items and their click areas to fill the smithing panel")
    default boolean expand() { return true; }

    @ConfigItem(keyName = "rememberPerMetal", name = "Remember per metal", position = 2,
        description = "Remember a separate search for each bar type. New metals start with an empty search.")
    default boolean rememberPerMetal() { return true; }

    @ConfigItem(keyName = "onlyMakeable", name = "Only show makeable items", position = 3,
        description = "Only show recipes the game marks as enabled with enough bars and Smithing level.")
    default boolean onlyMakeable() { return false; }

    @ConfigItem(keyName = "presets", name = "Saved presets", position = 4,
        description = "Name=search pairs separated by semicolons. Manage using the search button's right-click menu.")
    default String presets() { return "Platebodies=platebody; Bodies=body; Darts=dart; Nails=nails"; }
}
