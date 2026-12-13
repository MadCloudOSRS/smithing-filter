# Smithing Filter

**Find your recipe. Keep your focus.**

Smithing Filter adds live search, saved presets and optional larger icons to RuneLite’s anvil smithing interface. Keep the recipes you want in view and spend less time finding the same item after every bank trip.

![A filtered adamant platebody fills the smithing product area](docs/images/expanded-platebody.png)

*One recipe, one clear target. Names, bar requirements and quantity buttons stay visible.*

## Installation

Plugin Hub publication is pending. Once approved, open RuneLite's **Plugin Hub**, search for **Smithing Filter**, and install it.

## Why use it?

- **Focus:** hide unrelated recipes and keep your current training goal in view.
- **Speed:** reduce menu scanning and repeated typing with remembered searches and presets.
- **Ease of use:** search familiar item names, choose larger targets, and keep the game’s normal quantity controls.

These benefits apply to finding and selecting recipes. Smithing still requires your clicks and follows the game’s normal production speed.

## Getting started

1. Enable **Smithing Filter** in RuneLite’s plugin settings and open an anvil.
2. Click the **magnifying-glass button below All**.
3. Type an item name or part of one. Results update as you type, regardless of capitalisation.
4. Press **Enter** to close the search input, then select your recipe as usual.

Your latest search is saved automatically. Walking away, performing another action or closing the input also keeps what you typed and closes the search.

![Chatbox search input showing the query plate](docs/images/search-input.png)

### Search the way you think

Searches match the full item name, including its metal. Every word you enter must match.

| Search | Example result at an adamant anvil |
| --- | --- |
| `adamant` | All offered adamant recipes |
| `body` or `BoDy` | Chainbody and platebody |
| `plate` | Platelegs, plateskirt and platebody |
| `platebody` | Platebody only |
| `AdAmAnT platebody` | Adamant platebody only |

*Examples assume **Only show makeable items** is off.*

![Live search for plate shows three enlarged matching recipes](docs/images/live-search.png)


An empty search keeps the original layout when makeable-only filtering is off. A search that matches every offered recipe also keeps the original grid. Right-click the search button and choose **Clear filter** to clear the current search and turn makeable-only filtering off.

## Features

### Expand icons to fit

When filtering removes recipes, the remaining icons and their clickable areas can expand to fill the available product area. A single platebody becomes a large, easy-to-find target; several matches share the space.

Prefer smaller icons? Turn **Expand icons to fit** off for a compact filtered layout. The item name, required bars and normal **1 / 5 / 10 / X / All** controls remain available in either mode.

![One filtered platebody with icon expansion disabled](docs/images/compact-platebody.png)

### Saved searches and memory per metal

The plugin remembers your search when you reopen the interface. With **Remember per metal** enabled, each metal keeps its own search: for example, `platebody` for adamant and `dart` for rune.

Turn it off to use one shared search across metals. You can also edit the active query directly in **Saved search** in the plugin settings.

### Named presets

Save frequently used searches and switch between them from the search button’s right-click menu:

| Menu option | What it does |
| --- | --- |
| **Search** | Open the live search input |
| **Clear filter** | Clear the search and disable makeable-only filtering |
| **Presets** | Choose a saved search; use Next/Previous for more pages |
| **Save preset** | Name and save the current search |
| **Delete preset** | Choose a preset to remove |
| **Only show makeable items / Show all recipes** | Toggle availability filtering |

![Search button context menu with preset and availability options](docs/images/search-menu.png)

![Preset chooser in the chatbox](docs/images/preset-picker.png)

Starter presets include **Platebodies**, **Bodies**, **Darts** and **Nails**. Presets work across metals and save the search text; icon sizing and makeable-only filtering remain separate settings. Saving with an existing preset name updates that preset.

To edit presets directly in **Saved presets**, use `Name=search`, separated by semicolons or newlines:

```text
Platebodies=platebody; Bodies=body; Darts=dart; Nails=nails
```

### Only show makeable items

Combine your search with an availability filter to hide recipes the game marks as disabled or lacking bars. This follows the level, boosts and bar availability reflected in the native smithing interface.

When no matching recipe is currently makeable, the interface explains why the results are empty and suggests changing the search or disabling makeable-only filtering.

![No makeable matching items message in the smithing interface](docs/images/makeable-only.png)

The game still checks production requirements, including any conditions not reflected in the interface’s availability labels.

## Settings at a glance

| Setting | Purpose | Default |
| --- | --- | --- |
| **Saved search** | View or edit the current query | Empty |
| **Expand icons to fit** | Enlarge filtered recipes to use the available space | On |
| **Remember per metal** | Keep a separate search for each metal | On |
| **Only show makeable items** | Hide unavailable recipes | Off |
| **Saved presets** | Manage named reusable searches | Platebodies, Bodies, Darts, Nails |

![Smithing Filter configuration panel](docs/images/settings.png)

The search button appears pressed when a text or makeable-only filter is active. Opening the search input alone does not activate a filter.

## Scope

Smithing Filter customises the **anvil smithing interface**. It does not automate smithing or change production requirements, quantities or experience rewards.

The screenshots demonstrate live filtering, expanded and compact results, presets and the makeable-only empty state. Full-size screenshots with identifying text hidden are included in [images/full](docs/images/full).

## Development

With a full JDK 11 or newer installed, run `./gradlew clean build` to build and test, or `./gradlew run` to launch a development client. On Windows use `gradlew.bat`. RuneLite `latest.release` is used by default; `-PruneLiteVersion=1.13.10` pins the reviewed API version.


## License

Licensed under [BSD 2-Clause](LICENSE).
