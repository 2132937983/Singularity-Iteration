// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.bastion;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.bastion.block.BastionRegistry;
import com.miophas.singularity_iteration.common.bastion.block.GateBlock;
import com.miophas.singularity_iteration.common.bastion.block.GateBlockEntity;
import com.miophas.singularity_iteration.common.bastion.build.Stand;
import com.miophas.singularity_iteration.common.bastion.view.Ink;
import com.miophas.singularity_iteration.common.bastion.view.Leaves;
import com.miophas.singularity_iteration.common.client.render.IrisCompat;
import com.miophas.singularity_iteration.common.client.render.WorldFxEvent;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** 0.1.11.470 (BASTION): the leaves of a {@link GateBlock}, in the light of the side from which one looks at them; and what it says of itself to who looks at it. */
final class GateRenderer implements BlockEntityRenderer<GateBlockEntity> {
    private static final String[] RIGHT = {"move_r0", "move_r1", "move_r2"}, LEFT = {"move_l0", "move_l1", "move_l2"};

    @Override
    public void render(GateBlockEntity gate, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Stand s = gate.stand();
        Leaves l = s == null ? null : Leaves.of(s.kind().name());
        if (l == null || !(gate.getLevel() instanceof ClientLevel level)) return;
        float at = gate.at(l, level.getGameTime(), partial);
        double yaw = Math.toRadians(s.kind().yaw(s.turn())), nx = Math.sin(yaw), nz = Math.cos(yaw);
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        Vec3 from;      // the foot of a column of air on that side
        float high = s.kind().h();
        if (l.roof()) {
            from = new Vec3(s.mx(), eye.y > s.y() + .5 ? s.y() + 1.1 : s.y() - 2.2, s.mz());
            high = 2;
        } else {
            double side = (eye.x - s.mx()) * nx + (eye.z - s.mz()) * nz < 0 ? -.8 : .8;
            from = new Vec3(s.mx() + nx * side, s.y(), s.mz() + nz * side);
        }
        int game = LevelRenderer.getLightColor(level, BlockPos.containing(from.x, from.y + high / 2, from.z));
        LiveModule live = LiveModule.of(s.kind());
        VertexConsumer vc = live.begin(RoomLight.in(level, from, high, 1, buffers));
        Matrix4f place = GearWallView.wall(s, true);
        BlockPos home = gate.getBlockPos();
        pose.pushPose();
        pose.translate(s.mx() - home.getX(), s.y() - home.getY(), s.mz() - home.getZ());
        for (int p = 0; p < l.plates(); p++) {
            float d = l.gone(at, p), x = l.roof() ? 0 : d, z = l.roof() ? d : 0;
            live.draw(RIGHT[p], pose.last(), place, x, 0, z, vc, game);
            live.draw(LEFT[p], pose.last(), place, -x, 0, -z, vc, game);
        }
        if (l.pin() > 0) live.draw("move_k", pose.last(), place, 0, l.drawn(at), 0, vc, game);
        pose.popPose();
    }

    /** A hall without its gate looks open from afar: they go as far as the blocks around them. */
    @Override
    public int getViewDistance() { return Math.max(64, Minecraft.getInstance().options.getEffectiveRenderDistance() * 16); }

    @Override
    public AABB getRenderBoundingBox(GateBlockEntity gate) {
        Stand s = gate.stand();
        if (s == null) return new AABB(gate.getBlockPos());
        double half = Math.max(s.kind().w(), s.kind().d()) / 2. + .6;
        return new AABB(s.mx() - half, s.y() - .2, s.mz() - half, s.mx() + half, s.y() + s.kind().h() + .2, s.mz() + half);
    }

    @EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    static final class Setup {
        private Setup() { }

        @SubscribeEvent
        static void renderers(EntityRenderersEvent.RegisterRenderers event) { event.registerBlockEntityRenderer(BastionRegistry.GATE_ENTITY.get(), c -> new GateRenderer()); }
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
            BlockHitResult hit = mc.hitResult instanceof BlockHitResult h ? h : null;
            GateBlockEntity gate = hit == null ? null : GateBlock.of(mc.level, hit.getBlockPos());
            Stand s = gate == null ? null : gate.stand();
            if (s == null) { looked = Long.MIN_VALUE; return; }
            long now = Util.getMillis(), key = gate.getBlockPos().asLong();
            if (key != looked) { looked = key; since = now; }
            float k = Math.min(1, (now - since) / CLOSE_MS);
            Camera camera = event.getCamera();
            Vec3 eye = camera.getPosition();
            Ink ink = new Ink(Math.floor(eye.x), Math.floor(eye.y), Math.floor(eye.z));
            boolean roof = s.kind().d() > 1;
            List<Component> rows = new ArrayList<>();
            rows.add(Component.translatable("lattice.mio_icif.gate." + (gate.powered() ? "powered" : gate.held() ? "held" : !roof ? "self" : gate.opens() ? "powered" : "shut")));
            if (gate.closed()) rows.add(Component.translatable("lattice.mio_icif.gate.closed"));
            Vec3 at = hit.getLocation().add(eye.subtract(hit.getLocation()).normalize().scale(.3));
            List<LatticePainter.Tag> tags = new ArrayList<>();
            tags.add(new LatticePainter.Tag(new Vector3f((float) (at.x - ink.ox), (float) (at.y - ink.oy), (float) (at.z - ink.oz)), gate.getBlockState().getBlock().getName(),
                Component.translatable("lattice.mio_icif.gate." + (roof ? gate.held() ? "close" : "open" : gate.held() ? "let" : "hold")), rows, k, 1, false));
            LatticePainter.paint(ink, tags, event.getPoseStack(), mc.renderBuffers().bufferSource(), camera);
        }
    }
}
