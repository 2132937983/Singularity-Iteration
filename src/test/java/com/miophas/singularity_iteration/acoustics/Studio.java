// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.acoustics;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.miophas.singularity_iteration.common.client.acoustics.dsp.Dsp;
import com.miophas.singularity_iteration.common.client.acoustics.dsp.Mixer;
import com.miophas.singularity_iteration.common.client.acoustics.dsp.Sample;
import com.miophas.singularity_iteration.common.client.acoustics.dsp.Speakers;
import com.miophas.singularity_iteration.common.client.acoustics.field.Route;
import com.miophas.singularity_iteration.common.client.acoustics.model.Emitter;
import com.miophas.singularity_iteration.common.client.acoustics.model.Kinds;
import com.miophas.singularity_iteration.common.client.acoustics.model.Machine;
import com.miophas.singularity_iteration.common.client.acoustics.model.Plant;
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
    static final double STEP = 0.05;
    private static final int BLOCKS = (int) Math.round(STEP * Dsp.RATE / Dsp.BLOCK);

    final Kinds kinds = new Kinds();
    final Plant plant = new Plant(this);
    final Mixer mixer = new Mixer();
    final Building building;
    double x, y, z, yaw;
    private int px = Integer.MIN_VALUE, py, pz;
    private double searched = -1, time;
    boolean changed = true;
    /** Seconds until the recordings of single sounds are read. */
    double reading;
    long mixing, blocks;

    private static JsonObject events;
    private static final Map<String, Sample> SAMPLES = new HashMap<>();

    Studio(Building building) throws IOException {
        this.building = building;
        kinds.add("mio_icif", JsonParser.parseString(Files.readString(ASSETS.resolve("acoustics/machines.json"))).getAsJsonObject());
        if (events == null) events = JsonParser.parseString(Files.readString(ASSETS.resolve("sounds.json"))).getAsJsonObject();
    }

    @Override
    public Sample sample(String sound, long pick) {
        if (reading > 0 && !kinds.loops().contains(sound)) return null;
        String name = file(sound, pick);
        boolean loop = kinds.loops().contains(sound);
        return SAMPLES.computeIfAbsent(name, n -> load(n, loop));
    }

    String file(String sound, long pick) {
        var files = events.getAsJsonObject(sound.substring(sound.indexOf(':') + 1)).getAsJsonArray("sounds");
        var file = files.get((int) Math.floorMod(pick, (long) files.size()));
        return file.isJsonObject() ? file.getAsJsonObject().get("name").getAsString() : file.getAsString();
    }

    static Sample load(String name, boolean loop) {
        try (var in = Files.newInputStream(ASSETS.resolve("sounds/" + name.substring(name.indexOf(':') + 1) + ".ogg")); var stream = new JOrbisAudioStream(in)) {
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

    Studio stand(double x, double y, double z, double yaw) {
        this.x = x; this.y = y; this.z = z; this.yaw = yaw;
        return this;
    }

    /** One twentieth of a second. {@code out} gets the loudspeakers, one block after the other. */
    void step(List<float[][]> out) {
        int bx = (int) Math.floor(x), by = (int) Math.floor(y), bz = (int) Math.floor(z);
        boolean fresh = plant.emitters().stream().anyMatch(e -> !e.routed);
        if (fresh || (changed || bx != px || by != py || bz != pz) && time - searched >= 0.12) {
            building.listen(x, y, z);
            List<Emitter> emitters = List.copyOf(plant.emitters());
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
            if (building.field.survey(places, weights, routes)) plant.rooms().there().set(building.field.there);
            plant.rooms().here().set(building.field.here);
            for (int i = 0; i < routes.length; i++) {
                emitters.get(i).route.set(routes[i]);
                emitters.get(i).routed = true;
            }
            px = bx; py = by; pz = bz;
            searched = time;
            changed = false;
        }
        for (Machine machine : List.copyOf(plant.machines())) plant.report(machine.key, machine.kind, machine.x, machine.y, machine.z);
        var frame = mixer.frame();
        plant.tick(STEP, x, y, z, Math.cos(yaw), 0, Math.sin(yaw), 0, frame);
        mixer.submit(frame);
        for (int i = 0; i < BLOCKS; i++) {
            float[][] block = new float[Speakers.COUNT][Dsp.BLOCK];
            long from = System.nanoTime();
            mixer.render(block);
            mixing += System.nanoTime() - from;
            blocks++;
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
