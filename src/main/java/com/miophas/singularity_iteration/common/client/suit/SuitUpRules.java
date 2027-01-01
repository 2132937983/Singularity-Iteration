// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

/**
 * 0.1.11.289: the timeline of the first-person suit-up ({@link SuitUpHud}), in client ticks from the moment the suit
 * is complete or the helmet locks. No client classes, so tests can read it.
 *
 * <p>Full version (no hit in the last {@link #COMBAT_TICKS} ticks): the helmet lids close ({@link #LID} to
 * {@link #SHUT}), stay shut, open at {@link #BOOT} with the visor boot; the self-check list opens at {@link #LIST}, ticks
 * the pieces every {@link #PIECE_STEP} ticks, then energy, shield, and the modules one by one from {@link #MODULES}
 * (each module's HUD lights when its line does); the set title at {@link #done}. Short version (in combat): no lids, no
 * list; the visor boots at once and every module comes online at {@link #SHORT_MODULES}.
 */
public final class SuitUpRules {
    private SuitUpRules() {}

    /** A hit this recent (ticks) makes the short version. */
    public static final int COMBAT_TICKS = 60;
    public static final int LID = 0, SHUT = 4, BOOT = 7, LIST = 11, PIECE_STEP = 2, ENERGY = 19, SHIELD = 24, MODULES = 40;
    /** Ticks the lids take to open. */
    public static final int OPEN = 4;
    /** Ticks all the module lines share at most (2 s), and the longest gap between two of them. */
    public static final int MODULE_SPAN = 40, MODULE_GAP = 6;
    /** The list fades from {@code done + FADE_FROM} to {@code done + FADE_TO}; the sequence ends at {@code done + TAIL}. */
    public static final int FADE_FROM = 18, FADE_TO = 32, TAIL = 52;
    /** Short version: the modules and the small title, and its end. */
    public static final int SHORT_MODULES = 8, SHORT_END = 60;
    /** Ticks between the impacts of pieces that go on in the same tick. */
    public static final int IMPACT_STAGGER = 3;
    /** Ticks an edge impact and its camera dip last. */
    public static final int IMPACT_TICKS = 8;

    /** Gap between two module lines for {@code n} modules. */
    public static float moduleGap(int n) {
        return n <= 1 ? 0 : Math.min(MODULE_GAP, MODULE_SPAN / (float) n);
    }

    /** Tick module {@code i} of {@code n} comes online. */
    public static float moduleAt(boolean full, int i, int n) {
        return full ? MODULES + i * moduleGap(n) : SHORT_MODULES;
    }

    /** Tick the set title shows (the last module line, or the shield line without modules). */
    public static float done(boolean full, int n) {
        if (!full) return SHORT_MODULES;
        return n == 0 ? SHIELD + 8 : moduleAt(true, n - 1, n) + 4;
    }

    /** Tick the sequence ends. */
    public static float end(boolean full, int n) {
        return full ? done(true, n) + TAIL : SHORT_END;
    }

    /** Camera dip (degrees, down) and roll of a piece impact: feet, legs, chest, head. */
    public static final float[] DIP = {0.6F, 0.8F, 1.6F, 0.9F}, ROLL = {0.25F, -0.3F, 0.4F, -0.2F};
    /** FOV punch (degrees, narrower) of the chest impact. */
    public static final float CHEST_FOV = 1.5F;

    /** Strength 0..1 of an impact {@code age} ticks old: a sharp hit that settles. */
    public static float impact(float age) {
        if (age < 0 || age >= IMPACT_TICKS) return 0F;
        return (float) Math.exp(-age / 2.2);
    }
}
