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
 * Every machine that runs around the listener, and what of it is heard. Twenty times a second it turns them into voices of a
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
    private static final int SOLOS = 40, ALIKE = 4;
    /** dB that bring a usual machine at two metres to about -25 LUFS. */
    private static final double LEVEL = 5;
    /** Power at the ear from which on a machine is worth a subtitle: about fourteen blocks in the open. */
    private static final double AUDIBLE = 5e-3;
    /** Ten machines of a kind sound like four: exponent of the sum of their powers. */
    private static final double CROWD = 0.6;

    /** Hears of every sound that begins, for the subtitles. */
    public interface Captions { void begins(String sound, Emitter from); }

    private final Library library;
    private final Shots shots;
    public Captions captions = (sound, from) -> {};
    private final Map<Long, Machine> machines = new HashMap<>();
    /** Places taken in the row of each kind. */
    private final Map<Kind, java.util.BitSet> slots = new HashMap<>();
    final Route.Rooms rooms = new Route.Rooms(new Room(), new Room());
    private double now;
    private long serial;
    private int solos, crowds;
    /** Whose voice stands in which slot of the frame. */
    private final List<Machine> own = new ArrayList<>();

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

    Plant(Library library, Shots shots) {
        this.library = library;
        this.shots = shots;
    }

    public Collection<Machine> machines() { return machines.values(); }
    public Machine machine(long key) { return machines.get(key); }
    public Route.Rooms rooms() { return rooms; }
    /** Machines that need a way to the ear. */
    void emitters(List<Emitter> out) { for (Machine machine : machines.values()) if (machine.sounds()) out.add(machine); }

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

    /** The machine whose middle is here, if its way is known. */
    Emitter at(double x, double y, double z) {
        for (Machine machine : machines.values())
            if (machine.routed && Math.abs(machine.x - x) < 0.6 && Math.abs(machine.y - y) < 0.6 && Math.abs(machine.z - z) < 0.6) return machine;
        return null;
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
        boolean fault = event.equals("no_power") || event.equals("blocked");
        shots.play(layer.sound(machine.variant), sample, fault ? Cue.FAULT : Cue.PART, machine, null, false, machine.kind.level() + layer.gain(), (float) (layer.pitch() * (0.97 + 0.06 * chance(machine))));
        return true;
    }

    /** Nobody listens: what sounded once is over when somebody listens again. */
    void hush() {
        shots.clear(Cue.Group.MACHINE);
        late.clear();
    }

    @Override
    public double chance(Machine machine) { return (Dsp.mix(++serial * 31 + machine.identity) >>> 40) / (double) (1 << 24); }

    private final List<Part> parts = new ArrayList<>();
    private final Map<Sample, Crowd> crowd = new HashMap<>();
    private final float[] unit = new float[Frame.POWERS];
    final float[] door = new float[Speakers.MATRIX];
    private static final float[] ONE = {1, 1, 1};

    /**
     * One step of {@code dt} seconds. (ex, ey, ez) is the ear, (lx, ly, lz) the direction of the eyes; {@code used} is the key of
     * the machine whose screen is open, 0 without one.
     */
    void tick(double dt, double ex, double ey, double ez, double lx, double ly, double lz, long used, Frame frame) {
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
        double loudest = parts.isEmpty() ? 0 : parts.getFirst().arrived;
        solos = 0;
        own.clear();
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
                own.add(machine);
                all.alone++;
                machine.solo = true;
                voice.identity = machine.identity;
                voice.rate = (float) part.rate;
                Kind.Layer layer = machine.kind.layers().get(part.index);
                // What the others drown need not be performed: there the loop will do.
                voice.live = machine.live = part.arrived > loudest * (machine.live ? 3e-4 : 1e-3);
                voice.turn = (float) machine.turn(layer);
                voice.work = (float) machine.work(layer);
                voice.bend = layer.pitch();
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
    }

    /** The listener races past: the voices of single machines bend. {@code share} 0..1 brings it in gently. */
    void passed(double vx, double vy, double vz, double share, double ex, double ey, double ez, Frame frame) {
        for (int i = 0; i < own.size(); i++) {
            Machine machine = own.get(i);
            double dx = machine.x - ex, dy = machine.y - ey, dz = machine.z - ez, d = Math.sqrt(dx * dx + dy * dy + dz * dz) + 1e-6;
            float bend = (float) Math.pow(Craft.doppler(dx / d, dy / d, dz / d, 0, 0, 0, vx, vy, vz), share);
            frame.slot(i).rate *= bend;
            frame.slot(i).bend *= bend;
        }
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
            // What is worked out gets dull by itself when it turns slowly.
            double dull = sample.modelled() ? 0.4 * slow : slow;
            double db = LEVEL + kind.level() + layer.gain() + 20 * Math.log10(amplitude);
            part.level[0] = Math.pow(10, (db - 2 * familiar + look) / 10);
            part.level[1] = Math.pow(10, (db - 5 * familiar + 2 * look - 3 * dull + Math.clamp(push, -1, 1.5)) / 10);
            // Slowly turning things are dull, overclocked ones are bright.
            part.level[2] = Math.pow(10, (db - 7.5 * familiar + 2 * look - 9 * dull + Math.clamp(3 * push, -3, 4)) / 10);
            double[] bands = sample.info.bands();
            part.arrived = part.level[0] * low * bands[0] + part.level[1] * mid * bands[1] + part.level[2] * high * bands[2];
            parts.add(part);
        }
    }

    public String describe() {
        int sounding = 0;
        for (Machine machine : machines.values()) if (machine.sounds()) sounding++;
        return sounding + " machines, " + solos + " own voices, " + crowds + " crowds";
    }
}
