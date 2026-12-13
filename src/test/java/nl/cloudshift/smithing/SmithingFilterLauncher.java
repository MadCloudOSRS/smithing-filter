package nl.cloudshift.smithing;
import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;
public class SmithingFilterLauncher
{
    public static void main(String[] args) throws Exception
    {
        ExternalPluginManager.loadBuiltin(SmithingFilterPlugin.class);
        RuneLite.main(args);
    }
}
