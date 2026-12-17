package com.miophas.singularity_iteration.common.builder;

import com.miophas.singularity_iteration.common.menu.base.ElectricMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/** The Blueprint Builder (0.1.8.0): its schematic, its battery and how far it is. */
public class BlueprintBuilderMenu extends ElectricMenu<BlueprintBuilderBlockEntity> {

    public static final int GUI_HEIGHT = 234, SCHEMATIC_X = 8, SCHEMATIC_Y = 20, BATTERY_X = 8, BATTERY_Y = 78;

    public final Value status = value(BlueprintBuilderBlockEntity::status), placed = value(BlueprintBuilderBlockEntity::placed),
        total = value(BlueprintBuilderBlockEntity::total), obstructed = value(BlueprintBuilderBlockEntity::obstructed),
        doneCount = value(BlueprintBuilderBlockEntity::doneCount), drones = value(BlueprintBuilderBlockEntity::activeDrones);
    public final Value rotation = value(BlueprintBuilderBlockEntity::rotation), mirror = value(BlueprintBuilderBlockEntity::mirror),
        fileIndex = value(BlueprintBuilderBlockEntity::fileIndex), source = value(BlueprintBuilderBlockEntity::source),
        preview = flag(BlueprintBuilderBlockEntity::preview);
    /** The offset by axis: x, y, z. */
    public final Values offset = values(3, BlueprintBuilderBlockEntity::offset);

    public BlueprintBuilderMenu(int id, Inventory inventory, FriendlyByteBuf opened) {
        this(id, inventory, (BlueprintBuilderBlockEntity) null);
        blockPos = opened.readBlockPos();
    }

    public BlueprintBuilderMenu(int id, Inventory inventory, @Nullable BlueprintBuilderBlockEntity machine) {
        super(BuilderRegistry.BUILDER_MENU.get(), id, inventory, machine, BlueprintBuilderBlockEntity.SLOT_COUNT);
        addSlot(new MachineSlot(BlueprintBuilderBlockEntity.SCHEMATIC_SLOT, SCHEMATIC_X, SCHEMATIC_Y, 1,
            stack -> BlueprintReader.isCreateSchematic(stack) && mayChange(inventory.player)) {
            @Override public boolean mayPickup(Player player) { return super.mayPickup(player) && mayChange(player); }
        });
        battery(BlueprintBuilderBlockEntity.BATTERY_SLOT, BATTERY_X, BATTERY_Y);
        player(inventory, 152, 210);
    }

    /** 0.1.11.383: a running builder reads the schematic in its slot again after a reload, so only who controls it may change it. */
    private boolean mayChange(Player player) { return blockEntity == null || blockEntity.mayAdjust(player); }
}
