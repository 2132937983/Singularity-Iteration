// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.core.runtime.state.ServerState;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.425 (Wingman attack slots): how many Wingmen go in on one mob at a time.
 *
 * <p>Before, every melee Wingman on a mob went in at once: four blades on one zombie met in its middle, and the squad was a
 * knot. Now each mob has a ring: {@link #STRIKERS_ON_A_MOB} Wingmen (three round a big one or a boss) have a strike slot and close in; the others
 * keep a waiting place on a circle round it, each in its own eighth, facing it, and circle slowly. A striker gives up its
 * slot after its combo's finisher or a dive slam, after {@link #LEASE} ticks, or when it gets no nearer for {@link #STALL}
 * ticks, when another waits; the one that waited
 * longest goes in next. A mob that goes for the owner close by is always fought (no waiting while the owner is hit), and
 * ranged Wingmen do not take slots.
 */
public final class WingmanAttackSlots {
    /** Strike slots on one mob; on a big one (room round it for three: as wide as an iron golem, or a boss). */
    public static final int STRIKERS_ON_A_MOB = 2, BIG_STRIKERS = 3;
    static final float BIG_WIDTH = 1.35F;
    /** Ticks a striker keeps its slot at most while another waits; ticks it waits after giving it up. */
    static final int LEASE = 80, REST = 20;
    /**
     * Ticks a striker may hold its slot without getting nearer (by {@link #PROGRESS} blocks) or into reach, while another
     * waits: a Wingman kept back by its leash or its role gave its slot away only after {@link #LEASE} ticks.
     */
    static final int STALL = 20;
    static final double PROGRESS = 0.5, IN_REACH = 3.0;
    /** A Wingman that has not asked for this long has left the ring. */
    static final int GONE = 5;
    static final int SECTORS = 8;
    /** Blocks between the bodies at the waiting place; radians a tick of the slow circling. */
    static final double WAIT_GAP = 3.0, ORBIT = 0.006;
    /** A mob closer to its owner than this that goes for the owner is always fought. */
    static final double URGENT = 4.0;

    private static final Map<LivingEntity, Ring> RINGS = ServerState.map();

    private static final class Member {
        final WingmanEntity w;
        long seen, since, restUntil, waitingSince, closerAt;
        double closest;
        boolean striking, roundDone, left;
        int sector;

        Member(WingmanEntity w) { this.w = w; }
    }

    private static final class Ring {
        final List<Member> members = new ArrayList<>(4);
    }

    private final WingmanEntity self;
    @Nullable private LivingEntity on;
    @Nullable private Member mine;

    WingmanAttackSlots(WingmanEntity self) { this.self = self; }

    /** True while this Wingman holds a strike slot. */
    public boolean striking() { return inRing() && mine.striking; }

    /** True while it keeps a waiting place on a ring. */
    public boolean waiting() { return inRing() && !mine.striking; }

    private boolean inRing() { return mine != null && !mine.left && self.level().getGameTime() - mine.seen <= GONE; }

    /** The mob of its ring, or null. */
    @Nullable public LivingEntity ringOn() { return inRing() ? on : null; }

    /** True when this Wingman may close in on {@code enemy} now; takes or keeps a slot, or keeps its place in the ring. */
    boolean mayStrike(LivingEntity enemy, ServerPlayer player) {
        long now = self.level().getGameTime();
        if (now % 200 == 0) sweep(now);
        Ring ring = RINGS.computeIfAbsent(enemy, e -> new Ring());
        prune(ring, enemy, now);
        Member me = join(ring, enemy, now);
        me.seen = now;
        if (urgent(enemy, player)) { strike(me, now); return true; }
        int strikers = 0;
        Member next = null;
        for (Member m : ring.members) {
            if (m.striking) strikers++;
            else if (now >= m.restUntil && (next == null || m.waitingSince < next.waitingSince
                || m.waitingSince == next.waitingSince && m.w.getId() < next.w.getId())) next = m;
        }
        if (me.striking) {
            double d = self.distanceTo(enemy) - enemy.getBbWidth() / 2;
            if (d <= IN_REACH || d < me.closest - PROGRESS) { me.closest = Math.min(me.closest, d); me.closerAt = now; }
            if (next != null && (me.roundDone || now - me.since > LEASE || now - me.closerAt > STALL)) {
                giveUp(me, now);
                return false;
            }
            me.roundDone = false;
            return true;
        }
        if (next == me && strikers < cap(enemy)) { strike(me, now); return true; }
        return false;
    }

    /** Each tick it fights {@code enemy} in melee: a strike, a peel-off or a hit pause keeps its place in the ring. */
    void touch(LivingEntity enemy) {
        if (mine != null && on == enemy) mine.seen = self.level().getGameTime();
    }

    /**
     * The combo's finisher or a slam landed: the slot goes to a waiting Wingman, if any. 0.1.11.426: at once, so the next one
     * goes in while this one peels off (the slot stood empty until it had flown out and back).
     */
    void roundDone() {
        if (!striking()) return;
        long now = self.level().getGameTime();
        Ring ring = RINGS.get(on);
        if (ring == null) return;
        for (Member m : ring.members) {
            if (m == mine || m.striking || now < m.restUntil || now - m.seen > GONE) continue;
            giveUp(mine, now);
            return;
        }
        mine.roundDone = true;
    }

    private static void giveUp(Member m, long now) {
        m.striking = false;
        m.roundDone = false;
        m.restUntil = now + REST;
        m.waitingSince = now;
    }

    /** Leaves the ring (another activity, another target). */
    void leave() {
        if (on != null && mine != null) {
            Ring ring = RINGS.get(on);
            if (ring != null) {
                ring.members.remove(mine);
                mine.left = true;
                if (ring.members.isEmpty()) RINGS.remove(on);
            }
        }
        on = null;
        mine = null;
    }

    /** 0.1.11.428: another of the ring already swings at {@code enemy}, and one of the two blows would land while it cannot be hurt. */
    boolean mateLands(LivingEntity enemy, int impact) {
        Ring ring = RINGS.get(enemy);
        if (ring == null) return false;
        for (Member m : ring.members) {
            int in = m.w == self ? -1 : m.w.melee.landsIn(enemy);
            if (in >= 0 && Math.abs(impact - in) < enemy.invulnerableDuration / 2) return true;
        }
        return false;
    }

    /** Keeps the waiting place: its eighth of the circle round {@code enemy}, turning slowly, facing it. */
    void hold(LivingEntity enemy, ServerPlayer player) {
        if (mine == null) return;
        double angle = mine.sector * (Math.PI * 2 / SECTORS) + self.level().getGameTime() * ORBIT;
        // 0.1.11.432: round a boss they spread evenly, so that the next blow comes from another side
        Ring ring = WingmanImpact.unshaken(enemy) ? RINGS.get(enemy) : null;
        if (ring != null) angle = ring.members.indexOf(mine) * Math.PI * 2 / ring.members.size() + self.level().getGameTime() * ORBIT;
        double r = (enemy.getBbWidth() + self.getBbWidth()) / 2 + WAIT_GAP;
        double y = self.ground() ? enemy.getY() : enemy.getY() + enemy.getBbHeight() * 0.5 + 1.0;
        Vec3 at = WingmanRelay.aside(new Vec3(enemy.getX() + Math.cos(angle) * r, y, enemy.getZ() + Math.sin(angle) * r), enemy, player);
        if (self.position().distanceToSqr(at) > 0.6 * 0.6) self.helm.steer(at, WingmanHelm.COMBAT, player);
        else self.setDeltaMovement(self.getDeltaMovement().scale(0.6));
        self.gaze.faceSmooth(enemy.getEyePosition(), 20);
    }

    public static int cap(LivingEntity enemy) {
        return enemy.getBbWidth() >= BIG_WIDTH || enemy.getType().is(Tags.EntityTypes.BOSSES) ? BIG_STRIKERS : STRIKERS_ON_A_MOB;
    }

    /** A mob by the owner that goes for the owner, or a creeper there: no waiting. */
    static boolean urgent(LivingEntity enemy, ServerPlayer player) {
        return enemy.distanceToSqr(player) < URGENT * URGENT && (enemy instanceof Creeper || enemy instanceof Mob m && m.getTarget() == player);
    }

    private void strike(Member me, long now) {
        if (me.striking) return;
        me.striking = true;
        me.roundDone = false;
        me.since = now;
        me.closerAt = now;
        me.closest = Double.MAX_VALUE;
    }

    private Member join(Ring ring, LivingEntity enemy, long now) {
        if (on != enemy || mine == null || mine.left) {
            leave();
            Member m = new Member(self);
            m.waitingSince = now;
            m.sector = freeSector(ring, enemy);
            ring.members.add(m);
            RINGS.put(enemy, ring);
            on = enemy;
            mine = m;
        }
        return mine;
    }

    /** The free eighth nearest to this Wingman's bearing from the mob (the nearest one when all are taken). */
    private int freeSector(Ring ring, LivingEntity enemy) {
        double bearing = Math.atan2(self.getZ() - enemy.getZ(), self.getX() - enemy.getX());
        int want = Math.floorMod((int) Math.round(bearing / (Math.PI * 2 / SECTORS)), SECTORS);
        for (int step = 0; step < SECTORS; step++) {
            int s = Math.floorMod(want + (step % 2 == 0 ? step / 2 : -(step + 1) / 2), SECTORS);
            boolean used = false;
            for (Member m : ring.members) if (m.sector == s) { used = true; break; }
            if (!used) return s;
        }
        return want;
    }

    private static void prune(Ring ring, LivingEntity enemy, long now) {
        ring.members.removeIf(m -> m.left = m.w.isRemoved() || !m.w.isAlive() || m.w.currentTarget() != enemy || now - m.seen > GONE);
    }

    private static void sweep(long now) {
        for (Iterator<Map.Entry<LivingEntity, Ring>> it = RINGS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<LivingEntity, Ring> e = it.next();
            if (e.getKey().isRemoved() || !e.getKey().isAlive()) { it.remove(); continue; }
            prune(e.getValue(), e.getKey(), now);
            if (e.getValue().members.isEmpty()) it.remove();
        }
    }

    /** 0.1.11.431: the Wingmen round {@code enemy} now. */
    static List<WingmanEntity> ring(LivingEntity enemy) {
        Ring ring = RINGS.get(enemy);
        if (ring == null) return List.of();
        prune(ring, enemy, enemy.level().getGameTime());
        return ring.members.stream().map(m -> m.w).toList();
    }

    /** 0.1.11.425: for the tests: the ring's size and strikers on {@code enemy} (pruned of the Wingmen gone). */
    public static int[] count(LivingEntity enemy, long now) {
        Ring ring = RINGS.get(enemy);
        if (ring == null) return new int[] {0, 0};
        prune(ring, enemy, now);
        int s = 0;
        for (Member m : ring.members) if (m.striking) s++;
        return new int[] {ring.members.size(), s};
    }
}
