package nl.cloudshift.smithing;

import com.google.inject.Provides;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.EnumComposition;
import net.runelite.api.MenuAction;
import net.runelite.api.events.ClientTick;
import net.runelite.api.events.BeforeRender;
import net.runelite.api.events.PostClientTick;
import net.runelite.api.events.ScriptPostFired;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.ScriptPreFired;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.vars.InputType;
import net.runelite.api.widgets.JavaScriptCallback;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetType;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.chatbox.ChatboxPanelManager;
import net.runelite.client.game.chatbox.ChatboxTextInput;
import net.runelite.client.game.chatbox.ChatboxInput;
import net.runelite.client.game.chatbox.ChatboxTextMenuInput;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.overlay.OverlayManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@PluginDescriptor(name = "Smithing Filter", description = "Saved search and expandable smithing icons",
    tags = {"smithing", "anvil", "search", "filter", "icons"})
public class SmithingFilterPlugin extends Plugin
{
    private static final Logger log = LoggerFactory.getLogger(SmithingFilterPlugin.class);
    @Inject private Client client;
    @Inject private ClientThread clientThread;
    @Inject private ConfigManager configManager;
    @Inject private SmithingFilterConfig config;
    @Inject private ItemManager itemManager;
    @Inject private ChatboxPanelManager chatbox;
    @Inject private OverlayManager overlayManager;
    @Inject private SmithingFilterOverlay overlay;

    private Widget root;
    private final List<WidgetState> states = new ArrayList<>();
    private final List<Widget> controls = new ArrayList<>();
    private final SearchButton searchButton = new SearchButton();
    private RenderFrame renderFrame = RenderFrame.EMPTY;
    private int smithingScriptDepth;
    private boolean updating;
    private boolean dirty = true;
    private int pendingTicks;
    private ChatboxTextInput searchInput;
    private ChatboxInput ownedInput;
    private int searchInputMetal = -1;
    private boolean searchInputRemembering;
    private volatile int currentMetal = -1;
    private Boolean memoryEnabled;
    private long fingerprint = Long.MIN_VALUE;

    @Provides SmithingFilterConfig provideConfig(ConfigManager manager)
    {
        return manager.getConfig(SmithingFilterConfig.class);
    }

    @Override protected void startUp()
    {
        dirty = true;
        overlayManager.add(overlay);
        log.info("Smithing Filter 0.2.1-alpha started");
    }

    @Override protected void shutDown()
    {
        overlayManager.remove(overlay);
        clientThread.invoke(() -> { release(); return true; });
    }

    @Subscribe public void onConfigChanged(ConfigChanged event)
    {
        if (SmithingFilterConfig.GROUP.equals(event.getGroup()))
        {
            clientThread.invokeLater(() -> {
                if ("search".equals(event.getKey()) && currentMetal > 0 && config.rememberPerMetal())
                {
                    MetalSearchMemory.save(configManager, currentMetal, config.search());
                }
                dirty = true;
            });
        }
    }

    @Subscribe public void onMenuOptionClicked(MenuOptionClicked event)
    {
        if (ownedInput == null || event.isConsumed() || event.getMenuAction() == MenuAction.CANCEL) { return; }
        Widget clicked = event.getWidget();
        if (!controls.isEmpty() && clicked == controls.get(0)) { return; }
        Widget inputContainer = chatbox.getContainerWidget();
        if (clicked != null && inputContainer != null && clicked.getId() == inputContainer.getId()) { return; }
        // Observe the action only; the player's click must continue to the game.
        closeSearch();
    }

    @Subscribe public void onWidgetLoaded(WidgetLoaded event)
    {
        if (event.getGroupId() == InterfaceID.SMITHING) { dirty = true; }
    }

    @Subscribe public void onScriptPreFired(ScriptPreFired event)
    {
        // smithing_init and smithing_setup rebuild child widgets and read parent widths.
        // Restore before they run, so scripts always see the native layout.
        if (event.getScriptId() == 415 || event.getScriptId() == 416)
        {
            if (smithingScriptDepth++ == 0) { restore(); }
            dirty = true;
        }
    }

    @Subscribe public void onScriptPostFired(ScriptPostFired event)
    {
        if (event.getScriptId() == 415 || event.getScriptId() == 416)
        {
            smithingScriptDepth = Math.max(0, smithingScriptDepth - 1);
            if (smithingScriptDepth == 0) { updateLayout(); }
        }
    }

    @Subscribe public void onClientTick(ClientTick event) { updateLayout(); }
    @Subscribe public void onPostClientTick(PostClientTick event) { updateLayout(); }
    @Subscribe public void onBeforeRender(BeforeRender event) { updateLayout(); }

    private void updateLayout()
    {
        if (updating || smithingScriptDepth > 0) { return; }
        updating = true;
        try { updateLayoutNow(); }
        finally { updating = false; }
    }

    private void updateLayoutNow()
    {
        Widget current = client.getWidget(InterfaceID.Smithing.UNIVERSE);
        if (current == null || current.isHidden())
        {
            if (root != null) { release(); }
            return;
        }
        if (current != root)
        {
            release();
            root = current;
            dirty = true;
        }
        syncMetal();
        long next = fingerprint();
        if (dirty || next != fingerprint)
        {
            restore();
            boolean ready = layout();
            fingerprint = fingerprint();
            // Native widgets may exist before their children/sizes have been initialized.
            // An incomplete pass must never become the final layout for this opening.
            dirty = !ready;
            if (ready) { pendingTicks = 0; }
            else if (++pendingTicks == 100)
            {
                log.warn("Smithing Filter is waiting for interface or item sprites: root {}x{}, All {}",
                    root.getWidth(), root.getHeight(),
                    WidgetGeometry.inRoot(client.getWidget(InterfaceID.Smithing.MAKE_ALL), root));
            }
        }
    }

    private long fingerprint()
    {
        long value = root.getWidth() * 31L + root.getHeight();
        Widget allButton = client.getWidget(InterfaceID.Smithing.MAKE_ALL);
        Rectangle all = WidgetGeometry.inRoot(allButton, root);
        value = value * 31 + (all == null ? 0 : all.hashCode());
        value = value * 31 + quantityGap(all);
        if (!controls.isEmpty())
        {
            Widget search = controls.get(0);
            value = value * 31 + (root.getChild(search.getIndex()) == search ? 1 : 0);
        }
        for (int id = InterfaceID.Smithing.DAGGER; id <= InterfaceID.Smithing.OTHER_6; id++)
        {
            Widget button = client.getWidget(id);
            SmithingProduct product = SmithingProduct.read(button);
            Widget image = product == null ? null : product.image;
            value = value * 31 + System.identityHashCode(image);
            if (image != null)
            {
                value = value * 31 + image.getItemId();
                value = value * 31 + image.getItemQuantity();
                value = value * 31 + (product.name == null ? 0 : product.name.getTextColor());
                value = value * 31 + (product.bars == null ? 0 : product.bars.getTextColor());
            }
        }
        Widget[] parts = allButton == null ? null : allButton.getDynamicChildren();
        value = value * 31 + (parts == null || parts.length == 0 ? 0 : System.identityHashCode(parts[0]));
        return value;
    }

    private void restore()
    {
        renderFrame = RenderFrame.EMPTY;
        for (WidgetState state : states) { state.restore(); }
        states.clear();
    }

    private void release()
    {
        closeSearch();
        restore();
        searchButton.clear(root);
        if (root != null)
        {
            Widget[] children = root.getChildren();
            if (children != null)
            {
                // Remove only our dynamic children, preserving children owned by the game/other plugins.
                children = children.clone();
                for (Widget control : controls)
                {
                    int index = control.getIndex();
                    if (index >= 0 && index < children.length && children[index] == control)
                    {
                        children[index] = null;
                    }
                }
                int length = children.length;
                while (length > 0 && children[length - 1] == null) { length--; }
                root.setChildren(java.util.Arrays.copyOf(children, length));
            }
        }
        controls.clear();
        root = null;
        currentMetal = -1;
        memoryEnabled = null;
        pendingTicks = 0;
        fingerprint = Long.MIN_VALUE;
    }

    private Widget control(int index, String action, Runnable callback)
    {
        while (controls.size() <= index)
        {
            Widget w = root.createChild(-1, controls.isEmpty() ? WidgetType.GRAPHIC : WidgetType.TEXT);
            w.setFontId(494); // p12_full
            w.setTextColor(0xff981f);
            w.setTextShadowed(true);
            w.setYTextAlignment(1);
            controls.add(w);
        }
        Widget w = controls.get(index);
        if (action != null)
        {
            w.setAction(0, action);
            w.setHasListener(true);
            w.setOnOpListener((JavaScriptCallback) event -> callback.run());
        }
        w.setHidden(false);
        return w;
    }

    private void openSearch()
    {
        if (searchInput != null && chatbox.getCurrentInput() == searchInput) { return; }
        ChatboxTextInput input = chatbox.openTextInput("Smithing filter (updates as you type; Enter to close)");
        final int metal = currentMetal;
        final boolean remembering = config.rememberPerMetal();
        searchInput = input;
        ownedInput = input;
        searchInputMetal = metal;
        searchInputRemembering = remembering;
        input.value(config.search())
            .onChanged(value -> saveSearch(value, metal, remembering))
            .onDone((java.util.function.Consumer<String>) value -> saveSearch(value, metal, remembering))
            .onClose(() -> {
                if (searchInput == input)
                {
                    saveSearch(input.getValue(), metal, remembering);
                    searchInput = null;
                }
                if (ownedInput == input) { ownedInput = null; }
            }).build();
    }

    private void closeSearch()
    {
        ChatboxInput input = ownedInput;
        if (input == null) { return; }
        ownedInput = null;
        if (searchInput == input)
        {
            saveSearch(searchInput.getValue(), searchInputMetal, searchInputRemembering);
            searchInput = null;
        }
        clientThread.invokeLater(() -> {
            if (chatbox.getCurrentInput() == input
                && client.getVarcIntValue(VarClientID.MESLAYERMODE) == InputType.RUNELITE_CHATBOX_PANEL.getType())
            {
                chatbox.close();
            }
        });
    }

    private void clearSearch()
    {
        if (searchInput != null) { searchInput.value(""); }
        closeSearch();
        saveSearch("");
        if (config.onlyMakeable()) { configManager.setConfiguration(SmithingFilterConfig.GROUP, "onlyMakeable", false); }
        dirty = true;
    }

    private void saveSearch(String value) { saveSearch(value, currentMetal, config.rememberPerMetal()); }

    private void saveSearch(String value, int metal, boolean remembering)
    {
        String saved = value == null ? "" : value.trim();
        clientThread.invoke(() -> {
            if (remembering && metal > 0) { MetalSearchMemory.save(configManager, metal, saved); }
            // Delayed callbacks from an old metal must not replace the new metal's input.
            if (metal == currentMetal)
            {
                if (!saved.equals(config.search()))
                {
                    configManager.setConfiguration(SmithingFilterConfig.GROUP, "search", saved);
                }
                dirty = true;
            }
        });
    }

    private void syncMetal()
    {
        // This is the game's smithing bar-type enum, also used by smithing_setup.
        EnumComposition bars = client.getEnum(1253);
        int metal = bars == null ? -1 : bars.getIntValue(client.getVarbitValue(VarbitID.SMITHING_BAR_TYPE));
        if (metal <= 0) { return; }
        boolean enabled = config.rememberPerMetal();
        if (metal == currentMetal && memoryEnabled != null && memoryEnabled == enabled) { return; }
        closeSearch();
        currentMetal = metal;
        memoryEnabled = enabled;
        if (enabled)
        {
            String saved = MetalSearchMemory.load(configManager, metal, config.search());
            if (!saved.equals(config.search()))
            {
                configManager.setConfiguration(SmithingFilterConfig.GROUP, "search", saved);
            }
        }
        dirty = true;
    }

    private void preserveTypedSearch()
    {
        if (searchInput != null) { saveSearch(searchInput.getValue(), searchInputMetal, searchInputRemembering); }
    }

    private void openPresets(boolean deleting, int requestedPage)
    {
        preserveTypedSearch();
        List<Map.Entry<String, String>> entries = new ArrayList<>(PresetCodec.read(config.presets()).entrySet());
        // Two presets plus previous/next keeps the native chatbox menu readable.
        final int pageSize = 2;
        int pages = Math.max(1, (entries.size() + pageSize - 1) / pageSize);
        int page = Math.max(0, Math.min(requestedPage, pages - 1));
        ChatboxTextMenuInput menu = chatbox.openTextMenuInput((deleting ? "Delete preset" : "Use preset")
            + " (" + (page + 1) + "/" + pages + ")");
        if (entries.isEmpty()) { menu.option("No presets. Save the current search", () -> clientThread.invoke(this::openSavePreset)); }
        for (int i = page * pageSize; i < Math.min(entries.size(), page * pageSize + pageSize); i++)
        {
            Map.Entry<String, String> entry = entries.get(i);
            menu.option(net.runelite.client.util.Text.escapeJagex(entry.getKey()), () -> clientThread.invoke(() -> {
                if (deleting)
                {
                    LinkedHashMap<String, String> saved = PresetCodec.read(config.presets());
                    saved.remove(entry.getKey());
                    configManager.setConfiguration(SmithingFilterConfig.GROUP, "presets", PresetCodec.write(saved));
                    dirty = true;
                }
                else { saveSearch(entry.getValue()); }
            }));
        }
        if (page > 0) { menu.option("Previous page", () -> clientThread.invoke(() -> openPresets(deleting, page - 1))); }
        if (page + 1 < pages) { menu.option("Next page", () -> clientThread.invoke(() -> openPresets(deleting, page + 1))); }
        ownedInput = menu;
        menu.onClose(() -> { if (ownedInput == menu) { ownedInput = null; } }).build();
    }

    private void openSavePreset()
    {
        preserveTypedSearch();
        final String query = config.search();
        ChatboxTextInput input = chatbox.openTextInput("Save preset: enter a name (existing name replaces it)");
        ownedInput = input;
        input.value("").onDone((java.util.function.Predicate<String>) name -> {
            try
            {
                if (name.trim().length() > 40) { throw new IllegalArgumentException("Use a name of at most 40 characters"); }
                PresetCodec.put(new LinkedHashMap<>(), name, query);
            }
            catch (IllegalArgumentException ex) { input.prompt(ex.getMessage()); return false; }
            clientThread.invoke(() -> {
                LinkedHashMap<String, String> saved = PresetCodec.read(config.presets());
                PresetCodec.put(saved, name, query);
                configManager.setConfiguration(SmithingFilterConfig.GROUP, "presets", PresetCodec.write(saved));
                dirty = true;
            });
            return true;
        }).onClose(() -> { if (ownedInput == input) { ownedInput = null; } }).build();
    }

    private void toggleMakeable()
    {
        configManager.setConfiguration(SmithingFilterConfig.GROUP, "onlyMakeable", !config.onlyMakeable());
        dirty = true;
    }

    private void remember(Widget w) { if (w != null) { states.add(new WidgetState(w)); } }

    private boolean layout()
    {
        // Attach the filter first. Product discovery must not gate its visibility.
        if (!attachSearch()) { return false; }
        if (controls.size() > 1) { controls.get(1).setHidden(true); }
        String query = config.search();
        // The update boundary restored the native widgets before this pass. An empty
        // search owns only the search button; do not touch any recipe presentation.
        if (query.trim().isEmpty() && !config.onlyMakeable()) { return true; }
        List<SmithingProduct> available = new ArrayList<>();
        Rectangle area = null;
        for (int id = InterfaceID.Smithing.DAGGER; id <= InterfaceID.Smithing.OTHER_6; id++)
        {
            Widget w = client.getWidget(id);
            if (w == null || w.getWidth() <= 0 || w.getHeight() <= 0) { continue; }
            Rectangle bounds = WidgetGeometry.inRoot(w, root);
            if (bounds == null) { continue; }
            area = area == null ? bounds : area.union(bounds);
            remember(w);
            SmithingProduct product = SmithingProduct.read(w);
            if (!w.isSelfHidden() && product != null) { available.add(product); }
        }
        if (area == null || available.isEmpty()) { return false; }
        area = area.intersection(new Rectangle(0, 0, root.getWidth(), root.getHeight()));
        Rectangle quantity = WidgetGeometry.inRoot(client.getWidget(InterfaceID.Smithing.MAKE_1), root);
        if (quantity != null)
        {
            area.width = Math.min(area.width, quantity.x - area.x - 6);
        }
        if (area.width < 80 || area.height < 70) { return false; }
        List<SmithingProduct> matches = new ArrayList<>();
        for (SmithingProduct product : available)
        {
            String itemName = itemManager.getItemComposition(product.image.getItemId()).getName();
            boolean match = FilterLayout.matches(query, itemName, product.name == null ? "" : product.name.getText())
                && (!config.onlyMakeable() || product.isMakeable());
            if (match) { matches.add(product); }
        }
        // A broad search such as "adamant" also leaves the original grid intact
        // when it does not remove any of the currently offered products.
        if (matches.size() == available.size()) { return true; }
        for (SmithingProduct product : available) { product.button.setHidden(!matches.contains(product)); }
        Widget empty = control(1, null, null);
        empty.setText(config.onlyMakeable() ? "No makeable matching items. Change the search or disable makeable-only."
            : "No matching items. Use the magnifying glass to change the filter.");
        empty.setXTextAlignment(1);
        WidgetGeometry.placeInRoot(empty, root, area);
        empty.setHidden(!matches.isEmpty());

        List<Rectangle> cells = FilterLayout.cells(area, matches.size(), config.expand());
        List<Icon> newIcons = new ArrayList<>();
        boolean spritesReady = true;
        for (int i = 0; i < matches.size(); i++)
        {
            SmithingProduct product = matches.get(i);
            Widget w = product.button;
            Rectangle cell = cells.get(i);
            WidgetGeometry.placeInRoot(w, root, cell);
            Widget image = product.image, name = product.name, bars = product.bars;
            remember(image); remember(name); remember(bars);
            Rectangle local = new Rectangle(0, 0, cell.width, cell.height);
            for (Widget background : product.backgrounds)
            {
                remember(background);
                WidgetState.place(background, local);
            }
            Rectangle icon = FilterLayout.icon(local, config.expand());
            if (config.expand())
            {
                // Resolve sprites before painting: creating an item sprite touches the
                // game's rasterizer state and must never occur inside the draw hook.
                BufferedImage sprite = itemManager.getImage(image.getItemId(), image.getItemQuantity(), image.getItemQuantity() > 1);
                if (spriteReady(sprite))
                {
                    image.setHidden(true);
                    newIcons.add(new Icon(w, image, image.getItemId(), image.getItemQuantity(), cell, icon, sprite));
                }
                else
                {
                    // Keep the already-filtered native icon while the asset loads.
                    // Retry at the next pre-render boundary, without showing other recipes.
                    WidgetState.place(image, FilterLayout.icon(local, false));
                    spritesReady = false;
                }
            }
            else { WidgetState.place(image, icon); }
            if (name != null)
            {
                name.setXTextAlignment(1);
                WidgetState.place(name, new Rectangle(0, Math.max(0, cell.height - 28), cell.width, 14));
            }
            if (bars != null)
            {
                bars.setXTextAlignment(1);
                WidgetState.place(bars, new Rectangle(0, Math.max(14, cell.height - 14), cell.width, 14));
            }
        }
        // Publish the exact same root-relative geometry used for the native buttons.
        // Product canvas caches may still contain their previous-frame positions.
        renderFrame = new RenderFrame(root, area, newIcons);
        return spritesReady;
    }

    private boolean attachSearch()
    {
        Widget allButton = client.getWidget(InterfaceID.Smithing.MAKE_ALL);
        Rectangle all = WidgetGeometry.inRoot(allButton, root);
        if (all == null || all.width <= 0 || all.height <= 0 || root.getWidth() <= 0 || root.getHeight() <= 0)
        {
            return false;
        }
        // A game/another plugin may have rebuilt the dynamic children.
        if (!controls.isEmpty() && root.getChild(controls.get(0).getIndex()) != controls.get(0))
        {
            searchButton.clear(root);
            controls.clear();
        }
        Widget search = control(0, "Search", this::openSearch);
        String query = config.search();
        search.setSpriteId(-1); // Frame and icon are non-interactive sibling graphics.
        search.setItemId(-1);
        search.setName("Smithing filter: " + net.runelite.client.util.Text.escapeJagex(query.isEmpty() ? "All items" : query));
        search.setAction(1, "Clear filter");
        search.setAction(2, "Presets");
        search.setAction(3, "Save preset");
        search.setAction(4, "Delete preset");
        search.setAction(5, config.onlyMakeable() ? "Show all recipes" : "Only show makeable items");
        search.setOnOpListener((JavaScriptCallback) event -> {
            switch (event.getOp())
            {
                case 2: clearSearch(); break;
                case 3: openPresets(false, 0); break;
                case 4: openSavePreset(); break;
                case 5: openPresets(true, 0); break;
                case 6: toggleMakeable(); break;
                default: openSearch(); break;
            }
        });
        WidgetGeometry.placeInRoot(search, root, new Rectangle(all.x,
            all.y + all.height + quantityGap(all), all.width, all.height));
        searchButton.decorate(root, search, !query.trim().isEmpty() || config.onlyMakeable());
        return true;
    }

    private int quantityGap(Rectangle all)
    {
        int gap = Integer.MAX_VALUE;
        if (all != null)
        {
            for (int id = InterfaceID.Smithing.MAKE_1; id <= InterfaceID.Smithing.MAKE_X; id++)
            {
                Widget button = client.getWidget(id);
                if (button == null || button.isSelfHidden()) { continue; }
                Rectangle previous = WidgetGeometry.inRoot(button, root);
                if (previous == null || previous.height <= 0 || Math.abs(previous.x - all.x) > 1) { continue; }
                int distance = all.y - previous.y - previous.height;
                if (previous.y < all.y && distance >= 0) { gap = Math.min(gap, distance); }
            }
        }
        // Native smithing uses a 45px row pitch and 37px buttons. Use that gap
        // only while the neighboring quantity widgets are not initialized yet.
        return gap == Integer.MAX_VALUE ? 8 : gap;
    }

    private static boolean spriteReady(BufferedImage image)
    {
        if (image == null) { return false; }
        for (int y = 0; y < image.getHeight(); y++)
        {
            for (int x = 0; x < image.getWidth(); x++)
            {
                if ((image.getRGB(x, y) >>> 24) != 0) { return true; }
            }
        }
        return false;
    }

    List<Icon> getIcons() { return renderFrame.icons; }
    RenderFrame getRenderFrame() { return renderFrame; }

    static final class RenderFrame
    {
        static final RenderFrame EMPTY = new RenderFrame(null, new Rectangle(), Collections.emptyList());
        final Widget root;
        final Rectangle content;
        final List<Icon> icons;
        RenderFrame(Widget root, Rectangle content, List<Icon> icons)
        {
            this.root = root;
            this.content = new Rectangle(content);
            this.icons = Collections.unmodifiableList(new ArrayList<>(icons));
        }
    }

    static final class Icon
    {
        final Widget button, source;
        final int itemId, quantity;
        final Rectangle cell, local;
        final BufferedImage sprite;
        Icon(Widget button, Widget source, int itemId, int quantity, Rectangle cell, Rectangle local, BufferedImage sprite)
        {
            this.button = button; this.source = source; this.itemId = itemId; this.quantity = quantity;
            this.cell = new Rectangle(cell); this.local = new Rectangle(local); this.sprite = sprite;
        }
    }
}
