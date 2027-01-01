// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.kinesis;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 0.1.12 prototype (KINESIS): a body that moves by itself. Feet are put on the ground and stay there; the hips go as low as the legs need; the chest answers the hips;
 * what is held has a weight of its own, the hands go to its grips and the shoulders follow the hands. Nothing here is a recorded clip, so every state runs into every other.
 */
public final class Body {
    public final Pose pose = new Pose();
    public final Matrix4f[] bones = new Matrix4f[Bone.ALL.length];
    /** The thing in the hands, from its own space; its frame without the scale is {@link #palm}. */
    public final Matrix4f item = new Matrix4f();
    public final Vector3f palm = new Vector3f();
    public final Quaternionf lie = new Quaternionf();
    /** For who looks at the bones: where each limb was asked to go, and by how much it failed. */
    public final Vector3f[] goal = {new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f()};
    public final float[] miss = new float[4];
    public float time, phase;

    private final Spring onGround = new Spring(1), fly = new Spring(), fast = new Spring(), fall = new Spring(), tuck = new Spring(), run = new Spring();
    final Spring walk = new Spring(), ready = new Spring(), work = new Spring(), lagX = new Spring(), lagY = new Spring(), lagZ = new Spring();
    private final Spring sneak = new Spring(), stance = new Spring(), both = new Spring();
    private final Spring crouch = new Spring(), pitch = new Spring(), roll = new Spring(), yaw = new Spring(), chestHit = new Spring(), chestTurn = new Spring(), headHit = new Spring();
    private final Spring kick = new Spring(), push = new Spring(), rise = new Spring();
    private final Spring[] meet = {new Spring(), new Spring(), new Spring(), new Spring(), new Spring(), new Spring()};
    private final Vector3f[] foot = {new Vector3f(2, 1.5F, 0), new Vector3f(-2, 1.5F, 0)}, footWas = {new Vector3f(2, 1.5F, 0), new Vector3f(-2, 1.5F, 0)};
    private final Vector3f[] wanted = {new Vector3f(), new Vector3f()};
    private final float[] footPitch = new float[2], need = new float[2];
    private float lastUp, lastAhead, lastLeft, strikeAt = -1, strikeTime;
    private int strike;
    private float stuck;
    private boolean was = true;
    // continuity: when the plan jumps, the body does not; the difference is carried over and dies out
    private final Pose shown = new Pose();
    private final Quaternionf[] rest = new Quaternionf[Bone.ALL.length];
    private final Vector3f restPalm = new Vector3f();
    private final Quaternionf restLie = new Quaternionf();
    private float since = 9;
    private boolean cut, first = true;
    private Hold hold = Hold.of("empty");
    private final Ways ways = new Ways();

    private static final float[][] STRIKE = {
        // time, palm x y z, pitch yaw roll, chest yaw, chest pitch, step
        {0, -5.5F, 5, 6, -38, 24, 0, -22, 0, 0, .34F, -8, 13, -2.5F, -128, -18, 0, -46, -8, -1.2F, .50F, -1.5F, 8, 9, -8, -6, -20, 4, 8, 2, .66F, 5, 4, 6, 20, 84, -40, 40, 12, 2.4F, 1, -5.5F, 5, 6, -38, 24, 0, -22, 0, 0},
        {0, 4, 5, 5, 10, 70, -30, 30, 6, 1, .30F, 6, 10, 2, -12, 128, 80, 44, 0, 0, .46F, 0, 9.5F, 9, -4, 14, 85, 0, 6, 2, .64F, -8.5F, 9, 2.5F, 0, -92, 90, -44, 4, 2.4F, 1, -5.5F, 5, 6, -38, 24, 0, -22, 0, 0},
        {0, -5.5F, 5, 6, -38, 24, 0, -22, 0, 0, .40F, -2.5F, 17, -1, -152, 0, 0, -12, -16, -1.5F, .54F, -2, 9, 9.5F, -6, 0, 0, -4, 16, 3, .68F, -2, 3, 7.5F, 24, 0, 0, 2, 26, 3.6F, 1, -5.5F, 5, 6, -38, 24, 0, -22, 0, 0}};
    private static final float[] LONG = {.46F, .44F, .62F};

    public Body() { for (int i = 0; i < rest.length; i++) { rest[i] = new Quaternionf(); plan[i] = new Quaternionf(); } }

    /** A blow with what is held: 0, 1, 2 follow each other. */
    public void strike(int n) { strike = n % 3; strikeAt = 0; cut = true; }

    /** Which of the three it is. The last one is the heavy one. */
    public int blow() { return strike; }

    /** The edge has met something: for so long the blow stands still, and then it goes on. */
    public void stick(float seconds) { stuck = seconds; }

    /** How far the blow is: 0..1, -1 when there is none. */
    public float striking() { return strikeAt < 0 ? -1 : strikeAt / LONG[strike]; }

    /** A shot, or a block that gives way: back (positive) or forward, pixels a second. */
    public void kick(float power) { kick.hit(power); chestHit.hit(-power * .9F); rise.hit(power * 2.2F); }

    /** Something heavy lands on the body: a plate, a blow on the shield. ahead: from which side, 1 in front. */
    public void knock(Bone where, float power, float ahead) {
        if (where == Bone.HEAD) headHit.hit(-power * 9);
        else if (where == Bone.CHEST) { chestHit.hit(-power * 14 * ahead); bear(power * 4); push.hit(-power * 12 * ahead); }
        else if (where.name().startsWith("F") || where.name().startsWith("U") || where.name().startsWith("SHO")) { lagY.hit(-power * 20); chestTurn.hit((where.name().endsWith("L") ? 1 : -1) * power * 40); }
        else bear(power * 6);
    }

    private void bear(float v) { crouch.v = Math.max(crouch.v, v); }

    private static float soft(float a, float b, float x) { float t = Math.max(0, Math.min(1, (x - a) / (b - a))); return t * t * (3 - 2 * t); }

    private static float mix(float a, float b, float t) { return a + (b - a) * t; }

    private static float sin(double x) { return (float) Math.sin(x); }

    private float hands(Intent in) { return hold.both() && (!in.taken || hold.act() == Hold.Act.DRAW) && !(in.way.frees() && Math.max(ready.x, work.x) < .8F) && ways.leads * ways.much < .05F ? 1 : 0; }

    public void update(float dt, Intent in) {
        time += dt;
        if (in.hold != hold) { hold = in.hold; cut = true; strikeAt = -1; }
        float speed = (float) Math.sqrt(in.ahead * in.ahead + in.left * in.left), total = (float) Math.sqrt(speed * speed + in.up * in.up);
        boolean feet = in.way == Way.NONE, stands = in.ground && feet, flies = in.flying && !in.ground && feet, falls = !in.ground && !in.flying && feet;
        if (first) { onGround.set(stands ? 1 : 0); ready.set(in.ready); stance.set(hold.stance() * in.ready); both.set(hands(in)); }
        float g = onGround.to(stands ? 1 : 0, stands ? 7 : 4, 1, dt), f = fly.to(flies ? 1 : 0, 1.8F, 1, dt);
        float q = fast.to(flies ? soft(90, 330, total) : 0, 1.5F, 1, dt), drop = fall.to(falls ? soft(40, 420, -in.up) : 0, 2.5F, 1, dt);
        float up = tuck.to(falls ? soft(-30, 60, in.up) : 0, 5, 1, dt), w = walk.to(stands ? soft(2, 30, speed) : 0, 4, 1, dt), r = run.to(soft(55, 92, speed), 3, 1, dt);
        float rd = ready.to(Math.max(in.ready, in.work), 3.2F, .85F, dt), wk = work.to(in.work, 4, .8F, dt), sn = sneak.to(in.sneak && in.ground ? 1 : 0, 4, 1, dt);
        float tw = both.to(hands(in), ways.much > 0 ? 7 : 4, 1, dt), st = stance.to(hold.stance() * rd * (1 - w) * g, 3, 1, dt);
        for (int i = 0; i < 6; i++) meet[i].to(new float[]{in.meetHead, in.meetChest, in.meetArmL, in.meetArmR, in.meetLegL, in.meetLegR}[i], 2.2F, .85F, dt);

        // ---------------------------------------------------------------- landing: the legs take the fall
        if (stands && !was) { float hit = Math.min(9, Math.max(0, -lastUp) * .021F); crouch.hit(hit * 21); chestHit.hit(hit * 34); lagY.hit(-hit * 16); }
        was = stands;
        crouch.to(0, 2.3F, .62F, dt);
        float accel = dt > 0 ? (in.ahead - lastAhead) / dt : 0, slide = dt > 0 ? (in.left - lastLeft) / dt : 0, lift = dt > 0 ? (in.up - lastUp) / dt : 0;
        lastUp = feet ? in.up : 0; lastAhead = in.ahead; lastLeft = in.left;
        if (first || !feet) accel = slide = lift = 0;

        // ---------------------------------------------------------------- the strike
        float blow = 0, hitYaw = 0, hitPitch = 0, step = 0;
        float[] key = null;
        if (strikeAt >= 0) {
            float still = Math.min(stuck, dt);
            stuck -= still;
            strikeAt += dt - still;
            float t = strikeAt / LONG[strike];
            if (t >= 1) { strikeAt = -1; cut = true; }
            else {
                key = sample(STRIKE[strike], t);
                blow = soft(0, .12F, t) * (1 - soft(.86F, 1, t));
                hitYaw = key[6]; hitPitch = key[7]; step = key[8];
            }
        }

        ways.update(dt, in, hold, Math.max(Math.max(rd, wk), key == null ? 0 : 1), time);

        // ---------------------------------------------------------------- legs: the feet stand where they stand
        float cycle = mix(18, mix(30, 39, r), soft(8, 60, speed)), share = mix(.62F, mix(.44F, .35F, r), soft(8, 60, speed));
        phase += speed * dt / cycle;
        phase -= (float) Math.floor(phase);
        float dx = speed > 1 ? in.left / speed : 0, dz = speed > 1 ? in.ahead / speed : 1;
        float low = 0, rear = soft(.1F, -.5F, dz);
        for (int s = 0; s < 2; s++) {
            int side = s == 0 ? 1 : -1;
            float p = phase + (s == 0 ? 0 : .5F);
            p -= (float) Math.floor(p);
            float reach = cycle * share / 2, along, high = 0, tip;
            if (p < share) {                                                // heel, sole, ball: the ground takes it backwards as fast as the body goes forwards
                float u = p / share;
                along = reach - p * cycle;
                tip = mix(-14 * (1 - soft(0, .2F, u)) + 38 * soft(.5F, 1, u), 24 * (1 - soft(0, .3F, u)) - 10 * soft(.6F, 1, u), rear);
            } else {                                                        // through the air: it leaves and comes back with the speed of the ground, so nothing jerks
                float u = (p - share) / (1 - share), v = 1 - u, m = -cycle * (1 - share) * .6F;
                along = reach * (u * u * (3 - 2 * u) * 2 - 1) + m * (u * v * v - u * u * v);
                high = 16 * u * u * v * v * mix(.9F, 3.2F, r);
                tip = mix(u < .22F ? mix(38, 58, soft(0, .22F, u)) : mix(58, -14, soft(.22F, .92F, u)), mix(-10, 24, soft(.1F, .9F, u)), rear);
            }
            float turn = Pose.rad(tip);                                     // the ankle goes up and over the ball of the foot, or stands on the heel
            float flatter = 1 - (float) Math.cos(turn), over = sin(turn) * 1.5F + flatter * (tip > 0 ? 2.5F : -1.3F);
            high += sin(Math.abs(turn)) * (tip > 0 ? 2.5F : 1.3F) - flatter * 1.5F;
            Vector3f at = new Vector3f(side * mix(2 + st * 1.5F, 2, w), 1.5F, (side > 0 ? 3.4F : -3F) * st + (side > 0 ? 1 : -.4F) * step * blow);
            float give = Math.max(0, meet[4 + s].x - meet[5 - s].x);                    // one foot at a time; the other one carries
            at.z += give * 2.2F * (1 - w); at.y += give * 2.6F * (1 - w) * g; at.x += side * meet[4 + s].x * 1.1F * (1 - w);
            at.lerp(new Vector3f(side * 1.9F + dx * along, 1.5F + high, dz * along + over - .6F * r), w);
            float ang = mix(at.y > 1.7F ? -12 : 0, tip, w);
            // in the air the feet belong to the hips
            Vector3f air = new Vector3f(side * mix(2.1F, 3.1F, drop), side > 0 ? mix(2.2F, 4.4F, up) : mix(1.9F, 2.2F, up), side > 0 ? mix(.6F, 2.4F, up) : mix(-1, -2.2F, up));
            air.y += drop * (side > 0 ? 1.5F : .7F) + sin(time * 5.1 + s * 2) * .35F * drop;
            air.z += drop * (side > 0 ? 1.4F : -1.9F);
            float brace = in.flying ? 0 : soft(70, 12, in.height) * drop;
            air.lerp(new Vector3f(side * 2.9F, 2.3F, 1.6F), brace);
            Vector3f hover = new Vector3f(side * 2.3F, (side > 0 ? 2.3F : 1.8F) + sin(time * 1.9 + s) * .2F, side > 0 ? .7F : -1.5F).lerp(new Vector3f(side * 1.95F, 1.55F, -.35F - s * .25F), q);
            air.lerp(hover, f);
            float point = mix(mix(28, 8, brace), mix(38, 74, q), f);
            at.lerp(air, 1 - g);
            ang = mix(point, ang, g);
            // a foot that has to move is lifted
            float rate = mix(mix(13, 300, w), 60, 1 - g), k = first ? 1 : 1 - (float) Math.exp(-dt * rate);
            if (first) { foot[s].set(at); wanted[s].set(at); }
            else {                                                          // a lag that is exact for what moves evenly: the same at any frame rate
                float tau = 1 / rate, e = 1 - k;
                for (int i = 0; i < 3; i++) {
                    float v = dt > 0 ? (at.get(i) - wanted[s].get(i)) / dt * tau : 0;
                    foot[s].setComponent(i, at.get(i) - v + (foot[s].get(i) - wanted[s].get(i) + v) * e);
                }
                wanted[s].set(at);
            }
            float gone = (float) Math.hypot(foot[s].x - at.x, foot[s].z - at.z);
            footWas[s].set(foot[s]).add(0, Math.min(1.5F, gone * .7F) * g * (1 - w), 0);
            footPitch[s] += (ang - footPitch[s]) * k;
            float flat = (float) Math.hypot(footWas[s].x - side * 2, footWas[s].z);
            float leg = mix(10.49F, 9.82F, w);                            // who stands, stands straight; who walks keeps a bend to walk with
            need[s] = 12 - footWas[s].y - (float) Math.sqrt(Math.max(9, leg * leg - flat * flat));
        }
        float apart = need[0] - need[1];                                    // as low as the longer leg needs, and no corner where they change over
        low = Math.max(0, (need[0] + need[1] + (float) Math.sqrt(apart * apart + .36F * w + 1e-4F)) / 2) * g;
        float hop = w * r * Math.max(0, sin((phase - .30F) * 4 * Math.PI) - .25F) * 1.5F, breath = sin(time * 1.55) * (1 - w);
        Vector3f root = pose.root;
        root.set(0, (-low + hop - sn * 2.2F - Math.max(-1, crouch.x) - wk * (hold.act() == Hold.Act.BORE || hold.act() == Hold.Act.SAW ? .9F : .05F) - st * .25F) * g, wk * 1.1F * hold.stance() * g + step * blow * .5F * g + push.to(0, 2.4F, .6F, dt) * g);
        root.y += (1 - g) * f * sin(time * 1.7) * .5F * (1 - q);

        // ---------------------------------------------------------------- hips, chest, head
        float lean = mix(mix(2, 12, r) * w * Math.signum(in.ahead + 1e-3F), 0, 1 - g) + Math.max(-9, Math.min(9, accel * .012F)) * g;
        float prone = (float) Math.toDegrees(Math.atan2(in.ahead, Math.max(60, Math.abs(in.up) * .9F + 70)));
        lean += f * mix(Math.max(-20, Math.min(26, prone * .4F)), Math.max(-35, Math.min(84, prone * 1.12F - in.up * .05F)), q) + drop * 13 * (1 - f) - up * 4;
        pitch.to(lean, mix(3.2F, 1.9F, f), .8F, dt);
        roll.to(mix(-in.left * .05F, mix(-in.left * .1F, -in.turning * .22F, q), f) * (1 - .4F * g), 2.2F, .75F, dt);
        yaw.to(dx * (dz >= -.1F ? 24 : -24) * w + (hold.chest() * .35F) * rd * (1 - w), 3, 1, dt);
        float stride = sin(phase * 2 * Math.PI + .5);
        pose.set(Bone.PELVIS, pitch.x + hitPitch * blow * .3F, yaw.x + stride * mix(5, 9, r) * w + hitYaw * blow * .35F, roll.x + sin(phase * 2 * Math.PI) * 2 * w);
        chestTurn.to(0, 2.6F, .5F, dt);
        chestHit.to(0, 3, .55F, dt);
        headHit.to(0, 3.4F, .5F, dt);
        float turnTo = hold.chest() * mix(.2F, .65F, rd) * (1 - blow) + hitYaw * blow * .8F + (hold.act() == Hold.Act.LOOK ? sin(time * 1.5) * 9 * wk : 0) + chestTurn.x;
        float bow = in.lookDown * (.24F * rd + .08F) * (1 - q) + wk * (hold.act() == Hold.Act.BORE ? 10 : hold.act() == Hold.Act.SAW ? 9 : 2) + sn * 16 + Math.min(20, crouch.x * 2.4F);
        pose.set(Bone.CHEST, bow - pitch.x * .18F + breath * .8F + chestHit.x + hitPitch * blow * .8F - meet[1].x * 9, turnTo - stride * mix(9, 16, r) * w * (1 - .5F * rd) + in.lookLeft * .22F - yaw.x * .7F, -roll.x * .35F - sin(phase * 2 * Math.PI) * 2.5F * w);
        for (int s = 0; s < 2; s++) {
            pose.set(Bone.side(Bone.SHOULDER_L, s == 0 ? 1 : -1), 0, 0, 0);
            pose.set(Bone.side(Bone.HIP_L, s == 0 ? 1 : -1), 0, 0, 0);
        }
        pose.matrices(bones);
        // ---------------------------------------------------------------- legs reach for the feet
        Quaternionf hips = turnOf(Bone.PELVIS);
        for (int s = 0; s < 2; s++) {
            int side = s == 0 ? 1 : -1;
            Bone thigh = Bone.side(Bone.THIGH_L, side), shin = Bone.side(Bone.SHIN_L, side), ft = Bone.side(Bone.FOOT_L, side);
            Vector3f to = new Vector3f(footWas[s]);
            Vector3f inAir = bones[Bone.PELVIS.ordinal()].transformPosition(new Vector3f(to));
            to.lerp(inAir, 1 - g);
            Vector3f knee = new Vector3f(side * mix(.16F, .3F, st), .1F, 1);
            knee.lerp(hips.transform(new Vector3f(knee)), 1 - g);
            goal[2 + s].set(to);
            miss[2 + s] = Limb.solve(pose, bones, thigh, shin, ft.pivot, -1, to, knee, (1 - r) * g);
            Quaternionf sole = new Quaternionf().rotationYXZ(Pose.rad(side * (4 + 14 * st) * (1 - w)), Pose.rad(footPitch[s]), 0);
            sole.slerp(new Quaternionf(hips).mul(sole), 1 - g);
            pose.at(ft).set(turnOf(shin).conjugate().mul(sole));
            pose.at(Bone.side(Bone.HIP_L, side)).slerp(pose.at(thigh), .38F);
        }

        // ---------------------------------------------------------------- what is held: it has weight, it comes after the body and swings over
        float free = 1 - Math.max(0, hold == Hold.of("empty") ? 0 : 1);
        float heavy = hold.mass();
        lagX.to(Math.max(-3, Math.min(3, -slide * .0032F - in.turning * .010F)) * heavy, mix(5, 2.1F, heavy), .55F, dt);
        lagY.to(Math.max(-3, Math.min(3, -lift * .0016F)) * (.4F + heavy), mix(5, 2.4F, heavy), .55F, dt);
        lagZ.to(Math.max(-3, Math.min(3, -accel * .0026F)) * heavy, mix(5, 2.3F, heavy), .6F, dt);
        kick.to(0, 3.4F, .6F, dt);
        rise.to(0, 2.8F, .6F, dt);
        float[] c = hold.carry(), a = hold.ready(), b = hold.work();
        float[] h = new float[6];
        for (int i = 0; i < 6; i++) h[i] = mix(mix(c[i], a[i], Math.min(1.1F, rd)), b[i], wk);
        float bounce = sin(phase * 4 * Math.PI + 1) * w;
        Quaternionf aim = new Quaternionf().rotationYXZ(0, Pose.rad(in.lookDown * rd * .92F * (1 - q * .6F)), 0);
        Vector3f at = new Vector3f(h[0], h[1], h[2]);
        Quaternionf lies = new Quaternionf().rotationYXZ(Pose.rad(h[4]), Pose.rad(h[3]), Pose.rad(h[5]));
        if (hold == Hold.of("empty") || key != null) free = key != null ? 0 : free;
        if (key != null) { at.set(key[0], key[1], key[2]); lies.rotationYXZ(Pose.rad(key[4]), Pose.rad(key[3]), Pose.rad(key[5])); }
        ways.carry(at, lies);
        act(hold, at, lies, wk, in, 1);
        at.add(lagX.x, lagY.x + bounce * .4F * (1 + heavy), lagZ.x);
        lies.rotateX(Pose.rad(-lagY.x * 5 + bounce * 2.2F * heavy)).rotateY(Pose.rad(-lagX.x * 4));
        // it is aimed from the eyes, and carried by the hips
        Vector3f eye = new Vector3f(0, 9.5F, 0);
        aim.transform(at.sub(eye)).add(eye);
        aim.mul(lies, lies);
        Quaternionf ride = new Quaternionf().slerp(hips, mix(.35F * (1 - rd), 1, Math.max(q, f * .4F)) * (1 - blow));
        ride.transform(at);
        palm.set(at).add(root.x, 12 + root.y, root.z);
        lie.set(ride).mul(lies);

        // ---------------------------------------------------------------- arms: first as they swing when they hold nothing
        for (int s = 0; s < 2; s++) {
            int side = s == 0 ? 1 : -1;
            float sw = sin(phase * 2 * Math.PI + (side > 0 ? Math.PI : 0) + .35), m = meet[2 + s].x, mc = meet[1].x;
            float pu = mix(-3 + breath * 1.2F, sw * mix(24, 46, r), w), ro = side * mix(7, 4, w), el = mix(-14, -16 - 62 * r - sw * 12, w);
            pu = mix(pu, mix(mix(-16, -52, up), side > 0 ? -38 : 14, drop), 1 - g); ro = mix(ro, side * mix(24, 74, drop), 1 - g); el = mix(el, -38, 1 - g);
            pu = mix(pu, mix(4, 17, q), f); ro = mix(ro, side * (mix(23, 15, q) + sin(time * 1.9 + s) * 2), f); el = mix(el, mix(-28, -7, q), f);
            pu = mix(pu, 18, mc); ro = mix(ro, side * 34, mc); el = mix(el, -22, mc);
            pu = mix(pu, -64, m); ro = mix(ro, side * 26, m); el = mix(el, -16, m);
            if (tw < .5F && hold.stance() > 0 && side > 0) { float z = rd * (1 - w) * (1 - m); pu = mix(pu, -22 - hitYaw * blow * .5F, z); ro = mix(ro, 30, z); el = mix(el, -62, z); }
            Bone ua = Bone.side(Bone.UPPERARM_L, side);
            pose.set(Bone.side(Bone.SHOULDER_L, side), 0, side * Math.max(0, -pu - 40) * .12F * side, side * Math.max(0, Math.abs(ro) - 30) * .22F);
            pose.set(ua, pu, 0, ro).set(Bone.side(Bone.FOREARM_L, side), Math.min(-4, el), 0, 0);
        }
        if (ways.much > 0) {
            palm.sub(pose.root);
            ways.over(pose);
            palm.add(pose.root);
            miss[2] *= 1 - ways.much;
            miss[3] *= 1 - ways.much;
        }
        // the head looks where the player looks, as far as a neck goes
        Quaternionf carry = turnOf(Bone.CHEST), look = new Quaternionf().rotationYXZ(Pose.rad(in.lookLeft), Pose.rad(mix(in.lookDown, Math.max(-60, in.lookDown), q) + headHit.x - meet[0].x * 10), 0);
        Quaternionf neck = new Quaternionf(carry).conjugate().mul(look);
        float ang = (float) Math.toDegrees(2 * Math.acos(Math.min(1, Math.abs(neck.w))));
        if (ang > 62) neck.slerp(new Quaternionf(), 1 - 62 / ang);
        neck.slerp(ways.head(), ways.laid);
        if (first) nod.set(neck); else nod.slerp(neck, 1 - (float) Math.exp(-dt * 26));
        pose.at(Bone.HEAD).set(nod);
        pose.matrices(bones);

        // ---------------------------------------------------------------- carry the difference over a jump of the plan
        if (cut && !first) {
            since = 0;
            restPalm.set(lastPalm).sub(palm);
            restLie.set(lastLie).mul(new Quaternionf(lie).conjugate());
        }
        cut = false;
        since += dt;
        float left = since > .5F ? 0 : (1 + 14 * since) * (float) Math.exp(-14 * since);
        if (left > .002F) {
            palm.add(new Vector3f(restPalm).mul(left));
            lie.set(new Quaternionf().slerp(restLie, left).mul(lie));
        }
        lastPalm.set(palm);
        lastLie.set(lie);

        // ---------------------------------------------------------------- hands go to the grips; the shoulders follow the hands
        if (hold != Hold.of("empty")) {
            Vector3f gr = new Vector3f(in.gripR).mul(in.scale), gl = in.mount.transform(new Vector3f(in.gripL).sub(in.gripR).mul(in.scale));
            float[] e = hold.elbows();
            for (int pass = 0; pass < PASSES; pass++) {
                goal[1].set(palm);
                goal[0].set(lie.transform(new Vector3f(gl))).add(palm);
                miss[1] = arm(-1, goal[1], new Vector3f(-e[0], e[1], e[2]));
                if (tw > .5F) {
                    miss[0] = arm(1, goal[0], new Vector3f(-e[3], e[4], e[5]));
                    if (pass < PASSES - 1 && miss[0] > .05F) palm.add(new Vector3f(bones[Bone.UPPERARM_L.ordinal()].transformPosition(new Vector3f(Bone.UPPERARM_L.pivot))).sub(goal[0]).normalize(Math.min(3, miss[0])));
                }
                if (pass < PASSES - 1 && miss[1] > .05F) palm.add(new Vector3f(bones[Bone.UPPERARM_R.ordinal()].transformPosition(new Vector3f(Bone.UPPERARM_R.pivot))).sub(goal[1]).normalize(miss[1]));
            }
            Vector3f beside = glide(dt);
            if (beside.lengthSquared() > 1e-6F) {
                miss[1] = bones[Bone.FOREARM_R.ordinal()].transformPosition(new Vector3f(Bone.HAND_R.pivot)).distance(goal[1].set(palm).add(beside));
                if (tw > .5F) miss[0] = bones[Bone.FOREARM_L.ordinal()].transformPosition(new Vector3f(Bone.HAND_L.pivot)).distance(goal[0].add(beside));
            }
            item.translation(new Vector3f(palm).add(beside)).rotate(lie).rotate(in.mount).translate(-gr.x, -gr.y, -gr.z).scale(in.scale);
        } else {
            miss[0] = miss[1] = 0;
            item.zero();
            glide(dt);
        }
        shown.set(pose);
        first = false;
    }

    private static final int PASSES = 6;
    private static final Bone[] LIMBS = {Bone.SHOULDER_L, Bone.SHOULDER_R, Bone.UPPERARM_L, Bone.UPPERARM_R, Bone.FOREARM_L, Bone.FOREARM_R,
        Bone.HIP_L, Bone.HIP_R, Bone.THIGH_L, Bone.THIGH_R, Bone.SHIN_L, Bone.SHIN_R, Bone.FOOT_L, Bone.FOOT_R};
    private final Quaternionf[] plan = new Quaternionf[Bone.ALL.length];
    private final Quaternionf nod = new Quaternionf();
    private float settled = 9;
    private final Vector3f lastPalm = new Vector3f();
    private final Quaternionf lastLie = new Quaternionf();

    /**
     * The limbs never jump: when their plan does (something is taken in the hand, an elbow swings over to its other side), the difference to what was shown
     * is carried over and dies out. Returns how far the right hand is beside its plan by that: what it holds goes with it.
     */
    private Vector3f glide(float dt) {
        boolean jump = false;
        for (Bone o : LIMBS) {
            Quaternionf now = pose.at(o), before = plan[o.ordinal()];
            if (!first && Math.toDegrees(2 * Math.acos(Math.min(1, Math.abs(now.dot(before))))) > Math.max(12, 1900 * dt)) jump = true;
            before.set(now);
        }
        if (jump) {
            settled = 0;
            for (Bone o : LIMBS) rest[o.ordinal()].set(shown.at(o)).mul(new Quaternionf(pose.at(o)).conjugate());
        }
        settled += dt;
        float left = settled > .6F ? 0 : (1 + 13 * settled) * (float) Math.exp(-13 * settled);
        if (left < .002F) return new Vector3f();
        Vector3f was = bones[Bone.FOREARM_R.ordinal()].transformPosition(new Vector3f(Bone.HAND_R.pivot));
        for (Bone o : LIMBS) pose.at(o).set(new Quaternionf().slerp(rest[o.ordinal()], left).mul(pose.at(o)));
        pose.matrices(bones);
        return bones[Bone.FOREARM_R.ordinal()].transformPosition(new Vector3f(Bone.HAND_R.pivot)).sub(was);
    }

    private float arm(int side, Vector3f to, Vector3f pole) {
        Bone sh = Bone.side(Bone.SHOULDER_L, side), ua = Bone.side(Bone.UPPERARM_L, side);
        Vector3f in = new Matrix4f(bones[Bone.CHEST.ordinal()]).invert().transformPosition(new Vector3f(to)).sub(ua.pivot);
        // a collar bone: the shoulder goes forward and up with the hand
        pose.set(sh, 0, -side * Math.max(-10, Math.min(22, (in.z - 3) * 3.2F)), side * Math.max(0, Math.min(18, (in.y + 1) * 3)));
        pose.solve(sh, bones);
        Vector3f way = bones[Bone.PELVIS.ordinal()].transformDirection(pole);
        return Limb.solve(pose, bones, ua, Bone.side(Bone.FOREARM_L, side), Bone.side(Bone.HAND_L, side).pivot, 1, to, way, 0);
    }

    /** What the work does to the thing in the hands: a tremor, a rocking, a pull, a shot. much: 1 on the body; less before the eyes, where it is larger. */
    void act(Hold hold, Vector3f at, Quaternionf lies, float wk, Intent in, float much) {
        float buzz = time * 190;
        switch (hold.act()) {
            case BORE -> { at.add(sin(buzz) * .10F * wk * much, sin(buzz * 1.31) * .12F * wk * much, sin(buzz * .73) * .2F * wk + wk * .6F); lies.rotateZ(Pose.rad(sin(buzz * .9) * .8F * wk)); }
            case SAW -> { at.add(sin(buzz * 1.2) * .08F * wk, sin(time * 4.2) * .9F * wk, sin(buzz) * .1F * wk); lies.rotateX(Pose.rad(sin(time * 4.2 + .6) * 9 * wk)); }
            case TWIST -> {                                                 // it holds a machine without touching it; what it turns turns the hand the other way
                float pull = soft(0, 1, in.draw) * wk;
                at.add(1.5F * pull, 0, .8F * wk - kick.x);
                lies.rotateY(Pose.rad(11 * pull)).rotateZ(Pose.rad(-7 * pull)).rotateX(Pose.rad(-rise.x));
            }
            case LOOK -> lies.rotateY(Pose.rad(sin(time * 1.5 + .4) * 10 * wk));
            case SHOOT -> { at.z -= kick.x; lies.rotateX(Pose.rad(-rise.x)); }
            case DRAW -> { at.z += in.draw * .6F - kick.x * .5F; lies.rotateX(Pose.rad(-rise.x * .4F)); }
            case GUARD -> at.z -= Math.max(-1, Math.min(4, kick.x));
            default -> { }
        }
    }

    private Quaternionf turnOf(Bone b) {
        Quaternionf q = new Quaternionf(pose.at(b));
        for (Bone o = b.parent; o != null; o = o.parent) q.premul(pose.at(o));
        return q;
    }

    /** Between two keys the path slows at the first and last one and runs through those in the middle. */
    private static float[] sample(float[] keys, float t) {
        int n = keys.length / 10, i = 0;
        while (i < n - 2 && t > keys[(i + 1) * 10]) i++;
        float u = (t - keys[i * 10]) / (keys[(i + 1) * 10] - keys[i * 10]);
        u = i == 0 || i == n - 2 ? u * u * (3 - 2 * u) : i == 1 ? u * u * (.4F + .6F * u) : 1 - (1 - u) * (1 - u);
        float[] o = new float[9];
        for (int k = 0; k < 9; k++) {
            float x = keys[i * 10 + 1 + k], y = keys[(i + 1) * 10 + 1 + k];
            if (k >= 3 && k < 7) { float d = y - x; while (d > 180) d -= 360; while (d < -180) d += 360; y = x + d; }
            o[k] = x + (y - x) * u;
        }
        return o;
    }
}
