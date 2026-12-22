// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.core.runtime.state.ServerState;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.431: the Wingmen on one strong mob hand it on. The first blow sends it up ({@link WingmanStrikes.Action#UPPER});
 * with a third Wingman free, one catches it in the air with a thrust; the next drives it into the ground. A mob the
 * owner has just struck is worth one with less health left.
 *
 * <p>Nobody orders it. The one who strikes looks whether somebody can take the pass (free, near enough; one on foot leaps, room above the
 * mob, a mob that lives through it and can be thrown); if not, it fights its combo as ever. The next is named only as the last blow
 * lands, with the tick to strike on; it flies to where the mob will be. A blow that misses ends the relay. While one runs, the
 * others keep their waiting places ({@link WingmanAttackSlots}).
 *
 * <p>Before the first blow of a fight the squad stops for {@link #HUSH} ticks, then goes in together.
 */
final class WingmanRelay {
    private WingmanRelay() {}

    /** Ticks from one blow to the next (a mob cannot be hurt for ten after one); blocks from the mob the next may be. */
    static final int BEAT = 12;
    /** A mob that stands more than this many blows is worth a relay (two, when the owner began it); the last blow of one hits this much harder. */
    static final double STRONG = 4, LAST = 1.5;
    static final double REACH = 9, LOW = 1.5;
    /** Velocity up of a launch is {@link WingmanThrow#force}'s; of a catch, and down of the last blow. */
    static final double KEEPS_UP = 0.42, DRIVES_DOWN = 1.25;

    /** Who strikes next, with what, and on which tick; {@code last}: it ends the relay. */
    record Pass(WingmanEntity by, WingmanStrikes.Action action, long at, boolean last) { }

    private static final Map<LivingEntity, Pass> PASSES = ServerState.map();

    /** The pass on {@code enemy}, or null; one nobody took in time is gone. */
    @Nullable
    private static Pass pass(LivingEntity enemy) {
        Pass p = PASSES.get(enemy);
        if (p == null || p.at + 2 >= enemy.level().getGameTime() && p.by.isAlive() && p.by.currentTarget() == enemy && enemy.isAlive()) return p;
        PASSES.remove(enemy);
        return null;
    }

    /** The pass {@code w} has to take on {@code enemy}, or null. */
    @Nullable
    static Pass mine(WingmanEntity w, LivingEntity enemy) {
        Pass p = pass(enemy);
        return p != null && p.by == w ? p : null;
    }

    /** A relay runs on {@code enemy}: whoever has no pass keeps off. */
    static boolean running(LivingEntity enemy) { return pass(enemy) != null; }

    /** {@code w} may send {@code enemy} up now: it lives through it, flies, and somebody is there to go on. */
    static boolean opens(WingmanEntity w, LivingEntity enemy) {
        return !running(enemy) && !WingmanThrow.flying(enemy) && WingmanThrow.ready(enemy) && WingmanThrow.lightness(enemy) > 0.8
            && enemy.getHealth() > (WingmanImpact.combo(w.ownerPlayer(), enemy) ? 2 : STRONG) * w.getAttributeValue(Attributes.ATTACK_DAMAGE)
            && WingmanSpace.floorGap(enemy.level(), enemy.position()) < LOW   // a cut lifts it a little off its feet
            && WingmanSpace.headroom(enemy.level(), enemy) >= WingmanSpace.HEADROOM_MAX && receiver(w, null, enemy) != null;
    }

    /** The nearest of the ring that can take a pass, other than these two. */
    @Nullable
    private static WingmanEntity receiver(WingmanEntity from, @Nullable WingmanEntity other, LivingEntity enemy) {
        WingmanEntity best = null;
        for (WingmanEntity w : WingmanAttackSlots.ring(enemy))
            if (w != from && w != other && w.isAlive() && w.currentTarget() == enemy && w.melee.free() && w.combat.weaponKind() == WingmanCombat.WeaponKind.MELEE
                && w.distanceToSqr(enemy) < REACH * REACH && (best == null || w.distanceToSqr(enemy) < best.distanceToSqr(enemy))) best = w;
        return best;
    }

    /** A blow of {@code w} landed. True when it was one of a relay and has moved the mob. */
    static boolean blow(WingmanEntity w, LivingEntity enemy, WingmanStrikes.Action a, int stop) {
        Pass p = mine(w, enemy);
        if (p == null) {
            if (a != WingmanStrikes.Action.UPPER || !WingmanThrow.ready(enemy) || !WingmanThrow.strike(w, enemy, a, w.position(), stop)) return false;
            if (enemy.isAlive()) next(w, enemy);
            return true;
        }
        PASSES.remove(enemy);
        if (!WingmanThrow.throwable(enemy)) return false;
        Vec3 away = enemy.position().subtract(w.position()).multiply(1, 0, 1).normalize();
        if (p.last) WingmanThrow.launch(w, enemy, away.scale(0.12).add(0, -DRIVES_DOWN, 0), stop, 0);
        else if (!enemy.isAlive()) return false;
        else {
            WingmanThrow.launch(w, enemy, away.scale(0.1).add(0, KEEPS_UP, 0), stop, 0);
            next(w, enemy);
        }
        return true;
    }

    /** Names who goes on after {@code from}: a catch from the launch when one more is free for the end, else the end. */
    private static void next(WingmanEntity from, LivingEntity enemy) {
        long now = enemy.level().getGameTime();
        PASSES.values().removeIf(p -> now > p.at + 40);
        WingmanEntity to = receiver(from, null, enemy);
        if (to == null) return;
        boolean last = from.action() != WingmanStrikes.Action.UPPER || receiver(from, to, enemy) == null;
        to.melee.takePass();
        PASSES.put(enemy, new Pass(to, last ? WingmanStrikes.Action.MELEE_3 : WingmanStrikes.Action.DASH, now + BEAT, last));
    }

    /** The one who had the pass struck air. */
    static void missed(WingmanEntity w, LivingEntity enemy) { if (mine(w, enemy) != null) PASSES.remove(enemy); }

    // ---- the owner's view

    /** Half the angle round the line from a mob to the owner that stays free, and the distances of the owner at which it does. */
    private static final double SIGHT = 0.6, NEAR = 3, FAR = 14;

    /** {@code at}, a place by {@code enemy}, moved round it out of the owner's line of sight. */
    static Vec3 aside(Vec3 at, LivingEntity enemy, ServerPlayer owner) {
        Vec3 to = owner.position().subtract(enemy.position()), from = at.subtract(enemy.position());
        double d = to.horizontalDistance(), r = from.horizontalDistance();
        if (d < NEAR || d > FAR || r < 0.1) return at;
        double line = Math.atan2(to.z, to.x), off = Math.IEEEremainder(Math.atan2(from.z, from.x) - line, Math.PI * 2);
        if (Math.abs(off) >= SIGHT) return at;
        double turned = line + (off < 0 ? -SIGHT : SIGHT);
        return new Vec3(enemy.getX() + Math.cos(turned) * r, at.y, enemy.getZ() + Math.sin(turned) * r);
    }

    // ---- the moment before

    /** Ticks the squad stops before the first blow; ticks without a fight after which the next one is a new one; blocks from the mob. */
    static final int HUSH = 10, NEW_FIGHT = 200;
    static final double HUSH_FROM = 8;

    private static final class Fight {
        long last = Long.MIN_VALUE / 2, until;
        boolean opened;
    }

    private static final Map<UUID, Fight> FIGHTS = ServerState.byPlayer();

    /** {@code w} holds still now. Alone, or with a mob at the owner's throat, nobody waits. */
    static boolean hush(WingmanEntity w, LivingEntity enemy, ServerPlayer owner) {
        long now = w.level().getGameTime();
        Fight f = FIGHTS.computeIfAbsent(owner.getUUID(), u -> new Fight());
        if (now - f.last > NEW_FIGHT) f.opened = false;
        f.last = now;
        boolean near = w.distanceToSqr(enemy) < HUSH_FROM * HUSH_FROM;
        if (!f.opened && (near || WingmanAttackSlots.urgent(enemy, owner))) {
            f.opened = true;
            f.until = WingmanAttackSlots.urgent(enemy, owner) || WingmanService.of(owner).size() < 2 ? 0 : now + HUSH;
        }
        if (now < f.until && (WingmanAttackSlots.urgent(enemy, owner) || w.hurtTime > 0)) f.until = 0;
        return now < f.until && near;
    }
}
