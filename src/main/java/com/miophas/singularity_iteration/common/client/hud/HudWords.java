// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.hud;

import com.miophas.singularity_iteration.common.client.screen.SmallText;
import com.miophas.singularity_iteration.common.client.field.VisorCanvas;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

/**
 * The words of the visor (0.1.11.444), in the font of the game that has 16 rows for every script, at whole pixels and whole steps:
 * small Chinese, Japanese and Russian words stay readable, which half-size words of the usual font are not.
 */
public final class HudWords {
    private HudWords() {}

    private static final Style STYLE = Style.EMPTY.withFont(ResourceLocation.withDefaultNamespace("uniform"));
    private static final int MOST = 512;

    private record Line(FormattedCharSequence text, float width) { }
    private static final Map<Object, Line> LINES = ClientState.perReload(new HashMap<>());

    private static Line line(Object text) {
        Line line = LINES.get(text);
        if (line != null) return line;
        if (LINES.size() >= MOST) LINES.clear();   // numbers in words make new lines all the time
        Component words = text instanceof Component c ? Component.empty().withStyle(STYLE).append(c) : Component.literal(String.valueOf(text)).withStyle(STYLE);
        FormattedCharSequence out = words.getVisualOrderText();
        line = new Line(out, Minecraft.getInstance().font.width(out) * 2F);
        LINES.put(text, line);
        return line;
    }

    /** {@link HudInk.Measure}: the width in rows of the font, two of which are one pixel of it in the game. */
    public static float width(Object text) { return line(text).width; }

    /** The words of a picture; those the front has not reached stay out. The caller flushes. */
    static void draw(GuiGraphics g, HudInk ink, VisorCanvas.Look look) {
        for (HudInk.Word w : ink.words) {
            if (look.shows(w.x(), w.y())) put(g, w.text(), w.x(), w.y(), w.step(), ink.view.guiScale(), w.rgb(), w.alpha());
        }
    }

    private static void put(GuiGraphics g, Object text, float x, float y, float step, float guiScale, int rgb, float alpha) {
        int a = Math.min(255, Math.round(alpha * 255));
        if (a < 4) return;   // the font takes less for "opaque"
        float scale = 2 * step / guiScale;
        g.pose().pushPose();
        g.pose().translate(x / guiScale, y / guiScale, 0);
        g.pose().scale(scale, scale, 1);
        SmallText.draw(Minecraft.getInstance().font, line(text).text, scale, a << 24 | rgb & 0xFFFFFF, false, g.pose().last().pose(), g.bufferSource());
        g.pose().popPose();
    }
}
