// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.lattice;

import com.miophas.singularity_iteration.common.bastion.view.Ink;
import com.miophas.singularity_iteration.common.lattice.view.TagLayout;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/**
 * 0.1.11.482: the words of the lattice. They are written on the screen and not into the world: always sharp, never behind a wall or in a machine, and {@link TagLayout} keeps them apart. A thin
 * line goes from each to what it is about; what is outside the picture has a mark at its edge.
 */
final class SightTags {
    static final int TITLE = 0xFFFFFF, QUIET = 0x9AA6AE, TEXT = 0xD5DCE0, DIM = 0x77828A;
    private static final int GROUND = 0x0A0E12, PAD = 4, LINE = 10, WIDEST = 190;

    /** One line of words. right: at the other end of it, or null; share: 0..1 for a bar under it, or -1; indent: points. */
    record Line(Component left, @Nullable Component right, int colour, float share, int indent) {
        static Line of(Component text) { return new Line(text, null, TEXT, -1, 0); }
        static Line of(Component text, int colour) { return new Line(text, null, colour, -1, 0); }
    }

    /**
     * key: the same from frame to frame; at: what it is about; rank: smaller is more important; sub: how it is, or null; edge: the colour of its line; open 0..1: how far it has come out;
     * dwell 0..1: how long he has looked at it, or -1; outside: when it is not in the picture its edge points there.
     */
    record Tag(Object key, Vec3 at, float rank, Component title, @Nullable Component sub, int subColour, int edge, List<Line> lines, float open, float alpha, float dwell, boolean outside) {
        static Tag small(Object key, Vec3 at, float rank, Component title, @Nullable Component sub, int colour, float alpha) {
            return new Tag(key, at, rank, title, sub, colour == Ink.WHITE ? QUIET : colour, colour, List.of(), 1, alpha, -1, false);
        }
    }

    private record Laid(FormattedCharSequence left, @Nullable Component right, int colour, float share, int indent) { }
    private record Ready(Tag tag, List<Laid> lines, int wide, int high, float x, float y) { }

    private final TagLayout layout = new TagLayout();

    void forget() { layout.forget(); }

    /** clip: from the world, counted from {@code eye}, to the screen. */
    void draw(GuiGraphics g, List<Tag> tags, Matrix4f clip, Vec3 eye, int most, long now) {
        if (tags.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        float wide = g.guiWidth(), high = g.guiHeight();
        List<TagLayout.Wish> wishes = new ArrayList<>();
        List<Ready> ready = new ArrayList<>();
        int pointed = 0;
        Vector4f p = new Vector4f();
        for (Tag t : tags) {
            clip.transform(p.set((float) (t.at.x - eye.x), (float) (t.at.y - eye.y), (float) (t.at.z - eye.z), 1));
            float w = Math.max(1e-3F, Math.abs(p.w)), sx = p.x / w * wide / 2, sy = -p.y / w * high / 2;
            boolean behind = p.w <= .05F, out = behind || Math.abs(sx) > wide / 2 - 2 || Math.abs(sy) > high / 2 - 2;
            if (out) {
                if (t.outside && t.alpha > .05F && pointed++ < 3) point(g, font, TagLayout.edge(behind ? p.x / w * wide / 2 : sx, behind ? -p.y / w * high / 2 : sy, behind, wide, high, 14), t, eye);
                continue;
            }
            if (t.alpha * t.open < .05F) continue;
            List<Laid> lines = new ArrayList<>();
            int widest = Math.min(WIDEST, Math.max(font.width(t.title), t.sub == null ? 0 : font.width(t.sub)));
            if (t.sub != null) for (var s : font.split(t.sub, WIDEST)) lines.add(new Laid(s, null, t.subColour, -1, 0));
            for (Line l : t.lines) {
                if (l.right != null) {
                    lines.add(new Laid(l.left.getVisualOrderText(), l.right, l.colour, l.share, l.indent));
                    widest = Math.max(widest, font.width(l.left) + 10 + font.width(l.right) + l.indent);
                    continue;
                }
                for (var s : font.split(l.left, WIDEST - l.indent)) {
                    lines.add(new Laid(s, null, l.colour, l.share, l.indent));
                    widest = Math.max(widest, font.width(s) + l.indent);
                }
            }
            int tall = LINE * (1 + lines.size()) + 2 * PAD - 1;
            for (Laid l : lines) if (l.share >= 0) tall += 2;
            ready.add(new Ready(t, lines, widest + 2 * PAD, tall, sx + wide / 2, sy + high / 2));
            wishes.add(new TagLayout.Wish(t.key, sx + wide / 2, sy + high / 2, widest + 2 * PAD, tall, t.rank));
        }
        for (TagLayout.Place at : layout.place(wishes, wide, high, 9, most, now))
            for (Ready r : ready) if (r.tag.key.equals(at.key())) { tag(g, font, r, at); break; }
    }

    private static int with(int colour, float alpha) { return Math.max(0, Math.min(255, Math.round(alpha * 255))) << 24 | colour; }

    private static void tag(GuiGraphics g, Font font, Ready r, TagLayout.Place at) {
        Tag t = r.tag;
        int x = Math.round(at.x()), y = Math.round(at.y());
        boolean left = at.slot() == 1 || at.slot() == 3, above = at.slot() == 4;
        float k = t.open, a = t.alpha;
        int shown = Math.max(1, Math.round(r.wide * Math.min(1, k * 1.6F))), x0 = left ? x + r.wide - shown : x;
        // from the thing to its words: first along, then up
        int px = Math.round(r.x), py = Math.round(r.y), near = above ? Math.max(x, Math.min(x + r.wide, px)) : left ? x + r.wide : x, foot = above ? y + r.high : Math.max(y + 4, Math.min(y + r.high - 4, py));
        g.fill(Math.min(px, near), py, Math.max(px, near) + 1, py + 1, with(t.edge, .7F * a));
        if (foot != py) g.fill(near, Math.min(py, foot), near + 1, Math.max(py, foot) + 1, with(t.edge, .7F * a));
        g.fill(x0, y, x0 + shown, y + r.high, with(GROUND, .68F * a));
        int side = left ? x + r.wide - 1 : x;
        g.fill(side, y, side + 1, y + r.high, with(t.edge, a));
        float words = Math.max(0, Math.min(1, k * 2.2F - 1)) * a;
        if (words < .04F) return;
        g.enableScissor(x0, y, x0 + shown, y + r.high);
        int ty = y + PAD;
        g.drawString(font, t.title, x + PAD, ty, with(TITLE, words), false);
        ty += LINE;
        for (Laid l : r.lines) {
            g.drawString(font, l.left, x + PAD + l.indent, ty, with(l.right == null ? l.colour : QUIET, words), false);
            if (l.right != null) g.drawString(font, l.right, x + r.wide - PAD - font.width(l.right), ty, with(l.colour, words), false);
            ty += LINE;
            if (l.share < 0) continue;
            int from = x + PAD + l.indent, to = x + r.wide - PAD;
            g.fill(from, ty - 1, to, ty, with(TITLE, .16F * words));
            g.fill(from, ty - 1, from + Math.round((to - from) * Math.min(1, l.share)), ty, with(l.colour, .9F * words));
            ty += 2;
        }
        g.disableScissor();
        if (t.dwell > 0 && t.dwell < 1) g.fill(x0, y + r.high - 1, x0 + Math.round(shown * t.dwell), y + r.high, with(TITLE, .55F * a));      // he keeps looking: more comes
    }

    /** A small angle at the edge that points to it, and how far it is. */
    private static void point(GuiGraphics g, Font font, float[] at, Tag t, Vec3 eye) {
        var pose = g.pose();
        pose.pushPose();
        pose.translate(at[0], at[1], 0);
        pose.pushPose();
        pose.mulPose(com.mojang.math.Axis.ZP.rotation(at[2]));
        for (int i = 0; i < 4; i++) {
            g.fill(3 - i, -i - 1, 4 - i, -i, with(t.edge, t.alpha));
            g.fill(3 - i, i, 4 - i, i + 1, with(t.edge, t.alpha));
        }
        pose.popPose();
        String far = Math.round(t.at.distanceTo(eye)) + "m";
        int wide = font.width(far);
        float c = (float) Math.cos(at[2]), s = (float) Math.sin(at[2]);
        g.drawString(font, far, Math.round(-c * (8 + wide / 2F) - wide / 2F), Math.round(-s * 10 - 4), with(t.edge == Ink.WHITE ? TEXT : t.edge, t.alpha), true);
        pose.popPose();
    }
}
