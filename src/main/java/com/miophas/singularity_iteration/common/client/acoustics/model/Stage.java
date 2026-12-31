// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.model;

import com.miophas.singularity_iteration.common.client.acoustics.dsp.Dsp;
import com.miophas.singularity_iteration.common.client.acoustics.dsp.Frame;
import com.miophas.singularity_iteration.common.client.acoustics.dsp.Mixer;
import com.miophas.singularity_iteration.common.client.acoustics.dsp.Sample;
import com.miophas.singularity_iteration.common.client.acoustics.dsp.Speakers;
import com.miophas.singularity_iteration.common.client.acoustics.field.Route;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * 0.1.11.451: one world of sound. The machines ({@link Plant}), the bodies in flight ({@link Craft}) and everything that sounds
 * once ({@link Shots}) share the building, the voices and the attention of the listener; here it is decided who steps back.
 *
 * <p>Nearest crafts keep all their parts, the next ones only the loudest, the rest of a squad becomes one voice from many
 * directions.
 */
public final class Stage {
    private static final int WHOLE = 4, SINGLE = 7;
    /** m/s from which on the listener hears a machine he passes bend its pitch. Walking past it leaves its hum alone. */
    private static final double SWIFT = 14;

    private final Plant.Library library;
    public final Shots shots = new Shots();
    public final Plant plant;
    private final Map<Long, Craft> crafts = new HashMap<>();
    private double now, came, px, py, pz, evx, evy, evz;
    private boolean placed;
    private int voices;

    private static final class Part {
        Craft craft;
        CraftKind.Layer layer;
        int index;
        Sample sample;
        /** At the craft, and at the ear if nothing stood between. */
        double db, heard;
    }

    public Stage(Plant.Library library) {
        this.library = library;
        plant = new Plant(library, shots);
    }

    public Route.Rooms rooms() { return plant.rooms; }
    public Collection<Craft> crafts() { return crafts.values(); }
    public void captions(Plant.Captions captions) { plant.captions = shots.captions = captions; }

    /** Whatever needs a way to the ear. {@code moving}: only what may have moved since the last time. */
    public List<Emitter> emitters(boolean moving) {
        List<Emitter> out = new ArrayList<>();
        if (!moving) plant.emitters(out);
        for (Craft craft : crafts.values()) if (!craft.own && craft.sounds() && (!moving || craft.strayed(now))) out.add(craft);
        if (moving) {
            List<Emitter> single = new ArrayList<>();
            plant.emitters(single);
            shots.emitters(single);
            for (Emitter one : single) if (!one.routed) out.add(one);
        } else shots.emitters(out);
        return out;
    }

    /** The craft with this key, new if it was not there; the caller says what it does. */
    public Craft craft(long key, CraftKind kind, double x, double y, double z) {
        Craft craft = crafts.get(key);
        if (craft == null || craft.kind != kind) crafts.put(key, craft = new Craft(key, kind));
        craft.x = x;
        craft.y = y;
        craft.z = z;
        craft.unseen = 0;
        return craft;
    }

    /**
     * A sound of the game that plays once. {@code own}: the listener makes it and hears it from the inside. False when it cannot
     * be played here (its recording is not read yet, or nobody knows it).
     */
    public boolean play(String sound, Cue cue, double x, double y, double z, double volume, double pitch, boolean own) {
        Sample sample = library.sample(sound, Dsp.mix((long) (now * 1000) + shots.size()) >>> 3);
        if (sample == null) return false;
        double db = Math.clamp(Dsp.db(volume), -40, 3);
        Emitter from = null;
        Craft body = null;
        if (!own && cue.group() == Cue.Group.MACHINE) from = plant.at(x, y, z);
        if (from == null) {
            from = new Emitter();
            from.x = x; from.y = y; from.z = z;
            double near = 6;
            for (Craft craft : crafts.values()) {
                double dx = craft.x - x, dy = craft.y - y, dz = craft.z - z, d = dx * dx + dy * dy + dz * dz;
                if (!own && craft.routed && !craft.own && d < near) { near = d; body = craft; }
            }
        }
        boolean heardIt = shots.play(sound, sample, cue, from, body, own && cue.inside(), db, (float) pitch);
        heard.addFirst(new Heard(now, sound, own, heardIt));
        if (heard.size() > 16) heard.removeLast();
        return true;
    }

    /** A single sound that was asked for; {@code played} false: there were too many like it, or more important ones. */
    public record Heard(double at, String sound, boolean own, boolean played) {}
    private final java.util.ArrayDeque<Heard> heard = new java.util.ArrayDeque<>();

    /** The last single sounds, the newest first, for the curious. */
    public List<Heard> heard() { return List.copyOf(heard); }
    public double now() { return now; }

    /** Nobody listens: what sounded once is over when somebody listens again. */
    public void hush() {
        plant.hush();
        shots.clear();
    }

    /** The machines are muted, nothing else is. */
    public void hushPlant() { plant.hush(); }

    public void clear() {
        crafts.clear();
        shots.clear();
        plant.clear();
        placed = false;
    }

    private final List<Part> parts = new ArrayList<>();
    private final Map<Sample, Frame.Slot> chorus = new HashMap<>();
    /** Seconds after which what is new was not there before; metres within which it did not come from far away. */
    private static final double SETTLED = 1, NEAR = 48;
    private final float[] level = new float[3];

    /**
     * One step of {@code dt} seconds. (ex, ey, ez) is the ear, (lx, ly, lz) the direction of the eyes; {@code used} is the key of
     * the machine whose screen is open, 0 without one; {@code inside} whether the ear is in the head of the player.
     */
    public void tick(double dt, double ex, double ey, double ez, double lx, double ly, double lz, long used, boolean inside, Frame frame) {
        now += dt;
        double dx = (ex - px) * 20, dy = (ey - py) * 20, dz = (ez - pz) * 20;
        if (!placed || dx * dx + dy * dy + dz * dz > 280 * 280) {   // the ear is somewhere else: what it finds there was there before
            evx = evy = evz = 0;
            came = now;
        } else {
            evx += (dx - evx) * 0.4;
            evy += (dy - evy) * 0.4;
            evz += (dz - evz) * 0.4;
        }
        placed = true;
        px = ex; py = ey; pz = ez;
        plant.tick(dt, ex, ey, ez, lx, ly, lz, used, frame);
        double fast = Math.sqrt(evx * evx + evy * evy + evz * evz);
        if (fast > SWIFT) plant.passed(evx, evy, evz, Math.min(1, (fast - SWIFT) / 12), ex, ey, ez, frame);
        fly(dt, ex, ey, ez, inside, frame);
        shots.tick(dt, ex, ey, ez, evx, evy, evz, plant.rooms, frame);
        plant.rooms.here().put(frame.here);
        plant.rooms.there().put(frame.there);
        double sum = 0;
        for (int s = 0; s < Speakers.WORLD; s++) sum += plant.door[s * 3];
        if (sum > 0) for (int s = 0; s < Speakers.WORLD; s++) frame.door[s] = (float) (plant.door[s * 3] / sum);
        // The wind in the ears covers a plant that is flown over.
        frame.gain[Mixer.PLANT] *= Dsp.gain(-shots.dip() - (inside ? 7 * Dsp.smooth((fast - 25) / 60) : 0));
    }

    private void fly(double dt, double ex, double ey, double ez, boolean inside, Frame frame) {
        parts.clear();
        chorus.clear();
        for (Iterator<Craft> all = crafts.values().iterator(); all.hasNext(); ) {
            Craft craft = all.next();
            craft.unseen += dt;
            if (craft.unseen > 0.4) craft.running = false;
            if (craft.unseen > 2 && !craft.sounds()) { all.remove(); continue; }
            double dx = craft.x - ex, dy = craft.y - ey, dz = craft.z - ez, d = Math.sqrt(dx * dx + dy * dy + dz * dz) + 1e-6;
            // 0.1.11.453: before, nothing that was new ever started: a pack lit in silence and was at full power at once.
            craft.begins = craft.own ? now > SETTLED : now - came > SETTLED && d < NEAR;
            String event = craft.live(dt);
            craft.arrived = 0;
            if (!craft.sounds()) continue;
            if (event != null) cue(craft, event, inside);
            if (!craft.own && (!craft.routed || d > craft.kind.reach())) continue;
            // The last quarter of the reach fades, so nothing begins or ends out there.
            double side = craft.own ? 0 : craft.facing(dx / d, dy / d, dz / d) - 30 * Dsp.smooth((d / craft.kind.reach() - 0.75) / 0.25);
            for (int i = 0; i < craft.kind.layers().size(); i++) {
                CraftKind.Layer layer = craft.kind.layers().get(i);
                double db = craft.kind.level() + craft.level(layer, craft.own && inside) + side;
                String sound = layer.sound(craft.variant);
                if (db < -45 || sound.isEmpty()) continue;
                Sample sample = library.sample(sound, 0);
                if (sample == null) continue;
                Part part = new Part();
                part.craft = craft;
                part.layer = layer;
                part.index = i;
                part.sample = sample;
                part.db = db;
                part.heard = craft.own ? db : db - 20 * Math.log10(1 + d / craft.kind.carry());
                craft.arrived += Dsp.fromDb(part.heard);
                parts.add(part);
            }
        }
        List<Craft> rank = new ArrayList<>(crafts.values());
        rank.sort((a, b) -> Double.compare(b.own ? 1e9 : b.arrived, a.own ? 1e9 : a.arrived));
        parts.sort((a, b) -> Double.compare(b.heard, a.heard));
        java.util.Set<Craft> named = new java.util.HashSet<>();
        voices = 0;
        for (Part part : parts) {
            Craft craft = part.craft;
            int place = rank.indexOf(craft);
            boolean first = named.add(craft);
            if (place >= WHOLE && !first) continue;
            double db = part.db - 5 * craft.familiar() - (craft.own ? 0.25 : 0.5) * shots.dip();
            double power = Dsp.fromDb(db), dx = craft.x - ex, dy = craft.y - ey, dz = craft.z - ez, d = Math.sqrt(dx * dx + dy * dy + dz * dz) + 1e-6;
            Frame.Slot voice;
            if (place < WHOLE + SINGLE) voice = frame.add(Dsp.mix(craft.key * 16 + part.index + 0x77 + 0x9e37L * craft.variant) | 1, part.sample);
            else if ((voice = chorus.get(part.sample)) == null) {
                voice = frame.add(Dsp.mix(part.sample.name.hashCode() + 0x5c0) | 1, part.sample);
                if (voice != null) chorus.put(part.sample, voice);
            }
            if (voice == null) break;
            voices++;
            voice.bus = Mixer.LIVE;
            voice.identity = place < WHOLE + SINGLE ? craft.identity : 0;
            voice.phase = now / part.sample.seconds() + (craft.identity >>> 40 & 1023) / 1023.;
            voice.turn = (float) craft.rate(part.layer);
            voice.bend = (float) (craft.own && inside ? 1 : Craft.doppler(dx / d, dy / d, dz / d, craft.vx, craft.vy, craft.vz, evx, evy, evz));
            voice.rate = voice.turn * voice.bend;
            voice.work = (float) craft.work(part.layer);
            voice.live = place < WHOLE + SINGLE;
            voice.in = 0.05f;
            voice.out = 0.12f;
            if (craft.own && inside) {
                // Through the frame of the suit: the body of the sound, without its air. Long steady flight becomes a carpet.
                level[0] = (float) power;
                level[1] = (float) (power * Dsp.fromDb(-3 - 3 * craft.familiar()));
                level[2] = (float) (power * Dsp.fromDb(-8 - 4 * craft.familiar()));
                Speakers.addHead(voice.power, level[0], level[1], level[2]);
                double carry = craft.kind.carry();
                for (int b = 0; b < 3; b++) voice.power[Frame.HERE + b] += (float) (0.5 * power * carry * carry * Route.answer(plant.rooms.here().gain[b], carry));
            } else {
                level[0] = level[1] = level[2] = (float) (power * craft.kind.carry() * craft.kind.carry());
                craft.route.add(voice.power, craft.x, craft.y, craft.z, ex, ey, ez, level, craft.kind.carry(), 0, plant.rooms);
            }
        }
    }

    /** A change of the drive. */
    private void cue(Craft craft, String event, boolean inside) {
        Kind.Layer layer = craft.kind.events().get(event);
        if (layer == null || craft.volume <= 0) return;
        Sample sample = library.sample(layer.sound(0), Dsp.mix((long) (now * 1000)) >>> 3);
        if (sample == null) return;
        boolean water = event.equals("enter") || event.equals("leave"), own = craft.own && inside;
        Cue cue = new Cue(Cue.Group.CRAFT, craft.kind.level() + layer.gain(), craft.kind.carry(), 0, 3, 0.05f, water ? 2 : 0, event.equals("cut") ? 7 : water ? 6 : 4);
        Emitter from = craft;
        if (water) {   // it stays where the surface was broken, and is not drowned with the one who goes under
            from = new Emitter();
            from.x = craft.surface[0];
            from.y = craft.surface[1];
            from.z = craft.surface[2];
        }
        shots.play(layer.sound(0), sample, cue, from, own || water ? null : craft, own, Dsp.db(craft.volume) + (water ? craft.splash : 0), layer.pitch());
    }

    public String describe() { return plant.describe() + ", " + crafts.size() + " crafts in " + voices + " voices, " + shots.size() + String.format(java.util.Locale.ROOT, " single, dip %.1f dB", shots.dip()); }
}
