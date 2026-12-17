package com.miophas.singularity_iteration.common.machine.processing;

import com.miophas.singularity_iteration.common.menu.MergedSlots;
import com.miophas.singularity_iteration.common.menu.base.ProcessingMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/** The electric furnace. Taking the output, the button and closing the screen give the banked experience. */
public class ElectricFurnaceMenu extends ProcessingMenu<ElectricFurnaceBlockEntity> {
    public static final int BUTTON_COLLECT_XP = 0;

    public final Value storedXpTenths = value(m -> (long) (m.getStoredExperience() * 10));
    /** The chamber's temperature and the one the item needs, °C. */
    public final Value temperature = value(m -> Math.round(m.temperature())), requiredTemperature = value(m -> Math.round(m.requiredTemperature()));

    public ElectricFurnaceMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public ElectricFurnaceMenu(int id, Inventory inventory, @Nullable ElectricFurnaceBlockEntity machine) {
        super(mio_icif_menus.FURNACE_ELC_MENU_TYPE.get(), id, inventory, machine, 7, ElectricFurnaceBlockEntity::processStatus);
        input(0, MergedSlots.Oven.IN_X, MergedSlots.Oven.IN_Y);
        battery(1);
        output(2, MergedSlots.Oven.OUT_X, MergedSlots.Oven.OUT_Y, this::collect);
        upgrades(3, 4);
        player(inventory);
    }

    private void collect(Player player) {
        if (blockEntity != null && player instanceof ServerPlayer server) blockEntity.collectExperience(server);
    }

    @Override
    protected boolean pressed(ElectricFurnaceBlockEntity machine, Player player, int button) {
        if (button != BUTTON_COLLECT_XP) return false;
        collect(player);
        return true;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (blockEntity != null && player instanceof ServerPlayer server) blockEntity.awardUsedRecipesAndPopExperience(server);
    }
}
