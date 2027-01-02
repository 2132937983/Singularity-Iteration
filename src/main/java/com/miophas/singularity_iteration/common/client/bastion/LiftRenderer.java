// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.bastion;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.bastion.block.BastionRegistry;
import com.miophas.singularity_iteration.common.bastion.block.LiftBlockEntity;
import com.miophas.singularity_iteration.common.bastion.block.LiftEntity;
import com.miophas.singularity_iteration.common.bastion.build.Kit;
import com.miophas.singularity_iteration.common.bastion.build.Stand;
import com.miophas.singularity_iteration.common.bastion.cube.Cell;
import com.miophas.singularity_iteration.common.bastion.cube.Face;
import com.miophas.singularity_iteration.common.bastion.cube.Field;
import com.miophas.singularity_iteration.common.bastion.cube.Opening;
import com.miophas.singularity_iteration.common.bastion.cube.Plate;
import com.miophas.singularity_iteration.common.bastion.view.Leaves;
import com.miophas.singularity_iteration.common.bastion.view.Lift;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Matrix4f;

/** 0.1.11.470 (BASTION): what moves at a landing of a lift: its cover, the deck while it stands there, and the rails from here to the next landing. */
final class LiftRenderer implements BlockEntityRenderer<LiftBlockEntity> {
    private static final Leaves COVER = Leaves.of("landing");
    private static final String[] RIGHT = {"move_r0", "move_r1", "move_r2"}, LEFT = {"move_l0", "move_l1", "move_l2"};
    /** Blocks of rail that share a place to ask for light. */
    private static final int PIECE = 4;

    private static MultiBufferSource over(ClientLevel level, double x, double y, double z, MultiBufferSource buffers) { return RoomLight.in(level, new Vec3(x, y, z), 1, buffers); }

    @Override
    public void render(LiftBlockEntity at, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Stand s = at.stand();
        if (s == null || !(at.getLevel() instanceof ClientLevel level)) return;
        LiveModule live = LiveModule.of(s.kind());
        Matrix4f place = GearWallView.wall(s, false);
        BlockPos home = at.getBlockPos();
        pose.pushPose();
        pose.translate(s.mx() - home.getX(), s.y() - home.getY(), s.mz() - home.getZ());
        int game = LevelRenderer.getLightColor(level, BlockPos.containing(s.mx(), s.y() + 1.5, s.mz()));
        VertexConsumer vc = live.begin(over(level, s.mx(), s.y() + 1, s.mz(), buffers));
        float open = at.at(level.getGameTime(), partial);
        for (int p = 0; p < COVER.plates(); p++) {
            float d = COVER.gone(open, p);
            live.draw(RIGHT[p], pose.last(), place, d, 0, 0, vc, game);
            live.draw(LEFT[p], pose.last(), place, -d, 0, 0, vc, game);
        }
        if (at.here()) live.draw("move_p", pose.last(), place, 0, 0, 0, vc, game);
        int rails = at.rails();
        for (int i = 0; i < rails; i += PIECE) {
            double y = s.y() + 1 + i;
            vc = live.begin(over(level, s.mx(), y, s.mz(), buffers));
            for (int k = i; k < Math.min(rails, i + PIECE); k++)
                live.draw("move_t", pose.last(), place, 0, 1 + k, 0, vc, LevelRenderer.getLightColor(level, BlockPos.containing(s.mx(), s.y() + 1 + k, s.mz())));
        }
        pose.popPose();
    }

    @Override
    public int getViewDistance() { return 96; }

    @Override
    public AABB getRenderBoundingBox(LiftBlockEntity at) {
        Stand s = at.stand();
        return s == null ? new AABB(at.getBlockPos()) : new AABB(s.mx() - 3, s.y() - .2, s.mz() - 3, s.mx() + 3, s.y() + 1.2 + at.rails(), s.mz() + 3);
    }

    /** The deck while it goes. */
    private static final class Deck extends EntityRenderer<LiftEntity> {
        private static final ResourceLocation SKIN = ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "textures/block/bastion/landing.png");

        Deck(EntityRendererProvider.Context context) { super(context); }

        @Override
        public void render(LiftEntity e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            if (e.rests() || !(e.level() instanceof ClientLevel level)) return;
            Vec3 at = e.getPosition(partial);
            if (e.wide() > 0) { floor(e, level, at, pose, buffers, light); return; }
            LiveModule live = LiveModule.of(Kit.of("landing"));
            pose.pushPose();
            pose.translate(0, -1, 0);
            live.draw("move_p", pose.last(), new Matrix4f().rotateY(e.across() ? (float) Math.PI / 2 : 0), 0, 0, 0, live.begin(over(level, at.x, at.y, at.z, buffers)), light);
            pose.popPose();
        }

        /** 0.1.11.488: the floor that was cut out of its opening ({@link Plate}). */
        private void floor(LiftEntity e, ClientLevel level, Vec3 at, PoseStack pose, MultiBufferSource buffers, int light) {
            Floor f = FLOORS.get(e);
            int w = e.wide(), d = e.deep();
            if (f == null) {
                int x = Mth.floor(at.x - w / 2. + .01), y = Mth.floor(at.y + .01) - 1, z = Mth.floor(at.z - d / 2. + .01), bx = DriveRenderer.fold(x), by = DriveRenderer.fold(y), bz = DriveRenderer.fold(z);
                Field here = DriveRenderer.field(level, bx, by, bz);      // as it was part of the floor it leaves
                Opening o = new Opening(x - bx, y - by, z - bz, 1, 0, w, d, 1, 3);
                FLOORS.put(e, f = new Floor(Plate.of((a, b, c) -> { int q = here.at(a, b, c); return o.holds(a, b, c) && !Cell.leaf(q) ? Cell.DECK : q; }, o).stream().map(q -> q.from(o.x(), o.y(), o.z())).toList(), new int[2][], new double[2]));
            }
            // 0.1.11.492: near a landing it has the light that it has there as a part of the floor
            Lift way = e.way();
            int end = Math.abs(at.y - way.from()) < Math.abs(at.y - way.to()) ? 0 : 1;
            double y = end == 0 ? way.from() : way.to();
            float in = 1 - (float) Math.min(1, Math.abs(at.y - y) / NEAR);
            if (in > 0 && (f.light[end] == null || f.at[end] != y)) {      // it may have turned round on its way
                f.at[end] = y;
                f.light[end] = WallLight.of(level, f.faces, Cell.UP, new BlockPos(Mth.floor(at.x - w / 2. + .01), Mth.floor(y + .01) - 1, Mth.floor(at.z - d / 2. + .01)), null, Cell.UP);
            }
            CubePen.draw(f.faces, f.light[end], in, pose.last(), new Matrix4f().translation(-w / 2F, -1, -d / 2F), CubePen.begin(over(level, at.x, at.y, at.z, buffers)), light);
        }

        private static final double NEAR = 1.5;
        /** light: where it comes from, and where it goes; at: how high that was. */
        private record Floor(List<Face> faces, int[][] light, double[] at) { }
        private static final Map<LiftEntity, Floor> FLOORS = ClientState.perReload(ClientState.perLevel(new WeakHashMap<>()));

        @Override
        protected int getBlockLightLevel(LiftEntity e, BlockPos pos) { return super.getBlockLightLevel(e, BlockPos.containing(e.getX(), e.getY() + .5, e.getZ())); }

        @Override
        public ResourceLocation getTextureLocation(LiftEntity e) { return SKIN; }
    }

    @EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    static final class Setup {
        private Setup() { }

        @SubscribeEvent
        static void renderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerBlockEntityRenderer(BastionRegistry.LANDING_ENTITY.get(), c -> new LiftRenderer());
            event.registerEntityRenderer(BastionRegistry.LIFT.get(), Deck::new);
        }
    }
}
