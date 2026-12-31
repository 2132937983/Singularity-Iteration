package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.rig.Stuff;
import com.miophas.singularity_iteration.common.client.rig.ProcessRigs;
import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.client.rig.Bay;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.menu.MergedSlots;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_washer_elc;
import com.miophas.singularity_iteration.common.menu.producer.WasherElcMenu;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * 洗矿机界面. 0.1.11.114 (processing overhaul M7): the instrument screen (docs/gui_processing_machines.md). The figure is
 * the washer from the side: water falls into the turning washing drum, the slurry runs down into the settling pond (mud
 * on the bottom, its level the tank's), and the return pipe takes 80 % of the water back up. The headline is the tank
 * with a bar and a red mark at one washing's net water; the readouts give the flow, the recovery and the net use.
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class mio_icif_gui_washer_elc extends ProcessInstrumentScreen<WasherElcMenu> {

    private static final int WATER = 0xFF4A8CC4, WATER_LIGHT = 0xFF8DBDE4, MUD = 0xFF8A7A62;
    private float drum, fall;

    public mio_icif_gui_washer_elc(WasherElcMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    private float tank() { return menu.fluidCapacity.get() > 0 ? (float) menu.fluidAmount.get() / menu.fluidCapacity.get() : 0; }

    private static final int TANK_X = 34, TANK_Y = 20, TANK_W = 10, TANK_H = 70, DRUM_X = 86, DRUM_Y = 57;

    @Override
    protected List<Component> partTooltip(int rx, int ry) {
        if (inside(rx, ry, TANK_X - 2, TANK_Y - 2, TANK_W + 4, TANK_H + 4))
            return List.of(Component.translatable(K + "tank", Quantity.exact(menu.fluidAmount.get())));
        return super.partTooltip(rx, ry);
    }

    // ---- 0.1.11.455: A washing drum fed from the tank; ore and mud part in the pond under it.
    @Override protected Bay.Era era() { return Bay.Era.ELECTRIC; }
    @Override protected int arrowX() { return 118; }
    @Override protected int arrowY() { return MergedSlots.Washer.OUT_TOP_Y + MergedSlots.Washer.OUT_STEP + 1; }

    @Override
    protected void machine(Rig r, Motion m) {
        ProcessRigs.washer(r, m, tank(), Stuff.of(menu.getSlot(mio_icif_washer_elc.INPUT_SLOT).getItem(), ProcessRigs.ROCK));
    }

    @Override
    protected Component headline() {
        return Component.translatable(K + "tank", Quantity.exact(menu.fluidAmount.get()));
    }

    @Override
    protected int headlineColour() { return INK; }

    @Override
    protected float headlineBar() { return tank(); }

    @Override
    protected float headlineBarMarker() {
        return menu.fluidCapacity.get() > 0 ? (float) menu.netWater.get() / menu.fluidCapacity.get() : -1;
    }

    @Override
    protected List<Component> readouts() {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable(K + "wash_flow", menu.grossWater.get(), Math.round(mio_icif_washer_elc.RECOVERED_SHARE * 100)));
        lines.add(Component.translatable(K + "wash_net", menu.netWater.get()));
        return lines;
    }

    @Override
    protected int status() { return menu.status.get(); }

    // 0.1.11.143: the bucket slots say what goes in and what comes out
    @Override
    protected ItemStack slotGhost(Slot slot) {
        if (slot.index == WasherElcMenu.WATER_BUCKET_SLOT) return itemOf("minecraft:water_bucket");
        if (slot.index == WasherElcMenu.EMPTY_BUCKET_SLOT) return itemOf("minecraft:bucket");
        return super.slotGhost(slot);
    }

    @Override
    protected Component slotHint(Slot slot) {
        if (slot.index == WasherElcMenu.WATER_BUCKET_SLOT) return Component.translatable(K + "slot.water");
        if (slot.index == WasherElcMenu.EMPTY_BUCKET_SLOT) return Component.translatable(K + "slot.empty_bucket");
        return super.slotHint(slot);
    }

}
