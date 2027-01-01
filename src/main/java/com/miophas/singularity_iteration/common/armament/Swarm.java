// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armament;

import com.miophas.singularity_iteration.common.kinesis.Intent;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 0.1.12 prototype (FORGE): a thing that is not one piece. Its cubes (components of the kind {@code bit}) are held in their places by a field: a blow knocks some of
 * them out and the field brings them back, and without power all of them fall. Whoever draws the thing asks here where a cube is now.
 */
public final class Swarm {
    public static final String KIND = "bit";
    /** Seconds on its own, and seconds on the way back. */
    private static final float FREE = .13F, BACK = .30F, PULL = 420;

    private static final class Bit {
        final Vector3f at = new Vector3f(), speed = new Vector3f(), spin = new Vector3f();
        final Quaternionf lie = new Quaternionf();
        float size = 1, age, free;
        boolean falls;

        float home() { return Math.max(0, Math.min(1, (age - free) / (falls ? BACK * 1.5F : BACK))); }
    }

    private final Map<Integer, Bit> loose = new TreeMap<>();
    private final Random dice = new Random(5);

    public void clear() { loose.clear(); }

    /** How many are out of their places. */
    public int loose() { return loose.size(); }

    private float dice(float s) { return (dice.nextFloat() * 2 - 1) * s; }

    private Bit free(ArmsModel.Part p, Matrix4f now) {
        Bit b = new Bit();
        now.transformPosition(p.middle, b.at);
        b.size = now.getScale(new Vector3f()).x;
        if (b.size > .01F) now.getNormalizedRotation(b.lie);
        b.spin.set(dice(14), dice(14), dice(14));
        return b;
    }

    /** A blow: the cubes that are nearest to where it landed fly off, on the way of the blow. */
    public void burst(ArmsModel m, Matrix4f item, Matrix4f[] at, Vector3f where, Vector3f way, int count) {
        List<ArmsModel.Part> near = new ArrayList<>();
        for (ArmsModel.Part p : m.parts) if (p.kind.equals(KIND) && !loose.containsKey(p.index)) near.add(p);
        near.sort((a, b) -> Float.compare(far(a, item, at, where), far(b, item, at, where)));
        for (ArmsModel.Part p : near.subList(0, Math.min(count, near.size()))) {
            Bit b = free(p, new Matrix4f(item).mul(at[p.index]));
            if (b.size < .5F) continue;                                          // it has not come out of the grip yet
            b.speed.set(way).mul(45 + dice.nextFloat() * 70).add(dice(60), dice(50) + 25, dice(60));
            b.free = FREE * (.7F + dice.nextFloat() * .8F);
            loose.put(p.index, b);
        }
    }

    private static float far(ArmsModel.Part p, Matrix4f item, Matrix4f[] at, Vector3f where) { return item.transformPosition(at[p.index].transformPosition(new Vector3f(p.middle))).distance(where); }

    /** No power: all of them fall. What magnetism is left in the grip gathers them in later: by then their places are inside it. */
    public void fall(ArmsModel m, Matrix4f item, Matrix4f[] at) {
        for (ArmsModel.Part p : m.parts) {
            if (!p.kind.equals(KIND)) continue;
            Matrix4f now = place(p, new Matrix4f(item).mul(at[p.index]));
            Bit b = free(p, now);
            if (b.size < .2F) { loose.remove(p.index); continue; }
            b.speed.set(dice(16), dice(10), dice(16));
            b.falls = true;
            b.free = .62F + dice.nextFloat() * .38F;
            loose.put(p.index, b);
        }
    }

    public void step(float dt, Intent in) {
        float floor = in.ground ? 0 : -in.height;
        for (Bit b : loose.values()) {
            b.age += dt;
            if (b.home() > 0) { b.speed.mul((float) Math.exp(-dt * 9)); b.spin.mul((float) Math.exp(-dt * 9)); } else b.speed.y -= PULL * dt * (b.falls ? 1 : .35F);
            b.at.fma(dt, b.speed).sub(in.left * dt, 0, in.ahead * dt);           // they are in the world: who walks leaves them behind
            if (b.at.y < floor + 1) { b.at.y = floor + 1; b.speed.y = Math.abs(b.speed.y) * .3F; b.speed.x *= .6F; b.speed.z *= .6F; b.spin.mul(.5F); }
            b.lie.premul(new Quaternionf().rotationXYZ(b.spin.x * dt, b.spin.y * dt, b.spin.z * dt));
        }
        loose.values().removeIf(b -> b.home() >= 1);
    }

    /** How much of its light a component has: the current jumps from one to the next, so one that is alone is dark. */
    public float light(ArmsModel.Part p) { Bit b = loose.get(p.index); return b == null ? 1 : Math.max(0, b.home() * 4 - 3); }

    /** Where a component is: in its place ({@code home}), or wherever it has got to. */
    public Matrix4f place(ArmsModel.Part p, Matrix4f home) {
        Bit b = loose.get(p.index);
        if (b == null) return home;
        float u = b.home(), k = u * u * (3 - 2 * u), size = home.getScale(new Vector3f()).x;
        Quaternionf q = new Quaternionf(b.lie);
        if (size > .01F) q.slerp(home.getNormalizedRotation(new Quaternionf()), k);
        Vector3f at = new Vector3f(b.at).lerp(home.transformPosition(new Vector3f(p.middle)), k);
        return new Matrix4f().translation(at).rotate(q).scale(b.size + (size - b.size) * k).translate(-p.middle.x, -p.middle.y, -p.middle.z);
    }
}
