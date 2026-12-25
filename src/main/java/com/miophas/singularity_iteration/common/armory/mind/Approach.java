package com.miophas.singularity_iteration.common.armory.mind;

/**
 * How one Wingman goes at its enemy. The ways are the same for all; what they are worth depends on what it flies with, on its temper,
 * on the room there is and on what the enemy is doing, so different suits come to fight differently, and the same suit differently in
 * a tunnel and under the open sky.
 */
public final class Approach {
    public enum Way {
        /** Straight in, by the shortest way. */
        DIRECT,
        /** Round to the enemy's side or back. */
        FLANK,
        /** At full speed past it, a cut (or shots) on the way, out again and round for the next. */
        RUN,
        /** From above. */
        DIVE,
        /** Shooters: hold the best place. */
        STAND,
        /** Shooters: circle it, shooting. */
        CIRCLE
    }

    /** The moment, as far as the choice of a way needs it. */
    public record Moment(Kit kit, Trait trait, double dist, double sky, boolean tunnel, boolean foot, boolean enemyFlies, boolean boss, boolean big,
                         double lull, boolean preyIsMe, boolean urgent, double enemyHurt, double health, int mates, double charge) { }

    /** Ticks one round of a run takes. */
    private static final double ROUND = 34;

    private final Choice<Way> choice = new Choice<>(Way.class, 0.25);
    private int turnSide = 1;

    /** The way to go at it now. */
    public Way pick(Moment m, long now) {
        boolean close = m.kit.arm().close();
        double open = m.tunnel || m.foot ? 0 : Math.min(1, m.sky / 6);
        double fast = (m.kit.top() - 1) * m.trait.verve();
        choice.weigh();
        if (close) {
            double direct = 1 + 0.25 * m.trait.boldness() + (m.urgent ? 2 : 0) + (m.dist < 4 ? 0.4 : 0);
            // from behind it cannot answer; not when it looks at this Wingman anyway, and not when there is no time
            double flank = 0.75 * m.trait.guile() + 0.35 * Math.min(1, m.enemyHurt / 10) + 0.25 * Math.min(1, m.mates) - (m.preyIsMe ? 0.45 : 0) - (m.dist < 3 ? 0.4 : 0);
            // a run needs room, speed and power, and pays off against what hits hard: it is gone before the answer
            // (and it lands one blow a round, so a quick blade loses more by it than a heavy one)
            double run = open <= 0.6 || m.dist < 3.5 ? 0 : open * (0.35 + 0.9 * fast + 0.75 * Math.min(1, m.enemyHurt / 10) + (m.big ? 0.25 : 0) + 0.2 * m.trait.boldness())
                * (0.45 + 0.55 * Math.min(1, m.kit.pace() / ROUND)) * (m.charge > 0.2 ? 1 : 0.3);
            double dive = open < 0.9 || m.enemyFlies ? 0 : 0.75 + 0.2 * m.trait.boldness() + (m.kit.core() == Kit.Core.GRAVITY ? 0.45 : 0);
            choice.offer(Way.DIRECT, direct).offer(Way.FLANK, m.urgent ? 0 : flank).offer(Way.RUN, m.urgent ? 0 : run).offer(Way.DIVE, m.urgent ? 0 : dive);
        } else {
            double stand = 1.15 + 0.2 * m.trait.patience() + (m.foot ? 1 : 0);
            double circle = open * (0.7 + 0.35 * m.trait.verve() + (m.preyIsMe ? 0.45 : 0) + (m.boss ? 0.5 : 0) + 0.3 * Math.min(1, m.enemyHurt / 10));
            double run = m.kit.splash() > 0 || m.dist < 6 ? 0 : open * (0.25 + 1.2 * fast + (m.boss ? 0.2 : 0));
            choice.offer(Way.STAND, stand).offer(Way.CIRCLE, circle).offer(Way.RUN, run);
        }
        Way was = choice.now(), way = choice.settle(now, (int) (36 * m.trait.patience()));
        if (way != was) turnSide = -turnSide;
        return way == null ? close ? Way.DIRECT : Way.STAND : way;
    }

    public Way way() { return choice.now(); }
    /** The side it goes round to, 1 or -1. */
    public int side() { return turnSide; }
    public void side(int s) { turnSide = s < 0 ? -1 : 1; }

    /** The round is over: this way rests a moment, so the next is often another. */
    public void done(long now) { choice.done(now, 50); }
    public void failed(long now) { choice.failed(now, 60); }
    public void reset() { choice.reset(); }

    /**
     * Where a run turns back in: from {@code pos}, past the enemy at {@code enemy}, flying {@code dir} (unit); far enough to come
     * round at {@code speed} with the side force {@code side}, a little up and to the side {@code turn}.
     */
    public static V3 out(V3 enemy, V3 dir, double speed, double side, int turn, double sky) {
        double circle = speed * speed / Math.max(0.02, side);
        double far = Math.max(7, Math.min(16, circle * 1.1 + 3));
        V3 flat = dir.flat().unitOr(new V3(1, 0, 0));
        V3 aside = new V3(-flat.z(), 0, flat.x()).mul(turn);
        return enemy.mad(flat, far).mad(aside, far * 0.35).add(0, Math.max(0, Math.min(far * 0.3, sky - 1)), 0);
    }
}
