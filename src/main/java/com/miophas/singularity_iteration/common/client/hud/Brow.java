// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.hud;

import java.util.List;

/** The top of the view (0.1.11.444): at most two lines about what happens, and the clocks of what the wearer has started. */
public final class Brow {
    private Brow() {}

    public static final int NOTE = 0, WARN = 1, DANGER = 2;

    /** @param age seconds since it came up; @param left seconds until it goes */
    public record Line(int level, Object label, Object detail, float age, float left) { }

    /** Something that runs out. @param share 0..1 left; @param seconds left, negative: it runs as long as it is on; @param count beside the sign, 0: none */
    public record Clock(HudIcon icon, int order, int rgb, float share, float seconds, int count) { }

    /** Returns the y below everything. @param bottom nothing but the first line may go below; the clocks then stand beside the lines */
    public static float draw(HudInk ink, float cx, float y, float bottom, List<Line> lines, List<Clock> clocks, int order, boolean calm) {
        float top = y, widest = 0;
        for (Line l : lines) {
            float in = Math.min(1, l.age / 0.18F), a = Math.min(1, in * 1.3F) * Math.min(1, Math.max(0, l.left) / 0.25F);
            if (a <= 0) continue;
            in = 1 - (1 - in) * (1 - in);
            float size = 6, tall = ink.height(size), label = ink.width(l.label, size), detail = l.detail == null ? 0 : ink.width(l.detail, size), w = 17 + label + (detail > 0 ? 7 + detail : 0) + 6, h = tall + 4;
            if (widest > 0 && y + h > bottom) break;
            widest = Math.max(widest, w);
            int rgb = l.level == DANGER ? HudInk.RED : l.level == WARN ? HudInk.AMBER : HudInk.REST;
            float beat = l.level == DANGER && !calm ? 0.72F + 0.28F * (float) Math.sin(ink.time * 15) : 1, x = cx - w / 2;
            ink.push();
            ink.fade(a);
            ink.plate(cx - w / 2 * in, y, w * in, h, order, rgb, 1, l.level == DANGER ? 0.74F : 0.58F);
            if (in > 0.7F) {
                sign(ink, l.level, x + 8, y + h / 2, rgb, beat);
                ink.plain(l.label, x + 17, y + 2, size, 0, rgb, 0.7F + 0.3F * beat);
                if (detail > 0) ink.plain(l.detail, x + 17 + label + 7, y + 2, size, 0, HudInk.REST, 0.95F);
            }
            ink.pop();
            y += h + 3;
        }
        if (clocks.isEmpty()) return y;
        boolean beside = widest > 0 && y + 32 > bottom;
        float step = 25, x = beside ? cx + widest / 2 + 16 : cx - (clocks.size() - 1) * step / 2;
        y = beside ? top - 1 : y + 3;
        for (Clock c : clocks) {
            ink.push();
            ink.move(x, y + 9);
            ink.zoom(0.8F);
            ink.soften(-5, -5, 10, 10, 0.4F);
            Horizon.frame(ink, c.order, 11, 0, 1, 0.8F, c.rgb, 0.28F);
            float beat = c.seconds >= 0 && c.seconds < 2 && !calm ? 0.6F + 0.4F * (float) Math.sin(ink.time * 14) : 1;
            Horizon.frame(ink, c.order, 11, 0, c.seconds < 0 ? 1 : c.share, 1.7F, c.rgb, beat);
            c.icon.draw(ink, 0, 0, 0.98F, c.rgb, 1);
            ink.pop();
            if (c.count > 0) ink.digits(Integer.toString(c.count), x + 9.5F, y - 1, 5.5F, 0, c.rgb, 0.95F);
            if (c.seconds >= 0) ink.digits(Horizon.number(c.seconds), x, y + 21, 6, 0.5F, c.seconds < 2 ? HudInk.AMBER : HudInk.REST, 0.95F);
            x += step;
        }
        return y + 30;
    }

    /** The level as a form: a point, a triangle, a full triangle. */
    static void sign(HudInk ink, int level, float x, float y, int rgb, float alpha) {
        if (level == NOTE) {
            ink.dot(x, y, 1.3F, rgb, alpha);
            return;
        }
        if (level == DANGER) ink.triangle(x, y - 4.2F, x + 4.6F, y + 3.6F, x - 4.6F, y + 3.6F, rgb, alpha);
        else {
            ink.line(x, y - 3.8F, x + 4, y + 3.2F, 1.1F, rgb, alpha);
            ink.line(x + 4, y + 3.2F, x - 4, y + 3.2F, 1.1F, rgb, alpha);
            ink.line(x - 4, y + 3.2F, x, y - 3.8F, 1.1F, rgb, alpha);
        }
        ink.rect(x - 0.45F, y - 1.3F, 0.9F, 2.4F, level == DANGER ? 0x14080A : rgb, alpha);
        ink.rect(x - 0.45F, y + 1.7F, 0.9F, 0.9F, level == DANGER ? 0x14080A : rgb, alpha);
    }
}
