package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.menu.producer.BatchCrafterMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** The batch crafter: the pattern, what it makes, and an ingredient slot for each of its places. */
@OnlyIn(Dist.CLIENT)
public class BatchCrafterScreen extends CalmScreen<BatchCrafterMenu> {

    private static final int RESULT_X = 93, RESULT_Y = 16;

    public BatchCrafterScreen(BatchCrafterMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, BatchCrafterMenu.GUI_HEIGHT);
        energy(12, 46, menu.energy, menu.maxEnergy);
        progress(91, 36, menu.progress, menu.maxProgress);
    }

    @Override
    protected void drawParts(GuiGraphics g, int x, int y) {
        ItemStack made = menu.patternResult();
        if (made.isEmpty()) return;
        g.renderItem(made, x + RESULT_X, y + RESULT_Y);
        g.renderItemDecorations(font, made, x + RESULT_X, y + RESULT_Y);
    }

    @Override
    protected void renderTooltip(GuiGraphics g, int mouseX, int mouseY) {
        super.renderTooltip(g, mouseX, mouseY);
        if (isHovering(RESULT_X, RESULT_Y, 16, 16, (double) mouseX, (double) mouseY) && menu.getCarried().isEmpty() && !menu.patternResult().isEmpty())
            g.renderTooltip(font, menu.patternResult(), mouseX, mouseY);
    }
}
