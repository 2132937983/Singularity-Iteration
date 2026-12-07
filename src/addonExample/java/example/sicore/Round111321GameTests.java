package example.sicore;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.321 (Wingman review 4, batch 3: the player side): every English line is in the other three languages (Russian
 * lacked 37, the roles and the shot-down lines among them); the first three deployments of a player say where the orders
 * are, then no more; a Wingman's label is its W number. The manual pages, the wheel's number keys, the help lines and the
 * Fill, dimension and power messages are read and seen in game.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111321GameTests {
    private Round111321GameTests() {}

    private static JsonObject lang(String lang) {
        try (InputStream in = Round33GameTests.common("suit.nano.NanoSuit").getResourceAsStream("/assets/siteration/lang/" + lang + ".json")) {
            if (in == null) throw new AssertionError("missing " + lang);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException e) {
            throw new AssertionError(lang, e);
        }
    }

    @GameTest(template = "empty", batch = "round111321_lang", timeoutTicks = 20)
    public static void everyLineIsInEveryLanguage(GameTestHelper h) {
        JsonObject en = lang("en_us");
        for (String l : new String[]{"zh_cn", "ja_jp", "ru_ru"}) {
            JsonObject o = lang(l);
            List<String> missing = new ArrayList<>();
            for (Map.Entry<String, com.google.gson.JsonElement> e : en.entrySet()) if (!o.has(e.getKey())) missing.add(e.getKey());
            h.assertTrue(missing.isEmpty(), l + " misses " + missing.size() + ": " + missing.subList(0, Math.min(5, missing.size())));
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111321_hint", timeoutTicks = 20)
    public static void theWheelHintStopsAfterThree(GameTestHelper h) {
        ServerPlayer owner = Round33GameTests.survivalPlayer(h);
        try {
            Class<?> service = Round33GameTests.common("armory.WingmanService");
            int hinted = 0;
            for (int i = 0; i < 5; i++) {
                Component c = (Component) Round33GameTests.call(service, "wheelHint", owner, Component.literal("deployed"));
                if (!c.getSiblings().isEmpty()) hinted++;
            }
            h.assertTrue(hinted == 3, "the wheel hint showed " + hinted + " times");
        } finally {
            Round33GameTests.remove(owner);
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111321_label", timeoutTicks = 20)
    public static void aWingmanIsNamedByItsNumber(GameTestHelper h) {
        ServerPlayer owner = Round33GameTests.survivalPlayer(h);
        Entity w = Round1102GameTests.wingman(h, owner, new Vec3(2.5, 2, 2.5));
        try {
            int set = (Integer) Round33GameTests.call(w, "set");
            String label = ((Component) Round33GameTests.call(w, "label")).getString();
            h.assertTrue(label.equals("W" + (set + 1)), "the label " + label + " of suit " + set);
        } finally {
            w.discard();
            Round33GameTests.remove(owner);
        }
        h.succeed();
    }
}
