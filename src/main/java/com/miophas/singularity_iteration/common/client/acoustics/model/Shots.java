// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.model;

import com.miophas.singularity_iteration.common.client.acoustics.dsp.Dsp;
import com.miophas.singularity_iteration.common.client.acoustics.dsp.Frame;
import com.miophas.singularity_iteration.common.client.acoustics.dsp.Mixer;
import com.miophas.singularity_iteration.common.client.acoustics.dsp.Sample;
import com.miophas.singularity_iteration.common.client.acoustics.dsp.Speakers;
import com.miophas.singularity_iteration.common.client.acoustics.field.Route;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * 0.1.11.451: the sounds that play once. Each belongs to a {@link Cue}: the cue says how far it carries, who has to step back for it
 * and what gives way when there are too many. A far one arrives as late as sound is slow; one that was made by a body in flight
 * stays with that body.
 */
public final class Shots {
    /** All together; the groups have their own limits below it. */
    private static final int MOST = 28;
    /** Metres that are heard at once: a tick of the game is no better than that. */
    private static final double AT_ONCE = 14;
    /** The recordings differ in loudness on purpose; this much of the difference stays, around the usual loudness. */
    private static final double KEEP = 0.5, USUAL = -21.5;
    /** dB of all shots together, right at the ear, from which the smaller ones step back. */
    private static final double FULL = 12;

    /** Seconds within which alike sounds are one event, and add up less; seconds after which only the tail is left; the priority from which each one is news. */
    private static final double TOGETHER = 0.35, TAIL = 0.2;
    private static final int NEWS = 5;

    static final class Shot {
        long id;
        Sample sample;
        Cue cue;
        Emitter from;
        /** The body it stays with, and where on it. */
        Craft body;
        double ox, oy, oz;
        double gain, age, wait, db;
        float rate;
        boolean own, playing;
        /** The last power at the ear: who is weak goes first. */
        double arrived;
        /** The event; and the same while its caption is still to be shown. */
        String name, sound;
    }

    private final List<Shot> shots = new ArrayList<>();
    private long serial;
    private double crowd;
    /** dB by which the plant, engines and weapons step back now. */
    private double dip;
    public Plant.Captions captions = (sound, from) -> {};
    /** Gets the dry part of a sound the listener makes himself at once, before the next tick. */
    public java.util.function.Consumer<Frame.Slot> now = slot -> {};

    public int size() { return shots.size(); }
    public double dip() { return dip; }
    void clear() { shots.clear(); }
    /** Silences one group; what mutes the machines leaves the rest alone. */
    void clear(Cue.Group group) { shots.removeIf(shot -> shot.cue.group() == group); }

    /** 0.1.11.454: ends one sound early; the mixer fades it. */
    public void stop(String sound) { shots.removeIf(shot -> sound.equals(shot.name)); }

    void emitters(List<Emitter> out) { for (Shot shot : shots) if (!shot.own && shot.body == null && !(shot.from instanceof Machine)) out.add(shot.from); }

    /**
     * Starts a sound. {@code db} comes on top of the level of the cue. False when it is dropped: too many alike, or everything
     * else is more important.
     */
    boolean play(String sound, Sample sample, Cue cue, Emitter from, Craft body, boolean own, double db, float rate) {
        int same = 0, group = 0;
        double young = 99, together = 0;
        Shot least = null, old = null;
        for (Shot shot : shots) {
            if (shot.sample.name.equals(sample.name)) {
                same++;
                young = Math.min(young, shot.age);
                together += Math.max(0, 1 - shot.age / TOGETHER);
                if (old == null || shot.age > old.age) old = shot;
            }
            if (shot.cue.group() == cue.group()) group++;
        }
        // Ten machines that finish together are one event, not ten.
        if (young < cue.gap() && !own) return false;
        if (same >= cue.alike()) {
            // Of a gun that fires on, the tail of an old shot goes and not the new shot.
            if (!own && cue.priority() < NEWS || old.age < TAIL) return false;
            shots.remove(old);
            group--;
        }
        if (group >= cue.group().most || shots.size() >= MOST) {
            for (Shot shot : shots)
                if ((group < cue.group().most || shot.cue.group() == cue.group()) && (least == null || worth(shot) < worth(least))) least = shot;
            if (least == null || least.cue.priority() > cue.priority() || least.age < 0.1 && least.cue.priority() == cue.priority()) return false;
            shots.remove(least);
        }
        Shot shot = new Shot();
        shot.name = shot.sound = sound;
        shot.id = Dsp.mix(++serial ^ 0x7ee1) | 1;
        shot.sample = sample;
        shot.cue = cue;
        shot.from = from;
        shot.body = body;
        if (body != null) { shot.ox = from.x - body.x; shot.oy = from.y - body.y; shot.oz = from.z - body.z; }
        shot.own = own;
        shot.gain = cue.level() + db - (own ? 1.5 : 3) * together + Math.clamp(KEEP * (sample.info.loudness() - USUAL), -4, 4) + (own ? cue.own() : 0);
        shot.rate = rate;
        shots.add(shot);
        if (own && cue.group() != Cue.Group.RADIO) {
            Frame.Slot slot = new Frame.Slot();
            slot.id = shot.id;
            slot.sample = sample;
            slot.rate = rate;
            slot.shot = slot.head = true;
            java.util.Arrays.fill(slot.dry, (float) Dsp.fromDb(shot.gain));
            now.accept(slot);
        }
        return true;
    }

    private static double worth(Shot shot) { return shot.cue.priority() * 10 + Dsp.powerDb(shot.arrived + 1e-9) - 12 * shot.age; }

    private final float[] level = new float[3];

    /** Loudness round the listener in LUFS. A word on the radio is raised in a hall and lowered at night. */
    public double around = USUAL_NOISE;
    private static final double USUAL_NOISE = -30;
    private double spoken() { return Math.clamp(0.5 * (around - USUAL_NOISE), -7, 6); }

    void tick(double dt, double ex, double ey, double ez, double evx, double evy, double evz, Route.Rooms rooms, Frame frame) {
        double sum = 0, wish = 0;
        for (Iterator<Shot> all = shots.iterator(); all.hasNext(); ) {
            Shot shot = all.next();
            shot.age += dt;
            Emitter from = shot.body == null ? shot.from : shot.body;
            double x = from.x + shot.ox, y = from.y + shot.oy, z = from.z + shot.oz;
            double dx = x - ex, dy = y - ey, dz = z - ez, d = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (!shot.playing) {
                // A new place waits a moment for its way through the building.
                if (!shot.own && !from.routed && shot.age < 0.2) continue;
                if (shot.wait == 0) shot.wait = shot.own ? -1 : Math.max(0, d - AT_ONCE) / Craft.SOUND - shot.age;
                if (shot.wait > 0) { shot.wait = Math.max(-1e-9, shot.wait - dt); if (shot.wait > 0) continue; }
                shot.playing = true;
                shot.age = 0;
            }
            if (shot.age > shot.sample.seconds() / shot.rate + 0.1) { all.remove(); continue; }
            double db = shot.gain - (shot.own || shot.cue.priority() >= 7 ? 0 : Math.min(9, 0.6 * Math.max(0, Dsp.powerDb(crowd + 1e-9) - FULL)));
            if (shot.own && shot.cue.group() == Cue.Group.RADIO) db += spoken();
            shot.db = db;
            double carry = shot.cue.carry();
            Frame.Slot voice = frame.add(shot.id, shot.sample);
            if (voice == null) continue;
            voice.bus = shot.cue.group() == Cue.Group.MACHINE ? Mixer.PLANT : Mixer.LIVE;
            voice.shot = voice.bus == Mixer.LIVE;
            voice.rate = shot.rate;
            voice.in = 0.001f;
            if (shot.own && shot.cue.group() == Cue.Group.RADIO) {
                // In the helmet, and a little from where the one who speaks is. No room answers a radio.
                voice.shot = false;
                float power = (float) Dsp.fromDb(db), aside = d > 3 ? 0.3f * power : 0;
                Speakers.addHead(voice.power, power - aside, power - aside, power - aside);
                if (aside > 0) Speakers.add(voice.power, dx / d, dy / d, dz / d, 0.3, aside, aside, aside);
                shot.arrived = 3 * power;
            } else if (shot.own) shot.arrived = inside(voice, (float) Dsp.fromDb(db), carry, rooms);
            else {
                float power = (float) (Dsp.fromDb(db) * carry * carry);
                level[0] = level[1] = level[2] = power;
                shot.arrived = from.route.add(voice.power, x, y, z, ex, ey, ez, level, carry, 0, rooms);
                System.arraycopy(from.route.dry, 0, voice.dry, 0, 3);
                double way = Math.sqrt(from.route.tx * from.route.tx + from.route.ty * from.route.ty + from.route.tz * from.route.tz) + 1e-6;
                voice.dx = (float) (from.route.tx / way);
                voice.dy = (float) (from.route.ty / way);
                voice.dz = (float) (from.route.tz / way);
                if (shot.body != null && d > 1) voice.rate *= (float) Craft.doppler(dx / d, dy / d, dz / d, shot.body.vx, shot.body.vy, shot.body.vz, evx, evy, evz);
            }
            if (shot.sound != null) {
                if (shot.own || shot.arrived > 0.004) captions.begins(shot.sound, from);
                shot.sound = null;
            }
            sum += shot.arrived;
            if (shot.cue.duck() > 0) {
                double fade = 1 - Dsp.smooth((shot.age - 0.55 * shot.sample.seconds()) / (0.45 * shot.sample.seconds() + 0.05));
                double near = shot.cue.group() == Cue.Group.RADIO || shot.own ? 1 : Dsp.smooth((Dsp.powerDb(shot.arrived + 1e-9) + 22) / 16);
                wish = Math.max(wish, shot.cue.duck() * fade * near);
            }
        }
        crowd += (sum - crowd) * -Math.expm1(-dt / (sum > crowd ? 0.25 : 1.2));
        dip += (wish - dip) * -Math.expm1(-dt / (wish > dip ? 0.06 : 0.7));
    }

    /** A sound of the listener's own body: in the helmet, and in the room around it. */
    private static double inside(Frame.Slot voice, float power, double carry, Route.Rooms rooms) {
        voice.head = true;
        Speakers.addHead(voice.power, power, power, power);
        for (int b = 0; b < 3; b++) {
            voice.dry[b] = power;
            voice.power[Frame.HERE + b] += (float) (power * carry * carry * Route.answer(rooms.here().gain[b], carry));
        }
        return 3 * power;
    }
}
