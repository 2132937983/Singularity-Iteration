// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory.blade;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 0.1.11.240 (SlashBlade collab R2): the flat cut of the nano blade: a strip from {@code origin} along {@code forward}, as
 * long as {@code length} and {@code halfWidth} to each side, rolled about its own line. Plain geometry (the GameTests check
 * it); the server finds its targets with it, and the client draws the cut on the same plane.
 */
public record CutPlane(Vec3 origin, Vec3 forward, Vec3 across, Vec3 normal, double length, double halfWidth) {
    /** The roll of the nano cut (about 20 degrees): the right side is lower, so the upper half slides off that way. */
    public static final double ROLL = 0.36;
    /** A cut aimed at the ground a little ahead (as the crosshair mostly is) goes level. */
    public static final float LEVEL_PITCH = 25;
    /** Entities this close above or below the strip are cut too. */
    public static final double TOLERANCE = 0.75;

    public static CutPlane of(Vec3 origin, Vec3 look, double roll, double length, double halfWidth) {
        Vec3 f = look.normalize();
        Vec3 right = Math.abs(f.y) > 0.98 ? new Vec3(1, 0, 0) : f.cross(new Vec3(0, 1, 0));
        right = right.subtract(f.scale(right.dot(f))).normalize();
        Vec3 up = right.cross(f);
        Vec3 across = right.scale(Math.cos(roll)).subtract(up.scale(Math.sin(roll)));
        return new CutPlane(origin, f, across, across.cross(f), length, halfWidth);
    }

    /** Where the cut goes for a wielder who looks at {@code pitch} (down is positive) and {@code yaw}. */
    public static Vec3 aim(float pitch, float yaw) {
        return Vec3.directionFromRotation(pitch > 0 && pitch < LEVEL_PITCH ? 0 : pitch, yaw);
    }

    /** True when the strip, {@link #TOLERANCE} thick to each side, reaches into the box. */
    public boolean crosses(AABB box) {
        Vec3 half = new Vec3(box.getXsize(), box.getYsize(), box.getZsize()).scale(0.5), c = box.getCenter().subtract(origin);
        double along = c.dot(forward), r = reach(half, forward);
        return Math.abs(c.dot(normal)) <= reach(half, normal) + TOLERANCE
            && along + r >= 0 && along - r <= length
            && Math.abs(c.dot(across)) <= reach(half, across) + halfWidth;
    }

    private static double reach(Vec3 half, Vec3 axis) {
        return half.x * Math.abs(axis.x) + half.y * Math.abs(axis.y) + half.z * Math.abs(axis.z);
    }

    /**
     * The point of the entity's middle line (feet to head) the cut goes through, as a height over the feet: where the plane
     * crosses that line, kept between 30% and 75% of the height, so the cut divides the body.
     */
    public double heightThrough(Vec3 feet, double height) {
        double h = Math.abs(normal.y) < 0.05 ? height * 0.55 : origin.subtract(feet).dot(normal) / normal.y;
        return Mth.clamp(h, height * 0.3, height * 0.75);
    }
}
