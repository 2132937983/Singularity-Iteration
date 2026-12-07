// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.item.tools;

import java.util.Locale;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * 0.1.11.354 (bow modes, the demo's recommendation): the six work modes of the Nano Bow, picked on the bow page of the command
 * wheel and kept on the bow. Each has its colour, the ticks to a full draw and the EU of one arrow.
 *
 * <ul>
 *   <li>{@link #NORMAL}: as before: full at 5 ticks, overcharged 20 ticks later (×1.6, pierces 2).</li>
 *   <li>{@link #RAPID}: held, it fires by itself, 4 a second rising to 10; each arrow 0.3 times as strong.</li>
 *   <li>{@link #CHAIN}: a full draw; the struck mob is marked, the mark jumps to up to 3 enemies near it, and all marks burst.</li>
 *   <li>{@link #SNIPER}: 1.5 s to a full draw, 2.5 times the damage, 1.6 times the speed, pierces 5.</li>
 *   <li>{@link #FRAME}: three steps of the draw load 3, 6 or 9 arrows into a frame of hard light; they leave one a tick.</li>
 *   <li>{@link #EXPLOSIVE}: a full draw; the arrow blows up where it strikes (no blocks broken, not the shooter).</li>
 * </ul>
 */
public enum NanoBowMode {
    NORMAL(0x4FF3FF, mio_icif_nano_bow.FULL_TICKS, mio_icif_nano_bow.ENERGY_PER_SHOT, 1.0D),
    RAPID(0xC8FBFF, 0, 250, 0.3D),
    CHAIN(0x8A7DFF, mio_icif_nano_bow.FULL_TICKS, 1800, 0.8D),
    SNIPER(0xEEF6FF, 30, 3000, 2.5D / 1.6D),
    FRAME(0x5CFF9D, 15, 250, 0.3D),
    EXPLOSIVE(0xFF3B3B, 10, 2500, 0.5D);

    /** Stack data key of the mode. */
    public static final String TAG = "mio_icif_bow_mode";
    /** Persistent-data key of an arrow's mode (its ordinal). */
    public static final String ARROW_TAG = "mio_icif_nano_mode";

    /** Sniper arrows fly this many times as fast as a full shot; and pierce this many mobs. */
    public static final float SNIPER_SPEED = 1.6F;
    public static final byte SNIPER_PIERCE = 5;
    /** Chain: enemies the mark jumps to, how far from the last one (blocks), ticks a jump takes, ticks to the burst. */
    public static final int CHAIN_JUMPS = 3, CHAIN_JUMP_TICKS = 3, CHAIN_BURST_DELAY = 9;
    public static final double CHAIN_RANGE = 7.0D;
    /** Chain: damage of the burst on each marked mob. */
    public static final float CHAIN_BURST = 10F;
    /** Explosive: radius (blocks), damage at the centre (at the edge 40 % of it), ticks between the pull and the blast. */
    public static final double BLAST_RADIUS = 3.5D;
    public static final float BLAST_DAMAGE = 20F;
    public static final int BLAST_DELAY = 4;
    /** Rapid and frame: an arrow taken from the quiver every this many shots (one a volley of the frame). */
    public static final int RAPID_ARROW_EVERY = 10;

    public final int color;
    /** Ticks to the full draw (0: rapid fire does not draw). */
    public final int fullTicks;
    /** EU of one arrow (rapid and frame: each arrow; the others: the shot). */
    public final int eu;
    /** Base damage of the arrow, times {@link mio_icif_nano_bow#ARROW_BASE_DAMAGE}; the speed multiplies it. */
    public final double damage;

    NanoBowMode(int color, int fullTicks, int eu, double damage) {
        this.color = color;
        this.fullTicks = fullTicks;
        this.eu = eu;
        this.damage = damage;
    }

    public String id() { return name().toLowerCase(Locale.ROOT); }

    /** Lang key of the mode's name. */
    public String key() { return "siteration.nano_bow.mode." + id(); }

    /** Released before the full draw, these modes do not shoot. */
    public boolean needsFull() { return this == CHAIN || this == SNIPER || this == EXPLOSIVE; }

    /** Arrows of hard light paid by EU (rapid and frame), not taken from the quiver one by one. */
    public boolean lightVolley() { return this == RAPID || this == FRAME; }

    public static NanoBowMode byId(int i) {
        NanoBowMode[] all = values();
        return i >= 0 && i < all.length ? all[i] : NORMAL;
    }

    public static NanoBowMode of(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? NORMAL : byId(data.copyTag().getByteOr(TAG, (byte) 0));
    }

    public static void set(ItemStack stack, NanoBowMode mode) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putByte(TAG, (byte) mode.ordinal()));
    }

    /** Draw step 0..3 after {@code ticks} (a third of the full draw each). */
    public int step(int ticks) {
        if (fullTicks <= 0) return 0;
        return Math.min(3, ticks * 3 / fullTicks);
    }

    /** Frame: the arrows loaded after {@code ticks} of draw (3 a step). */
    public static int frameArrows(int ticks) {
        return FRAME.step(ticks) * 3;
    }

    /** Rapid: true when an arrow leaves at {@code ticks} held (it spins up: 4, 8, 11, then every other tick, 10 a second). */
    public static boolean rapidFiresAt(int ticks) {
        return ticks == 4 || ticks == 8 || ticks == 11 || ticks >= 13 && (ticks - 13) % 2 == 0;
    }

    /** Rapid: how many arrows have left by {@code ticks} held. */
    public static int rapidShots(int ticks) {
        if (ticks < 4) return 0;
        if (ticks < 8) return 1;
        if (ticks < 11) return 2;
        if (ticks < 13) return 3;
        return 4 + (ticks - 13) / 2;
    }

    /** Rapid: the rate shown on the HUD, arrows a second, after {@code ticks} held. */
    public static int rapidRate(int ticks) {
        return ticks < 4 ? 0 : ticks < 8 ? 4 : ticks < 11 ? 5 : ticks < 13 ? 7 : 10;
    }
}
