package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.rig.Stuff;
import com.miophas.singularity_iteration.common.client.rig.ProcessRigs;
import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.client.rig.Bay;
import com.miophas.singularity_iteration.common.menu.MergedSlots;
import com.miophas.singularity_iteration.common.machine.processing.MaceratorMenu;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * 打粉机界面. 0.1.11.110 (processing overhaul M3): the instrument screen (docs/gui_processing_machines.md). The figure is
 * the hammer mill seen from above: a round chamber with the screen holes around it and the rotor with four swing hammers,
 * turning while the machine runs (a fixed speed: the macerator has no rotor inertia). The readouts give the input and its
 * work index, the energy of the operation, the power and the time.
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class MaceratorScreen extends ProcessInstrumentScreen<MaceratorMenu> {

    /** Rotor turns per second while running (the figure; about 1,450 rpm would be a blur). */
    private static final float TURNS_PER_SECOND = 1.1F;
    private float angle;

    public MaceratorScreen(MaceratorMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    private static final int MILL_X = 81, MILL_Y = 67;
    private static final int[][] CASING_BOLTS = {{57, 43}, {103, 43}, {57, 89}, {103, 89}};

    // ---- 0.1.11.455: A hammer mill: its hammers swing out as they come up to speed, the ore of the input slot tumbles between them.
    @Override protected Bay.Era era() { return Bay.Era.ELECTRIC; }
    @Override protected int arrowX() { return 120; }
    @Override protected int arrowY() { return MergedSlots.Mill.OUT_Y + 1; }

    @Override
    protected void machine(Rig r, Motion m) {
        ProcessRigs.mill(r, m, Stuff.of(menu.getSlot(MaceratorMenu.INPUT_SLOT).getItem(), ProcessRigs.ROCK));
    }

    @Override
    protected Component headline() {
        return Component.translatable(K + (running() ? "turning" : "stopped"));
    }

    @Override
    protected int headlineColour() { return running() ? INK : DIM; }

    @Override
    protected List<Component> readouts() {
        List<Component> lines = new ArrayList<>();
        ItemStack input = menu.getSlot(MaceratorMenu.INPUT_SLOT).getItem();
        if (input.isEmpty()) lines.add(Component.translatable(K + "no_material"));
        else lines.add(Component.translatable(K + "material", input.getHoverName(), f1(menu.workIndexTenths.get() / 10.0)));
        return lines;
    }

    @Override
    protected int status() { return menu.status.get(); }

}
