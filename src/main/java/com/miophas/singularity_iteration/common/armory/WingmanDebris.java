// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import java.util.List;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 0.1.11.429: a little block a heavy blow tears out of the ground. It falls, bounces off floors and walls, tumbles, and comes to
 * rest flat on one of its faces. It is only seen: nothing collides with it and the server knows nothing of it.
 */
public final class WingmanDebris {
    private static final double GRAVITY = 0.042, BOUNCE = 0.4, SETTLES = 0.05;

    public final float size;
    /** Its middle and its turn, a tick ago and now. */
    public Vec3 was, at;
    public final Quaternionf wasTurn = new Quaternionf(), turn = new Quaternionf();
    private Vec3 speed;
    private final Vector3f spin;
    private boolean resting;

    public WingmanDebris(Vec3 at, Vec3 speed, float size, RandomSource r) {
        this.at = this.was = at;
        this.speed = speed;
        this.size = size;
        this.turn.rotationXYZ(r.nextFloat() * 3, r.nextFloat() * 3, r.nextFloat() * 3);
        this.wasTurn.set(turn);
        this.spin = new Vector3f(r.nextFloat() - 0.5F, r.nextFloat() - 0.5F, r.nextFloat() - 0.5F).mul(0.9F);
    }

    public boolean resting() { return resting; }

    /** One tick, of which only {@code dt} passes (a hit-stop slows it down). The speed it struck the floor with, or 0. */
    public double step(Level level, float dt) {
        was = at;
        wasTurn.set(turn);
        if (resting) {
            lieFlat(1 - (float) Math.pow(0.35, dt));
            return 0;
        }
        speed = speed.add(0, -GRAVITY * dt, 0).scale(1 - 0.02 * dt);
        Vec3 way = speed.scale(dt), gone = Entity.collideBoundingBox(null, way, AABB.ofSize(at, size, size, size), level, List.of());
        at = at.add(gone);
        turn.premul(new Quaternionf().rotationXYZ(spin.x * dt, spin.y * dt, spin.z * dt)).normalize();
        double x = speed.x, y = speed.y, z = speed.z, struck = 0;
        if (gone.x != way.x) x *= -BOUNCE;
        if (gone.z != way.z) z *= -BOUNCE;
        if (gone.y != way.y) {
            if (y < 0 && -y <= SETTLES) {
                resting = true;
                speed = Vec3.ZERO;
                return 0;
            }
            if (y < 0) struck = -y;
            x *= 0.62;
            y *= -BOUNCE;
            z *= 0.62;
            spin.mul(0.55F);
        }
        speed = new Vec3(x, y, z);
        return struck;
    }

    /** Turns it {@code part} of the way onto the face that is nearest to lying down. */
    private void lieFlat(float part) {
        Vector3f best = null;
        for (int i = 0; i < 6; i++) {
            float s = i < 3 ? 1 : -1;
            Vector3f face = turn.transform(new Vector3f(i % 3 == 0 ? s : 0, i % 3 == 1 ? s : 0, i % 3 == 2 ? s : 0));
            if (best == null || face.y > best.y) best = face;
        }
        if (best.y < 0.99999F) turn.premul(new Quaternionf().slerp(new Quaternionf().rotationTo(best, new Vector3f(0, 1, 0)), part)).normalize();
    }
}
