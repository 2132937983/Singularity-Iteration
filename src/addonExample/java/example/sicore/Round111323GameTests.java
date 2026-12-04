package example.sicore;

import java.lang.reflect.Field;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.323 (escort audit batch B, demo choice "mixed"): the rules of the escort's poise. The pitch dips into a start and
 * flares on a stop within bounds, the cruise lean is lower at a slow cruise and whole at full speed, the pitch spring settles
 * with a small overshoot; the bank grows at escort speeds but not in a hover; a hover correction drifts, snaps back on a jet
 * and ends; each slot watches its own sector and sweeps within it, and a hovering Wingman turns to its watch; the lifts
 * follow one another; the engine gains with acceleration. The poses, the jets and the sounds are seen in game.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111323GameTests {
    private Round111323GameTests() {}

    private static Object p(String name, Object... args) { return Round33GameTests.call(Round33GameTests.common("armory.WingmanPoise"), name, args); }

    private static float f(String name, Object... args) { return (Float) p(name, args); }

    @GameTest(template = "empty", batch = "round111323_pitch", timeoutTicks = 20)
    public static void thePitchReadsTheAcceleration(GameTestHelper h) {
        h.assertTrue(f("accelPitch", 0.2F) == 24F && f("accelPitch", -0.2F) == -18F && f("accelPitch", 0F) == 0F, "the dip and flare bounds");
        h.assertTrue(f("accelPitch", 0.05F) > 10F && f("accelPitch", -0.05F) < -10F, "a start or a stop barely shows");
        Class<?> pose = Round33GameTests.common("armory.WingmanPose");
        float slow = ((float[]) Round33GameTests.call(pose, "attitude", 0.25F, 0F, 0F, 0F, 0F, 1F))[0];
        float fast = ((float[]) Round33GameTests.call(pose, "attitude", 0.625F, 0F, 0F, 0F, 0F, 1F))[0];
        h.assertTrue(f("pitch", slow, 0.25F, 0F, 1F) < slow - 3F, "the slow cruise lean is not lower");
        h.assertTrue(Math.abs(f("pitch", fast, 0.625F, 0F, 1F) - fast) < 1.0E-3F, "the full speed lean changed");
        h.assertTrue(f("pitch", 0F, 0F, 0.2F, 0F) == 0F, "a landed suit pitches");
        float[] s = new float[2];
        float peak = 0;
        for (int t = 0; t < 40; t++) {
            p("spring", s, 20F);
            peak = Math.max(peak, s[0]);
        }
        h.assertTrue(Math.abs(s[0] - 20F) < 0.5F, "the spring did not settle: " + s[0]);
        h.assertTrue(peak > 20.2F && peak < 24F, "the overshoot " + peak);
        h.assertTrue(f("bank", 10F, 0F, 1F) == 0F && f("bank", 10F, 0.3F, 1F) > 3F && f("bank", 10F, 0.6F, 1F) == 0F, "the escort bank");
        h.succeed();
    }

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
            Field slot = w.getClass().getDeclaredField("slot");
            slot.setAccessible(true);
            slot.setInt(w, 3);
            Field heading = w.getClass().getDeclaredField("formationYaw");
            heading.setAccessible(true);
            heading.setFloat(w, 0F);
            for (int i = 0; i < 30; i++) Round33GameTests.call(w, "watch", owner, 8F);
            float want = f("watchYaw", 0F, 3, h.getLevel().getGameTime());
            float off = Mth.wrapDegrees(w.getYHeadRot() - want);
            h.assertTrue(Math.abs(off) < 12F, "the Wingman looks " + off + " degrees off its watch");
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        } finally {
            w.discard();
            Round33GameTests.remove(owner);
        }
        h.succeed();
    }
}
