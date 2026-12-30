package com.miophas.singularity_iteration.uipreview;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexSorting;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.neoforge.client.ClientHooks;
import org.joml.Matrix4f;

/** One frame of a screen, drawn the way {@code GameRenderer.render} draws it. */
final class Shot {
    private Shot() {}

    /** Draws the screen with the mouse at x, y (units of the interface) and returns the text that was drawn. */
    static List<RecordingFont.Line> draw(Stage stage, Screen screen, int x, int y) {
        RenderTarget target = stage.target();
        RenderSystem.disableScissor();   // a picture that failed may have left it on
        target.setClearColor(0.42F, 0.5F, 0.42F, 1);   // a plain ground behind the window
        target.clear(Minecraft.ON_OSX);
        target.bindWrite(true);
        RenderSystem.enableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        float far = ClientHooks.getGuiFarPlane();
        RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0, (float) (stage.window.getWidth() / stage.window.getGuiScale()),
            (float) (stage.window.getHeight() / stage.window.getGuiScale()), 0, 1000, far), VertexSorting.ORTHOGRAPHIC_Z);
        var view = RenderSystem.getModelViewStack();
        view.pushMatrix();
        view.translation(0, 0, 10000F - far);
        RenderSystem.applyModelViewMatrix();
        Lighting.setupFor3DItems();
        // a figure in a window asks how far the camera is
        var figures = stage.client.getEntityRenderDispatcher();
        if (figures.camera == null) figures.prepare(stage.level, new net.minecraft.client.Camera(), stage.player);
        stage.recorder.lines.clear();
        GuiGraphics graphics = new GuiGraphics(stage.client, stage.client.renderBuffers().bufferSource());
        try {
            screen.renderWithTooltip(graphics, x, y, 0);
            graphics.flush();
        } finally {
            view.popMatrix();
            RenderSystem.applyModelViewMatrix();
        }
        return List.copyOf(stage.recorder.lines);
    }

    static NativeImage picture(Stage stage) { return Screenshot.takeScreenshot(stage.target()); }
}
