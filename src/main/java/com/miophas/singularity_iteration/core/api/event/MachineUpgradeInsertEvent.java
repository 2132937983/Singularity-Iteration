package com.miophas.singularity_iteration.core.api.event;

import com.miophas.singularity_iteration.core.api.machine.IProducerBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * <p><b>EN:</b> Deprecated in 0.1.11.365. SI never posts this event, so a listener is never called.
 * <p><b>ZH:</b> 0.1.11.365 起废弃。奇点迭代从不投递此事件，监听器永远不会被调用。
 * <p><b>JA:</b> 0.1.11.365 で非推奨。奇点迭代はこのイベントを投げないため、リスナーは呼ばれない。
 *
 * Upgrade insert event.
 *
 * <p><b>When it fires</b>: when a player or an automation system inserts an upgrade into an upgrade slot of a machine.
 *
 * <p><b>Frequency</b>: one time for each insert operation. Usually when a player clicks an upgrade slot, or when a pipe or hopper inserts an item.
 *
 * <p><b>Scope</b>: all machine types that implement IProducerBlock, including:
 * <ul>
 *   <li>basic machines such as the compressor, extractor, macerator and centrifuge</li>
 *   <li>advanced machines such as the welder and the precision assembler</li>
 *   <li>power generation equipment such as the nuclear reactor and the fluid reactor</li>
 * </ul>
 *
 * <p>Cancel the event to stop the insertion.
 *
 * <p>Example:
 * <pre>{@code
 * @SubscribeEvent
 * public void onUpgradeInsert(MachineUpgradeInsertEvent event) {
 *     // Stop the insertion of a specific upgrade
 *     if (event.getUpgrade().getItem() == MyModItems.FORBIDDEN_UPGRADE.get()) {
 *         event.setCanceled(true);
 *     }
 * }
 * }</pre>
 *
 * @deprecated SI never posts it, and there is no replacement. An upgrade item can react on its own through {@link com.miophas.singularity_iteration.core.api.upgrade.tile.IWorkCycleUpgrade}. It stays until the next API major version.
 */
@Deprecated(since = "0.1.11.365", forRemoval = true)
public class MachineUpgradeInsertEvent extends Event implements ICancellableEvent {

    private final Level level;
    private final BlockPos pos;
    private final IProducerBlock machine;
    private final int slot;
    private ItemStack upgrade;

    public MachineUpgradeInsertEvent(Level level, BlockPos pos, IProducerBlock machine, int slot, ItemStack upgrade) {
        this.level = level;
        this.pos = pos;
        this.machine = machine;
        this.slot = slot;
        this.upgrade = upgrade;
    }

    /**
     * Returns the world.
     */
    public Level getLevel() {
        return level;
    }

    /**
     * Returns the machine position.
     */
    public BlockPos getPos() {
        return pos;
    }

    /**
     * Returns the machine instance.
     */
    public IProducerBlock getMachine() {
        return machine;
    }

    /**
     * Returns the index of the upgrade slot.
     */
    public int getSlot() {
        return slot;
    }

    /**
     * Returns the upgrade item.
     */
    public ItemStack getUpgrade() {
        return upgrade;
    }

    /**
     * Replaces the upgrade item.
     */
    public void setUpgrade(ItemStack upgrade) {
        this.upgrade = upgrade;
    }
}