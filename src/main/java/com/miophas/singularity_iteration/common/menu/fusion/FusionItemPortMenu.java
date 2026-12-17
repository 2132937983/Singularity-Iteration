package com.miophas.singularity_iteration.common.menu.fusion;

import com.miophas.singularity_iteration.common.blockentity.fusion.FusionItemPortBlockEntity;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import com.miophas.singularity_iteration.common.blockentity.fusion.FusionItemPortBlockEntity.Kind;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.97: the fusion reactor's fuel injection port and disruption mitigation port. Each has its own menu type: the client
 * builds the slots before it knows the block.
 */
public class FusionItemPortMenu extends MachineMenu<FusionItemPortBlockEntity> {
    public static final int W = 176, H = 168, SLOT_Y = 30, INV_Y = 86, HOTBAR_Y = 144;
    private static final int[] FUEL_X = {14, 32, 70, 88, 126, 144}, COOLANT_X = {52, 70, 88, 106};

    private final Kind kind;
    private final Values values = values(3, FusionItemPortBlockEntity::screenValues);

    /** The client's fuel port menu. */
    public static FusionItemPortMenu fuel(int id, Inventory inventory) { return new FusionItemPortMenu(id, inventory, null, Kind.FUEL); }
    /** The client's mitigation port menu. */
    public static FusionItemPortMenu coolant(int id, Inventory inventory) { return new FusionItemPortMenu(id, inventory, null, Kind.COOLANT); }
    public FusionItemPortMenu(int id, Inventory inventory, FusionItemPortBlockEntity port) { this(id, inventory, port, port.kind()); }

    private FusionItemPortMenu(int id, Inventory inventory, @Nullable FusionItemPortBlockEntity port, Kind kind) {
        super((kind == Kind.FUEL ? mio_icif_menus.FUSION_FUEL_PORT_MENU_TYPE : mio_icif_menus.FUSION_COOLANT_PORT_MENU_TYPE).get(), id, inventory, port,
            FusionItemPortBlockEntity::getItems, kind.slots);
        this.kind = kind;
        for (int i = 0; i < kind.slots; i++) input(i, slotX(kind)[i], SLOT_Y);
        player(inventory, INV_Y, HOTBAR_Y);
    }

    /** The x of each port slot. */
    public static int[] slotX(Kind kind) { return (kind == Kind.FUEL ? FUEL_X : COOLANT_X).clone(); }

    public Kind kind() { return kind; }
    public boolean linked() { return values.get(0) != 0; }
    /** The controller's deuterium units (fuel port) or the coolant cells in its mitigation slot (mitigation port). */
    public int first() { return values.get(1); }
    /** The controller's tritium units (fuel port). */
    public int second() { return values.get(2); }
}
