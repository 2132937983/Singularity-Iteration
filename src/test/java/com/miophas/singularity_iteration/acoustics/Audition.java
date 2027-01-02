// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.acoustics;

import com.miophas.singularity_iteration.common.bastion.view.Drum;
import com.miophas.singularity_iteration.common.bastion.view.Handover;
import com.miophas.singularity_iteration.common.bastion.view.Leaves;
import com.miophas.singularity_iteration.common.bastion.view.Lift;
import com.miophas.singularity_iteration.common.client.acoustics.dsp.Speakers;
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

    /** What goes on for a while: it is told how many seconds have gone by since it began. */
    record Course(double from, double to, java.util.function.DoubleConsumer what) {}

    static final double EAR = 2.62;
    final Studio studio;
    final List<Step> walk = new ArrayList<>();
    final List<Object[]> cues = new ArrayList<>();
    final List<Course> courses = new ArrayList<>();
    double seconds;

    Audition(Building building) throws IOException { studio = new Studio(building); }

    Audition walk(double time, double x, double y, double z, double yaw) { walk.add(new Step(time, x, y, z, yaw)); return this; }
    Audition at(double time, Runnable what) { cues.add(new Object[] {time, what}); return this; }

    Audition during(double from, double to, java.util.function.DoubleConsumer what) { courses.add(new Course(from, to, what)); return this; }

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
        for (Course c : courses) if (time >= c.from && time < c.to) c.what.accept(time - c.from);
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
            System.out.printf("%s: %.0f s, mixing %.1f%% of a core (one block of 10 ms: %.2f ms in the middle, %.2f ms for 99 of 100, %.2f ms at most), at the end %.1f LUFS and %.1f dB of comfort, %d voices, %d scores, %.1f MB of sound, level per second (dB): %s%n", name, seconds,
                100 * studio.mixing / 1e9 / seconds, studio.share(0.5), studio.share(0.99), studio.share(1), studio.mixer.loudness(com.miophas.singularity_iteration.common.client.acoustics.dsp.Mixer.PLANT), studio.mixer.reduction(com.miophas.singularity_iteration.common.client.acoustics.dsp.Mixer.PLANT), studio.mixer.playing(), studio.mixer.performing(), Studio.bytes() / 1048576., levels);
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

    /** The way of a body: places at times, with round corners. */
    private static double[] path(double t, double[]... points) {
        int i = 0;
        while (i < points.length - 2 && points[i + 1][0] <= t) i++;
        double[] a = points[Math.max(0, i - 1)], b = points[i], c = points[i + 1], d = points[Math.min(points.length - 1, i + 2)], out = new double[3];
        double u = Math.clamp((t - b[0]) / (c[0] - b[0]), 0, 1), span = c[0] - b[0];
        for (int k = 0; k < 3; k++) {
            double m0 = (c[k + 1] - a[k + 1]) / Math.max(0.01, c[0] - a[0]) * span, m1 = (d[k + 1] - b[k + 1]) / Math.max(0.01, d[0] - b[0]) * span;
            out[k] = (2 * u * u * u - 3 * u * u + 1) * b[k + 1] + (u * u * u - 2 * u * u + u) * m0 + (3 * u * u - 2 * u * u * u) * c[k + 1] + (u * u * u - u * u) * m1;
        }
        return out;
    }

    /**
     * 0.1.11.451: a day in two minutes. The boiler wakes, the hall joins in, a mill loses its power; outside the suit comes in
     * pieces, three Wingmen follow into the air; the second one fails, the third takes its place, the pilot falls and is caught;
     * at night the hall runs down behind a door that shuts.
     */
    static Audition day() throws IOException {
        Works w = new Works();
        w.b.box(40, 1, 7, 40, 3, 9, Substance.AIR).box(41, 0, -30, 110, 0, 60, Substance.EARTH);
        Audition a = w.a;
        Studio s = a.studio;
        w.start(1, w.burner, 0.8);
        w.start(4, w.boiler, 0.9);
        w.start(7, w.turbine, 0.9);
        w.start(10, w.generator, 0.8);
        w.start(11, w.transformer, 0.6);
        for (Machine p : w.pipes) a.at(12, () -> { p.running = true; p.flow = 0.6f; });
        for (int i = 0; i < w.hall.size(); i++) w.start(12 + i * 0.5 + (i * 7 % 5) * 0.2, w.hall.get(i), 1);
        a.walk(0, 7, EAR, 9, 250).walk(14, 7, EAR, 9, 270).walk(19, 17.5, EAR, 8, 0).walk(23, 21, EAR, 7, 300).walk(30, 21, EAR, 7, 285);
        // The first mill loses its power and gets it back.
        a.at(25, () -> set(w.hall.getFirst(), false, Machine.Cause.NO_POWER));
        w.start(29, w.hall.getFirst(), 1);
        a.walk(38, 41, EAR, 8, 0).walk(41, 52, EAR, 8, 0);

        // The suit: four pieces, each brakes, folds open and locks.
        for (int i = 0; i < 4; i++) {
            int piece = i;
            double lands = 44.5 + i * 1.1, angle = 0.6 - i * 0.55;
            double[] from = {lands - 2.4, 52 + 60 * Math.cos(angle), 9 + i * 2, 8 + 60 * Math.sin(angle)}, near = {lands - 0.7, 54, EAR, 8 + 1.5 * Math.sin(angle)}, on = {lands, 52.2, EAR - 0.4 * i, 8};
            a.during(lands - 2.4, lands, t -> {
                double[] at = path(lands - 2.4 + t, from, near, on);
                var c = s.craft(100 + piece, "armory_piece", at[0], at[1], at[2]);
                c.thrust = t < 1.7 ? 1 : 0.4f;
            });
            a.at(lands - 0.8, () -> s.play("armory.brake", 54, EAR, 8, false));
            a.at(lands - 0.5, () -> s.play("power.fold", 53, EAR, 8, false));
            a.at(lands, () -> s.play("armory.latch", 52, EAR, 8, true));
            a.at(lands + 0.25, () -> s.play(piece == 3 ? "armor.visor_close" : "armory.lock", 52, EAR, 8, true));
        }
        a.at(48.6, () -> s.play("suit.visor_boot", 52, EAR, 8, true));
        a.at(49.4, () -> s.play("armory.complete", 52, EAR, 8, true));

        // Into the air, three of them behind.
        double[][] own = {{51, 52, EAR, 8}, {52.5, 53, 9, 8}, {55, 75, 26, 10}, {59, 190, 40, 30}, {63, 250, 44, 90}, {66, 200, 46, 150}, {69, 140, 48, 150}, {71, 110, 46, 140},
            {74, 96, 14, 128}, {75.2, 94, 8, 126}, {78, 90, EAR, 122}, {84, 90, EAR, 122}};
        a.at(51, () -> s.play("maneuver.takeoff", 52, EAR, 8, true));
        for (double t = 51; t <= 84; t += 0.5) {
            double[] p = path(t, own), q = path(t + 0.4, own);
            a.walk(t, p[0], p[1], p[2], Math.hypot(q[0] - p[0], q[2] - p[2]) < 0.2 ? 200 : Math.toDegrees(Math.atan2(q[2] - p[2], q[0] - p[0])));
        }
        a.during(50.6, 78.5, t -> {
            double now = 50.6 + t;
            var c = s.craft(1, "quantum_flight", s.x, s.y, s.z);
            c.own = true;
            boolean dead = now > 71.2;
            c.running = !dead;
            c.starved = dead;
            c.thrust = now < 55 ? 0.9f : now < 63 ? 0.7f : 0.45f;
            c.boost = now > 55 && now < 58 ? 1 : 0;
        });
        for (int i = 0; i < 3; i++) {
            int who = i;
            String kind = new String[] {"wingman_quantum", "wingman_nano", "wingman"}[i];
            a.during(52.2 + i * 0.7, 86, t -> {
                double now = 52.2 + who * 0.7 + t, out = Math.min(1, t / 3), swing = Math.sin(now * 0.7 + who * 2.1);
                double[] p = path(Math.max(51, now - 0.5), own);
                boolean broken = who == 1 && now > 67, catches = who == 2 && now > 72.6;
                double x = p[0] - 3 + 3 * swing, y = p[1] + 1.5 + who, z = p[2] + new double[] {-6, 6, 9}[who] * out + 2 * swing;
                if (who == 2 && now > 69.5) z += Math.min(1, (now - 69.5) / 1.5) * -5;
                if (catches) { double close = Math.min(1, (now - 72.6) / 1.8); x += (s.x + 0.8 - x) * close; y += (s.y + 1 - y) * close; z += (s.z - z) * close; }
                if (broken) { x += (now - 67) * 14; y -= (now - 67) * 1.5; }
                var c = s.craft(10 + who, kind, x, Math.max(2, y), z);
                c.thrust = broken ? 0.35f : catches ? 0.9f : now < 56 ? 0.9f : 0.55f;
                c.boost = catches && now < 74 || now < 53.5 + who * 0.7 ? 1 : 0;
                c.wear = c.bearing = broken ? 1 : 0;
                if (now > 79 + who * 0.4) c.running = false;
                if (catches && now > 74.4 && now < 78) s.craft(20, "wingman_line", x, y, z).thrust = 0.8f;
            });
        }
        // The fight ahead of them.
        for (int i = 0; i < 26; i++) {
            int shot = i;
            a.at(62 + i * 0.27 + (i * 5 % 3) * 0.05, () -> s.play(shot % 5 == 4 ? "weapon.plasma.shot" : "weapon.rifle.shot", s.x + 12 - shot % 3 * 9, s.y + 2, s.z + 14 - shot % 4 * 8, false));
        }
        a.at(64.2, () -> s.play("weapon.rocket.launch", s.x + 6, s.y + 1, s.z - 7, false));
        a.at(66.4, () -> s.play("weapon.rocket.pass", s.x + 2, s.y + 1, s.z + 3, false));
        a.at(67, () -> s.play("wingman.fault.thrust", s.x - 2, s.y + 2, s.z + 6, false));
        a.at(67.6, () -> s.play("tac.drive", s.x + 4, s.y, s.z + 6, true));
        a.at(70.2, () -> s.play("tac.relief", s.x - 3, s.y, s.z + 5, true));
        a.at(71.2, () -> s.play("armor.break", s.x, s.y, s.z, true));
        a.at(72.4, () -> s.play("tac.rescue", s.x - 3, s.y + 10, s.z + 5, true));
        a.at(74.5, () -> s.play("wingman.catch", s.x + 0.8, s.y + 1, s.z, false));
        a.at(75, () -> s.play("tac.caught", s.x, s.y + 1, s.z, true));
        a.at(78, () -> s.play("flight.touchdown", s.x, s.y - 1.6, s.z, true));
        a.at(79.1, () -> s.play("flight.touchdown", s.x + 3, s.y - 1.6, s.z + 2, false));
        a.at(82, () -> s.play("tac.home", s.x, s.y, s.z, true));

        // Night, upstairs.
        a.walk(86, 90, EAR, 122, 200).walk(86.05, 26, EAR + 4, 19, 270).walk(116, 26, EAR + 4, 19, 270);
        for (int i = 0; i < w.hall.size(); i++) w.stop(90 + i * 0.6 + (i * 7 % 5) * 0.2, w.hall.get(i));
        w.door(97, true);
        for (Machine p : w.pipes) w.stop(102, p);
        w.stop(103, w.transformer);
        w.stop(104, w.burner);
        w.stop(105, w.boiler);
        w.stop(106, w.turbine);
        w.stop(106, w.generator);
        return a.lasting(118);
    }

    /** 0.1.11.451: the same flight past the ear: in the open, in a hall, in a cave, behind a wall, under water; then as its pilot. */
    static Audition flyby() throws IOException {
        Audition a = new Audition(new Building().box(-60, -1, -30, 60, 0, 30, Substance.EARTH));
        double[] shift = {0, 10, 20, 30, 40, 50};
        a.at(9.5, () -> { a.studio.building.room(-40, 0, -9, 40, 9, 9, Substance.MASONRY); a.studio.changed = true; });
        a.at(19.5, () -> { a.studio.building.box(-40, 0, -9, 40, 9, 9, Substance.EARTH).box(-39, 1, -5, 39, 6, 6, Substance.AIR); a.studio.changed = true; });
        a.at(29.5, () -> { a.studio.building.box(-40, 0, -9, 40, 9, 9, Substance.AIR).box(-40, 0, -9, 40, 0, 9, Substance.EARTH).box(-40, 1, 3, 40, 9, 3, Substance.MASONRY); a.studio.changed = true; });
        a.at(39.5, () -> { a.studio.building.box(-40, 1, -9, 40, 9, 9, Substance.WATER); a.studio.changed = true; });
        a.at(49.5, () -> { a.studio.building.box(-40, 1, -9, 40, 9, 9, Substance.AIR); a.studio.changed = true; });
        for (int i = 0; i < shift.length; i++) {
            int place = i;
            a.during(shift[i] + 0.5, shift[i] + 8.5, t -> {
                var c = a.studio.craft(5, "wingman", place == 5 ? 0.5 : -38 + t * 9.5, place == 5 ? EAR : 4, place == 5 ? 0.5 : 4.5);
                c.own = place == 5;
                c.thrust = 0.7f;
                c.boost = t > 5 && t < 6 ? 1 : 0;
            });
        }
        a.walk(0, 0.5, EAR, 0.5, 90).walk(60, 0.5, EAR, 0.5, 90);
        return a.lasting(60);
    }

    /** 0.1.11.451: each word of the radio, twice: over a working hall, then alone. */
    static Audition radio() throws IOException {
        String[] words = {"low", "drive", "jam", "hit", "phase", "rescue", "caught", "join", "home", "relief", "reserve", "enter", "exit", "withdraw", "help", "down", "critical", "ward_down"};
        Audition a = crowd();
        a.walk.clear();
        a.walk(0, 30, EAR, 13, 0);
        for (int i = 0; i < words.length; i++) {
            String word = "tac." + words[i];
            a.at(3 + i * 2, () -> a.studio.play(word, 45, EAR, 13, true));
        }
        a.at(41, () -> { for (Machine m : List.copyOf(a.studio.plant.machines())) set(m, false, Machine.Cause.NONE); });
        for (int i = 0; i < words.length; i++) {
            String word = "tac." + words[i];
            a.at(50 + i * 2, () -> a.studio.play(word, 30, EAR, 40, true));
        }
        return a.lasting(88);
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

    /** One macerator, six metres away at first, then close: ores, 0.1.11.452: metal and soft things, overclocking, a full output, a power cut. */
    static Audition macerator() throws IOException {
        Audition a = new Audition(new Building().room(0, 0, 0, 14, 6, 12, Substance.MASONRY));
        Machine m = a.studio.machine("producer/block_powder_elc", 7, 1, 3, false);
        a.walk(0, 7.5, EAR, 6, 270);
        a.at(1, () -> set(m, true, Machine.Cause.NONE));
        for (int i = 1; i < 8; i++) { int ore = i; a.at(1 + i * 4, () -> m.variant = ore); }
        a.at(33, () -> { m.variant = 2; m.load = 2; });
        a.at(38, () -> set(m, false, Machine.Cause.BLOCKED));
        a.at(42, () -> set(m, true, Machine.Cause.NONE));
        a.at(47, () -> set(m, false, Machine.Cause.NO_POWER));
        return a.lasting(53);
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

    private static double smooth(double t, double from, double to) { double x = Math.clamp((t - from) / (to - from), 0, 1); return x * x * (3 - 2 * x); }

    /** 0.1.11.452: the life of a steam turbine: cold, steam comes, it spins up, takes its load step by step, works full, is tripped and runs down. */
    static Audition turbine() throws IOException {
        Audition a = new Audition(new Building().room(0, 0, 0, 18, 9, 14, Substance.MASONRY));
        Studio s = a.studio;
        Machine fire = s.machine("hugenerator/block_solid_heat_generator", 3, 1, 3, false), boiler = s.machine("producer/block_steam_generator", 4, 1, 3, false);
        Machine turbine = s.machine("generator/block_steam_turbine", 10, 1, 5, false), generator = s.machine("generator/block_kinetic_generator", 12, 1, 5, false), transformer = s.machine("wiring/transformer_lv_mv", 16, 1, 3, false);
        List<Machine> pipes = new ArrayList<>();
        for (int x = 5; x < 10; x++) pipes.add(s.machine("pipe/block_pipe_water", x, 4, 4, true));
        a.walk(0, 9, EAR, 10.5, 270).walk(90, 9, EAR, 10.5, 270);
        a.during(0, 90, t -> {
            double heat = smooth(t, 2, 16) * (1 - 0.7 * smooth(t, 66, 88)), steam = smooth(t, 9, 22) * (1 - smooth(t, 64, 65.5));
            fire.running = t > 1.5 && t < 63;
            boiler.running = t > 2 && t < 65;
            fire.load = boiler.load = (float) Math.max(0.1, heat);
            boiler.heat = turbine.heat = (float) heat;
            boiler.flow = turbine.flow = (float) steam;
            for (Machine p : pipes) p.flow = (float) steam;
            // The rotor follows the steam slowly; the load comes when it runs at its speed.
            turbine.running = t > 10 && t < 64;
            turbine.speed = turbine.running ? (float) smooth(t, 10, 32) : -1;
            double load = t < 34 ? 0.12 : t < 41 ? 0.35 : t < 48 ? 0.65 : 1;
            turbine.load = (float) load;
            generator.running = turbine.running && t > 13;
            generator.speed = generator.running ? turbine.speed : -1;
            generator.load = (float) load;
            transformer.running = t > 34 && t < 64;
            transformer.load = (float) load;
            if (t > 64) for (Machine m : List.of(turbine, generator, transformer)) m.cause = Machine.Cause.NO_POWER;
        });
        return a.lasting(90);
    }

    /** 0.1.11.452: a reactor: it wakes, works, loses its coolant pump while the core gets hotter, is shut down and cools. */
    static Audition reactor() throws IOException {
        Audition a = new Audition(new Building().room(0, 0, 0, 16, 8, 16, Substance.MASONRY).box(1, 0, 1, 15, 0, 15, Substance.METAL));
        Studio s = a.studio;
        Machine core = s.machine("generator/block_nuclear_reactor_generator", 8, 1, 6, false);
        List<Machine> pumps = List.of(s.machine("producer/block_pump_elc", 4, 1, 5, false), s.machine("producer/block_pump_elc", 12, 1, 5, false));
        Machine exchanger = s.machine("hugenerator/block_fluid_heat_generator", 12, 1, 9, false), turbine = s.machine("generator/block_steam_turbine", 4, 1, 10, false);
        List<Machine> pipes = new ArrayList<>();
        for (int x = 5; x < 12; x++) if (x != 8) pipes.add(s.machine("pipe/block_pipe_water", x, 2, 5, true));
        a.walk(0, 8, EAR, 12, 270).walk(75, 8, EAR, 12, 270);
        a.during(0, 75, t -> {
            boolean pumping = t > 2 && (t < 36 || t > 58);
            double flow = smooth(t, 2.5, 6) * (1 - 0.92 * smooth(t, 36, 38.5)) + 0.7 * smooth(t, 58, 60) , power = smooth(t, 7, 20) * (1 - smooth(t, 50, 51));
            for (Machine p : pumps) { p.running = pumping; p.cause = t > 36 ? Machine.Cause.NO_POWER : Machine.Cause.NONE; p.load = 1; }
            for (Machine p : pipes) p.flow = (float) Math.min(1, flow);
            core.running = t > 5 && t < 51;
            core.load = (float) Math.max(0.1, power * (1 + 0.35 * smooth(t, 38, 48)));
            core.heat = (float) (0.55 * smooth(t, 8, 26) + 0.42 * smooth(t, 37, 50) - 0.7 * smooth(t, 56, 75));
            core.flow = (float) Math.min(1, flow);
            exchanger.running = t > 9 && t < 54;
            exchanger.load = exchanger.flow = (float) Math.min(1, Math.max(0.1, power * Math.min(1, flow)));
            turbine.running = t > 14 && t < 53;
            turbine.speed = turbine.running ? (float) smooth(t, 14, 28) : -1;
            turbine.load = (float) Math.max(0.1, power * Math.min(1, 0.3 + flow));
        });
        return a.lasting(75);
    }

    /** 0.1.11.452: what goes wrong in a hall: one full output, one cut cable, brownout, the whole net, and the way back. */
    static Audition failure() throws IOException {
        Works w = new Works();
        w.running();
        Audition a = w.a;
        a.walk(0, 28, EAR, 8, 270).walk(20, 28, EAR, 8, 270).walk(26, 32, EAR, 8, 180).walk(60, 32, EAR, 8, 180);
        a.at(5, () -> set(w.hall.get(4), false, Machine.Cause.BLOCKED));
        w.start(11, w.hall.get(4), 1);
        a.at(14, () -> set(w.hall.get(13), false, Machine.Cause.NO_POWER));
        // The voltage sags: everything runs slower and strains.
        a.during(20, 28, t -> { for (Machine m : w.hall) if (m.running) m.load = (float) (1 - 0.55 * smooth(t, 0, 6)); });
        a.at(28, () -> { for (Machine m : w.hall) set(m, false, Machine.Cause.NO_POWER); set(w.transformer, false, Machine.Cause.NO_POWER); });
        w.start(40, w.transformer, 0.6);
        for (int i = 0; i < w.hall.size(); i++) w.start(41 + i * 0.35 + (i * 7 % 5) * 0.12, w.hall.get(i), 1);
        return a.lasting(56);
    }

    /** 0.1.11.452: the hangar: hatch, the suit in four pieces, three Wingmen leave their docks one after the other, circle and come home. */
    static Audition hangar() throws IOException {
        Audition a = new Audition(new Building().room(0, 0, 0, 26, 9, 16, Substance.METAL).box(1, 0, 1, 25, 0, 15, Substance.MASONRY).box(26, 1, 4, 26, 7, 12, Substance.AIR).box(26, 0, -30, 120, 0, 50, Substance.EARTH));
        Studio s = a.studio;
        s.machine("wiring/transformer_lv_mv", 2, 1, 2, true).load = 0.5f;
        a.walk(0, 13, EAR, 8, 0).walk(60, 13, EAR, 8, 0);
        a.at(1.5, () -> s.play("armory.alarm", 24, 4, 8, false));
        a.at(2.5, () -> s.play("armory.hatch", 26, 4, 8, false));
        for (int i = 0; i < 4; i++) {
            int piece = i;
            double lands = 8 + i * 1.3;
            double[] from = {lands - 2.6, 24, 4 + i, 2 + i * 4}, turn = {lands - 1.2, 18, 3, 5 + i * 2}, near = {lands - 0.5, 14, EAR, 8}, on = {lands, 13.2, EAR - 0.4 * i, 8};
            a.during(lands - 2.6, lands, t -> {
                double[] at = path(lands - 2.6 + t, from, turn, near, on);
                s.craft(100 + piece, "armory_piece", at[0], at[1], at[2]).thrust = t < 1.9 ? 1 : 0.4f;
            });
            a.at(lands - 2.6, () -> s.play("armory.launch", 24, 4, 2 + piece * 4, false));
            a.at(lands - 0.6, () -> s.play("armory.brake", 14, EAR, 8, false));
            a.at(lands, () -> s.play("armory.latch", 13, EAR, 8, true));
            a.at(lands + 0.3, () -> s.play(piece == 3 ? "armor.visor_close" : "armory.lock", 13, EAR, 8, true));
        }
        a.at(13, () -> s.play("armory.complete", 13, EAR, 8, true));
        String[] kinds = {"wingman_nano", "wingman_quantum", "wingman_quantum"};
        for (int i = 0; i < 3; i++) {
            int who = i;
            double wakes = 16 + i * 2.7, leaves = wakes + 3.4, x = 5 + i * 4;
            double[][] way = {{wakes, x, 1.8, 3}, {leaves - 1.2, x, 1.9, 3}, {leaves, x + 1, 3.4, 5}, {leaves + 2.2, 24, 4, 8}, {leaves + 4.5, 70, 16, 8 + who * 9}, {leaves + 9, 95, 22, 40 - who * 22}, {leaves + 14, 60, 18, -20 + who * 12},
                {leaves + 18, 30, 5, 8}, {leaves + 21, 15 + who, 2.6, 5 + who * 3}, {leaves + 40, 15 + who, 2.6, 5 + who * 3}};
            a.at(wakes - 0.4, () -> s.play("armory.unlock", x, 2, 3, false));
            a.during(wakes, 58, t -> {
                double now = wakes + t;
                double[] at = path(now, way);
                var c = s.craft(10 + who, kinds[who], at[0], at[1], at[2]);
                c.variant = who + 1;
                c.running = now < leaves + 26;
                c.thrust = now < leaves - 0.5 ? 0.25f : now < leaves + 6 ? 0.9f : now < leaves + 17 ? 0.6f : 0.35f;
                c.boost = now > leaves + 1.6 && now < leaves + 3.2 ? 1 : 0;
            });
            a.at(leaves + 1.6, () -> s.play("wingman.boost", 23, 4, 8, false));
        }
        return a.lasting(58);
    }

    /**
     * 0.1.11.486: a walk through a base in which everything moves that can: the gate, a deck that comes up, the drum by one place and by half a turn, a gear wall that hands a tool
     * over and takes it back, the roof and a Wingman that leaves through it. The motions are those of the game, tick by tick.
     */
    static Audition base() throws IOException {
        Audition a = new Audition(new Building().box(-60, -1, -60, 60, 0, 60, Substance.EARTH).room(0, 0, 0, 30, 12, 20, Substance.METAL).box(1, 0, 1, 29, 0, 19, Substance.MASONRY).box(0, 1, 7, 0, 4, 13, Substance.AIR)
            .box(12, 12, 6, 20, 12, 14, Substance.AIR));
        Studio s = a.studio;
        a.walk(0, -7, EAR, 10, 0).walk(2, -5, EAR, 10, 0).walk(5, 2.5, EAR, 10, 0).walk(8, 8, EAR, 10, 20).walk(15, 9, EAR, 11, 60).walk(17, 12, EAR, 15, 90).walk(24, 12, EAR, 15, 90).walk(27, 12, EAR, 11, 0).walk(46, 12, EAR, 11, 0);
        gate(a, 1.5, "gate", true, 0, 2.5, 10);
        gate(a, 7, "gate", false, 0, 2.5, 10);
        Lift lift = Lift.of(-8, 1);
        a.at(9.5, () -> s.play("armory.arm.release", 15, -8, 10, false));
        a.during(9.5, 9.5 + lift.arrives() / 20., t -> s.craft(501, "lift", 15, lift.at(t * 20), 10).thrust = lift.pace(t * 20));
        a.at(9.5 + lift.arrives() / 20., () -> s.play("bastion.lift.stop", 15, 1, 10, false));
        for (int to : new int[] {1, 3}) {
            double begins = to == 1 ? 12.5 : 14;
            a.during(begins, begins + Drum.ticks(to) / 20., t -> s.craft(502, "drum", 9, 2, 16).thrust = Drum.pace(0, to, (float) (t * 20)));
            a.at(begins + Drum.last(to) / 20, () -> s.play("bastion.drum.turn", 9, 2, 16, false));
        }
        for (int i = 0; i < 3; i++) {
            int place = i;
            a.at(16.5 + i * .11, () -> s.play("bastion.wall.open", 12, .7 + .6 * place, 19, false));
        }
        for (boolean take : new boolean[] {true, false}) {
            double begins = take ? 18 : 21;
            int ticks = take ? Handover.TAKE : Handover.PUT;
            a.during(begins, begins + (ticks + Handover.HOME) / 20., t -> {
                float away = Handover.away(take, ticks, (float) t * 20), busy = Handover.busy(take, ticks, (float) t * 20);
                if (busy > 0) s.craft(503, "cells", 12, 1.3, 19 - 3.4 * away).thrust = busy;
            });
            a.at(begins + Handover.grips(take, ticks) / 20., () -> s.play("bastion.cells.grip", 12, 1.3, take ? 18.6 : 15.6, false));
            a.at(begins + (take ? ticks : Handover.seated(ticks)) / 20., () -> s.play(take ? "handheld.ready.tool" : "armory.showcase.place", 12, 1.3, take ? 15.4 : 18.6, false));
        }
        gate(a, 27, "roof", true, 16, 12, 10);
        a.at(28.5, () -> s.play("armory.arm.release", 16, 1.5, 10, false));
        double[][] way = {{28.5, 16, 1.8, 10}, {29.6, 16, 2, 10}, {31, 16, 11, 10}, {33, 20, 40, 20}, {38, 60, 50, 40}, {44, 20, 30, 10}};
        a.during(28.5, 38, t -> {
            double[] at = path(28.5 + t, way);
            var w = s.craft(504, "wingman_quantum", at[0], at[1], at[2]);
            w.variant = 2;
            w.thrust = t < .8 ? .2f : .9f;
            w.boost = t > 2 && t < 4 ? 1 : 0;
        });
        gate(a, 34, "roof", false, 16, 12, 10);
        return a.lasting(40);
    }

    private static void gate(Audition a, double begins, String kind, boolean opens, double x, double y, double z) {
        Leaves l = Leaves.of(kind.equals("roof") ? "sky" : kind);
        float from = opens ? 0 : 1;
        a.during(begins, begins + l.ticks() / 20., t -> a.studio.craft(kind.hashCode(), kind, x, y, z).thrust = l.pace(opens, from, (float) t * 20));
        a.at(opens ? begins : begins + l.ticks() / 20., () -> a.studio.play("bastion." + kind + (opens ? ".open" : ".shut"), x, y, z, false));
    }

    /** 0.1.11.452: Ink, Arc and Eclipse after each other, the same flight: first worn, then seen from the ground. */
    static Audition suits() throws IOException {
        Audition a = new Audition(new Building().box(-150, -1, -60, 150, 0, 60, Substance.EARTH));
        for (int i = 0; i < 6; i++) {
            int suit = i % 3 + 1;
            boolean own = i < 3;
            a.during(i * 13 + 0.5, i * 13 + 13, t -> {
                // Hover, full thrust, cruise, brake, hover, off.
                double x = own ? 0 : -90 * (1 - smooth(t, 2, 5.6)) + 70 * smooth(t, 5.4, 8), z = own ? 0 : 6;
                var c = a.studio.craft(40 + suit * 2 + (own ? 1 : 0), "quantum_flight", own ? 0.5 : x, own ? EAR : 5, own ? 0.5 : z);
                c.own = own;
                c.variant = suit;
                c.running = t < 11;
                c.thrust = t < 2 ? 0.3f : t < 4.5 ? 1 : t < 7 ? 0.7f : 0.25f;
                c.boost = t > 2 && t < 4 ? 1 : 0;
                c.speed = own ? 75 * smooth(t, 2, 5) * (1 - smooth(t, 7, 8.6)) : -1;
            });
        }
        a.walk(0, 0.5, EAR, 0.5, 90).walk(80, 0.5, EAR, 0.5, 90);
        return a.lasting(78);
    }

    /** 0.1.11.452: with closed eyes: six Wingmen, one after the other: hover, come close, speed up, pass, brake, one is broken. */
    static Audition squad() throws IOException {
        Audition a = new Audition(new Building().box(-200, -1, -100, 200, 0, 100, Substance.EARTH).room(-26, 0, -34, -8, 12, -18, Substance.MASONRY));
        Studio s = a.studio;
        for (int i = 0; i < 6; i++) {
            int who = i;
            String kind = new String[] {"wingman", "wingman_nano", "wingman_quantum"}[i % 3];
            a.during(1 + i * 0.6, 62, t -> {
                double now = 1 + who * 0.6 + t, turn = who * Math.PI / 3;
                // They hover around, then fly past in pairs, then escort in a circle.
                double[] at;
                double begins = 14 + who * 3.2;
                if (now < begins) at = new double[] {14 * Math.cos(turn) + 0.6 * Math.sin(now * 0.7 + who), 4 + 0.4 * Math.sin(now * 0.9 + who * 2), 14 * Math.sin(turn)};
                else if (now < begins + 9) { double u = now - begins, side = who % 2 == 0 ? 5 : -7; at = path(u, new double[] {0, 14 * Math.cos(turn), 4, 14 * Math.sin(turn)}, new double[] {3, 80, 14, side * 4}, new double[] {4.6, 30, 6, side}, new double[] {6, -30, 6, side}, new double[] {9, -60, 10, side * 5}); }
                else { double u = (now - begins - 9) * 0.35 + turn; double far = 60 - 48 * smooth(now, begins + 9, begins + 13); at = new double[] {far * Math.cos(u + Math.PI), 6 + who * 0.7, far * Math.sin(u + Math.PI)}; }
                var c = s.craft(10 + who, kind, at[0], at[1], at[2]);
                c.variant = who % 4;
                boolean pass = now >= begins && now < begins + 6;
                c.thrust = now < begins ? 0.3f : pass ? 0.95f : now < begins + 9 ? 0.4f : 0.6f;
                c.boost = now > begins + 2.6 && now < begins + 4.8 ? 1 : 0;
                c.wear = c.bearing = who == 4 && now > 34 ? 1 : 0;
                c.core = who == 2 && now > 44 ? 1 : 0;
                c.shell = who == 1 && now > 40 ? 1 : 0;
                c.running = now < 58 + who * 0.4;
            });
        }
        a.at(34, () -> s.play("wingman.fault.thrust", 5, 6, 3, false)).at(44, () -> s.play("wingman.fault.core", 5, 6, 3, false));
        a.walk(0, 0.5, EAR, 0.5, 0).walk(64, 0.5, EAR, 0.5, 0);
        return a.lasting(64);
    }

    /** 0.1.11.453: two Wingmen beside the listener fight: cuts, a kick, a heavy blow, a slam, the notes of the squad link; a shield goes, one is lost, rockets hit. */
    static Audition fight() throws IOException {
        Audition a = new Audition(new Building().box(-120, -1, -120, 120, 0, 120, Substance.EARTH));
        Studio s = a.studio;
        for (int i = 0; i < 2; i++) {
            int who = i;
            a.during(0, 25, t -> { var c = s.craft(10 + who, who == 0 ? "wingman_nano" : "wingman_quantum", 6 + who * 2, 2.4, -2 + who * 5); c.variant = who + 1; c.thrust = 0.35f; c.running = who == 0 || t < 15.6; });
        }
        double[] blows = {1.5, 2.1, 2.7, 3.6, 4.2, 4.8, 9.2, 9.8, 10.4};
        for (int i = 0; i < blows.length; i++) {
            double x = 7, z = -2 + i % 2 * 5, tune = 0.94 + i % 2 * 0.04;
            boolean blade = i % 2 == 1;
            a.at(blows[i] - 0.25, () -> s.play("combat.melee.swing", x, 1.8, z, false, 0.8, 1.06 * tune));
            a.at(blows[i], () -> s.play("combat.melee.hit", x + 1, 1.4, z, false, blade ? 0.8 : 1.2, tune));
        }
        a.at(6, () -> s.play("combat.melee.swing", 7, 2, -2, false, 0.8, 0.7)).at(6.35, () -> s.play("combat.melee.swing", 7, 2, -2, false, 1, 0.87)).at(6.55, () -> s.play("combat.melee.heavy", 8, 1.4, -2, false, 1.5, 0.94));
        a.at(7.8, () -> { s.play("combat.melee.heavy", 9, 0.6, 1, false, 2.5, 0.92); s.play("combat.melee.hit", 9, 1.2, 1, false, 1.2, 0.98); });
        for (int i = 1; i <= 5; i++) { int step = i; a.at(new double[] {2.2, 4.3, 6.6, 9.3, 10.5}[i - 1], () -> s.play("combat.link." + step, s.x, s.y, s.z, true, step == 5 ? 1 : 0.7, 1)); }
        a.at(12.6, () -> s.play("combat.shield_break", 8, 1.6, 3, false, 1.5, 1));
        a.at(15.5, () -> { s.play("wingman.fault.core", 8, 2.4, 3, false, 1, 0.85); s.play("combat.blast.small", 8, 2.4, 3, false, 3, 1); });
        a.at(17.4, () -> s.play("combat.blast.large", 14, 0.5, 10, false, 4, 1));
        a.at(20, () -> s.play("combat.blast.large", 45, 0.5, -20, false, 4, 1)).at(21, () -> s.play("combat.blast.large", 70, 0.5, 20, false, 4, 0.96)).at(22, () -> s.play("combat.blast.large", 24, 0.5, 8, false, 4, 1.04));
        return a.walk(0, 0.5, EAR, 0.5, 0).walk(26, 0.5, EAR, 0.5, 0).lasting(26);
    }

    /** 0.1.11.453: the listener dives into a lake on the thrusters, pushes through it and comes out; then a Wingman does the same, seen from the shore. */
    static Audition water() throws IOException {
        Audition a = new Audition(new Building().box(-60, -14, -60, 60, -13, 60, Substance.EARTH).box(-60, -12, -60, 60, 0, 60, Substance.WATER).box(-60, -12, -4, 1, 1, 6, Substance.EARTH));
        Studio s = a.studio;
        double[][] way = {{0, -40, 16, 20}, {2, -30, 16, 20}, {3.6, -6, 4, 20}, {4.4, 6, -5, 20}, {8, 40, -6, 20}, {9, 34, -5, 24}, {10, 20, 6, 24}, {11.5, 0.5, 14, 14}, {14, 0.5, EAR + 0.4, 0.5}, {31, 0.5, EAR + 0.4, 0.5}};
        for (double[] p : way) a.walk(p[0], p[1], p[2], p[3], 0);
        a.during(0, 14, t -> {
            double[] at = path(t, way);
            var c = s.craft(1, "quantum_flight", at[0], at[1] - 0.7, at[2]);
            c.own = true;
            c.variant = 2;
            c.wet = at[1] - 0.7 < 1;
            c.running = t < 13.4;
            c.thrust = t < 2 ? 0.4f : t < 10.5 ? 0.95f : 0.35f;
            c.boost = t > 2.2 && t < 4 ? 1 : 0;
        });
        double[][] other = {{0, 30, 24, -10}, {2, 30, 24, -10}, {3.2, 16, -3, -8}, {6.4, 26, -4, 12}, {7.4, 18, 12, 14}, {10, 8, 5, 6}, {14, 8, 5, 6}};
        a.during(17, 30.5, t -> {
            double[] at = path(t, other);
            var c = s.craft(2, "wingman_quantum", at[0], at[1], at[2]);
            c.variant = 2;
            c.wet = at[1] < 1;
            c.thrust = t < 2 ? 0.3f : t < 8 ? 0.95f : 0.35f;
            c.boost = t > 1.8 && t < 3 || t > 6.2 && t < 7.2 ? 1 : 0;
        });
        return a.lasting(31);
    }

    /** 0.1.11.454: a Wingman is struck in five ways and loses one part after the other; it is patched; then its suit is worked on in the bay. */
    static Audition damage() throws IOException {
        Audition a = new Audition(new Building().room(-7, 0, -6, 8, 6, 7, Substance.METAL));
        Studio s = a.studio;
        String[] hits = {"blade", "shot", "blast", "heat", "shock"}, parts = {"thrust", "core", "eyes", "arms", "link"};
        a.during(0, 40, t -> {
            var c = s.craft(10, "wingman_nano", 3, 2.2, 1);
            c.thrust = 0.4f;
            c.bearing = t > 12 ? 1 : 0;
            c.core = t > 17 ? 1 : 0;
            c.shell = t > 22 ? 1 : 0;
        });
        for (int i = 0; i < 5; i++) {
            String hit = "wingman.hit." + hits[i], part = "wingman.fault." + parts[i];
            a.at(1 + i * 2, () -> s.play(hit, 3, 2, 1, false)).at(2 + i * 2, () -> s.play(hit, 3, 2, 1, false)).at(12 + i * 5, () -> s.play(part, 3, 2, 1, false, 0.9, 1));
        }
        a.at(37, () -> s.play("wingman.rescue.patch", 3, 2, 1, false, 0.8, 1));
        String[] work = {"clamp", "panel", "extract", "weld", "weld", "weld", "fit", "test", "clear"};
        double[] when = {42, 43.5, 45, 51, 58, 66, 72, 73.5, 75.5};
        for (int i = 0; i < work.length; i++) { String step = "wingman.service." + work[i]; a.at(when[i], () -> s.play(step, 4, 1.5, 2, false, 0.8, 1)); }
        return a.walk(0, 0.5, EAR, 0.5, 0).walk(78, 0.5, EAR, 0.5, 0).lasting(78);
    }

    /** 0.1.11.454: the four voices of the radio over a working hall, each with its number; then what the suit says. */
    static Audition voices() throws IOException {
        Audition a = crowd();
        a.walk.clear();
        a.walk(0, 30, EAR, 13, 0);
        String[] names = {"sentinel", "recon", "vector", "bastion"}, numbers = {"one", "two", "three", "four"}, lines = {"rescuing", "break_drive", "reinforce", "caught"};
        double[] after = {0.55, 0.6, 0.6, 0.65};      // RadioTalk
        double at = 3;
        for (String line : lines) for (int i = 0; i < 4; i++, at += 3) {
            String voice = "tac.en." + names[i] + ".", number = voice + numbers[i], words = voice + line;
            a.at(at, () -> a.studio.play(number, 45, EAR, 13, true)).at(at + after[i], () -> a.studio.play(words, 45, EAR, 13, true));
        }
        for (String line : new String[] {"all_back", "eclipse_dark", "eclipse_over"}) { a.at(at, () -> a.studio.play("tac.en.suit." + line, 30, EAR, 13, true)); at += 3; }
        return a.lasting(at + 1);
    }

    /** 0.1.11.453: the end of a totality, heard from the inside: the pressure goes, the coolant runs, the valve closes. */
    static Audition cooling() throws IOException {
        Audition a = new Audition(new Building().room(-7, 0, -6, 8, 6, 7, Substance.MASONRY));
        Studio s = a.studio;
        a.at(1, () -> s.play("suit.totality_on", s.x, s.y, s.z, true)).at(6, () -> s.play("suit.totality_off", s.x, s.y, s.z, true));
        a.during(6.7, 18, t -> { var c = s.craft(3, "suit_cooling", s.x, s.y - 0.4, s.z); c.own = true; c.thrust = (float) (1 - t / 12); });
        return a.walk(0, 0.5, EAR, 0.5, 0).walk(20, 0.5, EAR, 0.5, 0).lasting(20);
    }

    /** 0.1.11.452: more than a base ever has: 300 machines, 24 bodies in flight, 14 shots a second. For the numbers, not for the ear. */
    static Audition stress() throws IOException {
        Audition a = crowd();
        Studio s = a.studio;
        a.walk.clear();
        a.walk(0, 3, EAR, 13, 0).walk(40, 58, EAR, 13, 0);
        String[] kinds = {"generator/block_steam_turbine", "wiring/transformer_lv_mv", "fusion/block_fusion_controller", "generator/block_nuclear_reactor_generator", "producer/block_pump_elc", "producer/block_steam_generator"};
        for (int i = 0; i < 60; i++) { Machine m = s.machine(kinds[i % 6], 2 + i, 6, i % 2 == 0 ? 1 : 25, true); m.load = 1; m.flow = 1; m.heat = 0.7f; m.speed = 1; }
        for (int i = 0; i < 24; i++) {
            int who = i;
            a.during(0, 40, t -> {
                double turn = t * (0.5 + who * 0.03) + who, far = 6 + who * 0.8;
                var c = s.craft(10 + who, new String[] {"wingman", "wingman_nano", "wingman_quantum"}[who % 3], s.x + far * Math.cos(turn), 6 + who % 4, 13 + 0.4 * far * Math.sin(turn));
                c.variant = who % 4;
                c.thrust = 0.7f;
                c.boost = Math.sin(t + who) > 0.7 ? 1 : 0;
            });
        }
        String[] shots = {"weapon.rifle.shot", "weapon.plasma.shot", "tool.laser.shot", "weapon.energy.hit", "weapon.rocket.launch"};
        for (int i = 0; i < 560; i++) { int shot = i; a.at(i / 14., () -> s.play(shots[shot % 5], s.x + shot % 9 - 4, 3, 9 + shot % 8, false)); }
        return a.lasting(40);
    }

    /** 0.1.11.452: five minutes of an ordinary day at the bench: does it tire? Twelve machines, small changes, now and then a flight past the window. */
    static Audition longer() throws IOException {
        Works w = new Works();
        w.running();
        for (int i = 8; i < w.hall.size(); i++) set(w.hall.get(i), false, Machine.Cause.NONE);
        Audition a = w.a;
        for (int i = 0; i < 8; i++) for (int t = 20 + i * 11; t < 280; t += 70 + i * 6) { Machine m = w.hall.get(i); w.stop(t, m); w.start(t + 6 + i % 3 * 2, m, 1); int what = t + i; a.at(t + 6, () -> m.variant = what % 6); }
        a.walk(0, 21, EAR, 8, 0).walk(60, 21, EAR, 8, 0).walk(70, 25, EAR, 13, 60).walk(140, 25, EAR, 13, 60).walk(155, 32.5, EAR + 4, 19, 0).walk(156, 25, EAR + 4, 19, 270).walk(235, 25, EAR + 4, 19, 270).walk(245, 8, EAR, 9, 300).walk(300, 8, EAR, 9, 300);
        for (int i = 0; i < 4; i++) {
            int who = i;
            double from = 45 + i * 62;
            a.during(from, from + 12, t -> { var c = a.studio.craft(60 + who, "wingman_nano", -60 + t * 12, 24, -14); c.thrust = 0.6f; c.variant = who % 4; });
        }
        return a.lasting(300);
    }

    /** What the game finds in each recording, and what is wrong with it: {@code recordings.tsv}. */
    static void recordings(Path to) throws IOException {
        Studio studio = new Studio(new Building());
        var loops = studio.kinds.loops();
        StringBuilder out = new StringBuilder("sound\tseconds\tLUFS\tlow %\tmid %\thigh %\tsharpness\thum Hz\tcycle s\trhythm\tjumps\tremarks\n");
        for (String sound : studio.kinds.sounds()) {
            boolean loop = loops.contains(sound);
            var sample = studio.sample(sound, 0);
            var info = sample.info;
            List<String> remarks = new ArrayList<>();
            if (sample.modelled()) remarks.add("score");
            if (loop && info.jumps().length < 8) remarks.add("repeats");
            if (info.sharpness() > 0.14) remarks.add("sharp");
            if (!sample.modelled() && info.loudness() < -34) remarks.add("quiet");
            if (!sample.modelled() && info.loudness() > -14) remarks.add("hot");
            out.append(String.format(java.util.Locale.ROOT, "%s\t%.1f\t%.1f\t%.0f\t%.0f\t%.0f\t%.3f\t%.1f\t%.2f\t%.2f\t%d\t%s%n", sound.substring(sound.indexOf(':') + 1), sample.seconds(), info.loudness(),
                100 * info.bands()[0], 100 * info.bands()[1], 100 * info.bands()[2], info.sharpness(), info.hum(), info.cycle(), info.rhythm(), info.jumps().length, String.join(" ", remarks)));
        }
        java.nio.file.Files.createDirectories(to);
        java.nio.file.Files.writeString(to.resolve("recordings.tsv"), out);
        System.out.print(out);
    }

    /** A long run of the busiest places without headphones: does it stay clean, as loud as at first, and does the audio thread allocate? */
    static void soak(double minutes, int seed) throws IOException {
        Audition a = seed % 3 == 0 ? longer() : seed % 3 == 1 ? squad() : reactor();
        List<float[][]> out = new ArrayList<>();
        double once = a.seconds, sum = 0, dc = 0, first = 0, peak = 0;
        long broken = 0, blocks = 0;
        System.out.printf("soak %d:", seed);
        for (double time = 0; time < minutes * 60; time += Studio.STEP) {
            if (time < once * 0.6) a.cue(time);   // after that it goes on as it is
            else if (seed % 3 == 1) for (int i = 0; i < 6; i++) a.studio.craft(10 + i, "wingman_nano", 14 * Math.cos(time * 0.3 + i), 5, 14 * Math.sin(time * 0.3 + i)).thrust = 0.5f;
            out.clear();
            a.studio.step(out);
            for (float[][] block : out) {
                blocks++;
                for (float[] speaker : block) for (float v : speaker) {
                    if (!Float.isFinite(v)) broken++;
                    sum += v * v;
                    dc += v;
                    peak = Math.max(peak, Math.abs(v));
                }
            }
            if (Math.floor((time + Studio.STEP) / 120) > Math.floor(time / 120)) {
                double level = 10 * Math.log10(sum / (blocks * 480. * Speakers.COUNT) + 1e-12);
                if (first == 0) first = level;
                System.out.printf(" %.1f", level);
                sum = 0;
                blocks = 0;
            }
        }
        System.out.printf(" dB each two minutes; broken numbers %d, highest %.2f, dc %.1e, %d bytes allocated by the mixer after the first minute, 99 of 100 blocks under %.2f ms%n", broken, peak, dc / (minutes * 60 * 48000 * Speakers.COUNT), a.studio.allocated, a.studio.share(0.99));
    }

    interface Scene { Audition build() throws IOException; }

    public static void main(String[] args) throws Exception {
        Path to = Path.of(args.length > 0 ? args[0] : "build/acoustics");
        if (args.length > 1 && args[1].equals("recordings")) { recordings(to); return; }
        if (args.length > 1 && args[1].startsWith("soak")) { soak(args.length > 2 ? Double.parseDouble(args[2]) : 20, args[1].length() > 4 ? Integer.parseInt(args[1].substring(4)) : 0); return; }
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
        scenes.put("day", Audition::day);
        scenes.put("flyby", Audition::flyby);
        scenes.put("radio", Audition::radio);
        scenes.put("turbine", Audition::turbine);
        scenes.put("reactor", Audition::reactor);
        scenes.put("failure", Audition::failure);
        scenes.put("hangar", Audition::hangar);
        scenes.put("base", Audition::base);
        scenes.put("suits", Audition::suits);
        scenes.put("squad", Audition::squad);
        scenes.put("fight", Audition::fight);
        scenes.put("water", Audition::water);
        scenes.put("cooling", Audition::cooling);
        scenes.put("damage", Audition::damage);
        scenes.put("voices", Audition::voices);
        scenes.put("stress", Audition::stress);
        scenes.put("longer", Audition::longer);
        return scenes;
    }
}
