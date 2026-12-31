package sitest.gui;

import com.miophas.singularity_iteration.common.client.suit.FlatInk;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.awt.image.BufferedImage;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import sun.misc.Unsafe;

/**
 * The drawing surface of the GUI lab: the mod's own drawing code paints on it as on the game's, without a window, OpenGL or the
 * game. Flat quads and vanilla text are exact to the pixel; textures (item icons, fluids) are not drawn.
 */
public final class LabGraphics extends GuiGraphics implements FlatInk {
    /** Image pixels for a GUI pixel: two show the half pixels of Chinese text, as the game does at GUI scale 2. */
    public static final int S = 2;
    public BufferedImage image;
    private Ink ink;
    private PoseStack stack;

    private LabGraphics() { super(null, null); }

    /**
     * A surface of w x h GUI pixels. The object is made without the constructor of the game's class, which loads the item registry
     * (and with it a piece of the game) for a tooltip the lab does not have.
     */
    public static LabGraphics of(int w, int h, int ground) {
        try {
            var field = Unsafe.class.getDeclaredField("theUnsafe");
            field.setAccessible(true);
            var g = (LabGraphics) ((Unsafe) field.get(null)).allocateInstance(LabGraphics.class);
            g.image = new BufferedImage(w * S, h * S, BufferedImage.TYPE_INT_ARGB);
            for (int j = 0; j < h * S; j++) for (int i = 0; i < w * S; i++) g.image.setRGB(i, j, ground);
            g.ink = new Ink(g.image);
            g.stack = new PoseStack();
            return g;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override public PoseStack pose() { return stack; }
    @Override public VertexConsumer flat() { ink.n = 0; return ink; }

    /** Quads of one colour, four vertices each. */
    private static final class Ink implements VertexConsumer {
        final BufferedImage image;
        final float[] xs = new float[4], ys = new float[4];
        int n, colour;
        int[] clip;
        Ink(BufferedImage image) { this.image = image; }
        @Override public VertexConsumer addVertex(float x, float y, float z) { xs[n] = x; ys[n] = y; return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) {
            colour = a << 24 | r << 16 | g << 8 | b;
            if (++n == 4) { n = 0; quad(); }
            return this;
        }
        @Override public VertexConsumer setUv(float u, float v) { return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }

        private void quad() {
            float minX = 1e9F, minY = 1e9F, maxX = -1e9F, maxY = -1e9F, area = 0;
            for (int i = 0; i < 4; i++) {
                minX = Math.min(minX, xs[i]); maxX = Math.max(maxX, xs[i]); minY = Math.min(minY, ys[i]); maxY = Math.max(maxY, ys[i]);
                int k = i + 1 & 3; area += xs[i] * ys[k] - xs[k] * ys[i];
            }
            float sign = Math.signum(area);
            for (int j = Math.max(0, (int) Math.floor(minY * S)); j < Math.min(image.getHeight(), Math.ceil(maxY * S)); j++)
                for (int i = Math.max(0, (int) Math.floor(minX * S)); i < Math.min(image.getWidth(), Math.ceil(maxX * S)); i++) {
                    float x = (i + 0.5F) / S, y = (j + 0.5F) / S;
                    boolean in = true;
                    for (int e = 0; e < 4 && in; e++) {
                        int f = e + 1 & 3;
                        if (((xs[f] - xs[e]) * (y - ys[e]) - (ys[f] - ys[e]) * (x - xs[e])) * sign < -1e-4F) in = false;
                    }
                    if (in && (clip == null || i >= clip[0] && j >= clip[1] && i < clip[2] && j < clip[3])) plot(image, i, j, colour);
                }
        }
    }

    static void plot(BufferedImage image, int i, int j, int argb) {
        int a = argb >>> 24;
        if (a == 0 || i < 0 || j < 0 || i >= image.getWidth() || j >= image.getHeight()) return;
        if (a == 255) { image.setRGB(i, j, argb); return; }
        int under = image.getRGB(i, j);
        int r = ((argb >> 16 & 255) * a + (under >> 16 & 255) * (255 - a)) / 255, g = ((argb >> 8 & 255) * a + (under >> 8 & 255) * (255 - a)) / 255,
            b = ((argb & 255) * a + (under & 255) * (255 - a)) / 255;
        image.setRGB(i, j, 0xFF000000 | r << 16 | g << 8 | b);
    }

    // windows into a scene: only the innermost counts (they are nested one in the other)
    private java.util.ArrayDeque<int[]> clips;
    @Override public void enableScissor(int x0, int y0, int x1, int y1) {
        if (clips == null) clips = new java.util.ArrayDeque<>();
        clips.push(ink.clip = new int[] {x0 * S, y0 * S, x1 * S, y1 * S});
    }
    @Override public void disableScissor() { clips.pop(); ink.clip = clips.peek(); }
    @Override public void flush() { ink.n = 0; }
    @Override public void fill(RenderType type, int x0, int y0, int x1, int y1, int z, int argb) { fill(x0, y0, x1, y1, argb); }
    @Override public void fill(int x0, int y0, int x1, int y1, int argb) {
        var vc = flat();
        var m = pose().last().pose();
        int a = Math.min(x0, x1), b = Math.max(x0, x1), c = Math.min(y0, y1), d = Math.max(y0, y1);
        vc.addVertex(m, a, c, 0).setColor(argb); vc.addVertex(m, a, d, 0).setColor(argb); vc.addVertex(m, b, d, 0).setColor(argb); vc.addVertex(m, b, c, 0).setColor(argb);
    }

    @Override public int drawString(Font font, String s, float x, float y, int rgb, boolean shadow) {
        if (s == null) return (int) x;
        return write(s, x, y, rgb, shadow, pose().last().pose());
    }

    /** The picture being made. */
    static LabGraphics now;

    int write(String s, float x, float y, int rgb, boolean shadow, Matrix4f m) {
        String text = s.replaceAll("§.", "");
        if (shadow) run(text, x + 1, y + 1, (rgb & 0xFCFCFC) >> 2, m);
        run(text, x, y, rgb, m);
        return (int) (x + LabFont.width2(text) / 2F);
    }
    @Override public int drawString(Font font, String s, int x, int y, int rgb, boolean shadow) { return drawString(font, s, (float) x, (float) y, rgb, shadow); }
    @Override public int drawString(Font font, Component s, int x, int y, int rgb, boolean shadow) { return drawString(font, s.getString(), (float) x, (float) y, rgb, shadow); }
    @Override public int drawString(Font font, FormattedCharSequence s, int x, int y, int rgb, boolean shadow) { return drawString(font, LabFont.plain(s), (float) x, (float) y, rgb, shadow); }
    @Override public int drawString(Font font, FormattedCharSequence s, float x, float y, int rgb, boolean shadow) { return drawString(font, LabFont.plain(s), x, y, rgb, shadow); }
    @Override public int drawString(Font font, String s, int x, int y, int rgb) { return drawString(font, s, x, y, rgb, true); }
    @Override public int drawString(Font font, Component s, int x, int y, int rgb) { return drawString(font, s, x, y, rgb, true); }
    @Override public int drawString(Font font, FormattedCharSequence s, int x, int y, int rgb) { return drawString(font, s, x, y, rgb, true); }

    private void run(String s, float x, float y, int rgb, Matrix4f m) {
        int colour = (rgb & 0xFC000000) == 0 ? rgb | 0xFF000000 : rgb;
        float scale = m.m00();
        var at = m.transformPosition(new Vector3f(x, y, 0));
        float pen = at.x * S, top = at.y * S;
        float unit = scale * S / 2F;
        for (int c : s.codePoints().toArray()) {
            var glyph = LabFont.glyph(c);
            for (int j = 0; j < glyph.height(); j++) for (int i = 0; i < glyph.width(); i++) {
                if (!glyph.bits()[j * glyph.width() + i]) continue;
                int i0 = Math.round(pen + i * unit), i1 = Math.max(i0 + 1, Math.round(pen + (i + 1) * unit)),
                    j0 = Math.round(top + (j + glyph.top()) * unit), j1 = Math.max(j0 + 1, Math.round(top + (j + glyph.top() + 1) * unit));
                for (int b = j0; b < j1; b++) for (int a = i0; a < i1; a++) plot(image, a, b, colour);
            }
            pen += glyph.advance2() * unit;
        }
    }
}
