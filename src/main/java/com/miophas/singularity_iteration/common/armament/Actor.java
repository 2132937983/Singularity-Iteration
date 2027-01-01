// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armament;

import com.miophas.singularity_iteration.common.kinesis.Body;
import com.miophas.singularity_iteration.common.kinesis.Bone;
import com.miophas.singularity_iteration.common.kinesis.Hold;
import com.miophas.singularity_iteration.common.kinesis.Intent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 0.1.12 prototype: a body, the suit on it and the thing in its hands, put together for one picture. The game, the offline studio and the web page all draw what this
 * class says; they only differ in who paints the faces.
 */
public final class Actor {
    /** Who paints. light: 0..1 of the faces that glow. grown: how many blocks of the component are there. ghost: 0 solid, else how much of it is there. */
    public interface Painter {
        void part(ArmsModel model, ArmsModel.Part part, Matrix4f at, float light, float grown, float ghost);

        default void ray(Vector3f from, Vector3f to, float width, int colour, float strength) { }
    }

    public final Body body = new Body();
    public final Intent in = new Intent();
    public final float[] suitGear = new float[Gear.COUNT], itemGear = new float[Gear.COUNT];
    public ArmsModel player, suit, item;
    public Donning donning;
    /** Seconds into the putting on; what is past its end wears the suit. Backwards: it goes away again. */
    public float worn = 1e6F;
    public int colour = 0x62EE74;
    /** Seen through the eyes of the wearer: the arms and the thing alone, brought up into the picture. */
    public boolean first;
    /** Another place in the picture than its own: x y z, pitch, yaw, roll. For the workshop. */
    public float[] seat;
    private final Edge edge = new Edge();
    public final Swarm swarm = new Swarm();
    /** What a tool holds from afar: the corners that its field goes to, those on the left first; null: nothing. How firmly, 0..1. */
    public Vector3f[] held;
    public float bond;
    private float flight, power, spin, pull;
    private final Vector3f root = new Vector3f();
    /** The suit that this one takes the place of, until the last piece of it is gone. */
    private ArmsModel old;
    private Donning gone;
    private int faded;

    public void wear(ArmsModel suit, int colour) {
        this.suit = suit;
        this.colour = colour;
        this.donning = null;
        worn = 1e6F;
    }

    /** Another suit in the place of the one that is worn, piece by piece. */
    public void change(ArmsModel suit, int colour, Donning now) {
        old = this.suit;
        faded = this.colour;
        gone = donning != null ? donning : old == null ? null : new Donning(old, now.way, 7, now.pace);
        wear(suit, colour);
        donning = now;
        worn = 0;
    }

    public void take(ArmsModel item, String hold, float scale) {
        this.item = item;
        in.hold = Hold.of(item == null ? "empty" : hold);
        in.scale = scale;
        for (int i = 0; i < itemGear.length; i++) itemGear[i] = 0;
        swarm.clear();
        edge.clear();
        in.mount.identity();
        if (item != null && item.sockets.containsKey("tip") && item.sockets.containsKey("grip_r")) {      // a blade is built standing; it is held pointing
            Vector3f d = new Vector3f(item.sockets.get("tip").at()).sub(item.sockets.get("grip_r").at());
            if (d.y > Math.abs(d.z) * 2) in.mount.rotationX((float) Math.PI / 2);
        }
        itemGear[Gear.ENERGY.ordinal()] = 1;
    }

    /** A thing on its way to the hand, or away from it; near: 0 far off, 1 in the hand. */
    private ArmsModel sent;
    private String sentHold;
    private float sentScale, near;
    private boolean leaves;
    private final Quaternionf sentMount = new Quaternionf(), sentLie = new Quaternionf();
    private final Vector3f sentGrip = new Vector3f();
    private static final float FLIGHT = 1.05F;

    /** It is called: it flies to the hand, and the hand goes to meet it. */
    public void call(ArmsModel item, String hold, float scale) {
        take(item, hold, scale);                                                 // how it is held says how it has to arrive
        keep(item, hold, scale);
        leaves = false;
        near = 0;
        take(null, "empty", 1);
    }

    /** It is sent back out of the hand. */
    public void send() {
        if (item == null) return;
        keep(item, in.hold.name(), in.scale);
        sentLie.set(body.lie);                                                   // it goes as it lay
        leaves = true;
        near = 1;
        take(null, "empty", 1);
    }

    private void keep(ArmsModel item, String hold, float scale) {
        sent = item;
        sentHold = hold;
        sentScale = scale;
        sentMount.set(in.mount);
        Matrix4f[] at = new Matrix4f[item.parts.size()];
        for (int i = 0; i < itemGear.length; i++) itemGear[i] = 0;
        item.pose(itemGear, at);
        Matrix4f m = item.socket("grip_r", at, new Matrix4f());
        if (m == null) sentGrip.zero(); else m.getTranslation(sentGrip);
    }

    public boolean sending() { return sent != null; }

    private void fly(float dt) {
        if (sent == null) return;
        near += dt / FLIGHT * (leaves ? -1.25F : 1);
        in.meetArmR = leaves ? soft(.55F, 1, near) : soft(.30F, .78F, near);
        if (leaves && near <= 0) { sent = null; in.meetArmR = 0; }
        else if (!leaves && near >= 1) {
            ArmsModel now = sent;
            sent = null;
            in.meetArmR = 0;
            take(now, sentHold, sentScale);
            body.knock(Bone.FOREARM_R, .35F + in.hold.mass() * .65F, 1);         // now the arm has its weight
            body.knock(Bone.PELVIS, .3F + in.hold.mass() * .7F, 1);
        }
    }

    private static float soft(float a, float b, float x) { float t = Math.max(0, Math.min(1, (x - a) / (b - a))); return t * t * (3 - 2 * t); }

    /** Where it is on its way: it comes round from the side, and its grip comes to the palm. */
    private Matrix4f way(float near) {
        Vector3f hand = body.bones[Bone.FOREARM_R.ordinal()].transformPosition(new Vector3f(Bone.HAND_R.pivot));
        float u = Math.max(0, Math.min(1, near)), k = 1 - (1 - u) * (1 - u), s = 1 - k;
        Vector3f far = new Vector3f(-150, 105, 95), turn = new Vector3f(-60, 62, 88), ahead = new Vector3f(hand).add(-3, 9, 26);
        Vector3f at = new Vector3f(far).mul(s * s * s).add(turn.mul(3 * s * s * k)).add(ahead.mul(3 * s * k * k)).add(new Vector3f(hand).mul(k * k * k));
        Quaternionf home = leaves ? sentLie : body.lie, q = new Quaternionf(home).slerp(new Quaternionf().rotationYXZ(2.3F, -.7F, 1.2F).mul(home), 1 - soft(0, .86F, u));
        return new Matrix4f().translation(at).rotate(q).rotate(sentMount).scale(sentScale).translate(-sentGrip.x, -sentGrip.y, -sentGrip.z);
    }

    /** way: +1 puts it on, -1 takes it off. */
    public void step(float dt, float way) {
        if (donning != null) {
            float was = worn;
            worn = Math.max(0, Math.min(donning.total + .5F, worn + dt * way));
            donning.ask(worn, item == null ? 0 : 1, in);
            if (way > 0) donning.land(was, worn, body);
            if (gone != null && donning.relieved(gone, worn)) { gone = null; old = null; }
        }
        fly(dt);
        if (item != null) {                                                      // the grips move with the thing: a string that is drawn, a handle that folds out
            Matrix4f[] at = new Matrix4f[item.parts.size()];
            item.pose(itemGear, at);
            Matrix4f m = new Matrix4f();
            if (item.socket("grip_r", at, m) != null) m.getTranslation(in.gripR);
            pull = Math.max(in.draw, pull - dt * 1.9F);
            if (pull > in.draw) {                                                // the string has gone; the hand that let it go is still back there
                float d = itemGear[Gear.DRAW.ordinal()];
                itemGear[Gear.DRAW.ordinal()] = pull;
                item.pose(itemGear, at);
                itemGear[Gear.DRAW.ordinal()] = d;
            }
            if (item.socket("grip_l", at, m) != null) m.getTranslation(in.gripL); else in.gripL.set(in.gripR);
        }
        body.update(dt, in);
        float total = (float) Math.sqrt(in.ahead * in.ahead + in.left * in.left + in.up * in.up);
        flight += ((in.flying && !in.ground ? Math.max(.35F, Math.min(1, total / 260)) : 0) - flight) * (1 - (float) Math.exp(-dt * 6));
        suitGear[Gear.FLIGHT.ordinal()] = flight;
        suitGear[Gear.POWER.ordinal()] = power += ((Math.max(in.work, flight > .7F ? 1 : 0)) - power) * (1 - (float) Math.exp(-dt * 5));
        suitGear[Gear.FOLD.ordinal()] = 1 - power;
        spin += dt * switch (in.hold.act()) { case BORE -> .15F + in.work * 2.6F; case SAW -> .4F + in.work * 13; case TWIST -> in.work * 1.6F; default -> 0; };
        itemGear[Gear.SPIN.ordinal()] = spin % 1;
        itemGear[Gear.TIME.ordinal()] = (itemGear[Gear.TIME.ordinal()] + dt * 7.3F) % 1;
        itemGear[Gear.READY.ordinal()] = in.ready;
        itemGear[Gear.WORK.ordinal()] += (in.work - itemGear[Gear.WORK.ordinal()]) * (1 - (float) Math.exp(-dt * 16));
        if (in.hold.act() == Hold.Act.SLASH && item != null) {
            float t = body.striking(), reach = t < 0 ? 0 : soft(.06F, .32F, t) * (1 - soft(.70F, .96F, t));
            itemGear[Gear.SWING.ordinal()] = body.blow() < 2 ? reach : 0;         // what the blade makes of itself for this blow: long, or heavy
            itemGear[Gear.WIDE.ordinal()] = body.blow() == 2 ? reach : 0;
            edge.step(dt, t, tip(), body.palm, itemGear[Gear.MODE.ordinal()] > .9F);
        }
        swarm.step(dt, in);
    }

    /** The blade meets something: the blow stops for a moment, and what the blade is made of gives. where: of the body. */
    public void hit(Vector3f where, boolean heavy) {
        body.stick(heavy ? .10F : .05F);
        if (item == null) return;
        Matrix4f[] at = new Matrix4f[item.parts.size()];
        item.pose(itemGear, at);
        swarm.burst(item, body.item, at, where, new Vector3f(body.blow() == 1 ? -.8F : body.blow() == 0 ? .8F : 0, heavy ? -.3F : 0, .5F), heavy ? 9 : 5);
    }

    /** The charge is gone, in the middle of whatever it was. */
    public void fail() {
        if (item == null) return;
        Matrix4f[] at = new Matrix4f[item.parts.size()];
        item.pose(itemGear, at);
        swarm.fall(item, body.item, at);
        itemGear[Gear.ENERGY.ordinal()] = 0;
    }

    /** The tip of the thing in the hands, or null. */
    public Vector3f tip() {
        if (item == null) return null;
        Matrix4f[] at = new Matrix4f[item.parts.size()];
        item.pose(itemGear, at);
        Matrix4f m = item.socket("tip", at, new Matrix4f());
        return m == null ? null : body.item.transformPosition(m.getTranslation(new Vector3f()));
    }

    /** Where the eyes are; the walk moves them less than it moves the hips. */
    public Vector3f eye() { return new Vector3f(body.pose.root.x * .4F, 27.6F + body.pose.root.y * .35F, 1.5F); }

    /** From the body to the picture of the wearer: each kind of thing has its place in it. */
    private Matrix4f lifted() {
        float[] v = seat != null ? seat : switch (in.hold.name()) {
            case "drill" -> new float[]{-13, .5F, 14, -10, 29, 0}; case "saw" -> new float[]{-14, -1, 15, -6, 42, 0}; case "rifle" -> new float[]{-13, -5, 16, -8, 20, 0}; case "bow" -> new float[]{-9, -1, 24, 0, 6, 14};
            case "saber" -> new float[]{-6, -2, 17, 0, 6, 0}; case "wrench" -> new float[]{-4, -4, 14, 0, 6, 0}; case "scanner" -> new float[]{-7, 1, 17, 0, 12, 0}; case "shield" -> new float[]{-4, -12, 16, 6, 0, 0}; default -> new float[]{0, 3, 12, -48, 0, 0};
        };
        if (seat == null && in.hold.act() == Hold.Act.SLASH) {                   // the blade is drawn back under the middle of the picture, not across it
            float blow = (float) Math.sin(Math.PI * Math.max(0, Math.min(1, body.striking())));
            v[1] -= 5.5F * blow * (2 - blow);
        }
        Vector3f e = eye();
        // the wearer sees arms and thing from close by: larger, and both by the same, so a pixel of the one stays a pixel of the other
        float near = switch (in.hold.name()) { case "drill", "saw", "rifle" -> 1.4F; case "scanner" -> 1.3F; case "wrench" -> 1.2F; default -> 1; };
        Vector3f p = new Vector3f(body.palm);
        return new Matrix4f().translate(e).rotateX((float) Math.toRadians(in.lookDown)).translate(v[0], v[1] - 10, v[2]).rotateYXZ((float) Math.toRadians(v[4]), (float) Math.toRadians(v[3]), (float) Math.toRadians(v[5])).translate(-e.x, 10 - e.y, -e.z)
            .translate(p).scale(near).translate(p.negate());
    }

    /** The arms that the wearer sees. The one that steadies a drill or a saw from the near side would hide the very thing that works: it is left out, as the game does it. */
    private boolean arm(String bone) { return (bone.startsWith("forearm") || bone.startsWith("hand")) && !(bone.endsWith("_l") && (in.hold.act() == Hold.Act.BORE || in.hold.act() == Hold.Act.SAW)); }

    public void draw(Painter paint) {
        Painter to = paint;
        if (first) {
            Matrix4f up = lifted();
            to = new Painter() {
                @Override public void part(ArmsModel m, ArmsModel.Part p, Matrix4f at, float light, float grown, float ghost) { if (m == item || arm(p.bone)) paint.part(m, p, new Matrix4f(up).mul(at), light, grown, ghost); }
                @Override public void ray(Vector3f a, Vector3f b, float w, int c, float s) { paint.ray(up.transformPosition(new Vector3f(a)), up.transformPosition(new Vector3f(b)), w * .6F, c, s); }
            };
        }
        root.set(body.pose.root);
        float stood = suitGear[Gear.POWER.ordinal()];
        if (first) suitGear[Gear.POWER.ordinal()] = 0;                          // what stands up at work would stand before the work
        if (player != null) for (ArmsModel.Part p : player.parts) to.part(player, p, body.bones[Bone.of(p.bone).ordinal()], 1, 1, 0);
        if (gone != null) dress(to, old, gone, faded, true);
        if (suit != null) dress(to, suit, donning, colour, false);
        suitGear[Gear.POWER.ordinal()] = stood;
        if (sent != null && near < 1) {
            Matrix4f[] at = new Matrix4f[sent.parts.size()];
            sent.pose(itemGear, at);
            Matrix4f now = way(near);
            for (ArmsModel.Part p : sent.parts) to.part(sent, p, new Matrix4f(now).mul(at[p.index]), .5F + .5F * soft(.7F, 1, near), 1, 0);
            Vector3f last = now.transformPosition(new Vector3f(sentGrip));
            for (int i = 1; i < 9; i++) {
                Vector3f p = way(near - i * .018F).transformPosition(new Vector3f(sentGrip));
                to.ray(p, last, .7F * (1 - i / 9F), colour, .45F * (1 - i / 9F) * (1 - soft(.75F, 1, near)));
                last = p;
            }
        }
        if (item != null && in.hold != Hold.of("empty")) {
            Matrix4f[] at = new Matrix4f[item.parts.size()];
            item.pose(itemGear, at);
            float mode = itemGear[Gear.MODE.ordinal()];
            if (in.hold.act() == Hold.Act.SLASH) edge.draw(to, item.name.startsWith("quantum") ? 0x45CDF2 : 0x62EE74, mode);
            for (ArmsModel.Part p : item.parts) {
                Matrix4f now = swarm.place(p, new Matrix4f(body.item).mul(at[p.index]));
                if (Math.abs(now.determinant3x3()) > 1e-5F) to.part(item, p, now, itemGear[Gear.ENERGY.ordinal()] * swarm.light(p), 1, 0);      // what is not there yet has no size
            }
            if (item.sockets.containsKey("root")) Edge.gather(to, body.item, item.sockets.get("root").at(), item.sockets.get("tip").at(), (mode - .2F) / .62F);
            Matrix4f l = item.socket("pole_l", at, new Matrix4f()), r = item.socket("pole_r", at, new Matrix4f());
            if (held != null && bond > .01F && l != null && r != null) for (int k = 0; k < 2; k++) {
                Vector3f pole = new Matrix4f(body.item).mul(k == 0 ? l : r).getTranslation(new Vector3f());
                Vector3f[] ends = java.util.Arrays.copyOfRange(held, k * held.length / 2, (k + 1) * held.length / 2);
                Vector3f out = new Vector3f(ends[0]).add(ends[ends.length - 1]).mul(.5F).sub(pole);
                out.set(Math.signum(ends[0].x - body.item.transformPosition(new Vector3f()).x), .25F, 0).normalize();
                Edge.field(to, pole, out, ends, body.time, bond);
            }
        }
    }

    /** What is on the body of one suit, and what of it is on its way. leaving: it gives its place to the other one. */
    private void dress(Painter to, ArmsModel suit, Donning donning, int colour, boolean leaving) {
        boolean on = donning == null || !leaving && worn >= donning.total;
        Matrix4f[] local = new Matrix4f[suit.parts.size()];
        Matrix4f m = new Matrix4f(), base = new Matrix4f();
        for (ArmsModel.Part p : suit.parts) {
            Matrix4f bone = body.bones[Bone.of(p.bone).ordinal()];
            if (p.level == 0) {                                                  // the lining of the old suit stays until the new one is there
                if (leaving ? !lined(this.donning, p) : on || lined(donning, p)) to.part(suit, p, bone, 0, 1, 0);
                continue;
            }
            Donning.Piece c = on ? null : donning.of[p.index];
            float t = c != null && leaving ? this.donning.giving(c, worn) : worn;
            float open = c == null ? 0 : donning.open(c, t), u = c == null ? 1 : c.at(t);
            suitGear[Gear.SHUT.ordinal()] = open;
            ArmsModel.local(p, suitGear, m);
            if (c != null && p.parent >= 0 && !Donning.shuts(p)) Donning.unfold(c.part, p, open, m);
            local[p.index] = p.parent < 0 ? new Matrix4f(m) : new Matrix4f(local[p.parent]).mul(m);
            if (u <= 0) continue;
            if (c == null) { to.part(suit, p, new Matrix4f(bone).mul(local[p.index]), 1, 1, 0); continue; }
            float light = donning.light(c, t), grown = donning.grown(c, p, t);
            donning.place(c, t, bone, root, 0, base);
            if (leaving) aside(c, u, bone, base);
            if (grown > 0) to.part(suit, p, new Matrix4f(base).mul(local[p.index]), light, grown, 0);
            if (!leaving && donning.way == Donning.Way.PHASE && u < Donning.MEET + .08F) for (int g = 1; g < 3; g++) to.part(suit, p, donning.place(c, t, bone, root, g, new Matrix4f()).mul(local[p.index]), 1, 1, .28F);
            if (p == c.part && !leaving) trail(to, donning, colour, c, u, bone, base);
        }
        suitGear[Gear.SHUT.ordinal()] = 0;
    }

    /** What leaves goes round what comes: they would meet on the same line. */
    private void aside(Donning.Piece c, float u, Matrix4f bone, Matrix4f at) {
        float k = Math.max(0, Math.min(1, (Donning.SEAT + .06F - u) / .3F));
        k = k * k * (3 - 2 * k);
        Vector3f n = bone.transformDirection(new Vector3f(c.out)), way = new Vector3f(0, 1, 0).sub(new Vector3f(n).mul(n.y));
        if (way.lengthSquared() < .1F) way.set(c.part.middle.x >= 0 ? 1 : -1, 0, 0);
        way.normalize(c.part.middle.y > 12 ? 17 * k : 12 * k);
        if (c.part.middle.y <= 12) way.set(Math.signum(c.part.middle.x) * 12 * k, 2 * k, -6 * k);
        at.translateLocal(way);
    }

    private boolean lined(Donning donning, ArmsModel.Part p) {
        for (Donning.Piece c : donning.pieces) if (near(c.bone, Bone.of(p.bone)) && c.at(worn) > Donning.SEAT - .1F) return true;
        return false;
    }

    private static boolean near(Bone a, Bone b) { return a == b || a.parent == b || b.parent == a && b != Bone.CHEST && a != Bone.PELVIS && a != Bone.CHEST; }

    /** What shows where an assembly comes from and where it goes. */
    private void trail(Painter to, Donning donning, int colour, Donning.Piece c, float u, Matrix4f bone, Matrix4f now) {
        Vector3f here = now.transformPosition(new Vector3f(c.part.middle)), dock = bone.transformPosition(new Vector3f(c.part.middle));
        switch (donning.way) {
            case GROW -> { if (u > .3F && u < Donning.SEAT) to.ray(dock, here, .22F, colour, .55F * (u - .3F) / .3F); }
            case PHASE -> {
                if (u >= Donning.MEET) return;
                Vector3f last = here;
                for (int i = 1; i < 7; i++) {
                    Vector3f p = donning.place(c, worn - i * .03F, bone, root, 0, new Matrix4f()).transformPosition(new Vector3f(c.part.middle));
                    to.ray(p, last, .5F * (1 - i / 7F), colour, .5F * (1 - i / 7F));
                    last = p;
                }
            }
            default -> { if (u < Donning.SEAT + .1F) to.ray(new Vector3f(0, 21, 4).add(root), here, .18F, colour, .5F * (1 - u)); }
        }
    }
}
