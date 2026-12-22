package example.sicore;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.323 (escort audit batch B, demo choice "mixed"): the rules of the escort's poise. A hover correction drifts, snaps back on a jet
 * and ends; each slot watches its own sector and sweeps within it, and a hovering Wingman turns to its watch; the lifts
 * follow one another; the engine gains with acceleration. The poses, the jets and the sounds are seen in game.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111323GameTests {
    private Round111323GameTests() {}

    private static Object p(String name, Object... args) { return Round33GameTests.call(Round33GameTests.common("armory.WingmanPoise"), name, args); }

    private static float f(String name, Object... args) { return (Float) p(name, args); }

    @GameTest(template = "empty", batch = "round111323_hover", timeoutTicks = 20)
    public static void aHoverCorrectionDriftsAndSnapsBack(GameTestHelper h) {
        float[] start = (float[]) p("jolt", 0F), drift = (float[]) p("jolt", 17.9F), snap = (float[]) p("jolt", 19F), after = (float[]) p("jolt", 23F);
        h.assertTrue(start[0] == 0 && drift[0] > 0.99F && drift[2] == 0, "the drift");
        h.assertTrue(snap[0] < 0.6F && snap[2] > 0.5F, "the snap back and its jet");
        h.assertTrue(after[0] == 0 && after[1] == 0 && after[2] == 0, "the correction does not end");
        for (int n = 0; n < 50; n++) {
            int g = (Integer) p("gap", 7, (long) n);
            h.assertTrue(g >= 52 && g <= 82, "a correction gap of " + g);
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111323_watch", timeoutTicks = 20)
    public static void eachSlotWatchesItsSector(GameTestHelper h) {
        h.assertTrue(f("watch", 0) == -30F && f("watch", 1) == 30F && f("watch", 2) == -75F && f("watch", 3) == 75F && f("watch", 5) == 30F, "the sectors");
        for (long t = 0; t < 400; t += 7) {
            for (int slot = 0; slot < 4; slot++) {
                float sw = f("sweep", t, slot);
                h.assertTrue(sw >= -1F && sw <= 1F, "a sweep of " + sw);
                float off = Mth.wrapDegrees(f("watchYaw", 90F, slot, t) - 90F - f("watch", slot));
                h.assertTrue(Math.abs(off) <= 25.01F, "the sweep leaves its sector by " + off);
            }
        }
        h.assertTrue((Integer) p("liftDelay", 0) == 3 && (Integer) p("liftDelay", 3) == 9, "the lifts one after another");
        float[] e = (float[]) p("engineAccel", 0.06F), none = (float[]) p("engineAccel", 0F);
        h.assertTrue(Math.abs(e[0] - 0.25F) < 1.0E-6 && Math.abs(e[1] - 0.15F) < 1.0E-6 && none[0] == 0, "the engine's gain");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111323_turn", timeoutTicks = 20)
    public static void aHoveringWingmanTurnsToItsWatch(GameTestHelper h) {
        ServerPlayer owner = Round33GameTests.survivalPlayer(h);
        Entity w = Round1102GameTests.wingman(h, owner, new Vec3(2.5, 2, 2.5));
        try {
            ArmoryServiceGameTests.set(w, "slot", 3);
            ArmoryServiceGameTests.set(w, "formationYaw", 0F);
            for (int i = 0; i < 30; i++) Round33GameTests.call(w, "watch", owner, 8F);
            float want = f("watchYaw", 0F, 3, h.getLevel().getGameTime());
            float off = Mth.wrapDegrees(w.getYHeadRot() - want);
            h.assertTrue(Math.abs(off) < 12F, "the Wingman looks " + off + " degrees off its watch");
        } finally {
            w.discard();
            Round33GameTests.remove(owner);
        }
        h.succeed();
    }
}
