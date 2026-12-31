// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.suit.Desk;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.joml.Vector3f;

/**
 * 0.1.11.446: text that has less room than it needs. It ends with an ellipsis, and the mouse over it shows all of it. This is
 * the same in each screen: a screen draws such text with {@link #draw}, or calls {@link #note} when it cuts the text itself.
 * A tooltip of the screen goes first.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class CutText {
    private CutText() {}

    private record Cut(float x, float y, float right, float bottom, FormattedText full) {}

    /** The cut texts of the frame that is drawn now. */
    private static final List<Cut> CUTS = ClientState.perSession(new ArrayList<>());
    private static final int TOOLTIP_WIDTH = 220;
    private static boolean tooltip;

    /** Draws {@code text} in at most {@code width} pixels of the window. Returns the width that it took. */
    public static int draw(GuiGraphics g, Font font, String text, float x, float y, float width, float scale, int colour) {
        String shown = fit(font, text, width / scale);
        if (scale == 1) g.drawString(font, shown, x, y, colour, false);
        else SmallText.draw(g, font, shown, x, y, scale, colour);
        float drawn = font.width(shown) * scale;
        if (!shown.equals(text)) note(g, x, y, drawn, 8 * scale, FormattedText.of(text));
        return (int) Math.ceil(drawn);
    }

    public static int draw(GuiGraphics g, Font font, Component text, float x, float y, float width, int colour) {
        if (font.width(text) > width) {
            Component shown = Component.literal(fit(font, text.getString(), width)).withStyle(text.getStyle());
            note(g, x, y, font.width(shown), 8, text);
            text = shown;
        }
        g.drawString(font, text.getVisualOrderText(), x, y, colour, false);
        return font.width(text);
    }

    /** {@code text}, or its start with an ellipsis when it is wider than {@code width} at the full size. */
    public static String fit(Font font, String text, float width) {
        if (font.width(text) <= width) return text;
        int room = (int) width - font.width("…");
        return room <= 0 ? "" : font.plainSubstrByWidth(text, room).stripTrailing() + "…";
    }

    /** Remembers that the text in this rectangle (in the coordinates of the caller) is a part of {@code full}. */
    public static void note(GuiGraphics g, float x, float y, float width, float height, FormattedText full) {
        var pose = g.pose().last().pose();
        Vector3f a = pose.transformPosition(x, y, 0, new Vector3f()), b = pose.transformPosition(x + Math.max(6, width), y + height, 0, new Vector3f());
        CUTS.add(new Cut(a.x, a.y - 1, b.x, b.y + 1, full));
    }

    @SubscribeEvent
    static void before(ScreenEvent.Render.Pre event) {
        CUTS.clear();
        tooltip = false;
    }

    @SubscribeEvent
    static void shown(RenderTooltipEvent.Pre event) { tooltip = true; }

    @SubscribeEvent
    static void after(ScreenEvent.Render.Post event) {
        if (tooltip) return;
        int mx = event.getMouseX(), my = event.getMouseY();
        for (int i = CUTS.size() - 1; i >= 0; i--) {
            Cut c = CUTS.get(i);
            if (mx < c.x || mx >= c.right || my < c.y || my >= c.bottom) continue;
            Font font = Desk.font();
            event.getGuiGraphics().renderTooltip(font, font.split(c.full, TOOLTIP_WIDTH), mx, my);
            return;
        }
    }
}
