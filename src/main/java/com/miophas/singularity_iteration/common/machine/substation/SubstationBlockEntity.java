// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine.substation;

import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.common.menu.wiring.SubstationMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.api.energy.EnergyPacketPolicy;
import com.miophas.singularity_iteration.core.api.energy.IEnergyPacketSource;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause;
import com.miophas.singularity_iteration.core.api.machine.MachineStatus;
import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.core.runtime.energy.GridHub;
import com.miophas.singularity_iteration.core.runtime.energy.IndependentSiEnergy;
import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyAmount;
import com.miophas.singularity_iteration.core.runtime.energy.engine.HubRule;
import java.math.BigInteger;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.477: a cabinet of a substation, a solid-state transformer: it rectifies what comes from its line onto a direct-current bus
 * that it shares with the cabinets beside it, and makes of it again whatever voltage its line bears. Each keeps a part of the bus
 * in its own storage; a cabinet that is broken takes only that part with it.
 */
public class SubstationBlockEntity extends AbstractEnergyBlockEntity implements GridHub, HubRule.Cabinet, IEnergyPacketSource {
    /** The highest voltage that it makes; it takes every one. */
    public static final CableTier HIGHEST = CableTier.LuV;
    public static final long POWER = HIGHEST.getPowerRating() * HubRule.MODULES;
    /** More than {@link HubRule#SPAN} ticks of all the modules: 25.2 million EU. */
    public static final long CAPACITY = 1L << 25;
    /** How often it looks through its line. */
    private static final int LOOK_TICKS = 10;
    private static final long NEVER = Long.MIN_VALUE / 2;

    private final HubRule.Memory memory = new HubRule.Memory();
    private HubRule.Line line = HubRule.Line.NONE;
    private long lookedAt = NEVER;
    private boolean signal;
    private @Nullable Substation station;
    private EnergyPacketPolicy policy = new EnergyPacketPolicy(line.packet(), 1, true);
    /** What its line gets from it a tick (negative: gives to it), the mean of about a second. */
    private double flow;

    public SubstationBlockEntity(BlockPos pos, BlockState state) {
        super(pos, state, mio_icif_block_entities.SUBSTATION.get(), CAPACITY, POWER, POWER, HIGHEST);
    }

    public Direction front() { return getBlockState().getValue(SubstationBlock.FRONT); }

    // ------------------------------------------------------------------ the station

    void tick() {
        if (level instanceof ServerLevel server && !isRemoved()) station(server).turn(server);
    }

    private Substation station(ServerLevel server) { return station != null && station.valid() ? station : Substation.build(server, this); }

    public @Nullable Substation station() { return station; }

    void join(Substation next) {
        if (station != null && station != next) station.invalidate();
        station = next;
    }

    /** A full station beside it does not fall apart because one more cabinet stands there. */
    boolean taken() { return station != null && station.valid() && station.cabinets().size() > 1; }

    /** Reads its line and its signal. */
    void look(ServerLevel server, long now) {
        signal = server.hasNeighborSignal(worldPosition);
        if (now >= lookedAt && now - lookedAt < LOOK_TICKS) return;
        lookedAt = now;
        var engine = IndependentSiEnergy.current(server.getServer());
        line = engine == null ? HubRule.Line.NONE : engine.hubLine(server, worldPosition, front(), hubStation(), HIGHEST.getPowerRating());
    }

    void turned() {
        flow += (memory.sent() - flow) * .1;
        if (policy.packetSize() != line.packet() || policy.packetCount() != memory.modules()) policy = new EnergyPacketPolicy(line.packet(), memory.modules(), true);
    }

    private void leave() {
        if (station != null) station.invalidate();
        station = null;
        lookedAt = NEVER;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        regroup();
    }

    /** It came or turned: it and the cabinets around it look for their station again. */
    private void regroup() {
        if (level == null || level.isClientSide) return;
        leave();
        for (Direction side : Direction.values()) {
            BlockPos next = worldPosition.relative(side);
            if (level.isLoaded(next) && level.getBlockEntity(next) instanceof SubstationBlockEntity other) other.leave();
        }
    }

    @Override
    public void setRemoved() {
        leave();
        super.setRemoved();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void setBlockState(BlockState state) {
        boolean turned = front() != state.getValue(SubstationBlock.FRONT);
        super.setBlockState(state);
        if (turned) regroup();
    }

    // ------------------------------------------------------------------ the cabinet, for the rule

    @Override public EnergyAmount stored() { return exactEnergy(); }
    @Override public long capacity() { return CAPACITY; }
    @Override public HubRule.Line line() { return line; }
    @Override public boolean open() { return !signal && !isRemotelyDisabled() && line.id() != HubRule.Line.NONE.id(); }
    @Override public int priority() { return loadPriority().ordinal(); }
    @Override public HubRule.Memory memory() { return memory; }

    @Override
    public void move(BigInteger units) {
        var amount = EnergyAmount.fromUnits(units.abs());
        if (units.signum() < 0) energyStorage.scexConsumeEnergy(amount, false);
        else energyStorage.scexGenerateEnergy(amount, false);
    }

    // ------------------------------------------------------------------ the cabinet, for the grid

    @Override public int hubFaces() { return 1 << front().ordinal(); }
    @Override public int hubStation() { return station == null ? System.identityHashCode(this) & Integer.MAX_VALUE : station.number(); }
    @Override public HubRule.State hubState() { return memory.state(); }
    @Override public EnergyPacketPolicy getEnergyPacketPolicy() { return policy; }
    @Override public boolean canConnect(@Nullable Direction side) { return side == null || side == front(); }

    // ------------------------------------------------------------------ what it tells

    public boolean signal() { return signal; }
    /** What its line gets a tick, negative for what it gives. */
    public double flow() { return Math.abs(flow) < .5 ? 0 : flow; }

    /** How full the bus is, 0 to 1. */
    public double level() { return station == null ? 0 : Math.min(1, station.fill()); }

    @Override
    public MachineStatus machineStatus() { return flow() != 0 ? MachineStatus.RUNNING : MachineStatus.OFF; }

    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        out.running(flow() != 0).level(level()).load(Math.abs(flow) / (line.packet() * (double) HubRule.MODULES));
    }

    @Override
    protected void specs(SpecSheet out) {
        out.voltage("spec.mio_icif.voltage_out", HIGHEST, SpecSheet.Sense.UP_TO);
        out.main("spec.mio_icif.output", POWER, SpecSheet.Unit.EU_PER_TICK, SpecSheet.Sense.UP_TO);
        out.words("spec.mio_icif.voltage_in", Component.translatable("spec.mio_icif.voltage_any"), true);
        out.detail("spec.mio_icif.storage", CAPACITY, SpecSheet.Unit.EU, SpecSheet.Sense.UP_TO);
        out.redstone("opens");
    }

    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        if (signal) out.add(MachineProblem.of(Cause.REDSTONE_STOP));
        if (signal || isRemotelyDisabled() || lookedAt == NEVER) return;
        if (!open()) { out.add(MachineProblem.of(Cause.NOT_CONNECTED).about(Explain.about("substation_front"))); return; }
        if (station == null) return;
        for (var other : station.cabinets())
            if (other != this && other.open() && (other.line.id() < 0 || other.line.id() != line.id())) return;
        out.add(MachineProblem.of(Cause.NOT_CONNECTED).about(Explain.about("substation_alone")));
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        memory.restore(s.opt("modules", memory.modules(), 1, StateIO.PLACE));
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) { return new SubstationMenu(id, inventory, this); }
}
