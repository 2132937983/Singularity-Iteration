package com.miophas.singularity_iteration.common.blockentity.generator;

import com.miophas.singularity_iteration.core.api.energy.grid.IGridDispatch;
import com.miophas.singularity_iteration.core.api.energy.grid.DispatchClass;
import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.miophas.singularity_iteration.core.runtime.energy.IndependentSiEnergy;
import com.miophas.singularity_iteration.core.runtime.energy.grid.EnergyNetGlobal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import java.util.List;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;

/**
 * 0.1.10.39: a power port of the Steam Tunnel. While its tunnel is formed it takes EU from the controller's buffer and sends it
 * as HV packets of 512 EU; otherwise it takes and sends nothing. IC2 Classic sent from the casings themselves; SI's energy network
 * needs a block entity to send from. 0.1.10.41: it sends as many packets a tick as the tunnel can fill (5 without rotors, up to 10
 * with three netherite rotors: 4,960 EU/t), so one port carries the full output. 0.1.11.446: also that of superheated steam (up to 20).
 */
public class SteamTunnelPowerPortBlockEntity extends AbstractEnergyBlockEntity implements SteamTunnelBlockEntity.SteamTunnelPart, IGridDispatch {
    public static final long PACKET = 512L, PACKETS = 5L, RATE = PACKET * PACKETS;
    /** The most packets a tick, for a tunnel with three netherite rotors and superheated steam. */
    public static final long MAX_PACKETS = (SteamTunnelBlockEntity.MAX_STEPS * Math.round(SteamTunnelBlockEntity.MAX_STEP_EU * SteamTunnelBlockEntity.SUPERHEATED) + PACKET - 1) / PACKET;
    public static final long CAPACITY = 2 * PACKET * MAX_PACKETS;
    private @Nullable BlockPos controller;
    private boolean sourceRole;
    /** Packets a tick for the tunnel's current rotors ({@link #PACKETS} without rotors). */
    private long packets = PACKETS;

    public SteamTunnelPowerPortBlockEntity(BlockPos pos, BlockState state) {
        super(pos, state, mio_icif_block_entities.STEAM_TUNNEL_POWER_PORT_ENTITY_TYPE.get(), CAPACITY, 0, 0, CableTier.HV);
    }

    /** 0.1.11.475: the tunnel takes only the steam that it needs, as the small turbine does. */
    @Override public DispatchClass dispatchClass() { return DispatchClass.DISPATCHABLE; }

    @Override public void link(BlockPos controller) { this.controller = controller.immutable(); setChanged(); }

    @Override public void unlink(BlockPos controller) { if (controller.equals(this.controller)) { this.controller = null; setChanged(); } }

    public @Nullable SteamTunnelBlockEntity tunnel() {
        if (controller == null || level == null || !level.isLoaded(controller)) return null;
        return level.getBlockEntity(controller) instanceof SteamTunnelBlockEntity tunnel && tunnel.serves(worldPosition) ? tunnel : null;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, SteamTunnelPowerPortBlockEntity port) {
        if (level.isClientSide) return;
        SteamTunnelBlockEntity tunnel = port.tunnel();
        boolean formed = tunnel != null;
        long packets = formed ? Math.max(PACKETS, Math.min(MAX_PACKETS, (tunnel.maxEuPerTick() + PACKET - 1) / PACKET)) : PACKETS;
        // 0.1.11.11: an unformed port stays a source until the EU already in it has gone out (it was stranded there,
        // and lost when the port was broken)
        boolean source = formed || port.apiGetStoredEnergy() > 0;
        if (source != port.sourceRole) {
            port.sourceRole = source;
            port.packets = packets;
            if (source) port.setAsPowerSource(PACKET);
            else port.setAsConsumer();
            port.setOutputRate(source ? port.rate() : 0);
            port.setChanged();
            IndependentSiEnergy.changed(port);   // republish its faces: source <-> nothing
        } else if (source && !port.isPowerSource()) {
            port.setAsPowerSource(PACKET);       // restored from a save
        }
        if (!formed) return;
        if (packets != port.packets) {           // 0.1.10.41: the rotors or the steam changed
            port.packets = packets;
            port.setOutputRate(port.rate());
            port.setChanged();
        }
        long space = 2 * port.rate() - port.apiGetStoredEnergy();   // two ticks of what it sends now
        if (space <= 0) return;
        long taken = tunnel.takeEnergy(Math.min(space, port.rate()));
        if (taken <= 0) return;
        long stored = port.apiGenerateEnergy(taken, false);
        if (stored < taken) tunnel.returnEnergy(taken - stored);   // never lost
        port.setChanged();
    }

    /** EU a tick it sends at most: its packets of 512 EU. */
    public long rate() { return packets * PACKET; }

    /** 4 to 16 HV packets a tick, as the tunnel's rotors and steam allow (the reactor does the same with IV packets). */
    @Override public int getPacketCount() { return (int) packets; }

    // ---- legacy grid API (used only when the independent engine is disabled)
    @Override public double getOfferedEnergy() { return isPowerSource() ? Math.min(rate(), apiGetStoredEnergy()) : 0.0D; }
    @Override public int getSourceTier() { return isPowerSource() ? EnergyNetGlobal.cableTierToSourceTier(CableTier.HV) : -1; }
    @Override public double getDemandedEnergy() { return 0.0D; }
    @Override public double injectEnergy(Direction direction, double amount, double voltage) { return amount; }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        controller = s.opt("Controller", controller);
    }

    /** A port without a tunnel is no source yet, thus the common rows are not there. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.voltage("spec.mio_icif.voltage_out", CableTier.HV);
        out.main("spec.mio_icif.output", MAX_PACKETS * PACKET, SpecSheet.Unit.EU_PER_TICK, SpecSheet.Sense.UP_TO);
        out.detail("spec.mio_icif.storage", CAPACITY, SpecSheet.Unit.EU);
    }

    /** A source has no priority as a load. */
    @Override
    protected void settings(SettingSheet out) {
        super.settings(out);
        out.without("setting.mio_icif.priority");
    }

    /** 0.1.11.446: what its tunnel says; without one, the structure is not complete. */
    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        SteamTunnelBlockEntity tunnel = tunnel();
        if (tunnel != null) out.addAll(tunnel.problems());
        else out.add(MachineProblem.of(Cause.STRUCTURE).about(mio_icif_blocks.STEAM_TUNNEL.get().getName()));
    }
}
