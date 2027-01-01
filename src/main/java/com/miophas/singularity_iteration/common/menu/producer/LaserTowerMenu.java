package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_laser_tower;
import com.miophas.singularity_iteration.common.blockentity.producer.tower.LaserTowerStats;
import com.miophas.singularity_iteration.common.blockentity.producer.tower.TargetFilter;
import com.miophas.singularity_iteration.common.menu.base.ElectricMenu;
import com.miophas.singularity_iteration.common.network.LaserTowerConfigPacket;
import com.miophas.singularity_iteration.common.network.LaserTowerSyncPacket;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/** The laser towers: the box they watch, what a volley costs, and the statistics and targets in packets of their own. */
public class LaserTowerMenu extends ElectricMenu<mio_icif_laser_tower> {

    public static final int GUI_HEIGHT = 200;
    private static final int SYNC_INTERVAL = 10;

    public final Value horizontalRange = value(mio_icif_laser_tower::horizontalRange), verticalRange = value(mio_icif_laser_tower::verticalRange),
        maxHorizontal = value(m -> m.spec().maxHorizontal()), maxVertical = value(m -> m.spec().maxVertical());
    public final Value maxTargets = value(m -> m.spec().maxTargets()), lastVolley = value(mio_icif_laser_tower::lastVolley),
        costPerTarget = value(mio_icif_laser_tower::energyPerTarget);
    /** The ticks between volleys (overclockers shorten it) and the input tier (transformer upgrades raise it). */
    public final Value volleyInterval = value(mio_icif_laser_tower::volleyInterval), effectiveTier = value(m -> m.getEffectiveCableTier().getTier());
    /** 0.1.11.462: what one hit does; overclockers raise it. */
    public final Value damagePerHit = value(mio_icif_laser_tower::damagePerHit);
    /** 0 idle, 1 engaged, 2 no power, 3 redstone off. */
    public final Value state = value(mio_icif_laser_tower::state);

    private final Player owner;
    private long sentVersion = Long.MIN_VALUE;
    private int syncTimer;
    /** Client: what {@link LaserTowerSyncPacket} brought. */
    private LaserTowerStats clientStats = new LaserTowerStats();
    private TargetFilter clientFilter = new TargetFilter();
    private int syncCount;

    public LaserTowerMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public LaserTowerMenu(int id, Inventory inventory, @Nullable mio_icif_laser_tower machine) {
        super(mio_icif_menus.LASER_TOWER_MENU_TYPE.get(), id, inventory, machine, 5);
        owner = inventory.player;
        battery(0, 8, 86);
        upgrades(1, 4);
        player(inventory, 118, 176);
    }

    /** 0: the range across, 1: up and down; the tower keeps to its limits. */
    @Override
    protected boolean stepped(mio_icif_laser_tower tower, Player player, int setting, int by) {
        if (setting > 1) return false;
        tower.adjustRange(setting == 0 ? by : 0, setting == 1 ? by : 0);
        return true;
    }

    /** H-1, H+1, V-1, V+1, H-8, H+8, V-8, V+8. */
    @Override
    protected boolean pressed(mio_icif_laser_tower tower, Player player, int button) {
        if (button < 0 || button >= 8) return false;
        int step = (button < 4 ? 1 : 8) * ((button & 1) == 0 ? -1 : 1);
        boolean horizontal = button % 4 < 2;
        tower.adjustRange(horizontal ? step : 0, horizontal ? 0 : step);
        return true;
    }

    public LaserTowerStats stats() { return blockEntity == null ? clientStats : blockEntity.stats(); }
    public TargetFilter filter() { return blockEntity == null ? clientFilter : blockEntity.filter(); }
    /** Goes up with every sync; the screen lays its lists out again then. */
    public int syncCount() { return syncCount; }

    public void acceptSync(LaserTowerStats stats, TargetFilter filter) {
        clientStats = stats;
        clientFilter = filter;
        syncCount++;
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (blockEntity == null || !(owner instanceof ServerPlayer player) || syncTimer-- > 0) return;
        syncTimer = SYNC_INTERVAL;
        long version = blockEntity.syncVersion();
        if (version == sentVersion) return;
        sentVersion = version;
        PacketDistributor.sendToPlayer(player, new LaserTowerSyncPacket(containerId, blockEntity.stats(), blockEntity.filter()));
    }

    /** Server: a {@link LaserTowerConfigPacket} of the player who has this menu open. */
    public void applyConfig(int action, int index, String text) {
        if (blockEntity == null) return;
        switch (action) {
            case LaserTowerConfigPacket.ADD -> blockEntity.addTargetEntry(text);
            case LaserTowerConfigPacket.REMOVE -> blockEntity.removeTargetEntry(index);
            case LaserTowerConfigPacket.TOGGLE_MODE -> blockEntity.toggleFilterMode();
            case LaserTowerConfigPacket.RESET_STATS -> blockEntity.resetStats();
            default -> { return; }
        }
        syncTimer = 0;   // with the next broadcast
    }
}
