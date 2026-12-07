package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.render.NativeModelDraw;
import com.miophas.singularity_iteration.common.client.render.RenderGeometry;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterPictureInPictureRenderersEvent;
import org.joml.Vector2f;
import org.jspecify.annotations.Nullable;

@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class MeshPictureInPicture extends PictureInPictureRenderer<MeshPictureInPicture.State> {
    private MeshPictureInPicture(MultiBufferSource.BufferSource buffers) {
        super(buffers);
    }

    public static void submit(GuiGraphicsExtractor graphics, RenderGeometry geometry, int x, int y, int w, int h, float scale) {
        Vector2f from = graphics.pose().transformPosition(x, y, new Vector2f());
        Vector2f to = graphics.pose().transformPosition(x + w, y + h, new Vector2f());
        int left = (int) Math.floor(from.x), top = (int) Math.floor(from.y);
        int right = (int) Math.ceil(to.x), bottom = (int) Math.ceil(to.y);
        if (left >= right || top >= bottom || scale <= 0) return;
        ScreenRectangle scissor = graphics.peekScissorStack();
        ScreenRectangle bounds = PictureInPictureRenderState.getBounds(left, top, right, bottom, scissor);
        if (bounds == null) return;
        graphics.submitPictureInPictureRenderState(new State(left, top, right, bottom, scale, scissor, bounds, geometry));
    }

    @SubscribeEvent
    static void register(RegisterPictureInPictureRenderersEvent event) {
        event.register(State.class, MeshPictureInPicture::new);
    }

    @Override
    public Class<State> getRenderStateClass() {
        return State.class;
    }

    @Override
    protected void renderToTexture(State state, PoseStack pose) {
        Minecraft.getInstance().gameRenderer.getLighting().setupFor(Lighting.Entry.ENTITY_IN_UI);
        NativeModelDraw.draw(pose, bufferSource, state.geometry()::submit);
    }

    @Override
    protected float getTranslateY(int height, int guiScale) {
        return height / 2F;
    }

    @Override
    protected String getTextureLabel() {
        return "siteration:mesh_preview";
    }

    public record State(int x0, int y0, int x1, int y1, float scale, @Nullable ScreenRectangle scissorArea,
            ScreenRectangle bounds, RenderGeometry geometry) implements PictureInPictureRenderState {}
}
