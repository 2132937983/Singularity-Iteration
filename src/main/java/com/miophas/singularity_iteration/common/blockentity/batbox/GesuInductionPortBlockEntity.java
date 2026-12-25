package com.miophas.singularity_iteration.common.blockentity.batbox;

import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.common.multiblock.StructureCheck;
import java.util.List;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.api.energy.ICableTier;
import com.miophas.singularity_iteration.core.prefab.blockentity.MultiblockEnergyPart;
import com.miophas.singularity_iteration.core.runtime.machine.ChargepadHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.206: the GESU wireless induction port, a GESU module (on a face of the core, as the input and output modules). While the
 * GESU is formed it charges the players within {@link #RANGE} blocks of itself from the core: their armor, hands and inventory,
 * at most {@link #PER_ITEM} EU an item a tick (one LuV packet). It neither takes nor gives energy through cables.
 */
@SuppressWarnings("null")
public class GesuInductionPortBlockEntity extends MultiblockEnergyPart {
    public static final int RANGE = 8;
    private static final ICableTier LUV = MioIcifAPI.instance().getEnergyNetAPI().getCableTier("luv");
    public static final long PER_ITEM = LUV.getPowerRating();

    public GesuInductionPortBlockEntity(BlockPos pos, BlockState state) {
        super(pos, state, mio_icif_block_entities.GESU_INDUCTION_PORT.get(), 1, 0, 0, LUV);
    }

    /** The formed GESU core this port charges from, or null. */
    @Nullable
    public mio_icif_gesu_core_entity core() {
        if (!isStructureCompleted() || getCorePosition() == null || level == null || !level.isLoaded(getCorePosition())) return null;
        BlockEntity be = level.getBlockEntity(getCorePosition());
        return be instanceof mio_icif_gesu_core_entity core && core.isStructureComplete() ? core : null;
    }

    public static void tick(Level level, GesuInductionPortBlockEntity port) {
        if (!(level instanceof ServerLevel server)) return;
        mio_icif_gesu_core_entity core = port.core();
        if (core == null || core.getStoredEnergy() <= 0) return;
        ChargepadHelper.Source source = new ChargepadHelper.Source() {
            @Override public long available() { return core.getStoredEnergy(); }
            @Override public long take(long amount) { return core.consumeEnergy(amount, false); }
            @Override public void refund(long amount) { core.generateEnergyInternal(amount, false); }
        };
        if (WirelessInduction.chargePlayers(server, port.getBlockPos(), RANGE, source, PER_ITEM) > 0) core.setChanged();
    }

    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.words("spec.mio_icif.range", Component.translatable("spec.mio_icif.range.around", RANGE), true);
        out.main("spec.mio_icif.charge_per_item", PER_ITEM, SpecSheet.Unit.EU_PER_TICK, SpecSheet.Sense.UP_TO);
    }

    /** It has no part in the grid. */
    @Override
    protected void settings(SettingSheet out) {
        super.settings(out);
        out.without("setting.mio_icif.priority");
    }

    /** Without a formed GESU: what is wrong with the core beside it; with one: it needs energy in it. */
    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        mio_icif_gesu_core_entity core = core();
        if (core == null) StructureCheck.loosePart(this, mio_icif_gesu_core_entity.class::isInstance, out);
        else if (core.getStoredEnergy() <= 0) out.add(MachineProblem.of(MachineProblem.Cause.NO_POWER).about(core.getDisplayName()));
    }

    // ---- no part in the energy grid: it charges players only
    @Override public double getOfferedEnergy() { return 0.0D; }
    @Override public double getDemandedEnergy() { return 0.0D; }
    @Override public double injectEnergy(Direction direction, double amount, double voltage) { return amount; }
}
