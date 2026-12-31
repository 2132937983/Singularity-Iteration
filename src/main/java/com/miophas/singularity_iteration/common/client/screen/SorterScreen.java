package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.screen.control.Pointer;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_sorter_elc;
import com.miophas.singularity_iteration.common.client.screen.widget.SiButton;
import com.miophas.singularity_iteration.common.menu.producer.SorterElcMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** The sorter: a row for each side with the block there, its seven filters, and the key that makes it the side for all the rest. */
@OnlyIn(Dist.CLIENT)
public class SorterScreen extends CalmScreen<SorterElcMenu> {

    private static final int KEY_X = 40, BLOCK_X = 60, ROW_Y = 19, ROW_H = 20;

    public SorterScreen(SorterElcMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 212, 243);
        energy(175, 221, menu.energy, menu.maxEnergy);
    }

    private ItemStack neighbour(Direction side) {
        return menu.blockPos == null || minecraft == null || minecraft.level == null ? ItemStack.EMPTY
            : new ItemStack(minecraft.level.getBlockState(menu.blockPos.relative(side)).getBlock());
    }

    private boolean takesItems(Direction side) {
        return menu.blockPos != null && minecraft != null && minecraft.level != null
            && minecraft.level.getBlockEntity(menu.blockPos) instanceof mio_icif_sorter_elc sorter && sorter.hasAdjacentInventory(side);
    }

    @Override
    protected void drawParts(GuiGraphics g, int x, int y) {
        for (Direction side : Direction.values()) {
            int i = side.get3DDataValue(), top = y + ROW_Y + i * ROW_H;
            boolean rest = i == menu.defaultOutputDirection.get();
            drawFitted(g, font, side(side), x + 8, top + 4, KEY_X - 11, rest ? TITLE : MUTED, false);
            SiButton.draw(g, x + KEY_X, top - 1, 18, 18, Component.literal(rest ? "\u25cf" : "\u25cb"), rest,
                over(pointerX, pointerY, KEY_X, ROW_Y - 1 + i * ROW_H, 18, 18), true);
            ItemStack block = neighbour(side);
            if (block.isEmpty()) continue;
            if (takesItems(side)) g.renderItem(block, x + BLOCK_X, top);
            else VanillaFrame.ghost(g, block, x + BLOCK_X, top);
        }
    }

    @Override
    protected boolean ownTooltip(GuiGraphics g, int mouseX, int mouseY) {
        for (Direction side : Direction.values()) {
            int i = side.get3DDataValue(), top = ROW_Y - 1 + i * ROW_H;
            if (over(mouseX, mouseY, KEY_X, top, 18, 18)) {
                g.renderTooltip(font, Component.translatable(i == menu.defaultOutputDirection.get() ? "gui.mio_icif.sorter.default_output" : "gui.mio_icif.sorter.make_default"), mouseX, mouseY);
                return true;
            }
            ItemStack block = neighbour(side);
            if (over(mouseX, mouseY, BLOCK_X, top, 18, 18) && !block.isEmpty()) {
                g.renderComponentTooltip(font, List.of(block.getHoverName(),
                    Component.translatable(takesItems(side) ? "gui.mio_icif.sorter.takes_items" : "gui.mio_icif.sorter.no_items")), mouseX, mouseY);
                return true;
            }
        }
        return false;
    }

    @Override
    public void spots(Pointer.Spots out) {
        super.spots(out);
        for (int i = 0; i < 6; i++) out.add(KEY_X, ROW_Y - 1 + i * ROW_H, 18, 18);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) for (int i = 0; i < 6; i++) {
            if (!over(mouseX, mouseY, KEY_X, ROW_Y - 1 + i * ROW_H, 18, 18)) continue;
            if (i != menu.defaultOutputDirection.get()) UiSound.play(mio_icif_sounds.UI_SELECT);
            press(i);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
