// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.game;

import com.miophas.singularity_iteration.common.client.acoustics.field.Space;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.Arrays;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

/**
 * The building around the ear as numbers of the {@link Materials}, section by section. The game thread reads the world a few
 * sections a tick and keeps them; one changed block changes one number.
 */
final class Surroundings {
    /** Sections read in one tick; the first picture of a new place may take more. */
    private static final int BUDGET = 6, FIRST = 40;
    private static final int REACH = Space.WIDE / 2, RISE = Space.HIGH / 2;
    static final char[] EMPTY = new char[4096];

    final Materials materials = new Materials();
    private final Long2ObjectOpenHashMap<char[]> sections = new Long2ObjectOpenHashMap<>();
    /** Grows with every change that sound can notice. */
    int version;
    /** The last view had parts nobody has read yet: they counted as open air. */
    boolean unread;
    /** The chunk of the last view. */
    private int lastX, lastZ;

    /** What the worker needs to build the {@link Space} around (x, y, z). */
    record View(int x, int y, int z, int sx, int sy, int sz, int wide, int high, char[][] parts) {
        void copy(Space to) {
            to.centre(x, y, z);
            for (int cy = 0; cy < Space.HIGH; cy++) {
                int wy = to.y0 + cy, py = (wy >> 4) - sy;
                for (int cz = 0; cz < Space.WIDE; cz++) {
                    int wz = to.z0 + cz, pz = (wz >> 4) - sz, row = Space.index(0, cy, cz), at = (wy & 15) << 8 | (wz & 15) << 4;
                    for (int cx = 0; cx < Space.WIDE; ) {
                        int wx = to.x0 + cx, inside = wx & 15, run = Math.min(16 - inside, Space.WIDE - cx);
                        char[] part = parts[(py * wide + pz) * wide + (wx >> 4) - sx];
                        System.arraycopy(part, at | inside, to.cells, row + cx, run);
                        cx += run;
                    }
                }
            }
        }
    }

    /** The view from (x, y, z), or null while too much of it has not been read. */
    View look(ClientLevel level, int x, int y, int z) {
        int sx = x - REACH >> 4, sy = y - RISE >> 4, sz = z - REACH >> 4;
        int wide = Math.max((x + REACH >> 4) - sx, (z + REACH >> 4) - sz) + 1, high = (y + RISE >> 4) - sy + 1;
        char[][] parts = new char[wide * wide * high][];
        int missing = 0, near = 0;
        lastX = x >> 4;
        lastZ = z >> 4;
        for (int i = 0; i < parts.length; i++) {
            int px = sx + i % wide, pz = sz + i / wide % wide, py = sy + i / (wide * wide);
            parts[i] = sections.get(SectionPos.asLong(px, py, pz));
            if (parts[i] == null) {
                missing++;
                if (Math.abs(px - (x >> 4)) <= 1 && Math.abs(pz - (z >> 4)) <= 1 && Math.abs(py - (y >> 4)) <= 1) near++;
            }
        }
        // The nearest first; what is still missing counts as open air until it is read.
        for (int budget = near > 9 ? FIRST : BUDGET; budget > 0 && missing > 0; missing--) {
            int best = -1, least = Integer.MAX_VALUE;
            for (int i = 0; i < parts.length; i++) {
                if (parts[i] != null) continue;
                int dx = (sx + i % wide << 4) + 8 - x, dz = (sz + i / wide % wide << 4) + 8 - z, dy = (sy + i / (wide * wide) << 4) + 8 - y, d = dx * dx + dy * dy + dz * dz;
                if (d < least) { least = d; best = i; }
            }
            int px = sx + best % wide, pz = sz + best / wide % wide, py = sy + best / (wide * wide);
            char[] read = read(level, px, py, pz);
            parts[best] = read == null ? EMPTY : read;
            if (read != null) {   // a chunk that is not there costs nothing
                sections.put(SectionPos.asLong(px, py, pz), read);
                version++;
                budget--;
            }
        }
        unread = missing > 0;
        for (int i = 0; i < parts.length; i++) if (parts[i] == null) parts[i] = EMPTY;
        return new View(x, y, z, sx, sy, sz, wide, high, parts);
    }

    /** Null when the chunk is not there. */
    private char[] read(ClientLevel level, int px, int py, int pz) {
        LevelChunk chunk = level.getChunkSource().getChunk(px, pz, false);
        if (chunk == null) return null;
        int index = level.getSectionIndexFromSectionY(py);
        if (index < 0 || index >= chunk.getSectionsCount()) return EMPTY;
        LevelChunkSection section = chunk.getSection(index);
        if (section.hasOnlyAir()) return EMPTY;
        char[] out = new char[4096];
        for (int i = 0; i < 4096; i++) out[i] = materials.of(section.getBlockState(i & 15, i >> 8, i >> 4 & 15));
        return out;
    }

    void changed(BlockPos pos, BlockState now) {
        long key = SectionPos.asLong(pos);
        char[] section = sections.get(key);
        if (section == null) return;
        int at = (pos.getY() & 15) << 8 | (pos.getZ() & 15) << 4 | pos.getX() & 15;
        char kind = materials.of(now);
        if (section[at] == kind) return;
        if (section == EMPTY) sections.put(key, section = Arrays.copyOf(EMPTY, EMPTY.length));
        section[at] = kind;
        version++;
    }

    /** The chunk came or went. */
    void forget(int chunkX, int chunkZ) {
        boolean known = sections.keySet().removeIf((long key) -> SectionPos.x(key) == chunkX && SectionPos.z(key) == chunkZ);
        if (known || Math.abs(chunkX - lastX) <= REACH / 16 + 1 && Math.abs(chunkZ - lastZ) <= REACH / 16 + 1) version++;
    }

    /** Drops what lies far behind. */
    void trim(int x, int z) {
        if (sections.size() > 700)
            sections.keySet().removeIf((long key) -> Math.abs(SectionPos.x(key) - (x >> 4)) > 5 || Math.abs(SectionPos.z(key) - (z >> 4)) > 5);
    }

    int size() { return sections.size(); }
}
