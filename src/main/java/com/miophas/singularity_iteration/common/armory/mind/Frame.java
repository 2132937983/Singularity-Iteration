// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory.mind;

/**
 * 0.1.11.450: what is broken on one suit. A hit costs health as before; a hard one also wears one of six parts, by where it came from
 * and what it was. A worn part takes from what the suit can do ({@link #limit}): so a Wingman with a dead left boot does not play a
 * limp, it has less thrust on that side, its flight law plans with that, and it hangs to the left because it does.
 *
 * <p>Nothing here is the owner's business to look after: parts mend with the health, in the field up to a patch ({@link #PATCH}), at
 * home altogether.
 */
public final class Frame {
    public enum Part {
        /** The boot and back thruster of each side. */
        LEFT, RIGHT,
        /** What feeds them: a worn one uses more and pushes less. */
        CORE,
        /** It sees less far. */
        EYES,
        /** The weapon arm: it aims worse and strikes slower. */
        ARMS,
        /** The link to the squad: what it sees the others do not hear, and the squad cannot send it anywhere. */
        LINK
    }

    /** What hit it. */
    public enum Blow { BLADE, SHOT, BLAST, HEAT, SHOCK }

    /** How badly off it is, all in all. */
    public enum Stage {
        SOUND, SCRATCHED, LIMITED, GRAVE, CRITICAL;
        public boolean worse(Stage o) { return ordinal() > o.ordinal(); }
    }

    private static final Part[] PARTS = Part.values();
    /** A hit under this share of the full health is the armour's business. */
    static final double SCRATCH = 0.05;
    /** The wear a patch in the field leaves on a part that was worse; at home it goes too. */
    public static final double PATCH = 0.3;
    /** From here on a part has failed. */
    public static final double FAILS = 0.75;

    private final double[] wear = new double[PARTS.length];

    public double wear(Part p) { return wear[p.ordinal()]; }
    public boolean failed(Part p) { return wear(p) >= FAILS; }

    /** The part that is worst off, and how worn it is. */
    public Part worst() {
        int w = 0;
        for (int i = 1; i < wear.length; i++) if (wear[i] > wear[w]) w = i;
        return PARTS[w];
    }

    public double most() { return wear(worst()); }
    public boolean whole() { return most() < 0.02; }

    /**
     * A hit that cost {@code share} of the full health. {@code from}: the way to where it came from, seen by the suit (x to its right,
     * y up, z ahead; unit, or zero when nobody knows). {@code roll}: 0 to 1, which of the parts in the way it was.
     *
     * @return the part that took most of it, or null
     */
    public Part hit(double share, V3 from, Blow how, double roll) {
        if (!(share >= SCRATCH)) return null;
        double[] odds = new double[PARTS.length];
        double right = from.x(), up = from.y(), ahead = from.z();
        odds[Part.LEFT.ordinal()] = 1 + 1.8 * Math.max(0, -right) + 0.9 * Math.max(0, -ahead) + 0.8 * Math.max(0, -up);
        odds[Part.RIGHT.ordinal()] = 1 + 1.8 * Math.max(0, right) + 0.9 * Math.max(0, -ahead) + 0.8 * Math.max(0, -up);
        odds[Part.CORE.ordinal()] = 0.7 + 1.2 * Math.max(0, ahead) + (how == Blow.HEAT ? 2.4 : 0) + (how == Blow.SHOCK ? 0.8 : 0);
        odds[Part.EYES.ordinal()] = 0.5 + 1.6 * Math.max(0, up) + (how == Blow.SHOT ? 0.4 : 0) + (how == Blow.SHOCK ? 0.6 : 0);
        odds[Part.ARMS.ordinal()] = 0.7 + 1.3 * Math.max(0, ahead) + (how == Blow.BLADE ? 0.7 : 0);
        odds[Part.LINK.ordinal()] = 0.35 + 0.8 * Math.max(0, -ahead) + (how == Blow.SHOCK ? 2.4 : 0);
        double sum = 0;
        for (double o : odds) sum += o;
        double at = Math.max(0, Math.min(0.999999, roll)) * sum;
        int hit = 0;
        while (hit < odds.length - 1 && (at -= odds[hit]) >= 0) hit++;
        // more than half of a full health in one blow breaks a part at once; the rest shakes the others
        double much = 1.25 * (share - SCRATCH * 0.5);
        boolean blast = how == Blow.BLAST;
        for (int i = 0; i < wear.length; i++) add(i, much * (i == hit ? blast ? 0.7 : 1 : blast ? 0.3 : 0.06));
        return PARTS[hit];
    }

    private void add(int i, double much) { wear[i] = Math.max(0, Math.min(1, wear[i] + much)); }

    /** For the tests, the laboratory and a load: sets one part. */
    public Frame worn(Part p, double w) { wear[p.ordinal()] = Double.isFinite(w) ? Math.max(0, Math.min(1, w)) : 0; return this; }

    /** Repairs that brought back {@code share} of the full health: the worst part first, in the field no better than a patch. */
    public void mend(double share, boolean home) {
        double left = Math.max(0, share) * (home ? 3 : 0.9), floor = home ? 0 : PATCH;
        for (int n = 0; n < PARTS.length && left > 1.0E-9; n++) {
            int w = worst().ordinal();
            double can = Math.min(left, wear[w] - floor);
            if (can <= 0) return;
            wear[w] -= can;
            left -= can;
        }
    }

    public void clear() { java.util.Arrays.fill(wear, 0); }

    // ---- what is left of it

    /** Its push: each side gives half of it, and a weak core less to both. */
    public double thrust() { return Math.max(0.3, (1 - 0.34 * wear(Part.LEFT) - 0.34 * wear(Part.RIGHT)) * (1 - 0.3 * wear(Part.CORE))); }
    public double top() { return Math.max(0.4, 1 - 0.26 * (wear(Part.LEFT) + wear(Part.RIGHT)) - 0.18 * wear(Part.CORE)); }
    /** How hard it turns and brakes: one good side is worth less than half of two. */
    public double turn() { return Math.max(0.35, 1 - 0.3 * (wear(Part.LEFT) + wear(Part.RIGHT)) - 0.2 * Math.abs(list())); }
    /** -1 to 1: which side it hangs to (left below 0). */
    public double list() { return wear(Part.RIGHT) - wear(Part.LEFT); }
    /** How far it sees, of what it could. */
    public double sight() { return 1 - 0.55 * wear(Part.EYES); }
    /** How much wider its shots go, and how much longer it takes from one blow to the next. */
    public double spread() { return 1 + 2.2 * wear(Part.ARMS); }
    public double slow() { return 1 + 0.5 * wear(Part.ARMS); }
    /** What it uses for its flight, of what it did. */
    public double thirst() { return 1 + 0.6 * wear(Part.CORE); }
    public boolean linked() { return !failed(Part.LINK); }

    /** {@code k} with what these parts leave of it. The shape of its judgement stays; its numbers are true. */
    public Kit limit(Kit k) {
        if (whole()) return k;
        return k.flying(k.top() * top(), k.thrust() * thrust(), k.brake() * turn(), k.side() * turn()).paced(k.pace() * slow());
    }

    public Stage stage(double health) {
        double w = most();
        boolean grounded = failed(Part.LEFT) && failed(Part.RIGHT);
        if (health < 0.12 || grounded || wear(Part.CORE) > 0.95) return Stage.CRITICAL;
        if (health < 0.28 || w >= FAILS) return Stage.GRAVE;
        if (health < 0.5 || w >= 0.45) return Stage.LIMITED;
        return health < 0.85 || w >= 0.12 ? Stage.SCRATCHED : Stage.SOUND;
    }

    // ---- in one number: five bits a part, for the clients and the save

    public int pack() {
        int v = 0;
        for (int i = 0; i < wear.length; i++) v |= (int) Math.round(wear[i] * 31) << i * 5;
        return v;
    }

    public void unpack(int v) { for (int i = 0; i < wear.length; i++) wear[i] = (v >>> i * 5 & 31) / 31.0; }

    public static Frame of(int packed) {
        Frame f = new Frame();
        f.unpack(packed);
        return f;
    }

    /** Worn worse than this at home, a suit is not sent out yet. */
    public static final double FIT = 0.45;

    /** Ticks at home ({@link #rested}) until the worst part is fit to fly. */
    public static int untilFit(int packed) {
        double w = of(packed).most();
        return w <= FIT ? 0 : (int) Math.ceil((w - FIT) * 1800);
    }

    /** After {@code ticks} at home: about a minute and a half from broken to whole. */
    public static int rested(int packed, long ticks) {
        if (packed == 0 || ticks <= 0) return packed;
        Frame f = of(packed);
        double less = ticks / 1800.0;
        for (int i = 0; i < f.wear.length; i++) f.wear[i] = Math.max(0, f.wear[i] - less);
        return f.pack();
    }
}
