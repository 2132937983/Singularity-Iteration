package example.sicore;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.317 (Wingman review 3, batch 2: noise and rhythm): Wingmen deployed one after another do not float in step (their
 * idle phases differ), a kill callout says it is one (the client merges a Wingman's kills into "W1: 3 down", in four
 * languages, and plays no chirp for it), and a burn without an attacker is not called unless it hurts. The squad slam turn,
 * the sound limiter, the victim's hold and the laser rules are movement and sound, seen and heard in game.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111317GameTests {
    private Round111317GameTests() {}

    @GameTest(template = "empty", batch = "round111317_phase", timeoutTicks = 20)
    public static void aSalvoDoesNotFloatInStep(GameTestHelper h) {
        Class<?> pose = Round33GameTests.common("armory.WingmanPose");
        Set<Integer> seen = new HashSet<>();
        for (int id = 100; id < 104; id++) {
            float p = (Float) Round33GameTests.call(pose, "phase", id);
            h.assertTrue(p >= 0 && p < 60, "phase out of range: " + p);
            seen.add(Math.round(p * 10));
        }
        h.assertTrue(seen.size() == 4, "four Wingmen in a row share an idle phase");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111317_kill", timeoutTicks = 20)
    public static void aKillLineSaysItIsOne(GameTestHelper h) {
        Class<?> kinds = Round33GameTests.common("armory.WingmanCallouts$Kind");
        Object killKind = null, lockKind = null;
        for (Object k : kinds.getEnumConstants()) {
            if (((Enum<?>) k).name().equals("KILL")) killKind = k;
            if (((Enum<?>) k).name().equals("LOCK")) lockKind = k;
        }
        h.assertTrue(killKind != null && lockKind != null, "no kinds");
        try {
            Class<?> line = Round33GameTests.common("armory.WingmanCallouts$Line");
            var make = line.getConstructor(Component.class, boolean.class, int.class, int.class);
            Object a = make.newInstance(Component.literal("x"), false, ((Enum<?>) killKind).ordinal(), 1);
            Object b = make.newInstance(Component.literal("x"), false, ((Enum<?>) lockKind).ordinal(), 1);
            Object c = line.getConstructor(Component.class, boolean.class).newInstance(Component.literal("x"), true);
            h.assertTrue((Boolean) Round33GameTests.call(a, "kill"), "a kill line is not one");
            h.assertTrue(!(Boolean) Round33GameTests.call(b, "kill"), "a lock line counts as a kill");
            h.assertTrue(!(Boolean) Round33GameTests.call(c, "kill"), "an old-style line counts as a kill");
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("Line", e);
        }
        float min;
        try {
            min = Round33GameTests.common("armory.WingmanCallouts").getField("OWNER_HURT_MIN").getFloat(null);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("OWNER_HURT_MIN", e);
        }
        h.assertTrue(min > 1, "every burn tick is still called");
        for (String lang : new String[]{"zh_cn", "en_us", "ja_jp", "ru_ru"}) {
            try (InputStream in = Round33GameTests.common("suit.nano.NanoSuit").getResourceAsStream("/assets/siteration/lang/" + lang + ".json")) {
                h.assertTrue(in != null, "missing " + lang);
                JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                String v = o.has("callout.siteration.wingman.kills") ? o.get("callout.siteration.wingman.kills").getAsString() : "";
                h.assertTrue(v.split("%s", -1).length == 3, lang + ": the merged kill line needs the label and the count");
            } catch (java.io.IOException e) {
                throw new AssertionError(lang, e);
            }
        }
        h.succeed();
    }
}
