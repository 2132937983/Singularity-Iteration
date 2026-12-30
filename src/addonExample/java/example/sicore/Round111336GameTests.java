package example.sicore;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.336 (quantum module look, entangled volley): when a volley lands, the wearer is told once how many Wingmen hit
 * and how many targets died (the "SYNC HIT ×N" line). The order ring, the threads that reach the Wingmen one by one, the
 * red thread of a Wingman out of range, the links and cross stars at the landing, the gold clock of the Frozen Volley and
 * the refusal looks are seen in game.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111336GameTests {
    private Round111336GameTests() {}

    private static Class<?> volley() { return Round33GameTests.common("suit.quantum.QuantumVolley"); }

    private static int field(String name) {
        try {
            var f = volley().getDeclaredField(name);
            f.setAccessible(true);
            return f.getInt(null);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static void reset() {
        try {
            for (String n : new String[]{"lastHits", "lastKills"}) {
                var f = volley().getDeclaredField(n);
                f.setAccessible(true);
                f.setInt(null, -1);
            }
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @GameTest(template = "empty", batch = "round111336_hits", timeoutTicks = 120)
    public static void aVolleyReportsItsHitsOnce(GameTestHelper h) {
        ServerPlayer p = Round1102GameTests.commander(h);
        Entity w = Round1102GameTests.wingman(h, p, new Vec3(3.5, 2, 1.5));
        Zombie zombie = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(1.5, 2, 5.5));
        p.setYRot(0F);                                       // facing +z, at the zombie
        p.setYHeadRot(0F);
        p.setXRot(0F);
        reset();
        float before = zombie.getHealth();
        h.assertTrue((Boolean) Round33GameTests.call(volley(), "order", p, 1), "the volley was refused");
        h.succeedWhen(() -> {
            h.assertTrue(field("lastHits") == 1, "hits reported: " + field("lastHits"));
            h.assertTrue(field("lastKills") == 0, "kills reported: " + field("lastKills"));
            h.assertTrue(zombie.getHealth() < before, "the zombie was not hurt");
            w.discard();
            zombie.discard();
            Round33GameTests.remove(p);
        });
    }

    @GameTest(template = "empty", batch = "round111336_none", timeoutTicks = 20)
    public static void nothingIsReportedForNoHit(GameTestHelper h) {
        ServerPlayer p = Round33GameTests.survivalPlayer(h);
        reset();
        Round33GameTests.call(volley(), "landed", p, 0, 0);
        h.assertTrue(field("lastHits") == -1, "a report without hits");
        Round33GameTests.remove(p);
        h.succeed();
    }
}
