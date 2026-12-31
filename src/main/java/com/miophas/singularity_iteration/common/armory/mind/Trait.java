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

    /** The most that what it has been through leans it, either way. */
    public static final double GROWN = 0.1;

    /**
     * 0.1.11.450: the same suit after what {@code b} tells: one that was shot down often keeps a little farther off and comes from the
     * side, one that brought others home looks after them sooner, one with many hours is in less of a hurry.
     */
    public Trait grown(Logbook b) {
        if (b == null) return this;
        double kills = much(b.get(Logbook.Count.KILLS), 120), downs = much(b.get(Logbook.Count.DOWNS), 6), hours = much(b.get(Logbook.Count.FLOWN) / 3600.0, 8);
        double saved = much(b.get(Logbook.Count.MATES) + b.get(Logbook.Count.OWNER) + 0.25 * b.get(Logbook.Count.FED), 4), caught = much(b.get(Logbook.Count.CAUGHT), 3);
        return new Trait(at(boldness + lean(0.09 * kills - 0.13 * downs), 0.7, 1.3), at(loyalty + lean(0.11 * saved + 0.04 * caught), 0.8, 1.3),
            at(patience + lean(0.1 * hours), 0.7, 1.4), at(guile + lean(0.1 * downs), 0.6, 1.4), at(verve + lean(0.07 * hours - 0.06 * downs), 0.8, 1.25));
    }

    /** 0 to 1: how much {@code n} is; half of it at {@code half}. */
    private static double much(double n, double half) { return n <= 0 ? 0 : n / (n + half); }
    private static double lean(double x) { return at(x, -GROWN, GROWN); }

    /** What one notices of it first. */
    public enum Leaning { EVEN, BOLD, CAREFUL, LOYAL, FREE, PATIENT, RESTLESS, SLY, DIRECT, SWIFT, STEADY }

    public Leaning leaning() {
        double[] off = {(boldness - 1) / 0.3, (loyalty - 1) / 0.25, (patience - 1) / 0.35, (guile - 1) / 0.4, (verve - 1) / 0.22};
        int most = 0;
        for (int i = 1; i < off.length; i++) if (Math.abs(off[i]) > Math.abs(off[most])) most = i;
        return Math.abs(off[most]) < 0.2 ? Leaning.EVEN : Leaning.values()[1 + 2 * most + (off[most] < 0 ? 1 : 0)];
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
