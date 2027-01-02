import static com.miophas.singularity_iteration.common.bastion.cube.Cell.*;

import com.miophas.singularity_iteration.common.bastion.cube.*;
import java.util.*;
import com.miophas.singularity_iteration.common.advent.Curve;

/** The places of BASTION IV: {@code run.sh java Yard NAME ...}. */
final class Scenes {
    private Scenes() { }
    static final int S = SHELL, F = FRAME, D = DECK;
    static int lamp(int face) { return Cell.of(LAMP, face); }

    /** A door in a frame, a door nobody sees in a plain wall, a hatch in the floor. */
    static void doors() {
        Yard y = new Yard(-4, -4, -8, 22, 10, 12);
        y.fill(Yard.GRASS, -4, -4, -8, 22, 0, 12);
        y.cube(D, 0, -1, -4, 18, 0, 6);
        y.cube(S, 0, 0, 0, 18, 5, 1).cube(F, 0, 5, 0, 18, 6, 1);
        y.cube(F, 3, 0, 0, 4, 4, 1).cube(F, 8, 0, 0, 9, 4, 1).cube(F, 3, 3, 0, 9, 4, 1);
        y.opening(4, 0, 0, 2, 0, 4, 3, Yard.stroke(.2F, 20, 2.6F));
        y.opening(12, 0, 0, 2, 0, 3, 3, Yard.stroke(.2F, 20, 3.1F));
        y.man(6, 0, 3.5F, 200);
        Yard.Cam c = Yard.cam(9.5, 2.4, 10.5, 9, 2.2, .5, 62);
        y.film("doors", Yard.pan(Yard.cam(10.6, 2.5, 9.6, 9, 2.1, .5, 62), Yard.cam(7.6, 2.0, 7.6, 8.4, 1.8, .5, 62), -.6F, 4.6F), -.6F, 4.6F);
        y.strip("doors", 2, c, 0, .5, .8, 1.3);
        y.strip("doors_near", 2, Yard.cam(5.2, 1.7, 3.4, 4.2, 1.5, .5, 70), .35, .5, .75, 1.3);
    }

    /** A wall of racks: shut, opening, open, and a rifle that is handed over. */
    static void racks() {
        Yard y = new Yard(-4, -2, -4, 16, 8, 12);
        y.fill(Yard.STONE, -4, -2, -4, 16, 8, 12).air(0, 0, 1, 12, 6, 11);
        y.cube(D, 0, -1, 0, 12, 0, 11).cube(S, 0, 0, 0, 12, 6, 1).cube(S, 0, 6, 0, 12, 7, 11);
        y.cube(lamp(DOWN), 2, 6, 3, 10, 7, 4).cube(lamp(DOWN), 2, 6, 8, 10, 7, 9);
        int r = Cell.of(RACK, SOUTH);
        y.cube(r, 2, 1, 0, 5, 4, 1).cube(r, 7, 1, 0, 10, 4, 1);
        String[][] gear = {{"electric_rifle:rifle", null, null}, {"plasma_launcher:rifle", "scanner:scanner", null}, {"quantum_saber:saber", null, null}, {"iridium_drill:drill", null, null}, {"chainsaw:chainsaw", "wrench:wrench", null}, {"nano_saber:saber", null, null}};
        for (int i = 0; i < 6; i++) {
            int x = i < 3 ? 2 : 7, h = 1 + i % 3, at = i;
            y.rack(x, h, 0, gear[i], t -> opens(t, .2 + at % 3 * .1, 4.4 + at % 3 * .1, Rack.TICKS), i == 1 ? t -> (t - 1.5F) * 20 : null, 5.6F, 1.35F, 2.6F, 200);
        }
        y.man(5.6F, 0, 3.0F, 200);
        y.film("racks", Yard.pan(Yard.cam(7.6, 2.0, 8.6, 5.9, 2.1, .5, 58), Yard.cam(3.1, 2.1, 7.4, 5.0, 1.9, .5, 56), 0, 3.4F), -.6F, 5.8F);
        y.strip("racks", 2, Yard.cam(6, 1.9, 7.6, 6, 2.2, .5, 60), 0, .45, .6, 1.2);
        y.strip("racks_near", 2, Yard.cam(5.9, 2.1, 3.4, 3.6, 2.0, .2, 62), 1.2, 1.75, 2.1, 2.3);
    }

    /** Three bays: carbon is machined, quantum armour is measured, the best is not touched. */
    static void bay() {
        Yard y = new Yard(-4, -2, -4, 16, 8, 8);
        y.fill(Yard.STONE, -4, -2, -4, 16, 8, 8).air(0, 0, 0, 12, 6, 8);
        y.cube(D, 0, -1, 0, 12, 0, 8).cube(S, 0, 0, -1, 12, 6, 0).cube(S, 0, 6, 0, 12, 7, 8).cube(lamp(DOWN), 1, 6, 2, 11, 7, 3).cube(lamp(DOWN), 1, 6, 5, 11, 7, 6);
        String[] kind = {"nano", "quantum", "eclipse"};
        for (int i = 0; i < 3; i++) {
            int x = i * 4 + 1;
            y.cube(Cell.of(BAY, UP), x, 0, 2);
            y.berth(x + .5F, 1, 2.5F, 0, kind[i], i, 0, Berth.State.EMPTY, .2, Berth.State.AWAIT, 1, Berth.State.HOLD, 2, Berth.State.SCAN, 4, Berth.State.TEND, 7, Berth.State.READY, 8, Berth.State.EMPTY);
        }
        y.film("bay", Yard.pan(Yard.cam(6.9, 2.4, 7.8, 5.6, 1.75, 2.4, 74), Yard.cam(4.3, 2.2, 7.6, 5.4, 1.75, 2.4, 72), 0, 9), 0, 9.4F);
        y.strip("bay", 3, Yard.cam(5.5, 2.3, 7.6, 5.5, 1.9, 2.4, 62), 0, .9, 1.35, 3, 5.2, 7.8);
        y.strip("bay_near", 2, Yard.cam(3.9, 2.6, 5.4, 1.7, 2.0, 2.5, 50), 1.4, 4.4, 5.0, 5.9);
    }
    /** The Armory by itself: a block, its roof, the units under it, a helmet and a breastplate that come out. */
    static void vault() {
        Yard y = new Yard(-4, -2, -4, 12, 8, 8);
        y.fill(Yard.GRASS, -4, -2, -4, 12, 0, 8);
        y.vault(3, 0, 1, SOUTH, t -> t < 5 ? Math.max(0, Math.min(1, (t - .3) * 20 / Vault.TICKS)) : Math.max(0, 1 - (t - 5) * 20 / Vault.TICKS));
        org.joml.Vector3f lo = new org.joml.Vector3f(-.45F, .55F, -.35F), hi = new org.joml.Vector3f(.45F, 1.4F, .35F);
        y.units(3.5F, 1, 1.5F, 0, new Yard.Beat(.35F, .35F, Vault.rest(), .25F), new Yard.Beat(.8F, 1.7F, Vault.holds(lo, hi), .6F), new Yard.Beat(3.9F, 4.8F, Vault.rest(), .4F));
        y.show((t, out) -> {
            if (t < 1.1F || t > 3.4F) return;
            float k = com.miophas.singularity_iteration.common.advent.Curve.glide(t, 1.1F, 1.9F), g = com.miophas.singularity_iteration.common.advent.Curve.glide(t, 2.4F, 3.4F);
            com.google.gson.JsonObject o = out.thing("suit_quantum", 3.5F + g * 2.2F, 1 + .55F * k - (1.5F * (.35F + .6F * k)) * .5F + .1F - .3F * g, 1.5F + g * 1.5F, 0);
            o.addProperty("size", .35F + .5875F * k); o.addProperty("free", 1); o.addProperty("only", "chest");
        });
        y.man(6.4F, 0, 3.6F, 240);
        Yard.Cam c = Yard.cam(5.4, 2.9, 5.0, 3.7, 1.25, 1.5, 55);
        y.film("vault", Yard.pan(Yard.cam(3.4, 2.5, 6.6, 4.5, 1.15, 1.8, 52), Yard.cam(2.2, 2.2, 5.9, 4.5, 1.25, 1.9, 52), 0, 6), -.4F, 6.2F);
        y.strip("vault", 3, c, 0, .6, .85, 1.3, 2.1, 4.4);
    }

    /** The Armory as it stands in a world: shut, somebody before it, at work. */
    static void table() {
        Yard y = new Yard(-4, -2, -4, 12, 8, 8);
        y.fill(Yard.GRASS, -4, -2, -4, 12, 0, 8);
        y.vault(3, 0, 1, SOUTH, t -> Math.max(0, Math.min(1, (t - .3) * 20 / Vault.TICKS)));
        org.joml.Vector3f lo = new org.joml.Vector3f(-.36F, .3F, -.36F), hi = new org.joml.Vector3f(.36F, 1.26F, .36F);
        y.units(3.5F, 1, 1.5F, 0, new Yard.Beat(.35F, .35F, Vault.rest(), .25F), new Yard.Beat(.8F, 1.4F, Vault.holds(lo, hi), .6F), new Yard.Beat(2.4F, 3F, Vault.scans(lo, hi, .8F, 3.5F), 1));
        y.show((t, out) -> {
            if (t < 1.2F) return;
            com.google.gson.JsonObject o = out.thing("suit_quantum", 3.5F, 1.31F, 1.5F, 25);
            o.addProperty("size", .42F); o.addProperty("free", 1);
        });
        y.man(5.6F, 0, 3.4F, 230);
        y.strip("table", 3, Yard.cam(4.6, 2.3, 4.2, 3.55, 1.1, 1.5, 48), 0, .7, 3.2);
    }

    /** A wall, and what is behind it: a bay, two racks, a light. Nobody sees it while it is shut. */
    static void hide() {
        Yard y = new Yard(-4, -3, -6, 15, 7, 12);
        y.fill(Yard.STONE, -4, -3, -6, 15, 7, 12).air(0, 0, 1, 11, 5, 11);
        y.cube(D, 0, -1, 1, 11, 0, 11).cube(S, 0, 0, 0, 11, 5, 1).cube(S, 0, 5, 0, 11, 6, 11).cube(lamp(DOWN), 2, 5, 5, 9, 6, 6);
        y.cube(S, 2, -1, -3, 9, 4, 0).air(3, 0, -2, 8, 3, 0).cube(D, 3, -1, -2, 8, 0, 1);      // the room behind
        y.cube(lamp(DOWN), 4, 3, -1, 7, 4, 0);
        y.cube(Cell.of(BAY, UP), 5, -1, -1);
        int r = Cell.of(RACK, SOUTH);
        y.cube(r, 3, 1, -3, 5, 3, -2).cube(r, 6, 1, -3, 8, 3, -2);
        y.opening(3, 0, 0, 2, 0, 5, 3, Yard.stroke(.3F, 22, 7.6F));
        y.berth(5.5F, 0, -.5F, 0, "quantum", 1, 0, Berth.State.EMPTY, .1, Berth.State.HOLD, 1.9, Berth.State.SCAN, 3.4, Berth.State.TEND, 5, Berth.State.READY, 6.8, Berth.State.HOLD);
        String[][] gear = {{"electric_rifle:rifle", null}, {"quantum_saber:saber", null}, {"plasma_gun:rifle", null}, {"scanner:scanner", "wrench:wrench"}};
        for (int i = 0; i < 4; i++) { int at = i; y.rack(i < 2 ? 3 : 6, 1 + i % 2, -3, gear[i], t -> opens(t, 1.2 + at % 2 * .12, 6.7 + at % 2 * .1, Rack.TICKS), null, 0, 0, 0, 0); }
        y.man(9.3F, 0, 3.2F, 150);
        y.film("hide", Yard.pan(Yard.cam(7.8, 1.9, 7.2, 5.4, 1.5, -.3, 62), Yard.cam(6.6, 1.8, 4.6, 5.3, 1.3, -1, 62), .2F, 4), -.8F, 9.4F);
        y.strip("hide", 3, Yard.cam(7.6, 1.9, 6.6, 5.3, 1.45, -.5, 62), 0, .8, 1.15, 1.7, 2.6, 5.6);
    }

    /** Wingmen on a wall: one is home, one comes, one leaves. */
    static void dock() {
        Yard y = new Yard(-4, -2, -4, 20, 12, 14);
        y.fill(Yard.STONE, -4, -2, -4, 20, 12, 14).air(0, 0, 1, 16, 9, 13);
        y.cube(D, 0, -1, 0, 16, 0, 13).cube(S, 0, 0, 0, 16, 9, 1).cube(S, 0, 9, 0, 16, 10, 13).cube(lamp(DOWN), 2, 9, 4, 14, 10, 5).cube(lamp(DOWN), 2, 9, 9, 14, 10, 10);
        for (int i = 0; i < 5; i++) y.cube(F, i * 3 + 1, 0, 0, i * 3 + 2, 9, 1);
        for (int j = 0; j < 2; j++) for (int i = 0; i < 4; i++) {
            int x = i * 3 + 2, h = 2 + j * 4;
            y.cube(Cell.of(BAY, SOUTH), x, h, 0);
            int k = i + j * 4;
            Object[] when = k == 1 ? new Object[]{0, Berth.State.HOLD, .8, Berth.State.READY, 2.4, Berth.State.EMPTY} : k == 6 ? new Object[]{0, Berth.State.EMPTY, .2, Berth.State.AWAIT, 2, Berth.State.HOLD, 2.8, Berth.State.SCAN} : k == 2 || k == 4 ? new Object[]{0, Berth.State.TEND} : k == 5 ? new Object[]{0, Berth.State.EMPTY} : new Object[]{0, Berth.State.HOLD};
            if (k == 1 || k == 6) {
                y.berth(true, x + .5F, h + .5F, 1, 0, null, 1, when);
                float fx = x + .5F, fy = h + .5F - Berth.BELOW + Berth.FLOATS;
                y.show((t, out) -> {
                    float a = k == 1 ? Curve.glide(t, 1.2F, 2.6F) : 1 - Curve.glide(t, .4F, 2F);
                    if (k == 1 && a >= 1) return;      // it is out of the room
                    out.suit("quantum", fx + (k == 1 ? Yard.FPS > 0 ? -2.5F : 3.5F : 4.5F) * a * a, fy + (k == 1 ? 1.2F : 0) * a, 1 + Berth.REACH + (k == 1 && Yard.FPS > 0 ? 13 : 7F) * a, k == 1 ? 30 * a : -35 * a);
                });
            } else y.berth(true, x + .5F, h + .5F, 1, 0, k == 5 ? null : "quantum", 1, when);
        }
        y.film("dock", Yard.pan(Yard.cam(13.4, 3.2, 12.0, 6.8, 3.9, 0, 62), Yard.cam(11.0, 3.6, 10.6, 7.2, 4.1, 0, 62), 0, 4), 0, 5.2F);
        y.strip("dock", 2, Yard.cam(12.6, 3.2, 12.4, 6.6, 3.9, 0, 62), 0, 1.5, 2.1, 3.3);
    }

    /** A lift that is nothing but two floors in frames. */
    static void lift() {
        Yard y = new Yard(-3, -8, -4, 16, 8, 12);
        y.fill(Yard.STONE, -3, -8, -4, 16, 0, 12).air(0, -6, 0, 12, -1, 11);
        y.cube(D, 0, -7, 0, 12, -6, 11).cube(S, 0, -7, -1, 12, 4, 0).cube(S, -1, -7, -1, 0, 4, 11).cube(D, 0, -1, 0, 12, 0, 11).cube(lamp(DOWN), 1, -1, 7, 11, 0, 8);
        y.cube(F, 3, -7, 1, 8, -6, 6).cube(D, 4, -7, 2, 7, -6, 5).cube(F, 3, -1, 1, 8, 0, 6).cube(D, 4, -1, 2, 7, 0, 5);
        for (int i = 0; i < 4; i++) y.cube(F, i % 2 == 0 ? 3 : 7, -6, i < 2 ? 1 : 5, i % 2 == 0 ? 4 : 8, -1, i < 2 ? 2 : 6);
        java.util.function.DoubleUnaryOperator up = t -> Curve.glide((float) t, .8F, 2.4F) * (1 - Curve.glide((float) t, 3.8F, 5.4F));
        y.lift(4, -7, 2, 3, 3, -1, up, t -> Curve.glide((float) t, .6F, 1.3F) * (1 - Curve.glide((float) t, 4.9F, 5.6F)));
        y.show((t, out) -> out.suit("nano", 5.5F, -6 + 6 * (float) up.applyAsDouble(t), 3.5F, 20));
        y.film("lift", Yard.pan(Yard.cam(10.4, -2.6, 16.6, 5.6, -3.0, 3, 50), Yard.cam(9.6, .6, 16.0, 5.6, -1.9, 3, 50), .6F, 2.8F), -.2F, 6.4F, new float[]{2, 6, 1});      // cut open before the shaft
        y.strip("lift", 2, Yard.cam(9.6, 3.4, 10.4, 5.4, -1.8, 3.2, 68), 0, 1.2, 1.7, 2.6);
    }

    /** 0 until from, then open, and shut again from back on. */
    private static double opens(double t, double from, double back, double ticks) { return Math.max(0, Math.min(1, Math.min((t - from) * 20 / ticks, 1 - (t - back) * 20 / ticks))); }

    private static float up(double t, double from, double to) { return Curve.glide((float) t, (float) from, (float) to); }

    /** The whole base: it sleeps; somebody comes; it wakes; suits are made ready; the roof opens, the deck goes up and the Wingmen with it; they come back; it sleeps again. */
    static Yard camp(boolean roofless) {
        Works.Plan p = Works.of("base");
        Yard y = new Yard(-10, -3, -8, 36, 24, 44);
        y.fill(Yard.GRASS, -10, -3, -8, 36, 0, 44);
        Map<Opening, int[]> doors = y.works(p, 0, -p.low(), 0);
        final int m = 12, c = 16;
        for (Map.Entry<Opening, int[]> e : doors.entrySet()) {
            Opening o = e.getKey();
            if (o.normal() == 1) continue;      // the lift
            double at = o.normal() == 2 ? o.z() > 20 ? .6 : 99 : 2.2 + (26 - o.z()) * .05, back = o.normal() == 2 ? 13 : 11.6;
            float n = o.ticks() / 20;
            y.moves(o, t -> t < back ? Math.max(0, Math.min(1, (t - at) / n)) : Math.max(0, 1 - (t - back) / n));
        }
        // the deck and the roof
        y.lift(10, -1, 14, 5, 5, 11, t -> up(t, 6.6, 8.6) * (1 - up(t, 10.4, 11.6)), t -> up(t, 5.8, 6.8) * (1 - up(t, 11.4, 12.4)));
        // the lamps wake in waves from the gate
        y.show(new Yard.Show() {
            int wave(float t) { return t < 1.2F ? 0 : t > 13.2F ? 0 : Math.min(7, 1 + (int) ((t - 1.2F) / .18F)); }
            @Override public int phase(float t) { return wave(t); }
            @Override public void blocks(int phase, Yard.Cells k) { for (int[] l : Works.find(p, LAMP)) if ((28 - l[2]) / 4 >= phase) k.set(l[0], l[1] - 2, l[2], v -> Cell.rests(v)); }
            @Override public void live(float t, Yard.Live out) { }
        });
        String[] kind = {"nano", "quantum", "eclipse"};
        int i = 0;
        for (int[] b : Works.find(p, BAY)) {
            int f = Cell.face(b[3]), k = i++;
            float s = (26 - b[2]) * .05F;
            if (f == UP) {
                float yaw = b[0] < 12 ? 90 : -90;
                y.berth(b[0] + .5F, b[1] - 1, b[2] + .5F, yaw, kind[k % 3], k % 3, 0, Berth.State.HOLD, 2.6 + s, Berth.State.SCAN, 4 + s, Berth.State.TEND, 6.6 + s * .3, Berth.State.READY, 11, Berth.State.HOLD);
            } else {
                boolean left = f == EAST;
                float yaw = left ? 90 : -90, x = b[0] + (left ? 1 : 0), hy = b[1] - 1.5F, z = b[2] + .5F, off = 7.1F + k % 7 * .22F, in = 9.8F + k % 7 * .22F;
                y.berth(true, x, hy, z, yaw, null, 1, 0, Berth.State.HOLD, off - .7, Berth.State.READY, off + .6, Berth.State.EMPTY, in - .4, Berth.State.AWAIT, in + .9, Berth.State.HOLD);
                float d = left ? 1 : -1, x0 = x + d * Berth.REACH, y0 = hy - Berth.BELOW + Berth.FLOATS;
                y.show((t, out) -> {
                    float a = up(t, off, off + 1.5) * (1 - up(t, in - .7, in + .8)), q = Math.min(1, a * 1.7F), r = Math.max(0, a * 1.7F - .7F);
                    float gx = m + .5F - d * (k % 3) * .8F, gz = c + .5F + (k % 5 - 2) * .9F;
                    if (a < .995F) out.suit("quantum", x0 + (gx - x0) * Curve.glide(q), y0 + 1.4F * Curve.glide(q) + 11 * r * r, z + (gz - z) * Curve.glide(q), yaw);
                });
            }
        }
        for (int[] r : Works.find(p, RACK)) { int[] q = Rack.row(y.field, r[0], r[1] - 2, r[2]); if (q[0] > 0) continue; String[] w = new String[q[0] + q[1] + 1]; String[] all = {"electric_rifle:rifle", "quantum_saber:saber", "plasma_gun:rifle", "iridium_drill:drill", "nano_saber:saber", "chainsaw:chainsaw", "tactical_rifle:rifle"}; w[0] = all[(r[0] * 5 + r[1] * 3 + r[2]) % 7]; if (w.length > 2) w[2] = all[(r[0] + r[1] * 2 + r[2]) % 7]; double at = 3 + (26 - r[2]) * .05 + r[1] * .1; y.rack(r[0], r[1] - 2, r[2], w, t -> t < 11.4 ? Math.max(0, Math.min(1, (t - at) * 20 / Rack.TICKS)) : Math.max(0, 1 - (t - 11.4) * 20 / Rack.TICKS), null, 0, 0, 0, 0); }
        y.show((t, out) -> {      // the one it is all for
            float w = up(t, .4, 2.4), b = up(t, 4.6, 6), h = 12 * up(t, 6.6, 8.6) * (1 - up(t, 10.4, 11.6)), z = 32 - 7 * w - 8.5F * b;
            if (t < 6.2F) out.man(m + .5F, 0, z, 180); else out.suit("quantum", m + .5F, h, z, 180);
        });
        return y;
    }
    static void camp() {
        Yard y = camp(false);
        Yard.Cam out = Yard.cam(-5, 9, 41, 12, 4.5, 14, 62), in = Yard.cam(12.5, 3.2, 26.4, 12.5, 4.6, 8, 78), up = Yard.cam(18.6, 8.2, 24.4, 9, 4.2, 9, 80);
        y.film("camp", t -> t < 1.6F ? out.to(Yard.cam(-2, 7.5, 40, 12, 4, 16, 62), up(t, -.6, 1.8)) : t < 5.4F ? Yard.cam(14.0, 2.5, 29, 12.3, 3.5, 8, 74).to(Yard.cam(14.4, 3.9, 27.6, 12.0, 3.5, 8, 74), up(t, 1.6, 4.4)) : t < 8.1F ? up.to(Yard.cam(18.2, 9.4, 23.4, 10, 6.6, 10, 80), up(t, 6.2, 8.1))
            : t < 10.6F ? out.to(Yard.cam(-6, 13, 40, 12, 9, 14, 62), up(t, 8.1, 9.6)) : in.to(Yard.cam(14.0, 2.7, 28.8, 12.3, 3.7, 8, 74), up(t, 11, 14)), -.6F, 14.4F);
        y.strip("camp_out", 2, Yard.cam(-5, 9, 41, 12, 4.5, 14, 62), 0, 8.4);
        y.strip("camp_in", 3, Yard.cam(12.5, 3.2, 26.4, 12.5, 4.6, 8, 78), .5, 2.3, 3.6, 5.6, 7.4, 8.8);
        y.strip("camp_up", 2, Yard.cam(18.6, 8.2, 24.4, 9, 4.2, 9, 80), .5, 5.0, 7.6, 8.3);
    }

    /** All ten, from outside. */
    static void ten() {
        List<java.awt.image.BufferedImage> all = new ArrayList<>();
        for (String id : Works.ALL) {
            Works.Plan p = Works.of(id);
            int w = p.wide(), d = p.deep(), h = p.high() - p.low();
            Yard y = new Yard(-8, -p.low() - 1, -8, w + 8, h + 8, d + 8);
            y.fill(Yard.GRASS, -8, -p.low() - 1, -8, w + 8, 0, d + 8);
            y.works(p, 0, -p.low(), 0);
            float s = Math.max(Math.max(w, d), h * 1.5F);
            y.man(w / 2F + 2, 0, d + 2, 180);
            all.add(y.shoot(0, Yard.cam(w / 2F + s * .62, h * .7 + s * .38, d + s * .62, w / 2F, h * .38, d / 2F, 50), id, true));
        }
        Yard.sheet("ten", 4, all);
    }
}
