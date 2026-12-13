package nl.cloudshift.smithing;

import java.awt.Rectangle;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import net.runelite.api.Client;
import net.runelite.api.EnumComposition;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.game.chatbox.ChatboxTextMenuInput;
import java.util.LinkedHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import net.runelite.api.MenuAction;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.client.callback.ClientThread;
import net.runelite.api.ItemComposition;
import net.runelite.api.ScriptEvent;
import net.runelite.api.SpriteID;
import net.runelite.api.events.ClientTick;
import net.runelite.api.events.ScriptPreFired;
import net.runelite.api.events.ScriptPostFired;
import net.runelite.api.events.BeforeRender;
import net.runelite.api.events.PostClientTick;
import net.runelite.client.util.AsyncBufferedImage;
import java.awt.image.BufferedImage;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.vars.InputType;
import net.runelite.api.widgets.JavaScriptCallback;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetType;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.chatbox.ChatboxPanelManager;
import net.runelite.client.game.chatbox.ChatboxTextInput;
import org.mockito.ArgumentCaptor;
import java.util.function.Consumer;
import org.junit.Before;
import org.junit.Test;
import org.mockito.invocation.InvocationOnMock;
import org.mockito.stubbing.Answer;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class SmithingFilterPluginTest
{
    private SmithingFilterPlugin plugin;
    private SmithingFilterConfig config;
    private ConfigManager manager;
    private Client client;
    private ClientThread clientThread;
    private ChatboxPanelManager chatbox;
    private ItemManager items;
    private Fake root, dagger, plate, unavailable, all;
    private final Map<Integer, Widget> widgets = new HashMap<>();
    private final Map<String, String> preferences = new HashMap<>();

    @Before public void setup() throws Exception
    {
        plugin = new SmithingFilterPlugin();
        client = mock(Client.class);
        when(client.getVarcIntValue(VarClientID.MESLAYERMODE)).thenReturn(InputType.RUNELITE_CHATBOX_PANEL.getType());
        config = mock(SmithingFilterConfig.class);
        manager = mock(ConfigManager.class);
        clientThread = mock(ClientThread.class);
        doAnswer(i -> { ((Runnable)i.getArgument(0)).run(); return null; })
            .when(clientThread).invoke(any(Runnable.class));
        doAnswer(i -> { ((Runnable)i.getArgument(0)).run(); return null; })
            .when(clientThread).invokeLater(any(Runnable.class));
        chatbox = mock(ChatboxPanelManager.class);
        inject("clientThread", clientThread); inject("chatbox", chatbox);
        items = mock(ItemManager.class);
        AsyncBufferedImage sprite = new AsyncBufferedImage(clientThread, 36, 32, BufferedImage.TYPE_INT_ARGB);
        sprite.setRGB(16, 16, 0xff225533);
        sprite.loaded();
        when(items.getImage(anyInt(), anyInt(), anyBoolean())).thenReturn(sprite);
        root = new Fake(null, 0, 0, 500, 340);
        root.values.put("Id", InterfaceID.Smithing.UNIVERSE);
        dagger = product(InterfaceID.Smithing.DAGGER, 12, 40, 1211, "Dagger");
        plate = product(InterfaceID.Smithing.PLATEBODY, 150, 210, 1123, "Platebody");
        unavailable = product(InterfaceID.Smithing.CLAWS, 230, 265, 3100, "Claws");
        unavailable.values.put("Hidden", true);
        Fake last = product(InterfaceID.Smithing.OTHER_6, 380, 265, -1, "");
        last.values.put("Hidden", true);
        all = new Fake(root, 458, 260, 34, 30);
        widgets.put(InterfaceID.Smithing.MAKE_1, new Fake(root, 458, 40, 34, 30).widget);
        widgets.put(InterfaceID.Smithing.MAKE_ALL, all.widget);
        widgets.put(InterfaceID.Smithing.MAKE_X, new Fake(root, 458, 222, 34, 30).widget);
        widgets.put(InterfaceID.Smithing.UNIVERSE, root.widget);
        when(client.getWidget(anyInt())).thenAnswer(i -> widgets.get(i.getArgument(0)));
        when(config.search()).thenReturn("adamant platebody");
        when(manager.getConfiguration(eq(SmithingFilterConfig.GROUP), anyString()))
            .thenAnswer(i -> preferences.get(i.getArgument(1)));
        doAnswer(i -> { storeSetting(i.getArgument(1), i.getArgument(2)); return null; })
            .when(manager).setConfiguration(eq(SmithingFilterConfig.GROUP), anyString(), anyString());
        doAnswer(i -> { storeSetting(i.getArgument(1), i.getArgument(2)); return null; })
            .when(manager).setConfiguration(eq(SmithingFilterConfig.GROUP), anyString(), anyBoolean());
        when(config.presets()).thenReturn("Platebodies=platebody; Bodies=body; Darts=dart; Nails=nails");
        when(config.expand()).thenReturn(true);
        when(items.getItemComposition(anyInt())).thenAnswer(i -> {
            ItemComposition item = mock(ItemComposition.class);
            int id = i.getArgument(0);
            when(item.getName()).thenReturn(id == 1123 ? "Adamant platebody" : id == 1111 ? "Adamant chainbody" : "Adamant dagger");
            return item;
        });
        inject("client", client); inject("config", config);
        inject("configManager", manager); inject("itemManager", items);
    }

    private void storeSetting(String key, Object value)
    {
        preferences.put(key, String.valueOf(value));
        switch (key)
        {
            case "search": when(config.search()).thenReturn(String.valueOf(value)); break;
            case "presets": when(config.presets()).thenReturn(String.valueOf(value)); break;
            case "onlyMakeable": when(config.onlyMakeable()).thenReturn((Boolean)value); break;
            case "rememberPerMetal": when(config.rememberPerMetal()).thenReturn((Boolean)value); break;
        }
    }

    private void op(int number)
    {
        Fake f = (Fake) mockingDetails(root.children[0]).getMockCreationSettings().getDefaultAnswer();
        Object[] listener = (Object[]) f.values.get("OnOpListener");
        ScriptEvent event = mock(ScriptEvent.class); when(event.getOp()).thenReturn(number);
        ((JavaScriptCallback) listener[0]).run(event);
    }

    private AtomicInteger metalMemory()
    {
        AtomicInteger bar = new AtomicInteger(2361);
        EnumComposition mapping = mock(EnumComposition.class);
        when(client.getEnum(1253)).thenReturn(mapping);
        when(mapping.getIntValue(anyInt())).thenAnswer(i -> bar.get());
        when(config.rememberPerMetal()).thenReturn(true);
        return bar;
    }

    private void inject(String name, Object value) throws Exception
    {
        Field f = SmithingFilterPlugin.class.getDeclaredField(name);
        f.setAccessible(true); f.set(plugin, value);
    }

    private Fake product(int id, int x, int y, int item, String name)
    {
        Fake p = new Fake(root, x, y, 70, 60);
        p.values.put("Id", id);
        Fake label = new Fake(p, 0, 31, 70, 13); label.values.put("Text", name); label.values.put("Type", WidgetType.TEXT);
        Fake bars = new Fake(p, 0, 43, 70, 13); bars.values.put("Text", "5 bars"); bars.values.put("Type", WidgetType.TEXT);
        Fake icon = new Fake(p, 6, 0, 36, 32);
        icon.values.put("Type", WidgetType.GRAPHIC);
        icon.values.put("ItemId", item); icon.values.put("ItemQuantity", 1);
        p.children = new Widget[]{label.widget, bars.widget, icon.widget};
        widgets.put(id, p.widget);
        return p;
    }

    private Widget sprite(int spriteId)
    {
        for (Widget child : root.children)
        {
            if (child != null && child.getType() == WidgetType.GRAPHIC && child.getSpriteId() == spriteId) { return child; }
        }
        return null;
    }

    private void tick() { plugin.onClientTick(new ClientTick()); }

    @Test public void filtersAndExpandsRealButtonWithoutChangingItsActions()
    {
        tick();
        assertTrue(dagger.widget.isSelfHidden());
        assertFalse(plate.widget.isSelfHidden());
        assertTrue(unavailable.widget.isSelfHidden());
        assertEquals(new Rectangle(12, 40, 438, 285), plate.widget.getBounds());
        assertEquals(1, plugin.getIcons().size());
        assertTrue(plate.widget.getChild(2).isSelfHidden());
        verify(plate.widget, never()).setAction(anyInt(), anyString());
        verify(plate.widget, never()).setOnOpListener(any(Object[].class));
        assertEquals(new Rectangle(458, 260, 34, 30), all.widget.getBounds());
    }

    @Test public void addsBankMagnifierDirectlyBelowAllAndClearsThroughContextAction()
    {
        tick();
        Widget magnifier = root.children[0];
        assertEquals(WidgetType.GRAPHIC, magnifier.getType());
        assertEquals(all.widget.getWidth(), magnifier.getWidth());
        assertEquals(all.widget.getHeight(), magnifier.getHeight());
        assertNotNull(sprite(SpriteID.BANK_SEARCH));
        assertEquals(all.widget.getBounds().y + all.widget.getHeight() + 8, magnifier.getBounds().y);
        assertTrue(root.widget.getBounds().contains(magnifier.getBounds()));
        Fake f = (Fake) mockingDetails(magnifier).getMockCreationSettings().getDefaultAnswer();
        Object[] listener = (Object[]) f.values.get("OnOpListener");
        ScriptEvent event = mock(ScriptEvent.class); when(event.getOp()).thenReturn(2);
        ((JavaScriptCallback) listener[0]).run(event);
        verify(manager).setConfiguration(SmithingFilterConfig.GROUP, "search", "");
    }

    @Test public void magnifierAndLayoutDoNotDependOnFirstCanvasDraw()
    {
        // RuneLite caches canvas coordinates during drawing. Before the first draw,
        // every widget can have (0,0) despite valid relative positions and sizes.
        for (Widget w : widgets.values())
        {
            Fake f = (Fake) mockingDetails(w).getMockCreationSettings().getDefaultAnswer();
            f.staleCanvas = true;
        }
        tick();
        assertEquals(12, root.children.length);
        assertEquals(1, plugin.getIcons().size());
        assertTrue(dagger.widget.isSelfHidden());
        assertEquals(all.widget.getRelativeY() + all.widget.getHeight() + 8,
            root.children[0].getRelativeY());
    }

    @Test public void retriesWhenProductsHaveNotBeenSizedYet()
    {
        Map<Fake, Integer> heights = new HashMap<>();
        for (int id = InterfaceID.Smithing.DAGGER; id <= InterfaceID.Smithing.OTHER_6; id++)
        {
            Widget w = widgets.get(id);
            if (w != null)
            {
                Fake f = (Fake) mockingDetails(w).getMockCreationSettings().getDefaultAnswer();
                heights.put(f, (Integer)f.values.get("OriginalHeight"));
                f.values.put("OriginalHeight", 0);
            }
        }
        tick();
        // Search is independent of product discovery and must already be visible.
        assertTrue(root.children.length >= 1);
        heights.forEach((f, height) -> f.values.put("OriginalHeight", height));
        tick();
        assertEquals(1, plugin.getIcons().size());
    }

    @Test public void positionsMagnifierThroughNestedQuantityParentAtNonzeroScreenOrigin()
    {
        root.values.put("OriginalX", 90); root.values.put("OriginalY", 130);
        Fake quantities = new Fake(root, 458, 40, 37, 37);
        all = new Fake(quantities, 0, 180, 37, 37);
        widgets.put(InterfaceID.Smithing.MAKE_ALL, all.widget);
        widgets.put(InterfaceID.Smithing.MAKE_1, new Fake(quantities, 0, 0, 37, 37).widget);
        widgets.put(InterfaceID.Smithing.MAKE_X, new Fake(quantities, 0, 135, 37, 37).widget);
        tick();
        Widget magnifier = root.children[0];
        assertEquals(265, magnifier.getRelativeY());
        assertEquals(all.widget.getBounds().y + all.widget.getHeight() + 8, magnifier.getBounds().y);
        assertEquals(all.widget.getBounds().x, magnifier.getBounds().x);
    }

    @Test public void currentGameChildrenAndHighlightedLastProductAreDetected()
    {
        // Current smithing_item creates [icon, name, bars], inserting a rectangle
        // at the front for the last selected recipe. Neither layout has icon at 2.
        dagger.children = new Widget[]{dagger.children[2], dagger.children[0], dagger.children[1]};
        Fake selected = new Fake(plate, 0, 0, 70, 60);
        selected.values.put("Type", WidgetType.RECTANGLE);
        plate.children = new Widget[]{selected.widget, plate.children[2], plate.children[0], plate.children[1]};
        tick();
        assertTrue(dagger.widget.isSelfHidden());
        assertFalse(plate.widget.isSelfHidden());
        assertEquals(1, plugin.getIcons().size());
        assertEquals(plate.widget.getWidth(), selected.widget.getWidth());
        assertEquals(plate.widget.getHeight(), selected.widget.getHeight());
        plugin.onScriptPreFired(new ScriptPreFired(416));
        assertEquals(70, selected.widget.getWidth());
        assertEquals(60, selected.widget.getHeight());
    }

    @Test public void filterButtonTracksNativeQuantitySpacingRatherThanFixedGap()
    {
        for (int gap : new int[]{6, 12})
        {
            widgets.put(InterfaceID.Smithing.MAKE_X,
                new Fake(root, 458, 260 - 30 - gap, 34, 30).widget);
            tick();
            Widget search = root.children[0];
            assertEquals(gap, search.getBounds().y - all.widget.getBounds().y - all.widget.getHeight());
            assertEquals(all.widget.getBounds().x, search.getBounds().x);
            assertEquals(all.widget.getWidth(), search.getWidth());
        }
    }

    @Test public void searchOpensWithSavedValueAndEnterPersistsNewFilter() throws Exception
    {
        ChatboxPanelManager chatbox = mock(ChatboxPanelManager.class);
        ChatboxTextInput input = mock(ChatboxTextInput.class, org.mockito.Answers.RETURNS_SELF);
        when(chatbox.openTextInput(anyString())).thenReturn(input);
        inject("chatbox", chatbox);
        tick();
        Fake f = (Fake) mockingDetails(root.children[0]).getMockCreationSettings().getDefaultAnswer();
        Object[] listener = (Object[]) f.values.get("OnOpListener");
        ScriptEvent event = mock(ScriptEvent.class); when(event.getOp()).thenReturn(1);
        ((JavaScriptCallback) listener[0]).run(event);
        verify(input).value("adamant platebody");
        ArgumentCaptor<Consumer<String>> done = ArgumentCaptor.forClass(Consumer.class);
        verify(input).onDone(done.capture());
        done.getValue().accept("  rune platebody  ");
        verify(manager).setConfiguration(SmithingFilterConfig.GROUP, "search", "rune platebody");
    }

    private ChatboxTextInput openInput() throws Exception
    {
        ChatboxTextInput input = mock(ChatboxTextInput.class, org.mockito.Answers.RETURNS_SELF);
        when(chatbox.openTextInput(anyString())).thenReturn(input);
        String initial = config.search();
        when(input.getValue()).thenReturn(initial);
        tick();
        Fake f = (Fake) mockingDetails(root.children[0]).getMockCreationSettings().getDefaultAnswer();
        Object[] listener = (Object[]) f.values.get("OnOpListener");
        ScriptEvent event = mock(ScriptEvent.class); when(event.getOp()).thenReturn(1);
        ((JavaScriptCallback) listener[0]).run(event);
        when(chatbox.getCurrentInput()).thenReturn(input);
        return input;
    }

    @Test public void livePartialSearchIsCaseInsensitiveAndFindsBothBodies() throws Exception
    {
        Fake chain = product(InterfaceID.Smithing.CHAINBODY, 82, 40, 1111, "Chainbody");
        // Use the current game's children for every recipe in this test.
        for (Fake f : new Fake[]{dagger, plate, chain})
        {
            f.children = new Widget[]{f.children[2], f.children[0], f.children[1]};
        }
        ChatboxTextInput input = openInput();
        ArgumentCaptor<Consumer<String>> changed = ArgumentCaptor.forClass(Consumer.class);
        verify(input).onChanged(changed.capture());
        changed.getValue().accept("AdAmAnT"); tick();
        assertEquals("AdAmAnT", config.search());
        assertEquals(0, plugin.getIcons().size());
        assertFalse(dagger.widget.isSelfHidden());
        changed.getValue().accept("BoDy"); tick();
        assertEquals("BoDy", config.search());
        assertEquals(2, plugin.getIcons().size());
        assertTrue(dagger.widget.isSelfHidden());
        assertFalse(chain.widget.isSelfHidden());
        assertFalse(plate.widget.isSelfHidden());
        changed.getValue().accept(""); tick();
        assertEquals(0, plugin.getIcons().size());
        verify(chatbox, never()).close();
    }

    @Test public void walkClosesInputAndSavesEvenWithoutEnterOrChangeCallback() throws Exception
    {
        ChatboxTextInput input = openInput();
        when(input.getValue()).thenReturn("  BoDy  ");
        MenuOptionClicked event = mock(MenuOptionClicked.class);
        when(event.getMenuAction()).thenReturn(MenuAction.WALK);
        plugin.onMenuOptionClicked(event);
        verify(chatbox).close();
        assertEquals("BoDy", config.search());
        verify(event, never()).consume();
    }

    @Test public void productActionClosesInputAndRetainsLastTypedText() throws Exception
    {
        ChatboxTextInput input = openInput();
        when(input.getValue()).thenReturn("adamant");
        MenuOptionClicked event = mock(MenuOptionClicked.class);
        when(event.getMenuAction()).thenReturn(MenuAction.CC_OP);
        when(event.getWidget()).thenReturn(plate.widget);
        plugin.onMenuOptionClicked(event);
        verify(chatbox).close();
        assertEquals("adamant", config.search());
        verify(event, never()).consume();
    }

    @Test public void closingSmithingClosesInputAndSavesTypedText() throws Exception
    {
        ChatboxTextInput input = openInput();
        when(input.getValue()).thenReturn("body");
        root.values.put("Hidden", true); tick();
        verify(chatbox).close();
        assertEquals("body", config.search());
    }

    @Test public void naturalInputCloseSavesAndNeverDismissesReplacementInput() throws Exception
    {
        ChatboxTextInput input = openInput();
        when(input.getValue()).thenReturn("body");
        ArgumentCaptor<Runnable> closed = ArgumentCaptor.forClass(Runnable.class);
        verify(input).onClose(closed.capture());
        closed.getValue().run();
        assertEquals("body", config.search());
        when(chatbox.getCurrentInput()).thenReturn(mock(ChatboxTextInput.class));
        root.values.put("Hidden", true); tick();
        verify(chatbox, never()).close();
    }

    @Test public void clickingInsideInputDoesNotCloseIt() throws Exception
    {
        openInput();
        Fake container = new Fake(null, 0, 0, 100, 100);
        container.values.put("Id", 12345);
        when(chatbox.getContainerWidget()).thenReturn(container.widget);
        MenuOptionClicked event = mock(MenuOptionClicked.class);
        when(event.getMenuAction()).thenReturn(MenuAction.CC_OP);
        when(event.getWidget()).thenReturn(container.widget);
        plugin.onMenuOptionClicked(event);
        verify(chatbox, never()).close();
    }

    @Test public void nativeAmountPromptIsNotClosedByDeferredFilterDismissal() throws Exception
    {
        openInput();
        when(client.getVarcIntValue(VarClientID.MESLAYERMODE)).thenReturn(1);
        MenuOptionClicked event = mock(MenuOptionClicked.class);
        when(event.getMenuAction()).thenReturn(MenuAction.CC_OP);
        when(event.getWidget()).thenReturn(all.widget);
        plugin.onMenuOptionClicked(event);
        verify(chatbox, never()).close();
        verify(event, never()).consume();
    }

    @Test public void searchButtonDrawsNativeFrameAndLeavesQuantityButtonUntouched()
    {
        Fake fill = new Fake(all, 1, 1, 32, 28);
        fill.values.put("Type", WidgetType.GRAPHIC);
        fill.values.put("SpriteId", 833);
        fill.values.put("SpriteTiling", true);
        Fake corner = new Fake(all, 0, 0, 9, 9);
        corner.values.put("Type", WidgetType.GRAPHIC);
        corner.values.put("SpriteId", 913);
        Fake text = new Fake(all, 0, 0, 34, 30);
        text.values.put("Type", WidgetType.TEXT); text.values.put("Text", "All");
        all.children = new Widget[]{fill.widget, corner.widget, text.widget};
        tick();
        Widget filter = root.children[0];
        assertEquals(all.widget.getWidth(), filter.getWidth());
        assertEquals(0, filter.getChildren().length);
        assertNotNull(sprite(SpriteID.RESIZEABLE_MODE_SIDE_PANEL_BACKGROUND));
        assertNotNull(sprite(SpriteID.EQUIPMENT_BUTTON_METAL_CORNER_TOP_LEFT_HOVERED));
        assertNotNull(sprite(SpriteID.BANK_SEARCH));
        assertTrue(sprite(SpriteID.RESIZEABLE_MODE_SIDE_PANEL_BACKGROUND).getSpriteTiling());
        assertEquals(9, sprite(SpriteID.EQUIPMENT_BUTTON_METAL_CORNER_TOP_LEFT_HOVERED).getWidth());
        assertEquals(3, all.children.length);
        assertEquals("All", all.children[2].getText());
        verify(all.widget, never()).deleteAllChildren();
        verify(all.widget, never()).setAction(anyInt(), anyString());
    }

    @Test public void restoresBeforeNativeScriptAndAcceptsRebuiltChildren()
    {
        tick();
        ScriptPreFired event = new ScriptPreFired(416);
        plugin.onScriptPreFired(event);
        assertEquals(new Rectangle(150, 210, 70, 60), plate.widget.getBounds());
        assertFalse(plate.widget.getChild(2).isSelfHidden());
        assertFalse(dagger.widget.isSelfHidden());
        // Inventory/metal update recreates dynamic item children, as the game script does.
        Fake rebuilt = new Fake(plate, 6, 0, 36, 32);
        rebuilt.values.put("Type", WidgetType.GRAPHIC);
        rebuilt.values.put("ItemId", 1211); rebuilt.values.put("ItemQuantity", 1);
        plate.children[2] = rebuilt.widget;
        Fake rebuiltLabel = new Fake(plate, 0, 31, 70, 13);
        rebuiltLabel.values.put("Text", "Dagger");
        rebuiltLabel.values.put("Type", WidgetType.TEXT);
        plate.children[0] = rebuiltLabel.widget;
        plugin.onScriptPostFired(new ScriptPostFired(416));
        tick();
        assertTrue(plate.widget.isSelfHidden());
        assertTrue(plugin.getIcons().isEmpty());
    }

    @Test public void clearingFilterRestoresOriginalLayoutAndNeverUnlocksHiddenProducts() throws Exception
    {
        tick();
        when(config.search()).thenReturn("");
        injectDirty(); tick();
        assertFalse(dagger.widget.isSelfHidden());
        assertFalse(plate.widget.isSelfHidden());
        assertTrue(unavailable.widget.isSelfHidden());
        assertTrue(plugin.getIcons().isEmpty());
        assertEquals(new Rectangle(12, 40, 70, 60), dagger.widget.getBounds());
        assertEquals(new Rectangle(150, 210, 70, 60), plate.widget.getBounds());
        assertEquals(new Rectangle(156, 210, 36, 32), plate.widget.getChild(2).getBounds());
        assertFalse(plate.widget.getChild(2).isSelfHidden());
        assertEquals(31, plate.widget.getChild(0).getRelativeY());
        assertEquals(43, plate.widget.getChild(1).getRelativeY());
        assertNotNull(sprite(SpriteID.BANK_SEARCH));
    }

    @Test public void initiallyBlankOrWhitespaceFilterNeverMutatesRecipePresentation() throws Exception
    {
        for (String query : new String[]{"", "  ", "\t \n"})
        {
            when(config.search()).thenReturn(query); injectDirty(); tick();
            assertEquals(new Rectangle(150, 210, 70, 60), plate.widget.getBounds());
            assertTrue(plugin.getIcons().isEmpty());
            assertFalse(plate.widget.getChild(2).isSelfHidden());
            assertNotNull(sprite(SpriteID.BANK_SEARCH));
        }
        verify(plate.widget, never()).setOriginalX(anyInt());
        verify(plate.widget, never()).setOriginalWidth(anyInt());
        verify(plate.widget.getChild(2), never()).setHidden(anyBoolean());
    }

    @Test public void clearingNoMatchesRemovesEmptyMessageAndRestoresGrid() throws Exception
    {
        when(config.search()).thenReturn("no such recipe"); tick();
        Widget message = null;
        for (Widget child : root.children)
        {
            if (child != null && child.getText() != null && child.getText().startsWith("No matching items")) { message = child; }
        }
        assertNotNull(message); assertFalse(message.isSelfHidden());
        when(config.search()).thenReturn(""); injectDirty(); tick();
        assertTrue(message.isSelfHidden());
        assertFalse(plate.widget.isSelfHidden());
        assertEquals(new Rectangle(150, 210, 70, 60), plate.widget.getBounds());
        assertTrue(plugin.getIcons().isEmpty());
    }

    @Test public void broadSearchMatchingEverythingKeepsOriginalGrid() throws Exception
    {
        when(config.search()).thenReturn("AdAmAnT"); tick();
        assertEquals(new Rectangle(12, 40, 70, 60), dagger.widget.getBounds());
        assertEquals(new Rectangle(150, 210, 70, 60), plate.widget.getBounds());
        assertFalse(plate.widget.getChild(2).isSelfHidden());
        assertTrue(plugin.getIcons().isEmpty());
    }

    @Test public void searchButtonStateTracksSearchRatherThanSelectedAllButton() throws Exception
    {
        Fake selectedCorner = new Fake(all, 0, 0, 9, 9);
        selectedCorner.values.put("Type", WidgetType.GRAPHIC);
        selectedCorner.values.put("SpriteId", SpriteID.EQUIPMENT_BUTTON_METAL_CORNER_TOP_LEFT_HOVERED);
        all.children = new Widget[]{selectedCorner.widget};
        when(config.search()).thenReturn(""); tick();
        assertNotNull(sprite(SpriteID.WORLD_MAP_BUTTON_METAL_CORNER_TOP_LEFT));
        assertNull(sprite(SpriteID.EQUIPMENT_BUTTON_METAL_CORNER_TOP_LEFT_HOVERED));
        when(config.search()).thenReturn("body"); injectDirty(); tick();
        assertNull(sprite(SpriteID.WORLD_MAP_BUTTON_METAL_CORNER_TOP_LEFT));
        assertNotNull(sprite(SpriteID.EQUIPMENT_BUTTON_METAL_CORNER_TOP_LEFT_HOVERED));
        when(config.search()).thenReturn(""); injectDirty(); tick();
        assertNotNull(sprite(SpriteID.WORLD_MAP_BUTTON_METAL_CORNER_TOP_LEFT));
        assertNull(sprite(SpriteID.EQUIPMENT_BUTTON_METAL_CORNER_TOP_LEFT_HOVERED));
        assertEquals(SpriteID.EQUIPMENT_BUTTON_METAL_CORNER_TOP_LEFT_HOVERED, selectedCorner.widget.getSpriteId());
    }

    private void injectDirty() throws Exception
    {
        Field f = SmithingFilterPlugin.class.getDeclaredField("dirty");
        f.setAccessible(true); f.setBoolean(plugin, true);
    }

    @Test public void disablingEnlargementRestoresNativeSprite() throws Exception
    {
        tick(); when(config.expand()).thenReturn(false); injectDirty(); tick();
        assertTrue(plugin.getIcons().isEmpty());
        assertFalse(plate.widget.getChild(2).isSelfHidden());
        assertEquals(36, plate.widget.getChild(2).getWidth());
    }

    @Test public void closeRestoresAllGeometryAndRemovesOnlyOwnControls()
    {
        Fake other = new Fake(root, 0, 0, 1, 1);
        root.children = new Widget[]{other.widget};
        tick(); root.values.put("Hidden", true); tick();
        assertEquals(new Rectangle(150, 210, 70, 60), plate.widget.getBounds());
        assertFalse(dagger.widget.isSelfHidden());
        assertFalse(plate.widget.getChild(2).isSelfHidden());
        assertArrayEquals(new Widget[]{other.widget}, root.children);
        assertTrue(plugin.getIcons().isEmpty());
    }

    @Test public void searchesAreRememberedSeparatelyForEachMetalAndOnReopen() throws Exception
    {
        AtomicInteger bar = metalMemory();
        ChatboxTextInput adamant = openInput();
        when(adamant.getValue()).thenReturn("body");
        ArgumentCaptor<Consumer<String>> changed = ArgumentCaptor.forClass(Consumer.class);
        verify(adamant).onChanged(changed.capture()); changed.getValue().accept("body");
        assertEquals("body", preferences.get("metalSearch_2361"));
        bar.set(2363); tick();
        assertEquals("", config.search());
        ChatboxTextInput rune = openInput();
        when(rune.getValue()).thenReturn("dart");
        changed = ArgumentCaptor.forClass(Consumer.class);
        verify(rune).onChanged(changed.capture()); changed.getValue().accept("dart");
        bar.set(2361); tick();
        assertEquals("body", config.search());
        assertEquals("dart", preferences.get("metalSearch_2363"));
        root.values.put("Hidden", true); tick();
        root.values.put("Hidden", false); tick();
        assertEquals("body", config.search());
        verify(client, atLeastOnce()).getVarbitValue(VarbitID.SMITHING_BAR_TYPE);
    }

    @Test public void delayedSearchCallbackCannotOverwriteAnotherMetal() throws Exception
    {
        AtomicInteger bar = metalMemory();
        ChatboxTextInput input = openInput();
        ArgumentCaptor<Consumer<String>> changed = ArgumentCaptor.forClass(Consumer.class);
        verify(input).onChanged(changed.capture());
        bar.set(2363); tick();
        assertEquals("", config.search());
        changed.getValue().accept("late adamant text");
        assertEquals("", config.search());
        assertEquals("late adamant text", preferences.get("metalSearch_2361"));
    }

    @Test public void disablingMetalMemoryKeepsSharedSearchWhenMetalChanges()
    {
        AtomicInteger bar = metalMemory(); when(config.rememberPerMetal()).thenReturn(false);
        tick(); bar.set(2363); tick();
        assertEquals("adamant platebody", config.search());
        assertFalse(preferences.containsKey("metalSearch_2361"));
    }

    @Test public void makeableFilterUsesNativeLevelAndMaterialStateAndRefreshesInPlace() throws Exception
    {
        when(config.search()).thenReturn(""); when(config.onlyMakeable()).thenReturn(true);
        dagger.children[0].setTextColor(0xffffff); dagger.children[1].setTextColor(0x00ff00);
        plate.children[0].setTextColor(0xffffff); plate.children[1].setTextColor(0x00ff00);
        tick(); assertTrue(plugin.getIcons().isEmpty());
        plate.children[1].setTextColor(0xff981f); tick();
        assertTrue(plate.widget.isSelfHidden()); assertFalse(dagger.widget.isSelfHidden());
        assertEquals(1, plugin.getIcons().size());
        plate.children[1].setTextColor(0x00ff00); tick();
        assertFalse(plate.widget.isSelfHidden()); assertTrue(plugin.getIcons().isEmpty());
        plate.children[0].setTextColor(0); tick();
        assertTrue(plate.widget.isSelfHidden()); // insufficient level or a disabled recipe
        assertTrue(unavailable.widget.isSelfHidden());
    }

    @Test public void makeableFilterCombinesWithTextAndClearDisablesBoth() throws Exception
    {
        when(config.search()).thenReturn("platebody"); when(config.onlyMakeable()).thenReturn(true);
        dagger.children[0].setTextColor(0xffffff); dagger.children[1].setTextColor(0x00ff00);
        plate.children[0].setTextColor(0xffffff); plate.children[1].setTextColor(0xff981f);
        tick();
        assertTrue(dagger.widget.isSelfHidden()); assertTrue(plate.widget.isSelfHidden());
        op(2); tick();
        assertEquals("", config.search()); assertFalse(config.onlyMakeable());
        assertFalse(dagger.widget.isSelfHidden()); assertFalse(plate.widget.isSelfHidden());
        assertEquals(new Rectangle(150, 210, 70, 60), plate.widget.getBounds());
    }

    @Test public void makeableContextOptionPersistsToggle()
    {
        when(config.search()).thenReturn(""); tick(); op(6); tick();
        assertTrue(config.onlyMakeable()); assertEquals("true", preferences.get("onlyMakeable"));
        op(6); tick(); assertFalse(config.onlyMakeable());
    }

    private Map<String, Runnable> presetMenu(ChatboxTextMenuInput menu)
    {
        Map<String, Runnable> entries = new LinkedHashMap<>();
        when(chatbox.openTextMenuInput(anyString())).thenReturn(menu);
        doAnswer(i -> { entries.put(i.getArgument(0), i.getArgument(1)); return menu; })
            .when(menu).option(anyString(), any(Runnable.class));
        return entries;
    }

    @Test public void presetMenuAppliesDeletesAndPagesSavedQueries()
    {
        ChatboxTextMenuInput menu = mock(ChatboxTextMenuInput.class, org.mockito.Answers.RETURNS_SELF);
        Map<String, Runnable> entries = presetMenu(menu);
        tick(); op(3);
        assertEquals(3, entries.size());
        entries.get("Bodies").run(); tick(); assertEquals("body", config.search());
        Runnable next = entries.get("Next page"); entries.clear(); next.run();
        assertTrue(entries.containsKey("Nails")); assertTrue(entries.containsKey("Previous page"));
        entries.clear(); op(5); entries.get("Bodies").run();
        assertFalse(PresetCodec.read(config.presets()).containsKey("Bodies"));
        assertNotNull(preferences.get("presets"));
    }

    @Test public void savingPresetCapturesTypedSearchNotPresetName() throws Exception
    {
        ChatboxTextInput search = openInput(); when(search.getValue()).thenReturn("body");
        ChatboxTextInput name = mock(ChatboxTextInput.class, org.mockito.Answers.RETURNS_SELF);
        when(chatbox.openTextInput(anyString())).thenReturn(name);
        op(4);
        ArgumentCaptor<Predicate<String>> done = ArgumentCaptor.forClass(Predicate.class);
        verify(name).onDone(done.capture());
        assertTrue(done.getValue().test("Armor"));
        assertEquals("body", PresetCodec.read(config.presets()).get("Armor"));
        assertEquals("body", config.search());
        assertFalse(done.getValue().test("bad;name"));
        assertFalse(PresetCodec.read(config.presets()).containsKey("bad;name"));
    }

    @Test public void walkingDismissesPresetNameInputWithoutSavingNameAsSearch()
    {
        ChatboxTextInput name = mock(ChatboxTextInput.class, org.mockito.Answers.RETURNS_SELF);
        when(chatbox.openTextInput(anyString())).thenReturn(name);
        tick(); op(4); when(chatbox.getCurrentInput()).thenReturn(name);
        when(name.getValue()).thenReturn("unfinished preset name");
        MenuOptionClicked event = mock(MenuOptionClicked.class); when(event.getMenuAction()).thenReturn(MenuAction.WALK);
        plugin.onMenuOptionClicked(event);
        verify(chatbox).close(); assertEquals("adamant platebody", config.search());
    }

    @Test public void initialInterfaceIsFilteredBeforeItsFirstPaintWithoutWaitingForClientTick()
    {
        plugin.onBeforeRender(new BeforeRender());
        assertTrue(dagger.widget.isSelfHidden());
        assertEquals(new Rectangle(12, 40, 438, 285), plate.widget.getBounds());
        assertEquals(1, plugin.getIcons().size());
        assertNotNull(plugin.getIcons().get(0).sprite);
    }

    @Test public void scriptRebuildReappliesFilterAtScriptCompletionWithoutAnUnfilteredFrame()
    {
        tick();
        plugin.onScriptPreFired(new ScriptPreFired(416));
        assertFalse(dagger.widget.isSelfHidden());
        assertTrue(plugin.getIcons().isEmpty());
        plugin.onScriptPostFired(new ScriptPostFired(416));
        // No subsequent ClientTick occurs between the script and these assertions.
        assertTrue(dagger.widget.isSelfHidden());
        assertEquals(new Rectangle(12, 40, 438, 285), plate.widget.getBounds());
        assertEquals(1, plugin.getIcons().size());
    }

    @Test public void frameBoundaryCatchesInterfaceLoadedAfterTheClientTick()
    {
        widgets.remove(InterfaceID.Smithing.UNIVERSE); tick();
        widgets.put(InterfaceID.Smithing.UNIVERSE, root.widget);
        plugin.onPostClientTick(new PostClientTick());
        assertTrue(dagger.widget.isSelfHidden());
        assertEquals(1, plugin.getIcons().size());
    }

    @Test public void nestedNativeScriptsDoNotPublishPartlyRebuiltWidgets()
    {
        tick();
        plugin.onScriptPreFired(new ScriptPreFired(415));
        plugin.onScriptPreFired(new ScriptPreFired(416));
        plugin.onScriptPostFired(new ScriptPostFired(416));
        assertTrue(plugin.getIcons().isEmpty());
        plugin.onScriptPostFired(new ScriptPostFired(415));
        assertEquals(1, plugin.getIcons().size());
        assertTrue(dagger.widget.isSelfHidden());
    }

    @Test public void loadingSpriteNeverRestoresOtherRecipesAndRetriesBeforePainting()
    {
        AsyncBufferedImage delayed = new AsyncBufferedImage(clientThread, 36, 32, BufferedImage.TYPE_INT_ARGB);
        when(items.getImage(anyInt(), anyInt(), anyBoolean())).thenReturn(delayed);
        plugin.onBeforeRender(new BeforeRender());
        assertTrue(dagger.widget.isSelfHidden());
        assertFalse(plate.widget.getChild(2).isSelfHidden());
        assertTrue(plugin.getIcons().isEmpty());
        delayed.setRGB(10, 10, 0xff225533); delayed.loaded();
        plugin.onBeforeRender(new BeforeRender());
        assertEquals(1, plugin.getIcons().size());
        assertTrue(plate.widget.getChild(2).isSelfHidden());
    }

    /** Mutable widgets exercise successive layouts/restores, rather than constant stub getters. */
    static class Fake implements Answer<Object>
    {
        final Map<String, Object> values = new HashMap<>();
        final Fake parent;
        final Widget widget;
        Widget[] children = new Widget[0];
        boolean staleCanvas;
        Fake(Fake parent, int x, int y, int w, int h)
        {
            this.parent = parent;
            values.put("OriginalX", x); values.put("OriginalY", y);
            values.put("OriginalWidth", w); values.put("OriginalHeight", h);
            values.put("ItemId", -1); values.put("Text", "");
            widget = mock(Widget.class, this);
        }
        @Override public Object answer(InvocationOnMock call) throws Throwable
        {
            String n = call.getMethod().getName();
            switch (n)
            {
                case "getBounds":
                    Rectangle r = new Rectangle((int)values.get("OriginalX"), (int)values.get("OriginalY"),
                        (int)values.get("OriginalWidth"), (int)values.get("OriginalHeight"));
                    if (staleCanvas) { r.x = 0; r.y = 0; }
                    else if (parent != null) { Rectangle p = parent.widget.getBounds(); r.translate(p.x, p.y); }
                    return r;
                case "getParent": return parent == null ? null : parent.widget;
                case "getChild": int index = call.getArgument(0); return index < children.length ? children[index] : null;
                case "getChildren": case "getDynamicChildren": return children;
                case "setChildren": children = call.getArgument(0); return null;
                case "deleteAllChildren": children = new Widget[0]; return null;
                case "createChild":
                    Fake child = new Fake(this, 0, 0, 0, 0);
                    child.values.put("Index", children.length);
                    child.values.put("Type", call.getArgument(1));
                    children = Arrays.copyOf(children, children.length + 1);
                    children[children.length - 1] = child.widget; return child.widget;
                case "isSelfHidden": return values.getOrDefault("Hidden", false);
                case "isHidden": return (boolean)values.getOrDefault("Hidden", false) || (parent != null && parent.widget.isHidden());
                case "getRelativeX": return values.get("OriginalX");
                case "getRelativeY": return values.get("OriginalY");
                case "getWidth": return values.get("OriginalWidth");
                case "getHeight": return values.get("OriginalHeight");
            }
            if (n.startsWith("set") && call.getArguments().length > 0)
            {
                // Keep callback varargs as an array, even Mockito's expanded arguments.
                values.put(n.substring(3), n.equals("setOnOpListener") ? call.getRawArguments()[0] : call.getArgument(0));
                return call.getMethod().getReturnType() == Widget.class ? widget : null;
            }
            if (n.startsWith("get") && values.containsKey(n.substring(3))) { return values.get(n.substring(3)); }
            return org.mockito.Answers.RETURNS_DEFAULTS.answer(call);
        }
    }
}
