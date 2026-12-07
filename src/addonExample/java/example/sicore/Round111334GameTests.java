package example.sicore;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.334 (quantum module look, phase shift): a creature hit that passes through a phased wearer is a pass-through
 * event for the players near, and the events of one wearer come at most every 4 ticks. The ripple, the split, the warped
 * trail, the end warning, the gold strand and the arms are seen in game.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111334GameTests {
    private Round111334GameTests() {}

    private static Object state(ServerPlayer p) {
        return Round33GameTests.call(Round33GameTests.common("suit.quantum.QuantumCore"), "state", p);
    }

    private static long passFxAt(Object s) {
        try {
            return s.getClass().getField("passFxAt").getLong(s);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static void passFxAt(Object s, long at) {
        try {
            s.getClass().getField("passFxAt").setLong(s, at);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @GameTest(template = "empty", batch = "round111334_pass", timeoutTicks = 20)
    public static void aHitThatPassesIsAnEvent(GameTestHelper h) {
        ServerPlayer p = Round33GameTests.survivalPlayer(h);
        Zombie zombie = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(2.5, 2, 2.5));
        Object s = state(p);
        Round1100GameTests.setInt(s, "phaseTicks", 20);
        long now = p.level().getGameTime();
        passFxAt(s, now - 100);
        p.hurt(p.damageSources().mobAttack(zombie), 4F);
        h.assertTrue(passFxAt(s) == now, "no pass-through event: " + passFxAt(s) + " / " + now);
        Round1100GameTests.setInt(s, "phaseTicks", 0);
        zombie.discard();
        Round33GameTests.remove(p);
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111334_gap", timeoutTicks = 20)
    public static void atMostOneEventEvery4Ticks(GameTestHelper h) {
        ServerPlayer p = Round33GameTests.survivalPlayer(h);
        Object s = state(p);
        Class<?> events = Round33GameTests.common("suit.quantum.QuantumEvents");
        long now = p.level().getGameTime();
        passFxAt(s, now - 100);
        h.assertTrue((Boolean) Round33GameTests.call(events, "passed", p, s, null, null), "the first event was not sent");
        h.assertTrue(!(Boolean) Round33GameTests.call(events, "passed", p, s, null, null), "a second event in the same tick");
        passFxAt(s, now - 4);
        h.assertTrue((Boolean) Round33GameTests.call(events, "passed", p, s, null, null), "no event after 4 ticks");
        Round33GameTests.remove(p);
        h.succeed();
    }
}
