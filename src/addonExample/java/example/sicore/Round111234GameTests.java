package example.sicore;

import com.google.gson.JsonObject;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.234 (SlashBlade collab B2): the nano blade names its own slash art and special effect, named in every language.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111234GameTests {
    private Round111234GameTests() {}

    @GameTest(template = "empty", batch = "round111234_named", timeoutTicks = 20)
    public static void theNanoBladeNamesItsArtAndEdge(GameTestHelper h) {
        JsonObject p = Round111231GameTests.json("data/siteration/slashblade/named_blades/nano_blade.json").getAsJsonObject("properties");
        h.assertTrue("siteration:piezo_cleave".equals(p.get("slash_art").getAsString()), "the nano blade's slash art is " + p.get("slash_art"));
        h.assertTrue(p.getAsJsonArray("special_effects").toString().contains("siteration:piezo_edge"), "the nano blade has no piezo edge");
        for (String lang : new String[]{"zh_cn", "en_us", "ja_jp", "ru_ru"}) {
            JsonObject l = Round111231GameTests.json("assets/siteration/lang/" + lang + ".json");
            for (String k : new String[]{"slash_art.siteration.piezo_cleave", "slash_art.siteration.piezo_cleave.desc", "se.siteration.piezo_edge",
                "se.siteration.piezo_edge.desc"})
                h.assertTrue(l.has(k), lang + " has no " + k);
        }
        h.succeed();
    }
}
