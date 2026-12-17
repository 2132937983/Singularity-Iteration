package com.miophas.singularity_iteration.common.machine.mining;

import com.miophas.singularity_iteration.common.blockentity.producer.MinerStateProvider;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import com.miophas.singularity_iteration.core.runtime.processing.MiningRoute;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

/** The miner: its tools, what it dug up and the layer it is in. */
public class MinerMenu extends AbstractMinerMenu<MinerBlockEntity> {

    /** 0.1.11.253: the vanilla width; the tools beside the window, the 15 storage slots in rows of 9 and 6. */
    public static final int GUI_WIDTH = 176, GUI_HEIGHT = 240, DRILL_X = 152, DRILL_Y = 16, PIPE_X = 152, PIPE_Y = 34, SCANNER_Y = 52, BATTERY_Y = 133;

    /** 0.1.10.36: the Retract button is on, and {@link MinerBlockEntity#status()}. */
    public final Value retractMode = flag(MinerBlockEntity::retractMode), status = value(MinerBlockEntity::status);
    /** The layer looks at every block of the range, so it is read four times a second only. */
    private final Values layer = values(MinerBlockEntity.LAYER_DATA, m -> m.getLevel().getGameTime() % 4 == 0 ? m.layerData() : null);

    public MinerMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public MinerMenu(int id, Inventory inventory, @Nullable MinerBlockEntity machine) {
        super(mio_icif_menus.MINER_ELC_MENU_TYPE.get(), id, inventory, machine, 20);
        battery(0, 152, BATTERY_Y);
        upgrades(1, 1);
        input(17, DRILL_X, DRILL_Y);
        input(19, 152, SCANNER_Y);
        input(18, PIPE_X, PIPE_Y);
        for (int i = 0; i < 15; i++) output(2 + i, 8 + i % 9 * 18, 115 + i / 9 * 18);
        player(inventory, 160, 218);
    }

    /** The ore in a cell of the layer that is being mined, seen from the pipe ({@code dx}, {@code dz} up to 6), or null. */
    @Nullable
    public Block layerOre(int dx, int dz) {
        int radius = MiningRoute.RADIUS, cell = (dz + radius) * (2 * radius + 1) + dx + radius;
        int kind = layer.get(MinerBlockEntity.LAYER_KINDS + cell / 8) >>> 4 * (cell % 8) & 15;
        return kind == 0 ? null : BuiltInRegistries.BLOCK.byId(layer.get(kind - 1) - 1);
    }

    /** Button 0: the Retract button (pull the pipes up / mine again); 0.1.11.255: the slider. */
    @Override
    protected boolean pressed(MinerBlockEntity miner, Player player, int button) {
        if (button > MinerStateProvider.RANGE_BUTTON) miner.chooseRadius(button - MinerStateProvider.RANGE_BUTTON);
        else if (button == 0) miner.toggleRetract();
        else return false;
        return true;
    }
}
