package nl.cloudshift.smithing;
import java.util.LinkedHashMap;
import org.junit.Test;
import static org.junit.Assert.*;

public class PresetCodecTest
{
    @Test public void presetsRoundTripIncludingEmptySearchAndMultipleWords()
    {
        LinkedHashMap<String, String> presets = PresetCodec.read("Platebodies=adamant platebody; All=; Bad entry\nDarts=dart");
        assertEquals(3, presets.size()); assertEquals("", presets.get("All"));
        assertEquals(presets, PresetCodec.read(PresetCodec.write(presets)));
    }
    @Test public void matchingNameUpdatesCaseInsensitivelyWithoutDuplicating()
    {
        LinkedHashMap<String, String> presets = PresetCodec.read("Bodies=body; Darts=dart");
        PresetCodec.put(presets, "BODIES", "platebody");
        assertEquals(2, presets.size()); assertEquals("platebody", presets.get("Bodies"));
    }
    @Test public void missingAndMalformedEntriesDoNotProduceUnnamedPresets()
    {
        assertTrue(PresetCodec.read(null).isEmpty());
        assertTrue(PresetCodec.read("; =body; no separator").isEmpty());
    }
    @Test(expected = IllegalArgumentException.class) public void reservedNameDelimiterIsRejected()
    {
        PresetCodec.put(new LinkedHashMap<>(), "Body;Darts", "body");
    }
}
