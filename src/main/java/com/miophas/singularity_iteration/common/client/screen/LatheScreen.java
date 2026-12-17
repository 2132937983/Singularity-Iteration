package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.lathe.LatheProfileRenderer;
import com.miophas.singularity_iteration.common.client.screen.widget.SiButton;
import com.miophas.singularity_iteration.common.menu.producer.LatheMenu;
import com.miophas.singularity_iteration.core.api.item.ILatheItem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** The lathe: a key over each of the five positions of the workpiece, and the workpiece as it is now. */
@OnlyIn(Dist.CLIENT)
public class LatheScreen extends CalmScreen<LatheMenu> {

    private static final int LEFT = 41, STEP = LatheProfileRenderer.SEGMENT_LENGTH, POSITIONS = LatheProfileRenderer.POSITIONS;

    public LatheScreen(LatheMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 166);
        wants(LatheMenu.TOOL_SLOT, "mio_icif:item_iron_lathing_tool");
        wants(LatheMenu.LATHE_SLOT, "mio_icif:normal/item_iron_turning_blanks");
    }

    @Override protected int calmTitleX() { return LEFT; }   // the workpiece's slot is in the corner

    @Override
    protected void init() {
        super.init();
        for (int i = 0; i < POSITIONS; i++) {
            int position = i;
            addRenderableWidget(new SiButton(leftPos + LEFT + i * STEP, topPos + 16, STEP, 20, Component.empty(), key -> {
                if (minecraft != null && minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, position);
            }));
        }
    }

    @Override
    protected void drawParts(GuiGraphics g, int x, int y) {
        VanillaFrame.inset(g, x + LEFT - 1, y + 47, POSITIONS * STEP + 2, 34, VanillaFrame.SLOT);
        ItemStack workpiece = menu.getSlot(LatheMenu.LATHE_SLOT).getItem();
        if (!(workpiece.getItem() instanceof ILatheItem lathe)) return;
        LatheProfileRenderer.renderGui(g, workpiece, x + LEFT, y + 48);
        int[] state = lathe.getCurrentState(workpiece);
        for (int i = 0; i < POSITIONS && i < state.length; i++)
            centred(g, Component.literal(state[i] + "/" + lathe.getWidth(workpiece)), x + LEFT + STEP * i + STEP / 2, y + 38, STEP - 2, TITLE);
    }

    /** The tool lies on every key it can work from (over the keys, so here and not in the panel). */
    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        super.renderLabels(g, mouseX, mouseY);
        ItemStack tool = menu.getSlot(LatheMenu.TOOL_SLOT).getItem();
        if (tool.getItem() instanceof ILatheItem.ILatheTool)
            for (int i = 0; i < POSITIONS; i++) g.renderItem(tool, LEFT + 4 + i * STEP, 18);
    }
}
