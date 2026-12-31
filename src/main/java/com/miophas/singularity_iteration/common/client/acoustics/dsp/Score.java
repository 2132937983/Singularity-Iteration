// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.dsp;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;

/**
 * 0.1.11.452: a sound that is not recorded but worked out while it plays: what turns, what hums, what rushes, what strikes and what
 * grinds. A {@link Synth} performs it at the speed and under the load the machine has at that moment. A page of numbers takes the
 * place of half a minute of recording, never comes back to its beginning, and runs up and down as the machine does.
 *
 * <p>All levels are in dB against each other; how loud the whole is, is measured when it is loaded, as with a recording.
 *
 * @param wander how unevenly it turns, as a share of the speed
 * @param tones  what hums
 * @param bands  what rushes: noise through resonances
 * @param cycle  the stroke all of it follows, or null
 * @param rough  how all of the noise swells and falls together, or null
 * @param grains what strikes, rattles and grinds
 * @param top    Hz above which nothing is left (two poles each time {@code steep}), 0 for no limit
 * @param base   Hz below which nothing is left (two poles) at full speed, 0 for no limit
 * @param casing how strongly the resonances of the {@code bands} colour a tone that passes them on its way up, 0..1
 */
public record Score(double wander, Tone[] tones, Band[] bands, Cycle cycle, Rough rough, Grain[] grains, double top, int steep, double base, double casing) {
    public static final int TONES = 40, BANDS = 20, MODES = 24, GRAINS = 6;

    /**
     * @param hz     at full speed; {@code shaft}: goes with the speed, otherwise it is the grid that hums and stays
     * @param sway   dB of slow unsteadiness
     * @param load   dB that a nominal load adds against running idle
     * @param group  which curve of the {@link Cycle} it follows, -1 for none
     */
    public record Tone(double hz, double level, boolean shaft, double sway, double load, int group) {}

    /**
     * @param q      narrowness
     * @param track  how the frequency follows the speed: 0 a casing that stays, 1 a whistle of the blades
     * @param sway   dB of slow unsteadiness
     * @param load   dB that a nominal load adds
     * @param group  which curve of the {@link Cycle} it follows, -1 for none
     * @param give   how much of the {@link Rough} it takes part in, 1 is all of it
     */
    public record Band(double hz, double q, double level, double track, double sway, double load, int group, double give) {}

    /**
     * @param hz    strokes a second at full speed
     * @param even  how alike the strokes are: 1 like a clock, 0.8 with a fifth of difference
     * @param curves amplitude over one stroke, for each group, any number of points
     */
    public record Cycle(double hz, double even, float[][] curves) {}

    /**
     * What grinds, burns or boils never does it evenly, and all of its noise swells together: dB of the slow and of the quick
     * unsteadiness, and how quick each of them is.
     */
    public record Rough(double slow, double slowHz, double quick, double quickHz) {}

    /**
     * Many small blows on something that rings.
     *
     * @param rate   blows a second at full speed and nominal load
     * @param even   0 by chance, 1 regular
     * @param spread dB of difference between one blow and the next
     * @param level  dB of all the blows together, as steady sound
     * @param click  milliseconds the blow lasts: short is hard
     * @param at     place in the stroke 0..1 around which they fall, -1 for all the time
     * @param wide   share of the stroke in which they fall
     * @param load   dB that a nominal load adds; negative for what is only heard while little happens, as the drops in a pipe
     */
    public record Grain(double rate, double even, double spread, double level, double click, double at, double wide, double load, Mode[] modes) {}

    /** @param decay milliseconds until it has fallen by 60 dB */
    public record Mode(double hz, double decay, double level) {}

    /** The same with tones and strokes that fit into {@code seconds} a whole number of times. */
    Score round(double seconds) {
        Tone[] tones = this.tones.clone();
        for (int i = 0; i < tones.length; i++) {
            Tone t = tones[i];
            tones[i] = new Tone(Math.max(1, Math.rint(t.hz * seconds)) / seconds, t.level, t.shaft, t.sway, t.load, t.group);
        }
        Cycle c = cycle == null ? null : new Cycle(Math.max(1, Math.rint(cycle.hz * seconds)) / seconds, cycle.even, cycle.curves);
        return new Score(0, tones, bands, c, rough, grains, top, steep, base, casing);
    }

    /**
     * Reads one entry of {@code scores} in {@code assets/<namespace>/acoustics/scores.json}. Lists keep it short:
     * tones [Hz, dB, with the shaft 0|1, sway, load, curve], bands [Hz, q, dB, track, sway, load, curve, give], rough [dB, Hz, dB, Hz], modes [Hz, ms, dB]; what is
     * missing at the end is 0, a missing curve is none.
     */
    public static Score of(JsonObject json) {
        JsonArray list = list(json, "tones"), rows = list(json, "bands"), blows = list(json, "grains");
        Cycle cycle = null;
        if (json.has("cycle")) {
            JsonObject c = json.getAsJsonObject("cycle");
            JsonArray lines = list(c, "curves");
            float[][] curves = new float[lines.size()][];
            for (int i = 0; i < curves.length; i++) {
                JsonArray points = lines.get(i).getAsJsonArray();
                if (points.isEmpty()) throw new JsonParseException("empty curve");
                curves[i] = new float[points.size()];
                for (int j = 0; j < curves[i].length; j++) curves[i][j] = (float) within(points, j, 0, 0, 100);
            }
            cycle = new Cycle(value(c, "hz", 1, 0.02, 60), value(c, "even", 1, 0, 1), curves);
        }
        Tone[] tones = new Tone[Math.min(TONES, list.size())];
        for (int i = 0; i < tones.length; i++) {
            JsonArray a = list.get(i).getAsJsonArray();
            tones[i] = new Tone(within(a, 0, 0, 8, 20_000), number(a, 1, 0), number(a, 2, 0) != 0, within(a, 3, 0, 0, 12), within(a, 4, 0, -24, 24), group(a, 5, cycle));
        }
        Band[] bands = new Band[Math.min(BANDS, rows.size())];
        for (int i = 0; i < bands.length; i++) {
            JsonArray a = rows.get(i).getAsJsonArray();
            bands[i] = new Band(within(a, 0, 0, 12, 20_000), within(a, 1, 1, 0.2, 200), number(a, 2, 0), within(a, 3, 0, 0, 1.5), within(a, 4, 0, 0, 12), within(a, 5, 0, -24, 24), group(a, 6, cycle), within(a, 7, 1, 0, 3));
        }
        Grain[] grains = new Grain[Math.min(GRAINS, blows.size())];
        for (int i = 0; i < grains.length; i++) {
            JsonObject g = blows.get(i).getAsJsonObject();
            JsonArray ring = list(g, "modes");
            Mode[] modes = new Mode[ring.size()];
            for (int j = 0; j < modes.length; j++) {
                JsonArray a = ring.get(j).getAsJsonArray();
                modes[j] = new Mode(within(a, 0, 0, 20, 20_000), within(a, 1, 10, 0.5, 5000), number(a, 2, 0));
            }
            grains[i] = new Grain(value(g, "rate", 1, 0.02, 4000), value(g, "even", 0, 0, 1), value(g, "spread", 0, 0, 12), value(g, "level", 0, -120, 40), value(g, "click", 1, 0.02, 200),
                value(g, "at", -1, -1, 1), value(g, "wide", 1, 0.01, 1), value(g, "load", 0, -24, 24), modes);
        }
        JsonArray lid = list(json, "top"), uneven = list(json, "rough");
        Rough rough = uneven.isEmpty() ? null : new Rough(within(uneven, 0, 0, 0, 15), within(uneven, 1, 1, 0.05, 20), within(uneven, 2, 0, 0, 15), within(uneven, 3, 10, 0.5, 50));
        return new Score(value(json, "wander", 0, 0, 0.2), tones, bands, cycle, rough, grains, lid.isEmpty() ? 0 : within(lid, 0, 0, 50, 24_000), (int) Math.clamp(number(lid, 1, 2), 1, 3),
            value(json, "base", 0, 0, 8000), value(json, "casing", 0, 0, 1));
    }

    private static int group(JsonArray a, int i, Cycle cycle) {
        int group = (int) number(a, i, -1);
        return cycle == null || group < 0 || group >= cycle.curves().length ? -1 : group;
    }

    private static JsonArray list(JsonObject json, String name) { return json.has(name) ? json.getAsJsonArray(name) : new JsonArray(); }

    private static double number(JsonArray a, int i, double or) {
        double v = i < a.size() ? a.get(i).getAsDouble() : or;
        if (!Double.isFinite(v)) throw new JsonParseException("not a number");
        return v;
    }

    private static double within(JsonArray a, int i, double or, double least, double most) { return Math.clamp(number(a, i, or), least, most); }

    private static double value(JsonObject json, String name, double or, double least, double most) {
        double v = json.has(name) ? json.get(name).getAsDouble() : or;
        if (!Double.isFinite(v)) throw new JsonParseException(name + " is not a number");
        return Math.clamp(v, least, most);
    }
}
