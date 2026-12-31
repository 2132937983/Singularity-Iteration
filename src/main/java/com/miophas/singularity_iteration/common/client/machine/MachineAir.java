// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import com.miophas.singularity_iteration.common.client.machine.rig.RigBody;
import com.miophas.singularity_iteration.common.client.machine.rig.RigDef;
import java.util.Map;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * 0.1.11.455, 0.1.11.456 with the rigs: smoke, steam and sparks of the machines on the stage. How much follows from the same state as the
 * movement and the sound: a machine at half load smokes half as much, one that only idles does not smoke. Few and near: the picture
 * of a work, not a fog.
 */
final class MachineAir {
    private MachineAir() {}

    /** How far it is seen, and at most how many puffs a tick all machines together give. */
    private static final double REACH = 24;
    private static final int MOST = 8;
    private static int left;

    private record Kind(SimpleParticleType what, double speed, double spread) {}

    private static final Map<String, Kind> KINDS = Map.of(
        "soot", new Kind(ParticleTypes.SMOKE, 0.03, 0.01),
        "smoke", new Kind(ParticleTypes.LARGE_SMOKE, 0.03, 0.01),
        "steam", new Kind(ParticleTypes.WHITE_SMOKE, 0.05, 0.012),
        "spark", new Kind(ParticleTypes.ELECTRIC_SPARK, 0.12, 0.06),
        "ember", new Kind(ParticleTypes.SMALL_FLAME, 0.015, 0.006),
        "drip", new Kind(ParticleTypes.SPLASH, 0.02, 0.02),
        "glint", new Kind(ParticleTypes.END_ROD, 0.012, 0.012));

    /** A new tick. */
    static void begin(ClientLevel level) { left = MOST; }

    static void breathe(ClientLevel level, BlockPos at, MachineModel.Baked model, RigBody body, double distance) {
        if (model.rig.air().isEmpty() || distance > REACH || body.speed() < 0.05) return;
        for (RigDef.Air air : model.rig.air()) {
            Kind kind = KINDS.get(air.kind());
            if (kind == null || left <= 0) continue;
            double chance = chance(air, body);
            for (int n = 0; n < 3 && left > 0 && level.random.nextDouble() < chance - n; n++) puff(level, at, model, air, kind);
        }
    }

    /** How many puffs this tick may give; those that come with a stroke all come within a tick of it. */
    static double chance(RigDef.Air air, RigBody body) {
        if (air.beat() <= 0) return air.rate() / 20 * Math.min(1.5, body.value(air.by()));
        double step = RigBody.pace(body.load()) * body.speed() / 20 * air.beat(), phase = body.clock() * air.beat() - air.at();
        return Math.floor(phase) != Math.floor(phase - step) ? air.rate() : 0;
    }

    private static void puff(ClientLevel level, BlockPos at, MachineModel.Baked model, RigDef.Air air, Kind kind) {
        RandomSource r = level.random;
        float[] o = model.orient;
        double x = net.minecraft.util.Mth.lerp(r.nextDouble(), air.from()[0], air.to()[0]) / 16, y = net.minecraft.util.Mth.lerp(r.nextDouble(), air.from()[1], air.to()[1]) / 16, z = net.minecraft.util.Mth.lerp(r.nextDouble(), air.from()[2], air.to()[2]) / 16;
        float[] w = air.way();
        Vec3 way = new Vec3(o[0] * w[0] + o[1] * w[1] + o[2] * w[2], o[4] * w[0] + o[5] * w[1] + o[6] * w[2], o[8] * w[0] + o[9] * w[1] + o[10] * w[2]);
        BlockPos to = at.relative(Direction.getNearest(way.x, way.y, way.z));
        if (level.getBlockState(to).isSolidRender(level, to)) return;
        left--;
        level.addParticle(kind.what(), at.getX() + o[0] * x + o[1] * y + o[2] * z + o[3], at.getY() + o[4] * x + o[5] * y + o[6] * z + o[7], at.getZ() + o[8] * x + o[9] * y + o[10] * z + o[11],
            way.x * kind.speed() + (r.nextDouble() - 0.5) * kind.spread(), way.y * kind.speed() + (r.nextDouble() - 0.5) * kind.spread(), way.z * kind.speed() + (r.nextDouble() - 0.5) * kind.spread());
    }
}
