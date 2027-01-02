// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.bastion;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.bastion.block.BastionRegistry;
import com.miophas.singularity_iteration.common.bastion.block.GearWallBlockEntity;
import com.miophas.singularity_iteration.common.bastion.block.RackBlock;
import com.miophas.singularity_iteration.common.bastion.cube.Cell;
import com.miophas.singularity_iteration.common.bastion.cube.Rack;
import com.miophas.singularity_iteration.common.bastion.view.Handover;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.488 (BASTION IV): what moves in a row of racks: its two flaps, and what lies behind them or is on its way. While a row is shut there is nothing to draw here: then it is part
 * of the wall, as every other block is.
 */
final class RackRenderer implements BlockEntityRenderer<GearWallBlockEntity> {
    private static final Vector3f NONE = new Vector3f();

    private record Cut(int blocks, long at, Rack.Flaps flaps, int[][] light, long[] lit) {
        /** As the wall has it, the tray and the roof. */
        int[][] light(ClientLevel level, BlockPos base, Matrix4f rest, int side) {
            long now = level.getGameTime();
            if (Math.abs(now - lit[0]) >= WallLight.AGAIN) {
                lit[0] = now;
                light[0] = WallLight.of(level, flaps.tray(), Cell.SOUTH, base, rest, side);
                light[1] = WallLight.of(level, flaps.roof(), Cell.SOUTH, base, rest, side);
            }
            return light;
        }
    }
    private static final Map<GearWallBlockEntity, Cut> CUTS = ClientState.perReload(ClientState.perLevel(new WeakHashMap<>()));

    private static Cut flaps(GearWallBlockEntity wall, GearWallView view, ClientLevel level, double now) {
        Cut c = CUTS.get(wall);
        if (c == null || c.blocks != view.row.size() || now - c.at > 100 || now < c.at) {      // the seams run on from the wall beside it, and that may change
            BlockPos p = wall.getBlockPos();
            int x = DriveRenderer.fold(p.getX()), y = DriveRenderer.fold(p.getY()), z = DriveRenderer.fold(p.getZ());
            CUTS.put(wall, c = new Cut(view.row.size(), (long) now, Rack.flaps(DriveRenderer.field(level, x, y, z), p.getX() - x, p.getY() - y, p.getZ() - z), new int[2][], new long[]{Long.MIN_VALUE / 2}));
        }
        return c;
    }

    @Override
    public void render(GearWallBlockEntity wall, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (wall.isRemoved()) return;      // the game draws it until its section is built again
        GearWallBlockEntity.Front f = wall.front();
        if (!wall.rack() || !(wall.getLevel() instanceof ClientLevel level)) return;
        GearWallView view = GearWallView.of(wall);
        view.step(wall, f, partial);
        double now = level.getGameTime() + (double) partial;
        GearWallView lead = view.lead();
        if (!lead.drawn(now) && view.shows[0] == null) return;
        Vec3 front = new Vec3(f.x(.9), f.y(), f.z(.9));
        int game = LevelRenderer.getLightColor(level, BlockPos.containing(front.x, front.y + .5, front.z));
        MultiBufferSource room = RoomLight.in(level, front, 1, 1, buffers);
        pose.pushPose();
        pose.translate(.5, 0, .5);
        Handover go = view.at(wall, f, 0, partial, NONE);
        Hung lies = view.lies(wall);
        if (go != null) {
            if (view.carried(wall, 0, partial)) {
                float away = 1 - go.reach;      // in a hand it has the light of the game
                view.shows[0].what.draw(pose, go.thing, away >= 1 ? room : RoomLight.in(level, front, 1, away, buffers), game);
            }
        } else if (lies != null && lead.flaps() > 0) {
            Handover.Rest r = view.rest(lies);
            lies.draw(pose, view.space(wall, f).mul(r.lies(0)).scale(r.size()), room, game);
        }
        if (view.index == 0) {
            float q = view.flaps();
            Cut cut = flaps(wall, view, level, now);
            Matrix4f row = view.space(wall, f);
            int[][] in = q < 1 ? cut.light(level, wall.getBlockPos(), new Matrix4f().translation(.5F, 0, .5F).mul(row), wall.getBlockState().getValue(RackBlock.FACING).get3DDataValue()) : new int[2][];
            if (q <= 0) row.translate(0, 0, -.0015F);      // the wall covers them as soon as it is there
            VertexConsumer vc = CubePen.begin(room);
            CubePen.draw(cut.flaps.tray(), in[0], 1 - q, pose.last(), new Matrix4f(row).mul(Rack.swings(q, false)), vc, game);
            CubePen.draw(cut.flaps.roof(), in[1], 1 - q, pose.last(), new Matrix4f(row).mul(Rack.swings(q, true)), vc, game);
        }
        pose.popPose();
    }

    /** 0.1.11.491: the first of a row draws the flaps of all of it, and may stand in a section that one does not see, and still be in sight. The game asks for the box below then. */
    @Override
    public boolean shouldRenderOffScreen(GearWallBlockEntity wall) { return true; }

    @Override
    public int getViewDistance() { return 48; }

    @Override
    public AABB getRenderBoundingBox(GearWallBlockEntity wall) {
        AABB own = new AABB(wall.getBlockPos());
        if (wall.isRemoved()) return own;
        GearWallView view = GearWallView.of(wall);
        if (view.index == 0) for (GearWallBlockEntity w : view.row) own = own.minmax(new AABB(w.getBlockPos()));
        return own.inflate(wall.job(0) != null || view.shows[0] != null ? 8 : 1.2);
    }

    @EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    static final class Setup {
        private Setup() { }

        @SubscribeEvent
        static void renderers(EntityRenderersEvent.RegisterRenderers event) { event.registerBlockEntityRenderer(BastionRegistry.RACK_ENTITY.get(), c -> new RackRenderer()); }
    }
}
