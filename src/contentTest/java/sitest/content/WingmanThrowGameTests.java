package sitest.content;

import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.armory.WingmanImpact;
import com.miophas.singularity_iteration.common.armory.WingmanStrikes.Action;
import com.miophas.singularity_iteration.common.armory.WingmanThrow;
import com.miophas.singularity_iteration.common.armory.WingmanTumble;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3f;

/** 0.1.11.430: a blow throws the body it hits ({@link WingmanThrow}), and the client sees it tumble ({@link WingmanTumble}). */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class WingmanThrowGameTests {
    private WingmanThrowGameTests() {}

    private static Object call(String name, Class<?>[] types, Object... args) {
        try {
            var m = WingmanThrow.class.getDeclaredMethod(name, types);
            m.setAccessible(true);
            return m.invoke(null, args);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(name, e);
        }
    }

    private static boolean ready(LivingEntity e) { return (boolean) call("ready", new Class<?>[]{LivingEntity.class}, e); }

    private static void strike(WingmanEntity w, LivingEntity e, Action a, Vec3 from, int stop) {
        call("strike", new Class<?>[]{WingmanEntity.class, LivingEntity.class, Action.class, Vec3.class, int.class}, w, e, a, from, stop);
    }

    private static Zombie husk(GameTestHelper h, Vec3 at) {
        Zombie z = WingmanMeleeGameTests.husk(h, at, 1000, true);
        z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(60);
        z.setHealth(60);
        z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0);
        return z;
    }

    /** A heavy blow: the mob hangs for the hit-stop, flies up and away, cannot strike till it has lain a while, then can again and is not thrown at once. */
    @GameTest(template = "arena", timeoutTicks = 160, batch = "wingman_throw_1")
    public static void aHeavyBlowThrowsItsTarget(GameTestHelper h) {
        ServerPlayer owner = WingmanAttackSlotGameTests.owner(h, new Vec3(2.5, 1, 2.5));
        WingmanEntity w = WingmanAttackSlotGameTests.deploy(h, owner, new Vec3(2.5, 6, 3.5));
        w.setNoAi(true);   // the blows are the test's own
        Zombie z = husk(h, new Vec3(12.5, 2, 12.5));
        Vec3[] from = {null};
        double[] top = {0};
        int[] t = {-1}, down = {-1}, free = {-1};
        h.onEachTick(() -> {
            if (h.getTick() < 10) return;
            if (from[0] == null) {
                from[0] = z.position();
                h.assertTrue(z.onGround() && ready(z), "the mob is not ready to be thrown");
                strike(w, z, Action.HEAVY, z.position().add(-1.5, 0, 0), 5);
            }
            t[0]++;
            if (t[0] == 4) h.assertTrue(z.position().distanceTo(from[0]) < 0.05, "it does not hang still in the hit-stop: " + z.position().subtract(from[0]));
            top[0] = Math.max(top[0], z.getY() - from[0].y);
            if (down[0] < 0 && t[0] > 8 && z.onGround()) down[0] = t[0];
            if (free[0] < 0 && !WingmanImpact.staggered(z)) free[0] = t[0];
            if (free[0] >= 0 && t[0] == free[0] + 5) {
                Vec3 way = z.position().subtract(from[0]);
                h.assertTrue(top[0] > 0.4 && way.x > 1.5 && Math.abs(way.z) < 0.6, "it flew " + way + ", up " + top[0]);
                h.assertTrue(free[0] - down[0] >= WingmanThrow.LIES - 2, "down at " + down[0] + ", free at " + free[0]);
                h.assertTrue(!ready(z), "it can be thrown again at once");
                WingmanMeleeGameTests.end(h, owner, List.of(z), w);
                h.succeed();
            }
        });
    }

    /** A body that meets a wall stays on this side of it, and one in its way goes down with it; the last is not thrown by a cut that does not kill. */
    @GameTest(template = "arena", timeoutTicks = 120, batch = "wingman_throw_2")
    public static void aBodyMeetsAWallAndAnother(GameTestHelper h) {
        ServerPlayer owner = WingmanAttackSlotGameTests.owner(h, new Vec3(2.5, 1, 2.5));
        WingmanEntity w = WingmanAttackSlotGameTests.deploy(h, owner, new Vec3(2.5, 6, 3.5));
        w.setNoAi(true);   // the blows are the test's own
        for (int z = 10; z <= 15; z++) for (int y = 0; y <= 6; y++) h.setBlock(17, y, z, Blocks.STONE);
        Zombie a = husk(h, new Vec3(12.5, 2, 12.5)), b = husk(h, new Vec3(14.2, 2, 12.5));
        double wall = h.absoluteVec(new Vec3(17, 0, 0)).x;
        double[] at = {0, 0};
        h.onEachTick(() -> {
            if (h.getTick() == 10) {
                at[0] = b.getX();
                strike(w, a, Action.MELEE_1, a.position().add(-1.5, 0, 0), 3);
                h.assertTrue(!WingmanThrow.flying(a), "a cut that does not kill throws");
                strike(w, a, Action.KICK, a.position().add(-1.5, 0, 0), 2);
                h.assertTrue(WingmanThrow.flying(a), "the kick does not throw");
            }
            if (WingmanThrow.flying(b)) at[1] = 1;
            h.assertTrue(a.getX() < wall && b.getX() < wall, "through the wall at " + h.getTick() + ": " + h.relativeVec(a.position()) + " " + h.relativeVec(b.position()) + " wall " + wall + " / " + a.getX());
            if (h.getTick() < 60) return;
            h.assertTrue(at[1] == 1 && b.getX() > at[0] + 0.3, "the mob in the way was not knocked over: " + (b.getX() - at[0]));
            h.assertTrue(!WingmanThrow.flying(a) && !WingmanThrow.flying(b), "a flight does not end");
            WingmanMeleeGameTests.end(h, owner, List.of(a, b), w);
            h.succeed();
        });
    }

    /** What cannot be shaken is not thrown, nor what flies; nothing is thrown at the owner. */
    @GameTest(template = "arena", timeoutTicks = 20, batch = "wingman_throw_3")
    public static void whoIsThrownAndWhereTo(GameTestHelper h) {
        ServerPlayer owner = WingmanAttackSlotGameTests.owner(h, new Vec3(12.5, 1, 8.5));
        for (EntityType<?> type : List.of(EntityType.IRON_GOLEM, EntityType.WARDEN, EntityType.WITHER, EntityType.PHANTOM, EntityType.GHAST))
            h.assertTrue(!WingmanThrow.throwable((LivingEntity) type.create(h.getLevel())), type + " can be thrown");
        for (EntityType<?> type : List.of(EntityType.HUSK, EntityType.SPIDER, EntityType.CREEPER, EntityType.PIGLIN_BRUTE))
            h.assertTrue(WingmanThrow.throwable((LivingEntity) type.create(h.getLevel())), type + " cannot be thrown");
        Zombie z = husk(h, new Vec3(12.5, 2, 12.5));
        Vec3 to = owner.position().subtract(z.position()).multiply(1, 0, 1).normalize();
        for (int i = 0; i < 16; i++) {
            Vec3 v = new Vec3(Math.cos(i * Math.PI / 8), 0.3, Math.sin(i * Math.PI / 8));
            Vec3 out = (Vec3) call("spareOwner", new Class<?>[]{Player.class, LivingEntity.class, Vec3.class}, owner, z, v);
            h.assertTrue(out.x * to.x + out.z * to.z < 1.0E-6, "thrown at the owner: " + v + " -> " + out);
            h.assertTrue(v.x * to.x + v.z * to.z > 0 || out.equals(v), "changed for nothing: " + v + " -> " + out);
        }
        z.discard();
        h.getLevel().getServer().getPlayerList().remove(owner);
        h.succeed();
    }

    /** The turn of a thrown body: upright in the hit-stop, over in the air, flat where it lands, and up again; a dead one stays down. */
    @GameTest(template = "arena", timeoutTicks = 5, batch = "wingman_throw_3")
    public static void aThrownBodyLiesAndGetsUp(GameTestHelper h) {
        for (int i = 0; i < 12; i++) {
            for (boolean alive : new boolean[]{true, false}) {
                WingmanTumble t = new WingmanTumble(new Vec3(Math.cos(i) * 0.05 * i, 0.3, Math.sin(i) * 0.05 * i), 4, true);
                for (int k = 0; k < 4; k++) t.step(true, alive);
                h.assertTrue(up(t).y > 0.9999F, "it turns in the hit-stop");
                for (int k = 0; k < 10; k++) t.step(false, alive);
                h.assertTrue(up(t).y < 0.8F, "it does not tumble");
                for (int k = 0; k < 7; k++) h.assertTrue(t.step(true, alive), "it is up at once");
                h.assertTrue(Math.abs(up(t).y) < 0.05F && t.low > 0.95F && t.sink(1, 1.95F, 0.6F) > 0.7F, "it does not lie flat: " + up(t));
                boolean on = true;
                for (int k = 0; k < 30 && on; k++) on = t.step(true, alive);
                h.assertTrue(alive ? !on && up(t).y > 0.999F && t.low < 0.01F : on && Math.abs(up(t).y) < 0.01F, (alive ? "it does not get up: " : "the dead one gets up: ") + up(t));
            }
        }
        h.succeed();
    }

    private static Object relay(String name, Class<?>[] types, Object... args) {
        try {
            var m = Class.forName("com.miophas.singularity_iteration.common.armory.WingmanRelay").getDeclaredMethod(name, types);
            m.setAccessible(true);
            return m.invoke(null, args);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(name, e);
        }
    }

    /** 0.1.11.431: three Wingmen on a strong mob: one sends it up, another catches it in the air, the next drives it down, each a blow that lands. */
    @GameTest(template = "arena", timeoutTicks = 420, batch = "wingman_relay_1")
    public static void threeHandAStrongMobOn(GameTestHelper h) {
        ServerPlayer owner = WingmanAttackSlotGameTests.owner(h, new Vec3(12.5, 1, 3.5));
        Zombie z = husk(h, new Vec3(12.5, 2, 13.5));
        z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(99);
        WingmanEntity[] w = new WingmanEntity[3];
        for (int i = 0; i < 3; i++) w[i] = WingmanAttackSlotGameTests.deploy(h, owner, new Vec3(8.5 + i * 3, 4, 4.5));
        float[] health = {99};
        int[] last = {0, 0, 0}, blow = {-1};   // the step of the relay, the best relay, the tick of its last blow
        double[] top = {0};
        WingmanEntity[] by = {null};
        StringBuilder log = new StringBuilder();
        h.onEachTick(() -> {
            if (h.getTick() == 1) z.setHealth(99);
            top[0] = Math.max(top[0], z.getY());
            if (z.getHealth() < health[0] - 0.01F && z.getLastHurtByMob() instanceof WingmanEntity x) {
                Action a = x.action();
                boolean up = !z.onGround();
                log.append(' ').append(h.getTick()).append(a).append(up ? "^" : "");
                if (a == Action.UPPER) last[0] = 1;
                else if (last[0] == 1 && a == Action.DASH && up && x != by[0]) last[0] = 2;
                else if (last[0] == 2 && a == Action.MELEE_3 && up && x != by[0]) last[0] = 3;
                else last[0] = 0;
                last[1] = Math.max(last[1], last[0]);
                by[0] = x;
            }
            health[0] = z.getHealth();
            if (last[1] < 3 && h.getTick() < 400 && z.isAlive()) return;
            WingmanMeleeGameTests.end(h, owner, List.of(z), w);
            h.assertTrue(last[1] == 3 && top[0] - h.absoluteVec(Vec3.ZERO).y > 2, "no whole relay (" + last[1] + "), up to " + (top[0] - h.absoluteVec(Vec3.ZERO).y) + ":" + log);
            h.succeed();
        });
    }

    /** 0.1.11.431: nobody sends a mob up alone, and a weak one is not juggled. */
    @GameTest(template = "arena", timeoutTicks = 200, batch = "wingman_relay_2")
    public static void oneAloneDoesNotLaunch(GameTestHelper h) {
        ServerPlayer owner = WingmanAttackSlotGameTests.owner(h, new Vec3(12.5, 1, 3.5));
        WingmanEntity w = WingmanAttackSlotGameTests.deploy(h, owner, new Vec3(12.5, 4, 4.5));
        Zombie z = husk(h, new Vec3(12.5, 2, 11.5));
        h.onEachTick(() -> {
            h.assertTrue(w.action() != Action.UPPER, "it launches with nobody to go on");
            if (h.getTick() < 180) return;
            h.assertTrue(z.getHealth() < 60, "it did not fight");
            WingmanMeleeGameTests.end(h, owner, List.of(z), w);
            h.succeed();
        });
    }

    /** 0.1.11.431: a place by a mob is moved round it out of the owner's line of sight, and only then. */
    @GameTest(template = "arena", timeoutTicks = 5, batch = "wingman_throw_3")
    public static void thePlacesLeaveTheOwnersViewFree(GameTestHelper h) {
        ServerPlayer owner = WingmanAttackSlotGameTests.owner(h, new Vec3(12.5, 1, 4.5));
        Zombie z = husk(h, new Vec3(12.5, 2, 12.5));
        Vec3 to = owner.position().subtract(z.position()).multiply(1, 0, 1).normalize();
        for (int i = 0; i < 32; i++) {
            Vec3 way = new Vec3(Math.cos(i * Math.PI / 16), 0, Math.sin(i * Math.PI / 16)), at = z.position().add(way.scale(2)).add(0, 1, 0);
            Vec3 out = (Vec3) relay("aside", new Class<?>[]{Vec3.class, LivingEntity.class, ServerPlayer.class}, at, z, owner);
            Vec3 now = out.subtract(z.position()).multiply(1, 0, 1);
            h.assertTrue(Math.abs(now.length() - 2) < 1.0E-6 && now.normalize().dot(to) < 0.83, "in the owner's view: " + way + " -> " + now);
            h.assertTrue(way.dot(to) > 0.82 || out.equals(at), "moved for nothing: " + way + " -> " + now);
        }
        z.discard();
        h.getLevel().getServer().getPlayerList().remove(owner);
        h.succeed();
    }

    private static Vector3f up(WingmanTumble t) { return t.turn.transform(new Vector3f(0, 1, 0)); }
}
