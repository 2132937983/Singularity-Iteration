package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_canner_elc;
import com.miophas.singularity_iteration.common.menu.base.ProcessingMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

/** The canner. The last two slots of its inventory are for fluids and have no place in the screen. */
public class CannerElcMenu extends ProcessingMenu<mio_icif_canner_elc> {
    public static final int INPUT_SLOT = 0, MATERIAL_SLOT = 2, BATTERY_SLOT = 3;
    public static final int BUTTON_SWITCH_MODE = 0, BUTTON_SWAP_TANKS = 1, BUTTON_CLEAR_INPUT = 2, BUTTON_CLEAR_OUTPUT = 3;
    /** 0.1.11.175: in the drawing: the material in the hopper on top, the can under the filler, the output after the arrow. */
    public static final int MATERIAL_X = 80, MATERIAL_Y = 20, CAN_X = 80, CAN_Y = 54, OUTPUT_X = 126, OUTPUT_Y = 55;

    public final Value inputFluidAmount = value(mio_icif_canner_elc::getInputFluidAmount), inputFluidCapacity = value(mio_icif_canner_elc::getInputFluidCapacity),
        outputFluidAmount = value(mio_icif_canner_elc::getOutputFluidAmount), outputFluidCapacity = value(mio_icif_canner_elc::getOutputFluidCapacity),
        mode = value(mio_icif_canner_elc::getModeId), power = power(), energyPermille = energyPermille();
    private final Value inputFluidType = value(mio_icif_canner_elc::getInputFluidTypeId), outputFluidType = value(mio_icif_canner_elc::getOutputFluidTypeId);
    private final Level level;

    public CannerElcMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public CannerElcMenu(int id, Inventory inventory, @Nullable mio_icif_canner_elc machine) {
        super(mio_icif_menus.CANNER_ELC_MENU_TYPE.get(), id, inventory, machine, 10, mio_icif_canner_elc::processStatus);
        level = inventory.player.level();
        slot(INPUT_SLOT, CAN_X, CAN_Y, stack -> !isBattery(stack) && !isUpgrade(stack) && mio_icif_canner_elc.acceptsCannerInput(level, mode(), stack));
        output(1, OUTPUT_X, OUTPUT_Y);
        slot(MATERIAL_SLOT, MATERIAL_X, MATERIAL_Y, stack ->
            mio_icif_canner_elc.acceptsCannerMaterial(level, mode(), getInputFluid(), items.getStackInSlot(INPUT_SLOT), stack));
        battery(BATTERY_SLOT);
        upgrades(4, 4);
        player(inventory);
    }

    private mio_icif_canner_elc.Mode mode() { return blockEntity != null ? blockEntity.getMode() : mio_icif_canner_elc.Mode.fromId(mode.get()); }

    public FluidStack getInputFluid() { return blockEntity != null ? blockEntity.getInputFluid() : fluid(inputFluidType, inputFluidAmount); }
    public FluidStack getOutputFluid() { return blockEntity != null ? blockEntity.getOutputFluid() : fluid(outputFluidType, outputFluidAmount); }

    private static FluidStack fluid(Value type, Value amount) {
        return type.get() < 0 ? FluidStack.EMPTY : new FluidStack(BuiltInRegistries.FLUID.byId(type.get()), amount.get());
    }

    @Override
    protected boolean pressed(mio_icif_canner_elc machine, Player player, int button) {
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
