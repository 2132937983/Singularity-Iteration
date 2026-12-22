package sitest.content;

import com.miophas.singularity_iteration.common.armory.WingmanActivity;
import com.miophas.singularity_iteration.common.armory.WingmanCommands;
import com.miophas.singularity_iteration.common.armory.WingmanDuty;
import com.miophas.singularity_iteration.common.armory.WingmanCommandState;
import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.armory.WingmanIntent;
import com.miophas.singularity_iteration.common.armory.WingmanMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** 0.1.11.427 (one automatic behaviour): without an order a Wingman protects, breaks off, shares out the mobs and comes back when called. */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class WingmanAutonomyGameTests {
    private WingmanAutonomyGameTests() {}

    private static final Vec3 OWNER = new Vec3(12.5, 1, 3.5);

    private static WingmanEntity deploy(GameTestHelper h, ServerPlayer owner, Vec3 at) { return WingmanAttackSlotGameTests.deploy(h, owner, at); }

    private static Zombie husk(GameTestHelper h, Vec3 at) { return WingmanMeleeGameTests.husk(h, at, 1000, true); }

    /** What each Wingman is doing, for a message. */
    private static String targets(GameTestHelper h, WingmanEntity... squad) {
        StringBuilder text = new StringBuilder();
        for (WingmanEntity w : squad) {
            var target = h.getLevel().getEntity(w.lockedTargetId());
            text.append(' ').append(w.duty.role()).append(w.duty.withdrawing() ? " withdraws from " : " on ").append(target == null ? w.lockedTargetId() : target.getType().toShortString()
                + (target.isAlive() ? "" : " (dead)") + " at " + h.relativePos(target.blockPosition()).toShortString()).append(", state ").append(w.state()).append(", ").append(w.action()).append(';');
        }
        return text.toString();
    }

    private static WingmanIntent intent(ServerPlayer owner, WingmanEntity w) {
        for (var u : WingmanCommands.squad(owner, new WingmanCommandState()).units()) if (u.id().equals(w.getUUID())) return WingmanIntent.byId(u.intent());
        return null;
    }

    /** A lone Wingman, no guard and no escort, stops an arrow at its owner (only an escort or the guard of four did). */
    @GameTest(template = "arena", timeoutTicks = 60, batch = "wingman_auto_arrow")
    public static void anyWingmanStopsAnArrow(GameTestHelper h) {
        ServerPlayer owner = WingmanAttackSlotGameTests.owner(h, OWNER);
        WingmanEntity w = deploy(h, owner, new Vec3(12.5, 3, 5.5));
        Arrow[] arrow = {null};
        h.runAtTickTime(20, () -> {
            Vec3 from = h.absoluteVec(new Vec3(12.5, 2.5, 13.5)), to = owner.getBoundingBox().getCenter();
            arrow[0] = new Arrow(h.getLevel(), from.x, from.y, from.z, new ItemStack(Items.ARROW), null);
            arrow[0].setNoGravity(true);
            arrow[0].setDeltaMovement(to.subtract(from).normalize().scale(0.8));
            h.getLevel().addFreshEntity(arrow[0]);
        });
        h.runAtTickTime(40, () -> {
            boolean stopped = arrow[0].isRemoved() && owner.getHealth() == owner.getMaxHealth();
            WingmanIntent shown = intent(owner, w);
            WingmanMeleeGameTests.end(h, owner, List.of(), w);
            h.assertTrue(stopped, "the arrow was not stopped");
            h.assertTrue(shown == WingmanIntent.INTERCEPT, "the card says " + shown);
            h.succeed();
        });
    }

    /** Badly hurt it breaks off by itself; the mob on it turns to a squadmate; it mends and goes back in at 60 % health, not before. */
    @GameTest(template = "arena", timeoutTicks = 420, batch = "wingman_auto_withdraw")
    public static void badlyHurtItBreaksOff(GameTestHelper h) {
        ServerPlayer owner = WingmanAttackSlotGameTests.owner(h, OWNER);
        Zombie z = husk(h, new Vec3(12.5, 2, 13.5));
        WingmanEntity a = deploy(h, owner, new Vec3(10.5, 4, 6.5)), b = deploy(h, owner, new Vec3(14.5, 4, 6.5));
        h.runAtTickTime(60, () -> {
            z.setTarget(a);
            a.setHealth(a.getMaxHealth() * 0.3F);
            a.hurt(h.getLevel().damageSources().mobAttack(z), a.getMaxHealth() * 0.15F);
        });
        h.runAtTickTime(63, () -> {
            h.assertTrue(a.isAlive() && a.activity() == WingmanActivity.WITHDRAW, "at " + a.getHealth() + " health it does " + a.activity());
            h.assertTrue(z.getTarget() == b, "its attacker is on " + z.getTarget());
            h.assertTrue(intent(owner, a) == WingmanIntent.WITHDRAW, "the card says " + intent(owner, a));
            h.assertTrue(b.activity() == WingmanActivity.AUTO || b.activity() == WingmanActivity.ASSIST, "the squadmate does " + b.activity());
        });
        h.runAtTickTime(110, () -> h.assertTrue(a.distanceTo(owner) < 8, "it stayed " + a.distanceTo(owner) + " blocks from its owner"));
        // 0.1.11.433: it went back in after 8 s with the health it had left with, and plain gear never mended
        h.onEachTick(() -> {
            if (h.getTick() <= 110 || a.activity() == WingmanActivity.WITHDRAW && h.getTick() < 400) return;
            var now = a.activity();
            float health = a.getHealth() / a.getMaxHealth();
            WingmanMeleeGameTests.end(h, owner, List.of(z), a, b);
            h.assertTrue(now == WingmanActivity.AUTO || now == WingmanActivity.ASSIST, "it never went back in: " + now);
            h.assertTrue(health >= WingmanDuty.WITHDRAWN_UNTIL, "it went back in at " + health);
            h.succeed();
        });
    }

    /** 0.1.11.433: it breaks off when another blow like the last would shoot it down, keeps over the heads of what is near, and comes back for an owner as badly off. */
    @GameTest(template = "arena", timeoutTicks = 200, batch = "wingman_auto_next_blow")
    public static void itLeavesBeforeTheBlowThatWouldEndIt(GameTestHelper h) {
        ServerPlayer owner = WingmanAttackSlotGameTests.owner(h, OWNER);
        Zombie z = husk(h, new Vec3(12.5, 2, 7.5));
        WingmanEntity w = deploy(h, owner, new Vec3(12.5, 4, 5.5));
        float max = w.getMaxHealth();
        h.runAtTickTime(40, () -> {
            w.setHealth(max * 0.55F);
            w.hurt(h.getLevel().damageSources().mobAttack(z), max * 0.1F);
        });
        h.runAtTickTime(43, () -> {
            h.assertTrue(w.activity() == WingmanActivity.AUTO, "a scratch at " + w.getHealth() + " health makes it " + w.activity());
            w.invulnerableTime = 0;
            w.setHealth(max * 0.65F);
            w.hurt(h.getLevel().damageSources().mobAttack(z), max * 0.37F);
        });
        h.runAtTickTime(46, () -> h.assertTrue(w.getHealth() > max * WingmanDuty.WITHDRAW_AT && w.activity() == WingmanActivity.WITHDRAW,
            "with " + w.getHealth() + " health left by a blow of " + max * 0.37F + " it does " + w.activity()));
        h.runAtTickTime(80, () -> {
            h.assertTrue(w.getY() - owner.getY() > 2.8, "it keeps " + (w.getY() - owner.getY()) + " blocks up with an enemy near");
            owner.setHealth(owner.getMaxHealth() * 0.2F);
        });
        h.runAtTickTime(84, () -> {
            var now = w.activity();
            WingmanMeleeGameTests.end(h, owner, List.of(z), w);
            h.assertTrue(now == WingmanActivity.AUTO, "its owner is badly off and it does " + now);
            h.succeed();
        });
    }

    /** "Back to me" stops a fight at once and holds for a mob that minds its own business; the owner's own blow lets the squad go again. */
    @GameTest(template = "arena", timeoutTicks = 260, batch = "wingman_auto_close")
    public static void calledBackUntilTheOwnerStrikes(GameTestHelper h) {
        ServerPlayer owner = WingmanAttackSlotGameTests.owner(h, OWNER);
        Zombie z = husk(h, new Vec3(12.5, 2, 15.5));
        WingmanEntity w = deploy(h, owner, new Vec3(12.5, 4, 6.5));
        h.runAtTickTime(50, () -> {
            h.assertTrue(w.lockedTargetId() == z.getId(), "it does not fight");
            w.duty.order(com.miophas.singularity_iteration.common.armory.WingmanOrder.HOLD, z.position(), null);
            close(w);
            z.setTarget(null);
        });
        h.runAtTickTime(52, () -> h.assertTrue(w.lockedTargetId() < 0 && w.duty.orderPos() == null, "it did not break off"));
        h.onEachTick(() -> { if (h.getTick() > 50 && h.getTick() < 180 && z.getTarget() == w) z.setTarget(null); });
        h.runAtTickTime(180, () -> {
            h.assertTrue(w.mode() == WingmanMode.CLOSE && w.lockedTargetId() < 0 && w.distanceTo(owner) < 8, "it did not stay: " + w.mode() + " at " + w.distanceTo(owner));
            owner.setLastHurtMob(z);
        });
        h.runAtTickTime(190, () -> {
            boolean on = w.mode() == WingmanMode.AUTO && w.lockedTargetId() == z.getId();
            WingmanIntent shown = intent(owner, w);
            WingmanMeleeGameTests.end(h, owner, List.of(z), w);
            h.assertTrue(on, "it did not join its owner's fight");
            h.assertTrue(shown == WingmanIntent.CALLED, "the card says " + shown);
            h.succeed();
        });
    }

    private static void close(WingmanEntity w) {
        try {
            var m = w.duty.getClass().getDeclaredMethod("close");
            m.setAccessible(true);
            m.invoke(w.duty);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("close", e);
        }
    }

    /** Four Wingmen and two mobs: two on each, whichever the owner calls; with the called one alone all four are on it. */
    @GameTest(template = "arena", timeoutTicks = 260, batch = "wingman_auto_share")
    public static void theSquadSharesOutTheMobs(GameTestHelper h) {
        WingmanMeleeGameTests.alone(h);
        ServerPlayer owner = WingmanAttackSlotGameTests.owner(h, OWNER);
        Zombie x = husk(h, new Vec3(8.5, 2, 13.5)), y = husk(h, new Vec3(16.5, 2, 13.5));
        WingmanEntity[] w = new WingmanEntity[4];
        for (int i = 0; i < 4; i++) w[i] = deploy(h, owner, new Vec3(8.5 + i * 2.5, 4, 4.5));
        int[] even = {0}, seen = {0};
        h.onEachTick(() -> {
            if (h.getTick() > 60 && h.getTick() <= 200) {
                owner.setLastHurtMob(x);
                Map<Integer, Integer> on = new HashMap<>();
                for (WingmanEntity m : w) on.merge(m.lockedTargetId(), 1, Integer::sum);
                seen[0]++;
                if (on.getOrDefault(x.getId(), 0) == 2 && on.getOrDefault(y.getId(), 0) == 2) even[0]++;
            }
            if (h.getTick() == 200) y.discard();
            if (h.getTick() == 230) {
                int all = 0;
                for (WingmanEntity m : w) if (m.lockedTargetId() == x.getId()) all++;
                String where = all < 4 ? targets(h, w) : "";
                WingmanMeleeGameTests.end(h, owner, new ArrayList<>(List.of(x)), w);
                h.assertTrue(even[0] > seen[0] * 0.8, "two and two in " + even[0] + " of " + seen[0] + " ticks");
                h.assertTrue(all == 4, all + " of 4 on the last mob:" + where);
                h.succeed();
            }
        });
    }

    /** Three mobs on the owner: the Wingmen draw them off without a dispersal mode. */
    @GameTest(template = "arena", timeoutTicks = 120, batch = "wingman_auto_crowd")
    public static void aSwarmedOwnerIsRelieved(GameTestHelper h) {
        ServerPlayer owner = WingmanAttackSlotGameTests.owner(h, new Vec3(12.5, 1, 11.5));
        List<Zombie> mobs = new ArrayList<>();
        for (int i = 0; i < 4; i++) mobs.add(husk(h, new Vec3(9.5 + i * 2, 2, 14.5)));
        WingmanEntity a = deploy(h, owner, new Vec3(10.5, 4, 10.5)), b = deploy(h, owner, new Vec3(14.5, 4, 10.5));
        for (Zombie z : mobs) z.setTarget(owner);
        h.runAtTickTime(80, () -> {
            long left = mobs.stream().filter(z -> z.getTarget() == owner).count();
            WingmanMeleeGameTests.end(h, owner, mobs, a, b);
            h.assertTrue(left <= 1, left + " of 4 still on the owner");
            h.succeed();
        });
    }
}
