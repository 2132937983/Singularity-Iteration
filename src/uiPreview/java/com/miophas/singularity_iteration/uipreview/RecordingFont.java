package com.miophas.singularity_iteration.uipreview;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** The game's font; it also writes down what text went where, for {@link Audit}. */
final class RecordingFont extends Font {

    /** One piece of text, in units of the interface. */
    record Line(String text, float x, float y, float width, float height, int color, float depth) {
        float right() { return x + width; }
        float bottom() { return y + height; }
    }

    final List<Line> lines = new ArrayList<>();

    RecordingFont(Function<ResourceLocation, FontSet> fonts) { super(fonts, false); }

    private void note(String text, float x, float y, int width, int color, Matrix4f matrix) {
        if (text.isBlank()) return;
        Vector3f from = matrix.transformPosition(x, y, 0, new Vector3f()), to = matrix.transformPosition(x + width - 1, y + 8, 0, new Vector3f());
        Line line = new Line(text, from.x, from.y, to.x - from.x, to.y - from.y, color, from.z), last = lines.isEmpty() ? null : lines.getLast();
        if (last != null && last.y == line.y && last.height == line.height && last.text.endsWith(text) && Math.abs(last.right() - line.right()) < 0.1F) return;   // the second layer of a small letter
        float dot = line.height / 8;   // small text is drawn in runs (Latin, Chinese): they are one text
        if (last != null && last.color == color && last.y == line.y && last.height == line.height && last.depth == line.depth && Math.abs(last.right() + dot - line.x) < 0.6F * dot)
            lines.set(lines.size() - 1, new Line(last.text + text, last.x, last.y, line.right() - last.x, line.height, color, line.depth));
        else lines.add(line);
    }

    private static String plain(FormattedCharSequence text) {
        StringBuilder all = new StringBuilder();
        text.accept((at, style, code) -> {
            all.appendCodePoint(code);
            return true;
        });
        return all.toString();
    }

    @Override
    public int drawInBatch(String text, float x, float y, int color, boolean shadow, Matrix4f matrix, MultiBufferSource buffer, DisplayMode mode, int background, int light, boolean bidirectional) {
        note(text, x, y, width(text), color, matrix);
        return super.drawInBatch(text, x, y, color, shadow, matrix, buffer, mode, background, light, bidirectional);
    }

    @Override
    public int drawInBatch(Component text, float x, float y, int color, boolean shadow, Matrix4f matrix, MultiBufferSource buffer, DisplayMode mode, int background, int light) {
        return drawInBatch(text.getVisualOrderText(), x, y, color, shadow, matrix, buffer, mode, background, light);
    }

    @Override
    public int drawInBatch(FormattedCharSequence text, float x, float y, int color, boolean shadow, Matrix4f matrix, MultiBufferSource buffer, DisplayMode mode, int background, int light) {
        note(plain(text), x, y, width(text), color, matrix);
        return super.drawInBatch(text, x, y, color, shadow, matrix, buffer, mode, background, light);
    }

    @Override
    public void drawInBatch8xOutline(FormattedCharSequence text, float x, float y, int color, int background, Matrix4f matrix, MultiBufferSource buffer, int light) {
        note(plain(text), x, y, width(text), color, matrix);
        super.drawInBatch8xOutline(text, x, y, color, background, matrix, buffer, light);
    }
}
