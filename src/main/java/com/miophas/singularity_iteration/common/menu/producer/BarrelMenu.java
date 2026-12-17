package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_barrel_entity;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

/** The barrel: wheat or sugar cane, hops, a bucket of water. */
public class BarrelMenu extends MachineMenu<mio_icif_barrel_entity> {
    public static final int SLOT_RAW_MATERIAL = 0, SLOT_HOPS = 1, SLOT_WATER = 2;

    /** The brew (0 none, 1 beer, 2 rum), the stage of the beer, how far the stage is. */
    public final Value kind = value(m -> m.isEmpty() ? 0 : m.type), stage = value(m -> m.timeRatio), percent = value(mio_icif_barrel_entity::getBrewProgressPercent);

    /** The brew in one line: "Beer: Ale, 40%". */
    public static Component describe(int kind, int stage, int percent) {
        if (kind == mio_icif_barrel_entity.TYPE_BEER)
            return Component.translatable("gui.mio_icif.barrel.beer", Component.translatable("gui.mio_icif.barrel.stage." + Math.clamp(stage, 0, 5)), Math.min(100, percent));
        return kind == mio_icif_barrel_entity.TYPE_RUM ? Component.translatable("gui.mio_icif.barrel.rum", Math.min(100, percent)) : Component.translatable("gui.mio_icif.barrel.empty");
    }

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
