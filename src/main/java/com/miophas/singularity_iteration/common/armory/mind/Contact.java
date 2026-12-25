package com.miophas.singularity_iteration.common.armory.mind;

/**
 * One enemy as the squad knows it. It is never more than what somebody saw or felt: while nobody sees it the place is a guess that
 * runs on for a moment with the last speed seen, grows wider, and is worth less with every tick.
 */
public final class Contact {
    /** How well the squad knows where it is. */
    public enum Known { SEEN, GUESSED, FADED, GONE }

    /** Nobody it goes for, as far as anybody saw. */
    public static final int NOBODY = -1;
    /** Ticks a sighting counts as now: the scan comes round once in so many. */
    static final int NOW = 6;
    /** Ticks after which half the certainty is gone, of a slow and of a fast one. */
    static final double HALF_SLOW = 90, HALF_FAST = 36;
    static final double GUESS = 0.35, FADE = 0.06;

    public final int id;
    Sight last;
    long seenAt;
    /** Who of the squad saw it last, as bits of their places (bit 31: the owner). */
    int seers;

    /** What an observer sees of it at one moment. */
    public record Sight(V3 pos, V3 vel, double health, double maxHealth, double width, double height, double hurt, int prey, int marks) {
        public static final int RANGED = 1, BLAST = 2, FUSED = 4, FLIES = 8, BOSS = 16, SHUT = 32, CALLED = 64, STRUCK_OWNER = 128, CALM = 256, HEAVY = 512;
        /** Nobody sees it, somebody hears it; and no body gets to it from here. */
        public static final int HEARD = 1024, APART = 2048;

        /** What the creature of another mod says of itself may be no number at all, and one of those would spoil every sum it goes into. */
        public Sight {
            vel = vel.finite() ? vel : V3.ZERO;
            health = sane(health, 1);
            maxHealth = sane(maxHealth, 1);
            width = sane(width, 0.6);
            height = sane(height, 1.8);
            hurt = sane(hurt, 0);
        }

        private static double sane(double v, double less) { return v >= 0 ? Math.min(v, 1.0E6) : less; }

        public boolean is(int mark) { return (marks & mark) != 0; }
        public Sight with(int mark) { return new Sight(pos, vel, health, maxHealth, width, height, hurt, prey, marks | mark); }
        public V3 middle() { return pos.add(0, height * 0.5, 0); }
    }

    // ---- what its fights taught
    /** Per arm: what the blows did against what they should have, and how many there were. */
    private final double[] effect = {1, 1, 1, 1};
    private final int[] blows = new int[4];
    private final long[] triedAt = new long[4];
    private long struckAt = Long.MIN_VALUE / 2, beat = 0;

    Contact(int id, Sight s, long now) {
        this.id = id;
        this.last = s;
        this.seenAt = now;
    }

    void see(Sight s, int seer, long now) {
        // two observers of one tick agree; a speed too great to be one is a teleport
        seers = now == seenAt ? seers | seer : seer;
        last = s.vel().len2() > 16 ? new Sight(s.pos(), V3.ZERO, s.health(), s.maxHealth(), s.width(), s.height(), s.hurt(), s.prey(), s.marks()) : s;
        seenAt = now;
    }

    /** Nobody sees it, but where it is can be heard: that is as good as having lost it from sight just now. */
    void hear(Sight s, long now) {
        last = s.with(Sight.HEARD);
        seenAt = Math.max(seenAt, now - NOW - 1);
        seers = 0;
    }

    public Sight sight() { return last; }
    public long seenAt() { return seenAt; }
    public int seers() { return seers; }
    public long age(long now) { return Math.max(0, now - seenAt); }

    /** 1 while it is seen, then less and less. */
    public double sure(long now) {
        double blind = age(now) - NOW;
        if (blind <= 0) return 1;
        double fast = Math.min(1, last.vel().len() / 0.3);
        return Math.pow(0.5, blind / (HALF_SLOW + (HALF_FAST - HALF_SLOW) * fast));
    }

    public Known known(long now) {
        double s = sure(now);
        return age(now) <= NOW ? Known.SEEN : s >= GUESS ? Known.GUESSED : s >= FADE ? Known.FADED : Known.GONE;
    }

    /** Where it should be now: the last speed seen runs out over about half a second. */
    public V3 where(long now) {
        double t = age(now) - (last.is(Sight.HEARD) ? NOW + 1 : 0);
        return t <= 0 ? last.pos() : last.pos().mad(last.vel(), 10 * (1 - Math.exp(-t / 10)));
    }

    /** Where it will be in {@code ahead} ticks, if it goes on. */
    public V3 ahead(long now, double ahead) {
        V3 v = last.vel();
        return where(now).mad(new V3(v.x(), last.is(Sight.FLIES) ? v.y() : Math.max(-0.3, Math.min(0, v.y())), v.z()), age(now) > NOW ? 0 : ahead);
    }

    /** How far off the guess may be, blocks. */
    public double blur(long now) {
        double blind = Math.max(0, age(now) - NOW);
        return Math.min(14, blind * Math.max(0.06, last.vel().len()));
    }

    // ---- learning

    /** A blow of {@code arm} landed that should have done {@code should} and did {@code did}. */
    void felt(Kit.Arm arm, double did, double should, long now) {
        int i = arm.ordinal();
        double e = should <= 0 ? 1 : Math.max(0, Math.min(1, did / should));
        effect[i] = blows[i] == 0 ? e : effect[i] + (e - effect[i]) * 0.4;
        blows[i]++;
        triedAt[i] = now;
    }

    /** Ticks after which an arm that did nothing is worth one more try (a phase may be over). */
    static final int TRY_AGAIN = 200;

    /** How well {@code arm} works on it, 0.05 to 1: after three blows for nothing the squad stops, and tries again later. */
    public double works(Kit.Arm arm, long now) {
        int i = arm.ordinal();
        if (blows[i] < 3 || effect[i] >= 0.5) return 1;
        double rest = Math.min(1, (now - triedAt[i]) / (double) TRY_AGAIN);
        return Math.max(0.05, Math.max(effect[i] * 2, rest * rest));
    }

    /** It struck somebody: from two such times the squad knows its beat. */
    void struck(long now) {
        long gap = now - struckAt;
        if (gap > 4 && gap < 120) beat = beat == 0 ? gap : (beat * 2 + gap) / 3;
        struckAt = now;
    }

    /** 1 just after its blow, 0 when the next is due; 0.5 while its beat is not known. */
    public double lull(long now) {
        if (beat <= 0 || now - struckAt > beat * 3) return 0.5;
        return 1 - ((now - struckAt) % beat) / (double) beat;
    }
}
