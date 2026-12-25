package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.PumpSurvey;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_pump_elc;
import com.miophas.singularity_iteration.common.menu.base.ElectricMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import java.util.function.Function;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/** The pump. */
public class PumpElcMenu extends ElectricMenu<mio_icif_pump_elc> {

    public static final int GUI_WIDTH = 176, GUI_HEIGHT = 240;
    public static final int BATTERY_X = 10, BATTERY_Y = 92, CONTAINER_INPUT_X = 56, OUTPUT_X = 92, CONTAINER_Y = 86;

    /** The work paid for the next bucket, and the fluid in the tank. */
    public final Value progress = value(mio_icif_pump_elc::getPaidWork);
    public final Tank fluid = tank(mio_icif_pump_elc::getFluid, mio_icif_pump_elc::getFluidCapacity);
    public final Value mode = value(mio_icif_pump_elc::getMode), keepBuckets = value(mio_icif_pump_elc::getKeepBuckets),
        waterlogged = flag(mio_icif_pump_elc::includesWaterlogged), targetOffset = value(mio_icif_pump_elc::getTargetOffset);
    /** The survey: the sources found (-1: none yet), how many of the basin are full, the most there were, its fluid's id. */
    public final Value count = value(m -> m.getSurvey().hasResult() ? m.getSurvey().count() : -1), filled = value(m -> m.getSurvey().hasResult() ? m.getSurvey().filled() : 0),
        peak = value(mio_icif_pump_elc::getPeak), bodyFluid = value(mio_icif_pump_elc::surveyFluidId);
    /** The flags of the state line, the height of the source at work over the pump, the work a tick, and the two marked columns. */
    public final Value flags = value(mio_icif_pump_elc::currentFlags), lift = value(mio_icif_pump_elc::activeLift),
        progressPerTick = value(mio_icif_pump_elc::getWorkPerTick), columns = value(mio_icif_pump_elc::markedColumns);
    /** The cross-section: the lowest and the highest block of 32 columns, four bytes a number. */
    public final Value[] low = section(PumpSurvey::low), high = section(PumpSurvey::high);

    public PumpElcMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public PumpElcMenu(int id, Inventory inventory, @Nullable mio_icif_pump_elc machine) {
        super(mio_icif_menus.PUMP_ELC_MENU_TYPE.get(), id, inventory, machine, 7);
        battery(0, BATTERY_X, BATTERY_Y);
        upgrades(1, 4);
        input(5, CONTAINER_INPUT_X, CONTAINER_Y);
        output(6, OUTPUT_X, CONTAINER_Y);
        player(inventory, 160, 218);
    }

    private Value[] section(Function<PumpSurvey, byte[]> bytes) {
        Value[] section = new Value[PumpSurvey.COLUMNS / 4];
        for (int i = 0; i < section.length; i++) {
            int from = i * 4;
            section[i] = value(m -> {
                byte[] all = bytes.apply(m.getSurvey());
                int four = 0;
                for (int k = 0; k < 4; k++) four |= (all[from + k] & 0xFF) << (8 * k);
                return four;
            });
        }
        return section;
    }

    /** The settings of {@link #stepped}: the buckets it leaves in the pool, the height it fills to. */
    public static final int KEEP = 0, TARGET = 1;

    @Override
    protected boolean stepped(mio_icif_pump_elc machine, Player player, int setting, int by) {
        if (setting > TARGET) return false;
        int step = setting == KEEP ? 100 : 1;   // the machine's keys: 7, 5, 3 and 6, 4, 2 by 100, 10, 1; 8 and 9 by 1
        for (int left = Math.min(Math.abs(by), 10_000); left > 0; left -= step) {
            while (left < step) step /= 10;
            machine.handleButton(setting == TARGET ? by < 0 ? 8 : 9 : (step == 100 ? 6 : step == 10 ? 4 : 2) + (by < 0 ? 0 : 1));
        }
        return true;
    }

    @Override protected boolean pressed(mio_icif_pump_elc machine, Player player, int button) { return machine.handleButton(button); }
}
