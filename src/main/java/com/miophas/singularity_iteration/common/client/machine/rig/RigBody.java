// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine.rig;

/**
 * 0.1.11.456 (PROJECT GENESIS): one machine as a body that moves. The server says what it does (the same numbers its sound follows);
 * this adds the time that metal needs: it spins up, warms up, runs down and comes to rest exactly where it stands in the chunk mesh,
 * so that the moving machine can be exchanged for the still one without a jump.
 *
 * <p>It is moved by the time of the picture, not by ticks, and only while somebody looks at it. After a gap (it was out of sight) it
 * takes up where a machine that kept running would be. Nothing in here depends on the frame rate.
 */
public final class RigBody {
    /** Why it stands still. */
    public enum Fault { NONE, NO_POWER, BLOCKED }

    private RigDef rig;
    /** This machine runs a little faster or slower than its neighbour, so rows of them never march in step. */
    private final double own;
    private final double seed;

    // what the server says
    private boolean running;
    private double loadGoal = 1, speedGoal = -1, heatGoal = -1, flowGoal = -1, levelGoal = -1;
    private Fault fault = Fault.NONE;

    // what lies in its window, null: nobody has said it
    private Goods.Look piece, product, fluid;
    private Goods.Look[] cells = {};
    private double done = -1;

    // what the body makes of it
    private double clock, speed, load = 1, heat, flow, level = -1, faultSince;
    private double time = Double.NaN;
    private boolean known;

    /** A run down: from where, how far, since when, how long. */
    private boolean stopping;
    private double stopFrom, stopWay, stopTime, stopLong;
    private static final double EASE = 2.5;
    /** Longer gaps are not played, only their result. */
    private static final double GAP = 1.5;

    public RigBody(RigDef rig, long identity) {
        this.rig = rig;
        long h = identity * 0x9E3779B97F4A7C15L;
        h ^= h >>> 32;
        h *= 0xD6E8FEB86659FD93L;
        h ^= h >>> 32;
        seed = (h & 0xFFFFFF) / (double) 0x1000000;
        own = 0.965 + 0.07 * ((h >>> 24 & 0xFFFF) / 65536.0);
    }

    public RigDef rig() { return rig; }

    /**
     * 0.1.11.459: another tool was put into the machine (a metal former in another mode has other parts). It goes on at its speed and
     * temperature; one that stands or runs down stands at once, for the new parts have a place of their own to rest at.
     */
    public void refit(RigDef other) {
        if (other == rig) return;
        rig = other;
        if (running) return;
        stopping = false;
        clock = speed = 0;
    }

    /** What the server says now; negative shares are unknown. Load: 1 is nominal, more is overclocked. */
    public void tell(boolean runs, Fault fault, double load, double speed, double heat, double flow, double level) {
        if (fault != this.fault) faultSince = 0;
        this.fault = runs ? Fault.NONE : fault;
        loadGoal = load < 0 ? 1 : Math.clamp(load, 0, 3);
        speedGoal = speed;
        heatGoal = heat;
        flowGoal = flow;
        levelGoal = level;
        if (!known) {   // It was here before the player came: it runs already, or stands.
            known = true;
            running = runs;
            this.speed = runs ? goal() : 0;
            this.load = loadGoal;
            this.heat = wantedHeat();
            this.flow = Math.max(0, flow);
            this.level = level;
            if (runs) clock = seed * 97;
            return;
        }
        if (runs == running) return;
        running = runs;
        if (runs) {
            if (stopping) {
                this.speed = stopSpeed() / Math.max(1e-6, pace() * own);
                stopping = false;
            }
        } else {
            stop();
        }
    }

    /** What lies in its window now; done: how much of the piece (0..1), or -1 when it goes too fast to be followed. */
    public void tellGoods(Goods.Look piece, Goods.Look product, Goods.Look fluid, double done) {
        this.piece = piece;
        this.product = product == null ? piece : product;
        this.fluid = fluid;
        this.done = done;
    }

    /** What lies in one of its cells, from 0; null: nothing. */
    public void tellCell(int cell, Goods.Look look) {
        if (cell >= cells.length) {
            if (look == null) return;
            cells = java.util.Arrays.copyOf(cells, cell + 1);
        }
        cells[cell] = look;
    }

    /** Whose look a part takes, null when nobody has said what lies there. */
    private Goods.Look look(Goods g) {
        return switch (g.of()) {
            case FLUID -> fluid;
            case PRODUCT -> product;
            case CELL -> g.cell() < cells.length ? cells[g.cell()] : null;
            default -> piece;
        };
    }

    private void stop() {
        double v = speed * pace() * own;
        if (v < 1e-3 && atRest(clock)) { speed = 0; return; }
        v = Math.max(v, 0.2);
        double seconds = rig.down() * (fault == Fault.BLOCKED ? 0.4 : 1) * Math.clamp(speed, 0.3, 1);
        double way = v * seconds / EASE;
        double p = rig.period();
        if (p > 0) way = Math.max(1e-3, Math.ceil((clock + way) / p - 1e-6) * p - clock);
        stopping = true;
        stopFrom = clock;
        stopWay = way;
        stopTime = 0;
        // One that had hardly begun goes on to where it may stop a little faster, not for minutes.
        stopLong = Math.min(way * EASE / v, rig.down() + Math.max(0, p) * EASE);
    }

    private boolean atRest(double at) {
        double p = rig.period();
        return p <= 0 || Math.abs(at / p - Math.rint(at / p)) < 1e-4;
    }

    private double stopSpeed() { return stopWay * EASE / stopLong * Math.pow(Math.max(0, 1 - stopTime / stopLong), EASE - 1); }

    private double goal() { return speedGoal >= 0 ? Math.clamp(speedGoal, 0.05, 1.1) : 1; }

    /** How fast a machine at this load goes. Overclocked it goes faster, but ever less so: a blur says nothing. */
    public static double pace(double load) { return load <= 1 ? 0.35 + 0.65 * Math.max(0, load) : 1 + 0.5 * Math.log(load) / Math.log(2); }

    private double pace() { return rig.free() ? 1 : pace(load); }

    private double wantedHeat() {
        if (heatGoal >= 0) return heatGoal;
        return running ? Math.min(1, 0.45 + 0.55 * loadGoal) : 0;
    }

    /** Moves on to {@code now} (seconds of a clock that stands while the game is paused). */
    public void advance(double now) {
        if (Double.isNaN(time) || now < time) time = now;
        double dt = now - time;
        time = now;
        if (dt <= 0) return;
        if (dt > GAP) {
            // Out of sight for a while: only the result counts.
            load = loadGoal;
            if (stopping) { clock = stopFrom + stopWay; stopping = false; speed = 0; }
            if (running) { speed = goal(); clock += speed * pace() * own * dt; }
            heat += (wantedHeat() - heat) * -Math.expm1(-3 * dt / (running ? rig.warm() : rig.cool()));
            flow = Math.max(0, flowGoal);
            level = levelGoal;
            faultSince += dt;
            return;
        }
        for (double left = dt; left > 1e-9; left -= 0.025) step(Math.min(left, 0.025));
    }

    private void step(double dt) {
        load += (loadGoal - load) * -Math.expm1(-dt / 0.45);
        flow += (Math.max(0, flowGoal) - flow) * -Math.expm1(-dt / 0.6);
        level = level < 0 || levelGoal < 0 ? levelGoal : level + (levelGoal - level) * -Math.expm1(-dt / 0.5);
        double hot = wantedHeat();
        heat += (hot - heat) * -Math.expm1(-3 * dt / (hot > heat ? rig.warm() : rig.cool()));
        faultSince += dt;
        if (stopping) {
            stopTime += dt;
            if (stopTime >= stopLong) {
                stopping = false;
                clock = stopFrom + stopWay;
                speed = 0;
            } else {
                clock = stopFrom + stopWay * (1 - Math.pow(1 - stopTime / stopLong, EASE));
                speed = Math.min(1, stopSpeed() / Math.max(1e-6, pace() * own));
            }
        } else if (running) {
            double before = speed;
            speed += (goal() - speed) * -Math.expm1(-3 * dt / rig.up());
            clock += (before + speed) / 2 * pace() * own * dt;
        }
    }

    /** The machine as it stands in the chunk mesh: cold, or (for one that runs too far away to be moved) at working heat. */
    public static RigBody still(RigDef rig, boolean running) {
        RigBody body = new RigBody(rig, 1);
        body.known = true;
        body.heat = body.speed = running ? 1 : 0;
        return body;
    }

    /** True when it stands as in the chunk mesh and is cold: nothing of it needs to be drawn by itself. */
    public boolean rests() { return known && !running && !stopping && speed <= 0 && heat < 0.02; }

    public boolean running() { return running; }
    public double speed() { return speed; }
    public double load() { return load; }
    public double heat() { return heat; }
    public double clock() { return clock; }
    public double level() { return level; }
    public Fault fault() { return fault; }

    public double value(RigDef.By by) {
        return switch (by) {
            case RUN -> Math.min(1, speed * 4);
            case SPEED -> speed;
            case LOAD -> speed * load;
            case HEAT -> heat;
            case FLOW -> flowGoal >= 0 ? flow * Math.min(1, speed * 4) : speed;
            case LEVEL -> Math.max(0, level);
            case FAULT -> fault == Fault.NONE ? 0 : 1;
        };
    }

    public boolean shows(RigDef.Part part, boolean near) {
        if (part.detail() && !near || part.shaped() && look(part.goods()) == null) return false;   // nobody has said what lies there
        return switch (part.show()) {
            case ALWAYS -> true;
            case RUN -> speed > 0.03;
            case STILL -> speed <= 0.03;
            case SLOW -> speed * pace() < 0.55;
            case FAST -> speed * pace() >= 0.55;
            case HOT -> heat > 0.03;
            case FAULT -> fault != Fault.NONE;
            case LEVEL -> level >= 0;
        };
    }

    /** Whether something must be drawn although the machine rests. */
    public boolean signals() {
        for (var p : rig.parts())
            if (p.show() == RigDef.Show.FAULT && fault != Fault.NONE || p.show() == RigDef.Show.LEVEL && level >= 0) return true;
        return false;
    }

    /**
     * Where a part stands now: a 3 x 4 matrix (rows) in blocks, for points of the part as it is written in the file.
     *
     * @param m twelve numbers, written
     */
    public void pose(RigDef.Part part, float[] m) {
        identity(m);
        if (part.shaped()) {
            Goods g = part.goods();
            for (int i = 0; i < 3; i++) {
                m[i * 5] = g.size()[i] * g.share(i, done);
                m[i * 4 + 3] = g.at()[i] / 16;
            }
        }
        for (RigDef.Move v : part.moves()) {
            float[] at = v.at();
            float px = (at == null ? part.px() : at[0]) / 16, py = (at == null ? part.py() : at[1]) / 16, pz = (at == null ? part.pz() : at[2]) / 16;
            double t = clock * Math.abs(v.rate()) + v.phase();
            double way = v.rate() < 0 ? -1 : 1;
            switch (v.what()) {
                case SPIN -> turn(m, v.axis(), Math.TAU * v.amount() * way * (v.curve().at(t) - v.curve().at(v.phase())), px, py, pz);
                case SLIDE -> move(m, v.axis(), v.amount() / 16 * way * v.curve().at(t));
                case SWING -> turn(m, v.axis(), Math.toRadians(v.amount()) * way * v.curve().at(t), px, py, pz);
                case NEEDLE -> {
                    double x = Math.clamp(value(v.by()) / (v.by() == RigDef.By.LOAD ? 1.6 : 1), 0, 1.05);
                    double tremble = speed > 0.1 ? 0.012 * Math.sin(clock * 41 + seed * 9) * Math.sin(clock * 27) : 0;
                    turn(m, v.axis(), Math.toRadians(v.from() + (v.to() - v.from()) * (x + tremble)), px, py, pz);
                }
                case GROW -> grow(m, v.axis(), Math.max(0.001, v.from() + (v.to() - v.from()) * Math.clamp(value(v.by()), 0, 1)), px, py, pz);
                case TILT -> turn(m, v.axis(), Math.toRadians(v.amount()), px, py, pz);
                case SHAKE -> move(m, v.axis(), v.amount() / 16 * speed * Math.min(1.5, load) * Math.sin(clock * Math.TAU * v.rate() + v.phase() * Math.TAU));
            }
        }
    }

    /** The shape in which the goods of a part are drawn now. */
    public Goods.Form form(RigDef.Part part) { return (part.goods().turned(done, piece(part).food()) < 0.5 ? piece(part) : product()).form(); }

    /** The colours of those goods: three numbers for each of the {@link Goods#TONES}. They are lit by {@link #light}. */
    public void tones(RigDef.Part part, float[] out) { for (int i = 0; i < Goods.TONES; i++) part.goods().color(piece(part), product(), i, done, out, i * 3); }

    private Goods.Look piece(RigDef.Part part) {
        Goods.Look cell = part.goods().of() == Goods.Of.CELL ? look(part.goods()) : null;
        return cell == null ? piece() : cell;
    }
    private Goods.Look piece() { return piece == null ? Goods.UNKNOWN : piece; }
    private Goods.Look product() { return product == null ? piece() : product; }

    /** The light of a part: {@code out[0..2]} its colour, {@code out[3]} the light it gives itself, 0..1. */
    public void light(RigDef.Part part, float[] out) {
        RigDef.Light l = part.light();
        out[0] = out[1] = out[2] = 1;
        out[3] = 0;
        Goods g = part.goods();
        if (g != null) {
            Goods.Look look = g.of() == Goods.Of.FLUID ? fluid : piece;
            out[3] = (float) Math.max(0.15 + 0.85 * g.glow(done, piece().food()), look == null ? 0 : look.shine());
            if (g.shaped()) return;
            if (look == null) for (int i = 0; i < 3; i++) out[i] = (g.plain() >> 16 - 8 * i & 255) / 255f;
            else g.color(look, g.of() == Goods.Of.FLUID ? look : product(), g.main(), done, out, 0);
            if (l != null) out[3] = Math.max(out[3], (float) (l.glow() * value(l.by())));
            if (part.show() == RigDef.Show.ALWAYS) {   // it stays in sight when the machine rests, so it goes back to the colour it has in the chunk mesh
                double real = value(RigDef.By.RUN);
                for (int i = 0; i < 3; i++) out[i] += (float) (((g.plain() >> 16 - 8 * i & 255) / 255.0 - out[i]) * (1 - real));
                out[3] *= (float) real;
            }
            return;
        }
        if (l == null) return;
        double x = Math.clamp((value(l.by()) - l.from()) / (l.to() - l.from()), 0, 1);
        if (l.by() == RigDef.By.FAULT) {
            // The lamp: amber blinks when the way out is blocked, red breathes when there is no power.
            boolean blocked = fault == Fault.BLOCKED;
            double b = blocked ? faultSince % 1 < 0.5 ? 1 : 0.18 : 0.55 + 0.45 * Math.cos(Math.TAU * faultSince / 3);
            int c = blocked ? 0xFFB238 : 0xE8493C;
            for (int i = 0; i < 3; i++) out[i] = (float) ((c >> 16 - 8 * i & 255) / 255.0 * b);
            out[3] = 1;
            return;
        }
        double shine = x;
        if (l.beat() != 0) {
            double b = l.curve().at(clock * l.beat());
            shine = x * (l.floor() + (1 - l.floor()) * b);
        }
        if (l.ramp() != null) {
            ramp(l.ramp(), shine, out);
            out[3] = (float) (l.glow() * Math.min(1, shine * 1.6));
        } else {
            out[3] = (float) (l.glow() * shine);
        }
    }

    /** The colour of a ramp at {@code x} (0..1). */
    public static void ramp(int[] ramp, double x, float[] out) {
        double at = Math.clamp(x, 0, 1) * (ramp.length - 1);
        int i = Math.min(ramp.length - 2, (int) at);
        double f = at - i;
        for (int k = 0; k < 3; k++) {
            int s = 16 - 8 * k;
            out[k] = (float) (((ramp[i] >> s & 255) * (1 - f) + (ramp[i + 1] >> s & 255) * f) / 255);
        }
    }

    // ------------------------------------------------------------------ 3 x 4 matrices, the new one first

    private static void identity(float[] m) {
        java.util.Arrays.fill(m, 0);
        m[0] = m[5] = m[10] = 1;
    }

    private static void move(float[] m, int axis, double by) { m[axis * 4 + 3] += (float) by; }

    private static void turn(float[] m, int axis, double angle, float px, float py, float pz) {
        float c = (float) Math.cos(angle), s = (float) Math.sin(angle);
        int a = (axis + 1) % 3 * 4, b = (axis + 2) % 3 * 4;
        float pa = axis == 0 ? py : axis == 1 ? pz : px, pb = axis == 0 ? pz : axis == 1 ? px : py;
        for (int i = 0; i < 4; i++) {
            float u = m[a + i] - (i == 3 ? pa : 0), v = m[b + i] - (i == 3 ? pb : 0);
            m[a + i] = c * u - s * v + (i == 3 ? pa : 0);
            m[b + i] = s * u + c * v + (i == 3 ? pb : 0);
        }
    }

    private static void grow(float[] m, int axis, double by, float px, float py, float pz) {
        float p = axis == 0 ? px : axis == 1 ? py : pz;
        int r = axis * 4;
        for (int i = 0; i < 4; i++) m[r + i] = (float) ((m[r + i] - (i == 3 ? p : 0)) * by) + (i == 3 ? p : 0);
    }
}
