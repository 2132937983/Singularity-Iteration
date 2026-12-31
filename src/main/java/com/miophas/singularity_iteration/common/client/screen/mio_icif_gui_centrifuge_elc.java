package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.rig.ProcessRigs;
import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.client.rig.Bay;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.menu.MergedSlots;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_centrifuge_elc;
import com.miophas.singularity_iteration.common.menu.producer.CentrifugeElcMenu;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * 热能离心机界面. 0.1.11.114 (processing overhaul M7): the instrument screen (docs/gui_processing_machines.md). The figure is
 * the thermal centrifuge from above: the heater ring glowing with the heat, and the rotor with six buckets turning at the
 * synced rotor speed. The headline is the speed in rpm with a bar; the readouts give the heat against what the recipe
 * needs, the centrifugal force, the energy and the time.
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class mio_icif_gui_centrifuge_elc extends ProcessInstrumentScreen<CentrifugeElcMenu> {

    private static final float TURNS_PER_SECOND = 2.2F;
    private float angle;

    public mio_icif_gui_centrifuge_elc(CentrifugeElcMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    private float speed() { return Math.max(0, Math.min(1, menu.rotorSpeedPermille.get() / 1000F)); }

    private static final int ROTOR_X = 80, ROTOR_Y = 66;

    // ---- 0.1.11.455: Swinging buckets in a heater ring: they fly with the synced speed, the ring glows with the synced heat.
    @Override protected Bay.Era era() { return Bay.Era.AUTOMATION; }
    @Override protected int arrowX() { return 118; }
    @Override protected int arrowY() { return MergedSlots.Centrifuge.OUT_TOP_Y + MergedSlots.Centrifuge.OUT_STEP + 1; }

    @Override
    protected void machine(Rig r, Motion m) {
        ProcessRigs.centrifuge(r, m, speed(), menu.heat.get() <= 0 ? 20 : 450 + 1100.0 * menu.heat.get() / Math.max(1, menu.maxHeat.get()));
    }

    @Override
    protected Component headline() {
        return Component.translatable(K + "rpm", Quantity.exact(Math.round(mio_icif_centrifuge_elc.FULL_RPM * speed())));
    }

    @Override
    protected int headlineColour() { return INK; }

    @Override
    protected float headlineBar() { return speed(); }

    @Override
    protected List<Component> readouts() {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable(K + "heat_line", Quantity.exact(menu.heat.get()),
            Quantity.exact(menu.requiredHeat.get())));
        double omega = mio_icif_centrifuge_elc.FULL_RPM * speed() * 2 * Math.PI / 60;
        lines.add(Component.translatable(K + "rcf", Quantity.exact(Math.round(omega * omega * mio_icif_centrifuge_elc.RADIUS_M / 9.81))));
        return lines;
    }

    @Override
    protected int status() { return menu.status.get(); }

    @Override
    protected double energyFraction() { return menu.energyPermille.get() / 1000.0; }

}
