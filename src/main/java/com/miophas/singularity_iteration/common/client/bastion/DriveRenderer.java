// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.bastion;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.bastion.block.BastionRegistry;
import com.miophas.singularity_iteration.common.bastion.block.Cubes;
import com.miophas.singularity_iteration.common.bastion.block.DriveBlockEntity;
import com.miophas.singularity_iteration.common.bastion.block.LeafBlock;
import com.miophas.singularity_iteration.common.bastion.build.Way;
import com.miophas.singularity_iteration.common.bastion.cube.Cell;
import com.miophas.singularity_iteration.common.bastion.cube.Face;
import com.miophas.singularity_iteration.common.bastion.cube.Field;
import com.miophas.singularity_iteration.common.bastion.cube.Finder;
import com.miophas.singularity_iteration.common.bastion.cube.Leaf;
import com.miophas.singularity_iteration.common.bastion.cube.Opening;
import com.miophas.singularity_iteration.common.bastion.view.Ink;
import com.miophas.singularity_iteration.common.client.render.IrisCompat;
import com.miophas.singularity_iteration.common.client.render.WorldFxEvent;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** 0.1.11.488 (BASTION IV): the plates of an opening while it is not shut. They are the faces of the wall that was there ({@link Leaf}), cut where they part. */
public final class DriveRenderer implements BlockEntityRenderer<DriveBlockEntity> {
    /** Ticks that it goes on after it has shut: the wall is built again meanwhile. */
    private static final long STAYS = 12;
    /** Blocks it lies behind the wall, so that the wall covers it as soon as it is there. */
    private static final float BEHIND = .0015F;
    /** Places of the faces are counted from here, or they would be blurred far from the middle of the world; the sheets begin again after so many blocks. */
    private static final int FOLD = 48;

    /** ends: of each plate the faces that one sees when it lies in the wall. */
    private record Cut(Opening of, long since, List<Leaf> leaves, List<List<Face>> ends, int[][] light, long[] lit) {
        /** As the wall has it; counted from {@code base}. */
        int[] light(int i, ClientLevel level, BlockPos base) {
            long now = level.getGameTime();
            if (Math.abs(now - lit[0]) >= WallLight.AGAIN) { lit[0] = now; java.util.Arrays.fill(light, null); }
            int side = Cell.side(of.normal(), leaves.get(i).face() > 0);
            return light[i] != null ? light[i] : (light[i] = WallLight.of(level, leaves.get(i).faces(), side, base, null, side));
        }
    }

    /** What is in sight, or was: whose opening one looks at is asked of these. */
    private static final Map<DriveBlockEntity, Boolean> DRAWN = ClientState.perLevel(new WeakHashMap<>());
    private static final Map<DriveBlockEntity, Cut> CUTS = ClientState.perReload(ClientState.perLevel(new WeakHashMap<>()));

    /** The same place, near 0. */
    static int fold(int at) { return Math.floorDiv(at, FOLD) * FOLD; }

    static Field field(ClientLevel level, int x, int y, int z) {
        Field f = Cubes.field(level);
        return (a, b, c) -> f.at(a + x, b + y, c + z);
    }

    static Opening moved(Opening o, int x, int y, int z) { return new Opening(o.x() - x, o.y() - y, o.z() - z, o.normal(), o.axis(), o.wide(), o.high(), o.plates(), o.ends()); }

    private static Cut cut(DriveBlockEntity d, ClientLevel level, Opening o) {
        Cut c = CUTS.get(d);
        if (c == null || c.since != d.since() || !c.of.equals(o)) {
            int x = fold(o.x()), y = fold(o.y()), z = fold(o.z());
            List<Leaf> l = Leaf.of(field(level, x, y, z), moved(o, x, y, z));
            CUTS.put(d, c = new Cut(o, d.since(), l, l.stream().map(q -> q.faces().stream().filter(f -> Cell.axisOf(f.side()) == o.axis()).toList()).toList(), new int[l.size()][], new long[]{Long.MIN_VALUE / 2}));
        }
        return c;
    }

    /** Until when the plates of an opening are drawn, world time. */
    private static final Map<DriveBlockEntity, Long> UNTIL = ClientState.perLevel(new WeakHashMap<>());

    /** While it is not shut, and for a moment after that. The server says when it is: its clock may be behind this one. */
    private static boolean shows(DriveBlockEntity d, ClientLevel level, long now) {
        if (!d.leads()) return false;
        Opening o = d.opening();
        BlockState s = level.getBlockState(new BlockPos(o.x(), o.y(), o.z()));
        if (d.opens() || d.age(now) < d.from() * o.ticks() || s.getBlock() instanceof LeafBlock && LeafBlock.how(s) > Cell.SHUT) { UNTIL.put(d, now + STAYS); return true; }
        return d.age(now) < d.from() * o.ticks() + STAYS || now < UNTIL.getOrDefault(d, Long.MIN_VALUE);
    }

    @Override
    public void render(DriveBlockEntity d, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (d.isRemoved()) return;
        DRAWN.put(d, true);
        if (!(d.getLevel() instanceof ClientLevel level) || !shows(d, level, level.getGameTime())) return;
        Opening o = d.opening();
        float q = d.at(level.getGameTime(), partial);
        Way w = Way.of(o);
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        Vec3[] from = new Vec3[2];      // the foot of a column of air on each side
        float high = o.normal() == 1 ? 2 : w.hi()[1];
        for (int s = 0; s < 2; s++) from[s] = o.normal() == 1 ? new Vec3(w.mx(), s == 1 ? o.y() + 1.1 : o.y() - 2.2, w.mz()) : new Vec3(w.mx() + (o.normal() == 0 ? s * 1.6 - .8 : 0), w.y0(), w.mz() + (o.normal() == 2 ? s * 1.6 - .8 : 0));
        double side = o.normal() == 1 ? eye.y - o.y() - .5 : o.normal() == 0 ? eye.x - w.mx() : eye.z - w.mz();
        BlockPos home = d.getBlockPos();
        int x = fold(o.x()), y = fold(o.y()), z = fold(o.z());
        float[] go = new float[3];
        Cut cut = cut(d, level, o);
        BlockPos base = new BlockPos(x, y, z);
        for (int s = 0; s < 2; s++) {
            if ((s == 1) != side > 0 && q <= 0) continue;      // from behind one sees nothing of a wall that is shut
            MultiBufferSource room = RoomLight.in(level, from[s], high, 1, buffers);
            VertexConsumer vc = CubePen.begin(room);
            int game = LevelRenderer.getLightColor(level, BlockPos.containing(from[s].x, from[s].y + high / 2, from[s].z));
            for (int i = 0; i < cut.leaves.size(); i++) {
                Leaf l = cut.leaves.get(i);
                if (l.face() != (s == 1 ? 1 : -1)) continue;
                l.at(q, go);
                go[o.normal()] -= l.face() * BEHIND;
                CubePen.draw(q >= 1 ? cut.ends.get(i) : l.faces(), q >= 1 ? null : cut.light(i, level, base), 1, pose.last(), new Matrix4f().translation(x - home.getX() + go[0], y - home.getY() + go[1], z - home.getZ() + go[2]), vc, game);
            }
        }
    }

    /** The drives in sight that a block at {@code at} may matter to. */
    static List<int[]> near(ClientLevel level, BlockPos at) {
        List<int[]> out = new ArrayList<>();
        int r = Opening.WIDEST + Opening.DEEPEST + 1;
        for (DriveBlockEntity d : DRAWN.keySet()) {
            BlockPos p = d.getBlockPos();
            if (!d.isRemoved() && d.getLevel() == level && Math.abs(p.getX() - at.getX()) <= r && Math.abs(p.getZ() - at.getZ()) <= r && Math.abs(p.getY() - at.getY()) <= 64) out.add(new int[]{p.getX(), p.getY(), p.getZ()});
        }
        return out;
    }

    /** What is said of an opening to who looks at it: to everybody at its drive; at the wall itself only to its owner, or while it is open, for not everybody has to know that it opens. */
    @Nullable
    public static DriveBlockEntity answers(ClientLevel level, BlockPos p, Player player) {
        if (level.getBlockEntity(p) instanceof DriveBlockEntity d) {
            if (!d.leads() && d.opening() != null) for (DriveBlockEntity o : DRAWN.keySet()) if (o.leads() && !o.isRemoved() && o.getLevel() == level && o.opening().equals(d.opening())) return o;
            return d;
        }
        BlockState s = level.getBlockState(p);
        if (!(s.getBlock() instanceof LeafBlock) || LeafBlock.how(s) == Cell.PLAIN) return null;
        for (DriveBlockEntity d : DRAWN.keySet()) if (d.leads() && !d.isRemoved() && d.getLevel() == level && d.opening().holds(p.getX(), p.getY(), p.getZ())) return d.belongsTo(player) || d.opens() ? d : null;
        return null;
    }

    /** 0.1.11.491: the plates of a large one reach far from the drive, which may be in a section that one does not see, and still be in sight. The game asks for the box below then. */
    @Override
    public boolean shouldRenderOffScreen(DriveBlockEntity d) { return true; }

    /** A hall without its gate looks open from afar: they go as far as the blocks around them. */
    @Override
    public int getViewDistance() { return Math.max(64, Minecraft.getInstance().options.getEffectiveRenderDistance() * 16); }

    @Override
    public AABB getRenderBoundingBox(DriveBlockEntity d) {
        Opening o = d.leads() ? d.opening() : null;
        if (o == null) return new AABB(d.getBlockPos());
        return new AABB(o.x(), o.y(), o.z(), o.cell(o.wide() - 1, o.high() - 1, 0) + 1, o.cell(o.wide() - 1, o.high() - 1, 1) + 1, o.cell(o.wide() - 1, o.high() - 1, 2) + 1).inflate(Opening.DEEPEST);
    }

    @EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
    static final class Marks {
        private Marks() { }

        private static final float CLOSE_MS = 180;
        private static long looked = Long.MIN_VALUE, since;

        /** What it is, how it works now, and what a click will do. */
        @SubscribeEvent
        static void draw(WorldFxEvent event) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || mc.player == null || mc.options.hideGui || IrisCompat.isShadowPass() || FcsClientConfig.latticeView() != LatticeView.ALL) return;
            BlockHitResult hit = mc.hitResult instanceof BlockHitResult h && h.getType() != HitResult.Type.MISS ? h : null;
            DriveBlockEntity d = hit == null ? null : answers(mc.level, hit.getBlockPos(), mc.player);
            if (d == null) { looked = Long.MIN_VALUE; return; }
            long now = Util.getMillis(), key = d.getBlockPos().asLong();
            if (key != looked) { looked = key; since = now; }
            float k = Math.min(1, (now - since) / CLOSE_MS);
            Camera camera = event.getCamera();
            Vec3 eye = camera.getPosition();
            Ink ink = new Ink(Math.floor(eye.x), Math.floor(eye.y), Math.floor(eye.z));
            List<Component> rows = new ArrayList<>();
            Component name, does;
            if (d.opening() == null) {
                String w = d.why().name().toLowerCase(Locale.ROOT);
                name = d.getBlockState().getBlock().getName();
                does = Component.translatable("lattice.mio_icif.drive." + w);
                if (d.why() != Finder.Why.NONE) rows.add(Component.translatable("lattice.mio_icif.drive." + w + ".do"));
            } else if (d.landing()) {
                name = Component.translatable("entity.mio_icif.bastion_lift");
                does = Component.translatable("lattice.mio_icif.drive." + (d.here() ? "ride" : "call"));
            } else {
                boolean roof = d.roof();
                name = Component.translatable("lattice.mio_icif.drive." + (roof ? "hatch" : "door"));
                does = Component.translatable("lattice.mio_icif.gate." + (roof ? d.held() ? "close" : "open" : d.held() ? "let" : "hold"));
                rows.add(Component.translatable("lattice.mio_icif.gate." + (d.powered() ? "powered" : d.held() ? "held" : !roof ? "self" : d.opens() ? "flies" : "shut")));
            }
            if (d.closed()) rows.add(Component.translatable("lattice.mio_icif.gate.closed"));
            Vec3 at = hit.getLocation().add(eye.subtract(hit.getLocation()).normalize().scale(.3));
            LatticePainter.paint(ink, List.of(new LatticePainter.Tag(new Vector3f((float) (at.x - ink.ox), (float) (at.y - ink.oy), (float) (at.z - ink.oz)), name, does, rows, k, 1, false)), event.getPoseStack(), mc.renderBuffers().bufferSource(), camera);
        }
    }

    @EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    static final class Setup {
        private Setup() { }

        @SubscribeEvent
        static void renderers(EntityRenderersEvent.RegisterRenderers event) { event.registerBlockEntityRenderer(BastionRegistry.DRIVE_ENTITY.get(), c -> new DriveRenderer()); }
    }
}
