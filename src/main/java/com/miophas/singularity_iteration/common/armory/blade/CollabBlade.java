// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory.blade;

import com.miophas.singularity_iteration.common.registry.mio_icif_data_components;
import java.util.function.Function;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.233 (SlashBlade collab B1): the three collab blades and the numbers of their resources. The blades are SlashBlade
 * named blades ({@code data/siteration/slashblade/named_blades/}), so in the game each one is a {@code slashblade:slashblade}
 * stack; which blade a stack is comes from its {@link BladeCore} once the blade has been seen, or else from
 * {@link #resolver} (SlashBlade's translation key, set by {@code common.compat.slashblade} when SlashBlade is installed).
 * Nothing here names a SlashBlade class.
 *
 * <p>0.1.11.238 (R0): EU is the only resource, and each blade has one passive that follows from how it works:
 * <ul>
 *   <li>Nano: an edge a few molecules wide, so the pressure is enormous. Cuts ignore armour and hit harder.</li>
 *   <li>Quantum: the cut takes another path as well. Every hit is followed by a phantom cut.</li>
 *   <li>Singularity: tidal force. A hit tears the target, and the enemies around it, which it pulls in.</li>
 * </ul>
 */
public enum CollabBlade {
    NANO("nano_blade", 200_000, 4_000, 50),
    QUANTUM("quantum_blade", 400_000, 12_000, 100),
    SINGULARITY("singularity_blade", 2_000_000, 40_000, 400);

    /** Name of the named blade (siteration:<name>) and the last part of its translation key. */
    public final String id;
    /** EU the blade holds. */
    public final long euMax;
    /** EU of one slash art. */
    public final long saEu;
    /** EU of one use of the passive. */
    public final long hitEu;

    CollabBlade(String id, long euMax, long saEu, long hitEu) {
        this.id = id;
        this.euMax = euMax;
        this.saEu = saEu;
        this.hitEu = hitEu;
    }

    /** Nano: damage of a powered cut, times this (and it ignores armour). */
    public static final float NANO_DAMAGE = 1.25F;
    /** The nano cut (R2): length, half width and damage (times the blade's attack) of the normal, just and super cuts. */
    public static final double[] NANO_CUT_LENGTH = {16, 18, 24}, NANO_CUT_HALF_WIDTH = {2.5, 2.8, 3.5};
    public static final float[] NANO_CUT_DAMAGE = {7, 8.5F, 11.5F};
    /** It marks at most this many; its ticks from the start of the motion: the cut, and the click of the sheath. */
    public static final int NANO_CUT_MAX = 24, NANO_CUT_TICK = 5, NANO_CLICK_TICK = 24;
    /** Quantum: the phantom cut deals this share of the damage the hit dealt, this many ticks later. */
    public static final float ECHO_SHARE = 0.5F;
    public static final int ECHO_DELAY = 8;
    /** Singularity: enemies this near the target (at most this many) are pulled in and take this share of the damage; so does
     *  the target, these ticks later. */
    public static final int TIDE_DELAY = 2;
    public static final float TIDE_SHARE = 0.5F;
    public static final double TIDE_RANGE = 4;
    public static final int TIDE_MAX = 8;
    /** The nine paths (R3): reach and damage of each cut (times the blade's attack) of the normal, just and super arts. */
    public static final double[] PATHS_RANGE = {14, 16, 20};
    public static final float[] PATHS_DAMAGE = {0.9F, 1.1F, 1.5F};
    /** Its ticks from the start of the motion: the paths open, all cuts are made, the sheath clicks. */
    public static final int PATHS_OPEN_TICK = 2, PATHS_CUT_TICK = 10, PATHS_SHEATHE_TICK = 19, PATHS_CLICK_TICK = 25;
    /** The event horizon (R4): reach of its pull, reach and damage (times the attack) of its burst; normal, just, super. */
    public static final double[] HORIZON_PULL = {8, 9, 11}, HORIZON_BURST = {5, 5.5, 7};
    public static final float[] HORIZON_DAMAGE = {8, 9.5F, 13};
    /** How far ahead it opens, and how many it draws in at most. */
    public static final double HORIZON_DISTANCE = 6;
    public static final int HORIZON_MAX = 24;
    /** Its ticks from the start of the motion: the cut, the slit closed to a point, the blade sheathed (the click: it begins
     *  to evaporate), gone dark, and the burst. */
    public static final int HORIZON_CUT_TICK = 5, HORIZON_POINT_TICK = 11, HORIZON_CLICK_TICK = 26, HORIZON_DARK_TICK = 36, HORIZON_BURST_TICK = 39;
    /** 0.1.11.248: the singularity blade's summoned swords; a blade stores the colour it was made with, until then magenta. */
    public static final int SWORDS = 0xFF5A24, OLD_SWORDS = 0xFF2BD6;
    /** The HUD shows the EU below this share. */
    public static final float LOW = 0.25F;
    /** The worn suit charges a carried blade every this many ticks; a full charge takes this many steps (50 seconds). */
    public static final int CHARGE_INTERVAL = 20, CHARGE_STEPS = 50;
    /** The suit keeps this share of its capacity. */
    public static final double SUIT_RESERVE = 0.2;

    /** Ticks the motion of the blade's slash art takes: a Wingman waits for its end. */
    public int artTicks() { return this == SINGULARITY ? 52 : 42; }

    public String translationKey() { return "item.siteration." + id; }

    /** Folder of the blade's model, texture and charge glow under {@code assets/siteration/model/slashblade/}. */
    public String folder() { return id.substring(0, id.length() - "_blade".length()); }

    @Nullable
    public static CollabBlade byId(String id) {
        for (CollabBlade b : values()) if (b.id.equals(id)) return b;
        return null;
    }

    @Nullable
    public static CollabBlade byTranslationKey(@Nullable String key) {
        if (key == null) return null;
        for (CollabBlade b : values()) if (b.translationKey().equals(key)) return b;
        return null;
    }

    /** Which collab blade a stack is when it has no {@link BladeCore} yet; set when SlashBlade is installed. */
    public static volatile Function<ItemStack, CollabBlade> resolver = stack -> null;

    /** The collab blade of a stack, or null. */
    @Nullable
    public static CollabBlade of(ItemStack stack) {
        if (stack.isEmpty()) return null;
        BladeCore core = stack.get(mio_icif_data_components.BLADE_CORE.get());
        if (core != null) {
            CollabBlade kind = byId(core.kind());
            if (kind != null) return kind;
        }
        return resolver.apply(stack);
    }

    /** The resources of a collab blade stack (a fresh, empty core when it has none yet), or null for any other stack. */
    @Nullable
    public static BladeCore core(ItemStack stack) {
        CollabBlade kind = of(stack);
        if (kind == null) return null;
        BladeCore core = stack.get(mio_icif_data_components.BLADE_CORE.get());
        return core != null && kind.id.equals(core.kind()) ? core : BladeCore.fresh(kind);
    }

    public static void set(ItemStack stack, BladeCore core) {
        stack.set(mio_icif_data_components.BLADE_CORE.get(), core);
    }
}
