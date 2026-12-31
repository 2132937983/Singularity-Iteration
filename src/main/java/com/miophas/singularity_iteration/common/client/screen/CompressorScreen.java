package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.rig.ProcessRigs;
import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.client.rig.Bay;
import com.miophas.singularity_iteration.common.menu.MergedSlots;

import com.miophas.singularity_iteration.common.machine.processing.CompressorMenu;
import com.miophas.singularity_iteration.common.processing.Pressing;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * 压缩机界面. 0.1.11.112 (processing overhaul M5): the instrument screen (docs/gui_processing_machines.md). The figure is a
 * hydraulic press from the side: the frame, the cylinder on the crown, the ram coming down onto the charge in the die as
 * the operation goes on (it presses for the first 70 % and returns) and the charge squashed under it. The readouts give
 * the input with the oil pressure its work stands for, and the recipe's energy, power and time.
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class CompressorScreen extends ProcessInstrumentScreen<CompressorMenu> {

    public CompressorScreen(CompressorMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    // ---- 0.1.11.455: A four-column press; the crosshead comes down with the synced progress.
    @Override protected Bay.Era era() { return Bay.Era.ELECTRIC; }
    @Override protected int arrowX() { return 122; }
    @Override protected int arrowY() { return MergedSlots.Press.OUT_Y + 1; }

    @Override
    protected void machine(Rig r, Motion m) {
        ProcessRigs.press(r, m);
    }

    @Override
    protected Component headline() {
        return Component.translatable(K + (running() ? "pressing" : "stopped"));
    }

    @Override
    protected int headlineColour() { return running() ? INK : DIM; }

    @Override
    protected List<Component> readouts() {
        List<Component> lines = new ArrayList<>();
        ItemStack input = menu.getSlot(CompressorMenu.INPUT_SLOT).getItem();
        if (input.isEmpty()) lines.add(Component.translatable(K + "no_material"));
        else lines.add(Component.translatable(K + "press_material", input.getHoverName(), f1(Pressing.pressureMpa(menu.energyPerOperation.get()))));
        return lines;
    }

    @Override
    protected int status() { return menu.status.get(); }

    @Override
    protected double energyFraction() { return menu.energyPermille.get() / 1000.0; }

}
