package example.sicore;

import com.google.gson.JsonObject;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.235 (SlashBlade collab B3): the quantum blade names its own slash art and special effect, named in every
 * language.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111235GameTests {
    private Round111235GameTests() {}

    @GameTest(template = "empty", batch = "round111235_named", timeoutTicks = 20)
    public static void theQuantumBladeNamesItsArtAndEffect(GameTestHelper h) {
        JsonObject p = Round111231GameTests.json("data/siteration/slashblade/named_blades/quantum_blade.json").getAsJsonObject("properties");
        h.assertTrue("siteration:collapse_cut".equals(p.get("slash_art").getAsString()), "the quantum blade's slash art is " + p.get("slash_art"));
        h.assertTrue(p.getAsJsonArray("special_effects").toString().contains("siteration:entangle"), "the quantum blade has no entanglement");
        for (String lang : new String[]{"zh_cn", "en_us", "ja_jp", "ru_ru"}) {
            JsonObject l = Round111231GameTests.json("assets/siteration/lang/" + lang + ".json");
            for (String k : new String[]{"slash_art.siteration.collapse_cut", "slash_art.siteration.collapse_cut.desc", "se.siteration.entangle",
                "se.siteration.entangle.desc"})
                h.assertTrue(l.has(k), lang + " has no " + k);
        }
        h.succeed();
    }
}
