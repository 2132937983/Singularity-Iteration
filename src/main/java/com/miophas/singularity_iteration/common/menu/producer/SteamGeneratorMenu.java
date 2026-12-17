package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_steam_generator;
import com.miophas.singularity_iteration.common.menu.base.mio_icif_machine_menu;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

@SuppressWarnings({"null"}) public class SteamGeneratorMenu extends mio_icif_machine_menu {

    public SteamGeneratorMenu(int containerId, Inventory playerInventory) {
        this(containerId, playerInventory, null, null);
    }

    public SteamGeneratorMenu(int containerId, Inventory playerInventory, @Nullable IItemHandler itemHandler) {
        this(containerId, playerInventory, itemHandler, null);
    }

    public SteamGeneratorMenu(int containerId, Inventory playerInventory, @Nullable IItemHandler itemHandler, @Nullable ContainerData data) {
        super(mio_icif_menus.STEAM_GENERATOR_MENU_TYPE.get(), containerId, 0, playerInventory, itemHandler, data, 13);
    }

    public SteamGeneratorMenu(int containerId, Inventory playerInventory, @Nullable mio_icif_steam_generator blockEntity) {
        this(containerId, playerInventory,
              blockEntity != null ? blockEntity.getItemHandler() : null,
              blockEntity != null ? blockEntity.getContainerData() : null, blockEntity);
    }

    public SteamGeneratorMenu(int containerId, Inventory playerInventory, @Nullable IItemHandler itemHandler,
                              @Nullable ContainerData data, @Nullable mio_icif_steam_generator blockEntity) {
        super(mio_icif_menus.STEAM_GENERATOR_MENU_TYPE.get(), containerId, 0, playerInventory,
              itemHandler, data, 13, blockEntity);
    }

    @Override
    protected void addMachineSlots() {}

    // The GUI height is 220. The player inventory position follows the original IC2 logic.
    // Inventory Y = 220 - 82 = 138, hotbar Y = 220 - 24 = 196

    @Override
    protected boolean shouldAddPlayerInventory() { return true; }   // 0.1.11.16: the mimic screen shows it

    @Override
    protected int getDataSlotCount() { return 13; }

    public int getWaterAmount() { return data.get(0); }
    public int getWaterCapacity() { return data.get(1); }
    public int getCalcification() { return data.get(2); }
    public int getMaxCalcification() { return data.get(3); }
    public int getLastHeatInput() { return data.get(4); }
    public float getSystemHeatFloat() { return data.get(5) / 10.0F; }
    public int getPressure() { return data.get(6); }
    public int getInputMB() { return data.get(7); }
    public int getOutputMB() { return data.get(8); }
    public int getGaugeHeatScaled76() { return data.get(9); }
    public int getGaugeCalcificationScaled58() { return data.get(10); }

    /** 水槽内实际流体的注册表 ID（0 = 空），供 GUI 渲染真实流体材质。 */
    public int getWaterFluidId() { return data.get(12); }

    @Override
    public void broadcastChanges() {
        if (blockEntity instanceof mio_icif_steam_generator generator) {
            setSyncData(0, generator.getWaterTank().getFluidAmount());
            setSyncData(1, generator.getWaterTank().getCapacity());
            setSyncData(2, generator.getCalcification());
            setSyncData(3, generator.getMaxCalcification());
            setSyncData(4, (int) generator.getLastHeatInput());
            setSyncData(5, Math.round(generator.getSystemHeat() * 10.0F));
            setSyncData(6, generator.getPressure());
            setSyncData(7, generator.getInputMB());
            setSyncData(8, generator.getOutputMB());
            setSyncData(9, generator.gaugeHeatScaled(76));
            setSyncData(10, generator.gaugeCalcificationScaled(58));
            setSyncData(11, generator.getOutputTypeOrdinal());
            setSyncData(12, generator.getWaterTank().isEmpty() ? 0
                : net.minecraft.core.registries.BuiltInRegistries.FLUID.getId(generator.getWaterTank().getFluid().getFluid()));
        }
        // 0.1.11.369: send after the values are written, so the screen gets this tick's values, not last tick's.
        super.broadcastChanges();
    }

    public String getOutputFluidTranslationKey() {
        // 0.1.11.16: from the synced data (the client block entity does not know it)
        return switch (data.get(11)) {
            case 1 -> "gui.mio_icif.steam_generator.output.water";
            case 2 -> "gui.mio_icif.steam_generator.output.destiwater";
            case 3 -> "gui.mio_icif.steam_generator.output.steam";
            case 4 -> "gui.mio_icif.steam_generator.output.hotsteam";
            default -> "";
        };
    }

    @Override
    public mio_icif_steam_generator getBlockEntity() {
        return this.blockEntity instanceof mio_icif_steam_generator be ? be : null;
    }

    public float getCalcificationPercent() {
        if (getMaxCalcification() <= 0) return 0;
        return Math.round(getCalcification() * 100.0F / getMaxCalcification() * 100.0F) / 100.0F;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (blockEntity instanceof mio_icif_steam_generator generator) {
            generator.onButtonEvent(id);
            return true;
        }
        return false;
    }

    /** 0.1.10.6: index 0 of the synced data is not a progress. */
    @Override protected int progressDataIndex() { return -1; }

    // 0.1.11.16: the 248 x 204 mimic screen
    @Override
    protected int getPlayerInventoryY() { return 162; }   // 0.1.11.121: under the readout window

    @Override
    protected int getPlayerHotbarY() { return 220; }

    @Override
    protected void addPlayerInventory(net.minecraft.world.entity.player.Inventory playerInventory, int startY, int hotbarY) {
        for (int i = 0; i < 3; ++i) for (int j = 0; j < 9; ++j)
            this.addSlot(new net.minecraft.world.inventory.Slot(playerInventory, j + i * 9 + 9, 8 + j * 18, startY + i * 18));
        for (int i = 0; i < 9; ++i) this.addSlot(new net.minecraft.world.inventory.Slot(playerInventory, i, 8 + i * 18, hotbarY));
    }
}
