package example.sicore;

import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.238 (SlashBlade collab R0): EU is the collab blades' only resource. A slash art and a passive are paid with EU or
 * not used at all (SlashBlade is not in the GameTests, so the rules are checked on {@code BladeResources}); a blade saved
 * with heat or mass keeps its EU; a worn suit charges a blade in 50 steps and keeps a fifth of its own; the HUD shows the
 * EU below a quarter; the texts of the removed resources are gone in every language.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111238GameTests {
    private Round111238GameTests() {}

    private static final String[] KINDS = {"NANO", "QUANTUM", "SINGULARITY"};

    private static Class<?> res() { return Round33GameTests.common("armory.blade.BladeResources"); }

    private static Object kind(String name) { return Round1102GameTests.constant("armory.blade.CollabBlade", name); }

    private static Object core(String kind, long eu) {
        return Round33GameTests.call(Round33GameTests.call(Round33GameTests.common("armory.blade.BladeCore"), "fresh", kind(kind)), "withEu", eu);
    }

    private static long eu(Object core) { return (Long) Round33GameTests.call(core, "eu"); }

    private static long number(String kind, String field) {
        try {
            return (Long) Round33GameTests.common("armory.blade.CollabBlade").getField(field).get(kind(kind));
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(field, e);
        }
    }

    @GameTest(template = "empty", batch = "round111238_pay", timeoutTicks = 20)
    public static void artsAndPassivesTakeEuAndNothingElse(GameTestHelper h) {
        for (String k : KINDS) {
            long max = number(k, "euMax");
            for (String[] use : new String[][]{{"slashArt", "saEu"}, {"passive", "hitEu"}}) {
                long cost = number(k, use[1]);
                h.assertTrue(cost > 0 && max >= 30 * cost, k + ": a full blade pays " + use[0] + " fewer than 30 times");
                Object paid = Round33GameTests.call(res(), use[0], core(k, cost), kind(k));
                h.assertTrue(paid != null && eu(paid) == 0, k + ": the last " + cost + " EU do not pay " + use[0]);
                h.assertTrue(Round33GameTests.call(res(), use[0], core(k, cost - 1), kind(k)) == null, k + ": " + use[0] + " is paid with too little EU");
            }
            // a full blade fires every art it can pay, one after another: nothing overheats or runs out but the EU
            Object c = core(k, max);
            int arts = 0;
            for (Object next = c; (next = Round33GameTests.call(res(), "slashArt", next, kind(k))) != null; ) arts++;
            h.assertTrue(arts == max / number(k, "saEu"), k + ": a full blade fires " + arts + " arts in a row");
        }
        h.succeed();
    }

    @SuppressWarnings("unchecked")
    @GameTest(template = "empty", batch = "round111238_save", timeoutTicks = 20)
    public static void anOlderBladeKeepsItsEu(GameTestHelper h) {
        Codec<Object> codec;
        try {
            codec = (Codec<Object>) Round33GameTests.common("armory.blade.BladeCore").getField("CODEC").get(null);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
        CompoundTag old = new CompoundTag();
        old.putString("kind", "singularity_blade");
        old.putLong("eu", 1_234_567L);
        old.putFloat("heat", 72F);
        old.putBoolean("overheated", true);
        old.putFloat("mass", 42F);
        old.putBoolean("unstable", true);
        Object c = codec.parse(NbtOps.INSTANCE, old).getOrThrow();
        h.assertTrue(eu(c) == 1_234_567L && "singularity_blade".equals(Round33GameTests.call(c, "kind")), "an older blade loads as " + c);
        CompoundTag saved = (CompoundTag) codec.encodeStart(NbtOps.INSTANCE, c).getOrThrow();
        h.assertTrue(!saved.contains("mass") && !saved.contains("heat"), "the old resources are saved again: " + saved);
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111238_charge", timeoutTicks = 20)
    public static void theSuitChargesABladeAndKeepsAFifth(GameTestHelper h) {
        for (String k : KINDS) {
            long max = number(k, "euMax"), step = max / 50;
            h.assertTrue(charge(core(k, 0), k, 100_000_000L, 100_000_000L) == step, k + ": a step is not a fiftieth of the capacity");
            h.assertTrue(charge(core(k, max - 10), k, 100_000_000L, 100_000_000L) == 10, k + ": the last step goes over the capacity");
            h.assertTrue(charge(core(k, max), k, 100_000_000L, 100_000_000L) == 0, k + ": a full blade is charged");
        }
        h.assertTrue(charge(core("NANO", 0), "NANO", 2_001_000L, 10_000_000L) == 1_000, "the suit gives more than it has over its reserve");
        h.assertTrue(charge(core("NANO", 0), "NANO", 2_000_000L, 10_000_000L) == 0, "the suit gives its reserve away");
        h.assertTrue(charge(core("NANO", 0), "NANO", 0L, 10_000_000L) == 0, "an empty suit gives " + charge(core("NANO", 0), "NANO", 0L, 10_000_000L));
        h.assertTrue(low("NANO", 49_999) && !low("NANO", 50_000), "the HUD does not start below a quarter");
        h.succeed();
    }

    private static long charge(Object core, String kind, long stored, long capacity) {
        return (Long) Round33GameTests.call(res(), "suitCharge", core, kind(kind), stored, capacity);
    }

    private static boolean low(String kind, long eu) { return (Boolean) Round33GameTests.call(res(), "low", core(kind, eu), kind(kind)); }

    @GameTest(template = "empty", batch = "round111238_lang", timeoutTicks = 20)
    public static void theOldReadoutsAreGone(GameTestHelper h) {
        for (String lang : new String[]{"zh_cn", "en_us", "ja_jp", "ru_ru"}) {
            JsonObject l = Round111231GameTests.json("assets/siteration/lang/" + lang + ".json");
            for (String key : l.keySet())
                h.assertTrue(!key.startsWith("message.siteration.blade.") && !key.startsWith("hud.siteration.blade."), lang + " still has " + key);
        }
        h.succeed();
    }
}
