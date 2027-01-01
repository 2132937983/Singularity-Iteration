// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armament;

import com.miophas.singularity_iteration.common.advent.hand.Channel;
import com.miophas.singularity_iteration.common.advent.hand.Motion;
import com.miophas.singularity_iteration.common.armament.Actor;
import com.miophas.singularity_iteration.common.armament.Ease;
import com.miophas.singularity_iteration.common.armament.Gear;
import com.miophas.singularity_iteration.common.kinesis.Bone;
import com.miophas.singularity_iteration.common.kinesis.Intent;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.12 (KINESIS): what the thing in the hand does, from what the client knows of it anyway ({@code Held}): a click becomes a blow, a turn of the ring or a pull; a shot
 * drives the arms back; a charge that runs out lets the blade go. Each picture of a body has its own, so that each sees every event once.
 */
final class Wield {
    /** So long after a stroke the next one still follows from it, seconds. */
    private static final float CHAIN = 1.25F;

    /** What a click of the wrench would do to what it is held at. */
    enum Pull { NOTHING, TURN, OUT }

    @Nullable private Arms.Thing thing;
    private int strokes, shots;
    private double clock, busy = -99, blow = -99, hit = -99, out = -99, click = -99;
    private boolean waits, powered, fell;
    private float open, mode, shot, drawn;
    private int next;
    /** The wrench: what the next click does, and what the last one did. */
    Pull pull = Pull.NOTHING;
    private Pull did = Pull.NOTHING;
    /** Who is hit by the blow that is under way is hit when the edge is there. */
    private boolean struck;

    @Nullable Arms.Thing thing() { return thing; }

    /** How firmly the field of the wrench holds a machine now, 0..1. */
    float bond() {
        if (thing == null || !thing.hold().equals("wrench") || !powered) return 0;
        float t = (float) (clock - click);
        return t < 0 || did == Pull.NOTHING ? 0 : soft(0, .08F, t) * (1 - (did == Pull.OUT ? soft(.5F, .62F, t) : soft(.62F, .74F, t)));
    }

    void struck() { if (thing != null && thing.strikes()) struck = true; }

    /** Seconds until the edge is in what it strikes; 0: now, or it strikes no blow. */
    float contact(Actor a) {
        float t = a.body.striking();
        return t < 0 ? 0 : Math.max(0, (a.in.hold.meets(a.body.blow()) - t) * a.in.hold.seconds(a.body.blow()));
    }

    /** The blow is the one that comes back, or the heavy one from above. */
    static int kind(Actor a) { return a.body.blow(); }

    private static float soft(float a, float b, float x) { float t = Math.max(0, Math.min(1, (x - a) / (b - a))); return t * t * (3 - 2 * t); }

    private static float go(float from, float to, float step) { return from < to ? Math.min(to, from + step) : Math.max(to, from - step); }

    /** now: what is held, null: nothing of ours. Before the body moves. */
    void step(float dt, Actor a, @Nullable Arms.Thing now, @Nullable Motion.Input i, float @Nullable [] ch) {
        Intent in = a.in;
        float[] g = a.itemGear;
        if (now != thing) {
            thing = now;
            a.take(now == null ? null : now.model(), now == null ? "empty" : now.hold(), 1);
            a.held = null;
            if (i != null) { strokes = i.strokes; shots = i.shots; powered = i.energy > 0; }
            open = mode = shot = drawn = 0;
            waits = struck = fell = false;
            busy = blow = hit = out = click = -99;
            did = Pull.NOTHING;
        }
        clock += dt;
        if (now == null || i == null) { in.ready = in.work = in.draw = 0; return; }
        boolean power = i.energy > 0, clicked = i.strokes != strokes, fired = i.shots != shots;
        strokes = i.strokes;
        shots = i.shots;
        if (clicked) click = clock;
        shot = fired ? 1 : Math.max(0, shot - dt * 5);
        boolean fails = powered && !power;
        powered = power;
        float work = 0, draw = 0, ready;
        if (ch != null) System.arraycopy(ch, 0, g, 0, OWN);                      // its parts go by what is known of it anyway; what one of them does in its own way is said below
        g[Gear.OPEN.ordinal()] = g[Gear.MODE.ordinal()] = 0;
        switch (now.hold()) {
            case "drill", "saw" -> {
                if (i.works) busy = clock;
                work = i.works ? i.bites ? 1 : .6F : 0;
                ready = clock - busy < 1.6 ? 1 : 0;
                open = go(open, ready, dt / .4F);
                g[Gear.OPEN.ordinal()] = now.hold().equals("saw") ? open : Ease.of(2, open, true);
            }
            case "scanner" -> {
                if (clicked || i.uses) busy = clock;
                double t = clock - busy;
                ready = t < 4 ? 1 : 0;
                work = t < 3 ? 1 : 0;
                open = go(open, t < 3.4 && power ? 1 : 0, dt / .45F);
                g[Gear.OPEN.ordinal()] = Ease.of(3, open, true);
            }
            case "wrench" -> {
                if (clicked) { busy = clock; did = power ? pull : Pull.NOTHING; waits = did != Pull.NOTHING; }
                float t = (float) (clock - click);
                ready = clock - busy < 2.6 || pull != Pull.NOTHING ? 1 : 0;
                // turn it: the field takes hold, ring and machine go round as one, a stop, and the ring springs back
                float go = did == Pull.TURN ? Math.max(0, Math.min(1, (t - .05F) / .3F)) : 0;
                g[Gear.CROSS.ordinal()] = go * go * (2.2F - 1.2F * go) * (1 - Ease.of(3, (t - .62F) / .28F, true));
                // take it out: the gap shuts first, so that one sees what the next click does
                mode = go(mode, power && (pull == Pull.OUT || did == Pull.OUT && t < .7F) ? 1 : 0, dt / .22F);
                g[Gear.MODE.ordinal()] = mode;
                work = did != Pull.NOTHING && t < .6F ? 1 : 0;
                draw = did == Pull.TURN && t < .6F ? 1 : 0;
                if (waits && t > (did == Pull.TURN ? .34F : .1F)) { waits = false; a.body.kick(did == Pull.TURN ? 9 : 16); }
            }
            case "saber" -> {
                ready = saber(dt, a, now, i, power, clicked, fails);
            }
            case "rifle", "cannon", "shoulder" -> {
                if (i.aims || fired) busy = clock;
                ready = clock - busy < 2.5 ? 1 : 0;
                open = go(open, clock - busy < 1.2 ? 1 : 0, dt / .4F);
                g[Gear.OPEN.ordinal()] = soft(0, 1, open);
                if (fired) a.body.kick(now.hold().equals("rifle") ? 46 : now.hold().equals("cannon") ? 62 : 14);      // what goes out behind carries the kick of a rocket
            }
            case "bow" -> {
                if (i.uses) { busy = clock; drawn = i.draw; } else if (drawn > 0) {
                    if (drawn > .15F) a.body.kick(10 + 14 * drawn);
                    drawn = 0;
                }
                draw = i.uses ? i.draw : 0;
                ready = clock - busy < 2.2 ? 1 : 0;
                open = go(open, clock - busy < 1.8 ? 1 : 0, dt / .3F);
                g[Gear.OPEN.ordinal()] = Math.max(open, i.uses ? soft(0, .2F, draw) : 0);
                g[Gear.DRAW.ordinal()] = draw;
            }
            case "shield" -> {
                ready = work = i.uses ? 1 : 0;
                open = go(open, work, dt / .3F);
                g[Gear.OPEN.ordinal()] = Ease.of(2, open, true);
                if (fired) { a.body.kick(44); a.body.knock(Bone.CHEST, .65F, 1); }
            }
            default -> {                                                         // the arms make one stroke of each click
                open = go(open, i.open || now.hold().equals("throw") && a.body.striking() > .1F ? 1 : 0, dt / .3F);      // a fuse is lit on its way out of the hand
                g[Gear.OPEN.ordinal()] = open;
                if (clicked || i.uses || i.open) busy = clock;
                float idle = now.name().equals("field_unit") ? .12F : now.name().equals("core") ? .4F : 0;
                if (idle > 0) g[Gear.SPEED.ordinal()] = power ? idle / 2.6F : 0;      // it works as long as it has energy, held or used
                stroke(a, clicked);
                if (struck) struck = met(a, now.strikes());
                ready = clock - busy < (now.strikes() ? 5 : 2.4) ? 1 : 0;
                work = i.uses || i.works ? 1 : 0;
            }
        }
        g[Gear.KICK.ordinal()] = shot * shot;
        if (!now.strikes() && !now.hold().equals("shield")) g[Gear.ENERGY.ordinal()] = go(g[Gear.ENERGY.ordinal()], power ? 1 : 0, dt / .2F);
        if (ch != null) g[Gear.HEAT.ordinal()] = ch[Channel.HEAT.ordinal()];
        in.ready = ready;
        in.work = work;
        in.draw = draw;
    }

    /** So many channels are the same for both kinds of model; the turns of the motor are counted by the body. */
    private static final int OWN = Gear.ENERGY.ordinal();

    /** One stroke for one click, when the last one is far enough. True: it begins now. */
    private boolean stroke(Actor a, boolean clicked) {
        float t = a.body.striking();
        waits |= clicked;
        if (!waits || a.in.hold.strokes() == 0 || t >= 0 && t <= a.in.hold.over(a.body.blow())) return false;
        next = clock - blow < CHAIN ? (next + 1) % a.in.hold.strokes() : 0;
        a.body.strike(next);
        blow = clock;
        waits = false;
        return true;
    }

    /** The edge comes to who is struck. False: that is over. */
    private boolean met(Actor a, boolean cuts) {
        float t = a.body.striking();
        if (t < 0) return clock - blow <= .3;
        if (t < a.in.hold.meets(a.body.blow())) return true;
        if (t < .86F && cuts) a.hit(a.body.blow() == 2);
        return false;
    }

    /** A blade: three blows that follow from each other, the third a heavy one. */
    private float saber(float dt, Actor a, Arms.Thing now, Motion.Input i, boolean power, boolean clicked, boolean fails) {
        float[] g = a.itemGear;
        boolean nano = now.name().startsWith("nano"), lit = power && (!nano || i.open);
        if (clicked || i.open && open < .2F) busy = clock;
        if (fails && nano && open > .5F) { a.fail(); out = clock; fell = true; }       // nothing holds the cubes any more
        if (power && fell) { fell = false; out = -99; }
        if (nano) {
            open = clock - out < .55 ? open : go(open, lit ? 1 : 0, dt / .62F);
            g[Gear.OPEN.ordinal()] = soft(0, 1, open);
            g[Gear.ENERGY.ordinal()] = go(g[Gear.ENERGY.ordinal()], lit || power && open > 0 ? 1 : 0, fell ? 1 : dt / .15F);
        } else {
            open = go(open, lit ? 1 : 0, dt / (lit ? .6F : .45F));
            g[Gear.OPEN.ordinal()] = lit ? soft(0, 1, open) : 1 - Ease.of(5, 1 - open, true);
            g[Gear.ENERGY.ordinal()] = go(g[Gear.ENERGY.ordinal()], lit ? 1 : 0, dt / .15F);
            mode = go(mode, lit && i.open ? 1 : 0, dt / (i.open ? .9F : .5F));
            g[Gear.MODE.ordinal()] = mode;
        }
        stroke(a, clicked);
        if (struck) struck = met(a, lit);
        return clock - busy < 5 ? 1 : 0;
    }

    /** In a hand that this body does not lead ({@code Held}'s own numbers, or of a thing that nobody holds): what the older channels say, told to the new components. */
    static float[] gear(Arms.Thing thing, float[] ch) {
        float[] g = new float[Gear.COUNT];
        float energy = at(ch, Channel.ENERGY), use = at(ch, Channel.USE), work = at(ch, Channel.WORK);
        g[Gear.ENERGY.ordinal()] = energy > 0 || thing.hold().equals("shield") ? 1 : 0;
        g[Gear.SPIN.ordinal()] = ch[Channel.SPIN.ordinal()] - (float) Math.floor(ch[Channel.SPIN.ordinal()]);
        g[Gear.TIME.ordinal()] = at(ch, Channel.TIME) % 1;
        g[Gear.WORK.ordinal()] = work;
        g[Gear.KICK.ordinal()] = at(ch, Channel.KICK);
        g[Gear.OPEN.ordinal()] = switch (thing.hold()) {
            case "saber" -> energy <= 0 ? 0 : thing.name().startsWith("nano") ? at(ch, Channel.OPEN) : 1;
            case "drill", "saw" -> work;
            case "rifle", "cannon", "shoulder" -> at(ch, Channel.AIM);
            case "bow" -> Math.max(use, soft(0, .2F, at(ch, Channel.DRAW)));
            case "shield", "scanner" -> use;
            case "wrench" -> 0;
            default -> at(ch, Channel.OPEN);
        };
        for (Channel c : SAME) g[c.ordinal()] = at(ch, c);
        if (thing.name().startsWith("quantum") && energy > 0) g[Gear.MODE.ordinal()] = at(ch, Channel.OPEN);
        return g;
    }

    private static final Channel[] SAME = {Channel.SNAP, Channel.HEAT, Channel.WIDE, Channel.USE, Channel.DRAW, Channel.AIM};

    private static float at(float[] ch, Channel c) { return Math.max(0, Math.min(1, ch[c.ordinal()])); }
}
