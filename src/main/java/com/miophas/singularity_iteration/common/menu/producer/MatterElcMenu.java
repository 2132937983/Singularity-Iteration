package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_matter_elc;
import com.miophas.singularity_iteration.common.menu.base.mio_icif_machine_menu;
import com.miophas.singularity_iteration.common.item.normal.mio_icif_normal;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_resources;
import net.minecraft.world.entity.player.Inventory;
import com.miophas.singularity_iteration.core.runtime.processing.PatternMenuData;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;

/**
 * UU物质生成机的容器菜单 - 对齐原版IC2
 * 
 * 0.1.11.265: the machine chamber, 176 x 240. Slots: 0 amplifier (9, 18), 1 output (150, 66), 2 empty cell or bucket (150, 18),
 * 3-6 upgrades in the side dock.
 */
@SuppressWarnings({"null"}) 
public class MatterElcMenu extends mio_icif_machine_menu {

    public static final int AMPLIFIER_SLOT = 0;      // 增幅器槽（废料槽）
    public static final int OUTPUT_SLOT = 1;         // 输出槽
    public static final int CONTAINER_SLOT = 2;      // 容器槽（空单元输入）
    public static final int UPGRADE_SLOT_START = 3;  // 升级槽起始
    public static final int UPGRADE_SLOT_COUNT = 4;  // 升级槽数量
    public static final int SLOT_COUNT = 7;          // 总槽位数

    // 槽位位置（对齐原版IC2）
    public static final int AMPLIFIER_X = 9;
    public static final int AMPLIFIER_Y = 18;
    public static final int OUTPUT_X = 150;
    public static final int OUTPUT_Y = 66;
    public static final int CONTAINER_X = 150;
    public static final int CONTAINER_Y = 18;
    private static final int UPGRADE_X = 152;
    private static final int UPGRADE_START_Y = 8;

    /**
     * 0.1.11.265: menu data in 16-bit words, low word first. Vanilla syncs menu data as shorts, so the old single values
     * (the work toward a millibucket goes up to 1,000,000 EU) showed wrong.
     */
    public static final int WORK = 0, STORED = 4, CREDIT = 8, INPUT = 12, FLUID = 16, CAPACITY = 18, STATE = 20, DATA_COUNT = 21;
    /** Bits of {@link #STATE}. */
    public static final int WORKING = 1, AMPLIFYING = 2, STOPPED = 4, FULL = 8;

    public static final int GUI_WIDTH = 176, GUI_HEIGHT = 240;

    public MatterElcMenu(int containerId, Inventory playerInventory) {
        this(containerId, playerInventory, null, null);
    }

    public MatterElcMenu(int containerId, Inventory playerInventory, @Nullable IItemHandler itemHandler) {
        this(containerId, playerInventory, itemHandler, null);
    }

    public MatterElcMenu(int containerId, Inventory playerInventory, @Nullable IItemHandler itemHandler, @Nullable ContainerData data) {
        super(mio_icif_menus.MATTER_ELC_MENU_TYPE.get(), containerId, SLOT_COUNT, playerInventory, itemHandler, data, DATA_COUNT);
    }

    public MatterElcMenu(int containerId, Inventory playerInventory, @Nullable mio_icif_matter_elc blockEntity) {
        super(mio_icif_menus.MATTER_ELC_MENU_TYPE.get(), containerId, SLOT_COUNT, playerInventory,
              blockEntity != null ? blockEntity.getItemHandler() : null,
              blockEntity != null ? blockEntity.getContainerData() : null, DATA_COUNT, blockEntity);
    }

    // 0.1.11.265: 176 x 240, the player inventory from y 160 as on the other calm screens
    @Override
    protected int getPlayerInventoryY() { return 160; }

    @Override
    protected int getPlayerHotbarY() { return 218; }

    @Override
    protected void addMachineSlots() {
        // 增幅器槽（废料槽）- (72, 40)
        this.addSlot(new SlotItemHandler(itemHandler, AMPLIFIER_SLOT, AMPLIFIER_X, AMPLIFIER_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(mio_icif_normal.SCRAP.get()) || stack.is(mio_icif_normal.SCRAPBOX.get()) || stack.is(mio_icif_resources.THORIUM_SCRAP.get());
            }
        });

        // 输出槽 - (125, 59)
        this.addSlot(new SlotItemHandler(itemHandler, OUTPUT_SLOT, OUTPUT_X, OUTPUT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });

        // 容器槽（空单元输入）- (125, 23)
        this.addSlot(new SlotItemHandler(itemHandler, CONTAINER_SLOT, CONTAINER_X, CONTAINER_Y));

        // 4个升级槽 - (152, 8 + i * 18)
        for (int i = 0; i < UPGRADE_SLOT_COUNT; i++) {
            this.addUpgradeSlot(UPGRADE_SLOT_START + i, UPGRADE_X, UPGRADE_START_Y + i * 18);
        }
    }

    private long read(int first, int words) { return PatternMenuData.read(this.data, first, words); }

    /** The EU paid toward the next millibucket (amplified EU counts six times). */
    public long getWork() { return read(WORK, 4); }
    /** The EU in its buffer, not yet used. */
    public long getStored() { return read(STORED, 4); }
    /** The amplifier credit left: this much EU counts {@link mio_icif_matter_elc#AMPLIFIER_MULTIPLIER} times. */
    public long getCredit() { return read(CREDIT, 4); }
    /** The whole EU it took in the last tick. */
    public long getInput() { return read(INPUT, 4); }
    public int getFluidAmount() { return (int) read(FLUID, 2); }
    public int getFluidCapacity() { return (int) read(CAPACITY, 2); }
    public int getState() { return this.data.get(STATE) & 0xFFFF; }
    public boolean is(int bit) { return (getState() & bit) != 0; }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack itemstack = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack itemStack1 = slot.getItem();
            itemstack = itemStack1.copy();
            
            if (index < SLOT_COUNT) {
                // 从机器槽移动到玩家背包
                if (!this.moveItemStackTo(itemStack1, SLOT_COUNT, this.slots.size(), true)) {
                    return ItemStack.EMPTY;
                }
            } else {
                // 从玩家背包移动到机器槽
                if (this.slots.get(AMPLIFIER_SLOT).mayPlace(itemStack1)) {
                    // 废料/废料盒 -> 增幅器槽
                    if (!this.moveItemStackTo(itemStack1, AMPLIFIER_SLOT, AMPLIFIER_SLOT + 1, false)) {
                        return ItemStack.EMPTY;
                    }
                } else {
                    // 其他物品 -> 容器槽或升级槽
                    if (!this.moveItemStackTo(itemStack1, CONTAINER_SLOT, CONTAINER_SLOT + 1, false)) {
                        if (!this.moveItemStackTo(itemStack1, UPGRADE_SLOT_START, UPGRADE_SLOT_START + UPGRADE_SLOT_COUNT, false)) {
                            return ItemStack.EMPTY;
                        }
                    }
                }
            }
            
            if (itemStack1.isEmpty()) {
                slot.set(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
        }
        return itemstack;
    }
}