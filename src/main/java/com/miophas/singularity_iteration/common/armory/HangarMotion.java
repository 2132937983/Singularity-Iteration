// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

/**
 * 0.1.11.445: how the full-size hall moves. Two phase heads ride beside every suit; where they are and what light is in them says
 * what goes on in the bay, so a player reads it across the hall without a screen. Nothing here moves for show: a bay in which
 * nothing goes on is still. Pure (java.* only): the renderer, the unit tests and the drawing tools use the same numbers.
 *
 * <p>Heights are block pixels over the floor of the bay. A shift is the colour of the light: -1 compressed (blue), 0 at rest
 * (cold white), +1 stretched (red).
 */
public final class HangarMotion {
    private HangarMotion() {}

    /** What goes on in a bay; of several, the first of these is shown. */
    public enum Work { DARK, LAUNCH, RETURN, OUT, EMPTY, FAULT, INSTALL, SCAN, REPAIR, CHARGE, READY }

    /** How a suit is mended: by what it is made of. */
    public enum Tech {
        ELECTRIC, NANO, QUANTUM, APEX;

        /** By the path of the item id of its chestplate (or of another piece). Gear of other mods is mended as electric gear. */
        public static Tech of(String path, boolean apex) { return apex ? APEX : path.contains("quantum") ? QUANTUM : path.contains("nano") ? NANO : ELECTRIC; }
    }

    /** The travel of the heads, and where the pieces of a suit are, by the ordinal of {@link ArmoryPiece} (feet, legs, chest, head, off hand, main hand). */
    public static final float LOW = 5F, HIGH = 37F, CHEST = 27F;
    private static final float[] PIECE = {8F, 16F, 27F, 35F, 19F, 19F};

    /** A suit that came in is looked over once from its feet to its head. */
    public static final float SCAN_TICKS = 30F;
    /** A unit goes in: the heads are at the chest, the light flashes at {@link #FLASH}. */
    public static final float FLASH = 14F, INSTALL_TICKS = 40F;
    /** One step of the electric repair, one weave of the nano repair, one calibration of the quantum repair, one of the apex repair. */
    public static final float STEP = 16F, WEAVE = 40F, CALIBRATE = 80F, ECLIPSE = 120F;

    public static float height(int piece) { return PIECE[Math.floorMod(piece, PIECE.length)]; }

    /** What the hall knows of a bay. All of it comes from the state of the Armory, nothing from a clock. */
    public static final class Cue {
        /** The lamp of the bay burns; pieces wait for their launch or a Wingman leaves; pieces or a Wingman come in. */
        public boolean power, launching, returning;
        /** The suit flies as a Wingman; a piece hangs here; its last unit went in a moment ago; it takes energy; the Armory cannot pay for the work. */
        public boolean out, any, installing, charging, starved;
        /** Bit {@code i}: the piece with the ordinal i of {@link ArmoryPiece} is damaged. */
        public int worn;
        /** Energy of the suit, 0..1. */
        public float energy;
        public Tech tech = Tech.ELECTRIC;

        Work work(boolean scanning) {
            if (!power) return Work.DARK;
            if (launching) return Work.LAUNCH;
            if (returning) return Work.RETURN;
            if (!any) return out ? Work.OUT : Work.EMPTY;
            if (starved && (worn != 0 || charging)) return Work.FAULT;
            if (installing) return Work.INSTALL;
            if (scanning) return Work.SCAN;
            return worn != 0 ? Work.REPAIR : charging ? Work.CHARGE : Work.READY;
        }
    }

    /** Where the heads should be, and the light in them. */
    static final class Aim {
        float left, right, glow, shiftLeft, shiftRight, lift, settle;

        private void both(float height, float light, float shift, float up, float ticks) {
            left = right = height;
            glow = light;
            shiftLeft = shiftRight = shift;
            lift = up;
            settle = ticks;
        }

        /** The heads {@code apart} over and under {@code middle}; the light is as far out of tune as they are apart. */
        private void split(float middle, float apart, float full, float light, float ticks) {
            float d = Math.min(apart, Math.min(middle - LOW, HIGH - middle) + 0.4F * apart);
            left = clamp(middle + d, LOW, HIGH);
            right = clamp(middle - d, LOW, HIGH);
            shiftLeft = -apart / full;
            shiftRight = apart / full;
            glow = light;
            lift = 1;
            settle = ticks;
        }

        /** {@code age}: ticks since the work began. */
        void at(Work work, Cue cue, float age) {
            switch (work) {
                case DARK -> both(LOW, 0F, 0F, 0F, 40F);                      // without energy they come down by their own weight, braked
                case EMPTY -> both(LOW + 3F, 0.10F, 0F, 0F, 24F);
                case OUT -> both(HIGH, 0.16F, 0.5F, 0F, 16F);                 // the way in is held open
                case READY -> both(CHEST, 0.32F, 0F, 1F, 20F);
                case FAULT -> {
                    both(9F, 0.35F + 0.35F * wave(age, 60F), 1F, 0F, 30F);
                    right = 21F;                                              // they do not agree
                }
                case LAUNCH -> both(HIGH, 0.9F, -0.6F, 1F, 6F);
                case RETURN -> both(HIGH, 0.7F, 0.5F, 0F, 8F);
                case SCAN -> {
                    float u = smooth(age / SCAN_TICKS);
                    both(LOW + (HIGH - LOW) * u, 0.8F, 0F, u, 3F);
                }
                case INSTALL -> {
                    float since = age - FLASH;
                    both(CHEST, since < 0 ? 0.45F : 0.35F + 0.65F * (float) Math.exp(-since / 6F), since < 0 ? -0.4F : 0F, 1F, 5F);
                }
                case CHARGE -> both(LOW + (HIGH - LOW) * clamp(cue.energy, 0F, 1F), 0.45F + 0.2F * wave(age, 40F), 0F, 1F, 12F);      // a column that fills
                case REPAIR -> repair(cue, age);
            }
        }

        private void repair(Cue cue, float age) {
            switch (cue.tech) {
                case ELECTRIC -> {        // a machine that goes from piece to piece; the right head checks what the left one did
                    float in = age % STEP;
                    both(piece(cue.worn, age, STEP), in > 6F ? 0.75F : 0.3F, 0F, 1F, 5F);
                    right = piece(cue.worn, Math.max(0F, age - STEP / 2F), STEP);
                }
                case NANO -> {            // the two heads weave the cloth between them
                    float middle = piece(cue.worn, age, WEAVE);
                    both(middle, 0.55F, 0F, 1F, 8F);
                    left = clamp(middle + 3F * (float) Math.sin(age * 0.33F), LOW, HIGH);
                    right = clamp(middle + 3F * (float) Math.cos(age * 0.33F), LOW, HIGH);
                }
                case QUANTUM -> {         // out of tune by as much above as below, until both agree
                    float u = age % CALIBRATE / CALIBRATE, apart = u < 0.12F ? smooth(u / 0.12F) : cube(1F - (u - 0.12F) / 0.88F);
                    split(piece(cue.worn, age, CALIBRATE), 8F * apart, 8F, 0.45F + 0.25F * (1F - apart), 4F);
                }
                case APEX -> {            // the two ends of the travel meet in the chest, and for a moment nothing moves
                    float u = age % ECLIPSE / ECLIPSE;
                    float apart = u < 0.14F ? smooth(u / 0.14F) : u < 0.74F ? 1F - smooth((u - 0.14F) / 0.6F) : 0F;
                    split(CHEST, 16F * apart, 16F, u < 0.74F ? 0.4F + 0.3F * (1F - apart) : 0.4F + 0.6F * (float) Math.exp(-(u - 0.74F) * 16F), 5F);
                    if (u >= 0.74F) lift = 1.6F;
                }
            }
        }

        /** The height of the damaged piece whose turn it is, {@code each} ticks for one, from the feet up. */
        private static float piece(int worn, float age, float each) {
            int n = Integer.bitCount(worn & 0x3F);
            if (n == 0) return CHEST;
            int k = (int) (age / each) % n;
            for (int i = 0; i < PIECE.length; i++) if ((worn >> i & 1) != 0 && k-- == 0) return PIECE[i];
            return CHEST;
        }
    }

    /** A value that goes to its aim as fast as it can without going past it. */
    static final class Glide {
        float at, speed;

        void step(float aim, float settle, float dt) {
            float w = 4.74F / Math.max(0.5F, settle), d = at - aim, k = (speed + w * d) * dt, e = (float) Math.exp(-w * dt);
            at = aim + (d + k) * e;
            speed = (speed - w * k) * e;
        }

        void set(float value) {
            at = value;
            speed = 0;
        }

        /** The stops at the ends of the rail. */
        void keep(float low, float high) { if (at < low || at > high) set(clamp(at, low, high)); }
    }

    /** One bay as it is drawn. */
    public static final class Bay {
        private final Glide left = new Glide(), right = new Glide(), glow = new Glide(), shiftLeft = new Glide(), shiftRight = new Glide(), lift = new Glide(), beam = new Glide();
        private final float[] flash = new float[PIECE.length];
        private int came;
        private final Aim aim = new Aim();
        private Work work = Work.DARK, before = Work.DARK;
        private float since, scanUntil = Float.NEGATIVE_INFINITY, last = Float.NaN;
        private boolean had;

        public Bay() { java.util.Arrays.fill(flash, Float.NEGATIVE_INFINITY); }

        public float left() { return left.at; }
        public float right() { return right.at; }
        public float glow() { return clamp(glow.at, 0F, 1F); }
        public float shiftLeft() { return shiftLeft.at; }
        public float shiftRight() { return shiftRight.at; }
        /** How far the suit hangs over its plates (pixels). */
        public float lift() { return lift.at; }
        /** The strength of the light between the heads, 0..1: only while they work on the suit. */
        public float beam() { return clamp(beam.at, 0F, 1F); }
        public Work work() { return work; }
        public Work before() { return before; }
        public float age(float time) { return time - since; }

        /** To {@code time} (ticks). The first look at a bay, and one after a long pause, shows it as it is: nothing is played late. */
        public void step(Cue cue, float time) {
            float dt = time - last;
            boolean first = !(dt >= -20F && dt < 40F);
            last = time;
            dt = Math.max(0F, dt);      // the server corrects the clock of a client by a tick now and then
            if (cue.any && !had && !first && !cue.returning) scanUntil = time + SCAN_TICKS;
            had = cue.any && !cue.returning;
            Work now = cue.work(time < scanUntil);
            if (now != work || first) {
                before = first ? now : work;
                work = now;
                since = first ? time - 1000F * ECLIPSE : time;
            }
            aim.at(work, cue, time - since);
            boolean works = work == Work.SCAN || work == Work.INSTALL || work == Work.REPAIR || work == Work.CHARGE;
            if (first) {
                left.set(aim.left);
                right.set(aim.right);
                glow.set(aim.glow);
                shiftLeft.set(aim.shiftLeft);
                shiftRight.set(aim.shiftRight);
                lift.set(aim.lift);
                beam.set(works ? BEAM * Math.max(0F, aim.glow - 0.25F) : 0F);
                return;
            }
            left.step(aim.left, aim.settle, dt);
            right.step(aim.right, aim.settle, dt);
            left.keep(LOW, HIGH);
            right.keep(LOW, HIGH);
            glow.step(aim.glow, Math.min(8F, aim.settle), dt);
            shiftLeft.step(aim.shiftLeft, Math.min(10F, aim.settle), dt);
            shiftRight.step(aim.shiftRight, Math.min(10F, aim.settle), dt);
            lift.step(aim.lift, 10F, dt);
            beam.step(works ? BEAM * Math.max(0F, glow() - 0.25F) : 0F, 6F, dt);
        }

        /** Piece {@code piece} has let go of the bay, or ({@code in}) has come to rest in it. */
        public void release(int piece, boolean in, float time) {
            flash[piece] = time;
            came = in ? came | 1 << piece : came & ~(1 << piece);
        }

        /** Ticks since piece {@code piece} let go or came to rest; negative when it did so before anybody looked. */
        public float released(int piece, float time) { return flash[piece] == Float.NEGATIVE_INFINITY ? -1F : time - flash[piece]; }

        /** The shift of that light: stretched for what came in, compressed for what left. */
        public float releasedShift(int piece) { return (came >> piece & 1) != 0 ? 0.5F : -0.6F; }

        /** The shift of the light in the groove. */
        public float lineShift() {
            Work w = work == Work.LAUNCH || work == Work.RETURN || work == Work.CHARGE || work == Work.REPAIR || work == Work.SCAN ? work : before;
            return w == Work.LAUNCH ? -0.6F : w == Work.RETURN ? 0.5F : 0F;
        }

        /**
         * The light in the groove from the bay (0) to the pad (1): {from, to, strength}. It runs ahead of what it announces: out with a
         * suit that leaves, in with one that comes home, and in small parcels while the bay draws on the Armory.
         */
        public void line(float time, float[] out) {
            float age = time - since;
            out[0] = 0F;
            out[1] = 0F;
            out[2] = 0F;
            switch (work) {
                case LAUNCH -> { out[1] = Math.min(1F, age / RUN); out[2] = 1F; }
                case RETURN -> { out[0] = Math.max(0F, 1F - age / RUN); out[1] = 1F; out[2] = 1F; }
                case CHARGE, REPAIR, SCAN -> {
                    float p = age % PARCEL / RUN / 2F;
                    if (p < 1.25F) { out[0] = clamp(1F - p, 0F, 1F); out[1] = clamp(1.25F - p, 0F, 1F); out[2] = 0.6F; }
                }
                default -> {
                    if ((before == Work.LAUNCH || before == Work.RETURN) && age < DRAIN) {      // the rest of it runs out where it went
                        float u = age / DRAIN;
                        if (before == Work.LAUNCH) { out[0] = u; out[1] = 1F; } else out[1] = 1F - u;
                        out[2] = 1F - u;
                    }
                }
            }
        }
    }

    private static final float BEAM = 0.55F;
    /** Ticks the light needs along a groove, ticks between two parcels, ticks a groove takes to empty. */
    public static final float RUN = 8F, PARCEL = 40F, DRAIN = 12F;

    /** The ring over the pad: two arcs run from the side of the bay that calls and close on the far side before anything goes through. */
    public static final class Ring {
        public static final float WAIT = RUN, CLOSE = 12F, OPEN = 24F;
        private float called = Float.NEGATIVE_INFINITY, let = Float.NEGATIVE_INFINITY, angle, shift;
        private boolean held;

        /** {@code hold}: something uses the ring, from the side {@code angle} (degrees clockwise from the front). */
        public void step(boolean hold, float angle, float shift, float time) {
            if (time < called || time < let) called = let = Float.NEGATIVE_INFINITY;      // the clock was set back
            if (hold && !held) {
                if (time - let > OPEN) {
                    called = time;
                    this.angle = angle;
                }
                this.shift = shift;
            }
            if (!hold && held) let = time;
            held = hold;
        }

        /** How far the arcs are round, 0..1. */
        public float closed(float time) { return smooth((time - called - WAIT) / CLOSE); }

        public float glow(float time) { return held ? closed(time) > 0F ? 1F : 0F : 1F - smooth((time - let) / OPEN); }
        public float angle() { return angle; }
        public float shift() { return shift; }
    }

    /**
     * The condition of a piece in one byte, as the Armory tells it to the clients: the energy in the low half (0..13 filling, 14
     * full, 15 it holds none), the damage in the high half (0 whole, 1..15). It changes a few times on the way to full, so the
     * bays follow the work without a packet a tick.
     *
     * @param damage part of the durability that is gone, 0..1
     * @param energy charge 0..1, or less than 0 for a piece that holds no energy
     * @param full   it takes no more energy
     */
    public static byte condition(float damage, float energy, boolean full) {
        int d = damage <= 0F ? 0 : 1 + Math.min(14, (int) (damage * 15F));
        int e = energy < 0F ? 15 : full ? 14 : Math.max(0, Math.min(13, (int) (energy * 14F)));
        return (byte) (d << 4 | e);
    }

    /** The damage in a condition, 0 (whole) to 15. */
    public static int damage(byte condition) { return condition >> 4 & 15; }

    /** The charge in a condition, 0..1, or -1 for a piece that holds no energy. */
    public static float energy(byte condition) { return (condition & 15) == 15 ? -1F : (condition & 15) / 14F; }

    /** Colour of a light with {@code shift}: cold white at rest, blue where it is compressed, red where it is stretched. */
    public static void colour(float shift, float[] rgb) {
        float s = clamp(shift, -1F, 1F), k = Math.abs(s);
        float r = s < 0 ? 0.22F : 1F, g = s < 0 ? 0.55F : 0.36F, b = s < 0 ? 1F : 0.20F;
        rgb[0] = 0.80F + (r - 0.80F) * k;
        rgb[1] = 0.93F + (g - 0.93F) * k;
        rgb[2] = 1F + (b - 1F) * k;
    }

    static float clamp(float x, float a, float b) { return x < a ? a : Math.min(x, b); }

    static float smooth(float x) {
        float t = clamp(x, 0F, 1F);
        return t * t * (3F - 2F * t);
    }

    private static float cube(float x) { return x * x * x; }

    /** 0..1..0 once in {@code period} ticks. */
    private static float wave(float age, float period) { return 0.5F - 0.5F * (float) Math.cos(age * Math.PI * 2 / period); }
}
