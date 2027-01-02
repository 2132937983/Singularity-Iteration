package com.miophas.singularity_iteration.common.blockentity.fusion;

import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import java.util.List;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.fusion.FusionPlasma;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.miophas.singularity_iteration.core.runtime.energy.IndependentSiEnergy;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.92: a power output port of the fusion reactor. While its controller is formed it takes its share of the output (the
 * output divided among the power output ports) and sends it in up to 64 packets a tick, of the lowest voltage that carries the
 * share: IV (8,192 EU) up to 524,288 EU/t, then LuV, ZPMV, UV, and UHV (2,097,152 EU) for one port at 39,200,000 EU/t;
 * 0.1.11.98 (the output cap removed): UEV (8,388,608 EU) up to 536,870,912 EU/t and UIV (33,554,432 EU) above, which carries
 * the grid's top 2,147,483,647 EU/t.
 * Its tier follows the share as the kinetic generators' and the fission reactor's do (a dynamic-tier generator in
 * BuiltinEnergyProfiles): cables and machines on it must take that voltage (the superconducting cable takes any).
 */
public class FusionPowerPortBlockEntity extends AbstractEnergyBlockEntity implements FusionControllerBlockEntity.FusionPart {
    public static final int MIN_TIER = 5, MAX_TIER = 11;   // IV .. UIV (0.1.11.98: was UHV)
    public static final long CAPACITY = FusionPlasma.OUTPUT_LIMIT;
    /** Packets a tick: a stronger reactor needs a higher voltage, not more packets. */
    private static final int PACKETS = 64;
    private @Nullable BlockPos controller;
    private boolean sourceRole;
    private int tier = MIN_TIER;
    private long rate;

    public FusionPowerPortBlockEntity(BlockPos pos, BlockState state) {
        super(pos, state, mio_icif_block_entities.FUSION_POWER_PORT_ENTITY_TYPE.get(), CAPACITY, 0, 0, CableTier.UIV);
    }

    /** The packet of a source tier: 8 x 4^tier EU. */
    public static long packet(int tier) { return 8L << (2 * tier); }

    /** The lowest tier (IV at least) whose 64 packets carry {@code perTick}. */
    public static int tierFor(long perTick) {
        int t = MIN_TIER;
        while (t < MAX_TIER && packet(t) * PACKETS < perTick) t++;
        return t;
    }

    @Override public void link(BlockPos controller) { this.controller = controller.immutable(); setChanged(); }

    @Override public void unlink(BlockPos controller) { if (controller.equals(this.controller)) { this.controller = null; setChanged(); } }

    public @Nullable FusionControllerBlockEntity controller() {
        if (controller == null || level == null || !level.isLoaded(controller)) return null;
        return level.getBlockEntity(controller) instanceof FusionControllerBlockEntity c && c.serves(worldPosition) ? c : null;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, FusionPowerPortBlockEntity port) {
        if (level.isClientSide) return;
        FusionControllerBlockEntity c = port.controller();
        boolean formed = c != null;
        long share = formed ? c.portShare() : 0;
        boolean source = formed || port.apiGetStoredEnergy() > 0;   // an unformed port still sends out what it holds
        long rate = Math.max(1, formed ? share : port.apiGetStoredEnergy());
        int tier = tierFor(rate);
        if (source != port.sourceRole) {
            port.sourceRole = source;
            if (source) port.setAsPowerSource(packet(tier));
            else port.setAsConsumer();
            port.setOutputRate(source ? rate : 0);
            port.rate = rate;
            port.tier = tier;
            port.setChanged();
            IndependentSiEnergy.changed(port);
        } else if (source && !port.isPowerSource()) {
            port.setAsPowerSource(packet(tier));   // restored from a save
        }
        if (source && (rate != port.rate || tier != port.tier)) {
            port.rate = rate;
            port.tier = tier;
            port.setOutputRate(rate);
        }
        if (!formed) return;
        long space = CAPACITY - port.apiGetStoredEnergy();
        if (space <= 0 || share <= 0) return;
        long taken = c.takeEnergy(Math.min(space, share));
        if (taken <= 0) return;
        long stored = port.apiGenerateEnergy(taken, false);
        if (stored < taken) c.returnEnergy(taken - stored);
        port.setChanged();
    }

    public long rate() { return rate; }

    long stored() { return apiGetStoredEnergy(); }

    /** Nobody takes what the port holds. */
    boolean full() { return apiGetStoredEnergy() >= CAPACITY; }

    /** A port without a reactor is no source yet, thus the common rows are not there. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.voltage("spec.mio_icif.voltage_out", getEffectiveCableTier(), SpecSheet.Sense.UP_TO);
        out.main("spec.mio_icif.output", CAPACITY, SpecSheet.Unit.EU_PER_TICK, SpecSheet.Sense.UP_TO);
        out.detail("spec.mio_icif.storage", CAPACITY, SpecSheet.Unit.EU);
    }

    /** A source has no priority as a load. */
    @Override
    protected void settings(SettingSheet out) {
        super.settings(out);
        out.without("setting.mio_icif.priority");
    }

    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        if (level == null) return;
        FusionControllerBlockEntity.explainPort(level, worldPosition, controller(), slot -> -1, out);
        if (full() && out.stream().noneMatch(p -> p.cause() == MachineProblem.Cause.STORE_FULL || p.cause() == MachineProblem.Cause.SURPLUS
                || p.cause() == MachineProblem.Cause.FOLLOWING)) out.add(MachineProblem.of(MachineProblem.Cause.STORE_FULL));
    }

    /**
     * 0.1.11.99: what the port offers each tick, its share of the reactor's output (0 while the reactor makes nothing): the
     * energy management terminal's theoretical generation. Its measured generation is only what the network takes, so it read 0
     * once the storage behind the port was full.
     */
    public long ratedOutput() {
        FusionControllerBlockEntity c = controller();
        return c == null || c.output() <= 0 && c.buffer() <= 0 ? 0 : c.ableShare();
    }

    @Override public int getPacketCount() { return PACKETS; }

    @Override public int getSourceTier() { return isPowerSource() ? tier : -1; }

    // ---- legacy grid API (used only when the independent engine is disabled)
    @Override public double getOfferedEnergy() { return isPowerSource() ? Math.min(rate, apiGetStoredEnergy()) : 0.0D; }
    @Override public double getDemandedEnergy() { return 0.0D; }
    @Override public double injectEnergy(Direction direction, double amount, double voltage) { return amount; }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        controller = s.opt("Controller", controller);
    }

}
