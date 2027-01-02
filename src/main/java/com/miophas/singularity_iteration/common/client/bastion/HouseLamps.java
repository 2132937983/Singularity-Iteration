// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.bastion;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.armory.ArmorShowcaseBlockEntity;
import com.miophas.singularity_iteration.common.armory.ArmoryPieceEntity;
import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.bastion.block.BastionModuleBlock;
import com.miophas.singularity_iteration.common.bastion.block.CubeBlock;
import com.miophas.singularity_iteration.common.bastion.block.RackBlock;
import com.miophas.singularity_iteration.common.bastion.build.Gleam;
import com.miophas.singularity_iteration.common.bastion.cube.Cell;
import com.miophas.singularity_iteration.common.bastion.house.Rouse;
import com.miophas.singularity_iteration.common.bastion.view.Lamps;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 0.1.11.483 (BASTION III): the lamps of a base as the world asks for them ({@link Lamps} has the rules): who is near, which bay works, where a suit goes on. What changed is built
 * again a few sections a tick, those nearest to somebody first, so light runs through a hall as its lamps come on. While nothing changes this is a look at a table twice a second.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class HouseLamps {
    private HouseLamps() { }

    /** Ticks between two looks; sections built again each tick, at most; how far one looks for lamps, and from where on they are forgotten. */
    private static final int LOOK = 10, BUILDS = 3;
    private static final double FAR = 96, FORGET = 160;

    private static final Lamps LAMPS = new Lamps();
    private static final Set<Long> WAITING = ClientState.perLevel(new LinkedHashSet<>());
    private static volatile Vec3 eye = Vec3.ZERO;
    private static boolean was;

    static { ClientState.onLevelEnd(LAMPS::clear); ClientState.onLevelEnd(Rouse.HEARD::clear); }

    /** How bright the lamps at this place burn. Also asked by the threads that build meshes. */
    static float level(int x, int y, int z) {
        if (!FcsClientConfig.bastionLamps()) return Lamps.ON;
        Vec3 e = eye;
        return LAMPS.level(x, y, z, Math.sqrt(e.distanceToSqr(x, y, z)));
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) return;
        eye = mc.gameRenderer.getMainCamera().getPosition();
        boolean on = FcsClientConfig.bastionLamps();
        if (on != was) {
            was = on;
            for (long g : LAMPS.groups()) around(level, g);
            LAMPS.clear();
        }
        if (on && !mc.isPaused() && LAMPS.size() > 0 && level.getGameTime() % (Rouse.HEARD.idle(level.getGameTime()) ? LOOK : 2) == 0) look(level);
        Iterator<Long> i = WAITING.iterator();
        for (int n = 0; n < BUILDS && i.hasNext(); n++) {
            long s = i.next();
            i.remove();
            mc.levelRenderer.setSectionDirty(SectionPos.x(s), SectionPos.y(s), SectionPos.z(s));
        }
    }

    private static void look(ClientLevel level) {
        LAMPS.forget(eye.x, eye.z, FORGET);
        List<double[]> who = new ArrayList<>();
        Set<Long> works = new HashSet<>(), chunks = new HashSet<>();
        for (Player p : level.players()) if (!p.isSpectator()) who.add(new double[]{p.getX(), p.getY() + 1, p.getZ()});
        for (Entity e : level.entitiesForRendering()) {
            if (e instanceof WingmanEntity) who.add(new double[]{e.getX(), e.getY() + 1, e.getZ()});
            else if (e instanceof ArmoryPieceEntity p && !p.isRemoved() && p.target() != null) {      // a suit goes on, or off: where that is there is light
                BlockPos at = p.target().blockPosition();
                for (int dy = -1; dy < 4; dy += 4) for (int dx = -4; dx <= 4; dx += 4) for (int dz = -4; dz <= 4; dz += 4) works.add(Lamps.group(at.getX() + dx, at.getY() + dy, at.getZ() + dz));
            }
        }
        for (long g : LAMPS.groups()) {
            int x = Lamps.corner(g, 0), z = Lamps.corner(g, 2);
            if (Math.hypot(x - eye.x, z - eye.z) < FAR) chunks.add(SectionPos.asLong(x >> 4, 0, z >> 4));
        }
        for (long c : chunks) {
            LevelChunk chunk = level.getChunkSource().getChunk(SectionPos.x(c), SectionPos.z(c), false);
            if (chunk == null) continue;
            for (BlockEntity be : chunk.getBlockEntities().values())
                if (be instanceof ArmorShowcaseBlockEntity bay && bay.task().works() && bay.bay() != null)
                    for (int up = 0; up < 4; up += 3) works.add(Lamps.group(be.getBlockPos().getX(), be.getBlockPos().getY() + up, be.getBlockPos().getZ()));
        }
        long now = level.getGameTime();
        boolean calls = !Rouse.HEARD.idle(now);      // 0.1.11.489: light runs ahead of who was called
        for (long g : LAMPS.tick(level.getGameTime(), who.toArray(new double[0][]), calls ? g -> works.contains(g) || Rouse.HEARD.ready(Lamps.corner(g, 0) + 4, Lamps.corner(g, 1) + 4, Lamps.corner(g, 2) + 4, now) : works::contains)) around(level, g);
    }

    /** The sections whose walls see the lamps of a group. */
    private static void around(ClientLevel level, long group) {
        int x = Lamps.corner(group, 0), y = Lamps.corner(group, 1), z = Lamps.corner(group, 2), r = Gleam.REACH;
        for (int sx = x - r >> 4; sx <= x + Lamps.SIZE + r >> 4; sx++) for (int sz = z - r >> 4; sz <= z + Lamps.SIZE + r >> 4; sz++) {
            LevelChunk chunk = level.getChunkSource().getChunk(sx, sz, false);
            if (chunk == null) continue;
            for (int sy = y - r >> 4; sy <= y + Lamps.SIZE + r >> 4; sy++) {
                int index = chunk.getSectionIndexFromSectionY(sy);
                if (index >= 0 && index < chunk.getSectionsCount() && chunk.getSection(index).maybeHas(HouseLamps::takesLight)) WAITING.add(SectionPos.asLong(sx, sy, sz));
            }
        }
    }

    private static boolean takesLight(BlockState s) { return s.getBlock() instanceof BastionModuleBlock || s.getBlock() instanceof CubeBlock; }

    /** How far along a wall, and up it, another block of it takes part in how it looks ({@link com.miophas.singularity_iteration.common.bastion.cube.Skin}). */
    private static final int ALONG = 9, UP = 33, RACKS = 33;

    /** 0.1.11.488: a block of a base came, went or became part of something: the sections of the walls it may belong to are built again. Those right beside it the game does itself. */
    public static void changed(ClientLevel level, BlockPos pos, BlockState before, BlockState now) {
        if (!(before.getBlock() instanceof CubeBlock) && !(now.getBlock() instanceof CubeBlock)) {
            if (before.isSolidRender(level, pos) == now.isSolidRender(level, pos) || !touches(level, pos)) return;      // 0.1.11.491: what stands before a wall covers a part of it, and its seams run round that
        } else if (kind(before) == kind(now)) return;
        int along = before.getBlock() instanceof RackBlock || now.getBlock() instanceof RackBlock ? RACKS : ALONG;
        int mx = pos.getX() >> 4, my = pos.getY() >> 4, mz = pos.getZ() >> 4;
        for (int sx = pos.getX() - along >> 4; sx <= pos.getX() + along >> 4; sx++) for (int sz = pos.getZ() - along >> 4; sz <= pos.getZ() + along >> 4; sz++) {
            LevelChunk chunk = level.getChunkSource().getChunk(sx, sz, false);
            if (chunk == null) continue;
            for (int sy = pos.getY() - UP >> 4; sy <= pos.getY() + UP >> 4; sy++) {
                int index = chunk.getSectionIndexFromSectionY(sy);
                if (index >= 0 && index < chunk.getSectionsCount() && !(sx == mx && sy == my && sz == mz) && chunk.getSection(index).maybeHas(s -> s.getBlock() instanceof CubeBlock)) WAITING.add(SectionPos.asLong(sx, sy, sz));
            }
        }
    }

    private static boolean touches(ClientLevel level, BlockPos pos) {
        for (Direction d : Direction.values()) if (level.getBlockState(pos.relative(d)).getBlock() instanceof CubeBlock) return true;
        return false;
    }

    /** What others see of it: that its plates move does not change the wall around. */
    private static int kind(BlockState s) { return s.getBlock() instanceof CubeBlock b ? b.cell(s) & 127 | (Cell.gap(b.cell(s)) == Cell.PLAIN ? 0 : 128) : -1; }
}
