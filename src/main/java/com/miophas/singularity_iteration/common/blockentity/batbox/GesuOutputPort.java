package com.miophas.singularity_iteration.common.blockentity.batbox;

import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.common.multiblock.StructureCheck;
import java.util.List;
import net.minecraft.network.chat.Component;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.common.block.energycontainer.GesuPortBlock;
import com.miophas.singularity_iteration.core.api.energy.ICableTier;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.prefab.blockentity.MultiblockEnergyPart;
import com.miophas.singularity_iteration.core.runtime.energy.IndependentSiEnergy;
import com.miophas.singularity_iteration.core.runtime.energy.grid.EnergyNetGlobal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.core.api.machine.IStorageMember;

/**
 * GESU output port (IV / LuV).
 *
 * <p>Bug fixed: the energy engine quotes a source from <i>its own</i> storage. The port
 * was a 1 EU, zero-extract storage that only implemented the legacy
 * {@code getOfferedEnergy/drawEnergy} pair, so the network never saw any energy to take
 * and the GESU could charge but never discharge. In addition the port's role switch
 * (consumer while unformed, source once formed) never told the engine, so a port that
 * joined the network before the structure formed kept its old "no outputs" face mask.
 *
 * <p>Now the port is a small relay buffer (two packets) that is refilled from the core
 * every tick and drained by the network like any other storage source, and every role
 * change republishes the port's topology.
 */
@SuppressWarnings("null")
public class GesuOutputPort extends MultiblockEnergyPart implements IStorageMember {

    /** The formed GESU core this port relays for (terminal storage reading). */
    @Override
    public BlockEntity storageOwner() {
        Level level = getLevel();
        if (level == null || !isStructureCompleted() || getCorePosition() == null || !level.isLoaded(getCorePosition())) return null;
        return level.getBlockEntity(getCorePosition()) instanceof mio_icif_gesu_core_entity core ? core : null;
    }

    private final ICableTier tier;
    private final String name;
    private final long rate;
    private boolean sourceRole;

    private GesuOutputPort(BlockEntityType<?> type, BlockPos pos, BlockState state, GesuPortBlock.Port port, String name) {
        super(pos, state, type, port.voltage.powerRating * 2, 0, port.voltage.powerRating, port.voltage);
        this.tier = port.voltage;
        this.rate = port.voltage.powerRating;
        this.name = name;
    }

    public static GesuOutputPort iv(BlockPos pos, BlockState state) {
        return new GesuOutputPort(mio_icif_block_entities.GESU_OUTPUT_IV.get(), pos, state, GesuPortBlock.Port.OUTPUT_IV, "container.mio_icif.gesu_output_iv");
    }

    public static GesuOutputPort luv(BlockPos pos, BlockState state) {
        return new GesuOutputPort(mio_icif_block_entities.GESU_OUTPUT_LUV.get(), pos, state, GesuPortBlock.Port.OUTPUT_LUV, "container.mio_icif.gesu_output_luv");
    }

    @Override
    public Component getDisplayName() { return Component.translatable(name); }

    public long rate() { return rate; }

    public static void tick(Level level, BlockPos pos, BlockState state, GesuOutputPort port) {
        if (level.isClientSide()) return;
        boolean formed = port.isStructureCompleted() && port.getCorePosition() != null && port.core() != null;
        if (formed != port.sourceRole) {
            port.sourceRole = formed;
            if (formed) port.setAsPowerSource(port.rate);
            else port.setAsConsumer();
            port.setOutputRate(formed ? port.rate : 0);
            port.setChanged();
            IndependentSiEnergy.changed(port);      // republish faces: source <-> consumer
        } else if (formed && !port.isPowerSource()) {
            port.setAsPowerSource(port.rate);       // restored from a save
        }
        if (formed) port.refill();
    }

    /** Moves energy from the core into the relay buffer (at most one packet per tick plus the buffer gap). */
    private void refill() {
        mio_icif_gesu_core_entity core = core();
        if (core == null || !core.isStructureComplete()) return;
        long space = getEnergyCapacity() - getStoredEnergy();
        if (space <= 0) return;
        long want = Math.min(space, Math.min(core.getStoredEnergy(), rate * 2));
        if (want <= 0) return;
        long taken = core.consumeEnergy(want, false);
        if (taken > 0) {
            long stored = generateEnergyInternal(taken, false);
            if (stored < taken) core.generateEnergyInternal(taken - stored, false);   // never lose energy
            core.setChanged();
            setChanged();
        }
    }

    /** A port without a core is no source yet, thus the common rows are not there. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.voltage("spec.mio_icif.voltage_out", tier);
        out.main("spec.mio_icif.output", rate, SpecSheet.Unit.EU_PER_TICK, SpecSheet.Sense.UP_TO);
        out.detail("spec.mio_icif.storage", getEffectiveCapacity(), SpecSheet.Unit.EU);
    }

    /** A source has no priority as a load. */
    @Override
    protected void settings(SettingSheet out) {
        super.settings(out);
        out.without("setting.mio_icif.priority");
    }

    /** A port without a core says what is wrong with the unformed core beside it; one with a core needs energy in it. */
    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        mio_icif_gesu_core_entity core = isStructureCompleted() ? core() : null;
        if (core == null) StructureCheck.loosePart(this, mio_icif_gesu_core_entity.class::isInstance, out);
        else if (core.isStructureComplete() && core.getStoredEnergy() <= 0 && getStoredEnergy() <= 0)
            out.add(MachineProblem.of(MachineProblem.Cause.NO_POWER).about(core.getDisplayName()));
    }

    @Nullable
    protected mio_icif_gesu_core_entity core() {
        if (getCorePosition() == null || level == null || !level.isLoaded(getCorePosition())) return null;
        BlockEntity be = level.getBlockEntity(getCorePosition());
        return be instanceof mio_icif_gesu_core_entity core ? core : null;
    }

    // ---- legacy grid API (used only when the independent engine is disabled)
    @Override public double getOfferedEnergy() { return isPowerSource() ? Math.min(rate, getStoredEnergy()) : 0.0D; }
    @Override public int getSourceTier() { return isPowerSource() ? EnergyNetGlobal.cableTierToSourceTier((CableTier) tier) : -1; }
    @Override public double getDemandedEnergy() { return 0.0D; }
    @Override public double injectEnergy(Direction direction, double amount, double voltage) { return amount; }
}
