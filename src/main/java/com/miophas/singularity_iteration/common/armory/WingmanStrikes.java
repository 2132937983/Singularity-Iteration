// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.229 (Wingman motion, AN1 part 2): the Wingman's combat actions and their timing, shared by the server (when a blow
 * lands) and the client (which keyframe animation plays). The ticks come from {@code docs/art/an1/spec.json}: a strike
 * starts, the blow lands on its {@code impact} tick (the wind-up before it is what gives it weight), and the animation runs
 * on for its recovery.
 *
 * <p>The action kinds are synced in the low {@link #KIND_BITS} bits of a counter ({@code WingmanEntity.DATA_ACTION}); a new
 * value starts the animation again on every client, even for the same kind twice in a row.
 */
public final class WingmanStrikes {
    private WingmanStrikes() {}

    public static final int KIND_BITS = 5, KIND_MASK = (1 << KIND_BITS) - 1;

    /** One action: its id, keyframe animation (short name), impact and length in ticks, damage factor, finisher, knockback. */
    public enum Action {
        NONE(0, null, 0, 0, 0, false, 0),
        MELEE_1(1, WingmanMoves.MELEE_1, 1.0, false, 0),
        MELEE_2(2, WingmanMoves.MELEE_2, 1.0, false, 0),
        MELEE_3(3, WingmanMoves.MELEE_3, 1.25, true, 0.6),
        HEAVY(4, WingmanMoves.HEAVY, 1.0, true, 0.8),
        KICK(5, "kick", 5, 11, 0.5, true, 1.4),
        DASH(6, "dash_stab", 4, 10, 1.0, true, 0.5),
        SLAM_FALL(7, WingmanMoves.SLAM_FALL, 0, false, 0),
        SLAM_IMPACT(8, WingmanMoves.SLAM_IMPACT, 1.5, true, 1.0),
        SHOVE(9, "shove", 3, 8, 0.5, true, 1.6),
        INTERCEPT(10, "intercept", 2, 6, 0, false, 0),
        FLOURISH(11, "kill_flourish", 0, 24, 0, false, 0),
        /** 0.1.11.302: the climb before a dive slam ; the clients draw the warning ring on the target. */
        SLAM_RISE(12, WingmanMoves.SLAM_RISE, 0, false, 0),
        /** 0.1.11.318 (T3): low on flight time, it sags once and comes to (lowpower_slump then lowpower_wake), and a heavy blow staggers it. */
        LOW_POWER(13, "lowpower_slump", 0, 40, 0, false, 0),
        REELED(14, "stagger", 0, 18, 0, false, 0);

        public final int id, impact, length;
        @Nullable public final String animation;
        /** 0.1.11.428: the strike itself, which holds its times and poses; null for an action that plays a keyframe animation. */
        @Nullable public final WingmanMoves.Move move;
        public final double damage, knockback;
        public final boolean finisher;

        Action(int id, WingmanMoves.Move move, double damage, boolean finisher, double knockback) {
            this(id, null, move, Math.round(move.hit), (int) Math.ceil(move.end), damage, finisher, knockback);
        }

        Action(int id, @Nullable String animation, int impact, int length, double damage, boolean finisher, double knockback) {
            this(id, animation, null, impact, length, damage, finisher, knockback);
        }

        Action(int id, @Nullable String animation, @Nullable WingmanMoves.Move move, int impact, int length, double damage, boolean finisher, double knockback) {
            this.id = id;
            this.animation = animation;
            this.move = move;
            this.impact = impact;
            this.length = length;
            this.damage = damage;
            this.finisher = finisher;
            this.knockback = knockback;
        }

        private static final Action[] BY_ID = new Action[KIND_MASK + 1];
        static { for (Action a : values()) BY_ID[a.id] = a; }

        public static Action byId(int id) {
            Action a = id >= 0 && id < BY_ID.length ? BY_ID[id] : null;
            return a == null ? NONE : a;
        }
    }

    /** The combo step after {@code step} (0, 1, 2 → melee 1, 2, 3); a pause longer than {@link #COMBO_GAP} ticks starts over. */
    public static final int COMBO_GAP = 30;

    public static Action combo(int step) {
        return switch (Math.floorMod(step, 3)) {
            case 0 -> Action.MELEE_1;
            case 1 -> Action.MELEE_2;
            default -> Action.MELEE_3;
        };
    }

    /** The synced value after {@code value} for a new {@code action}: the counter goes up, the kind is replaced. */
    public static int next(int value, Action action) {
        return ((value >>> KIND_BITS) + 1 << KIND_BITS) | action.id;
    }

    public static Action kindOf(int value) { return Action.byId(value & KIND_MASK); }

    // ---- 0.1.11.302 (Wingman combat batch 1, the feel)

    /** The longest hit-stop, in ticks. */
    public static final int MAX_STOP = 6;

    /**
     * The hit-stop of a blow that landed, in ticks: the Wingman and its target hold still for a moment so the hit reads as a
     * hit. A strike of {@link WingmanMoves} says it itself (0.1.11.428); a critical dive and a kill add one each.
     */
    public static int hitStop(Action a, boolean crit, boolean kill) {
        int base = a.move != null ? a.move.stop : switch (a) {
            case KICK, SHOVE -> 2;
            case DASH -> 3;
            default -> 0;
        };
        if (base == 0) return 0;
        return Math.min(MAX_STOP, base + (crit ? 1 : 0) + (kill ? 1 : 0));
    }

    /** The tail of an arc of light fades over this much more of a sweep after its edge is across. */
    public static final float SWEEP_TAIL = 0.55F;

    /**
     * How far the arc of a dash stab is across ({@code since} ticks after it started): below 0 before it starts, 0..1 while the
     * edge crosses, up to 1 + {@link #SWEEP_TAIL} while the tail fades; NaN for every other strike (one of {@link WingmanMoves}
     * leaves light along the path of its blade, 0.1.11.428) and when it is over.
     */
    public static float sweep(Action a, float since) {
        if (a != Action.DASH) return Float.NaN;
        float k = (since - Math.max(0, a.impact - 2)) / 4;
        return k > 1 + SWEEP_TAIL ? Float.NaN : k;
    }

    // ---- 0.1.11.303 (Wingman combat batch 2)

    /** Ticks of stagger of a hostile near a slam (not the one it lands on). */
    public static final int SLAM_RING_STAGGER = 15;

    /**
     * Ticks a blow staggers its target (it cannot strike and hardly moves; not a boss): a heavy blow 20, a kick 15, the dive
     * slam 25; 0 for the rest.
     */
    public static int stagger(Action a) {
        return switch (a) {
            case HEAVY -> 20;
            case KICK -> 15;
            case SLAM_IMPACT -> 25;
            default -> 0;
        };
    }
}
