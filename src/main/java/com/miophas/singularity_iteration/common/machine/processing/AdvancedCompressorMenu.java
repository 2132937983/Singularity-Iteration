package com.miophas.singularity_iteration.common.machine.processing;

import com.miophas.singularity_iteration.common.menu.MergedSlots;
import com.miophas.singularity_iteration.common.menu.base.ProcessingMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

/** The hydraulic press: a compressor that builds oil pressure between its strokes (0.1.11.112). */
public class AdvancedCompressorMenu extends ProcessingMenu<AdvancedCompressorBlockEntity> {
    public final Value energyPerOperation = value(m -> m.processCost().energy()), power = value(m -> m.processCost().power());
    /** The oil pressure, and the one the next stroke needs, in tenths of a MPa. */
    public final Value pressureTenths = value(m -> Math.round(m.pressureMpa() * 10)), requiredPressureTenths = value(m -> Math.round(m.requiredPressureMpa() * 10));

    public AdvancedCompressorMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public AdvancedCompressorMenu(int id, Inventory inventory, @Nullable AdvancedCompressorBlockEntity machine) {
        super(mio_icif_menus.COMPRESSOR_ADVANCED_ELC_MENU_TYPE.get(), id, inventory, machine, 7, AdvancedCompressorBlockEntity::processStatus);
        input(0, MergedSlots.Press.IN_X, MergedSlots.Press.IN_Y);
        battery(2);
        output(1, MergedSlots.Press.OUT_X, MergedSlots.Press.OUT_Y);
        upgrades(3, 4);
        player(inventory);
    }
}
