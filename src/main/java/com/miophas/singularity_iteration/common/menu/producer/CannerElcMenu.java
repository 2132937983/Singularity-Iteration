package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.machine.canner.CannerBlockEntity;
import com.miophas.singularity_iteration.common.machine.canner.CannerMode;
import com.miophas.singularity_iteration.common.machine.canner.CannerRecipes;
import com.miophas.singularity_iteration.common.menu.base.ProcessingMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

/** The canner. The last two slots of its inventory are for fluids and have no place in the screen. */
public class CannerElcMenu extends ProcessingMenu<CannerBlockEntity> {
    public static final int INPUT_SLOT = 0, MATERIAL_SLOT = 2, BATTERY_SLOT = 3;
    public static final int BUTTON_SWITCH_MODE = 0, BUTTON_SWAP_TANKS = 1, BUTTON_CLEAR_INPUT = 2, BUTTON_CLEAR_OUTPUT = 3;
    /** 0.1.11.175: in the drawing: the material in the hopper on top, the can under the filler, the output after the arrow. */
    public static final int MATERIAL_X = 80, MATERIAL_Y = 20, CAN_X = 80, CAN_Y = 54, OUTPUT_X = 126, OUTPUT_Y = 55;

    public final Value inputFluidAmount = value(m -> m.getInputFluid().getAmount()), inputFluidCapacity = value(m -> CannerBlockEntity.FLUID_CAPACITY),
        outputFluidAmount = value(m -> m.getOutputFluid().getAmount()), outputFluidCapacity = value(m -> CannerBlockEntity.FLUID_CAPACITY),
        mode = value(CannerBlockEntity::getModeId), power = power(), energyPermille = energyPermille();
    private final Value inputFluidType = value(m -> CannerBlockEntity.fluidId(m.getInputFluid())), outputFluidType = value(m -> CannerBlockEntity.fluidId(m.getOutputFluid()));
    private final Level level;

    public CannerElcMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public CannerElcMenu(int id, Inventory inventory, @Nullable CannerBlockEntity machine) {
        super(mio_icif_menus.CANNER_ELC_MENU_TYPE.get(), id, inventory, machine, 10, CannerBlockEntity::processStatus);
        level = inventory.player.level();
        slot(INPUT_SLOT, CAN_X, CAN_Y, stack -> !isBattery(stack) && !isUpgrade(stack) && CannerRecipes.acceptsInput(level, mode(), stack));
        output(1, OUTPUT_X, OUTPUT_Y);
        slot(MATERIAL_SLOT, MATERIAL_X, MATERIAL_Y, stack ->
            CannerRecipes.acceptsMaterial(level, mode(), items.getStackInSlot(INPUT_SLOT), stack));
        battery(BATTERY_SLOT);
        upgrades(4, 4);
        player(inventory);
    }

    private CannerMode mode() { return blockEntity != null ? blockEntity.getMode() : CannerMode.fromId(mode.get()); }

    public FluidStack getInputFluid() { return blockEntity != null ? blockEntity.getInputFluid() : fluid(inputFluidType, inputFluidAmount); }
    public FluidStack getOutputFluid() { return blockEntity != null ? blockEntity.getOutputFluid() : fluid(outputFluidType, outputFluidAmount); }

    private static FluidStack fluid(Value type, Value amount) {
        return type.get() < 0 ? FluidStack.EMPTY : new FluidStack(BuiltInRegistries.FLUID.byId(type.get()), amount.get());
    }

    /** The setting of {@link #stepped}: the mode. */
    public static final int MODE = 0;

    @Override
    protected boolean stepped(CannerBlockEntity machine, Player player, int setting, int by) {
        if (setting != MODE) return false;
        machine.setMode(Math.floorMod(machine.getModeId() + by, CannerMode.values().length));
        return true;
    }

    @Override
    protected boolean pressed(CannerBlockEntity machine, Player player, int button) {
        switch (button) {
            case BUTTON_SWITCH_MODE -> machine.nextMode();
            case BUTTON_SWAP_TANKS -> machine.swapFluids();
            case BUTTON_CLEAR_INPUT -> machine.clearFluidTank(true);
            case BUTTON_CLEAR_OUTPUT -> machine.clearFluidTank(false);
            default -> { return false; }
        }
        return true;
    }
}
