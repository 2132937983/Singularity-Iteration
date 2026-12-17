package com.miophas.singularity_iteration.common.menu.oilrig;

import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

@SuppressWarnings("null")
public class OilRigPanelMenu extends AbstractContainerMenu {

    public static final int DATA_DRILL_X = 0;
    public static final int DATA_DRILL_Y = 1;
    public static final int DATA_DRILL_Z = 2;
    public static final int DATA_CORE_STATE = 3;
    public static final int DATA_COUNT = 4;

    private final ContainerData data;
    /** The block this screen belongs to; null on the client. */
    private final @Nullable BlockEntity owner;

    public OilRigPanelMenu(int containerId, Inventory playerInventory) {
        this(containerId, playerInventory, new SimpleContainerData(DATA_COUNT), null);
    }

    public OilRigPanelMenu(int containerId, Inventory playerInventory, com.miophas.singularity_iteration.common.blockentity.oilrig.mio_icif_oil_rig_core_entity core) {
        this(containerId, playerInventory, readings(core::getDrillCoordinate, core::getCoreState), core);
    }

    public OilRigPanelMenu(int containerId, Inventory playerInventory, com.miophas.singularity_iteration.common.blockentity.oilrig.mio_icif_dimension_oil_rig_core_entity core) {
        this(containerId, playerInventory, readings(core::getDrillCoordinate, core::getCoreState), core);
    }

    public OilRigPanelMenu(int containerId, Inventory playerInventory, com.miophas.singularity_iteration.common.blockentity.oilrig.mio_icif_oil_rig_panel_entity panel) {
        this(containerId, playerInventory, readings(panel::getDrillCoord, panel::getCoreState), panel);
    }

    private OilRigPanelMenu(int containerId, Inventory playerInventory, ContainerData data, @Nullable BlockEntity owner) {
        super(mio_icif_menus.OIL_RIG_PANEL_MENU_TYPE.get(), containerId);
        this.data = data;
        this.owner = owner;
        addDataSlots(data);
        addPlayerInventorySlots(playerInventory);
    }

    private static ContainerData readings(Supplier<BlockPos> drill, IntSupplier state) {
        return new ContainerData() {
            @Override public int get(int index) {
                return switch (index) {
                    case DATA_DRILL_X -> drill.get().getX();
                    case DATA_DRILL_Y -> drill.get().getY();
                    case DATA_DRILL_Z -> drill.get().getZ();
                    case DATA_CORE_STATE -> state.getAsInt();
                    default -> 0;
                };
            }
            @Override public void set(int index, int value) { }
            @Override public int getCount() { return DATA_COUNT; }
        };
    }

    /**
     * 0.1.10.16: the drill coordinates are sent as full ints. Vanilla data slots are 16-bit, so a rig
     * more than 32767 blocks from the origin showed wrong coordinates on the panel.
     */
    @Override
    protected void addDataSlots(ContainerData data) {
        for (net.minecraft.world.inventory.DataSlot slot : com.miophas.singularity_iteration.common.menu.base.WideDataSlots.of(data)) addDataSlot(slot);
    }

    private void addPlayerInventorySlots(Inventory playerInventory) {
        for (int i = 0; i < 3; ++i) {
            for (int j = 0; j < 9; ++j) {
                this.addSlot(new Slot(playerInventory, j + i * 9 + 9, 8 + j * 18, 84 + i * 18));
            }
        }
        for (int i = 0; i < 9; ++i) {
            this.addSlot(new Slot(playerInventory, i, 8 + i * 18, 142));
        }
    }

    public int getDrillX() { return data.get(DATA_DRILL_X); }
    public int getDrillY() { return data.get(DATA_DRILL_Y); }
    public int getDrillZ() { return data.get(DATA_DRILL_Z); }
    public int getCoreState() { return data.get(DATA_CORE_STATE); }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return owner == null || Container.stillValidBlockEntity(owner, player);   // 0.1.11.385: it was valid everywhere
    }
}
