package sitest.content;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

/**
 * GameTests of the mod's own content (0.1.11.370). Compiled against the mod itself, so a renamed class or method is a
 * compile error, not a failed test. Loaded only by the addonGameTestServer run, never shipped.
 */
@Mod(ContentTestMod.ID)
public final class ContentTestMod {
    public static final String ID = "si_content_test";

    public ContentTestMod(IEventBus bus) { bus.addListener(ForeignBlock::register); }
}
