// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.item.tools;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * 0.1.11.326 (gun audit G-10 and G-13, the demo choices "each rifle its own rhythm" and "a short spool on a click"): how a
 * player's trigger fires a gun. Holding the use key calls {@code use} every 4 ticks, so before every gun fired at most 5
 * times a second and the three rifles felt the same; and the heavy guns fired on the click with nothing before it.
 *
 * <ul>
 *   <li>{@link Kind#REPEAT}: one bolt a call (as before).</li>
 *   <li>{@link Kind#AUTO}: a bolt now and one {@code gap} ticks later each call: held, a steady stream of 10 a second.</li>
 *   <li>{@link Kind#BURST}: {@code rounds} bolts {@code gap} ticks apart a press.</li>
 *   <li>{@link Kind#SEMI}: one heavy bolt a press (held, one at each cooldown).</li>
 *   <li>{@link Kind#SPOOL}: the gun spools for {@link #SPOOL_TICKS}, then fires by itself.</li>
 * </ul>
 *
 * <p>The later rounds wait in a queue per player and side, fired from the gun's {@code inventoryTick} while the player
 * still holds it: on the server the bolt, on the shooter's client the flash, the kick and the sound at the same tick.
 *
 * @param share    share of the gun's damage and EU each bolt carries (the bolts of a fast trigger are smaller, so that the
 *                 damage a second and the EU per damage of the number table stay)
 * @param cooldown ticks from a press to the next one
 * @param ignoreHurtTime a bolt lands although the target was hit within its hurt time (the small bolts of a fast trigger)
 */
public record GunTrigger(Kind kind, int rounds, int gap, int cooldown, float share, boolean ignoreHurtTime) {
    public enum Kind { REPEAT, AUTO, BURST, SEMI, SPOOL }

    /** Ticks a spooling gun takes from the click to the shot (0.2 s). */
    public static final int SPOOL_TICKS = 4;

    public static GunTrigger repeat(int cooldown) { return new GunTrigger(Kind.REPEAT, 1, 0, cooldown, 1F, false); }

    /** Bolts a second while the use key is held (the key calls {@code use} every 4 ticks), for the number table. */
    public float boltsPerSecond() {
        int period = Math.max(cooldown, 4);   // a held key calls again at the first multiple of 4 ticks past the cooldown
        period = (period + 3) / 4 * 4;
        int perPress = kind == Kind.AUTO ? 2 : kind == Kind.BURST ? rounds : 1;
        return perPress * 20F / period;
    }

    /** Ticks after the press at which round {@code i} (from 0) fires. */
    public int roundAt(int i) {
        return switch (kind) {
            case SPOOL -> SPOOL_TICKS;
            case AUTO, BURST -> i * gap;
            default -> 0;
        };
    }

    /** Rounds a press fires. */
    public int roundsPerPress() { return kind == Kind.AUTO ? 2 : kind == Kind.BURST ? rounds : 1; }

    // ---- the queue of later rounds

    /** A round still to come, tied to the hand and inventory slot that started the trigger. */
    record Pending(InteractionHand hand, ItemStack gun, int selectedSlot, long at, int left, int gap, boolean spooled) { }

    private static final Map<Player, Pending> SERVER = Collections.synchronizedMap(new WeakHashMap<>()),
        CLIENT = Collections.synchronizedMap(new WeakHashMap<>());

    private static Map<Player, Pending> queue(Level level) { return level.isClientSide() ? CLIENT : SERVER; }

    static void schedule(Player player, InteractionHand hand, ItemStack gun, long at, int left, int gap, boolean spooled) {
        if (left <= 0) { queue(player.level()).remove(player); return; }
        queue(player.level()).put(player, new Pending(hand, gun, player.getInventory().getSelectedSlot(), at, left, gap, spooled));
    }

    /**
     * From the gun's inventory tick: the round due now, or null. A round is dropped when the gun left the hand it was fired
     * from.
     */
    static Pending due(Player player, ItemStack stack) {
        Level level = player.level();
        Map<Player, Pending> q = queue(level);
        Pending p = q.get(player);
        if (p == null || !stack.is(p.gun.getItem())) return null;

        ItemStack held = player.getItemInHand(p.hand);
        boolean switchedSlot = p.hand == InteractionHand.MAIN_HAND && player.getInventory().getSelectedSlot() != p.selectedSlot;
        // Inventory synchronization on the client can replace the stack in place after a shot spends EU.
        boolean switchedGun = level.isClientSide() ? !held.is(p.gun.getItem()) : held != p.gun;
        if (switchedSlot || switchedGun) {
            q.remove(player);
            return null;
        }
        if (stack != held || level.getGameTime() < p.at) return null;
        if (p.left <= 1) q.remove(player);
        else q.put(player, new Pending(p.hand, p.gun, p.selectedSlot, p.at + p.gap, p.left - 1, p.gap, p.spooled));
        return p;
    }

    /** Drops the rounds still to come of {@code player} (no energy left). */
    static void cancel(Player player) { queue(player.level()).remove(player); }
}
