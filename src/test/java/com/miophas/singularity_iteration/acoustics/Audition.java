// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.acoustics;

import com.miophas.singularity_iteration.common.client.acoustics.field.Substance;
import com.miophas.singularity_iteration.common.client.acoustics.model.Machine;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Listening without the game: {@code ./gradlew auditionAcoustics} writes these scenes to {@code build/acoustics/*.wav}. They use
 * the mixer, the search through the building and the recordings of the game; a new recording can be judged here before anybody
 * starts a client. {@code -Pscene=door} renders one of them; {@code -Pscene=recordings} lists what is found in each recording.
 */
public final class Audition {
    /** One moment on a walk: where the listener is at a time and which way it looks (degrees, 0 east, 90 south). */
    record Step(double time, double x, double y, double z, double yaw) {}

    static final double EAR = 2.62;
    final Studio studio;
    final List<Step> walk = new ArrayList<>();
    final List<Object[]> cues = new ArrayList<>();
    double seconds;

    Audition(Building building) throws IOException { studio = new Studio(building); }

    Audition walk(double time, double x, double y, double z, double yaw) { walk.add(new Step(time, x, y, z, yaw)); return this; }
    Audition at(double time, Runnable what) { cues.add(new Object[] {time, what}); return this; }

    static void set(Machine machine, boolean running, Machine.Cause cause) {
        machine.running = running;
        machine.cause = cause;
        machine.load = running ? 1 : 0;
    }

    void place(double time) {
        Step a = walk.getFirst(), b = a;
        for (Step s : walk) { b = s; if (s.time >= time) break; a = s; }
        double t = b.time > a.time ? Math.clamp((time - a.time) / (b.time - a.time), 0, 1) : 0, turn = Math.IEEEremainder(b.yaw - a.yaw, 360);
        studio.stand(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t, a.z + (b.z - a.z) * t, Math.toRadians(a.yaw + turn * t));
    }

    Audition lasting(double seconds) { this.seconds = seconds; return this; }

    /** What happens until {@code time}. */
    void cue(double time) {
        for (var it = cues.iterator(); it.hasNext(); ) {
            Object[] cue = it.next();
            if ((double) cue[0] <= time + 1e-6) { ((Runnable) cue[1]).run(); it.remove(); }
        }
        place(time);
    }

    void render(String name, Path to) throws IOException {
        List<float[][]> out = new ArrayList<>();
        try (Headphones ears = new Headphones(true)) {
            for (double time = 0; time < seconds; time += Studio.STEP) {
                cue(time);
                out.clear();
                studio.step(out);
                ears.hear(out, studio.yaw);
            }
            ears.save(to.resolve(name + ".wav"), 1);
            StringBuilder levels = new StringBuilder();
            for (double level : ears.seconds()) levels.append(Math.round(level)).append(' ');
            System.out.printf("%s: %.0f s, mixing %.1f%% of a core, at the end %.1f LUFS and %.1f dB of comfort, level per second (dB): %s%n", name, seconds,
                100 * studio.mixing / 1e9 / seconds, studio.mixer.loudness(), studio.mixer.reduction(), levels);
        }
    }

    // ------------------------------------------------------------------ the works

    static final class Works {
        final Building b = new Building();
        Audition a;
        Machine burner, boiler, turbine, generator, transformer;
        final List<Machine> hall = new ArrayList<>(), pipes = new ArrayList<>();

        /** Boiler and turbine hall in the west, production hall in the middle, pipe gallery in the south, observation room above it. */
        Works() throws IOException {
            b.box(-6, -2, -6, 46, 0, 32, Substance.EARTH);
            b.room(0, 0, 0, 17, 11, 16, Substance.MASONRY).room(17, 0, 0, 40, 9, 16, Substance.MASONRY);
            b.box(1, 0, 1, 39, 0, 15, Substance.MASONRY);
            b.box(17, 1, 7, 17, 3, 9, Substance.AIR);                                          // the gate between the halls
            b.room(17, 0, 16, 40, 4, 22, Substance.MASONRY).box(24, 1, 16, 25, 3, 16, Substance.AIR);   // the gallery
            b.room(17, 4, 16, 40, 9, 22, Substance.MASONRY);                                    // upstairs
            b.box(33, 4, 17, 36, 4, 21, Substance.AIR);                                         // the stairs
            b.box(30, 5, 17, 30, 8, 21, Substance.WOOD);       // the observation room
            b.box(19, 5, 17, 21, 5, 17, Substance.WOOL).box(20, 6, 16, 28, 7, 16, Substance.GLASS);
            b.box(31, 6, 16, 39, 7, 16, Substance.AIR);                                         // the landing overlooks the hall
            b.door(30, 5, 19, Substance.WOOD, false);
            a = new Audition(b);
            Studio s = a.studio;
            burner = s.machine("hugenerator/block_solid_heat_generator", 3, 1, 3, false);
            boiler = s.machine("producer/block_steam_generator", 4, 1, 3, false);
            turbine = s.machine("generator/block_steam_turbine", 9, 1, 5, false);
            generator = s.machine("generator/block_kinetic_generator", 11, 1, 5, false);
            transformer = s.machine("wiring/transformer_lv_mv", 15, 1, 3, false);
            String[] rows = {"producer/block_powder_elc", "producer/block_powder_elc", "producer/block_compressor_elc", "producer/block_metal_former",
                "producer/block_furnace_elc", "producer/block_furnace_elc", "producer/block_extractor_elc", "producer/block_washer_elc", "producer/block_centrifuge_elc"};
            for (int row = 0; row < 2; row++)
                for (int i = 0; i < 9; i++) hall.add(s.machine(rows[(i + row * 4) % 9], 20 + i * 2, 1, row == 0 ? 3 : 12, false));
            for (int x = 19; x < 38; x++) if (x < 24 || x > 25) pipes.add(s.machine("pipe/block_pipe_water", x, 3, 21, false));
        }

        void start(double time, Machine machine, double load) { a.at(time, () -> { set(machine, true, Machine.Cause.NONE); machine.load = (float) load; }); }
        void stop(double time, Machine machine) { a.at(time, () -> set(machine, false, Machine.Cause.NONE)); }

        void running() {
            for (Machine m : List.of(burner, boiler, turbine, generator, transformer)) set(m, true, Machine.Cause.NONE);
            for (Machine m : hall) set(m, true, Machine.Cause.NONE);
            for (Machine m : pipes) { set(m, true, Machine.Cause.NONE); m.flow = 0.6f; }
        }
        void door(double time, boolean closed) { a.at(time, () -> { b.door(30, 5, 19, Substance.WOOD, closed); a.studio.changed = true; }); }
        void way(double t) {
            a.walk(t, 7, EAR, 9, 250).walk(t + 4, 12, EAR, 9, 300).walk(t + 9, 17.5, EAR, 8, 0).walk(t + 14, 24.5, EAR, 8, 0).walk(t + 17, 24.5, EAR, 11, 90)
                .walk(t + 20, 24.5, EAR, 17.5, 90).walk(t + 21, 25, EAR, 19, 0).walk(t + 25, 32.5, EAR, 19, 0).walk(t + 28.5, 36.5, EAR + 4, 19, 0)
                .walk(t + 29.5, 36.5, EAR + 4, 19, 180).walk(t + 33, 29, EAR + 4, 19, 180).walk(t + 36, 25, EAR + 4, 18.5, 270);
        }
    }

    /** Boiler, steam, turbine, then the hall joins in; through the halls and the gallery up to the quiet room. */
    static Audition morning() throws IOException {
        Works w = new Works();
        w.start(2, w.burner, 0.8);
        w.start(9, w.boiler, 0.9);
        w.start(13, w.turbine, 0.9);
        w.start(17, w.generator, 0.8);
        w.start(19, w.transformer, 0.6);
        for (Machine p : w.pipes) w.a.at(21, () -> { p.running = true; p.flow = 0.6f; });
        for (int i = 0; i < w.hall.size(); i++) w.start(22 + i * 0.9 + (i * 7 % 5) * 0.31, w.hall.get(i), 1);
        w.a.walk(0, 7, EAR, 9, 250);
        w.way(27);
        w.door(66.5, true);
        return w.a.lasting(84);
    }

    /** The day ends: the machines stop one by one, the turbine runs down, the metal cools. */
    static Audition evening() throws IOException {
        Works w = new Works();
        w.running();
        w.a.walk(0, 21, EAR, 8, 0).walk(14, 21, EAR, 8, 0).walk(20, 13, EAR, 9, 200).walk(23, 7.5, EAR, 8, 290);
        for (int i = 0; i < w.hall.size(); i++) w.stop(4 + i * 0.55 + (i * 7 % 5) * 0.2, w.hall.get(i));
        for (Machine p : w.pipes) w.stop(16, p);
        w.stop(17, w.transformer);
        w.stop(26, w.burner);
        w.stop(27, w.boiler);
        w.stop(29, w.turbine);
        w.stop(29, w.generator);
        return w.a.lasting(62);
    }

    /** In the quiet room: the door goes, then the window is broken out. */
    static Audition door() throws IOException {
        Works w = new Works();
        w.running();
        w.a.walk(0, 27, EAR + 4, 19, 0);
        for (int i = 0; i < 3; i++) { w.door(5 + i * 10, true); w.door(10 + i * 10, false); }
        w.door(35, true);
        w.a.at(41, () -> { w.b.box(20, 6, 16, 28, 7, 16, Substance.AIR); w.a.studio.changed = true; });
        return w.a.lasting(46);
    }

    /** One macerator, six metres away at first, then close: ores, overclocking, a full output, a power cut. */
    static Audition macerator() throws IOException {
        Audition a = new Audition(new Building().room(0, 0, 0, 14, 6, 12, Substance.MASONRY));
        Machine m = a.studio.machine("producer/block_powder_elc", 7, 1, 3, false);
        a.walk(0, 7.5, EAR, 6, 270);
        a.at(1, () -> set(m, true, Machine.Cause.NONE));
        for (int i = 1; i < 6; i++) { int ore = i; a.at(1 + i * 4, () -> m.variant = ore); }
        a.at(25, () -> { m.variant = 2; m.load = 2; });
        a.at(30, () -> set(m, false, Machine.Cause.BLOCKED));
        a.at(34, () -> set(m, true, Machine.Cause.NONE));
        a.at(39, () -> set(m, false, Machine.Cause.NO_POWER));
        return a.lasting(45);
    }

    /** The same eight machines in a room of stone, of wood, of iron and one lined with wool, five seconds each. */
    static Audition materials() throws IOException {
        Substance[] walls = {Substance.MASONRY, Substance.WOOD, Substance.METAL, Substance.WOOL};
        Audition a = new Audition(new Building().room(0, 0, 0, 16, 7, 12, walls[0]));
        String[] kinds = {"producer/block_powder_elc", "producer/block_compressor_elc", "producer/block_metal_former", "producer/block_furnace_elc"};
        for (int i = 0; i < 8; i++) a.studio.machine(kinds[i % 4], 2 + i * 2 - (i / 7), 1, i % 2 == 0 ? 2 : 10, true).load = 1;
        a.walk(0, 8.5, EAR, 6.5, 270);
        for (int i = 1; i < walls.length; i++) {
            Substance wall = walls[i];
            a.at(i * 6, () -> {
                a.studio.building.box(0, 0, 0, 0, 7, 12, wall).box(16, 0, 0, 16, 7, 12, wall).box(0, 0, 0, 16, 7, 0, wall).box(0, 0, 12, 16, 7, 12, wall)
                    .box(0, 0, 0, 16, 0, 12, wall).box(0, 7, 0, 16, 7, 12, wall);
                a.studio.changed = true;
            });
        }
        return a.lasting(24);
    }

    /** A hall with 240 machines, from one end to the other and out of the door. */
    static Audition crowd() throws IOException {
        Audition a = new Audition(new Building().room(0, 0, 0, 62, 10, 26, Substance.MASONRY).box(62, 1, 12, 62, 3, 14, Substance.AIR).box(62, 0, -4, 80, 0, 30, Substance.EARTH));
        String[] kinds = {"producer/block_powder_elc", "producer/block_compressor_elc", "producer/block_furnace_elc", "producer/block_extractor_elc", "producer/block_metal_former",
            "producer/block_centrifuge_elc", "producer/block_washer_elc", "producer/block_recycler_elc", "producer/block_canner_elc", "producer/block_electrolyzer_elc"};
        int n = 0;
        for (int row = 0; row < 8; row++)
            for (int i = 0; i < 30; i++) a.studio.machine(kinds[(row * 3 + i / 3) % 10], 2 + i * 2, 1, new int[] {2, 5, 8, 10, 15, 17, 20, 23}[row], true).load = n++ % 3 == 0 ? 0.6f : 1;
        a.walk(0, 3, EAR, 13, 0).walk(4, 3, EAR, 13, 0).walk(20, 58, EAR, 13, 0).walk(26, 74, EAR, 13, 0).walk(28, 74, EAR, 13, 180);
        return a.lasting(30);
    }

    /** What the game finds in each recording, and what is wrong with it: {@code recordings.tsv}. */
    static void recordings(Path to) throws IOException {
        Studio studio = new Studio(new Building());
        var loops = studio.kinds.loops();
        StringBuilder out = new StringBuilder("sound\tseconds\tLUFS\tlow %\tmid %\thigh %\tsharpness\thum Hz\tcycle s\trhythm\tjumps\tremarks\n");
        for (String sound : studio.kinds.sounds()) {
            boolean loop = loops.contains(sound);
            var sample = Studio.load(studio.file(sound, 0), loop);
            var info = sample.info;
            List<String> remarks = new ArrayList<>();
            if (loop && sample.seconds() < 12) remarks.add("short");
            if (loop && info.jumps().length < 8) remarks.add("repeats");
            if (info.sharpness() > 0.14) remarks.add("sharp");
            if (info.loudness() < -34) remarks.add("quiet");
            if (info.loudness() > -14) remarks.add("hot");
            out.append(String.format(java.util.Locale.ROOT, "%s\t%.1f\t%.1f\t%.0f\t%.0f\t%.0f\t%.3f\t%.1f\t%.2f\t%.2f\t%d\t%s%n", sound.substring(sound.indexOf(':') + 1), sample.seconds(), info.loudness(),
                100 * info.bands()[0], 100 * info.bands()[1], 100 * info.bands()[2], info.sharpness(), info.hum(), info.cycle(), info.rhythm(), info.jumps().length, String.join(" ", remarks)));
        }
        java.nio.file.Files.createDirectories(to);
        java.nio.file.Files.writeString(to.resolve("recordings.tsv"), out);
        System.out.print(out);
    }

    interface Scene { Audition build() throws IOException; }

    public static void main(String[] args) throws Exception {
        Path to = Path.of(args.length > 0 ? args[0] : "build/acoustics");
        if (args.length > 1 && args[1].equals("recordings")) { recordings(to); return; }
        for (var scene : scenes().entrySet()) if (args.length < 2 || args[1].isEmpty() || args[1].equals(scene.getKey())) scene.getValue().build().render(scene.getKey(), to);
    }

    static java.util.Map<String, Scene> scenes() {
        var scenes = new java.util.LinkedHashMap<String, Scene>();
        scenes.put("morning", Audition::morning);
        scenes.put("evening", Audition::evening);
        scenes.put("door", Audition::door);
        scenes.put("macerator", Audition::macerator);
        scenes.put("materials", Audition::materials);
        scenes.put("crowd", Audition::crowd);
        return scenes;
    }
}
