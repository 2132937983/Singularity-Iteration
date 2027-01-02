// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.menu.wiring;

import com.miophas.singularity_iteration.common.machine.substation.Substation;
import com.miophas.singularity_iteration.common.machine.substation.SubstationBlockEntity;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import com.miophas.singularity_iteration.core.api.energy.grid.LoadPriority;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/** 0.1.11.477: a substation: its bus, and a row for the line of each cabinet with its priority and its switch. */
public class SubstationMenu extends MachineMenu<SubstationBlockEntity> {
    public static final int PRIORITY = 0, SWITCH = Substation.MOST;
    private static final int ROW = 3, FAR = 31;

    public final Value count = value(m -> cabinets(m).size());
    /** How full the bus is, in thousandths, and what it holds. */
    public final Value level = value(m -> (long) (m.level() * 1000));
    public final Wide stored = wide(m -> m.station() == null ? 0 : (long) m.station().stored());
    private final Values rows = values(Substation.MOST * ROW, SubstationMenu::read);

    public SubstationMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public SubstationMenu(int id, Inventory inventory, @Nullable SubstationBlockEntity machine) {
        super(mio_icif_menus.SUBSTATION_MENU_TYPE.get(), id, inventory, machine);
    }

    private static List<SubstationBlockEntity> cabinets(SubstationBlockEntity of) { return of.station() == null ? List.of(of) : of.station().cabinets(); }

    private static int[] read(SubstationBlockEntity at) {
        int[] out = new int[Substation.MOST * ROW];
        int i = 0;
        for (var cabinet : cabinets(at)) {
            int voltage = 63 - Long.numberOfLeadingZeros(cabinet.line().packet());
            BlockPos d = cabinet.getBlockPos().subtract(at.getBlockPos());
            out[i] = (int) Math.clamp(Math.round(cabinet.flow()), -Integer.MAX_VALUE, Integer.MAX_VALUE);
            out[i + 1] = voltage | cabinet.priority() << 5 | cabinet.front().ordinal() << 7 | cabinet.memory().modules() << 10
                | (cabinet.isRemotelyDisabled() ? 1 << 16 : 0) | (cabinet.signal() ? 1 << 17 : 0) | (cabinet.line().id() != -1 ? 1 << 18 : 0) | (cabinet == at ? 1 << 19 : 0);
            out[i + 2] = d.getX() + FAR | d.getY() + FAR << 6 | d.getZ() + FAR << 12;
            i += ROW;
        }
        return out;
    }

    /** One cabinet, as the screen shows it. {@code flow}: what its line gets a tick, negative for what it gives. */
    public record Row(int flow, long packet, int priority, Direction front, int modules, boolean off, boolean signal, boolean connected, boolean self, BlockPos offset) {
        public boolean open() { return !off && !signal && connected; }
    }

    public Row row(int i) {
        int a = rows.get(i * ROW + 1), b = rows.get(i * ROW + 2);
        return new Row(rows.get(i * ROW), 1L << (a & 31), a >> 5 & 3, Direction.from3DDataValue(a >> 7 & 7), a >> 10 & 63, (a >> 16 & 1) != 0, (a >> 17 & 1) != 0,
            (a >> 18 & 1) != 0, (a >> 19 & 1) != 0, new BlockPos((b & 63) - FAR, (b >> 6 & 63) - FAR, (b >> 12 & 63) - FAR));
    }

    @Override
    protected boolean stepped(SubstationBlockEntity machine, Player player, int setting, int by) {
        var all = cabinets(machine);
        int i = setting % Substation.MOST;
        if (setting >= 2 * Substation.MOST || i >= all.size()) return false;
        var cabinet = all.get(i);
        if (setting >= SWITCH) cabinet.setRemotelyDisabled(!cabinet.isRemotelyDisabled());
        else cabinet.setLoadPriority(LoadPriority.values()[Math.floorMod(cabinet.loadPriority().ordinal() + by, LoadPriority.values().length)]);
        return true;
    }
}
