package com.miophas.singularity_iteration.common.blockentity.energy_converter;

import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import net.minecraft.network.chat.Component;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.common.machine.Explain;
import java.util.List;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.block.energy_converter.mio_icif_block_energy_converter;
import com.miophas.singularity_iteration.core.api.energy.EnergyPacketPolicy;
import com.miophas.singularity_iteration.core.api.energy.ICableTier;
import com.miophas.singularity_iteration.core.api.energy.IEnergyPacketSource;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.api.machine.IEnergyConverter;
import com.miophas.singularity_iteration.core.api.machine.IMachineAPI;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.miophas.singularity_iteration.core.runtime.PerfCounters;
import com.miophas.singularity_iteration.core.runtime.energy.FeLedger;
import com.miophas.singularity_iteration.core.runtime.energy.GridExchangePort;
import com.miophas.singularity_iteration.core.runtime.energy.IndependentSiEnergy;
import com.miophas.singularity_iteration.core.runtime.energy.grid.FECompatTile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.api.energy.storage.ILongEnergyStorage;
import com.miophas.singularity_iteration.core.runtime.energy.CustomEUEnergyStorage;
import com.mojang.logging.LogUtils;
import java.util.Arrays;
import java.util.Locale;

/**
 * 0.1.11.1: the grid-tie interface (block id {@code energy_converter}, the Energy Converter until 0.1.11.0). It is the
 * one connection between the SI grid and the cables of other mods: its front faces the other network, its other five
 * faces join the SI grid. SI cables take no FE themselves.
 *
 * <ul>
 *   <li>Export: the SI side is a receiver of the storage class (it takes the surplus after the loads); the front hands
 *       what the buffer holds to the block in front.</li>
 *   <li>Import: the front takes FE from the block in front; the SI side is a generator.</li>
 *   <li>Bidirectional: the interface keeps its buffer between two edges around half charge (dead band 10, 25 or 50 % of
 *       the buffer). Above the upper edge the front hands the excess out, below the lower edge it takes FE in. On the SI
 *       side it takes only the surplus of generators (nothing from storage blocks) and supplies only loads (it charges no
 *       storage), so energy cannot circle between the two networks through SI storage.</li>
 *   <li>A limit (32, 128, 512 or 2,048 EU/t) bounds both sides: the SI input and the FE taken in share one input budget
 *       per tick, the SI output and the FE handed out one output budget. The SI side sends one packet of the limit per
 *       tick.</li>
 * </ul>
 * Sneak + right-click cycles the mode (export, import, bidirectional 10 / 25 / 50 %); right-click cycles the limit.
 * Lossless: 4 FE = 1 EU.
 */
@SuppressWarnings("null")
public class mio_icif_energy_converter_entity extends AbstractEnergyBlockEntity
        implements IEnergyConverter, GridExchangePort, IEnergyPacketSource {

    /** FE per EU (the one ratio of the mod). */
    public static final int EU_TO_FE_RATE = ILongEnergyStorage.FE_PER_EU;
    /** The buffer in EU (until 0.1.11.0: 100,000 EU and a separate buffer of 400,000 FE). */
    public static final long CAPACITY = 200_000;
    /** The limits in EU/t, in cycle order. */
    public static final long[] LIMITS = {32, 128, 512, 2048};
    /** The dead bands of the bidirectional mode in percent of the buffer, in cycle order. */
    public static final int[] BANDS = {10, 25, 50};

    /** The direction of the energy across the interface (0.1.11.216: also the {@code mode} property of the block state). */
    public enum Mode implements StringRepresentable {
        EXPORT, IMPORT, BIDIRECTIONAL;

        @Override
        public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    }

    private Mode mode = Mode.EXPORT;
    private int band = 25;
    private long limit = 2048;
    /** The kept adapter of the block in front, and the face it was made for. */
    private FECompatTile frontAdapter;
    private Direction frontAdapterFace;
    private IEnergyStorage frontPort;

    public mio_icif_energy_converter_entity(BlockPos pos, BlockState state) {
        this(pos, state, mio_icif_block_entities.ENERGY_CONVERTER_ENTITY_TYPE.get());
    }

    public mio_icif_energy_converter_entity(BlockPos pos, BlockState state, BlockEntityType<?> type) {
        super(pos, state, type, CAPACITY, 2048, 2048, CableTier.EV);
        apply();
    }

    // ------------------------------------------------------------------ settings

    public Mode mode() { return mode; }
    public int band() { return band; }
    public long limit() { return limit; }

    /** The index of the limit in {@link #LIMITS} (the {@code limit} property of the block state). */
    public int limitIndex() {
        for (int i = 0; i < LIMITS.length; i++) if (LIMITS[i] == limit) return i;
        return LIMITS.length - 1;
    }

    /** The old mode flag (the block state until 0.1.11.215, still in the client tag): false for export, true otherwise. */
    public boolean getMode() { return mode != Mode.EXPORT; }

    /** Sets the mode and the dead band (10, 25 or 50; other values become 25). */
    public void setMode(Mode next, int nextBand) {
        next = next == null ? Mode.EXPORT : next;
        nextBand = validBand(nextBand);
        if (next == mode && nextBand == band) return;
        mode = next;
        band = nextBand;
        apply();
        changedSettings();
    }

    /** The next mode in the cycle: export, import, bidirectional 10 / 25 / 50 %, export. */
    public void cycleMode() {
        switch (mode) {
            case EXPORT -> setMode(Mode.IMPORT, band);
            case IMPORT -> setMode(Mode.BIDIRECTIONAL, BANDS[0]);
            case BIDIRECTIONAL -> {
                int index = Arrays.binarySearch(BANDS, band);
                if (index >= 0 && index + 1 < BANDS.length) setMode(Mode.BIDIRECTIONAL, BANDS[index + 1]);
                else setMode(Mode.EXPORT, band);
            }
        }
    }

    /** Sets the limit in EU/t (one of {@link #LIMITS}; other values become 2,048). */
    public void setLimit(long next) {
        next = validLimit(next);
        if (next == limit) return;
        limit = next;
        apply();
        changedSettings();
    }

    /** The next limit in the cycle. */
    public void cycleLimit() {
        for (int i = 0; i < LIMITS.length; i++) if (LIMITS[i] == limit) { setLimit(LIMITS[(i + 1) % LIMITS.length]); return; }
        setLimit(LIMITS[0]);
    }

    /** The highest of its limits; the direction and the limit are settings. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.main("spec.mio_icif.output", LIMITS[LIMITS.length - 1], SpecSheet.Unit.EU_PER_TICK, SpecSheet.Sense.UP_TO);
        out.words("spec.mio_icif.conversion", Component.translatable("spec.mio_icif.conversion.value", "1 EU", EU_TO_FE_RATE + " FE"), true);
    }

    /**
     * The mode as the player steps through it: export, import, then bidirectional with each band. The grid gives this block
     * no priority: it takes what the loads leave.
     */
    @Override
    protected void settings(SettingSheet out) {
        super.settings(out);
        out.without("setting.mio_icif.priority");
        int step = mode == Mode.EXPORT ? 0 : mode == Mode.IMPORT ? 1 : 2 + Math.max(0, Arrays.binarySearch(BANDS, band));
        out.choice("setting.mio_icif.grid_tie_mode", step, 0, 2 + BANDS.length,
            i -> setMode(i == 0 ? Mode.EXPORT : i == 1 ? Mode.IMPORT : Mode.BIDIRECTIONAL, i < 2 ? band : BANDS[i - 2]),
            i -> i < 2 ? Component.translatable("setting.mio_icif.grid_tie_mode." + (i == 0 ? "export" : "import"))
                : Component.translatable("setting.mio_icif.grid_tie_mode.bidirectional", BANDS[i - 2]));
        out.number("setting.mio_icif.grid_tie_limit", limit, 2048, LIMITS[0], LIMITS[LIMITS.length - 1], this::setLimit,
            v -> Component.literal(Quantity.exact(v) + " EU/t"));
    }

    private static int validBand(int value) {
        for (int candidate : BANDS) if (candidate == value) return value;
        return 25;
    }

    private static long validLimit(long value) {
        for (long candidate : LIMITS) if (candidate == value) return value;
        return 2048;
    }

    /** The budgets and the generator flag follow the settings. */
    private void apply() {
        energyStorage.setMaxReceive(limit);
        energyStorage.setMaxExtract(limit);
        if (mode == Mode.IMPORT) setAsPowerSource(limit); else setAsConsumer();
    }

    private void changedSettings() {
        setChanged();
        if (level != null && !level.isClientSide) {
            if (!syncState()) {
                BlockState state = getBlockState();
                level.sendBlockUpdated(worldPosition, state, state, 3);
            }
            // new SI faces, budgets or packet size: the grid reads the endpoint again
            refreshRegistration();
        }
    }

    /**
     * 0.1.11.216: the block state shows the mode and the limit (the model). Also checked every tick, so a state that
     * does not match (saved before 0.1.11.216, placed by a blueprint or a command) follows the interface at once.
     *
     * @return whether the state had to change
     */
    private boolean syncState() {
        BlockState state = getBlockState();
        if (level == null || !state.hasProperty(mio_icif_block_energy_converter.MODE) || !state.hasProperty(mio_icif_block_energy_converter.LIMIT)) return false;
        BlockState next = state.setValue(mio_icif_block_energy_converter.MODE, mode).setValue(mio_icif_block_energy_converter.LIMIT, limitIndex());
        if (next == state) return false;
        level.setBlock(worldPosition, next, 3);
        return true;
    }

    /** The lower edge of the bidirectional band in EU. */
    public long lowerEdge() { return CAPACITY * (100 - band) / 200; }

    /** The upper edge of the bidirectional band in EU. */
    public long upperEdge() { return CAPACITY * (100 + band) / 200; }

    public Direction getFrontFacing() {
        return getBlockState().getValue(mio_icif_block_energy_converter.FACING);
    }

    // ------------------------------------------------------------------ the SI side

    @Override
    public Direction exchangeFace() { return getFrontFacing(); }

    private int siFaces() { return 63 & ~(1 << getFrontFacing().ordinal()); }

    @Override
    public int exchangeInputs() { return mode == Mode.IMPORT ? 0 : siFaces(); }

    @Override
    public int exchangeOutputs() { return mode == Mode.EXPORT ? 0 : siFaces(); }

    @Override
    public boolean exchangeLoadsOnly() { return mode == Mode.BIDIRECTIONAL; }

    @Override
    public boolean exchangeSurplusOnly() { return mode == Mode.BIDIRECTIONAL; }

    /** One packet of the limit per tick, partial packets allowed. */
    @Override
    public EnergyPacketPolicy getEnergyPacketPolicy() { return new EnergyPacketPolicy(limit, 1, true); }

    /** The front is not an SI face. */
    @Override
    public boolean canConnect(@Nullable Direction side) {
        return side == null || side != getFrontFacing();
    }

    /** The EU capability of a face: the SI faces only (the front is FE only). */
    @SuppressWarnings("deprecation")
    public @Nullable CustomEUEnergyStorage siPort(@Nullable Direction side) {
        return side != null && side == getFrontFacing() ? null : getEnergyStorageCapability(side);
    }

    // ------------------------------------------------------------------ the front

    /**
     * Moves FE across the front once per tick: export hands out what the buffer holds, import takes in what the buffer
     * has room for, bidirectional moves the buffer back to its band. Nothing toward an SI node (the grid reaches it).
     */
    /** 0.1.11.3: ticks the front waits after a foreign failure (an exception, or a receipt out of range). */
    static final int FRONT_FAULT_PAUSE = 200;
    private static final org.slf4j.Logger LOGGER = LogUtils.getLogger();
    /** Game time until which the front rests after a failure (not saved: a reload tries again at once). */
    private long frontFaultUntil = Long.MIN_VALUE;
    private boolean frontFaultLogged;

    public void tick() {
        if (!(level instanceof ServerLevel server) || isRemoved()) return;
        syncState();
        long now = server.getGameTime();
        if (now < frontFaultUntil) return;
        // 0.1.11.3: an output whose receipt never came (the foreign block threw or answered out of range) stays debited
        // but stops blocking output after the pause; before, it latched all output of the interface for good
        if (scexFeBridge().uncertainOutput() != 0) scexFeBridge().writeOffUncertainOutput();
        try {
            tickFront(server);
            if (scexFeBridge().uncertainOutput() != 0) frontFaultUntil = now + FRONT_FAULT_PAUSE;   // a receipt out of range
        } catch (RuntimeException e) {
            // 0.1.11.3: a broken foreign energy block in front took the server down ("Ticking block entity")
            frontFaultUntil = now + FRONT_FAULT_PAUSE;
            if (!frontFaultLogged) {
                frontFaultLogged = true;
                LOGGER.warn("Grid-tie interface at {} in {}: the block in front failed an FE transfer; the front pauses {} ticks after each failure",
                    worldPosition, server.dimension().location(), FRONT_FAULT_PAUSE, e);
            }
        }
    }

    private void tickFront(ServerLevel server) {
        Direction front = getFrontFacing();
        BlockPos at = worldPosition.relative(front);
        if (server.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4) == null
                || !server.shouldTickBlocksAt(ChunkPos.asLong(at))) return;
        if (IndependentSiEnergy.controls(server.getBlockState(at))) return;
        if (frontAdapter == null || frontAdapterFace != front) {
            frontAdapter = new FECompatTile(server, at, front).retain();
            frontAdapterFace = front;
        }
        var ledger = scexFeBridge().ledger();
        int moved = 0;
        switch (mode) {
            case EXPORT -> moved = ledger.push(frontAdapter, this::live);
            case IMPORT -> moved = ledger.pull(frontAdapter, 0, this::live);
            case BIDIRECTIONAL -> {
                long stored = energyStorage.getAmount();
                if (stored > upperEdge()) moved = ledger.push(capped(frontAdapter, toFe(stored - upperEdge())), this::live);
                else if (stored < lowerEdge()) moved = ledger.pull(capped(frontAdapter, toFe(lowerEdge() - stored)), 0, this::live);
            }
        }
        if (moved > 0) {
            crossedAt = server.getGameTime();
            PerfCounters.add(PerfCounters.Kind.FE_GRID_TIE, moved);
        }
    }

    /** The last tick in which FE crossed the front (not saved): an interface that moves energy has no problem. */
    private long crossedAt = Long.MIN_VALUE / 2;
    private static final int IDLE_TICKS = 40;

    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        if (level == null) return;
        long now = level.getGameTime();
        if (now < frontFaultUntil) {
            out.add(MachineProblem.of(MachineProblem.Cause.HELD).about(Explain.about("front_fault"))
                .amount(0, (frontFaultUntil - now) / 20.0, MachineProblem.Unit.SECONDS));
            return;
        }
        BlockPos at = worldPosition.relative(getFrontFacing());
        if (now - crossedAt < IDLE_TICKS || !level.isLoaded(at)) return;
        if (IndependentSiEnergy.controls(level.getBlockState(at))) {
            out.add(MachineProblem.of(MachineProblem.Cause.NO_TARGET).about(Explain.about("front_si")));
            return;
        }
        if (frontAdapter == null) return;
        long stored = energyStorage.getAmount();
        switch (mode) {
            case EXPORT -> {
                if (stored > 0) out.add(frontTakesNone());
                else out.add(MachineProblem.of(MachineProblem.Cause.NO_POWER));
            }
            case IMPORT -> {
                if (stored >= CAPACITY) out.add(MachineProblem.of(MachineProblem.Cause.STORE_FULL));
                else out.add(frontGivesNone());
            }
            case BIDIRECTIONAL -> {   // between the edges it rests
                if (stored > upperEdge()) out.add(frontTakesNone());
                else if (stored < lowerEdge()) out.add(frontGivesNone());
            }
        }
    }

    /** The block in front is full, or it is none that takes FE. */
    private MachineProblem frontTakesNone() {
        return frontAdapter.canReceive() ? MachineProblem.of(MachineProblem.Cause.STORE_FULL)
            : MachineProblem.of(MachineProblem.Cause.NO_TAKER).about(Explain.about("front_takes_none"));
    }

    private static MachineProblem frontGivesNone() {
        return MachineProblem.of(MachineProblem.Cause.NO_POWER).about(Explain.about("front_gives_none"));
    }

    private boolean live() { return !isRemoved() && level != null; }

    private void crossed(int fe) {
        if (level != null) crossedAt = level.getGameTime();
        PerfCounters.add(PerfCounters.Kind.FE_GRID_TIE, fe);
    }

    private static long toFe(long eu) { return eu > Long.MAX_VALUE / EU_TO_FE_RATE ? Long.MAX_VALUE : eu * EU_TO_FE_RATE; }

    /** {@code target} limited to {@code fe} FE per call. */
    private static IEnergyStorage capped(IEnergyStorage target, long fe) {
        int cap = (int) Math.min(Integer.MAX_VALUE, Math.max(0, fe));
        return new IEnergyStorage() {
            @Override public int receiveEnergy(int amount, boolean simulate) { return target.receiveEnergy(Math.min(amount, cap), simulate); }
            @Override public int extractEnergy(int amount, boolean simulate) { return target.extractEnergy(Math.min(amount, cap), simulate); }
            @Override public int getEnergyStored() { return target.getEnergyStored(); }
            @Override public int getMaxEnergyStored() { return target.getMaxEnergyStored(); }
            @Override public boolean canReceive() { return cap > 0 && target.canReceive(); }
            @Override public boolean canExtract() { return cap > 0 && target.canExtract(); }
        };
    }

    /**
     * The FE capability of the front (the cables of other mods push into it or pull from it), or {@code null} on the
     * other faces. Import takes FE, export gives it, bidirectional only toward its band. Same budgets as the transfer of
     * {@link #tick()}.
     */
    public @Nullable IEnergyStorage frontFe(@Nullable Direction side) {
        if (side == null || side != getFrontFacing()) return null;
        if (frontPort == null) frontPort = new IEnergyStorage() {
            @Override public int receiveEnergy(int amount, boolean simulate) {
                if (mode == Mode.EXPORT || amount <= 0) return 0;
                long room = mode == Mode.IMPORT ? amount : toFe(Math.max(0, lowerEdge() - energyStorage.getAmount()));
                int taken = scexFeBridge().ledger().receive((int) Math.min(amount, room), simulate);
                if (!simulate && taken > 0) crossed(taken);
                return taken;
            }
            @Override public int extractEnergy(int amount, boolean simulate) {
                if (mode == Mode.IMPORT || amount <= 0) return 0;
                long held = mode == Mode.EXPORT ? amount : toFe(Math.max(0, energyStorage.getAmount() - upperEdge()));
                int given = scexFeBridge().ledger().extract((int) Math.min(amount, held), simulate);
                if (!simulate && given > 0) crossed(given);
                return given;
            }
            @Override public int getEnergyStored() { return FeLedger.fe(energyStorage.scexExactAmount()); }
            @Override public int getMaxEnergyStored() { return (int) Math.min(Integer.MAX_VALUE, toFe(CAPACITY)); }
            @Override public boolean canReceive() { return mode != Mode.EXPORT; }
            @Override public boolean canExtract() { return mode != Mode.IMPORT; }
        };
        return frontPort;
    }

    // ------------------------------------------------------------------ saving

    @Override
    protected void state(StateIO s) {
        super.state(s);
        // before 0.1.11.x the converter had one switch and an FE buffer; the switch still goes to the clients
        boolean importing = s.io("Mode", getMode(), StateIO.SYNC_ONLY);
        if (s.loading() && !s.has("GridTieMode")) {
            mode = importing ? Mode.IMPORT : Mode.EXPORT;
            int fe = s.tag().getInt("FEStored");
            if (fe >= EU_TO_FE_RATE) apiSetEnergy(Math.min(CAPACITY, apiGetStoredEnergy() + fe / EU_TO_FE_RATE));
        }
        mode = s.io("GridTieMode", mode);
        band = validBand(s.io("GridTieBand", band));
        limit = validLimit(s.io("GridTieLimit", limit));
        if (s.loading()) apply();
    }

    /** The client tag of the parent and the mode flag (the client shows the mode through the block state only). */
    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    // ------------------------------------------------------------------ IEnergyConverter

    @Override
    public EnergyType getInputType() { return mode == Mode.IMPORT ? EnergyType.FE : EnergyType.EU; }

    @Override
    public EnergyType getOutputType() { return mode == Mode.IMPORT ? EnergyType.EU : EnergyType.FE; }

    @Override
    public double getConversionRatio() { return mode == Mode.IMPORT ? 1.0 / EU_TO_FE_RATE : EU_TO_FE_RATE; }

    @Override
    public ICableTier getInputCableTier() { return CableTier.EV; }

    @Override
    public ICableTier getOutputCableTier() { return CableTier.EV; }

    /** The buffer in EU (all modes). */
    @Override
    public long getBufferAmount() { return energyStorage.getAmount(); }

    @Override
    public long getBufferCapacity() { return CAPACITY; }

    @Override
    public IMachineAPI.MachineType getMachineType() { return IMachineAPI.MachineType.ENERGY_CONVERTER; }
}
