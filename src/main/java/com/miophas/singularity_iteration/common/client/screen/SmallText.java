// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

/**
 * 0.1.11.446: text below its full size. The game takes the nearest dot of a letter for each pixel. A Chinese or Japanese
 * letter has 16 x 16 dots, thus at GUI scale 2 and three quarters of the size whole strokes went away and the word could not
 * be read. Here the dots of such a letter mix when it has fewer pixels than dots. Latin letters and figures have 8 x 8 dots,
 * become larger also in small text, and stay sharp. All text that a screen scales down goes through this class.
 */
@OnlyIn(Dist.CLIENT)
public final class SmallText {
    private SmallText() {}

    private static final Map<RenderType, RenderType> SMOOTH = ClientState.perReload(new HashMap<>());

    private static RenderType smooth(RenderType type) {
        return SMOOTH.computeIfAbsent(type, own -> new RenderType("mio_icif_small_text", own.format(), own.mode(), own.bufferSize(), false, false, () -> {
            own.setupRenderState();   // sets the nearest dot again for the text that comes later
            RenderSystem.bindTexture(RenderSystem.getShaderTexture(0));   // the page of the letters; the light map was bound after it
            RenderSystem.texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            RenderSystem.texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        }, own::clearRenderState) {});
    }

    /** Whether the letter has 16 x 16 dots: Chinese, Japanese, Korean and the wide signs. */
    private static boolean dense(int letter) { return letter >= 0x2E80 && letter < 0xE000 || letter >= 0xF900 && letter < 0xFFF0 || letter >= 0x20000; }

    public static void draw(GuiGraphics g, Font font, String text, float x, float y, float scale, int color) {
        draw(g, font, FormattedCharSequence.forward(text, Style.EMPTY), x, y, scale, color, false);
    }

    public static void draw(GuiGraphics g, Font font, FormattedCharSequence text, float x, float y, float scale, int color, boolean shadow) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        draw(font, text, scale, color, shadow, g.pose().last().pose(), g.bufferSource());
        g.flush();
        g.pose().popPose();
    }

    /** For a caller with its own {@code matrix}, which has the {@code scale} in it. The caller flushes. */
    public static void draw(Font font, FormattedCharSequence text, float scale, int color, boolean shadow, Matrix4f matrix, MultiBufferSource buffers) {
        if (scale * Minecraft.getInstance().getWindow().getGuiScale() >= 1.99) {   // a pixel or more for each dot
            font.drawInBatch(text, 0, 0, color, shadow, matrix, buffers, Font.DisplayMode.NORMAL, 0, 0xF000F0);
            return;
        }
        MultiBufferSource soft = type -> buffers.getBuffer(smooth(type));
        float[] at = {0};
        run(text, (part, dense) -> {
            // a stroke one dot wide covers a part of a pixel only and gets pale: the second layer gives it back its weight
            for (int layer = dense ? 0 : 1; layer < 2; layer++)
                font.drawInBatch(part, at[0], 0, color, shadow, matrix, dense ? soft : buffers, Font.DisplayMode.NORMAL, 0, 0xF000F0);
            at[0] += font.width(part);
        });
    }

    private interface Part { void take(FormattedCharSequence letters, boolean dense); }

    /** Gives {@code text} in parts of one kind of letter. */
    private static void run(FormattedCharSequence text, Part out) {
        int[] kinds = {0};
        text.accept((i, style, letter) -> { kinds[0] |= dense(letter) ? 2 : 1; return kinds[0] != 3; });
        if (kinds[0] != 3) {
            if (kinds[0] != 0) out.take(text, kinds[0] == 2);
            return;
        }
        var part = new ArrayList<FormattedCharSequence>();
        boolean[] now = {false};
        text.accept((i, style, letter) -> {
            boolean dense = dense(letter);
            if (dense != now[0] && !part.isEmpty()) {
                out.take(FormattedCharSequence.composite(List.copyOf(part)), now[0]);
                part.clear();
            }
            now[0] = dense;
            part.add(FormattedCharSequence.codepoint(letter, style));
            return true;
        });
        out.take(FormattedCharSequence.composite(List.copyOf(part)), now[0]);
    }
}
