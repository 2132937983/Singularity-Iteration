package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.render.ClientFluidModels;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * 0.1.11.118: the vanilla container look drawn in code: the light grey panel with its black rounded outline, white upper
 * left and dark lower right bevel; slots and windows sunk into it (dark upper left, white lower right); the furnace's
 * progress arrow (grey, filling white) and an energy bolt (grey, filling yellow from the bottom).
 */
public final class VanillaFrame {
    private VanillaFrame() {}

    public static final int PANEL = 0xFFC6C6C6, LIGHT = 0xFFFFFFFF, SHADOW = 0xFF555555, OUTLINE = 0xFF000000,
        SLOT = 0xFF8B8B8B, SLOT_DARK = 0xFF373737, BOLT = 0xFFF2C14E;
    /** RGB of the vanilla container title. */
    public static final int TITLE = 0x404040;

    private static void rect(com.mojang.blaze3d.vertex.VertexConsumer vc, org.joml.Matrix4f m,
                             int x1, int y1, int x2, int y2, int color) {
        if (x2 <= x1 || y2 <= y1) return;
        vc.addVertex(m, x1, y1, 0).setColor(color);
        vc.addVertex(m, x1, y2, 0).setColor(color);
        vc.addVertex(m, x2, y2, 0).setColor(color);
        vc.addVertex(m, x2, y1, 0).setColor(color);
    }

    public static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        GuiQuadBatch vc = new GuiQuadBatch(g);
        var m = vc.pose();
        rect(vc, m, x + 2, y, x + w - 2, y + 1, OUTLINE);
        rect(vc, m, x + 2, y + h - 1, x + w - 2, y + h, OUTLINE);
        rect(vc, m, x, y + 2, x + 1, y + h - 2, OUTLINE);
        rect(vc, m, x + w - 1, y + 2, x + w, y + h - 2, OUTLINE);
        rect(vc, m, x + 1, y + 1, x + 2, y + 2, OUTLINE);
        rect(vc, m, x + w - 2, y + 1, x + w - 1, y + 2, OUTLINE);
        rect(vc, m, x + 1, y + h - 2, x + 2, y + h - 1, OUTLINE);
        rect(vc, m, x + w - 2, y + h - 2, x + w - 1, y + h - 1, OUTLINE);
        rect(vc, m, x + 1, y + 1, x + w - 1, y + h - 1, PANEL);
        rect(vc, m, x + 2, y + 1, x + w - 3, y + 3, LIGHT);
        rect(vc, m, x + 1, y + 2, x + 3, y + h - 3, LIGHT);
        rect(vc, m, x + 3, y + h - 3, x + w - 2, y + h - 1, SHADOW);
        rect(vc, m, x + w - 3, y + 3, x + w - 1, y + h - 2, SHADOW);
        rect(vc, m, x + 3, y + 3, x + w - 3, y + h - 3, PANEL);
        vc.submit();
    }

    /** A window sunk into the panel, filled with {@code fill}; (x, y, w, h) is its outer edge. */
    public static void inset(GuiGraphicsExtractor g, int x, int y, int w, int h, int fill) {
        GuiQuadBatch vc = new GuiQuadBatch(g);
        var m = vc.pose();
        rect(vc, m, x, y, x + w - 1, y + 1, SLOT_DARK);
        rect(vc, m, x, y, x + 1, y + h - 1, SLOT_DARK);
        rect(vc, m, x + 1, y + h - 1, x + w, y + h, LIGHT);
        rect(vc, m, x + w - 1, y + 1, x + w, y + h, LIGHT);
        rect(vc, m, x + 1, y + 1, x + w - 1, y + h - 1, fill);
        vc.submit();
    }

    /** An 18 x 18 slot whose item sits at (x + 1, y + 1). */
    public static void slot(GuiGraphicsExtractor g, int x, int y) {
        inset(g, x, y, 18, 18, SLOT);
    }

    /** The furnace arrow (22 x 15) at (x, y), filled white from the left by {@code fraction}. */
    public static void arrow(GuiGraphicsExtractor g, int x, int y, double fraction) {
        int fill = (int) Math.round(22 * Math.max(0, Math.min(1, fraction)));
        GuiQuadBatch vc = new GuiQuadBatch(g);
        var m = vc.pose();
        for (int j = 0; j < 15; j++) {
            int d = Math.abs(j - 7);
            int x1 = 15 + 8 - d;                       // the head narrows to the tip
            int x0 = j >= 4 && j <= 10 ? 0 : 15;       // the shaft
            if (x1 <= x0) continue;
            int split = Math.max(x0, Math.min(x1, fill));
            if (split > x0) rect(vc, m, x + x0, y + j, x + split, y + j + 1, LIGHT);
            if (x1 > split) rect(vc, m, x + split, y + j, x + x1, y + j + 1, SLOT);
        }
        vc.submit();
    }

    // 0.1.11.141: an even slope (one pixel a row) above and below the cross bar; the old middle rows were out of step
    private static final String[] BOLT_ROWS = {
        ".....####", "....####.", "...####..", "..####...", ".####....", "#########", "....####.",
        "...####..", "...###...", "..###....", "..##.....", ".##......", ".#......."};

    /** The energy bolt (9 x 13) at (x, y), filled yellow from the bottom by {@code fraction}. */
    public static void bolt(GuiGraphicsExtractor g, int x, int y, double fraction) {
        int h = BOLT_ROWS.length, filledFrom = h - (int) Math.round(h * Math.max(0, Math.min(1, fraction)));
        GuiQuadBatch vc = new GuiQuadBatch(g);
        var m = vc.pose();
        for (int j = 0; j < h; j++) {
            String row = BOLT_ROWS[j];
            int c = j >= filledFrom ? BOLT : SLOT;
            for (int i = 0; i < row.length(); i++) if (row.charAt(i) == '#') {
                int e = i;
                while (e < row.length() && row.charAt(e) == '#') e++;
                rect(vc, m, x + i, y + j, x + e, y + j + 1, c);
                i = e - 1;
            }
        }
        vc.submit();
    }

    /**
     * 0.1.11.121: a strip line in the vanilla font: {@code label}, a furnace-style bar (sunk grey, filled white) and
     * {@code right} at the right end, across {@code w} pixels from x.
     */
    public static int[] labelledBar(GuiGraphicsExtractor g, int x, int y, int w, net.minecraft.network.chat.Component label, double share,
                                   net.minecraft.network.chat.Component right) {
        net.minecraft.client.gui.Font font = net.minecraft.client.Minecraft.getInstance().font;
        g.text(font, label, x, y + 2, GuiInk.text(TITLE), false);
        int rw = font.width(right);
        g.text(font, right, x + w - rw, y + 2, GuiInk.text(TITLE), false);
        int bx = x + font.width(label) + 4, bw = x + w - rw - 4 - bx;
        if (bw < 6) return new int[]{bx, 0};
        flatBar(g, bx, y + 2, bw, share);
        return new int[]{bx, bw};   // the fill's left edge and width (for marks)
    }

    /**
     * 0.1.11.141: a flat bar beside a line of text: 7 pixels high, the rows of the font's capitals when {@code y} is the
     * text's y (the old sunk bar was 8 high with a white lower edge that ran into the fill, so it sat lower than the text).
     */
    public static void flatBar(GuiGraphicsExtractor g, int x, int y, int w, double share) {
        g.fill(x, y, x + w, y + 7, SLOT);
        int fill = (int) Math.round(w * Math.max(0, Math.min(1, share)));
        if (fill > 0) g.fill(x, y, x + fill, y + 7, LIGHT);
    }

    /**
     * 0.1.11.141: a fluid's still texture, tinted, tiled from the bottom over (x, y, w, h) (16 x 16 a tile, as in the
     * slots), clipped to the rectangle. Call it outside a pixel canvas (the canvas is drawn later and would cover it).
     */
    public static void fluid(GuiGraphicsExtractor g, int x, int y, int w, int h, net.neoforged.neoforge.fluids.FluidStack fluid) {
        if (fluid.isEmpty() || w <= 0 || h <= 0) return;
        var model = ClientFluidModels.get(fluid.getFluid());
        var sprite = model.stillMaterial().sprite();
        int tint = ClientFluidModels.tint(model, fluid);
        if ((tint >>> 24) == 0) tint = net.minecraft.util.ARGB.opaque(tint);
        g.enableScissor(x, y, x + w, y + h);
        for (int ty = y + h - 16; ty > y - 16; ty -= 16)
            for (int tx = x; tx < x + w; tx += 16) g.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, tx, ty, 16, 16, tint);
        g.disableScissor();
    }

    /**
     * 0.1.11.142 (0.1.11.146 shared): what goes into an empty slot, at the screen position (x, y) of its item. 0.1.11.151: the item's
     * silhouette when it has one ({@link SlotSilhouettes}), an outline as vanilla's armour slots draw; else the item under a wash
     * of the slot's grey (vanilla items: no silhouette is made from vanilla textures).
     */
    public static void ghost(GuiGraphicsExtractor g, net.minecraft.world.item.ItemStack stack, int x, int y) {
        if (stack.isEmpty()) return;
        net.minecraft.resources.Identifier sprite = SlotSilhouettes.sprite(stack);
        if (sprite != null) {
            g.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x, y, 16, 16);
            return;
        }
        g.fakeItem(stack, x, y);
        g.pose().pushMatrix();
        g.nextStratum();   // above the item (near z 150)
        g.fill(x, y, x + 16, y + 16, 0xB08B8B8B);
        g.pose().popMatrix();
    }

    /** 0.1.11.146: text twice the vanilla font size (the main readout of the calm layout). */
    public static void bigText(GuiGraphicsExtractor g, net.minecraft.network.chat.Component c, int x, int y, int rgb) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(2F, 2F);
        g.text(net.minecraft.client.Minecraft.getInstance().font, c, 0, 0, GuiInk.text(rgb), false);
        g.pose().popMatrix();
    }
}
