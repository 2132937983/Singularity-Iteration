// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.armory.mind.Terrain;
import com.miophas.singularity_iteration.common.armory.mind.V3;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The blocks round a Wingman as its mind asks about them: its own body moved through them, with lava, fire and the like as walls. */
final class WingmanGround implements Terrain {
    private final WingmanEntity w;

    WingmanGround(WingmanEntity w) { this.w = w; }

    static V3 v3(Vec3 v) { return new V3(v.x, v.y, v.z); }
    static Vec3 vec(V3 v) { return new Vec3(v.x(), v.y(), v.z()); }

    private AABB body(V3 feet) { return w.getBoundingBox().move(feet.x() - w.getX(), feet.y() - w.getY(), feet.z() - w.getZ()); }

    @Override
    public double sweep(V3 feet, V3 dir, double far) {
        Level level = w.level();
        double free = WingmanSpace.sweep(level, w, body(feet), vec(dir), far);
        // a hazard is no wall to the body: it ends the way half a block before it. What it is in already it may leave
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        long last = Long.MIN_VALUE;
        for (double d = 0.75; d <= free; d += 0.5) {
            int x = Mth.floor(feet.x() + dir.x() * d), y = Mth.floor(feet.y() + dir.y() * d + 1.0E-3), z = Mth.floor(feet.z() + dir.z() * d);
            long k = BlockPos.asLong(x, y, z);
            if (k == last) continue;
            last = k;
            for (int dy = -1; dy <= 1; dy++) if (harms(level, p.set(x, y + dy, z))) return Math.max(0, d - 0.5);
        }
        return free;
    }

    private static boolean harms(Level level, BlockPos p) { return level.isLoaded(p) && WingmanPathing.dangerous(level.getBlockState(p)); }

    @Override
    public boolean sees(V3 a, V3 b) {
        Vec3 from = vec(a), to = vec(b);
        Level level = w.level();
        return level.isLoaded(BlockPos.containing(from)) && level.isLoaded(BlockPos.containing(to))
            && level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, w)).getType() == HitResult.Type.MISS;
    }

    @Override
    public boolean fits(V3 feet) {
        BlockPos at = BlockPos.containing(feet.x(), feet.y() + 1.0E-3, feet.z());
        Level level = w.level();
        return level.isLoaded(at) && !harms(level, at) && !harms(level, at.below()) && level.noBlockCollision(w, body(feet));
    }

    @Override
    public double above(V3 feet, double far) {
        double head = feet.y() + w.getBbHeight(), free = WingmanSpace.ceilingAbove(w.level(), vec(feet), head);
        return free < 0 ? far : Math.min(far, free);
    }

    @Override
    public double below(V3 feet, double far) { return Math.min(far, WingmanSpace.floorGap(w.level(), vec(feet))); }
}
