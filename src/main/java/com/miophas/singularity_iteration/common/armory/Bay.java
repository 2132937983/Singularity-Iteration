// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.advent.Plan;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * 0.1.11.470 (BASTION): where a suit hangs that one goes into on foot. {@code feet}: of the suit; {@code turn}: eighths of a circle from +z to +x, the way it looks.
 * Whoever stands before it gets the suit from there part by part ({@link com.miophas.singularity_iteration.common.advent.Berth}); for everybody else it flies as from any other place.
 */
public record Bay(Vec3 feet, int turn) {
    /** How near one has to stand to the middle of the bay, and how far one may go before the suit gives up and stays where it is (blocks). */
    public static final double REACH = 3.4, LEFT = 6.5;

    /** The same as a body yaw of the game. */
    public float yaw() { return -45 * turn; }
    public double x() { return Math.sin(Math.toRadians(45 * turn)); }
    public double z() { return Math.cos(Math.toRadians(45 * turn)); }

    /** Where {@code piece} hangs. */
    public Vec3 hang(ArmoryPiece piece) { return ArmoryFlight.dockPoint(feet, Player.DEFAULT_BB_HEIGHT, yaw(), piece); }

    /** In front of the suit, clear of the lamp: what flies starts and lands there. */
    public Vec3 mouth() { return feet.add(1.6 * x(), 1.3, 1.6 * z()); }

    /** A place of {@link BerthWay} in the world, and back. */
    public Vec3 at(double[] p) { return feet.add(p[0] * x() + p[2] * z(), p[1], p[0] * z() - p[2] * x()); }
    double[] from(Vec3 at) { Vec3 d = at.subtract(feet); return new double[]{d.x * x() + d.z * z(), d.y, d.x * z() - d.z * x()}; }

    /** True when {@code wearer} stands before it, or in it. */
    boolean reaches(LivingEntity wearer) {
        return wearer.onGround() && !wearer.isPassenger() && !wearer.isSwimming() && Math.abs(wearer.getY() - feet.y) < 1.6 && away(wearer) < REACH;
    }

    boolean left(LivingEntity wearer) { return away(wearer) > LEFT || Math.abs(wearer.getY() - feet.y) > 4; }

    private double away(LivingEntity wearer) { return Math.hypot(wearer.getX() - feet.x, wearer.getZ() - feet.z); }

    /** The bay in the plan of a piece that comes from {@code feet} or goes there; null: it does not. */
    static Bay of(Plan plan, Vec3 feet) { return plan.formation().docked() ? new Bay(feet, plan.seed() & 7) : null; }
}
