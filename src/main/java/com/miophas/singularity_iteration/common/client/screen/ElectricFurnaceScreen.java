package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.rig.ProcessRigs;
import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.client.rig.Bay;
import com.miophas.singularity_iteration.common.menu.MergedSlots;
import com.miophas.singularity_iteration.common.machine.processing.ElectricFurnaceBlockEntity;
import com.miophas.singularity_iteration.common.machine.processing.ElectricFurnaceMenu;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.minecraft.ChatFormatting;

/**
 * 电炉界面. 0.1.11.113 (processing overhaul M6): the instrument screen (docs/gui_processing_machines.md). The figure is the
 * resistance furnace from the front: the chamber with the heating coils above and below glowing with the chamber
 * temperature and the item on the hearth. The headline is the chamber temperature with a bar and a red mark at the
 * temperature the item needs (food 250 °C, the rest 1,000 °C). A flat button collects the banked experience.
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class ElectricFurnaceScreen extends ProcessInstrumentScreen<ElectricFurnaceMenu> {

    public ElectricFurnaceScreen(ElectricFurnaceMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    private static final int BRICK = 0xFF985242, BRICK_LIGHT = 0xFFBC7A66, BRICK_DARK = 0xFF5A2C1E, MORTAR = 0xFF7A3E2E;

    // ---- 0.1.11.455: A chamber furnace; rods, lining and floor glow with the synced temperature.
    @Override protected Bay.Era era() { return Bay.Era.ELECTRIC; }
    @Override protected int arrowX() { return 122; }
    @Override protected int arrowY() { return MergedSlots.Oven.OUT_Y + 1; }

    @Override
    protected void machine(Rig r, Motion m) {
        ProcessRigs.oven(r, m, menu.temperature.get());
    }

    @Override
    protected Component headline() {
        return Component.translatable(K + "chamber", menu.temperature.get());
    }

    @Override
    protected int headlineColour() { return INK; }

    @Override
    protected float headlineBar() { return (float) (menu.temperature.get() / ElectricFurnaceBlockEntity.MAX_TEMPERATURE); }

    @Override
    protected List<Component> readouts() {
        List<Component> lines = new ArrayList<>();
        ItemStack input = menu.getSlot(ElectricFurnaceBlockEntity.INPUT_SLOT).getItem();
        if (input.isEmpty()) lines.add(Component.translatable(K + "no_material"));
        else lines.add(Component.translatable(K + "lining_bonus",
            f1(100 * ElectricFurnaceBlockEntity.liningBonus(menu.temperature.get()))));
        return lines;
    }

    @Override
    protected int status() { return menu.status.get(); }

    @Override
    protected void drawExtras(GuiGraphics g, int mouseX, int mouseY) {
        // 0.1.11.143: an icon in the figure window's corner; the stored experience is in its tooltip
        iconButton(g, 0, ICON_XP, false, ElectricFurnaceMenu.BUTTON_COLLECT_XP, mouseX, mouseY,
            List.of(Component.translatable(K + "collect_xp", f1(menu.storedXpTenths.get() / 10.0)),
                Component.translatable(K + "tip.collect_xp").withStyle(ChatFormatting.GRAY)));
    }

    @Override
    protected int buttonCount() { return 1; }

}
