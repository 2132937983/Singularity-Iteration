// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.bastion;

import com.miophas.singularity_iteration.common.bastion.block.BastionModuleBlock;
import com.miophas.singularity_iteration.common.bastion.build.Gleam;
import com.miophas.singularity_iteration.common.bastion.build.Kit;
import com.miophas.singularity_iteration.common.client.render.IrisCompat;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 0.1.11.470 (BASTION): the lamps of a base for what stands and moves in it, as {@link SectionLight} is for its walls: both are lit by the same {@link Gleam}, so a thing belongs
 * to its room. A place is asked once a second; in between it costs a look into a table. Only for the thread that draws.
 */
final class ThingLight {
    private ThingLight() { }

    private static final int AGAIN = 20, MANY = 512;

    private record Room(Gleam gleam, long until) { }
    private record Spot(Gleam.Probe probe, long until) { }

    private static final Map<Long, Room> ROOMS = ClientState.perLevel(new HashMap<>());
    private static final Map<Long, Spot> SPOTS = ClientState.perLevel(new HashMap<>());

    /** The light in the middle of a block. */
    static Gleam.Probe at(ClientLevel level, BlockPos p) { return at(level, p.getX() + .5, p.getY() + .5, p.getZ() + .5, 0, 1); }

    /** The light between y and y + high, in so many heights; places that are less than a quarter of a block apart share it. */
    static Gleam.Probe at(ClientLevel level, double x, double y, double z, float high, int heights) {
        long now = level.getGameTime(), key = (Math.round(x * 4) & 0xFFFFFFL) << 40 | (Math.round(z * 4) & 0xFFFFFFL) << 16 | (Math.round(y * 4) & 0xFFFL) << 4 | heights & 15;
        Spot s = SPOTS.get(key);
        if (s != null && now < s.until && now > s.until - 2 * AGAIN) return s.probe;
        if (SPOTS.size() > MANY) SPOTS.values().removeIf(o -> now >= o.until);
        int sx = SectionPos.blockToSectionCoord(x), sy = SectionPos.blockToSectionCoord(y), sz = SectionPos.blockToSectionCoord(z);
        Gleam.Probe probe = room(level, sx, sy, sz, now).probe((float) (x - sx * 16.0), (float) (y - sy * 16.0), (float) (z - sz * 16.0), high, heights);
        SPOTS.put(key, new Spot(probe, now + AGAIN + (key * 31 >>> 16 & 7)));      // not all in the same tick
        return probe;
    }

    /** 0.1.11.492: what the mesh of a section asks; places are counted from the corner of the section of {@code p}. */
    static Gleam gleam(ClientLevel level, BlockPos p) { return room(level, p.getX() >> 4, p.getY() >> 4, p.getZ() >> 4, level.getGameTime()); }

    private static Gleam room(ClientLevel level, int sx, int sy, int sz, long now) {
        long key = SectionPos.asLong(sx, sy, sz);
        Room r = ROOMS.get(key);
        if (r != null && now < r.until && now > r.until - 2 * AGAIN) return r.gleam;
        if (ROOMS.size() > MANY / 8) ROOMS.values().removeIf(o -> now >= o.until);
        int x0 = sx * 16, y0 = sy * 16, z0 = sz * 16;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        Gleam g = new Gleam(new Gleam.Place() {
            @Override
            public int shut(int x, int y, int z) {
                BlockState s = level.getBlockState(p.set(x0 + x, y0 + y, z0 + z));
                if (s.getBlock() instanceof BastionModuleBlock b) return b.layout(s).shut(b.part(s));
                return s.isSolidRender(level, p) ? Kit.ALL : 0;
            }

            @Override
            public int block(int x, int y, int z) { return level.getBrightness(LightLayer.BLOCK, p.set(x0 + x, y0 + y, z0 + z)); }

            @Override
            public int sky(int x, int y, int z) { return level.getBrightness(LightLayer.SKY, p.set(x0 + x, y0 + y, z0 + z)); }
        }, SectionLight.lamps(level, sx, sy, sz), IrisCompat.shaderPackInUse());
        ROOMS.put(key, new Room(g, now + AGAIN));
        return g;
    }
}
