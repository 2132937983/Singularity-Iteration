// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine.rig;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 0.1.11.456 (PROJECT GENESIS): what moves, glows and smokes on a machine, as written in its model file ({@code "rig"}; made by
 * {@code tools/forge}, see {@code docs/design/industry.md}). Numbers only: no class of the game is needed to read it or to move
 * it, so the offline pictures move by the same code.
 *
 * @param up     seconds to full speed
 * @param down   seconds of the run down
 * @param warm   seconds to working heat
 * @param cool   seconds back to cold
 * @param period strokes of the clock after which every part stands as at rest again; 0 when nothing turns
 * @param free   0.1.11.476: it turns by itself, so what the machine has to do does not change its pace (a flywheel)
 */
public record RigDef(double up, double down, double warm, double cool, double period, List<Part> parts, List<Air> air, boolean free) {
    public RigDef(double up, double down, double warm, double cool, double period, List<Part> parts, List<Air> air) {
        this(up, down, warm, cool, period, parts, air, false);
    }


    /** What drives a value. */
    public enum By { RUN, SPEED, LOAD, HEAT, FLOW, LEVEL, FAULT }

    /** When a part is drawn. */
    public enum Show { ALWAYS, RUN, STILL, SLOW, FAST, HOT, FAULT, LEVEL }

    public enum Do { SPIN, SLIDE, SWING, NEEDLE, GROW, TILT, SHAKE }

    /**
     * One movement about the pivot of the part.
     *
     * @param axis   0 x, 1 y, 2 z
     * @param rate   strokes or turns a second at full work; negative turns the other way
     * @param phase  offset in strokes
     * @param amount pixels of a slide or shake, degrees of a swing or tilt, turns of a spin in one stroke
     * @param from   degrees of a needle, or the scale of a part that grows
     * @param at     a pivot of its own, or null: that of the part (a planet turns about itself and about the sun)
     */
    public record Move(Do what, int axis, Curve curve, double rate, double phase, double amount, double from, double to, By by, float[] at) {}

    /**
     * How a part shines: {@code glow} is the light of its own (0 none, 1 full), as much as {@code by} says; a {@code ramp} colours it from
     * cold to hot; {@code beat} makes it swell with that many strokes a second; it goes from dark to bright while the value goes
     * from {@code from} to {@code to}.
     */
    public record Light(double glow, By by, int[] ramp, double beat, Curve curve, double floor, double from, double to) {}

    /**
     * A piece that moves or glows by itself.
     *
     * @param side   the face whose recess it stands in (0 down .. 5 east, as the game counts them), -1 when it stands free
     * @param detail left out from a distance
     * @param still  also part of the chunk mesh, as it stands at rest
     * @param goods  null, or: it takes the look of what the machine works on
     */
    public record Part(String name, int side, float px, float py, float pz, Move[] moves, Light light, Show show, boolean detail, boolean still, Goods goods, JsonArray elements) {
        /** It is drawn with one of the shapes that all machines share. */
        public boolean shaped() { return goods != null && goods.shaped(); }
    }

    static final List<String> SIDES = List.of("down", "up", "north", "south", "west", "east");

    /** What leaves the machine: puffs a second at full work from a box on it (pixels) in a direction, or one swarm on each beat. */
    public record Air(String kind, float[] from, float[] to, float[] way, double rate, By by, double beat, double at) {}

    public boolean shows(Show what) {
        for (Part part : parts) if (part.show() == what) return true;
        return false;
    }

    private static final RigDef EMPTY = new RigDef(1, 2, 5, 12, 0, List.of(), List.of());

    public static RigDef parse(JsonObject o) {
        if (o == null) return EMPTY;
        JsonObject spin = o.has("spin") ? o.getAsJsonObject("spin") : new JsonObject();
        List<Part> parts = new ArrayList<>();
        if (o.has("parts")) for (JsonElement e : o.getAsJsonArray("parts")) parts.add(part(e.getAsJsonObject()));
        List<Air> air = new ArrayList<>();
        if (o.has("air")) for (JsonElement e : o.getAsJsonArray("air")) {
            JsonObject a = e.getAsJsonObject();
            air.add(new Air(a.get("kind").getAsString(), floats(a, "from"), a.has("to") ? floats(a, "to") : floats(a, "from"), floats(a, "way"),
                num(a, "rate", 1), by(a, By.LOAD), num(a, "beat", 0), num(a, "at", 0)));
        }
        return new RigDef(num(spin, "up", 1.2), num(spin, "down", 2.4), num(spin, "warm", 6), num(spin, "cool", 14), num(o, "period", 0), List.copyOf(parts), List.copyOf(air),
            spin.has("free") && spin.get("free").getAsBoolean());
    }

    private static Part part(JsonObject o) {
        float[] pivot = o.has("pivot") ? floats(o, "pivot") : new float[] {8, 8, 8};
        JsonArray list = o.has("moves") ? o.getAsJsonArray("moves") : new JsonArray();
        Move[] moves = new Move[list.size()];
        for (int i = 0; i < moves.length; i++) {
            JsonObject m = list.get(i).getAsJsonObject();
            Do what = Do.valueOf(m.get("do").getAsString().toUpperCase(Locale.ROOT));
            Curve curve = m.has("curve") ? Curve.of(m.get("curve").getAsString()) : what == Do.SPIN ? Curve.LINE : Curve.WAVE;
            moves[i] = new Move(what, m.has("axis") ? "xyz".indexOf(m.get("axis").getAsString()) : 1, curve, num(m, "rate", 0), num(m, "phase", 0),
                num(m, "amount", 1), num(m, "from", 0), num(m, "to", 1), by(m, By.SPEED), m.has("pivot") ? floats(m, "pivot") : null);
        }
        Light light = null;
        if (o.has("light")) {
            JsonObject l = o.getAsJsonObject("light");
            int[] ramp = null;
            if (l.has("ramp")) {
                JsonArray r = l.getAsJsonArray("ramp");
                ramp = new int[r.size()];
                for (int i = 0; i < ramp.length; i++) ramp[i] = Integer.parseInt(r.get(i).getAsString(), 16);
            }
            light = new Light(num(l, "glow", 1), by(l, By.RUN), ramp, num(l, "beat", 0), l.has("curve") ? Curve.of(l.get("curve").getAsString()) : Curve.SINE, num(l, "floor", 0),
                num(l, "from", 0), num(l, "to", 1));
        }
        Show show = o.has("show") ? Show.valueOf(o.get("show").getAsString().toUpperCase(Locale.ROOT)) : Show.ALWAYS;
        String side = o.has("side") ? o.get("side").getAsString() : "north";
        return new Part(o.get("name").getAsString(), SIDES.indexOf(side), pivot[0], pivot[1], pivot[2], moves, light, show, o.has("detail") && o.get("detail").getAsBoolean(),
            show != Show.FAULT && show != Show.LEVEL && (!o.has("still") || o.get("still").getAsBoolean()), o.has("goods") ? Goods.parse(o.getAsJsonObject("goods")) : null,
            o.has("elements") ? o.getAsJsonArray("elements") : new JsonArray());
    }

    private static By by(JsonObject o, By otherwise) { return o.has("by") ? By.valueOf(o.get("by").getAsString().toUpperCase(Locale.ROOT)) : otherwise; }
    private static double num(JsonObject o, String key, double otherwise) { return o.has(key) ? o.get(key).getAsDouble() : otherwise; }

    static float[] floats(JsonObject o, String key) {
        JsonArray a = o.getAsJsonArray(key);
        float[] f = new float[a.size()];
        for (int i = 0; i < f.length; i++) f[i] = a.get(i).getAsFloat();
        return f;
    }
}
