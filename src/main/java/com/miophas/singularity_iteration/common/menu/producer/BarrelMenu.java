package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_barrel_entity;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

/** The barrel: wheat or sugar cane, hops, a bucket of water. */
public class BarrelMenu extends MachineMenu<mio_icif_barrel_entity> {
    public static final int SLOT_RAW_MATERIAL = 0, SLOT_HOPS = 1, SLOT_WATER = 2;

    public BarrelMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public BarrelMenu(int id, Inventory inventory, @Nullable mio_icif_barrel_entity machine) {
        super(mio_icif_menus.BARREL_MENU_TYPE.get(), id, inventory, machine, mio_icif_barrel_entity::getItemHandler, 3);
        input(SLOT_RAW_MATERIAL, 52, 37);
        input(SLOT_HOPS, 80, 37);
        addSlot(new MachineSlot(SLOT_WATER, 108, 37, 64, stack -> true) {
            /** The water is in the barrel; what comes back is the empty bucket. */
            @Override public boolean mayPickup(Player player) { return !getItem().is(Items.WATER_BUCKET) && super.mayPickup(player); }
        });
        player(inventory, 84, 142);
    }
}
