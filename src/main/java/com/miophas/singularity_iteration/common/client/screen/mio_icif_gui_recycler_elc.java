package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.rig.ProcessRigs;
import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.client.rig.Bay;
import com.miophas.singularity_iteration.common.menu.MergedSlots;
import com.miophas.singularity_iteration.common.menu.producer.RecyclerElcMenu;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import java.util.Locale;

/**
 * 回收机界面. 0.1.11.116 (processing overhaul M9): the instrument screen (docs/gui_processing_machines.md). The figure is a
 * twin-shaft shredder from the side: the two cutter rotors turn against each other under the hopper, the shreds fall
 * into the bin below, and the bin fills with the carry towards the next product. The headline bar is that carry; the
 * readouts give the yield (one in eight for scrap), the items to the next product, and the energy, power and time.
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class mio_icif_gui_recycler_elc extends ProcessInstrumentScreen<RecyclerElcMenu> {

    private static final int SCRAP = 0xFF8C7B62;
    private float angle, fall;

    public mio_icif_gui_recycler_elc(RecyclerElcMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    // ---- 0.1.11.455: A twin-shaft shredder; its bin fills to the share of the next scrap.
    @Override protected Bay.Era era() { return Bay.Era.ELECTRIC; }
    @Override protected int arrowX() { return 118; }
    @Override protected int arrowY() { return MergedSlots.Shredder.OUT_Y + 1; }

    @Override
    protected void machine(Rig r, Motion m) {
        ProcessRigs.shredder(r, m, menu.carryPermille.get() / 1000.0);
    }

    @Override
    protected Component headline() {
        return Component.translatable(K + (running() ? "recycling" : "stopped"));
    }

    @Override
    protected int headlineColour() { return running() ? INK : DIM; }

    @Override
    protected float headlineBar() { return menu.carryPermille.get() / 1000F; }

    @Override
    protected List<Component> readouts() {
        List<Component> lines = new ArrayList<>();
        int share = menu.yieldPermille.get();
        if (share > 0) {
            lines.add(Component.translatable(K + "yield_line", num(share / 10.0), num(1000.0 / share)));
            int left = (int) Math.ceil((1000.0 - menu.carryPermille.get()) / share - 1e-6);
            lines.add(Component.translatable(K + "carry_line", String.format(Locale.ROOT, "%.3f", menu.carryPermille.get() / 1000.0), Math.max(1, left)));
        }
        int max = menu.maxProgress.get();
        return lines;
    }

    /** A whole number without the decimal (12.5, 8). */
    private static String num(double v) { return Math.abs(v - Math.round(v)) < 0.05 ? Long.toString(Math.round(v)) : f1(v); }

    @Override
    protected int status() { return menu.status.get(); }

    @Override
    protected double energyFraction() { return menu.energyPermille.get() / 1000.0; }

}
