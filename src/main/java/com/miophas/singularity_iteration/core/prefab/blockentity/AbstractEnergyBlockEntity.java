package com.miophas.singularity_iteration.core.prefab.blockentity;



import com.miophas.singularity_iteration.core.runtime.energy.EnergyFlow;
import com.miophas.singularity_iteration.core.runtime.machine.RunReport;
import net.minecraft.core.registries.BuiltInRegistries;
import com.miophas.singularity_iteration.core.api.energy.EnergyNodeRegistry;
import java.util.List;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.core.api.energy.ICableTier;
import com.miophas.singularity_iteration.core.api.energy.IEnergyStorageAccess;
import com.miophas.singularity_iteration.core.api.upgrade.tile.IUpgradableBlock;
import com.miophas.singularity_iteration.core.api.upgrade.tile.UpgradableProperty;
import com.miophas.singularity_iteration.core.runtime.energy.CustomEUEnergyStorage;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.api.energy.grid.*;
import com.miophas.singularity_iteration.core.runtime.energy.grid.*;
import com.miophas.singularity_iteration.core.api.energy.IEnergyTileAccess;
import com.miophas.singularity_iteration.core.api.machine.IMachineAPI;
import com.miophas.singularity_iteration.core.api.tool.IWrenchable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.Set;
import com.miophas.singularity_iteration.core.api.energy.EnergyProductionListeners;
import com.miophas.singularity_iteration.core.api.energy.IRemoteSwitchable;
import com.miophas.singularity_iteration.core.api.energy.grid.IEnergyConductor;
import com.miophas.singularity_iteration.core.api.energy.grid.ILoadPriority;
import com.miophas.singularity_iteration.core.api.energy.grid.LoadPriority;
import com.miophas.singularity_iteration.core.api.energy.storage.IEUEnergyStorage;
import com.miophas.singularity_iteration.core.api.machine.IEnergyBlock;
import com.miophas.singularity_iteration.core.api.machine.MachineStatus;
import com.miophas.singularity_iteration.core.runtime.PerfCounters;
import com.miophas.singularity_iteration.core.runtime.energy.DemandEnergySource;
import com.miophas.singularity_iteration.core.runtime.energy.FeMachineBridge;
import com.miophas.singularity_iteration.core.runtime.energy.IndependentSiEnergy;
import com.miophas.singularity_iteration.core.runtime.energy.engine.IndependentEnergyMode;
import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyAmount;
import java.util.ArrayList;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * <p><b>EN:</b> Base class of every EU block entity (machines, generators, storage, transformers).
 * It owns the EU storage, the network endpoint (source and sink) and the upgrade and wrench hooks.
 * It also owns the FE bridge for machines and storage, the remote switch of the Energy Management
 * Terminal and the front status lamp ({@link #machineStatus()}). The server computes the lamp state;
 * {@code MachineStatusTracker} syncs only changes; the client reads
 * {@link #clientMachineStatus()} (models, and since 0.1.8.1 the machine loop sounds).
 * <p><b>ZH:</b> 所有 EU 方块实体（机器、发电机、储能、变压器）的基类。负责 EU 存储、电网端点（源与汇）、升级与扳手挂钩、
 * 机器与储能的 FE 桥接、能源管理终端的远程开关，以及正面状态灯（{@link #machineStatus()}）。服务器计算状态灯，
 * {@code MachineStatusTracker} 只同步变化，客户端读取 {@link #clientMachineStatus()}（模型，以及自 0.1.8.1 起的机器循环音效）。
 * <p><b>JA:</b> すべての EU ブロックエンティティ（機械、発電機、蓄電、変圧器）の基底クラス。EU ストレージ、電力網の端点（供給と受電）、
 * アップグレードとレンチのフック、機械・蓄電の FE ブリッジ、エネルギー管理端末の遠隔スイッチ、正面ステータスランプ
 * （{@link #machineStatus()}）を持つ。ランプ状態はサーバーが計算し、{@code MachineStatusTracker} が変化だけを同期し、
 * クライアントは {@link #clientMachineStatus()} を読む（モデル、0.1.8.1 以降は機械ループ音も）。
 */
@SuppressWarnings("null")
public abstract class AbstractEnergyBlockEntity extends StatefulBlockEntity implements MenuProvider,
        IEnergySource, IEnergySink,
        IEnergyBlock,
        IUpgradableBlock, IWrenchable, IRemoteSwitchable,
        ILoadPriority {
    /** 0.1.10.10 (D7): counts server-side setChanged() calls for /mio_icif perf. */
    @Override
    public void setChanged() {
        if (level != null && !level.isClientSide)
            PerfCounters.add(PerfCounters.Kind.SET_CHANGED);
        super.setChanged();
    }

    
    /** Legacy implementation field. Addons should use getEnergyStorage() and the protected api* operations. */
    @org.jetbrains.annotations.ApiStatus.Internal
    /**
     * 0.1.11.13: generates {@code eu} EU (already scaled) into the storage as an exact amount on the independent network.
     * Never more than the room left. 0.1.11.272: the old grid's whole-EU path with its carried fraction is gone.
     *
     * @return the EU stored
     */
    protected double produce(double eu) {
        if (!(eu > 0)) return 0;
        double stored = energyStorage.scexGenerateEnergy(EnergyAmount.fromDouble(eu), false).toDouble();
        EnergyProductionListeners.fire(this, stored);   // 0.1.11.80
        return stored;
    }

    protected final CustomEUEnergyStorage energyStorage;
    private FeMachineBridge scexFe;
    private CustomEUEnergyStorage[] scexEuPorts;
    // The wrapper is a live view over this block entity; reuse it on hot API paths
    // instead of allocating a new adapter for every upgrade/energy query.
    private IEnergyTileAccess energyApi;
    @org.jetbrains.annotations.ApiStatus.Internal
    public final FeMachineBridge scexFeBridge() {
        if (scexFe == null) scexFe = new FeMachineBridge(this);
        return scexFe;
    }
    public IEnergyStorage scexFeCapability(@Nullable Direction side) {
        // Conductors, transformers and converter/multiblock proxy ports retain their own interfaces.
        if (!(this instanceof AbstractProcessingMachineBlockEntity) && !(this instanceof AbstractEnergyStorageBlockEntity)
                && !supportsFeCapability()) return null;
        return scexFeBridge().port(side);
    }
    
    protected boolean supportsFeCapability() { return false; }

    protected boolean isPowerSource = false;
    protected long powerOutput = 0;
    /** Cut from the grid by a remote switch (energy management terminal). */
    private boolean remoteDisabled;
    /** 0.1.10.22 (G4): priority of this load or storage block when the grid has too little energy; null while the player chose none. */
    @Nullable private LoadPriority loadPriority;

    /**
     * 0.1.11.475: the priority of this kind of block while the player chose none: critical for what protects a base or keeps other
     * things running. Nothing should be deferrable by itself: it would wait until every storage block is full. A player's choice
     * always counts.
     */
    protected LoadPriority naturalPriority() { return LoadPriority.NORMAL; }

    private LoadPriority unchosenPriority() { return IndependentEnergyMode.naturalPriorities() ? naturalPriority() : LoadPriority.NORMAL; }

    @Override
    public LoadPriority loadPriority() { return loadPriority == null ? unchosenPriority() : loadPriority; }

    /** 0.1.10.22 (G4): a new priority takes effect in the next grid round (it is an input of the round, not a topology change). */
    @Override
    public void setLoadPriority(LoadPriority priority) {
        if (priority == null || priority == loadPriority()) return;
        loadPriority = priority == unchosenPriority() ? null : priority;
        setChanged();
    }

    /** 0.1.11.475: how long the block keeps its working look after the work stopped. */
    private static final int LAMP_HOLD = 40;
    private long workedAt = Long.MIN_VALUE;

    /**
     * 0.1.11.475: shows on the block whether it works, every tick. A generator with a full store and a small load works in one tick
     * of many; its block changed with each of them, and every change draws the chunk again. Now it goes dark after two seconds.
     */
    protected final void showWorking(BooleanProperty lamp, boolean working) {
        if (level == null || level.isClientSide()) return;
        long now = level.getGameTime();
        if (working) workedAt = now;
        boolean lit = working || workedAt != Long.MIN_VALUE && now >= workedAt && now - workedAt < LAMP_HOLD;
        var state = level.getBlockState(worldPosition);
        if (state.hasProperty(lamp) && state.getValue(lamp) != lit) level.setBlock(worldPosition, state.setValue(lamp, lit), 3);
    }

    @Override
    public boolean isRemotelyDisabled() { return remoteDisabled; }

    @Override
    public void setRemotelyDisabled(boolean disabled) {
        if (remoteDisabled == disabled) return;
        remoteDisabled = disabled;
        setChanged();
        // Ports change: revoke routes now and republish the endpoint's faces.
        IndependentSiEnergy.conductorPortsChanged(this);
        IndependentSiEnergy.changed(this);
    }
    

    public AbstractEnergyBlockEntity(BlockPos pos, BlockState state, BlockEntityType<?> type) {
        this(pos, state, type, 10000, 100, 100, CableTier.LV);
    }
    
    public AbstractEnergyBlockEntity(BlockPos pos, BlockState state, BlockEntityType<?> type, 
                                 long capacity, long maxReceive, long maxExtract, CableTier cableTier) {
        super(type, pos, state);
        this.energyStorage = new CustomEUEnergyStorage(capacity, maxReceive, maxExtract, cableTier);
        this.energyStorage.scexSetNetworkControlled(IndependentSiEnergy.controls(state));
    }

    public AbstractEnergyBlockEntity(BlockPos pos, BlockState state, BlockEntityType<?> type,
                                 long capacity, long maxReceive, long maxExtract, ICableTier cableTier) {
        super(type, pos, state);
        this.energyStorage = new CustomEUEnergyStorage(capacity, maxReceive, maxExtract, CableTier.fromICableTier(cableTier));
        this.energyStorage.scexSetNetworkControlled(IndependentSiEnergy.controls(state));
    }
    
    @Override
    public void setLevel(Level level) {
        if (scexFe != null) scexFe.clear();
        if (energyStorage != null && this.level != level && energyStorage.scexNetworkControlled()) {
            energyStorage.scexRetireNetworkCell();
        }
        super.setLevel(level);
        if (energyStorage != null) {
            energyStorage.setBlockContext(level, worldPosition);
        }
    }

    // ------------------------------------------------------------------ status lamp
    /**
     * Server-side lifecycle listener of the status-lamp tracker (installed by the mod): called with
     * {@code true} when this machine loads and {@code false} when it is removed / unloaded.
     */
    @Nullable
    public static volatile BiConsumer<AbstractEnergyBlockEntity, Boolean> STATUS_LIFECYCLE;

    private MachineStatus clientMachineStatus =
        MachineStatus.OFF;

    /**
     * Server: the current lamp state. Default: green while the block's run flag (lit / active /
     * working / running) is set, dark otherwise. Machines and generators refine this.
     */
    public MachineStatus machineStatus() {
        return runFlag() ? MachineStatus.RUNNING
            : MachineStatus.OFF;
    }

    /** An energy terminal can switch the machine off from afar. */
    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        if (isRemotelyDisabled()) out.add(MachineProblem.of(MachineProblem.Cause.REMOTE_OFF));
    }

    /**
     * The tier that a cable at this source needs: the grid sends the packets of its profile, which for some generators are smaller than
     * those of the tier they were built with.
     */
    public final ICableTier packetTier() {
        ICableTier built = getEffectiveCableTier();
        long packet = isPowerSource ? EnergyNodeRegistry.generatorPacket(BuiltInRegistries.BLOCK.getKey(getBlockState().getBlock()), built.getPowerRating()) : built.getPowerRating();
        if (packet == built.getPowerRating()) return built;
        for (CableTier tier : CableTier.allTiers()) if (tier.getPowerRating() >= packet) return tier;
        return built;
    }

    /** The side of the grid it stands on, what it takes at most, and its buffer; nothing for a block without a connection. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        if (isPowerSource) out.voltage("spec.mio_icif.voltage_out", packetTier(),
            EnergyNodeRegistry.dynamicTier(BuiltInRegistries.BLOCK.getKey(getBlockState().getBlock())) ? SpecSheet.Sense.UP_TO : SpecSheet.Sense.EXACTLY);
        else if (getEffectiveMaxReceive() > 0) {
            out.voltage("spec.mio_icif.voltage_in", getEffectiveCableTier());
            out.detail("spec.mio_icif.input", getEffectiveMaxReceive(), SpecSheet.Unit.EU_PER_TICK, SpecSheet.Sense.UP_TO);
        } else return;
        if (getEffectiveCapacity() > 0) out.detail("spec.mio_icif.storage", getEffectiveCapacity(), SpecSheet.Unit.EU);
    }

    /** The priority in the grid; a generator takes it out again. */
    @Override
    protected void settings(SettingSheet out) {
        super.settings(out);
        out.choice("setting.mio_icif.priority", loadPriority().ordinal(), unchosenPriority().ordinal(), LoadPriority.values().length,
            i -> setLoadPriority(LoadPriority.values()[i]), i -> Component.translatable("gui.mio_icif.grid_panel.priority." + i));
    }

    /** True when the block state carries a set run flag (lit / active / working / running). */
    protected boolean runFlag() {
        BlockState state = getBlockState();
        // 0.1.10.10 (D2): the run flag properties of a block are found once, not by name every time
        for (var flag : RUN_FLAGS.computeIfAbsent(state.getBlock(), AbstractEnergyBlockEntity::runFlagsOf)) {
            if (state.getValue(flag)) return true;
        }
        return false;
    }

    /** The boolean properties named lit / active / working / running of each block. */
    private static final ConcurrentHashMap<Block,
        BooleanProperty[]> RUN_FLAGS = new ConcurrentHashMap<>();

    private static BooleanProperty[] runFlagsOf(Block block) {
        var found = new ArrayList<BooleanProperty>();
        for (var property : block.getStateDefinition().getProperties()) {
            if (property instanceof BooleanProperty flag) {
                String name = flag.getName();
                if (name.equals("lit") || name.equals("active") || name.equals("working") || name.equals("running")) found.add(flag);
            }
        }
        return found.toArray(new BooleanProperty[0]);
    }

    /** Client: lamp state last received from the server. */
    public MachineStatus clientMachineStatus() {
        return clientMachineStatus;
    }

    /** Client: applies a synced lamp state and re-meshes the block (only when it changed). */
    public void acceptClientMachineStatus(MachineStatus status) {
        if (status == null || status == clientMachineStatus) return;
        clientMachineStatus = status;
        if (level != null && level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 8);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide && STATUS_LIFECYCLE != null) STATUS_LIFECYCLE.accept(this, true);
        boolean isClient = level != null && level.isClientSide;
        // 0.1.11.272: a block that is not network owned (only the two zero-capacity fluid distributors) no longer posts
        // the old grid's tile events
        if (level != null && !isClient && energyStorage.scexNetworkControlled())
            IndependentSiEnergy.changed(this);
    }
    
    @Override
    public void setRemoved() {
        if (level != null && !level.isClientSide && STATUS_LIFECYCLE != null) STATUS_LIFECYCLE.accept(this, false);
        if (level != null && !level.isClientSide && energyStorage.scexNetworkControlled()) {
            IndependentSiEnergy.changed(this);
            energyStorage.scexRetireNetworkCell();
        }
        if (scexFe != null) scexFe.clear();
        super.setRemoved();
    }
    
    @Override
    public void clearRemoved() {
        super.clearRemoved();
        boolean isClient = level != null && level.isClientSide;
        if (level != null && !isClient && energyStorage.scexNetworkControlled())
            IndependentSiEnergy.changed(this);
    }

    public void refreshRegistration() {
        if (energyStorage.scexNetworkControlled()) IndependentSiEnergy.changed(this);
    }
    
    protected void setAsPowerSource(long powerOutput) {
        this.isPowerSource = true;
        this.powerOutput = powerOutput;
        this.energyStorage.setAsPowerSource(powerOutput);
    }
    
    protected void setAsConsumer() {
        this.isPowerSource = false;
        this.powerOutput = 0;
    }
    
    /** 0.1.11.455: a source reports what it makes and sends; {@link #reportedRating} and {@link #fuelSeconds} say the rest. */
    @Override
    public @Nullable RunReport runReport() {
        EnergyFlow flow = energyStorage.scexFlow();
        return flow == null || level == null || !isPowerSource ? null : flow.maker(level.getGameTime(), reportedRating(), fuelSeconds());
    }

    /** 0.1.11.455: the full output of this source in EU/t, for {@link #runReport}. */
    protected double reportedRating() { return powerOutput; }

    /** 0.1.11.455: how long the fuel of this source lasts as it burns now, in seconds; -1 for a source without fuel. */
    protected double fuelSeconds() { return -1; }

    public boolean isPowerSource() {
        return isPowerSource;
    }
    
    @Override
    public IMachineAPI.MachineType getMachineType() {
        return IMachineAPI.MachineType.CUSTOM;
    }

    @Override
    public IEnergyStorageAccess getEnergyStorage() {
        return energyStorage;
    }
    
    /** @deprecated Engine-only escape hatch. Use getEnergyStorage() for machine work, euPort(side) for transfers. */
    @Deprecated(since = "0.1.7.14", forRemoval = false)
    @org.jetbrains.annotations.ApiStatus.Internal
    public CustomEUEnergyStorage getEnergyStorageInternal() {
        return energyStorage;
    }

    // 0.1.11.366: named engine entry points for the mod's own content, so it no longer needs the whole storage object.
    // They are internal (runtime types), like getEnergyStorageInternal; the build rejects that call outside the engine.

    /**
     * Reserves {@code amount} EU for an effect. Commit or cancel the payment in the same server-thread operation.
     * Null when the storage cannot pay now (not enough EU, not loaded, not ticking).
     */
    @org.jetbrains.annotations.ApiStatus.Internal
    public final CustomEUEnergyStorage.@Nullable InternalPayment reserveEnergy(long amount) {
        return energyStorage.scexReserveInternal(amount);
    }

    /** Sets the most EU per tick the grid may take from this block (0 stops the output). */
    @org.jetbrains.annotations.ApiStatus.Internal
    public final void setOutputRate(long euPerTick) {
        energyStorage.setMaxExtract(euPerTick);
    }

    /** The stored energy with the part below one EU. */
    @org.jetbrains.annotations.ApiStatus.Internal
    public final EnergyAmount exactEnergy() {
        return energyStorage.scexExactAmount();
    }

    /** Takes an exact amount (with the part below one EU); returns what was taken. */
    @org.jetbrains.annotations.ApiStatus.Internal
    public final EnergyAmount useExactEnergy(
            EnergyAmount amount, boolean simulate) {
        return energyStorage.scexConsumeEnergy(amount, simulate);
    }

    /** The part below one EU as it is saved (for item data that keeps the stored energy). */
    @org.jetbrains.annotations.ApiStatus.Internal
    public final long savedEnergyFraction() {
        return energyStorage.scexSavedFraction();
    }
    
    protected long apiGetStoredEnergy() {
        return energyStorage.getAmount();
    }
    
    protected long apiGetMaxEnergy() {
        return energyStorage.getCapacity();
    }
    
    protected void apiSetEnergy(long amount) {
        energyStorage.setEnergy(amount);
    }
    
    protected long apiReceiveEnergy(long amount, boolean simulate) {
        return energyStorage.receive(amount, simulate);
    }
    
    protected long apiExtractEnergy(long amount, boolean simulate) {
        return energyStorage.extract(amount, simulate);
    }

    protected long apiUseEnergy(long amount, boolean simulate) {
        return energyStorage.consumeEnergyInternal(amount, simulate);
    }

    protected long apiGenerateEnergy(long amount, boolean simulate) {
        long stored = energyStorage.generateEnergyInternal(amount, simulate);
        if (!simulate) EnergyProductionListeners.fire(this, stored);   // 0.1.11.80
        return stored;
    }
    
    protected CableTier apiGetCableTier() {
        return energyStorage.getCableTier();
    }
    
    protected long apiGetMaxReceive() {
        return energyStorage.getMaxReceive();
    }
    
    protected long apiGetMaxExtract() {
        return energyStorage.getMaxExtract();
    }
    
    protected IEnergyTileAccess getEnergyAPI() {
        if (energyApi == null) {
            energyApi = new EnergyTileAccessWrapper();
        }
        return energyApi;
    }

    protected class EnergyTileAccessWrapper implements IEnergyTileAccess {
        @Override
        public Level getWorld() { return level; }
        
        @Override
        public BlockPos getPos() { return worldPosition; }
        
        @Override
        public long getStoredEnergy() { return apiGetStoredEnergy(); }
        
        @Override
        public long getMaxEnergy() { return apiGetMaxEnergy(); }
        
        @Override
        public long getOfferedEnergy() { return (long) AbstractEnergyBlockEntity.this.getOfferedEnergy(); }
        
        @Override
        public long getDemandedEnergy() { return (long) AbstractEnergyBlockEntity.this.getDemandedEnergy(); }
        
        @Override
        public int getSourceTier() { return AbstractEnergyBlockEntity.this.getSourceTier(); }
        
        @Override
        public int getSinkTier() { return AbstractEnergyBlockEntity.this.getSinkTier(); }
        
        @Override
        public Optional<ICableTier> getCableTier() { return Optional.ofNullable(apiGetCableTier()); }
        
        @Override
        public boolean acceptsEnergyFrom(Direction direction) {
            return !isPowerSource;
        }
        
        @Override
        public boolean emitsEnergyTo(Direction direction) {
            return isPowerSource;
        }
        
        @Override
        public boolean isSource() { return isPowerSource; }
        
        @Override
        public boolean isSink() { return !isPowerSource; }
        
        @Override
        public boolean isConductor() { return false; }
        
        @Override
        public long chargeEnergy(long amount, boolean simulate) {
            return apiReceiveEnergy(amount, simulate);
        }
        
        @Override
        public long dischargeEnergy(long amount, boolean simulate) {
            return apiExtractEnergy(amount, simulate);
        }

        @Override
        public long useEnergy(long amount, boolean simulate) {
            return apiUseEnergy(amount, simulate);
        }

        @Override
        public long generateEnergy(long amount, boolean simulate) {
            return apiGenerateEnergy(amount, simulate);
        }
        
        @Override
        public boolean setEnergy(long amount) {
            apiSetEnergy(amount);
            return true;
        }
        
        @Override
        public boolean setCapacity(long capacity) {
            energyStorage.setCapacity(capacity);
            return true;
        }
        
        @Override
        public long getMaxReceive() { return apiGetMaxReceive(); }
        
        @Override
        public long getMaxExtract() { return apiGetMaxExtract(); }
    }

    public static void tick(Level level, BlockPos pos, BlockState state, AbstractEnergyBlockEntity blockEntity) {
        if (level.isClientSide()) return;
    }
    
    public long getPowerOutput() {
        return isPowerSource ? powerOutput : 0;
    }

    @Override
    public ICableTier getEffectiveCableTier() {
        return (ICableTier) apiGetCableTier();
    }

    public long getEffectiveCapacity() {
        return apiGetMaxEnergy();
    }

    public long getEffectiveMaxReceive() {
        return apiGetMaxReceive();
    }
    
    public void triggerOverloadExplosion() {
        energyStorage.triggerOverloadExplosion();
    }
    
    @Override
    protected void state(StateIO s) {
        super.state(s);
        long energy = s.io("energy", apiGetStoredEnergy(), StateIO.SYNC);
        if (s.loading()) apiSetEnergy(energy);
        // a client needs the fraction only for a buffer that the network pays
        long fraction = s.io("scex_energy_fraction", energyStorage.scexSavedFraction(), energyStorage.scexNetworkControlled() ? StateIO.SYNC : 0);
        if (s.loading()) energyStorage.scexLoadFraction(s.has("scex_energy_fraction") ? fraction : 0);
        if (scexFe != null || s.has("scex_fe_uncertain_output")) {   // the bridge is made when something asks for FE
            int uncertainFe = s.io("scex_fe_uncertain_output", scexFe == null ? 0 : scexFe.uncertainOutput(), StateIO.PLACE);
            if (s.loading() && (uncertainFe != 0 || scexFe != null)) scexFeBridge().loadUncertainOutput(uncertainFe);
        }
        s.io("cable_tier", apiGetCableTier().name, StateIO.SYNC, StateIO.PLACE);   // for readers; the tier comes from the block
        isPowerSource = s.io("is_power_source", isPowerSource, StateIO.SYNC, StateIO.PLACE);
        powerOutput = s.io("power_output", powerOutput, StateIO.SYNC, StateIO.PLACE);
        remoteDisabled = s.opt("remote_disabled", remoteDisabled, false, StateIO.PLACE);
        var priority = s.opt("load_priority", loadPriority(), unchosenPriority());
        if (s.loading()) loadPriority = priority == unchosenPriority() ? null : priority;
    }

    @Override
    public Component getDisplayName() {
        return MachineMenuBlock.titleOf(this, "container.mio_icif.energy_block");   // 0.1.11.415: the block's table first
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInventory, Player player) {
        return MachineMenuBlock.menuOf(id, playerInventory, this);
    }

    /** Public transfer port sharing direction checks and the native/FE ledger. */
    public IEUEnergyStorage euPort(@Nullable Direction side) {
        return getEnergyStorageCapability(side);
    }

    /** @deprecated Historical JVM descriptor; addons should use euPort(side). */
    @Deprecated(since = "0.1.7.14", forRemoval = false)
    @org.jetbrains.annotations.ApiStatus.Internal
    public CustomEUEnergyStorage getEnergyStorageCapability(@Nullable Direction side) {
        // Keep the historical JVM descriptor without exposing the controlled
        // balance directly. All external EU faces share the native/item/FE ledger.
        if (scexEuPorts == null) scexEuPorts = new CustomEUEnergyStorage[7];
        int index = side == null ? 6 : side.ordinal();
        if (scexEuPorts[index] == null) scexEuPorts[index] = new LedgerEuPort(side);
        return scexEuPorts[index];
    }

    private final class LedgerEuPort extends CustomEUEnergyStorage {
        private final @Nullable Direction side;

        private LedgerEuPort(@Nullable Direction side) {
            super(AbstractEnergyBlockEntity.this.energyStorage);
            this.side = side;
        }

        private boolean live() {
            if (!energyStorage.scexNetworkControlled() || isRemoved()
                    || !(AbstractEnergyBlockEntity.this.level instanceof ServerLevel world)
                    || !world.getServer().isSameThread()) return false;
            var pos = worldPosition;
            var chunk = world.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
            return chunk != null && world.shouldTickBlocksAt(ChunkPos.asLong(pos))
                && chunk.getBlockEntity(pos, LevelChunk.EntityCreationType.CHECK)
                    == AbstractEnergyBlockEntity.this;
        }

        private boolean accepts() {
            if (!live() || AbstractEnergyBlockEntity.this instanceof IEnergyConductor
                    || !AbstractEnergyBlockEntity.this.canConnect(side)) return false;
            if (AbstractEnergyBlockEntity.this instanceof AbstractEnergyStorageBlockEntity box)
                // Legacy wireless input queries the aggregate (null) EU port.
                return side == null || box.canConsumePowerFromSide(side);
            return !AbstractEnergyBlockEntity.this.isPowerSource();
        }

        private boolean emits() {
            if (!live() || AbstractEnergyBlockEntity.this instanceof IEnergyConductor
                    || !AbstractEnergyBlockEntity.this.canConnect(side)) return false;
            if (AbstractEnergyBlockEntity.this instanceof AbstractEnergyStorageBlockEntity box)
                return side == null || box.canProvidePowerFromSide(side);
            if (AbstractEnergyBlockEntity.this instanceof DemandEnergySource demand
                    && (demand.outputFaces() & (side == null ? 63 : 1 << side.ordinal())) == 0) return false;
            return AbstractEnergyBlockEntity.this.isPowerSource();
        }

        @Override public long receive(long amount, boolean simulate) { return accepts() ? scexFeBridge().receiveWholeEu(amount, simulate) : 0; }
        @Override public long extract(long amount, boolean simulate) { return emits() ? scexFeBridge().extractWholeEu(amount, simulate) : 0; }
        @Override public boolean canReceive() { return accepts() && energyStorage.getMaxReceive() > 0; }
        @Override public boolean canExtract() { return emits() && energyStorage.isOutputEnabled() && energyStorage.getMaxExtract() > 0 && scexFeBridge().uncertainOutput() == 0; }
        @Override public boolean canConnect(CableTier tier) { return (accepts() || emits()) && energyStorage.canConnect(tier); }
        @Override public long getAmount() { return energyStorage.getAmount(); }
        @Override public long getCapacity() { return energyStorage.getCapacity(); }
        @Override public int getEnergyStored() { return energyStorage.getEnergyStored(); }
        @Override public int getMaxEnergyStored() { return energyStorage.getMaxEnergyStored(); }
        @Override public long getMaxReceive() { return accepts() ? energyStorage.getMaxReceive() : 0; }
        @Override public long getMaxExtract() { return emits() ? energyStorage.getMaxExtract() : 0; }
        @Override public long getPowerOutput() { return energyStorage.getPowerOutput(); }
        @Override public boolean isPowerSource() { return energyStorage.isPowerSource(); }
        @Override public boolean isOutputEnabled() { return energyStorage.isOutputEnabled(); }
        @Override public CableTier getCableTier() { return energyStorage.getCableTier(); }
        @Override public long getPowerRating() { return energyStorage.getPowerRating(); }
        @Override public boolean isOverloaded(long power) { return energyStorage.isOverloaded(power); }
        @Override public long extractPowerForConsumer(long amount, boolean simulate) { return extract(amount, simulate); }
        @Override public long useEnergy(long amount, boolean simulate) { return extract(amount, simulate); }
        @Override public long generateEnergy(long amount, boolean simulate) { return receive(amount, simulate); }
        @Override public long consumeEnergyInternal(long amount, boolean simulate) { return extract(amount, simulate); }
        @Override public long generateEnergyInternal(long amount, boolean simulate) { return receive(amount, simulate); }

        // Administrative setters are not transfer APIs. In particular, do not
        // let an old addon overwrite the real balance or create a second one.
        private UnsupportedOperationException readOnlyPolicy() {
            return new UnsupportedOperationException("Use receive/extract on the sided EU capability");
        }
        @Override public void setStored(long amount) { throw readOnlyPolicy(); }
        @Override public void setEnergy(long amount) { throw readOnlyPolicy(); }
        @Override public void setCapacity(long capacity) { throw readOnlyPolicy(); }
        @Override public void setMaxReceive(long amount) { throw readOnlyPolicy(); }
        @Override public void setMaxExtract(long amount) { throw readOnlyPolicy(); }
        @Override public void setAsPowerSource(long output) { throw readOnlyPolicy(); }
        @Override public void setOutputEnabled(boolean enabled) { throw readOnlyPolicy(); }
        @Override public void setBlockContext(Level owner, BlockPos pos) { throw readOnlyPolicy(); }
        @Override public void triggerOverloadExplosion() { throw readOnlyPolicy(); }
    }

    /**
     * 0.1.11.272: the old grid's endpoint methods. The independent network moves the energy of every owned block itself, so
     * these answer as a block outside it: nothing offered, nothing wanted.
     */
    @Override
    public double getOfferedEnergy() { return 0.0D; }

    @Override
    public int getSourceTier() {
        if (!isPowerSource) return -1;
        return EnergyNetGlobal.cableTierToSourceTier((CableTier) getEffectiveCableTier());
    }

    @Override
    public double getDemandedEnergy() { return 0.0D; }

    @Override
    public int getSinkTier() {
        return EnergyNetGlobal.cableTierToSourceTier((CableTier) getEffectiveCableTier());
    }

    @Override
    public double injectEnergy(Direction direction, double amount, double voltage) { return amount; }

    // ==================== IUpgradableBlock implementation ====================

    @Override
    public long getEnergy() {
        return apiGetStoredEnergy();
    }

    @Override
    public boolean useEnergy(long amount) {
        return apiUseEnergy(amount, false) >= amount;
    }

    @Override
    public Set<UpgradableProperty> getUpgradableProperties() {
        return Set.of(UpgradableProperty.values());
    }

    // ==================== IEnergyBlock implementation ====================

    @Override
    public long useEnergy(long amount, boolean simulate) {
        return apiUseEnergy(amount, simulate);
    }

    @Override
    public long generateEnergy(long amount, boolean simulate) {
        return apiGenerateEnergy(amount, simulate);
    }

    @Override
    public boolean canConnect(@Nullable Direction side) {
        return true;
    }

    @Override
    public Level getLevel() {
        return level;
    }

    @Override
    public BlockPos getBlockPos() {
        return worldPosition;
    }

    @Override
    public BlockState getBlockState() {
        return super.getBlockState();
    }
}
