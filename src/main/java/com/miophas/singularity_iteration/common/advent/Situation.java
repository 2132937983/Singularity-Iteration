// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.advent;

/**
 * 0.1.11.463: what goes on round the wearer when a suit is called.
 *
 * <p>0.1.11.469 (KINESIS): a fall is three questions, and no answer stands in for another one. Will the landing hurt ({@link #endangered})?
 * How long is it until then ({@link #landing})? How does the wearer move, so which way can the parts come ({@link #falling},
 * {@link #flying})? Before, one height answered all three, and for the last seven blocks of a fall a suit took its time again.
 *
 * @param speed    how fast the wearer moves, in blocks a tick
 * @param fall     how fast the wearer goes down (negative: up)
 * @param height   blocks of air below the feet
 * @param airborne not on the ground, not in water, not riding
 * @param space    free blocks round the body (the way out to the nearest wall, 4 is open country)
 * @param water    under water
 * @param calm     ticks since the last fight (a hit taken or given)
 * @param health   0..1
 * @param distance blocks to the suit (endless in another world)
 * @param since    ticks since this player last called a suit
 * @param blow     how much of a landing gets through by the rules of the game: 1 hard ground, 0 nobody is hurt (water, Slow Falling, a flight under control)
 * @param alarmed  this same fall was an emergency already when the last piece was called
 */
public record Situation(float speed, float fall, float height, boolean airborne, float space, boolean water, int calm, float health, double distance, int since,
                        float blow, boolean alarmed) {
    public static final Situation QUIET = new Situation(0, 0, 0, false, 4, false, 10000, 1, 10, 100000);

    /** Hard ground below, and the first call of this fall. */
    public Situation(float speed, float fall, float height, boolean airborne, float space, boolean water, int calm, float health, double distance, int since) {
        this(speed, fall, height, airborne, space, water, calm, health, distance, since, 1, false);
    }

    /** The game: what a tick adds to a fall, what the air leaves of it, and the speed that nobody falls faster than. */
    private static final double PULL = 0.08, DRAG = 0.98, MOST = PULL * DRAG / (1 - DRAG);
    /** A jump on the level, and a step down, end below this speed. */
    private static final float STEP = 0.45F;
    /** Blocks of a fall that cost nothing; each one more is half a heart. */
    private static final double FREE = 3;
    /** Half hearts that make a landing a danger, and what is still one when this fall was one before: a number near the edge does not change it back and forth. */
    private static final double HURTS = 5, STILL_HURTS = 2;
    /** Drops come in whole blocks and sixteenths: every limit lies this much beside them, so that the last digit of a number never decides. */
    private static final double EDGE = 0.03;
    /** Half hearts of a whole wearer. */
    private static final float WHOLE = 20;

    /** The blocks that somebody fell who started from rest and goes down by {@code speed} a tick now. */
    static double fallen(double speed) {
        if (speed <= 0) return 0;
        double v = Math.min(speed, MOST - 1e-3), ticks = Math.log(1 - v / MOST) / Math.log(DRAG);
        return MOST * ticks - v / (1 - DRAG) + v;
    }

    /**
     * The blocks this fall will have been worth when it ends. What the height loses in a tick the speed has gained, so it is the same
     * number from the edge down to the last block.
     */
    public double drop() { return fallen(fall) + Math.max(0, height); }

    /** Half hearts that the landing will cost, before any armour. */
    public double harm() { return Math.max(0, drop() - FREE) * blow; }

    /** The landing will hurt badly, or kill. It is as true just above the ground as high up. */
    public boolean endangered() {
        if (!airborne || fall <= STEP) return false;
        double harm = harm();
        return harm > (alarmed ? STILL_HURTS : HURTS) - EDGE || harm > EDGE && harm > health * WHOLE - EDGE;
    }

    /** Ticks until the wearer hits the ground, or a large number. */
    public int landing() {
        if (!airborne || fall < 0.3F) return 1000;
        double v = fall, gone = 0;
        for (int t = 1; t < 400; t++) {
            v = (v + PULL) * DRAG;
            gone += v;
            if (gone >= height) return t;
        }
        return 1000;
    }

    /** The wearer goes down more than along: the parts meet such a one from above and below. It says nothing about the landing. */
    public boolean falling() { return airborne && fall > STEP && (endangered() || fall > 0.7F * speed); }

    public boolean flying() { return airborne && !falling() && speed > 0.55F; }

    /** How fast the wearer moves over the ground. */
    public float along() { return (float) Math.sqrt(Math.max(0, speed * speed - fall * fall)); }

    /** The wearer is still in the air when the first piece of a suit in this tempo can be there: there is a way from behind, and one from below. */
    public boolean aloft(Tempo tempo) { return airborne && landing() > tempo.lead + tempo.shortest; }

    public boolean fighting() { return calm < 120; }

    public boolean desperate() { return calm < 60 && health < 0.35F; }
}
