package example.sicore;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.313 (command wheel pages): the wheel is three pages of one-click slots plus the mode page, each slot with a line
 * of description. Every command text of the wheel exists in all four languages and in each of them (no English left in
 * the other three), the favourites texts are gone, and the Japanese texts keep 僚機 / 武装庫. The wheel itself is client
 * code, checked in the capture scenes {@code wheel_fans} and {@code wheel_gear}.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111313GameTests {
    private Round111313GameTests() {}

    private static final String[] PAGES = {"squad", "suit", "gear", "mode", "scroll"};
    private static final String[] SLOTS = {"focus", "suppress", "hold_point", "form_up", "finisher", "retreat", "cease_fire",
        "mode_menu", "suit_up", "eject", "pilot", "quantum_recall", "piece_call", "clean_slate", "deploy_one", "recall_all",
        "recall_one", "map", "holo", "jetpack", "hud", "hud_layout", "panel", "stance_auto", "stance_air", "stance_ground"};
    private static final String[] OTHER = {"back", "aim", "need_target", "need_relay", "select_hint", "desc.finisher",
        "desc.finisher_ready", "desc.mode_menu"};

    private static JsonObject lang(String lang) {
        try (InputStream in = Round33GameTests.common("suit.nano.NanoSuit").getResourceAsStream("/assets/siteration/lang/" + lang + ".json")) {
            if (in == null) throw new AssertionError("missing " + lang);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException e) {
            throw new AssertionError(lang, e);
        }
    }

    @GameTest(template = "empty", batch = "round111313_lang", timeoutTicks = 20)
    public static void theWheelTextsAreTranslated(GameTestHelper h) {
        JsonObject en = lang("en_us");
        for (String l : new String[]{"zh_cn", "en_us", "ja_jp", "ru_ru"}) {
            JsonObject o = lang(l);
            for (String p : PAGES) has(h, o, l, "gui.siteration.command.page." + p);
            for (String s : SLOTS) has(h, o, l, "gui.siteration.command.sub." + s);
            for (String s : OTHER) has(h, o, l, "gui.siteration.command." + s);
            // every description line of the wheel exists in each language
            for (Map.Entry<String, com.google.gson.JsonElement> e : en.entrySet()) {
                if (e.getKey().startsWith("gui.siteration.command.desc.")) has(h, o, l, e.getKey());
            }
            for (String gone : new String[]{"fav_hint", "fav_full", "fav_added", "fav_removed", "sub.return"})
                h.assertTrue(!o.has("gui.siteration.command." + gone), l + " still has " + gone);
            if (!l.equals("en_us")) {
                for (String k : new String[]{"gui.siteration.command.desc.order_focus", "gui.siteration.command.desc.order_hold_point"})
                    h.assertTrue(!o.get(k).getAsString().equals(en.get(k).getAsString()), l + " left " + k + " in English");
            }
            if (l.equals("ja_jp")) {
                for (Map.Entry<String, com.google.gson.JsonElement> e : o.entrySet()) {
                    if (!e.getKey().startsWith("gui.siteration.command.")) continue;
                    String v = e.getValue().getAsString();
                    h.assertTrue(!v.contains("ウィングマン") && !v.contains("アーモリー"), "ja " + e.getKey() + " uses katakana: " + v);
                }
            }
        }
        h.assertTrue(en.entrySet().stream().filter(e -> e.getKey().startsWith("gui.siteration.command.desc.")).count() >= 24,
            "too few description lines");
        h.succeed();
    }

    private static void has(GameTestHelper h, JsonObject o, String l, String k) {
        h.assertTrue(o.has(k) && !o.get(k).getAsString().isBlank(), l + " lacks " + k);
    }
}
