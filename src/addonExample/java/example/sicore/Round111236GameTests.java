package example.sicore;

import com.google.gson.JsonObject;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.236 (SlashBlade collab B4): the singularity blade names its own slash art and special effect, named in every
 * language. The art itself is in {@link Round111242GameTests}.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111236GameTests {
    private Round111236GameTests() {}

    @GameTest(template = "empty", batch = "round111236_named", timeoutTicks = 20)
    public static void theSingularityBladeNamesItsArtAndEffect(GameTestHelper h) {
        JsonObject p = Round111231GameTests.json("data/siteration/slashblade/named_blades/singularity_blade.json").getAsJsonObject("properties");
        h.assertTrue("siteration:event_horizon".equals(p.get("slash_art").getAsString()), "the singularity blade's slash art is " + p.get("slash_art"));
        h.assertTrue(p.getAsJsonArray("special_effects").toString().contains("siteration:tidal_shear"), "the singularity blade has no tidal shear");
        for (String lang : new String[]{"zh_cn", "en_us", "ja_jp", "ru_ru"}) {
            JsonObject l = Round111231GameTests.json("assets/siteration/lang/" + lang + ".json");
            for (String k : new String[]{"slash_art.siteration.event_horizon", "slash_art.siteration.event_horizon.desc", "se.siteration.tidal_shear",
                "se.siteration.tidal_shear.desc"})
                h.assertTrue(l.has(k), lang + " has no " + k);
        }
        h.succeed();
    }
}
