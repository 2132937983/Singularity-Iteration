package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.rig.Stuff;
import com.miophas.singularity_iteration.common.client.rig.ProcessRigs;
import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.client.rig.Bay;
import com.miophas.singularity_iteration.common.menu.MergedSlots;
import com.miophas.singularity_iteration.common.machine.processing.ExtractorMenu;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * 提取机界面. 0.1.11.116 (processing overhaul M9): the instrument screen (docs/gui_processing_machines.md). The figure is a
 * screw press from the side: the hopper feeds the barrel, the screw's flights turn and carry the charge to the outlet,
 * the charge is pressed thinner on the way, the juice drips through the screen into the tray and the cake leaves at
 * the end. The readouts give the recipe's energy, power and time and the operations a minute.
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class ExtractorScreen extends ProcessInstrumentScreen<ExtractorMenu> {

    private static final int JUICE = 0xFFC9A54A;
    private float phase;

    public ExtractorScreen(ExtractorMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    // ---- 0.1.11.455: A screw press: the flights walk to the outlet, the juice drips through the screen.
    @Override protected Bay.Era era() { return Bay.Era.ELECTRIC; }
    @Override protected int arrowX() { return 119; }
    @Override protected int arrowY() { return MergedSlots.Screw.OUT_Y + 1; }

    @Override
    protected void machine(Rig r, Motion m) {
        ProcessRigs.screw(r, m, Stuff.of(menu.getSlot(ExtractorMenu.INPUT_SLOT).getItem(), 0xFFB98A4E));
    }

    @Override
    protected Component headline() {
        return Component.translatable(K + (running() ? "extracting" : "stopped"));
    }

    @Override
    protected int headlineColour() { return running() ? INK : DIM; }

    @Override
    protected List<Component> readouts() {
        List<Component> lines = new ArrayList<>();
        int max = menu.maxProgress.get();
        if (max > 0) lines.add(Component.translatable(K + "rate_line", f1(1200.0 / max)));
        return lines;
    }

    @Override
    protected int status() { return menu.status.get(); }

    @Override
    protected double energyFraction() { return menu.energyPermille.get() / 1000.0; }

}
