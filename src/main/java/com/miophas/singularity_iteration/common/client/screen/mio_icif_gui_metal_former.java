package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.rig.Stuff;
import com.miophas.singularity_iteration.common.client.rig.ProcessRigs;
import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.client.rig.Bay;
import com.miophas.singularity_iteration.common.menu.MergedSlots;

import com.miophas.singularity_iteration.common.menu.producer.MetalFormerMenu;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.minecraft.ChatFormatting;

/**
 * 金属成型机界面. 0.1.11.115 (processing overhaul M8): the instrument screen (docs/gui_processing_machines.md). The figure is
 * the tool of the current mode from the side ({@link ProcessRigs#former}); a flat button cycles the mode (rolling, cutting,
 * extruding). The readouts give the input and the recipe's energy, power and time.
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class mio_icif_gui_metal_former extends ProcessInstrumentScreen<MetalFormerMenu> {

    private float spin;

    public mio_icif_gui_metal_former(MetalFormerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    // ---- 0.1.11.455: The bench with the tool of its mode: rolls, shear or extruder.
    @Override protected Bay.Era era() { return Bay.Era.ELECTRIC; }
    @Override protected int arrowX() { return 121; }
    @Override protected int arrowY() { return MergedSlots.Former.OUT_Y + 1; }

    @Override
    protected void machine(Rig r, Motion m) {
        ProcessRigs.former(r, m, menu.getMode().name(), false, Stuff.of(menu.getSlot(MetalFormerMenu.INPUT_SLOT).getItem(), 0xFFB9C3C9));
    }

    @Override
    protected Component headline() {
        return Component.translatable(K + "mode." + menu.getMode().name().toLowerCase(Locale.ROOT));
    }

    @Override
    protected int headlineColour() { return running() ? INK : DIM; }

    @Override
    protected List<Component> readouts() {
        List<Component> lines = new ArrayList<>();
        ItemStack input = menu.getSlot(MetalFormerMenu.INPUT_SLOT).getItem();
        lines.add(input.isEmpty() ? Component.translatable(K + "no_material") : input.getHoverName());
        return lines;
    }

    @Override
    protected int status() { return menu.status.get(); }

    @Override
    protected void drawExtras(GuiGraphics g, int mouseX, int mouseY) {
        // 0.1.11.143: an icon in the figure window's corner
        iconChoice(g, 0, ICON_CYCLE, 0, mouseX, mouseY,
            List.of(Component.translatable(K + "switch_mode"), Component.translatable(K + "tip.switch_mode").withStyle(ChatFormatting.GRAY)));
    }

    @Override
    protected int buttonCount() { return 1; }

}
