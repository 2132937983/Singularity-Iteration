package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.menu.producer.BarrelMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** The barrel: what goes in, and how far the brew is. */
@OnlyIn(Dist.CLIENT)
public class BarrelScreen extends CalmScreen<BarrelMenu> {

    public BarrelScreen(BarrelMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 166);
        wants(BarrelMenu.SLOT_RAW_MATERIAL, 1, new ItemStack(Items.WHEAT), () -> Component.translatable("gui.mio_icif.barrel.slot.raw",
            Items.WHEAT.getDescription(), Items.SUGAR_CANE.getDescription()));
        wants(BarrelMenu.SLOT_HOPS, "mio_icif:normal/item_hops");
        wants(BarrelMenu.SLOT_WATER, "minecraft:water_bucket");
    }

    @Override
    protected void drawParts(GuiGraphics g, int x, int y) {
        centred(g, BarrelMenu.describe(menu.kind.get(), menu.stage.get(), menu.percent.get()), x + 88, y + 62, 160,
            menu.kind.get() == 0 ? MUTED : menu.percent.get() >= 100 ? SiGuiTheme.GOOD : TITLE);
    }
}
