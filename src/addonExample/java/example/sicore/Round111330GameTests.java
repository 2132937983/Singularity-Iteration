package example.sicore;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.330 (quantum module look, the self-repair "nano weave"): the repair starts once the wearer has been quiet for 5 s
 * and heals at once, then every 3 s counted from that start; a hit stops it; the step that fills the health ends it. The
 * events go to the players near (none here: the test player has no channel). The scan, the cross, the flashing heart and
 * the chimes are seen in game.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111330GameTests {
    private Round111330GameTests() {}

    private static Class<?> suit() {
        return Round33GameTests.common("suit.nano.NanoSuit");
    }

    private static Object state(ServerPlayer p) {
        return Round33GameTests.call(suit(), "state", p);
    }

    private static void tick(ServerPlayer p, long now) {
        Round33GameTests.call(suit(), "repairTick", p, state(p), now);
    }

    private static boolean repairing(ServerPlayer p) {
        try {
            return state(p).getClass().getField("repairing").getBoolean(state(p));
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static void lastHit(ServerPlayer p, long at) {
        try {
            state(p).getClass().getField("lastHit").setLong(state(p), at);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @GameTest(template = "empty", batch = "round111330_repair", timeoutTicks = 20)
    public static void theRepairStartsStepsAndStops(GameTestHelper h) {
        ServerPlayer p = Round33GameTests.survivalPlayer(h);
        p.getInventory().clearContent();
        p.setItemSlot(EquipmentSlot.HEAD, Round1101GameTests.piece("helmet"));
        p.setItemSlot(EquipmentSlot.CHEST, Round1101GameTests.piece("chestplate"));
        p.setItemSlot(EquipmentSlot.LEGS, Round1101GameTests.piece("leggings", "SELF_REPAIR"));
        p.setItemSlot(EquipmentSlot.FEET, Round1101GameTests.piece("boots"));
        p.setHealth(10);
        long t = 10_000;
        lastHit(p, t);
        tick(p, t + 99);
        h.assertTrue(!repairing(p) && p.getHealth() == 10, "started before 5 s of quiet: " + p.getHealth());
        tick(p, t + 100);
        h.assertTrue(repairing(p) && p.getHealth() == 10.5F, "no repair at once after 5 s: " + p.getHealth());
        // 0.1.11.341: Mk.I steps every 2 s (was 3 s)
        for (long k = t + 101; k < t + 140; k++) tick(p, k);
        h.assertTrue(p.getHealth() == 10.5F, "a step before 2 s: " + p.getHealth());
        tick(p, t + 140);
        h.assertTrue(p.getHealth() == 11F, "no step at 2 s: " + p.getHealth());
        lastHit(p, t + 170);                                                 // hit: stops
        tick(p, t + 171);
        h.assertTrue(!repairing(p), "a hit did not stop the repair");
        p.setHealth(p.getMaxHealth() - 0.25F);
        tick(p, t + 270);
        h.assertTrue(p.getHealth() == p.getMaxHealth() && !repairing(p), "the step to full health did not end the repair: " + p.getHealth());
        Round33GameTests.remove(p);
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111330_pure", timeoutTicks = 20)
    public static void theRepairNumbers(GameTestHelper h) {
        double[] wait = new double[4], heal = new double[4];
        for (int level = 1; level <= 3; level++) {
            wait[level] = Round33GameTests.figure("REPAIR_WAIT", level);
            heal[level] = Round33GameTests.figure("REPAIR_HEAL", level);
        }
        h.assertTrue(wait[1] == 5 && heal[1] == 0.5, "level 1 waits " + wait[1] + " s and heals " + heal[1] + "; the test above counts on 5 s and 0.5");
        h.assertTrue(wait[2] < wait[1] && wait[3] < wait[2] && heal[2] > heal[1] && heal[3] > heal[2], "a higher level repairs no better");
        try {
            h.assertTrue(suit().getField("REPAIR_PERIOD").getInt(null) == 40, "the steps are not 2 s apart");
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
        h.succeed();
    }
}
