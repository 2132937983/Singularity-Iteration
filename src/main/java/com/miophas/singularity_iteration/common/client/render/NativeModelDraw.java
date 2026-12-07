package com.miophas.singularity_iteration.common.client.render;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.LinkedHashMap;
import java.util.function.BiConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public final class NativeModelDraw {
    private static final BlockDisplayContext BLOCK_CONTEXT = BlockDisplayContext.create();
    private static Capture capture;

    private NativeModelDraw() {}

    public static void item(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers, Level level,
            int light, int overlay, int seed) {
        if (stack.isEmpty()) return;
        ItemStackRenderState state = new ItemStackRenderState();
        Minecraft.getInstance().getItemModelResolver().updateForTopItem(state, stack, context, level, null, seed);
        submit(pose, buffers, (transform, collector) -> state.submit(transform, collector, light, overlay, 0));
    }

    public static void block(BlockState block, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockModelRenderState state = new BlockModelRenderState();
        Minecraft.getInstance().getBlockModelResolver().update(state, block, BLOCK_CONTEXT);
        submit(pose, buffers, (transform, collector) -> state.submitMultiLayer(transform, collector, light, overlay, 0));
    }

    public static void entity(Entity entity, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        entity(entity, partial, pose, buffers, light, true);
    }

    public static void entity(Entity entity, float partial, PoseStack pose, MultiBufferSource buffers, int light,
            boolean applyRenderOffset) {
        entity(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(entity), entity, partial, pose, buffers, light,
            applyRenderOffset);
    }

    private static <E extends Entity, S extends EntityRenderState> void entity(EntityRenderer<? super E, S> renderer,
            E entity, float partial, PoseStack pose, MultiBufferSource buffers, int light, boolean applyRenderOffset) {
        S state = renderer.createRenderState(entity, partial);
        state.lightCoords = light;
        state.outlineColor = 0;
        state.nameTag = null;
        var camera = Minecraft.getInstance().gameRenderer.getGameRenderState().levelRenderState.cameraRenderState;
        pose.pushPose();
        try {
            if (applyRenderOffset) {
                var offset = renderer.getRenderOffset(state);
                pose.translate(offset.x, offset.y, offset.z);
            }
            draw(pose, buffers, (transform, collector) -> renderer.submit(state, transform, collector, camera));
        } finally {
            pose.popPose();
        }
    }

    private static void submit(PoseStack pose, MultiBufferSource buffers, BiConsumer<PoseStack, SubmitNodeCollector> submit) {
        if (buffers instanceof RenderGeometry geometry) {
            geometry.defer(pose, submit);
        } else {
            draw(pose, buffers, submit);
        }
    }

    public static void draw(PoseStack pose, MultiBufferSource buffers, BiConsumer<PoseStack, SubmitNodeCollector> submit) {
        if (capture == null) capture = new Capture();
        if (capture.buffers.target == null) {
            capture.draw(pose, buffers, submit);
        } else {
            try (Capture nested = new Capture()) {
                nested.draw(pose, buffers, submit);
            }
        }
    }

    private static final class Capture implements AutoCloseable {
        private final ByteBufferBuilder unusedBacking = new ByteBufferBuilder(0);
        private final ForwardingBuffers buffers = new ForwardingBuffers(unusedBacking);
        private final SubmitNodeStorage storage = new SubmitNodeStorage();
        private final FeatureRenderDispatcher dispatcher;

        Capture() {
            Minecraft mc = Minecraft.getInstance();
            var sources = mc.renderBuffers();
            dispatcher = new FeatureRenderDispatcher(storage, mc.getModelManager(), buffers,
                mc.getAtlasManager(), sources.outlineBufferSource(), sources.crumblingBufferSource(), mc.font,
                mc.gameRenderer.getGameRenderState());
        }

        void draw(PoseStack pose, MultiBufferSource target, BiConsumer<PoseStack, SubmitNodeCollector> submit) {
            buffers.target = target;
            try {
                submit.accept(pose, storage);
                dispatcher.renderSolidFeatures();
                dispatcher.renderTranslucentFeatures();
            } finally {
                storage.clear();
                buffers.target = null;
            }
        }

        @Override
        public void close() {
            dispatcher.close();
            unusedBacking.close();
        }
    }

    private static final class ForwardingBuffers extends MultiBufferSource.BufferSource {
        private MultiBufferSource target;

        ForwardingBuffers(ByteBufferBuilder unusedBacking) {
            super(unusedBacking, new LinkedHashMap<>());
        }

        @Override
        public VertexConsumer getBuffer(RenderType type) {
            return target.getBuffer(type);
        }
    }
}
