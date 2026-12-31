// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.acoustics;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.miophas.singularity_iteration.common.client.acoustics.dsp.Dsp;
import com.miophas.singularity_iteration.common.client.acoustics.dsp.Mixer;
import com.miophas.singularity_iteration.common.client.acoustics.dsp.Sample;
import com.miophas.singularity_iteration.common.client.acoustics.dsp.Speakers;
import com.miophas.singularity_iteration.common.client.acoustics.field.Route;
import com.miophas.singularity_iteration.common.client.acoustics.model.Craft;
import com.miophas.singularity_iteration.common.client.acoustics.model.Cue;
import com.miophas.singularity_iteration.common.client.acoustics.model.Emitter;
import com.miophas.singularity_iteration.common.client.acoustics.model.Kinds;
import com.miophas.singularity_iteration.common.client.acoustics.model.Machine;
import com.miophas.singularity_iteration.common.client.acoustics.model.Plant;
import com.miophas.singularity_iteration.common.client.acoustics.model.Stage;
import java.io.IOException;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.sounds.JOrbisAudioStream;

/**
 * The machine acoustics without the game: the real mixer, the real field and the real recordings, with a walk through a
 * {@link Building} instead of a player. The tests measure its output; the demo writes it to files to listen to.
 */
final class Studio implements Plant.Library {
    static final Path ASSETS = Path.of("src/main/resources/assets/mio_icif");
    /** 0.1.11.452: the long recordings the scores and the short loops of the JAR were made of. */
    static final Path ORIGINALS = Path.of("src/studio/resources/assets/mio_icif");
    /** Plays the original recordings, as with the studio pack: the other side of every comparison. */
    boolean originals = Boolean.getBoolean("acoustics.originals");
    static final double STEP = 0.05;
    private static final int BLOCKS = (int) Math.round(STEP * Dsp.RATE / Dsp.BLOCK);

    final Kinds kinds = new Kinds();
    final Stage stage = new Stage(this);
    final Plant plant = stage.plant;
    /** Heard from inside the head, as in first person. */
    boolean inside = true;
    float machines = 1;
    final Mixer mixer = new Mixer();
    final Building building;
    double x, y, z, yaw;
    private int px = Integer.MIN_VALUE, py, pz;
    private double searched = -1, time;
    boolean changed = true;
    /** Seconds until the recordings of single sounds are read. */
    double reading;
    long mixing, blocks;
    /** Bytes that the mixer took from the heap after the first minute. */
    long allocated;
    private static final com.sun.management.ThreadMXBean THREADS = (com.sun.management.ThreadMXBean) java.lang.management.ManagementFactory.getThreadMXBean();
    private long[] each = new long[1 << 12];

    /** Milliseconds that this share of all blocks stays below. */
    double share(double part) {
        long[] sorted = java.util.Arrays.copyOf(each, (int) blocks);
        java.util.Arrays.sort(sorted);
        return sorted.length == 0 ? 0 : sorted[(int) Math.min(sorted.length - 1, part * sorted.length)] / 1e6;
    }
    private List<com.miophas.singularity_iteration.common.client.acoustics.dsp.Frame.Slot> last = List.of();
    private float[] gain;

    /** The voices of the last step, and how loud each bus was let through. */
    List<com.miophas.singularity_iteration.common.client.acoustics.dsp.Frame.Slot> last() { return last; }
    float gain(int bus) { return gain[bus]; }

    private static JsonObject events;
    private static final Map<String, Sample> SAMPLES = new HashMap<>();

    Studio(Building building) throws IOException {
        this.building = building;
        for (String file : new String[] {"machines", "crafts", "cues", "scores", "composed"}) kinds.add("mio_icif", JsonParser.parseString(Files.readString(ASSETS.resolve("acoustics/" + file + ".json"))).getAsJsonObject());
        if (events == null) events = JsonParser.parseString(Files.readString(ASSETS.resolve("sounds.json"))).getAsJsonObject();
    }

    @Override
    public Sample sample(String sound, long pick) {
        if (reading > 0 && !kinds.loops().contains(sound)) return null;
        String name = file(sound, pick);
        boolean loop = kinds.loops().contains(sound);
        if (name.equals("mio_icif:modelled")) {
            Kinds.Modelled how = kinds.modelled(sound);
            if (originals && how.recording() != null) return SAMPLES.computeIfAbsent("original " + how.recording(), n -> load(ORIGINALS, how.recording(), true));
            return SAMPLES.computeIfAbsent(sound, n -> Sample.of(n, how.score()));
        }
        return SAMPLES.computeIfAbsent((originals ? "original " : "") + (loop ? "loop " : "") + name, n -> load(originals ? ORIGINALS : ASSETS, name, loop));
    }

    /** Memory of everything read so far. */
    static long bytes() { return SAMPLES.values().stream().mapToLong(Sample::bytes).sum(); }

    String file(String sound, long pick) {
        var files = events.getAsJsonObject(sound.substring(sound.indexOf(':') + 1)).getAsJsonArray("sounds");
        var file = files.get((int) Math.floorMod(pick, (long) files.size()));
        return file.isJsonObject() ? file.getAsJsonObject().get("name").getAsString() : file.getAsString();
    }

    static Sample load(String name, boolean loop) { return load(ASSETS, name, loop); }

    static Sample load(Path assets, String name, boolean loop) {
        try (var in = Files.newInputStream(assets.resolve("sounds/" + name.substring(name.indexOf(':') + 1) + ".ogg")); var stream = new JOrbisAudioStream(in)) {
            var shorts = stream.readAll().order(ByteOrder.LITTLE_ENDIAN).asShortBuffer();
            short[] pcm = new short[shorts.remaining()];
            shorts.get(pcm);
            return new Sample(name, Sample.mono(pcm, stream.getFormat().getChannels()), (int) stream.getFormat().getSampleRate(), loop);
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    /** Puts a machine into the building; the returned object takes what a server would say. */
    Machine machine(String block, int x, int y, int z, boolean running) {
        building.set(x, y, z, building.palette.full(com.miophas.singularity_iteration.common.client.acoustics.field.Substance.CASING));
        Machine machine = plant.report(Building.key(x, y, z), kinds.of("mio_icif:" + block), x + 0.5, y + 0.5, z + 0.5);
        machine.running = running;
        changed = true;
        return machine;
    }

    /** A body in flight; to be called every step with its new place, as the game does. */
    Craft craft(long key, String kind, double x, double y, double z) {
        Craft craft = stage.craft(key, java.util.Objects.requireNonNull(kinds.craft("mio_icif:" + kind), kind), x, y, z);
        craft.running = true;
        return craft;
    }

    /** A sound of the game that plays once. */
    boolean play(String sound, double x, double y, double z, boolean own) { return play(sound, x, y, z, own, 1, 1); }

    boolean play(String sound, double x, double y, double z, boolean own, double volume, double pitch) {
        Cue cue = kinds.cue("mio_icif:" + sound);
        if (cue == null) throw new IllegalArgumentException("no cue for " + sound);
        return stage.play("mio_icif:" + sound, cue, x, y, z, volume, pitch, own);
    }

    Studio stand(double x, double y, double z, double yaw) {
        this.x = x; this.y = y; this.z = z; this.yaw = yaw;
        return this;
    }

    /** One twentieth of a second. {@code out} gets the loudspeakers, one block after the other. */
    void step(List<float[][]> out) {
        int bx = (int) Math.floor(x), by = (int) Math.floor(y), bz = (int) Math.floor(z);
        boolean all = (changed || bx != px || by != py || bz != pz) && time - searched >= 0.12;
        List<Emitter> emitters = stage.emitters(!all);
        if (all || !emitters.isEmpty()) {
            if (all) building.listen(x, y, z);
            Route[] routes = new Route[emitters.size()];
            double[] places = new double[routes.length * 3];
            float[] weights = new float[routes.length];
            for (int i = 0; i < routes.length; i++) {
                Emitter e = emitters.get(i);
                places[i * 3] = e.x;
                places[i * 3 + 1] = e.y;
                places[i * 3 + 2] = e.z;
                weights[i] = e instanceof Machine machine ? (float) Math.pow(10, machine.kind.level() / 10) : 0;
            }
            if (all) {
                if (building.field.survey(places, weights, routes)) stage.rooms().there().set(building.field.there);
                stage.rooms().here().set(building.field.here);
                px = bx; py = by; pz = bz;
                searched = time;
                changed = false;
            } else for (int i = 0; i < routes.length; i++) building.field.route(places[i * 3], places[i * 3 + 1], places[i * 3 + 2], routes[i] = new Route());
            for (int i = 0; i < routes.length; i++) {
                emitters.get(i).route.set(routes[i]);
                emitters.get(i).routed = true;
            }
        }
        for (Machine machine : List.copyOf(plant.machines())) plant.report(machine.key, machine.kind, machine.x, machine.y, machine.z);
        var frame = mixer.frame();
        frame.gain[Mixer.PLANT] = machines;
        frame.gain[Mixer.LIVE] = 1;
        stage.shots.around = mixer.around();
        stage.tick(STEP, x, y, z, Math.cos(yaw), 0, Math.sin(yaw), 0, inside, frame);
        last = java.util.stream.IntStream.range(0, frame.count()).mapToObj(frame::slot).toList();
        gain = frame.gain.clone();
        mixer.submit(frame);
        for (int i = 0; i < BLOCKS; i++) {
            float[][] block = new float[Speakers.COUNT][Dsp.BLOCK];
            long had = THREADS.getThreadAllocatedBytes(Thread.currentThread().threadId()), from = System.nanoTime();
            mixer.render(block);
            long took = System.nanoTime() - from;
            // The first call of the measure itself allocates; what the mixer takes shows after a while.
            if (blocks > 6000) allocated += THREADS.getThreadAllocatedBytes(Thread.currentThread().threadId()) - had;
            mixing += took;
            if (blocks == each.length) each = java.util.Arrays.copyOf(each, each.length * 2);
            each[(int) blocks++] = took;
            if (out != null) out.add(block);
        }
        time += STEP;
        reading -= STEP;
    }

    void run(double seconds, List<float[][]> out) { for (int i = 0; i < Math.round(seconds / STEP); i++) step(out); }

    /** Power per band of what the loudspeakers got, in dB, and the peak of their sum. */
    static double[] measure(List<float[][]> blocks) {
        double[] power = new double[4];
        float[] one = new float[3];
        float a = Dsp.pole(Dsp.LOW_HZ, Dsp.RATE), b = Dsp.pole(Dsp.HIGH_HZ, Dsp.RATE);
        for (int s = 0; s < Speakers.COUNT; s++) {
            float low = 0, top = 0;
            for (float[][] block : blocks)
                for (float v : block[s]) {
                    low += a * (v - low);
                    top += b * (v - top);
                    power[0] += low * low;
                    power[1] += (top - low) * (top - low);
                    power[2] += (v - top) * (v - top);
                }
        }
        double n = blocks.size() * (double) Dsp.BLOCK, peak = 0;
        for (float[][] block : blocks)
            for (int i = 0; i < Dsp.BLOCK; i++) {
                float sum = 0;
                for (float[] speaker : block) sum += speaker[i];
                peak = Math.max(peak, Math.abs(sum));
            }
        return new double[] {Dsp.powerDb(power[0] / n), Dsp.powerDb(power[1] / n), Dsp.powerDb(power[2] / n), Dsp.db(peak)};
    }
}
