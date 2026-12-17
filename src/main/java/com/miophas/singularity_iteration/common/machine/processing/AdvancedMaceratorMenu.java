package com.miophas.singularity_iteration.common.machine.processing;

import com.miophas.singularity_iteration.common.menu.MergedSlots;
import com.miophas.singularity_iteration.common.menu.base.ProcessingMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/** The cyclone mill: a macerator whose rotor has to run up (0.1.11.109). */
public class AdvancedMaceratorMenu extends ProcessingMenu<AdvancedMaceratorBlockEntity> {
    public static final int BUTTON_HOLD_SPEED = 0;

    public final Value energyPerOperation = value(m -> m.processCost().energy()), workIndexTenths = value(AdvancedMaceratorBlockEntity::workIndexTenths),
        rotorSpeedPermille = value(m -> Math.round(m.getRotorSpeed() * 1000));
    /** The switch "hold speed", and whether the rotor is held now. */
    public final Value holdSpeedOn = flag(AdvancedMaceratorBlockEntity::isHoldingSpeed), holdingNow = flag(AdvancedMaceratorBlockEntity::isHolding);

    public AdvancedMaceratorMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public AdvancedMaceratorMenu(int id, Inventory inventory, @Nullable AdvancedMaceratorBlockEntity machine) {
        super(mio_icif_menus.POWDER_ADVANCED_ELC_MENU_TYPE.get(), id, inventory, machine, 7, AdvancedMaceratorBlockEntity::processStatus);
        input(0, MergedSlots.Cyclone.IN_X, MergedSlots.Cyclone.IN_Y);
        battery(2);
        output(1, MergedSlots.Cyclone.OUT_X, MergedSlots.Cyclone.OUT_Y);
        upgrades(3, 4);
        player(inventory);
    }

    @Override
    protected boolean pressed(AdvancedMaceratorBlockEntity machine, Player player, int button) {
        if (button != BUTTON_HOLD_SPEED) return false;
        machine.toggleHoldSpeed();
        return true;
    }
}
