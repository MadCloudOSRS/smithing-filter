package nl.cloudshift.smithing;
import java.util.HashMap;
import java.util.Map;
import net.runelite.client.config.ConfigManager;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class MetalSearchMemoryTest
{
    private ConfigManager manager;
    private final Map<String, String> saved = new HashMap<>();
    @Before public void setup()
    {
        manager = mock(ConfigManager.class);
        when(manager.getConfiguration(eq(SmithingFilterConfig.GROUP), anyString())).thenAnswer(i -> saved.get(i.getArgument(1)));
        doAnswer(i -> { saved.put(i.getArgument(1), i.getArgument(2)); return null; })
            .when(manager).setConfiguration(eq(SmithingFilterConfig.GROUP), anyString(), anyString());
    }
    @Test public void legacySearchSeedsOnlyFirstMetalAndNewMetalsStartBlank()
    {
        assertEquals("platebody", MetalSearchMemory.load(manager, 2361, "platebody"));
        assertEquals("", MetalSearchMemory.load(manager, 2363, "platebody"));
    }
    @Test public void savedEmptyValueAndOtherMetalSearchSurviveSubsequentLoads()
    {
        MetalSearchMemory.load(manager, 2361, "platebody");
        MetalSearchMemory.save(manager, 2361, ""); MetalSearchMemory.save(manager, 2363, "dart");
        assertEquals("", MetalSearchMemory.load(manager, 2361, "dart"));
        assertEquals("dart", MetalSearchMemory.load(manager, 2363, ""));
    }
}
