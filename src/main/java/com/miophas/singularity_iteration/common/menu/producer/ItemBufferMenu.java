package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_item_buffer_elc;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.network.mio_icif_KeyboardManager;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;

/** Two rooms of 24 slots, each with an upgrade that moves its items. */
public class ItemBufferMenu extends MachineMenu<mio_icif_item_buffer_elc> {
    private static final int ROOM = 24, UPGRADES = 2 * ROOM, SLOTS = UPGRADES + 2;

    public ItemBufferMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public ItemBufferMenu(int id, Inventory inventory, @Nullable mio_icif_item_buffer_elc machine) {
        super(mio_icif_menus.ITEM_BUFFER_MENU_TYPE.get(), id, inventory, machine, mio_icif_item_buffer_elc::getItemHandler, SLOTS);
        for (int i = 0; i < UPGRADES; i++) input(i, 8 + i / ROOM * 90 + i % 4 * 18, 18 + i % ROOM / 4 * 18);
        for (int i = UPGRADES; i < SLOTS; i++) addSlot(new SlotItemHandler(items, i, 35 + (i - UPGRADES) * 90, 128) {
            @Override public boolean mayPlace(ItemStack stack) { return isUpgrade(stack); }
            @Override public boolean mayPickup(Player player) {
                return isTransformerUpgrade(getItem()) ? mio_icif_KeyboardManager.mayTakeTransformerUpgrade(player) : super.mayPickup(player);
            }
        });
        player(inventory, 150, 208);
        prefer(UPGRADES, SLOTS);
    }
}
