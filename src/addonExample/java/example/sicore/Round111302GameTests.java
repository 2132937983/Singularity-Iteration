package example.sicore;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.302 (Wingman combat batch 1, the feel): the hit-stop of each blow, the slash arc on the strike's timeline (half
 * across when the blow lands, the blade gathering light before), a kill counted by the Wingman, and the kills carried in the
 * squad view. The common classes are reached by reflection.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111302GameTests {
    private Round111302GameTests() {}

    private static Class<?> strikes() { return Round33GameTests.common("armory.WingmanStrikes"); }

    private static Object action(String name) { return Round1102GameTests.constant("armory.WingmanStrikes$Action", name); }

    private static int stop(String name, boolean crit, boolean kill) {
        return (Integer) Round33GameTests.call(strikes(), "hitStop", action(name), crit, kill);
    }

    private static int impact(String name) {
        try {
            return Round33GameTests.common("armory.WingmanStrikes$Action").getField("impact").getInt(action(name));
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(name, e);
        }
    }

    /** A cut holds 2 ticks, the finisher 3, a heavy blow 4, the slam 5; a crit and a kill one more each, never past 6. */
    @GameTest(template = "empty", batch = "round111302_feel", timeoutTicks = 5)
    public static void hitStopGrowsWithTheBlow(GameTestHelper h) {
        h.assertTrue(stop("MELEE_1", false, false) == 2, "a cut: " + stop("MELEE_1", false, false));
        h.assertTrue(stop("MELEE_3", false, false) == 3, "the finisher: " + stop("MELEE_3", false, false));
        h.assertTrue(stop("HEAVY", false, false) == 4, "a heavy blow: " + stop("HEAVY", false, false));
        h.assertTrue(stop("SLAM_IMPACT", false, false) == 5, "the slam: " + stop("SLAM_IMPACT", false, false));
        h.assertTrue(stop("MELEE_1", true, true) == 4, "a critical killing cut: " + stop("MELEE_1", true, true));
        h.assertTrue(stop("SLAM_IMPACT", true, true) == 6, "at most 6: " + stop("SLAM_IMPACT", true, true));
        h.assertTrue(stop("INTERCEPT", false, false) == 0 && stop("FLOURISH", false, false) == 0, "no stop without a blow");
        h.succeed();
    }

    /** The arc is under way when the blow lands (it used to start on the blow); a heavy blow gathers light first; a kick draws none. */
    @GameTest(template = "empty", batch = "round111302_feel", timeoutTicks = 5)
    public static void slashArcMeetsTheBlow(GameTestHelper h) {
        for (String name : new String[]{"MELEE_1", "MELEE_2", "MELEE_3", "HEAVY", "DASH"}) {
            float at = (Float) Round33GameTests.call(strikes(), "sweep", action(name), (float) impact(name));
            h.assertTrue(at > 0.3F && at < 0.6F, name + " is " + at + " across when it lands");
            float before = (Float) Round33GameTests.call(strikes(), "sweep", action(name), 0F);
            h.assertTrue(before <= 0F, name + " starts before the wind-up: " + before);
        }
        float gather = (Float) Round33GameTests.call(strikes(), "charge", action("HEAVY"), 4F);
        h.assertTrue(gather > 0.4F && gather < 0.5F, "a heavy blow gathers light over its wind-up: " + gather);
        h.assertTrue(Float.isNaN((Float) Round33GameTests.call(strikes(), "charge", action("HEAVY"), (float) impact("HEAVY"))),
            "no gathering once the arc runs");
        h.assertTrue(Float.isNaN((Float) Round33GameTests.call(strikes(), "sweep", action("KICK"), 5F)), "a kick draws no arc");
        h.assertTrue(Float.isNaN((Float) Round33GameTests.call(strikes(), "sweep", action("MELEE_1"), 20F)), "the arc is over");
        h.assertTrue((Integer) Round33GameTests.call(strikes(), "arc", action("MELEE_2")) == 1
            && (Integer) Round33GameTests.call(strikes(), "arc", action("HEAVY")) == 2, "the arcs of the combo");
        h.succeed();
    }

    /** A mob killed by a Wingman's blow counts as its kill. */
    @GameTest(template = "empty", batch = "round111302_kill", timeoutTicks = 20)
    public static void wingmanCountsItsKills(GameTestHelper h) {
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "wingman"));
        Mob w = (Mob) type.create(h.getLevel());
        h.assertTrue(w != null, "no wingman");
        w.moveTo(h.absoluteVec(new Vec3(1.5, 2, 1.5)));
        h.getLevel().addFreshEntity(w);
        Zombie z = h.spawn(EntityType.ZOMBIE, new Vec3(3.5, 2, 1.5));
        z.setNoAi(true);
        h.runAfterDelay(1, () -> {
            h.assertTrue((Integer) Round33GameTests.call(w, "kills") == 0, "no kills yet");
            z.hurt(h.getLevel().damageSources().mobAttack(w), 1000);
            h.assertTrue(!z.isAlive(), "the zombie lives");
            h.assertTrue((Integer) Round33GameTests.call(w, "kills") == 1, "kills " + Round33GameTests.call(w, "kills"));
            h.succeed();
        });
    }

    /** The squad view carries the kills of each Wingman to the owner's HUD. */
    @GameTest(template = "empty", batch = "round111302_feel", timeoutTicks = 5)
    public static void squadViewCarriesKills(GameTestHelper h) {
        try {
            Class<?> unit = Round33GameTests.common("armory.WingmanCommandPackets$Unit");
            var ctor = unit.getConstructors()[0];
            Object u = ctor.newInstance(java.util.UUID.randomUUID(), 7, (byte) 0, (byte) 0, (byte) 0, (byte) 0, 0F, 0F, 0F, -1,
                1F, -1F, (byte) 0, (byte) 0, 0F, 0F, 0F, -3, 5, (byte) 0x64, (byte) -1, (byte) 5, (byte) 1, 7);
            var buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            var write = unit.getDeclaredMethod("write", net.minecraft.network.FriendlyByteBuf.class);
            write.setAccessible(true);
            write.invoke(u, buf);
            var read = unit.getDeclaredMethod("read", net.minecraft.network.FriendlyByteBuf.class);
            read.setAccessible(true);
            Object back = read.invoke(null, buf);
            h.assertTrue((Integer) unit.getMethod("kills").invoke(back) == 5, "kills " + unit.getMethod("kills").invoke(back));
            h.assertTrue((Byte) unit.getMethod("flags").invoke(back) == 5, "flags " + unit.getMethod("flags").invoke(back));   // 0.1.11.310
            h.assertTrue(buf.readableBytes() == 0, "bytes left: " + buf.readableBytes());
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
        h.succeed();
    }
}
