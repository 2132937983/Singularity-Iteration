// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.render;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.block.producer.mio_icif_block_miner_elc;
import com.miophas.singularity_iteration.common.machine.mining.MinerBlockEntity;
import com.miophas.singularity_iteration.common.machine.MinerRig;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Matrix4f;
import java.util.HashMap;
import java.util.WeakHashMap;

/**
 * 0.1.11.254 (miner overhaul K4): the derrick and the moving parts of the miner (batch MN1, models by Gemini), on top of its
 * range border. The body is the block's own model; {@link MinerRig} has the motion. Sparks at the chuck, the beam of a
 * laser, ores on their way from the well into the body, and the bit at the lowest pipe are drawn here too.
 */
public class MinerRigRenderer extends mio_icif_MinerRangeRenderer<MinerBlockEntity> {
    /** Blocks within which the derrick, the small effects and the bit are drawn. */
    private static final int RIG_DISTANCE = 96, EFFECT_DISTANCE = 32, BIT_DISTANCE = 48;
    private static final float U = 1 / 16F;
    /** Where the ores go: the part of the inlet that the derrick leaves free (from the north west, for a machine facing north). */
    private static final float INLET_X = 13, INLET_Y = 12, INLET_Z = 3;

    private static final String[] PARTS = {"mast_lower", "mast_upper", "mast_folded", "top_drive", "top_drive_diamond", "top_drive_iridium",
        "laser_head", "chuck", "pipe_joint", "flywheel", "bit", "bit_diamond", "bit_iridium"};
    private static final Map<String, ModelResourceLocation> MODELS = new HashMap<>();
    static {
        for (String part : PARTS)
            MODELS.put(part, ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "block/producer/miner/" + part)));
    }
    private static final String[] DRIVES = {"top_drive", "top_drive", "top_drive_diamond", "top_drive_iridium", "laser_head"};
    private static final String[] BITS = {null, "bit", "bit_diamond", "bit_iridium", null};

    /** The time of the last frame of each machine, and whether it has room. */
    private static final class Frame {
        double at = Double.NaN;
        long checked = -100;   // not Long.MIN_VALUE: the difference would overflow
        boolean free;
    }
    private final Map<MinerBlockEntity, Frame> frames = new WeakHashMap<>();

    public MinerRigRenderer(BlockEntityRendererProvider.Context context) { super(context); }

    @Override
    public void render(MinerBlockEntity miner, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        super.render(miner, partial, pose, buffers, light, overlay);
        Level level = miner.getLevel();
        BlockState state = miner.getBlockState();
        if (level == null || !(state.getBlock() instanceof mio_icif_block_miner_elc)) return;
        BlockPos pos = miner.getBlockPos();
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        MinerRig rig = miner.rig();
        double now = (level.getGameTime() + partial) / 20.0;
        Frame frame = frames.computeIfAbsent(miner, m -> new Frame());
        if (level.getGameTime() - frame.checked >= 5 || level.getGameTime() < frame.checked) {
            frame.checked = level.getGameTime();
            frame.free = room(level, pos.above()) && room(level, pos.above(2));
        }
        rig.step(Double.isNaN(frame.at) ? 0 : now - frame.at, frame.free);
        frame.at = now;

        drawBit(level, pos, rig, camera, pose, buffers);
        double distance = camera.distanceToSqr(pos.getX() + 0.5, pos.getY() + 1.5, pos.getZ() + 0.5);
        if (distance > RIG_DISTANCE * RIG_DISTANCE) return;
        pose.pushPose();
        turn(pose, state.getValue(mio_icif_block_miner_elc.FACING));
        VertexConsumer solid = buffers.getBuffer(Sheets.cutoutBlockSheet());
        int up = LevelRenderer.getLightColor(level, pos.above());
        spun(pose, Axis.ZP, rig.wheel(), 8, 7, 2, () -> draw("flywheel", pose, solid, light));
        float raised = rig.raised(), height = (MinerRig.TOP - MinerRig.BODY) * raised;
        // folded it is 4 high: below that the derrick would be lower than its folded self
        if (height <= 4) draw("mast_folded", pose, solid, light);
        else {
            pose.pushPose();
            pose.translate(0, MinerRig.BODY * U, 0);
            pose.scale(1, raised, 1);
            pose.translate(0, -MinerRig.BODY * U, 0);
            draw("mast_lower", pose, solid, up);
            at(pose, 0, 32, 0, () -> draw("mast_upper", pose, solid, up));
            pose.popPose();
            spun(pose, Axis.YP, rig.spin(), 8, 13.5F, 8, () -> draw("chuck", pose, solid, up));
            // while it goes up or down the drive stays below its top beam
            float drive = Math.min(rig.drive(), MinerRig.BODY + height - 10);
            if (drive >= 15) at(pose, 0, drive, 0, () -> draw(DRIVES[rig.view().drill()], pose, solid, up));
            if (raised >= 1) {
                pipes(rig, pose, solid, up);
                if (distance < EFFECT_DISTANCE * EFFECT_DISTANCE) effects(miner, rig, now, pose, buffers, up);
                else if (rig.beam()) beam(rig, now, pose, buffers);
            }
        }
        pose.popPose();
    }

    private static boolean room(Level level, BlockPos pos) { return !level.isOutsideBuildHeight(pos) && level.getBlockState(pos).isAir(); }

    /** Turns the parts of a machine, which are made for one that faces north. */
    static void turn(PoseStack pose, Direction facing) {
        float y = switch (facing) { case EAST -> 90; case SOUTH -> 180; case WEST -> 270; default -> 0; };
        if (y == 0) return;
        pose.translate(0.5F, 0, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(-y));
        pose.translate(-0.5F, 0, -0.5F);
    }

    private static void at(PoseStack pose, float x, float y, float z, Runnable draw) {
        pose.pushPose();
        pose.translate(x * U, y * U, z * U);
        draw.run();
        pose.popPose();
    }

    private static void spun(PoseStack pose, Axis axis, float degrees, float x, float y, float z, Runnable draw) {
        pose.pushPose();
        pose.translate(x * U, y * U, z * U);
        pose.mulPose(axis.rotationDegrees(degrees));
        pose.translate(-x * U, -y * U, -z * U);
        draw.run();
        pose.popPose();
    }

    /** The pipe at the drive, and what still shows of those below it. */
    private static void pipes(MinerRig rig, PoseStack pose, VertexConsumer solid, int light) {
        float incoming = rig.incoming();
        if (rig.hasPipe()) {
            if (incoming >= 1) at(pose, 0, rig.pipeBottom(), 0, () -> spun(pose, Axis.YP, rig.spin(), 8, 8, 8, () -> draw("pipe_joint", pose, solid, light)));
            else {
                float tall = MinerRig.pipeUp(incoming);
                if (tall > 0.02F) {
                    pose.pushPose();
                    pose.translate(0, rig.pipeBottom() * U, MinerRig.pipeOut(incoming) * U);
                    pose.scale(1, tall, 1);
                    draw("pipe_joint", pose, solid, light);
                    pose.popPose();
                }
            }
        }
        for (float top = rig.stubTop(); top > MinerRig.BODY; top -= MinerRig.PIPE) {
            // not below the machine, where the real pipe begins: only its top shows anyway
            float tall = Math.min(1, top / MinerRig.PIPE), bottom = top - MinerRig.PIPE * tall;
            pose.pushPose();
            pose.translate(0, bottom * U, 0);
            pose.scale(1, tall, 1);
            spun(pose, Axis.YP, rig.spin(), 8, 8, 8, () -> draw("pipe_joint", pose, solid, light));
            pose.popPose();
        }
    }

    /** The bit under the lowest pipe, turning with the machine; a laser has a glow there instead. */
    private static void drawBit(Level level, BlockPos pos, MinerRig rig, Vec3 camera, PoseStack pose, MultiBufferSource buffers) {
        MinerRig.View view = rig.view();
        if (!view.pipes() || view.drill() == MinerRig.NONE) return;
        BlockPos tip = new BlockPos(pos.getX(), view.tip(), pos.getZ());
        if (camera.distanceToSqr(Vec3.atCenterOf(tip)) > BIT_DISTANCE * BIT_DISTANCE || !level.isLoaded(tip)
            || !level.getBlockState(tip).is(mio_icif_blocks.BLOCK_MINING_TIP.get())) return;
        pose.pushPose();
        pose.translate(0, tip.getY() - pos.getY(), 0);
        String bit = BITS[view.drill()];
        if (bit != null) {
            VertexConsumer solid = buffers.getBuffer(Sheets.cutoutBlockSheet());
            int light = LevelRenderer.getLightColor(level, tip);
            spun(pose, Axis.YP, rig.spin(), 8, 6, 8, () -> draw(bit, pose, solid, light));
        } else {
            VertexConsumer glow = SiFxBuffers.glow(buffers);
            Matrix4f m = pose.last().pose();
            float a = rig.beam() ? 0.8F : 0.15F;
            box(glow, m, 6.5F, 0, 6.5F, 9.5F, 12, 9.5F, 1F, 0.32F, 0.2F, 0.25F * a);
            box(glow, m, 7.4F, 0, 7.4F, 8.6F, 12, 8.6F, 1F, 0.75F, 0.6F, a);
        }
        pose.popPose();
    }

    private static void effects(MinerBlockEntity miner, MinerRig rig, double now, PoseStack pose, MultiBufferSource buffers, int light) {
        if (rig.beam()) beam(rig, now, pose, buffers);
        boolean fast = Minecraft.getInstance().options.graphicsMode().get() == GraphicsStatus.FAST;
        boolean hot = rig.beam() || rig.spinSpeed() > 60;
        if (hot && !rig.view().retracting()) {
            VertexConsumer glow = SiFxBuffers.glow(buffers);
            Matrix4f m = pose.last().pose();
            int count = fast ? 7 : 16;
            for (int i = 0; i < count; i++) {
                double life = 0.35 + 0.2 * hash(i, 1), turn = now / life + hash(i, 2) + i * 0.618;
                long n = (long) Math.floor(turn);
                float t = (float) (turn - n), time = (float) (t * life);
                double angle = 2 * Math.PI * hash(i, n + 3);
                float v = 11 + 14 * (float) hash(i, n + 5), rise = 14 + 14 * (float) hash(i, n + 7);
                float r = 3.4F + v * time, y = 14.2F + rise * time - 55 * time * time, h = 0.32F * (1 - t * 0.6F);
                if (y < 12.2F) continue;
                float x = 8 + r * (float) Math.cos(angle), z = 8 + r * (float) Math.sin(angle);
                box(glow, m, x - h, y - h, z - h, x + h, y + h, z + h, 1F, 0.75F - 0.4F * t, 0.3F - 0.25F * t, 1 - t * t);
            }
        }
        for (int i = 0; i < rig.flightCount(); i++) {
            float t = rig.flight(i);
            if (Float.isNaN(t)) continue;
            BlockState ore = Block.stateById(rig.flightOre(i));
            if (ore.isAir()) continue;
            // out of the well beside the chuck, over the lowest beam, where it shows, down into the inlet
            float size = 2.4F * Math.min(1, Math.min(t / 0.15F, (1 - t) / 0.12F));
            float x = 10.5F + (INLET_X - 10.5F) * t, z = 5 + (INLET_Z - 5) * t, y = 12.5F + (INLET_Y - 12.5F) * t + 4 * 8 * t * (1 - t);
            pose.pushPose();
            pose.translate(x * U, y * U, z * U);
            pose.mulPose(Axis.YP.rotationDegrees(360 * t + 90 * i));
            pose.scale(size * U, size * U, size * U);
            pose.translate(-0.5F, -0.5F, -0.5F);
            Minecraft.getInstance().getBlockRenderer().renderSingleBlock(ore, pose, buffers, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
            pose.popPose();
        }
    }

    private static void beam(MinerRig rig, double now, PoseStack pose, MultiBufferSource buffers) {
        VertexConsumer glow = SiFxBuffers.glow(buffers);
        Matrix4f m = pose.last().pose();
        float pulse = 0.85F + 0.15F * (float) Math.sin(now * 31), top = rig.drive();
        box(glow, m, 7, 12, 7, 9, top, 9, 1F, 0.28F, 0.16F, 0.35F * pulse);
        box(glow, m, 7.6F, 12, 7.6F, 8.4F, top, 8.4F, 1F, 0.8F, 0.7F, 0.95F * pulse);
        box(glow, m, 5.6F, 15.05F, 5.6F, 10.4F, 15.2F, 10.4F, 1F, 0.35F, 0.2F, 0.4F * pulse);
    }

    private static double hash(long a, long b) {
        long h = (a * 0x9E3779B97F4A7C15L) ^ (b * 0xC2B2AE3D27D4EB4FL);
        h = (h ^ (h >>> 29)) * 0xBF58476D1CE4E5B9L;
        return ((h ^ (h >>> 32)) >>> 11) * 0x1.0p-53;
    }

    /** A box in 1/16 of a block, both windings left to the render type (it does not cull). */
    private static void box(VertexConsumer vc, Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1, float r, float g, float b, float a) {
        x0 *= U; y0 *= U; z0 *= U; x1 *= U; y1 *= U; z1 *= U;
        float[][] quads = {
            {x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0}, {x1, y0, z1, x1, y1, z1, x0, y1, z1, x0, y0, z1},
            {x0, y0, z1, x0, y1, z1, x0, y1, z0, x0, y0, z0}, {x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1},
            {x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0}, {x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1}};
        int ri = (int) (255 * r), gi = (int) (255 * g), bi = (int) (255 * b), ai = (int) (255 * Math.clamp(a, 0F, 1F));
        for (float[] q : quads) for (int i = 0; i < 12; i += 3) vc.addVertex(m, q[i], q[i + 1], q[i + 2]).setColor(ri, gi, bi, ai);
    }

    /** The quads of each part, collected once after a resource reload. */
    private static final Map<BakedModel, BakedQuad[]> QUADS = new IdentityHashMap<>();

    private static void draw(String part, PoseStack pose, VertexConsumer buffer, int light) { draw(MODELS.get(part), pose, buffer, 1F, 1F, 1F, light); }

    /** Also for the parts of the advanced miner. */
    public static void draw(ModelResourceLocation part, PoseStack pose, VertexConsumer buffer, float red, float green, float blue, int light) {
        BakedModel model = Minecraft.getInstance().getModelManager().getModel(part);
        BakedQuad[] quads = QUADS.computeIfAbsent(model, m -> {
            List<BakedQuad> all = new ArrayList<>();
            RandomSource random = RandomSource.create(42L);
            for (Direction side : Direction.values()) all.addAll(m.getQuads(null, side, random, ModelData.EMPTY, null));
            all.addAll(m.getQuads(null, null, random, ModelData.EMPTY, null));
            return all.toArray(BakedQuad[]::new);
        });
        PoseStack.Pose last = pose.last();
        for (BakedQuad quad : quads) buffer.putBulkData(last, quad, red, green, blue, 1F, light, OverlayTexture.NO_OVERLAY);
    }

    /** From the bit to the top of the derrick, with the border of the range. */
    @Override
    public AABB getRenderBoundingBox(MinerBlockEntity miner) {
        BlockPos pos = miner.getBlockPos();
        MinerRig.View view = miner.rig().view();
        int bottom = view.pipes() ? Math.min(view.tip(), pos.getY()) : pos.getY();
        return super.getRenderBoundingBox(miner).minmax(new AABB(pos.getX(), bottom, pos.getZ(), pos.getX() + 1, pos.getY() + 3, pos.getZ() + 1));
    }

    @EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
    public static final class Registration {
        private Registration() {}

        @SubscribeEvent
        static void onBake(ModelEvent.BakingCompleted event) { QUADS.clear(); }

        @SubscribeEvent
        static void registerModels(ModelEvent.RegisterAdditional event) { MODELS.values().forEach(event::register); }
    }
}
