package com.miophas.singularity_iteration.common.menu.storage;

import net.minecraft.world.entity.player.Player;
import com.miophas.singularity_iteration.common.blockentity.build.mio_icif_storage_box_entity;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * A storage box: nine columns, six rows at a time. The slots stand on the box itself and not on an item handler, because a
 * stack of coins may hold up to 9,999 there ({@code LargeStackContainer}).
 */
public class StorageBoxMenu extends MachineMenu<mio_icif_storage_box_entity> {
    private static final int COLUMNS = 9, SHOWN_ROWS = 6;
    private final int size;
    private int firstRow;

    public StorageBoxMenu(int id, Inventory inventory, int size) { this(id, inventory, null, size); }
    public StorageBoxMenu(int id, Inventory inventory, mio_icif_storage_box_entity box) { this(id, inventory, box, box.getContainerSize()); }

    private StorageBoxMenu(int id, Inventory inventory, @Nullable mio_icif_storage_box_entity box, int size) {
        super(type(size), id, inventory, box);
        this.size = size;
        Container container = box == null ? new SimpleContainer(size) : box;
        for (int i = 0; i < size; i++) {
            int row = i / COLUMNS;
            addSlot(new Slot(container, i, 8 + i % COLUMNS * 18, 18 + row * 18) {
                @Override public boolean mayPlace(ItemStack stack) { return mio_icif_storage_box_entity.acceptsStack(stack); }
                @Override public boolean isActive() { return row >= firstRow && row < firstRow + SHOWN_ROWS; }
            });
        }
        int y = 31 + Math.min(getTotalRows(), SHOWN_ROWS) * 18;
        player(inventory, y, y + 58);
        container.startOpen(inventory.player);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (blockEntity != null) blockEntity.stopOpen(player);
    }

    private static MenuType<StorageBoxMenu> type(int size) {
        return (switch (size) {
            case 45 -> mio_icif_menus.STORAGE_BOX_MENU_45;
            case 63 -> mio_icif_menus.STORAGE_BOX_MENU_63;
            case 84 -> mio_icif_menus.STORAGE_BOX_MENU_84;
            case 126 -> mio_icif_menus.STORAGE_BOX_MENU_126;
            default -> mio_icif_menus.STORAGE_BOX_MENU_27;
        }).get();
    }

    /** Scrolls: {@code first} is the row at the top. */
    public void updateSlotPositions(int first) {
        firstRow = first;
        for (int i = 0; i < size; i++) slots.get(i).y = 18 + (i / COLUMNS - first) * 18;
    }

    public int getTotalRows() { return Mth.positiveCeilDiv(size, COLUMNS); }
}
