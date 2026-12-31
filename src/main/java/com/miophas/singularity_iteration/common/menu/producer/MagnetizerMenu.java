package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_megnetizer;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

public class MagnetizerMenu extends MachineMenu<mio_icif_megnetizer> {
    public final Value energy = value(m -> m.getEnergyStorage().getAmount()), maxEnergy = value(m -> m.getEnergyStorage().getCapacity()),
        working = flag(mio_icif_megnetizer::isWorking);

    public MagnetizerMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public MagnetizerMenu(int id, Inventory inventory, @Nullable mio_icif_megnetizer machine) {
        super(mio_icif_menus.MAGNETIZER_MENU_TYPE.get(), id, inventory, machine, mio_icif_megnetizer::getItemHandler, 6);
        battery(mio_icif_megnetizer.BATTERY_SLOT, 8, 44, stack -> givesPower(stack) || MioIcifAPI.instance().getItemAPI().isElectricArmor(stack));
        worn(inventory, EquipmentSlot.FEET, 45, 26);
        worn(inventory, EquipmentSlot.HEAD, 152, 8);
        worn(inventory, EquipmentSlot.CHEST, 152, 26);
        worn(inventory, EquipmentSlot.LEGS, 152, 44);
        output(mio_icif_megnetizer.INPUT_SLOT, 152, 62);   // nothing uses it; an old world may have something in it
        player(inventory, 126, 184);
    }
}
