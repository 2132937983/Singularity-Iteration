package example.sicore;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.347 (nano audit, N4 thermal camouflage looks): a hostile in its normal range but outside the camouflaged range,
 * not yet targeting the wearer, counts as unaware (the crossed-out eye); once it targets the wearer it does not; the
 * spotted cue is throttled.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111347GameTests {
    private Round111347GameTests() {}

    private static Class<?> nano() { return Round33GameTests.common("suit.nano.NanoSuit"); }

    @GameTest(template = "empty", batch = "round111347_thermal", timeoutTicks = 20)
    public static void unawareUntilItTargets(GameTestHelper h) {
        ServerPlayer p = Round33GameTests.survivalPlayer(h);
        Zombie z = h.spawn(EntityType.ZOMBIE, 1, 2, 1);
        z.setNoAi(true);
        z.moveTo(p.getX() + 3, p.getY(), p.getZ());
        // zombie follow range 35: at 3 blocks it notices at visibility 0.4 (14 blocks), not at 0.05 (1.75 blocks)
        h.assertTrue(!(Boolean) Round33GameTests.call(nano(), "unaware", (Mob) z, (Player) p, 0.4), "a zombie within the camouflaged range is unaware");
        h.assertTrue((Boolean) Round33GameTests.call(nano(), "unaware", (Mob) z, (Player) p, 0.05), "a zombie outside the camouflaged range is aware");
        z.setTarget(p);
        h.assertTrue(!(Boolean) Round33GameTests.call(nano(), "unaware", (Mob) z, (Player) p, 0.05), "a zombie targeting the wearer still counts as unaware");
        z.discard();
        Round33GameTests.remove(p);
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111347_thermal", timeoutTicks = 20)
    public static void spottedCueIsThrottled(GameTestHelper h) {
        ServerPlayer p = Round33GameTests.survivalPlayer(h);
        Zombie z = h.spawn(EntityType.ZOMBIE, 1, 2, 1);
        Object s = Round33GameTests.call(nano(), "state", p);
        long now = p.level().getGameTime();
        Round33GameTests.call(nano(), "spotted", p, (net.minecraft.world.entity.Entity) z);
        Round186GameTests.set(s, "spottedAt", now - 5);
        Round33GameTests.call(nano(), "spotted", p, (net.minecraft.world.entity.Entity) z);
        try {
            long at = s.getClass().getField("spottedAt").getLong(s);
            h.assertTrue(at == now - 5, "the spotted cue is not throttled: " + at);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
        z.discard();
        Round33GameTests.remove(p);
        h.succeed();
    }
}
