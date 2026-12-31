// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.model;

import com.miophas.singularity_iteration.common.client.acoustics.dsp.Dsp;
import com.miophas.singularity_iteration.common.client.acoustics.dsp.Frame;
import com.miophas.singularity_iteration.common.client.acoustics.dsp.Sample;
import com.miophas.singularity_iteration.common.client.acoustics.dsp.Speakers;
import com.miophas.singularity_iteration.common.client.acoustics.field.Room;
import com.miophas.singularity_iteration.common.client.acoustics.field.Route;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Everything that runs around the listener, and what of it is heard. Twenty times a second it turns the machines into one
 * {@link Frame}.
 *
 * <p>No machine is ever left out for want of a voice. The machines that matter most now have a voice of their own, with their own
 * colour, speed and phase; all others of a recording share one voice that carries the sum of their powers, from their true
 * directions. Walking up to a machine takes it out of the crowd.
 */
public final class Plant implements Machine.Events {
    /** Where recordings come from. Null while one is still being read, or when it does not exist. */
    public interface Library { Sample sample(String sound, long pick); }

    /** Machines that may have a voice of their own, and how many of them may use one recording. */
    private static final int SOLOS = 40, ALIKE = 4, SHOTS = 14;
    /** dB that bring a usual machine at two metres to about -25 LUFS. */
    private static final double LEVEL = 5;
    /** Power at the ear from which on a machine is worth a subtitle: about fourteen blocks in the open. */
    private static final double AUDIBLE = 5e-3;
    /** Ten machines of a kind sound like four: exponent of the sum of their powers. */
    private static final double CROWD = 0.6;

    /** Hears of every sound that begins, for the subtitles. */
    public interface Captions { void begins(String sound, Emitter from); }

    private final Library library;
    public Captions captions = (sound, from) -> {};
    private final Map<Long, Machine> machines = new HashMap<>();
    /** Places taken in the row of each kind. */
    private final Map<Kind, java.util.BitSet> slots = new HashMap<>();
    private final Route.Rooms rooms = new Route.Rooms(new Room(), new Room());
    private final List<Shot> shots = new ArrayList<>();
    private double now;
    private long serial;
    private int solos, crowds;

    /** One sound that plays once. */
    private static final class Shot {
        long id;
        Sample sample;
        Emitter from;
        double gain, age;
        float rate;
        boolean playing;
        /** Whose caption is still to be shown. */
        String sound;
    }

    /** A part of a machine in this picture. */
    private static final class Part {
        Machine machine;
        int index;
        Sample sample;
        double rate, arrived;
        final double[] level = new double[3];
    }

    private static final class Crowd {
        Sample sample;
        double sum, most, rate, weight;
        int alone;
        final float[] power = new float[Frame.POWERS];
    }

    public Plant(Library library) { this.library = library; }

    public Collection<Machine> machines() { return machines.values(); }
    public Machine machine(long key) { return machines.get(key); }
    public Route.Rooms rooms() { return rooms; }
    /** Emitters that need a way to the ear: the machines and the single sounds. */
    public List<Emitter> emitters() {
        List<Emitter> out = new ArrayList<>(machines.size() + shots.size());
        for (Machine machine : machines.values()) if (machine.sounds()) out.add(machine);
        for (Shot shot : shots) if (!(shot.from instanceof Machine)) out.add(shot.from);
        return out;
    }

    /** The machine at this place, new if it was not there. The caller fills in what the server says. */
    public Machine report(long key, Kind kind, double x, double y, double z) {
        Machine machine = machines.get(key);
        if (machine == null || machine.kind != kind) {
            if (machine != null) leave(machine);
            machine = new Machine(key, kind);
            machine.slot = slot(kind);
            machines.put(key, machine);
        }
        machine.x = x;
        machine.y = y;
        machine.z = z;
        machine.unseen = 0;
        return machine;
    }

    private int slot(Kind kind) {
        java.util.BitSet used = slots.computeIfAbsent(kind, k -> new java.util.BitSet());
        int slot = used.nextClearBit(0);
        used.set(slot);
        return slot;
    }

    private void leave(Machine machine) {
        java.util.BitSet used = slots.get(machine.kind);
        if (used != null) used.clear(machine.slot);
    }

    public void remove(long key) {
        Machine machine = machines.remove(key);
        if (machine != null) leave(machine);
    }

    public void clear() {
        machines.clear();
        slots.clear();
        hush();
    }

    /** A sound of the game itself (a finished job) that belongs into this acoustics. False when it cannot be played here. */
    public boolean play(String sound, double x, double y, double z, double volume, double pitch) {
        Sample sample = library.sample(sound, serial);
        if (sample == null) return false;
        Emitter from = null;
        for (Machine machine : machines.values())
            if (machine.routed && Math.abs(machine.x - x) < 0.6 && Math.abs(machine.y - y) < 0.6 && Math.abs(machine.z - z) < 0.6) from = machine;
        if (from == null) {
            from = new Emitter();
            from.x = x; from.y = y; from.z = z;
        }
        shoot(sound, sample, from, Dsp.db(volume), (float) pitch);
        return true;
    }

    private void shoot(String sound, Sample sample, Emitter from, double db, float rate) {
        int same = 0;
        double age = 99;
        for (Shot shot : shots) if (shot.sample.name.equals(sample.name)) { same++; age = Math.min(age, shot.age); }
        // Ten machines that finish together are one event, not ten.
        if (same >= 3 || shots.size() >= SHOTS || age < 0.09) return;
        Shot shot = new Shot();
        shot.sound = sound;
        shot.id = Dsp.mix(++serial ^ 0x7ee1) | 1;
        shot.sample = sample;
        shot.from = from;
        shot.gain = db - 4 * same;
        shot.rate = rate;
        shots.add(shot);
    }

    /** Changes whose recording or whose way through the building is not there yet. */
    private final List<Late> late = new ArrayList<>();
    private record Late(Machine machine, String event, double until) {}

    @Override
    public void on(Machine machine, String event) {
        if (!cue(machine, event)) late.add(new Late(machine, event, now + 0.6));
    }

    /** False when it has to be tried again in a moment. */
    private boolean cue(Machine machine, String event) {
        Kind.Layer layer = machine.kind.events().get(event);
        if (layer == null) return true;
        Sample sample = library.sample(layer.sound(machine.variant), ++serial);
        if (sample == null || !machine.routed) return false;
        shoot(layer.sound(machine.variant), sample, machine, machine.kind.level() + layer.gain(), (float) (layer.pitch() * (0.97 + 0.06 * chance(machine))));
        return true;
    }

    /** Nobody listens: what sounded once is over when somebody listens again. */
    public void hush() {
        shots.clear();
        late.clear();
    }

    @Override
    public double chance(Machine machine) { return (Dsp.mix(++serial * 31 + machine.identity) >>> 40) / (double) (1 << 24); }

    private final List<Part> parts = new ArrayList<>();
    private final Map<Sample, Crowd> crowd = new HashMap<>();
    private final float[] unit = new float[Frame.POWERS], door = new float[Speakers.MATRIX];
    private static final float[] ONE = {1, 1, 1};

    /**
     * One step of {@code dt} seconds. (ex, ey, ez) is the ear, (lx, ly, lz) the direction of the eyes; {@code used} is the key of
     * the machine whose screen is open, 0 without one.
     */
    public void tick(double dt, double ex, double ey, double ez, double lx, double ly, double lz, long used, Frame frame) {
        now += dt;
        parts.clear();
        crowd.clear();
        java.util.Arrays.fill(door, 0);
        late.removeIf(one -> one.until < now || cue(one.machine, one.event));
        for (Iterator<Machine> all = machines.values().iterator(); all.hasNext(); ) {
            Machine machine = all.next();
            machine.unseen += dt;
            if (machine.unseen > 1.5) machine.running = false;
            if (machine.unseen > 3 && !machine.sounds()) {
                all.remove();
                leave(machine);
                continue;
            }
            machine.live(dt, this);
            if (!machine.routed || !machine.sounds() && machine.warmth < 0.02) { machine.weight = 0; continue; }
            attend(machine, dt, ex, ey, ez, lx, ly, lz, used);
            hear(machine, ex, ey, ez);
            // One caption when it comes within earshot, as a new sound of the game would give.
            boolean audible = machine.weight > AUDIBLE && machine.motion > 0.3;
            if (audible && !machine.told) captions.begins(machine.kind.layers().get(0).sound(machine.variant), machine);
            machine.told = audible || machine.told && machine.weight > AUDIBLE / 8;
        }
        for (Part part : parts) {
            Crowd all = crowd.computeIfAbsent(part.sample, sample -> new Crowd());
            all.sample = part.sample;
            all.sum += part.arrived;
            all.most = Math.max(all.most, part.arrived);
        }
        // Whoever had a voice keeps it unless another is clearly louder.
        parts.sort((a, b) -> Double.compare(b.arrived * (b.machine.solo ? 2 : 1), a.arrived * (a.machine.solo ? 2 : 1)));
        for (Part part : parts) part.machine.solo = false;
        solos = 0;
        for (Part part : parts) {
            Crowd all = crowd.get(part.sample);
            Machine machine = part.machine;
            double share = Math.pow(all.sum / all.most, CROWD - 1);
            for (int b = 0; b < 3; b++) part.level[b] *= share;
            java.util.Arrays.fill(unit, 0);
            machine.route.add(unit, machine.x, machine.y, machine.z, ex, ey, ez, ONE, machine.kind.radius(), Math.pow(10, machine.kind.floor() / 10), rooms);
            Frame.Slot voice = null;
            if (solos < SOLOS && all.alone < ALIKE && part.arrived > 1e-7) voice = frame.add(Dsp.mix(machine.key * 8 + part.index) | 1, part.sample);
            if (voice != null) {
                solos++;
                all.alone++;
                machine.solo = true;
                voice.identity = machine.identity;
                voice.rate = (float) part.rate;
                voice.phase = now / part.sample.seconds() + machine.slot * 0.6180339887;
                voice.in = 0.09f;
                voice.out = 0.22f;
                scale(unit, part.level, voice.power);
            } else {
                all.weight += part.arrived;
                all.rate += part.arrived * part.rate;
                scale(unit, part.level, all.power);
            }
            double beyond = 0;
            for (int b = 0; b < 3; b++) beyond += unit[Frame.THERE + b] * part.level[b];
            if (beyond > 0) {
                Route.Way in = machine.route.opening();
                Speakers.add(door, in.x - ex, in.y - ey, in.z - ez, 0.3, beyond, 0, 0);
            }
        }
        crowds = 0;
        for (Crowd all : crowd.values()) {
            if (all.weight < 1e-9) continue;
            Frame.Slot voice = frame.add(Dsp.mix(all.sample.name.hashCode()) | 1, all.sample);
            if (voice == null) break;
            crowds++;
            voice.rate = (float) (all.rate / all.weight);
            voice.phase = now / all.sample.seconds() + 0.37;
            voice.in = 0.25f;
            voice.out = 0.35f;
            System.arraycopy(all.power, 0, voice.power, 0, Frame.POWERS);
        }
        single(dt, ex, ey, ez, frame);
        rooms.here().put(frame.here);
        rooms.there().put(frame.there);
        double sum = 0;
        for (int s = 0; s < Speakers.COUNT; s++) sum += door[s * 3];
        if (sum > 0) for (int s = 0; s < Speakers.COUNT; s++) frame.door[s] = (float) (door[s * 3] / sum);
    }

    private static void scale(float[] unit, double[] level, float[] to) {
        for (int i = 0; i < Frame.POWERS; i++) to[i] += (float) (unit[i] * level[i % 3]);
    }

    /** The eyes turn the ears: what the player looks at or works on stays present, the rest may become familiar. */
    private static void attend(Machine machine, double dt, double ex, double ey, double ez, double lx, double ly, double lz, long used) {
        double dx = machine.x - ex, dy = machine.y - ey, dz = machine.z - ez, d = Math.sqrt(dx * dx + dy * dy + dz * dz) + 1e-6;
        double facing = (dx * lx + dy * ly + dz * lz) / d, wide = Math.cos(Math.min(1, 0.12 + 0.6 / d));
        double wish = machine.key == used ? 1 : d < 12 && machine.route.sight() > 0.5 && facing > wide ? Dsp.smooth((13 - d) / 6) : 0;
        machine.attention += (wish - machine.attention) * -Math.expm1(-dt / (wish > machine.attention ? 0.35 : 2.5));
        boolean sight = machine.route.sight() > 0.5;
        // Coming through the door, one hears the hall anew.
        if (sight && !machine.inSight) machine.steady *= 0.45;
        machine.inSight = sight;
    }

    private void hear(Machine machine, double ex, double ey, double ez) {
        Kind kind = machine.kind;
        double familiar = machine.familiar(), look = machine.attention, slow = 1 - Math.min(1, machine.motion), push = machine.shownLoad - 1;
        java.util.Arrays.fill(unit, 0);
        machine.weight = Math.pow(10, kind.level() / 10) * machine.route.add(unit, machine.x, machine.y, machine.z, ex, ey, ez, ONE, kind.radius(), Math.pow(10, kind.floor() / 10), rooms);
        double low = 0, mid = 0, high = 0;
        for (int i = 0; i < Frame.POWERS; i += 3) { low += unit[i]; mid += unit[i + 1]; high += unit[i + 2]; }
        for (int i = 0; i < kind.layers().size(); i++) {
            Kind.Layer layer = kind.layers().get(i);
            double amplitude = machine.amplitude(layer);
            if (amplitude < 0.012) continue;
            Sample sample = library.sample(layer.sound(machine.variant), 0);
            if (sample == null) continue;
            Part part = new Part();
            part.machine = machine;
            part.index = i;
            part.sample = sample;
            part.rate = machine.rate(layer);
            double db = LEVEL + kind.level() + layer.gain() + 20 * Math.log10(amplitude);
            part.level[0] = Math.pow(10, (db - 2 * familiar + look) / 10);
            part.level[1] = Math.pow(10, (db - 5 * familiar + 2 * look - 3 * slow + Math.clamp(push, -1, 1.5)) / 10);
            // Slowly turning things are dull, overclocked ones are bright.
            part.level[2] = Math.pow(10, (db - 7.5 * familiar + 2 * look - 9 * slow + Math.clamp(3 * push, -3, 4)) / 10);
            double[] bands = sample.info.bands();
            part.arrived = part.level[0] * low * bands[0] + part.level[1] * mid * bands[1] + part.level[2] * high * bands[2];
            parts.add(part);
        }
    }

    private void single(double dt, double ex, double ey, double ez, Frame frame) {
        for (Iterator<Shot> all = shots.iterator(); all.hasNext(); ) {
            Shot shot = all.next();
            shot.age += dt;
            // A new place waits a moment for its way through the building.
            if (!shot.playing && !shot.from.routed && shot.age < 0.2) continue;
            if (!shot.playing) { shot.playing = true; shot.age = 0; }
            if (shot.age > shot.sample.seconds() / shot.rate + 0.1) { all.remove(); continue; }
            Frame.Slot voice = frame.add(shot.id, shot.sample);
            if (voice == null) continue;
            voice.rate = shot.rate;
            voice.in = 0.001f;
            float power = (float) Math.pow(10, (LEVEL + shot.gain) / 10);
            double arrived = shot.from.route.add(voice.power, shot.from.x, shot.from.y, shot.from.z, ex, ey, ez, new float[] {power, power, power}, 0.8, 0, rooms);
            if (shot.sound != null && arrived > AUDIBLE * 0.3 * Math.pow(10, LEVEL / 10)) captions.begins(shot.sound, shot.from);
            shot.sound = null;
        }
    }

    public String describe() {
        int sounding = 0;
        for (Machine machine : machines.values()) if (machine.sounds()) sounding++;
        return sounding + " machines, " + solos + " own voices, " + crowds + " crowds, " + shots.size() + " single";
    }
}
