package com.miophas.singularity_iteration.common.suit;

import com.miophas.singularity_iteration.common.menu.base.ElectricMenu;
import com.miophas.singularity_iteration.common.suit.core.LegacyArmor;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** The Universal Suit Modification Station: a suit piece, a unit and the list of the installed ones (LP bar for nano pieces). */
public class QuantumModStationMenu extends ElectricMenu<QuantumModStationBlockEntity> {

    public static final int GUI_WIDTH = 176, GUI_HEIGHT = 206, SUIT_X = 30, SUIT_Y = 22, UNIT_X = 30, UNIT_Y = 72, BATTERY_X = 8, BATTERY_Y = 92;
    /** Unit list panel. */
    public static final int LIST_X = 60, LIST_Y = 18, LIST_W = 108, LIST_H = 92, ROW_H = 14, LIST_TOP = 14;
    /** Button n removes the n-th installed unit, this one the frame core (0.1.9.0). */
    public static final int CORE_BUTTON = 99;

    public final Value installProgress = value(QuantumModStationBlockEntity::installProgress);
    private final Value state = value(m -> m.status().ordinal());
    private ItemStack unitsOf;
    private long unitsAt;
    private List<UnitRef> units = List.of();

    public QuantumModStationMenu(int id, Inventory inventory, FriendlyByteBuf opened) { this(id, inventory, (QuantumModStationBlockEntity) null); }

    public QuantumModStationMenu(int id, Inventory inventory, @Nullable QuantumModStationBlockEntity machine) {
        super(SuitRegistry.STATION_MENU.get(), id, inventory, machine, QuantumModStationBlockEntity.SLOT_COUNT);
        battery(QuantumModStationBlockEntity.BATTERY_SLOT, BATTERY_X, BATTERY_Y);
        addSlot(new MachineSlot(QuantumModStationBlockEntity.SUIT_SLOT, SUIT_X, SUIT_Y, 1, stack -> SuitModules.isSuitPiece(stack) || LegacyArmor.isLegacy(stack))
            .setBackground(InventoryMenu.BLOCK_ATLAS, InventoryMenu.EMPTY_ARMOR_SLOT_CHESTPLATE));
        // 0.1.11.203: the block entity's own rule, so the Living Nano Lining goes in as well
        slot(QuantumModStationBlockEntity.MODULE_SLOT, UNIT_X, UNIT_Y, QuantumModStationBlockEntity::acceptsInModuleSlot);
        player(inventory, 124, 182);
    }

    public QuantumModStationBlockEntity.Status status() {
        QuantumModStationBlockEntity.Status[] values = QuantumModStationBlockEntity.Status.values();
        return values[Math.floorMod(state.get(), values.length)];
    }

    public ItemStack suit() { return getSlot(1).getItem(); }
    public ItemStack unit() { return getSlot(2).getItem(); }

    /** 0.1.8.0: built-in and registered addon units, in install order (the removal buttons use this index). */
    public List<UnitRef> installed() {
        // 0.1.11.299: read once a tick for the same stack (the screen asked several times a frame)
        ItemStack suit = suit();
        long now = Util.getMillis() / 50;
        if (suit != unitsOf || now != unitsAt) {
            unitsOf = suit;
            unitsAt = now;
            units = SuitModules.installed(suit).units();
        }
        return units;
    }

    @Override
    protected boolean pressed(QuantumModStationBlockEntity station, Player player, int button) {
        return button == CORE_BUTTON ? station.removeCore(player) : station.removeUnit(button, player);
    }
}
