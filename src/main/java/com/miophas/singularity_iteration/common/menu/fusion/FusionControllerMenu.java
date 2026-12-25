package com.miophas.singularity_iteration.common.menu.fusion;

import com.miophas.singularity_iteration.common.blockentity.fusion.FusionControllerBlockEntity;
import com.miophas.singularity_iteration.common.fusion.FusionBlanket;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import java.util.stream.IntStream;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.92: the fusion reactor controller: the blanket (nine columns of six, the first next to the plasma), the fuel slots
 * (deuterium, tritium, what they leave empty, the disruption mitigation) and the player's inventory.
 */
public class FusionControllerMenu extends MachineMenu<FusionControllerBlockEntity> {
    public static final int VALUES = 52, GUI_WIDTH = 344, GUI_HEIGHT = 252, GRID_X = 8, GRID_Y = 18, FUEL_Y = 131, INV_X = 91, INV_Y = 170, HOTBAR_Y = 228;
    public static final int[] FUEL_X = {8, 26, 62, 80, 116};
    /** Two ints for each of {@link FusionControllerBlockEntity#screenValues()}. */
    private final Values values = values(2 * VALUES, m -> halves(m.screenValues()));

    public FusionControllerMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public FusionControllerMenu(int id, Inventory inventory, @Nullable FusionControllerBlockEntity machine) {
        super(mio_icif_menus.FUSION_CONTROLLER_MENU_TYPE.get(), id, inventory, machine, FusionControllerBlockEntity::getItems, FusionControllerBlockEntity.SLOTS);
        for (int i = 0; i < FusionBlanket.SLOTS; i++) single(i, GRID_X + i % FusionBlanket.COLUMNS * 18, GRID_Y + i / FusionBlanket.COLUMNS * 18, stack -> true);
        input(FusionControllerBlockEntity.SLOT_DEUTERIUM, FUEL_X[0], FUEL_Y);
        input(FusionControllerBlockEntity.SLOT_TRITIUM, FUEL_X[1], FUEL_Y);
        output(FusionControllerBlockEntity.SLOT_EMPTY_CELL, FUEL_X[2], FUEL_Y);
        output(FusionControllerBlockEntity.SLOT_EMPTY_ROD, FUEL_X[3], FUEL_Y);
        input(FusionControllerBlockEntity.SLOT_MITIGATION, FUEL_X[4], FUEL_Y);
        player(inventory, INV_X, INV_Y, HOTBAR_Y);
        prefer(FusionBlanket.SLOTS, FusionControllerBlockEntity.SLOTS);   // the blanket takes the cells too
    }

    private static int[] halves(long[] now) { return IntStream.range(0, 2 * VALUES).map(i -> (int) (now[i / 2] >>> 32 * (i % 2))).toArray(); }

    /** Number {@code i} of {@link FusionControllerBlockEntity#screenValues()}. */
    public long value(int i) { return (long) values.get(2 * i + 1) << 32 | values.get(2 * i) & 0xFFFFFFFFL; }

    /** 0: the feed. */
    @Override
    protected boolean stepped(FusionControllerBlockEntity reactor, Player player, int setting, int by) {
        if (setting != 0) return false;
        reactor.setFeed(reactor.getFeed() + by);
        return true;
    }

    /** 0, 1: one step less or more fuel; 2, 3: four steps. */
    @Override
    protected boolean pressed(FusionControllerBlockEntity reactor, Player player, int button) {
        if (button < 0 || button > 3) return false;
        reactor.setFeed(reactor.getFeed() + (button < 2 ? 1 : 4) * (button % 2 == 0 ? -1 : 1));
        return true;
    }
}
