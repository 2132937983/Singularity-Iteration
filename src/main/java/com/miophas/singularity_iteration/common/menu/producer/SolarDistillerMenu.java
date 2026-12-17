package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_solar_distiller;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

/** The solar distiller (0.1.11.266: the whole group it works with). */
public class SolarDistillerMenu extends MachineMenu<mio_icif_solar_distiller> {

    public static final int GUI_WIDTH = 176, GUI_HEIGHT = 240;
    /** The map of the group: two bits a cell. */
    public static final int MAP_W = 16, MAP_H = 6, MAP_WORDS = MAP_W * MAP_H / 8;

    public final Value working = flag(mio_icif_solar_distiller::isWorking), progress = value(mio_icif_solar_distiller::getProgress), reason = value(mio_icif_solar_distiller::getReason);
    private final Value groupSize = value(mio_icif_solar_distiller::getGroupSize);
    public final Value groupWorking = value(mio_icif_solar_distiller::getGroupWorking),
        groupWater = value(mio_icif_solar_distiller::getGroupWater), groupWaterRoom = value(mio_icif_solar_distiller::getGroupWaterCapacity),
        groupDistilled = value(mio_icif_solar_distiller::getGroupDistilled), groupDistilledRoom = value(mio_icif_solar_distiller::getGroupDistilledCapacity);
    /** The cell of the map this distiller is in. */
    public final Value selfCell = value(m -> m.map()[0]);
    private final Value[] map = new Value[MAP_WORDS];

    public SolarDistillerMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public SolarDistillerMenu(int id, Inventory inventory, @Nullable mio_icif_solar_distiller machine) {
        super(mio_icif_menus.SOLAR_DISTILLER_MENU_TYPE.get(), id, inventory, machine, machine == null ? null : machine.getItemHandler(), 6);
        for (int i = 0; i < MAP_WORDS; i++) {
            int word = i + 1;
            map[i] = value(m -> m.map()[word]);
        }
        input(0, 8, 18);
        input(1, 152, 18);
        output(2, 8, 38);
        output(3, 152, 38);
        upgrades(4, 2);
        player(inventory, 160, 218);
    }

    public int getGroupSize() { return Math.max(1, groupSize.get()); }

    /** 0 nothing, else what the cell of the map shows. */
    public int getCell(int x, int y) {
        if (x < 0 || y < 0 || x >= MAP_W || y >= MAP_H) return 0;
        int i = x + MAP_W * y;
        return map[i / 8].get() >>> (2 * (i % 8)) & 3;
    }
}
