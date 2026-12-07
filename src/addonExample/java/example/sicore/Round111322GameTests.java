package example.sicore;

import java.lang.reflect.Field;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.322 (escort audit, batch A: the follow's faults): a Wingman that settles on foot keeps where its owner stood (it
 * took off again every 11 ticks); the formation flight brakes in time when a fast owner stops (it sailed about 18 blocks
 * past); a standing owner who looks round keeps the formation where it is until the view has been far off for a second.
 * The pace on foot, the owner's floor height, the ceiling ease and the quiet feet are movement, seen in game.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111322GameTests {
    private Round111322GameTests() {}

    private static Field field(Object target, String name) {
        try {
            Field f = target.getClass().getDeclaredField(name);
            f.setAccessible(true);
            return f;
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(name, e);
        }
    }

    private static Object get(Object target, String name) {
        try { return field(target, name).get(target); } catch (IllegalAccessException e) { throw new AssertionError(name, e); }
    }

    private static void set(Object target, String name, Object value) {
        try { field(target, name).set(target, value); } catch (IllegalAccessException e) { throw new AssertionError(name, e); }
    }

    @GameTest(template = "empty", batch = "round111322_foot", timeoutTicks = 20)
    public static void settlingOnFootKeepsTheOwnersPlace(GameTestHelper h) {
        ServerPlayer owner = Round33GameTests.survivalPlayer(h);
        Entity w = Round1102GameTests.wingman(h, owner, new Vec3(2.5, 2, 2.5));
        try {
            Round33GameTests.call(w, "touchDownOnFoot", owner, w.position(), false);
            h.assertTrue(get(w, "landOwner") != null && get(w, "landPost") != null, "the settle on foot forgot where the owner stood");
        } finally {
            w.discard();
            Round33GameTests.remove(owner);
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111322_brake", timeoutTicks = 20)
    public static void theFormationBrakesInTime(GameTestHelper h) {
        Class<?> flight = Round33GameTests.common("armory.WingmanFlight");
        h.assertTrue(Math.abs((Double) Round33GameTests.call(flight, "brake", 3.0, 0.15) - 0.6) < 1.0E-9
            && (Double) Round33GameTests.call(flight, "brake", 0.0, 0.15) == 0.15, "the brake share");
        // an owner flying 4 blocks a tick stops dead; the Wingman, 2 blocks short of its place at 3 blocks a tick, must stop near it
        double x = -2, v = 3, owner = 4, furthest = x;
        for (int t = 0; t < 200; t++) {
            owner *= 0.5;   // the smoothed owner speed falls off
            double cap = (Double) Round33GameTests.call(flight, "cap", owner, 0.5);
            double accel = (Double) Round33GameTests.call(flight, "brake", Math.abs(v), (Double) Round33GameTests.call(flight, "accel", owner, 0.14));
            Vec3 want = (Vec3) Round33GameTests.call(flight, "want", new Vec3(-x, 0, 0), Vec3.ZERO, cap);
            v = ((Vec3) Round33GameTests.call(flight, "accelerate", new Vec3(v, 0, 0), want, accel)).x;
            x += v;
            furthest = Math.max(furthest, x);
        }
        h.assertTrue(furthest < 10, "it sailed " + furthest + " blocks past its place");
        h.assertTrue(Math.abs(x) < 0.5, "it did not settle at its place: " + x);
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111322_hold", timeoutTicks = 20)
    public static void aLookRoundKeepsTheFormation(GameTestHelper h) {
        ServerPlayer owner = Round33GameTests.survivalPlayer(h);
        Entity w = Round1102GameTests.wingman(h, owner, new Vec3(2.5, 2, 2.5));
        try {
            set(w, "ownerStill", 100);
            set(w, "formationYaw", 0F);
            owner.setYRot(50F);
            for (int i = 0; i < 30; i++) {
                set(w, "formationYawAt", -1 - i);
                Round33GameTests.call(w, "formation", owner);
            }
            h.assertTrue((Float) get(w, "formationYaw") == 0F, "a look 50 degrees off turned the standing formation");
            owner.setYRot(120F);
            for (int i = 0; i < 40; i++) {
                set(w, "formationYawAt", -100 - i);
                Round33GameTests.call(w, "formation", owner);
            }
            float yaw = (Float) get(w, "formationYaw");
            h.assertTrue(Math.abs(yaw - 120F) < 1F, "a look far off for a second did not re-anchor it: " + yaw);
        } finally {
            w.discard();
            Round33GameTests.remove(owner);
        }
        h.succeed();
    }
}
