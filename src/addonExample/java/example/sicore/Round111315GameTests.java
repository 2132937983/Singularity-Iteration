package example.sicore;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.315 (console Armory page rework): one card per suit with buttons that follow its state, a "worn" row with the
 * return button and a squad row. Every new text exists in the four languages and the numbered ones keep their number.
 * The page itself is client code, checked in the capture scene {@code wingman} (1_console_out).
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111315GameTests {
    private Round111315GameTests() {}

    private static final String[] KEYS = {"worn", "worn.none", "home", "empty_slots", "manual.who", "manual.role", "manual.fire_auto", "card.wear", "card.wear.tip",
        "card.deploy", "card.deploy.tip", "card.deploy.full", "card.deploy.repair", "card.companion", "card.companion.tip",
        "card.reinforce", "card.recall.tip"};
    private static final String[] NUMBERED = {"home", "empty_slots", "manual.who", "manual.role", "card.deploy.full", "card.deploy.repair"};

    @GameTest(template = "empty", batch = "round111315_lang", timeoutTicks = 20)
    public static void theCardTextsAreTranslated(GameTestHelper h) {
        for (String lang : new String[]{"zh_cn", "en_us", "ja_jp", "ru_ru"}) {
            try (InputStream in = Round33GameTests.common("suit.nano.NanoSuit").getResourceAsStream("/assets/mio_icif/lang/" + lang + ".json")) {
                h.assertTrue(in != null, "missing " + lang);
                JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                for (String k : KEYS) {
                    String key = "gui.mio_icif.armory_console." + k;
                    h.assertTrue(o.has(key) && !o.get(key).getAsString().isBlank(), lang + " lacks " + key);
                }
                for (String k : NUMBERED)
                    h.assertTrue(o.get("gui.mio_icif.armory_console." + k).getAsString().contains("%s"), lang + ": " + k + " has no number");
            } catch (java.io.IOException e) {
                throw new AssertionError(lang, e);
            }
        }
        h.succeed();
    }
}
