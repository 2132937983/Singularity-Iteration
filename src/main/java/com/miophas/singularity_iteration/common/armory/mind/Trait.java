package com.miophas.singularity_iteration.common.armory.mind;

/**
 * The temper of one suit: small, lasting leanings in what it prefers. They come from the suit (its make, its core and a number that
 * stays with the stored suit), so the same suit behaves alike on every flight. They weigh choices; none allows or forbids anything,
 * and none changes what a blow does.
 *
 * @param boldness how near and how long it stays on an enemy (0.7 to 1.3)
 * @param loyalty  how much its owner's danger weighs (0.8 to 1.3)
 * @param patience how long it keeps to a choice (0.7 to 1.4)
 * @param guile    how much it likes flanks, backs and cover (0.6 to 1.4)
 * @param verve    how fast and wide it flies (0.8 to 1.25)
 */
public record Trait(double boldness, double loyalty, double patience, double guile, double verve) {
    public static final Trait EVEN = new Trait(1, 1, 1, 1, 1);

    /**
     * The nano suit creeps in and stays at it, the quantum suit works from angles, the apex suit goes straight and fast; a solar core
     * keeps by the owner, a propulsion core flies wide, a gravity core stands its ground.
     */
    public static Trait of(Kit.Suit suit, Kit.Core core, long seed) {
        double b = 1, l = 1, p = 1, g = 1, v = 1;
        switch (suit) {
            case NANO -> { b += 0.08; g += 0.18; p += 0.08; }
            case QUANTUM -> { g += 0.12; v += 0.06; b -= 0.06; }
            case APEX -> { b += 0.14; v += 0.08; g -= 0.14; }
            default -> { }
        }
        switch (core) {
            case SOLAR -> { l += 0.12; p += 0.1; }
            case PROPULSION -> { v += 0.1; p -= 0.12; b += 0.04; }
            case GRAVITY -> { p += 0.14; l += 0.08; v -= 0.08; }
            default -> { }
        }
        return new Trait(at(b + own(seed, 1), 0.7, 1.3), at(l + own(seed, 2), 0.8, 1.3), at(p + own(seed, 3), 0.7, 1.4), at(g + own(seed, 4), 0.6, 1.4),
            at(v + own(seed, 5) * 0.6, 0.8, 1.25));
    }

    /** The suit's own part, -0.12 to 0.12. */
    private static double own(long seed, int n) { return ((mix(seed * 31 + n) >>> 11) * 0x1.0p-53 - 0.5) * 0.24; }

    static long mix(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    private static double at(double x, double lo, double hi) { return Math.max(lo, Math.min(hi, x)); }
}
