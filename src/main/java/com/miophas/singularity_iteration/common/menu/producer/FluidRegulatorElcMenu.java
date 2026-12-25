package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_fluid_regulator_elc;
import com.miophas.singularity_iteration.common.menu.base.ElectricMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.capabilities.Capabilities;
import org.jetbrains.annotations.Nullable;
import net.minecraft.world.entity.player.Player;

/** The fluid regulator. */
public class FluidRegulatorElcMenu extends ElectricMenu<mio_icif_fluid_regulator_elc> {

    /** The mB it passes on, a second (mode 0) or a tick (mode 1). */
    public final Value outputmb = value(mio_icif_fluid_regulator_elc::getOutputmb), mode = value(mio_icif_fluid_regulator_elc::getMode);
    public final Tank fluid = tank(mio_icif_fluid_regulator_elc::getFluidTank);

    public FluidRegulatorElcMenu(int id, Inventory inventory, FriendlyByteBuf opened) {
        this(id, inventory, (mio_icif_fluid_regulator_elc) null);
        blockPos = opened.readBlockPos();
    }

    public FluidRegulatorElcMenu(int id, Inventory inventory, @Nullable mio_icif_fluid_regulator_elc machine) {
        super(mio_icif_menus.FLUID_REGULATOR_ELC_MENU_TYPE.get(), id, inventory, machine, 3);
        battery(0, 8, 57);
        slot(1, 58, 53, stack -> stack.getCapability(Capabilities.FluidHandler.ITEM) != null);
        output(2, 58, 71);
        player(inventory, 102, 160);
    }

    /** The steps of the digit buttons. */
    public static final int[] STEPS = {1000, 100, 10, 1};
    /** Buttons: a second, a tick, then for each step up and down. */
    public static final int PER_SECOND = 0, PER_TICK = 1, FIRST_STEP = 2;

    /** 0: the rate. */
    @Override
    protected boolean stepped(mio_icif_fluid_regulator_elc machine, Player player, int setting, int by) {
        if (setting != 0 || by > 1000) return false;   // above, onNetworkEvent reads a mode
        machine.onNetworkEvent(by);
        return true;
    }

    /** 0.1.11.408: the mode and the rate (they were packets of their own). */
    @Override
    protected boolean pressed(mio_icif_fluid_regulator_elc machine, Player player, int button) {
        if (button == PER_SECOND || button == PER_TICK) machine.onNetworkEvent(button == PER_TICK ? 1001 : 1002);
        else if (button >= FIRST_STEP && button < FIRST_STEP + 2 * STEPS.length) {
            int step = STEPS[(button - FIRST_STEP) / 2];
            machine.onNetworkEvent((button - FIRST_STEP) % 2 == 0 ? step : -step);
        } else return false;
        return true;
    }
}
