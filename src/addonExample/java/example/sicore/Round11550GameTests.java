package example.sicore;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.50 (escort and open Armory phase F1, decision three B): the escort flight law of a Wingman: its limits
 * and the speed cost; the owner velocity measured from positions; the speed cost paid
 * with the upkeep, and the Wingman slows to cruise (without flying home) when only the speed cannot be paid; the catch-up
 * jump keeps the owner's velocity. {@code WingmanFlight} is reached by reflection.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round11550GameTests {
    private Round11550GameTests() {}

    private static final Class<?> FLIGHT = Round33GameTests.common("armory.WingmanFlight");

    private static Object f(String name, Object... args) { return Round33GameTests.call(FLIGHT, name, args); }

    private static double d(String name, Object... args) { return (Double) f(name, args); }

    // 0.1.11.445: that it keeps up at every speed is tested without a world (EscortTest, the same scenes and bounds)

    /** The limits grow with the owner's speed from the old values; the speed cost starts at cruise. */
    @GameTest(template = "empty", batch = "round11550_limits", timeoutTicks = 20)
    public static void limitsAndSpeedCost(GameTestHelper h) {
        h.assertTrue(d("cap", 0.0, 0.9) == 0.9 && d("accel", 0.0, 0.14) == 0.14, "an owner at rest: the old limits");
        h.assertTrue(Math.abs(d("cap", 4.0, 0.9) - 5.5) < 1e-9 && d("cap", 20.0, 0.9) == 6.0, "the cap follows the owner up to 6");
        h.assertTrue(d("accel", 4.0, 0.14) > 0.7 && d("accel", 20.0, 0.14) == 0.9, "the acceleration grows up to 0.9");
        h.assertTrue(d("speedCost", 0.9, 0.9) == 0 && d("speedCost", 0.5, 0.9) == 0, "no cost at or below cruise");
        h.assertTrue(Math.abs(d("speedCost", 4.0, 0.9) - 30 * (16 - 0.81)) < 1e-6, "the maneuver formula above cruise");
        Vec3 v = (Vec3) f("ownerVelocity", Vec3.ZERO, new Vec3(2, 0, 0));
        h.assertTrue(Math.abs(v.x - 1.0) < 1e-9, "the owner velocity is smoothed");
        h.assertTrue(((Vec3) f("ownerVelocity", new Vec3(2, 0, 0), new Vec3(40, 0, 0))).equals(Vec3.ZERO), "a teleport resets it");
        h.succeed();
    }

    private static void setDouble(Object target, String field, double value) { ArmoryServiceGameTests.set(target, field, value); }

    private static int intField(Object target, String name) { return (Integer) ArmoryServiceGameTests.field(target, name); }

    /** The speed flown is paid with the upkeep; when only the speed cannot be paid, the Wingman slows but does not go home. */
    @GameTest(template = "empty", batch = "round11550_upkeep", timeoutTicks = 20)
    public static void speedIsPaidWithTheUpkeep(GameTestHelper h) {
        ServerPlayer owner = Round33GameTests.survivalPlayer(h);
        Entity w = Round1102GameTests.wingman(h, owner, new Vec3(1.5, 4, 1.5));
        Round33GameTests.call(w, "setReserve", 100_000L);
        setDouble(w, "speedDue", 1000);
        Round33GameTests.call(w, "upkeep", h.getLevel(), owner);
        long reserve = (Long) Round33GameTests.call(w, "reserve");
        h.assertTrue(reserve == 100_000L - 160 - 1000, "the reserve pays upkeep and speed: " + reserve);
        h.assertTrue(!(Boolean) Round33GameTests.call(w, "speedStarved"), "paid: full escort speed");
        Round33GameTests.call(w, "setReserve", 200L);
        setDouble(w, "speedDue", 1000);
        Round33GameTests.call(w, "upkeep", h.getLevel(), owner);
        h.assertTrue((Boolean) Round33GameTests.call(w, "speedStarved"), "the speed could not be paid: cruise only");
        h.assertTrue(intField(w, "lowPowerSeconds") == 0, "the upkeep itself was paid: no low power");
        h.assertTrue((Byte) Round33GameTests.call(w, "state") == 0, "still active");
        w.discard();
        Round33GameTests.remove(owner);
        h.succeed();
    }

    /** The owner's velocity comes from its moves; the catch-up jump keeps it (the Wingman does not stop dead). */
    @GameTest(template = "empty", batch = "round11550_catchup", timeoutTicks = 20)
    public static void ownerVelocityAndCatchUp(GameTestHelper h) {
        ServerPlayer owner = Round33GameTests.survivalPlayer(h);
        Entity w = Round1102GameTests.wingman(h, owner, new Vec3(1.5, 4, 1.5));
        Vec3 start = owner.position();
        for (int i = 0; i < 8; i++) {
            owner.setPos(start.x + 1.5 * i, start.y + 2, start.z);
            Round33GameTests.call(w, "trackOwner", owner);
        }
        Vec3 v = (Vec3) Round33GameTests.call(w, "ownerVelocity");
        h.assertTrue(Math.abs(v.x - 1.5) < 0.02 && Math.abs(v.z) < 1e-6, "owner velocity " + v);
        Round33GameTests.call(w, "catchUp", owner);
        h.assertTrue(w.getDeltaMovement().distanceTo(v) < 1e-9, "the jump keeps the owner's velocity: " + w.getDeltaMovement());
        w.discard();
        Round33GameTests.remove(owner);
        h.succeed();
    }
}
