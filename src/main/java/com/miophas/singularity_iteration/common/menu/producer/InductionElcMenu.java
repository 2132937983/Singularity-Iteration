package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_induction_elc;
import com.miophas.singularity_iteration.common.menu.MergedSlots;
import com.miophas.singularity_iteration.common.menu.base.ProcessingMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/** The induction furnace: two lanes. Taking an output, the button and closing the screen give the banked experience. */
public class InductionElcMenu extends ProcessingMenu<mio_icif_induction_elc> {
    public static final int INPUT_SLOT_1 = 0, INPUT_SLOT_2 = 1;
    public static final int BUTTON_COLLECT_XP = 0, BUTTON_HEAT_HOLD = 1;

    public final Value progress2 = value(mio_icif_induction_elc::getProgress2), maxProgress2 = value(mio_icif_induction_elc::getMaxProgress2);
    public final Value temperature = value(m -> Math.round(m.temperature())), powerNow = value(mio_icif_induction_elc::getCurrentEnergyCost),
        smeltRatePermille = value(m -> Math.round(m.smeltRate() * 1000)), secondsToFullHeat = value(m -> (m.ticksToFullHeat() + 19) / 20),
        storedXpTenths = value(m -> (long) (m.getStoredExperience() * 10));
    /** 0.1.9.1: the switch "hold heat", and whether a Thermal Retention Unit is installed. */
    public final Value heatHold = flag(mio_icif_induction_elc::heatHold), insulated = flag(mio_icif_induction_elc::thermalRetention);

    public InductionElcMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public InductionElcMenu(int id, Inventory inventory, @Nullable mio_icif_induction_elc machine) {
        super(mio_icif_menus.INDUCTION_ELC_MENU_TYPE.get(), id, inventory, machine, 7, mio_icif_induction_elc::processStatus,
            mio_icif_induction_elc::getProgress1, mio_icif_induction_elc::getMaxProgress1);
        input(INPUT_SLOT_1, MergedSlots.Induction.IN_A_X, MergedSlots.Induction.IN_Y);
        input(INPUT_SLOT_2, MergedSlots.Induction.IN_B_X, MergedSlots.Induction.IN_Y);
        battery(2);
        output(3, MergedSlots.Induction.OUT_X, MergedSlots.Induction.OUT_A_Y, this::collect);
        output(4, MergedSlots.Induction.OUT_X, MergedSlots.Induction.OUT_B_Y, this::collect);
        upgrades(5, 2);
        player(inventory);
    }

    /** 0.1.9.1: the Thermal Retention Unit goes into this furnace's upgrade slots. */
    @Override protected boolean acceptsThermalRetention() { return true; }

    private void collect(Player player) {
        if (blockEntity != null && player instanceof ServerPlayer server) blockEntity.collectExperience(server);
    }

    @Override
    protected boolean pressed(mio_icif_induction_elc machine, Player player, int button) {
        switch (button) {
            case BUTTON_HEAT_HOLD -> machine.toggleHeatHold();
            case BUTTON_COLLECT_XP -> collect(player);
            default -> { return false; }
        }
        return true;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        collect(player);
    }
}
