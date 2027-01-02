// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.bastion;

import com.miophas.singularity_iteration.common.bastion.block.BastionModuleBlock;
import com.miophas.singularity_iteration.common.bastion.block.CubeBlock;
import com.miophas.singularity_iteration.common.bastion.block.Cubes;
import com.miophas.singularity_iteration.common.bastion.build.Gleam;
import com.miophas.singularity_iteration.common.bastion.build.Kit;
import com.miophas.singularity_iteration.common.bastion.build.Slices;
import com.miophas.singularity_iteration.common.bastion.cube.Cell;
import com.miophas.singularity_iteration.common.bastion.cube.Face;
import com.miophas.singularity_iteration.common.bastion.cube.Skin;
import com.miophas.singularity_iteration.common.bastion.view.Lamps;
import com.miophas.singularity_iteration.common.client.render.IrisCompat;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.BlockGetter;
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

    // 0.1.11.488: the blocks of a base round this section, each looked up once: a wall looks eight blocks along itself and thirty-two up
    private static final int SIDE = 34, TALL = 82, LOW = -9, DOWN = -33;
    private final int[] cells = new int[SIDE * SIDE * TALL];
    private final List<Face> faces = new ArrayList<>();
    private final Skin skin = new Skin(this::cell, faces::add);
    private ClientLevel world;
    private int fx, fy, fz;

    private SectionLight() { }

    /** What one sees of the block at this place; gone with the next question. Places are counted from {@link #skinX} and so on. */
    List<Face> faces(BlockPos p) {
        faces.clear();
        skin.draw(skinX(p), skinY(p), skinZ(p));
        return faces;
    }

    int skinX(BlockPos p) { return p.getX() - ox + fx; }
    int skinY(BlockPos p) { return p.getY() - oy + fy; }
    int skinZ(BlockPos p) { return p.getZ() - oz + fz; }

    private int cell(int x, int y, int z) {
        x -= fx; y -= fy; z -= fz;
        int a = x - LOW, b = y - DOWN, c = z - LOW;
        if (a < 0 || b < 0 || c < 0 || a >= SIDE || b >= TALL || c >= SIDE) return look(x, y, z);
        int i = (b * SIDE + c) * SIDE + a;
        return (cells[i] != 0 ? cells[i] : (cells[i] = look(x, y, z) + 1)) - 1;
    }

    private int look(int x, int y, int z) {
        BlockPos p = new BlockPos(ox + x, oy + y, oz + z);
        boolean far = real && (x < 0 || y < 0 || z < 0 || x > 15 || y > 15 || z > 15);
        BlockGetter in = far ? world : level;      // what a mesh builder hands out ends a little beyond the section: nobody may ask it for more
        int c = Cubes.cell(in, p, in.getBlockState(p));
        if ((Cell.what(c) == Cell.RACK || Cell.what(c) == Cell.CORE) && real && Ajar.open(p)) return c | Cell.MOVES << 7;
        return Cell.what(c) == Cell.LAMP && real && HouseLamps.level(p.getX(), p.getY(), p.getZ()) < Lamps.ON ? Cell.rests(c) : c;
    }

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
        fx = Math.floorMod(ox, 48); fy = Math.floorMod(oy, 48); fz = Math.floorMod(oz, 48);      // the sheets begin again after so many blocks
        Arrays.fill(cells, 0);
        skin.begin();
        ClientLevel world = this.world = Minecraft.getInstance().level;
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

    private static boolean shines(BlockState s) { return s.getLightEmission() > 0 && (s.getBlock() instanceof BastionModuleBlock || s.getBlock() instanceof CubeBlock); }

    /** 0.1.11.488: how bright a light of a base is; its glass is as large as its block. */
    private static final float POWER = 3;

    private static void add(List<Gleam.Source> out, BlockState state, int x, int y, int z, float level) {
        if (state.getBlock() instanceof CubeBlock c) {
            int f = Cell.face(c.cell(state)), nx = Cell.step(f, 0), ny = Cell.step(f, 1), nz = Cell.step(f, 2);
            put(out, new Gleam.Source(x + .5F + nx * .5F, y + .5F + ny * .5F, z + .5F + nz * .5F, nx, ny, nz, POWER, .93F, .97F, 1).at(level));
            return;
        }
        BastionModuleBlock b = (BastionModuleBlock) state.getBlock();
        Slices slices = ModuleModel.slices(b.kind(), b.layout(state));
        if (slices == null) return;
        for (Slices.Lamp l : slices.lamps[b.part(state)]) put(out, Gleam.Source.of(l, b.kind(), x, y, z).at(level));
    }

    private static void put(List<Gleam.Source> out, Gleam.Source s) {
        float dx = Math.max(0, Math.abs(s.x() - 8) - 8), dy = Math.max(0, Math.abs(s.y() - 8) - 8), dz = Math.max(0, Math.abs(s.z() - 8) - 8);
        if (dx * dx + dy * dy + dz * dz < s.reach() * s.reach()) out.add(s);
    }
}
