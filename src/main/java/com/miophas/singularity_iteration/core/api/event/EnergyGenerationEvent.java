package com.miophas.singularity_iteration.core.api.event;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * <p><b>EN:</b> Deprecated in 0.1.11.365. SI never posts this event, so a listener is never called.
 * <p><b>ZH:</b> 0.1.11.365 起废弃。奇点迭代从不投递此事件，监听器永远不会被调用。
 * <p><b>JA:</b> 0.1.11.365 で非推奨。奇点迭代はこのイベントを投げないため、リスナーは呼ばれない。
 *
 * Energy generation event.
 *
 * <p><b>When</b>: the event fires when a generator makes energy. Generators include nuclear reactors, solar panels, wind generators and others.
 *
 * <p><b>Frequency</b>: the event fires one time per game tick while the generator works. The frequency is high.
 *
 * <p><b>Scope</b>: all generators that extend AbstractEnergyBlockEntity, including:
 * <ul>
 *   <li>Nuclear reactors and fluid reactors</li>
 *   <li>Solar panels and wind generators</li>
 *   <li>Geothermal generators and RTG generators</li>
 *   <li>All other generators</li>
 * </ul>
 *
 * <p>Cancel the event to stop the energy generation. You can also change the generated amount.
 *
 * <p>Example:
 * <pre>{@code
 * @SubscribeEvent
 * public void onEnergyGenerated(EnergyGenerationEvent event) {
 *     // Record the generated energy
 *     stats.recordGeneration(event.getPos(), event.getAmount());
 *
 *     // Change the generated energy (for example, for an upgrade effect)
 *     event.setAmount(event.getAmount() * 2);
 * }
 * }</pre>
 *
 * <p><b>0.1.11.3: not posted.</b> SI declares this event but no SI code posts it, so a listener is never called. It is
 * kept for compatibility; an addon may post it for its own blocks. (API guide §28.3.)
 *
 * @deprecated SI never posts it. To see the EU a generator stores, use {@link com.miophas.singularity_iteration.core.api.energy.EnergyProductionListeners}; it cannot cancel or change the amount. It stays until the next API major version.
 */
@Deprecated(since = "0.1.11.365", forRemoval = true)
public class EnergyGenerationEvent extends Event implements ICancellableEvent {
    private final Level world;
    private final BlockPos pos;
    private long amount;
    private final long maxCapacity;
    private final long currentStored;

    public EnergyGenerationEvent(Level world, BlockPos pos, long amount, long maxCapacity, long currentStored) {
        this.world = world;
        this.pos = pos;
        this.amount = amount;
        this.maxCapacity = maxCapacity;
        this.currentStored = currentStored;
    }

    /**
     * Gets the level.
     *
     * @return the level
     */
    public Level getWorld() {
        return world;
    }

    /**
     * Gets the position.
     *
     * @return the block position
     */
    public BlockPos getPos() {
        return pos;
    }

    /**
     * Gets the generated energy.
     *
     * @return the generated energy (EU)
     */
    public long getAmount() {
        return amount;
    }

    /**
     * Sets the generated energy.
     * The value is limited to the free space of the storage (maxCapacity - currentStored).
     *
     * @param amount the new generated energy (EU)
     */
    public void setAmount(long amount) {
        // Make sure that the generated energy does not exceed the storage limit
        long space = maxCapacity - currentStored;
        this.amount = Math.min(amount, Math.max(0, space));
    }

    /**
     * Gets the maximum capacity.
     *
     * @return the maximum energy capacity (EU)
     */
    public long getMaxCapacity() {
        return maxCapacity;
    }

    /**
     * Gets the stored energy.
     *
     * @return the energy that is stored now (EU)
     */
    public long getCurrentStored() {
        return currentStored;
    }
}