package com.miophas.singularity_iteration.core.api.event;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.Event;

/**
 * <p><b>EN:</b> Deprecated in 0.1.11.365. SI never posts this event, so a listener is never called.
 * <p><b>ZH:</b> 0.1.11.365 起废弃。奇点迭代从不投递此事件，监听器永远不会被调用。
 * <p><b>JA:</b> 0.1.11.365 で非推奨。奇点迭代はこのイベントを投げないため、リスナーは呼ばれない。
 *
 * Generator stop event.
 *
 * <p><b>When it fires</b>: when a generator changes from the generating state to the stopped state
 * (for example: the fuel is empty, or the redstone signal stops).
 *
 * <p><b>How often</b>: one time for each stop of a generator. Usually this occurs when the fuel is empty,
 * the energy storage is full, or the redstone condition is not met.
 *
 * <p><b>Scope</b>: all generators that extend AbstractEnergyBlockEntity (the same as GeneratorStartEvent).
 *
 * <p><b>Note</b>: you cannot cancel this event. Use it to record statistics or to do cleanup.
 *
 * <p>Example:
 * <pre>{@code
 * @SubscribeEvent
 * public void onGeneratorStop(GeneratorStopEvent event) {
 *     // Record the stop time
 *     stats.recordStop(event.getPos());
 * }
 * }</pre>
 *
 * <p><b>0.1.11.3: not posted.</b> SI declares this event but no SI code posts it, so a listener is never called. It is
 * kept for compatibility; an addon may post it for its own blocks. (API guide §28.3.)
 *
 * @deprecated SI never posts it, and there is no replacement. Poll {@link com.miophas.singularity_iteration.core.api.machine.IMachineInfo#isWorking()} through the machine API. It stays until the next API major version.
 */
@Deprecated(since = "0.1.11.365", forRemoval = true)
public class GeneratorStopEvent extends Event {

    private final Level world;
    private final BlockPos pos;
    private final long totalGenerated;

    public GeneratorStopEvent(Level world, BlockPos pos, long totalGenerated) {
        this.world = world;
        this.pos = pos;
        this.totalGenerated = totalGenerated;
    }

    /**
     * Gets the world.
     *
     * @return the world
     */
    public Level getWorld() {
        return world;
    }

    /**
     * Gets the position.
     *
     * @return the generator position
     */
    public BlockPos getPos() {
        return pos;
    }

    /**
     * Gets the total energy generated.
     *
     * @return the total energy generated during this run, in EU
     */
    public long getTotalGenerated() {
        return totalGenerated;
    }
}