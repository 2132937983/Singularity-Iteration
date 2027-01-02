// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.bastion;

import com.miophas.singularity_iteration.common.bastion.block.BastionModuleBlock;
import com.miophas.singularity_iteration.common.bastion.build.Gleam;
import com.miophas.singularity_iteration.common.bastion.build.Kit;
import com.miophas.singularity_iteration.common.bastion.build.Slices;
import com.miophas.singularity_iteration.common.bastion.view.Lamps;
import com.miophas.singularity_iteration.common.client.render.IrisCompat;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/**
 * 0.1.11.470 (BASTION): the lamps around one section, for as long as that section is being meshed. Every thread that builds meshes has its own. Places are counted from the
 * corner of the section, so that a base far from the middle of the world is lit as exactly as one near it.
 *
 * <p>What a mesh builder hands out shows only the section and a rim around it, and how wide the rim is depends on the renderer. So the lamps are looked up in the world itself;
 * sections without one are passed over by their list of states.
 */
final class SectionLight {
    private static final Map<Thread, SectionLight> HERE = ClientState.perLevel(new ConcurrentHashMap<>());
    /** A mesh takes a few milliseconds: after a pause, or when a place comes round again, another one has begun. */
    private static final long PAUSE = 30_000_000;

    private final BitSet done = new BitSet(4096);
    private BlockAndTintGetter level;
    private long section, asked;
    private Gleam gleam;
    private int ox, oy, oz;
    private boolean real;

    private SectionLight() { }

    static SectionLight of(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        SectionLight h = HERE.computeIfAbsent(Thread.currentThread(), t -> new SectionLight());
        long now = System.nanoTime(), at = SectionPos.asLong(pos);
        int cell = (pos.getX() & 15) | (pos.getZ() & 15) << 4 | (pos.getY() & 15) << 8;
        if (h.gleam == null || h.level != level || h.section != at || now - h.asked > PAUSE || h.done.get(cell)) h.begin(level, pos, state, at);
        h.done.set(cell);
        h.asked = now;
        return h;
    }

    Gleam gleam() { return gleam; }
    /** 0.1.11.483: how bright the lamps of this block burn; in a preview they are simply on. */
    float burns(BlockPos p) { return real ? HouseLamps.level(p.getX(), p.getY(), p.getZ()) : Lamps.ON; }
    int x(BlockPos p) { return p.getX() - ox; }
    int y(BlockPos p) { return p.getY() - oy; }
    int z(BlockPos p) { return p.getZ() - oz; }

    private void begin(BlockAndTintGetter from, BlockPos pos, BlockState state, long at) {
        level = from;
        section = at;
        done.clear();
        ox = pos.getX() & ~15;
        oy = pos.getY() & ~15;
        oz = pos.getZ() & ~15;
        int x0 = ox, y0 = oy, z0 = oz;
        ClientLevel world = Minecraft.getInstance().level;
        boolean real = this.real = world != null && world.isLoaded(pos) && world.getBlockState(pos) == state;      // a preview, a ponder scene, a flying contraption: what it shows is all there is
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        gleam = new Gleam(new Gleam.Place() {
            @Override
            public int shut(int x, int y, int z) {
                BlockState s = state(x, y, z);
                if (s.getBlock() instanceof BastionModuleBlock b) return b.layout(s).shut(b.part(s));
                return s.isSolidRender(from, p.set(x0 + x, y0 + y, z0 + z)) ? Kit.ALL : 0;
            }

            private BlockState state(int x, int y, int z) {
                p.set(x0 + x, y0 + y, z0 + z);
                return real && (x < 0 || y < 0 || z < 0 || x > 15 || y > 15 || z > 15) ? world.getBlockState(p) : from.getBlockState(p);
            }

            @Override
            public int block(int x, int y, int z) { return from.getBrightness(LightLayer.BLOCK, p.set(x0 + x, y0 + y, z0 + z)); }

            @Override
            public int sky(int x, int y, int z) { return from.getBrightness(LightLayer.SKY, p.set(x0 + x, y0 + y, z0 + z)); }
        }, real ? lamps(world, SectionPos.x(at), SectionPos.y(at), SectionPos.z(at)) : List.of(), IrisCompat.shaderPackInUse());
    }

    /** The lamps that reach into a section, counted from its corner. */
    static List<Gleam.Source> lamps(ClientLevel world, int sx, int sy, int sz) {
        List<Gleam.Source> out = new ArrayList<>();
        for (int cx = -1; cx <= 1; cx++) for (int cz = -1; cz <= 1; cz++) {
            ChunkAccess chunk = world.getChunkSource().getChunk(sx + cx, sz + cz, ChunkStatus.FULL, false);
            if (chunk == null) continue;
            for (int cy = -1; cy <= 1; cy++) {
                int index = chunk.getSectionIndexFromSectionY(sy + cy);
                if (index < 0 || index >= chunk.getSectionsCount()) continue;
                LevelChunkSection s = chunk.getSection(index);
                if (s.hasOnlyAir() || !s.maybeHas(SectionLight::shines)) continue;
                for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                    BlockState state = s.getBlockState(x, y, z);
                    if (shines(state)) add(out, state, cx * 16 + x, cy * 16 + y, cz * 16 + z, HouseLamps.level((sx + cx) * 16 + x, (sy + cy) * 16 + y, (sz + cz) * 16 + z));
                }
            }
        }
        return out;
    }

    private static boolean shines(BlockState s) { return s.getLightEmission() > 0 && s.getBlock() instanceof BastionModuleBlock; }

    private static void add(List<Gleam.Source> out, BlockState state, int x, int y, int z, float level) {
        BastionModuleBlock b = (BastionModuleBlock) state.getBlock();
        Slices slices = ModuleModel.slices(b.kind(), b.layout(state));
        if (slices == null) return;
        for (Slices.Lamp l : slices.lamps[b.part(state)]) {
            Gleam.Source s = Gleam.Source.of(l, b.kind(), x, y, z).at(level);
            float dx = Math.max(0, Math.abs(s.x() - 8) - 8), dy = Math.max(0, Math.abs(s.y() - 8) - 8), dz = Math.max(0, Math.abs(s.z() - 8) - 8);
            if (dx * dx + dy * dy + dz * dz < s.reach() * s.reach()) out.add(s);
        }
    }
}
