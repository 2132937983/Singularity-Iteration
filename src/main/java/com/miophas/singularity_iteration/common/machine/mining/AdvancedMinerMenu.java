package com.miophas.singularity_iteration.common.machine.mining;

import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

/** The advanced miner: its filters, the ores it found and a picture of the ground. */
public class AdvancedMinerMenu extends AbstractMinerMenu<AdvancedMinerBlockEntity> {

    /** 0.1.11.253: the vanilla width; the scanner and the battery beside the window, the filters in the place of the ore list. */
    public static final int GUI_WIDTH = 176, GUI_HEIGHT = 240, MACHINE_X = 152, SCANNER_Y = 16, BATTERY_Y = 34;
    public static final int FILTER_COUNT = 15, FILTER_COLS = 9, FILTER_START_X = 8, FILTER_START_Y = 119;
    /** Client: the list of filters is shown, not the list of ores. */
    public boolean showFilters;

    public final Value silkTouch = flag(AdvancedMinerBlockEntity::isSilkTouchMode), whitelist = flag(AdvancedMinerBlockEntity::isWhitelistMode),
        oresOnly = flag(AdvancedMinerBlockEntity::isOresOnly), fillHoles = flag(AdvancedMinerBlockEntity::isFillHoles);
    private final Values ores = values(2 * AdvancedMinerBlockEntity.MAX_ORES, AdvancedMinerBlockEntity::oreData);
    private final Values map = values((AdvancedMinerBlockEntity.MAP_W * AdvancedMinerBlockEntity.MAP_H + 3) / 4, AdvancedMinerBlockEntity::mapData);

    public AdvancedMinerMenu(int id, Inventory inventory, FriendlyByteBuf opened) {
        this(id, inventory, (AdvancedMinerBlockEntity) null);
        blockPos = opened.readBlockPos();
    }

    public AdvancedMinerMenu(int id, Inventory inventory, @Nullable AdvancedMinerBlockEntity machine) {
        super(mio_icif_menus.ADVANCED_MINER_ELC_MENU_TYPE.get(), id, inventory, machine, 6);
        battery(0, MACHINE_X, BATTERY_Y);
        input(1, MACHINE_X, SCANNER_Y);
        for (int i = 0; i < FILTER_COUNT; i++) {
            int filter = i;
            mark(FILTER_START_X + i % FILTER_COLS * 18, FILTER_START_Y + i / FILTER_COLS * 18, m -> m.getFilterStack(filter),
                (m, stack) -> m.setFilterStack(filter, stack), () -> showFilters || blockEntity != null);
        }
        upgrades(2, 4);
        player(inventory, 160, 218);
    }

    /** The language key of the mode: ores, everything or whitelist. */
    public String modeKey() { return "gui.mio_icif.advanced_miner.mode." + (whitelist.on() ? "whitelist" : oresOnly.on() ? "ores" : "all"); }

    /** The block that stands for a kind of ore (0 to MAX_ORES - 1), or null. */
    @Nullable
    public Block ore(int i) {
        int id = ores.get(2 * i) & ~(1 << 30);
        return id <= 0 ? null : BuiltInRegistries.BLOCK.byId(id - 1);
    }
    public boolean oreLeft(int i) { return (ores.get(2 * i) & 1 << 30) != 0; }
    public int oreCount(int i) { return ores.get(2 * i + 1); }
    /** A cell of the picture: 0 or the place of its ore in the list + 1. */
    public int mapCell(int column, int row) {
        int cell = row * AdvancedMinerBlockEntity.MAP_W + column;
        return map.get(cell / 4) >>> 8 * (cell % 4) & 0xFF;
    }

    /** 0: the mode. */
    @Override
    protected boolean stepped(AdvancedMinerBlockEntity miner, Player player, int setting, int by) {
        if (setting != 0) return false;
        miner.stepMode(by);
        return true;
    }

    @Override
    protected boolean pressed(AdvancedMinerBlockEntity miner, Player player, int button) {
        miner.handleButtonClick(button);
        return true;
    }
}
