package com.miophas.singularity_iteration.core.prefab.blockentity;

import com.miophas.singularity_iteration.core.runtime.machine.RunReport;
import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import net.minecraft.network.chat.Component;
import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import com.miophas.singularity_iteration.core.api.machine.ProcessCost;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.prefab.inventory.ItemHandlerContainer;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.api.energy.ICableTier;
import com.miophas.singularity_iteration.core.api.energy.IEnergyTileAccess;
import com.miophas.singularity_iteration.core.api.energy.WirelessEnergySources;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.api.item.IItemAPI;
import com.miophas.singularity_iteration.core.api.machine.IMachineUpgradeStats;
import com.miophas.singularity_iteration.core.api.machine.INeighbourSignalTracking;
import com.miophas.singularity_iteration.core.api.machine.IProducerBlock;
import com.miophas.singularity_iteration.core.api.machine.ISlotLayout;
import com.miophas.singularity_iteration.core.api.machine.IWorkCompleteCallback;
import com.miophas.singularity_iteration.core.api.machine.MachineStatus;
import com.miophas.singularity_iteration.core.api.recipe.IRecipeAPI;
import com.miophas.singularity_iteration.core.platform.neoforge.CoreSounds;
import com.miophas.singularity_iteration.core.prefab.inventory.ISlotValidator;
import com.miophas.singularity_iteration.core.prefab.inventory.MachineItemHandler;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotType;
import com.miophas.singularity_iteration.core.prefab.item.EmergencyChargePolicy;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.core.runtime.PerfCounters;
import com.miophas.singularity_iteration.core.runtime.energy.FeMachineBridge;
import com.miophas.singularity_iteration.core.runtime.processing.ItemMoves;
import com.miophas.singularity_iteration.core.runtime.processing.MachineSleep;
import com.miophas.singularity_iteration.core.runtime.processing.RecipeSlots;
import com.miophas.singularity_iteration.core.runtime.machine.Momentum;
import com.miophas.singularity_iteration.core.runtime.machine.RunMeter;
import com.miophas.singularity_iteration.core.runtime.upgrade.MachineUpgradeStats;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Containers;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * <p><b>EN:</b> Base class of the electric production machines (EU, no fuel). It gives the work
 * progress, the slot layout and the Container / WorldlyContainer access for hoppers and pipes. It
 * also plays the completion cue ({@link #playCompletionCue()}, at most once per
 * {@link #COMPLETE_SOUND_COOLDOWN} ticks). Recipe lookup and energy operations go through the API layer. Subclasses override the
 * protected methods to change the behavior, so addons can extend a machine safely.
 * <p><b>ZH:</b> 电力生产机器（使用 EU，不用燃料）的基类。提供工作进度、槽位布局、供漏斗与管道使用的 Container / WorldlyContainer 访问，
 * 以及完成提示音（{@link #playCompletionCue()}，每 {@link #COMPLETE_SOUND_COOLDOWN} tick 最多一次）。配方查询与能量操作经由 API 层。
 * 子类覆盖受保护方法来改变行为，因此附属可以安全地扩展机器。
 * <p><b>JA:</b> 電気式の生産機械（EU を使い、燃料は使わない）の基底クラス。作業進捗、スロット配置、ホッパーとパイプ用の
 * Container / WorldlyContainer アクセス、完了音（{@link #playCompletionCue()}、{@link #COMPLETE_SOUND_COOLDOWN} tick に最大 1 回）を提供する。
 * レシピ検索と電力操作は API 層を通す。サブクラスは protected メソッドを上書きして動作を変えるので、アドオンは安全に機械を拡張できる。
 */
@SuppressWarnings("null")
public abstract class AbstractProcessingMachineBlockEntity extends AbstractEnergyBlockEntity implements ItemHandlerContainer, WorldlyContainer, ISlotValidator, IProducerBlock {
    protected final SlotLayout slotLayout;
    protected MachineItemHandler itemHandler;

    // Capability wrappers are immutable views; reuse one per side instead of allocating on every lookup.
    private final EnumMap<Direction, SidedItemHandler> sidedItemHandlers = new EnumMap<>(Direction.class);
    private SidedItemHandler unsidedItemHandler;

    // SlotLayout is immutable. Keep the hot-path index arrays once per machine instead
    // of allocating a new int[] for every recipe and automation check.
    private final int[] inputSlotIndices;
    private final int[] outputSlotIndices;
    private final int[] sideSlotIndices;
    protected final int slotCount;
    protected int progress;
    protected int maxProgress;
    protected final int baseMaxProgress;
    protected final long baseMaxReceive;
    protected final long baseCapacity;
    protected final long energyPerTick;
    protected boolean isWorking;

    /** What was in the input slots, to set the progress back when it changes. */
    protected ItemStack[] lastInputStacks;
    protected IMachineUpgradeStats upgradeStats = MachineUpgradeStats.empty();

    /** 0.1.11.158: wireless upgrades in the upgrade slots (see {@link #chargeWirelessly()}). */
    protected int wirelessUpgrades;

    // Upgrade slots change infrequently; rebuild the immutable snapshot only after a slot mutation.
    private boolean upgradeStatsDirty = true;

    /** The parts of the machine that have a state of their own. */
    private final MachineAutomation automation = new MachineAutomation(this);
    final WorkCycle cycle = new WorkCycle(this);
    final IdleSleep sleep = new IdleSleep(this);
    private final Overclock overclock = new Overclock(this);
    final Drive drive = new Drive(this);
    private final RedstoneInput redstone = new RedstoneInput();
    private final LitLamp lamp = new LitLamp();

    /**
     * Simplified constructor, for NeoForge BlockEntityType.Builder.of().
     *
     * <p>This constructor uses the default configuration. Use it for machines such as GenericMachineBlockEntity that
     * are created through a BlockEntityType. The real configuration comes from MachineRegistry in onLoad().
     */
    public AbstractProcessingMachineBlockEntity(BlockPos pos, BlockState state, BlockEntityType<?> type) {
        this(pos, state, type, 10000, 100, 100, 200,
             SlotLayout.builder().input(1).output(1).build(), 10, CableTier.LV);
    }

    public AbstractProcessingMachineBlockEntity(BlockPos pos, BlockState state, BlockEntityType<?> type,
                             long capacity, long maxReceive, long maxExtract,
                              int maxProgress, SlotLayout slotLayout, long energyPerTick, CableTier cableTier) {
        super(pos, state, type, capacity, maxReceive, maxExtract, cableTier);
        energyStorage.scexOnSpent(drive::spent);   // 0.1.11.455: one meter, whichever way the machine pays
        this.baseMaxProgress = maxProgress;
        this.baseMaxReceive = maxReceive;
        this.maxProgress = maxProgress;
        this.baseCapacity = capacity;
        this.energyPerTick = energyPerTick;
        this.slotLayout = slotLayout;
        this.slotCount = slotLayout.getTotalSlots();
        this.inputSlotIndices = slotLayout.getSlotsOfType(SlotType.INPUT);
        this.outputSlotIndices = slotLayout.getSlotsOfType(SlotType.OUTPUT);
        this.sideSlotIndices = Stream.of(inputSlotIndices, slotLayout.getSlotsOfType(SlotType.BATTERY), outputSlotIndices)
            .flatMapToInt(Arrays::stream).toArray();
        setAsConsumer();
        this.itemHandler = createItemHandler(slotLayout);
    }

    public AbstractProcessingMachineBlockEntity(BlockPos pos, BlockState state, BlockEntityType<?> type,
                             long capacity, long maxReceive, long maxExtract,
                             int maxProgress, ISlotLayout slotLayout, long energyPerTick, ICableTier cableTier) {
        this(pos, state, type, capacity, maxReceive, maxExtract, maxProgress,
             SlotLayout.fromISlotLayout(slotLayout), energyPerTick, CableTier.fromICableTier(cableTier));
    }

    // ------------------------------------------------------------------ the tick

    public static void tick(Level level, BlockPos pos, BlockState state, AbstractProcessingMachineBlockEntity blockEntity) {
        if (level.isClientSide()) return;
        blockEntity.holdChanges();
        try { blockEntity.fullTick(level, pos, state); } finally { blockEntity.releaseChanges(); }
    }

    private void fullTick(Level level, BlockPos pos, BlockState state) {
        long now = level.getGameTime();
        // 0.1.10.8: an idle machine sleeps. Its automation upgrades keep running; what they move wakes it at the next tick.
        if (sleep.skips(now)) {
            chargeWirelessly();
            handleAutomationUpgrades();
            return;
        }
        long stampBefore = sleep.stamp;
        PerfCounters.add(PerfCounters.Kind.MACHINE_TICKS);
        recalculateUpgradeStats();
        chargeWirelessly();
        AbstractEnergyBlockEntity.tick(level, pos, state, this);
        checkInputChanged();
        onTick();
        boolean allowed = canWorkRedstone();
        if (allowed) tickProduction();
        else { stopWork(); drive.rest(); }
        handleBatterySlot();
        handleAutomationUpgrades();   // also while redstone stops the machine
        tickWorkSound(level, pos);
        sleep.afterTick(now, allowed, stampBefore);
    }

    private void tickWorkSound(Level level, BlockPos pos) {
        if (!isWorking) { workSoundTick = 0; return; }
        if (++workSoundTick < WORK_SOUND_INTERVAL) return;
        workSoundTick = 0;
        SoundEvent sound = getWorkSound();
        if (sound != null) level.playSound(null, pos, sound, SoundSource.BLOCKS, 0.5F, 1.0F);
    }

    @Override
    public void serverTick() {
        if (getLevel() == null || getLevel().isClientSide) return;
        tick(getLevel(), getBlockPos(), getBlockState(), this);
    }

    /** Called once in every full tick, before the production. */
    protected void onTick() { }

    /**
     * 0.1.11.437: how often changes are held now (nested), and whether one waits. A tick changes the same machine many times
     * (operations, slots, upgrades), and every {@code setChanged()} asks twelve blocks around it whether a comparator reads
     * the machine: 45 % of the time of a hall of overclocked machines. Held, they become one call at the end of the tick.
     */
    private int changesHeld;
    private boolean changeWaits;

    final void holdChanges() { changesHeld++; }

    final void releaseChanges() {
        if (--changesHeld > 0 || !changeWaits) return;
        changeWaits = false;
        super.setChanged();
    }

    @Override
    public void setChanged() {
        sleep.stamp++;   // 0.1.10.8: wakes a sleeping machine
        if (changesHeld > 0) changeWaits = true;   // 0.1.11.437: once at the end of the tick
        else super.setChanged();
    }

    // ------------------------------------------------------------------ work: what a machine overrides

    /** Whether the machine can work now: its input, its output room, its energy. */
    protected abstract boolean canWork();

    /** One tick of work; at the end of an operation it takes the input, puts the output and calls {@link #finishWork()}. */
    protected abstract void doWork();

    /**
     * Whether the input matches a recipe; when it does not, the progress goes back to 0. The default says yes, so a machine
     * without recipes keeps its progress.
     */
    protected boolean hasValidRecipe() { return true; }

    /**
     * Whether the progress goes back to 0 while the machine cannot work. Default: the input is gone or matches no recipe; a
     * loss of power keeps it.
     */
    protected boolean shouldResetProgress() {
        int[] slots = getInputSlots();
        return slots.length > 0 && (itemHandler.getStackInSlot(slots[0]).isEmpty() || !hasValidRecipe());
    }

    protected void stopWork() { isWorking = false; }

    /** The end of one operation. */
    protected void finishWork() {
        countFinishedOperation();   // 0.1.11.2: counted for the work cycle dispatch
        progress = 0;
        isWorking = false;
        cycle.noteTime();
        playCompletionCue();
    }

    /**
     * The production of one tick, when redstone allows it: one operation over several ticks, or several operations in one tick
     * once the overclock makes them shorter than that. A machine with its own heat, fluid or continuous work overrides it.
     */
    protected void tickProduction() {
        if (runsParallel()) { tickParallel(); return; }
        overclock.rest();
        cycle.tick();
    }

    /** Adds the progress of this tick while the machine works; else the progress stays where it is. */
    protected void updateProgress() {
        if (isWorking) advanceProgress();
    }

    /**
     * 0.1.11.455: adds the work of this tick to the progress. What goes past the end of the operation is kept for the next
     * one, so a fast machine no longer loses a part of a tick with every operation.
     */
    protected final void advanceProgress() {
        int step = takeProgressStep(), room = Math.max(0, maxProgress - progress);
        if (step > room && followsSupply()) overclock.keep(step - room);
        progress += Math.min(step, room);
    }

    /**
     * Sets the progress back when another item (or other data) is in an input slot. A change of the count does not, so
     * automation can add more of the same item.
     */
    protected void checkInputChanged() {
        int[] slots = getInputSlots();
        if (slots.length == 0) return;
        if (lastInputStacks != null && lastInputStacks.length == slots.length) {
            int i = 0;
            while (i < slots.length && ItemMoves.same(itemHandler.getStackInSlot(slots[i]), lastInputStacks[i])) i++;
            if (i == slots.length) return;
            progress = 0;
            isWorking = false;
            closeWorkCycle();   // 0.1.11.2
        }
        lastInputStacks = new ItemStack[slots.length];
        for (int i = 0; i < slots.length; i++) lastInputStacks[i] = itemHandler.getStackInSlot(slots[i]).copy();
    }

    /**
     * Starts the work by force (for API calls).
     */
    public void forceStartWork() {
        // 0.1.11.3: a forced start opens a work cycle like any start (upgrades and MachineWorkStartEvent are asked;
        // a hold keeps the machine stopped). It used to skip both.
        if (!cycle.open && progress == 0 && !beginWorkCycle()) return;
        this.isWorking = true;
        this.progress = Math.min(this.progress + 1, this.maxProgress);
    }

    /**
     * Stops the work by force (for API calls).
     */
    public void forceStopWork() {
        this.isWorking = false;
        this.progress = 0;
        closeWorkCycle();   // 0.1.11.3: the next run starts a new cycle (it kept the old factors and recipe)
    }

    public int getProgress() { return progress; }

    public int getMaxProgress() { return maxProgress; }

    /** The length of an operation without upgrades. */
    public int getBaseMaxProgress() { return baseMaxProgress; }

    /** The progress in percent. */
    public int getWorkProgress() { return maxProgress <= 0 ? 0 : progress * 100 / maxProgress; }

    /**
     * Progress for the GUI. An overclocked machine can finish an operation in the same tick in
     * which it starts the next one, so the progress the client receives is always 0 and the bar
     * looked still (0.1.10.5 report: the recycler). Right after an operation the bar shows full.
     */
    public int getDisplayProgress() { return progress == 0 && cycle.justFinished() ? maxProgress : progress; }

    public boolean isWorking() { return isWorking; }

    /** The items processed so far, for a machine that counts them. */
    public long getTotalProcessed() { return 0; }

    // ------------------------------------------------------------------ work cycles and their upgrades (WorkCycle)

    /**
     * 0.1.11.2: the id of the recipe that the machine uses now, or null (default) when it has no recipe concept.
     * {@link com.miophas.singularity_iteration.core.api.upgrade.tile.WorkCycleContext#recipeId()} reports it.
     * Called on the server only, at most once per cycle start and only when a work cycle upgrade is installed.
     */
    protected @Nullable ResourceLocation currentRecipeId() {
        return null;
    }

    /** 0.1.11.2: ticks of one cycle with the installed upgrades, before the cycle factors. */
    protected int workCycleBaseTicks() {
        int ticks = cycle.unscaledTicks();
        return Math.max(1, (int) Math.ceil(ticks / exactProgressPerTick() - 1e-9));   // 0.1.11.111: exact 0.7^n
    }

    /** 0.1.11.2: the duration factor of the open cycle (1 when none). */
    public final float getCycleDurationFactor() { return cycle.duration; }

    /** 0.1.11.2: the energy factor of the open cycle (1 when none). */
    public final float getCycleEnergyFactor() { return cycle.energy; }

    /** 0.1.11.2: {@code ticks} with the duration factor of the open cycle; records {@code ticks} as the unscaled length. */
    protected final int cycleScaledTicks(int ticks) {
        return cycle.scaledTicks(ticks);
    }

    /** 0.1.11.2: {@code euPerTick} with the energy factor of the open cycle. */
    protected final long cycleScaledEnergy(long euPerTick) {
        return cycle.scaledEnergy(euPerTick);
    }

    /**
     * 0.1.11.2: starts a work cycle. Asks the work cycle upgrades and posts MachineWorkStartEvent; false when one of
     * them holds (the cycle stays closed and the machine asks again in the next tick). On true the cycle factors apply.
     */
    protected final boolean beginWorkCycle() {
        return cycle.begin();
    }

    /** 0.1.11.2: ends the open cycle (its factors no longer apply). */
    protected final void closeWorkCycle() {
        cycle.close();
    }

    /** 0.1.11.2: true while a cycle is open. */
    public final boolean isWorkCycleOpen() { return cycle.open; }

    /**
     * 0.1.11.2: the end of {@code operations} operations that made an output: calls the work cycle upgrades and posts
     * MachineWorkCompleteEvent once for each, then closes the cycle.
     */
    protected final void completeWorkCycles(int operations) {
        cycle.complete(operations);
    }

    /** Operations finished through {@link #finishWork()} so far (for the cycle dispatch of subclasses with their own scheduler). */
    protected final int finishedOperations() { return cycle.finished; }

    /**
     * 0.1.11.3: counts one finished operation that made an output, for a machine that ends its operation without
     * {@link #finishWork()} (it sets the progress back itself). The default scheduler then calls the work cycle
     * upgrades' {@code onCycleComplete} and posts MachineWorkCompleteEvent, as for {@code finishWork()}.
     */
    protected final void countFinishedOperation() {
        cycle.finished++;
        drive.meter.operations(1);
    }

    /**
     * 0.1.11.3: takes the recipe the machine uses now as the recipe of the open cycle, when a work cycle upgrade asked
     * for it. A machine that keeps its progress when the input is swapped for another valid recipe calls this right
     * before it completes, so {@code onCycleComplete} reports the recipe that made the output. The factors stay.
     */
    protected final void refreshCycleRecipe() {
        cycle.refreshRecipe();
    }

    /**
     * 0.1.11.2: puts a bonus output into the output slots (same item first, then empty slots); discards what does not fit.
     */
    protected void addBonusOutput(ItemStack bonus) {
        if (bonus == null || bonus.isEmpty()) return;
        RecipeSlots.insertOutput(itemHandler, getOutputSlots(), bonus);
        setChanged();
    }

    // ------------------------------------------------------------------ upgrades

    /**
     * Updates the upgrade statistics.
     * Overclocker upgrade: more progress per tick and more EU use. The voltage tier does not change.
     */
    protected void recalculateUpgradeStats() {
        if (!upgradeStatsDirty) return;
        int upgradeStart = slotLayout.getStart(SlotType.UPGRADE);
        int upgradeCount = slotLayout.getCount(SlotType.UPGRADE);
        this.upgradeStats = throttled(MachineUpgradeStats.fromInventory(itemHandler, upgradeStart, upgradeCount));
        this.wirelessUpgrades = countWirelessUpgrades(upgradeStart, upgradeCount);
        updateProcessingParameters();
        fitBuffer();

        long effectiveMaxReceive = getEffectiveMaxReceive();
        if (effectiveMaxReceive != energyStorage.getMaxReceive()) {
            energyStorage.setMaxReceive(effectiveMaxReceive);
        }
        upgradeStatsDirty = false;
    }

    /** Overclockers add progress per tick and leave the length alone; an old save may have another one, so it is set here. */
    protected void updateProcessingParameters() {
        int target = cycleScaledTicks(baseMaxProgress);   // 0.1.11.2: baseMaxProgress without a cycle factor
        if (maxProgress == target) return;
        maxProgress = target;
        progress = Math.min(progress, maxProgress);
    }

    @Override
    public IMachineUpgradeStats getUpgradeStats() { return upgradeStats; }

    public int getUpgradeSlotStart() { return slotLayout.getStart(SlotType.UPGRADE); }

    public int getUpgradeSlotCount() { return slotLayout.getCount(SlotType.UPGRADE); }

    protected boolean isUpgradeSlot(int slot) {
        return slotLayout.isType(slot, SlotType.UPGRADE);
    }

    @Override
    public List<ItemStack> getUpgrades() {
        List<ItemStack> upgrades = new ArrayList<>();
        int start = getUpgradeSlotStart();
        for (int slot = start; slot < start + getUpgradeSlotCount(); slot++) {
            ItemStack stack = itemHandler.getStackInSlot(slot);
            if (!stack.isEmpty()) upgrades.add(stack);
        }
        return upgrades;
    }

    /** Null: the base has no callback. */
    @Override
    public IWorkCompleteCallback getWorkCompleteCallback() { return null; }

    /** 0.1.11.287: the installed transformer upgrades. */
    public final int getTransformerUpgrades() {
        recalculateUpgradeStats();
        return upgradeStats.getTransformerCount();
    }

    /** 0.1.11.287: the voltage tier the machine has without transformer upgrades (index into CableTier.allTiers()). */
    public final int baseCableTierIndex() {
        var tiers = CableTier.allTiers();
        long rating = ((ICableTier) energyStorage.getCableTier()).getPowerRating();
        for (int i = 0; i < tiers.size(); i++) if (tiers.get(i).powerRating >= rating) return i;
        return tiers.size() - 1;
    }

    /**
     * 0.1.11.204: the wireless upgrades in the slots {@code start} .. {@code start + count - 1}. A machine that counts its own
     * upgrades (its own {@code recalculateUpgradeStats}) calls it too, and a machine with its own tick calls
     * {@link #chargeWirelessly()}: the UU-Matter Fabricator and the Oil Refinery did neither, so their wireless upgrade did
     * nothing.
     */
    protected int countWirelessUpgrades(int start, int count) {
        int wireless = 0;
        var itemApi = MioIcifAPI.instance().getItemAPI();
        for (int i = start; i < start + count && i < itemHandler.getSlots(); i++) {
            var stack = itemHandler.getStackInSlot(i);
            if (!stack.isEmpty() && "wireless".equals(itemApi.getUpgradeType(stack))) wireless += stack.getCount();
        }
        return wireless;
    }

    /**
     * 0.1.11.158: the wireless upgrade. Inside a wireless field (a TESU's wireless output port or a relay linked to it, see
     * {@link com.miophas.singularity_iteration.core.api.energy.WirelessEnergySources}) the machine's storage is filled every tick,
     * whatever its voltage, as far as the source has energy.
     */
    protected void chargeWirelessly() {
        if (wirelessUpgrades <= 0 || !(level instanceof ServerLevel server)) return;
        long room = energyStorage.getCapacity() - energyStorage.getAmount();
        if (room <= 0) return;
        long got = WirelessEnergySources.draw(server, worldPosition, room);
        if (got > 0) energyStorage.generateEnergyInternal(got, false);
    }

    /** @deprecated Does nothing. The slot layout ({@code SlotType.UPGRADE}) sets the upgrade slots. */
    @Deprecated(since = "0.1.7.14")
    protected void initUpgradeSlots() {
    }

    /** @deprecated Does nothing. Put the upgrade slots in the slot layout ({@code SlotType.UPGRADE}). */
    @Deprecated(since = "0.1.7.14")
    protected void setUpgradeSlots(int start, int count) {
    }

    // ------------------------------------------------------------------ overclock: the slider and the speed (Overclock)

    /** Active overclockers for {@code installed} ones at {@code percent} throttle: round(installed x percent / 100). */
    public static int activeOverclockers(int installed, int percent) {
        return (int) Math.round(Math.max(0, installed) * Math.max(0, Math.min(100, percent)) / 100.0);
    }

    /** The statistics with the throttle applied; records the installed overclocker count. */
    protected MachineUpgradeStats throttled(MachineUpgradeStats raw) { return overclock.throttled(raw); }

    /** Overclockers in the upgrade slots, before the throttle. */
    public int getInstalledOverclockers() {
        recalculateUpgradeStats();
        return overclock.installed();
    }

    /** Share of the installed overclockers that work, in percent (the overclock slider of the GUI; saved). */
    public int getOverclockThrottle() { return overclock.throttle(); }

    /** Overclockers that work now (installed x throttle). */
    public int getActiveOverclockers() { return activeOverclockers(getInstalledOverclockers(), overclock.throttle()); }

    /** Sets the throttle (0..100 %); the speed and the energy use follow from the next tick. */
    public void setOverclockThrottle(int percent) {
        if (!overclock.setThrottle(percent)) return;
        upgradeStatsDirty = true;
        recalculateUpgradeStats();
        setChanged();
    }

    /**
     * Gets the work progress added per tick (the overclocker upgrade changes it).
     * The overclocker upgrade makes the machine do more progress in 1 tick and use more EU. The voltage tier does not change.
     */
    protected int getProgressPerTick() {
        return Math.max(1, (int) Math.ceil(1.0 / upgradeStats.getProcessTimeMultiplier()));
    }

    /**
     * 0.1.11.111 (processing overhaul M4): the exact progress per tick, {@code 1 / 0.7^n} for n active overclockers, so an
     * operation takes {@code base × 0.7^n} ticks as in the standard machines (it was rounded up per tick: 2 overclockers
     * gave ×3 instead of ×2.04).
     */
    protected double exactProgressPerTick() {
        double m = upgradeStats.getProcessTimeMultiplier();
        return m > 0 ? Math.max(1.0, 1.0 / m) : 1.0;
    }

    /**
     * 0.1.11.111: the whole progress for this tick at the exact speed: the fraction is carried, so over an operation the
     * steps add up to {@code base × 0.7^n} ticks. Call it once per working tick.
     */
    protected final int takeProgressStep() { return overclock.takeProgressStep(progressRate(), followsSupply()); }

    /** 0.1.11.455: the progress of a full tick: {@link #exactProgressPerTick()}, or 1 when the length has the overclock in it. */
    protected double progressRate() { return exactProgressPerTick(); }

    // ------------------------------------------------------------------ the drive (0.1.11.455): supply, running on, meter

    /**
     * 0.1.11.455: whether the work of this machine follows the energy that was paid.
     *
     * <p><b>EN:</b> Return true when the progress comes only from {@link #advanceProgress()} (or {@link #takeProgressStep()})
     * and the energy goes through {@link #consumeEnergy()}. Then a short supply slows the machine down instead of stopping
     * it: a tick that pays 72 % does 72 % of the work, and an operation costs the same energy at every speed. The default is
     * false: a tick is paid in full or not done, as before.
     * <p><b>ZH:</b> 进度只来自 {@link #advanceProgress()}（或 {@link #takeProgressStep()}），且能量经 {@link #consumeEnergy()}
     * 支付时返回 true。此时供电不足会让机器降速而不是停机：付了 72 % 的一刻就做 72 % 的工作，每次操作在任何速度下耗电相同。
     * 默认 false：与以前一样，一刻要么付全额，要么不工作。
     * <p><b>JA:</b> 進捗が {@link #advanceProgress()}（または {@link #takeProgressStep()}）だけで進み、エネルギーを
     * {@link #consumeEnergy()} で支払う機械は true を返す。供給が足りないとき停止せず減速する：72 % を支払った tick は 72 %
     * の仕事をし、一回の加工に使うエネルギーはどの速度でも同じ。既定は false で、従来どおり全額支払うか動かないか。
     */
    protected boolean followsSupply() { return false; }

    /**
     * 0.1.11.455: how much more work the machine does at the same power once it has run for a while, 0 = none.
     *
     * <p><b>EN:</b> A machine that starts cold runs at its rated speed; the bonus comes on top while it works on and fades
     * slowly while it stands. Never give one to a machine that turns EU into another energy.
     * <p><b>ZH:</b> 冷态的机器以额定速度运行；连续工作时在此之上增加，停下后慢慢消退。把 EU 转成其他能量的机器不得有此加成。
     * <p><b>JA:</b> 冷えた機械は定格速度で動く。稼働を続けるとその上に加わり、止まるとゆっくり消える。EU を別のエネルギーに
     * 変える機械には与えないこと。
     */
    protected double momentumBonus() { return followsSupply() ? Momentum.MAX_BONUS : 0; }

    /**
     * 0.1.11.455: how far the machine has run up, 0 .. 1: the share of {@link #momentumBonus()} that it has now. By default the
     * time it has worked; a machine with a rotor, a hot chamber or an accumulator of its own answers with that.
     */
    protected double momentumLevel() { return drive.momentum.at(drive.now()); }

    /** 0.1.11.455: {@link #momentumLevel()} for screens and other code. */
    public final double getMomentum() { return momentumBonus() <= 0 ? 0 : Math.clamp(momentumLevel(), 0.0, 1.0); }

    /** 0.1.11.455: the meter: the energy that went through this machine, its load, its operations. */
    @ApiStatus.Internal
    public final RunMeter runMeter() { return drive.meter; }

    /** 0.1.11.455: power, load, time left and output, all from the meter and the rules that the ticks use. */
    @Override
    public RunReport runReport() {
        long now = drive.now();
        double momentum = momentumBonus() > 0 ? getMomentum() : -1, bonus = drive.bonus();
        double ops = maxProgress <= 0 || !drive.cycles() ? 0
            : runsParallel() ? Math.min(MAX_OPERATIONS_PER_TICK, operationsPerTick() * (1 + bonus)) : progressRate() * (1 + bonus) / maxProgress;
        boolean one = isWorking && ops > 0 && !runsParallel();
        return RunReport.user(getDisplayedEnergyPerTick(), drive.meter.power(now), drive.meter.load(now), one ? (double) progress / maxProgress : -1,
            ops, momentum, bonus, isSupplyLimited(), drive.meter, now);
    }

    /** 0.1.11.455: the part of this tick's full power that was paid, 0 .. 1 (0 when it did not work). */
    protected final double paidShare() { return drive.paidNow(); }

    /** 0.1.11.455: true while the supply, and nothing else, holds this machine below its rated speed. */
    public final boolean isSupplyLimited() { return isWorking && drive.scarce(); }

    /**
     * 0.1.11.455: a machine that pays by its own rules reports a tick of work here ({@code share} of its rated power, 0 .. 1),
     * so its window, its sound and the terminal show the load.
     */
    protected final void noteWork(double share) { drive.worked(share); }


    /** Progress per tick for the GUI (with the throttle). */
    public int getDisplayProgressPerTick() {
        recalculateUpgradeStats();
        return getProgressPerTick();
    }

    /** Ticks of one operation at the current speed. */
    public int getTicksPerOperation() {
        recalculateUpgradeStats();
        return Math.max(1, (int) Math.ceil(maxProgress / exactProgressPerTick() - 1e-9));   // 0.1.11.111: exact 0.7^n
    }

    /** 0.1.11.287: ticks of one operation with no overclocker at full speed (for the overclock slider's estimate). */
    public final double baseOperationTicks() {
        double ops = overclockOperationsPerTick() * upgradeStats.getProcessTimeMultiplier();
        return ops > 0 ? 1.0 / ops : 0;
    }

    /** 0.1.11.287: the power with no overclocker (EU/t; for the overclock slider's estimate). */
    public final double baseEnergyPerTick() {
        return getEffectiveEnergyPerTick() / Math.max(1e-12, upgradeStats.getEnergyUsageMultiplier());
    }

    // ------------------------------------------------------------------ overclock: several operations a tick (Overclock)

    /** At most this many operations in one tick (one stack): 1,280 a second. */
    public static final int MAX_OPERATIONS_PER_TICK = 64;

    /**
     * 0.1.11.287: past one operation a tick the energy of an operation stops rising. Each overclocker multiplies the time by
     * 0.7 and the power by 1.5, so one operation costs 1.05 times more per overclocker; beyond the overclock that makes an
     * operation exactly one tick long, further overclockers only add operations at that energy. In closed form: the tick's
     * power divided by {@code ops^(1 + ln(1.5 x 0.7) / -ln 0.7)}, ops being the overclock's operations a tick.
     */
    public static final double PARALLEL_ENERGY_EXPONENT = 1 + Math.log(
        MachineUpgradeStats.OVERCLOCKER_ENERGY_MULTIPLIER
            * MachineUpgradeStats.OVERCLOCKER_SPEED_MULTIPLIER)
        / -Math.log(MachineUpgradeStats.OVERCLOCKER_SPEED_MULTIPLIER);

    /**
     * 0.1.11.286: whether this machine turns overclock speed beyond one operation a tick into several operations in the
     * same tick ({@link #tickParallel()}). Off by default: a machine opts in when one call of {@link #doWork()} with the
     * progress at {@code maxProgress} finishes exactly one operation, or it overrides {@link #runParallelOperations}.
     */
    protected boolean parallelCapable() {
        return false;
    }

    /**
     * 0.1.11.294: whether this kind of machine runs several operations a tick once overclocked (a furnace does even while
     * its chamber is still cold, when {@link #parallelCapable()} says no for now). Sizes the buffer.
     */
    protected boolean parallelByOverclock() {
        return parallelCapable();
    }

    /** 0.1.11.287: operations per tick from the overclock alone (the length of one operation at full speed). */
    protected double overclockOperationsPerTick() {
        return exactProgressPerTick() / Math.max(1, maxProgress);
    }

    /**
     * 0.1.11.287: the share of full speed the machine runs at now (a rotor spinning up, a cool melt): 1 by default. It
     * scales the operations, not the energy of one.
     */
    protected double speedShare() {
        return 1;
    }

    /** 0.1.11.286: operations per tick at the current speed; 1 or less means one operation takes a tick or longer. */
    public final double operationsPerTick() { return overclock.operationsPerTick(); }

    /** 0.1.11.294: true when the overclock alone makes an operation shorter than a tick (a slow rotor or a cold melt aside). */
    protected final boolean pastOneTick() { return overclock.pastOneTick(); }

    /** 0.1.11.286: true when this machine runs several operations a tick now. */
    public final boolean runsParallel() { return overclock.parallel(); }

    /**
     * 0.1.11.286 (overclock parallel): one tick when an operation is shorter than a tick: as many operations as the speed
     * gives (at most {@link #MAX_OPERATIONS_PER_TICK}) while the input, the output room and the energy last. For a machine
     * with its own {@link #tickProduction()}.
     */
    protected final void tickParallel() { overclock.tick(); }

    /**
     * 0.1.11.286: runs up to {@code operations} operations of one tick and returns how many were done. The default runs
     * {@link #doWork()} with the progress at its end once per operation, while {@link #canWork()} holds and the energy for the
     * next one is stored, and pays {@code energyPerOperation} after each one that finished. A machine that can do the batch
     * in one step (one recipe lookup, take N, put N) overrides it; it pays with {@link #payParallelOperations}.
     */
    protected int runParallelOperations(int operations, long energyPerOperation) {
        return overclock.runOneByOne(operations, energyPerOperation);
    }

    /** 0.1.11.286: called before each operation of a default parallel batch; false stops the batch (washer: its water). */
    protected boolean beforeParallelOperation() {
        return true;
    }

    /** 0.1.11.286: true inside a parallel batch (each {@link #doWork()} call is one whole, already paid operation). */
    protected final boolean inParallelBatch() { return overclock.inBatch(); }

    /**
     * 0.1.11.286: the batch of one tick in one step for a recipe that takes {@code consumed} items from {@code inputSlot}
     * and gives {@code results} (one stack per output slot) every time: as many operations as the input, the output room
     * and the stored energy allow, at most {@code operations}; one inventory change, one payment. Returns the count.
     */
    protected final int settleBatch(int operations, long energyPerOperation, int inputSlot, int consumed, int[] outputSlots,
                                    List<ItemStack> results) {
        return overclock.settle(operations, energyPerOperation, inputSlot, consumed, outputSlots, results);
    }

    /** 0.1.11.286: the most operations the stored energy pays for, at most {@code operations}. */
    protected final int affordableOperations(int operations, long energyPerOperation) {
        return overclock.affordable(operations, energyPerOperation);
    }

    /** 0.1.11.286: pays {@code operations} parallel operations. */
    protected final void payParallelOperations(int operations, long energyPerOperation) { overclock.pay(operations, energyPerOperation); }

    /** 0.1.11.286: {@code n} operations a batch finished (work cycle count and the completion cue). */
    protected final void countFinishedOperations(int n) {
        if (n <= 0) return;
        cycle.finished += n;
        drive.meter.operations(n);
        playCompletionCue();
    }

    /** 0.1.11.286: operations done in the last tick (0 when idle; 1 a tick or less in normal mode reads 0 or 1). */
    public int getLastTickOperations() { return overclock.lastOperations(); }

    /** 0.1.11.294: the machine's EU/t with no overclocker (the work cycle factor included). */
    protected long unclockedEnergyPerTick() {
        return cycleScaledEnergy(getEnergyPerTick());
    }

    /** 0.1.11.286: the energy of one operation in parallel mode (0.1.11.287: as at one operation a tick). */
    protected long parallelEnergyPerOperation() {
        return parallelEnergyFor(getEffectiveEnergyPerTick());   // 0.1.11.287: no dearer than at one operation a tick
    }

    /** 0.1.11.287: the energy of one parallel operation for a tick's power {@code power} (see {@link #PARALLEL_ENERGY_EXPONENT}). */
    protected final long parallelEnergyFor(long power) { return overclock.energyFor(power, unclockedEnergyPerTick()); }

    /**
     * 0.1.11.294: as {@link #parallelEnergyFor(long)}, with {@code unclocked} the same power with no overclocker, for a power
     * that no longer fits a long.
     */
    protected final long parallelEnergyFor(long power, double unclocked) { return overclock.energyFor(power, unclocked); }

    /**
     * 0.1.11.294: the energy of one operation {@code raw} (at the current overclock, 1.05 times more per overclocker) as at
     * the overclock that makes it one tick: past that point it does not grow any more ({@link #PARALLEL_ENERGY_EXPONENT}).
     * Buffers sized from it stop growing there, so more overclockers no longer make a buffer the grid can never fill.
     */
    protected final double frozenOperationEnergy(double raw) { return overclock.frozen(raw); }

    /**
     * 0.1.11.294: the energy of a tick at full overclock past one operation a tick: its operations (at most 64) at the
     * frozen energy of one.
     */
    protected final long fullTickEnergy() { return overclock.fullTickEnergy(); }

    /** 0.1.11.294: the energy a normal (not parallel) working tick pays; past one operation a tick (a rotor spinning up) that is {@link #fullTickEnergy()}. */
    protected final long normalTickEnergy() { return overclock.normalTickEnergy(); }

    /** 0.1.11.286: energy for one tick of parallel operations (0 in normal mode). */
    protected final long parallelBufferExtra() { return overclock.bufferExtra(); }

    /**
     * 0.1.11.294: the buffer past one operation a tick: the stock buffer, the storage upgrades and one tick of operations.
     */
    protected final long parallelCapacity() { return overclock.capacity(); }

    /** 0.1.11.286: operations the buffer must hold for one tick: 1, or up to 64 in parallel mode. */
    protected final int bufferedOperations() { return overclock.bufferedOperations(); }

    // ------------------------------------------------------------------ energy

    /** EU/t without upgrades. */
    public long getEnergyPerTick() { return energyPerTick; }

    /** EU/t with the overclockers and the open cycle. It asks {@link #getEnergyPerTick()}, so a draw that follows the state counts. */
    public long getEffectiveEnergyPerTick() { return cycleScaledEnergy(upgradeStats.getEnergyPerTick(getEnergyPerTick())); }

    /** 0.1.11.287: in parallel mode the power the machine draws (the tick's operations at their energy), not the overclock's EU/t. */
    @Override
    public long getDisplayedEnergyPerTick() { return overclock.shownEnergy(); }

    /** Whether the stored energy pays for a working tick (in parallel mode for one operation). */
    protected boolean hasEnoughEnergy() {
        return overclock.inBatch() || apiGetStoredEnergy() >= energyToStart();   // 0.1.11.286: a batch pays each operation itself
    }

    /** 0.1.11.455: any energy starts a machine that follows its supply; the others need a full tick. */
    private long energyToStart() {
        if (runsParallel()) return overclock.operationPrice();
        long tick = normalTickEnergy();
        return followsSupply() ? Math.min(1, tick) : tick;
    }

    /** Pays for a working tick; false when the energy did not suffice. 0.1.11.455: see {@link #followsSupply()}. */
    protected boolean consumeEnergy() {
        if (overclock.inBatch()) return true;
        long energy = normalTickEnergy();
        if (followsSupply()) return drive.pay(energy);
        if (getEnergyAPI().useEnergy(energy, false) < energy) return false;
        drive.worked(1);
        return true;
    }

    protected long getProcessingCapacity() {
        // 0.1.11.286: in parallel mode the buffer also holds one tick of operations
        return baseCapacity + upgradeStats.getEnergyCapacityBonus() + parallelBufferExtra();
    }

    /**
     * The buffer follows the need (the speed also changes with the recipe, not only with the upgrades). 0.1.11.437: the
     * storage has the only capacity; the grid and the wireless induction read it there. They filled a machine only up to a
     * size without the operations of one tick, so an overclocked metal former got 34,000 of the 723,000 EU it needed.
     */
    final void fitBuffer() {
        long want = getProcessingCapacity();
        IEnergyTileAccess api = getEnergyAPI();
        if (want != api.getMaxEnergy()) api.setCapacity(want);
    }

    @Override
    public ICableTier getEffectiveCableTier() { return upgradeStats.getEffectiveCableTier((ICableTier) energyStorage.getCableTier()); }

    @Override
    public long getEffectiveMaxReceive() {
        // The transformer upgrade increases the maximum receive rate to the voltage rating of the effective tier
        return Math.max(baseMaxReceive, getEffectiveCableTier().getPowerRating());
    }

    /** This old constant stays for compatibility. For the real policy, see {@link EmergencyChargePolicy}. */
    public static final long REDSTONE_ENERGY_VALUE = EmergencyChargePolicy.DEFAULT_ENERGY_VALUE;

    protected boolean isBattery(ItemStack stack) {
        return getItemAPI().isBattery(stack)
            || EmergencyChargePolicy.applies(stack)
            || FeMachineBridge.dischargeable(stack);
    }

    protected int getBatterySlot() {
        return slotLayout.getStart(SlotType.BATTERY);
    }

    /** Takes energy from the battery slot; a production machine never charges a battery. */
    protected void handleBatterySlot() {
        int slot = getBatterySlot();
        if (slot >= 0 && !itemHandler.getStackInSlot(slot).isEmpty()) scexFeBridge().discharge(itemHandler, slot);
    }

    // ------------------------------------------------------------------ idle sleep, redstone, lamp and sound (IdleSleep, RedstoneInput, LitLamp)

    /**
     * 0.1.10.8: true when this machine may sleep while idle (see {@link MachineSleep}). Return true
     * only when {@code canWork()} depends on nothing but the inventory, the saved state (every change
     * of it calls {@code setChanged()}) and the stored energy: those wake the machine. Otherwise a
     * change can be noticed up to {@code MachineSleep.RECHECK_TICKS} ticks late. Default: false.
     */
    protected boolean idleSleepAllowed() {
        return false;
    }

    /** 0.1.10.8: true while the machine sleeps (for tests and diagnostics). */
    public final boolean isIdleAsleep() { return sleep.asleep(); }

    /** 0.1.10.8: wakes the machine for its next tick (for code that changes it without {@code setChanged()}). */
    public final void wakeFromIdleSleep() { sleep.wake(); }

    /** Whether a neighbour powers this machine; on a block that reports neighbour changes this costs almost nothing. */
    protected final boolean redstoneSignal() {
        return level != null && redstone.powered(level, worldPosition, getBlockState());
    }

    /**
     * 0.1.10.38: a neighbour changed (called by the block, {@link INeighbourSignalTracking}). When the redstone input is another one
     * now, the machine wakes from its idle sleep, so a lever starts or stops it at its next tick.
     */
    public final void neighbourSignalChanged() {
        if (level == null || level.isClientSide()) return;
        if (redstone.neighbourChanged(level, worldPosition)) wakeFromIdleSleep();
    }

    /** Redstone stops the machine; with the redstone inversion upgrade it is what lets it work. */
    protected boolean canWorkRedstone() {
        if (level == null) return true;
        return !isRemotelyDisabled() && redstoneSignal() == upgradeStats.isRedstoneInverted();
    }

    /** For the machine API: what {@link #canWorkRedstone()} says now. */
    @ApiStatus.Internal
    public final boolean redstoneAllowsWork() { return canWorkRedstone(); }

    /** 0.1.10.38: ticks a machine stays lit after it stopped working. */
    public static final int LIT_OFF_DELAY = LitLamp.OFF_DELAY;

    /**
     * 0.1.10.38: sets the machine's lit block state from {@code isWorking}: on at once, off after LIT_OFF_DELAY ticks without
     * work. Each change is a full block update (clients rebuild the chunk section, neighbours and the energy topology are told),
     * and a machine short of power or fed slowly used to switch every tick or two.
     */
    protected final void syncLit(Level level, BlockPos pos, BlockState state, BooleanProperty lit) {
        lamp.sync(level, pos, state, lit, isWorking);
    }

    /**
     * 0.1.11.361: {@link #syncLit(Level, BlockPos, BlockState, net.minecraft.world.level.block.state.properties.BooleanProperty)}
     * for the block's boolean property named {@code lit}; nothing when the block has none.
     *
     * <p><b>EN:</b> Call it once a tick after the work. Machines that set the lamp straight from {@code isWorking} switched it on
     * and off around every operation; each switch is a full block update (the electric blast furnace with 8 overclockers spent
     * most of its tick there).
     * <p><b>ZH:</b> 每刻工作后调用一次。原来直接按 {@code isWorking} 设置指示灯的机器，每次加工前后都会开关一次，
     * 每次开关都是一次完整的方块更新（装 8 个超频的电力高炉大部分时间花在这里）。
     * <p><b>JA:</b> 毎 tick、作業の後に一度呼ぶ。{@code isWorking} から直接ランプを設定していた機械は加工のたびに
     * 点滅し、その都度ブロック全体の更新が起きていた（オーバークロッカー 8 個の電気高炉は tick の大半をそこで使っていた）。
     */
    protected final void syncLit() {
        if (level == null || level.isClientSide) return;
        BlockState state = getBlockState();
        var lit = LitLamp.litProperty(state);
        if (lit != null) syncLit(level, worldPosition, state, lit);
    }

    @Override
    public void setLit(boolean lit) {
        if (getLevel() == null || getLevel().isClientSide) return;
        BlockState state = getBlockState();
        BooleanProperty lamp = LitLamp.litProperty(state);
        if (lamp != null && state.getValue(lamp) != lit) getLevel().setBlock(getBlockPos(), state.setValue(lamp, lit), 3);
    }

    /**
     * Lamp state of a processing machine: green while working; blinking amber when it has input
     * (or needs none) but too little energy; red when stopped by redstone, starved of input, or
     * holding input with energy but unable to run (output full / no valid recipe); dark when it is
     * empty and unpowered.
     */
    @Override
    public MachineStatus machineStatus() {
        if (isWorking || runFlag()) return MachineStatus.RUNNING;
        if (!canWorkRedstone()) return MachineStatus.BLOCKED;
        long stored = apiGetStoredEnergy();
        int[] inputs = getInputSlots();
        boolean ready = inputs.length == 0;
        for (int slot : inputs)
            ready |= slot >= 0 && slot < itemHandler.getSlots() && !itemHandler.getStackInSlot(slot).isEmpty();
        if (ready) return stored < Math.max(1, energyToStart()) ? MachineStatus.NO_POWER : MachineStatus.BLOCKED;
        return stored > 0 ? MachineStatus.BLOCKED : MachineStatus.OFF;
    }

    /** The redstone input, a held start and the energy; a machine adds its input, its output and its own conditions. */
    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        if (!isRemotelyDisabled() && !canWorkRedstone())
            out.add(MachineProblem.of(upgradeStats.isRedstoneInverted() ? MachineProblem.Cause.REDSTONE_WAIT : MachineProblem.Cause.REDSTONE_STOP));
        if (cycle.held) out.add(MachineProblem.of(MachineProblem.Cause.HELD));
        long stored = apiGetStoredEnergy(), need = Math.max(1, energyToStart());
        if (!isWorking && stored < need) out.add(MachineProblem.of(MachineProblem.Cause.NO_POWER).amount(stored, need, MachineProblem.Unit.EU));
        else if (isSupplyLimited()) out.add(MachineProblem.of(MachineProblem.Cause.DERATED).about(Component.translatable("problem.mio_icif.about.supply"))
            .amount(Math.round(runMeter().power(drive.now()) * 10) / 10.0, getDisplayedEnergyPerTick(), MachineProblem.Unit.EU_PER_TICK));
    }

    /** The draw while it works, and one operation; a machine whose cost follows the recipe says so. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        if (out.get("spec.mio_icif.storage") != null) out.detail("spec.mio_icif.storage", getProcessingCapacity(), SpecSheet.Unit.EU);
        var sense = this instanceof ProcessCost.Source ? SpecSheet.Sense.BY_RECIPE : SpecSheet.Sense.EXACTLY;
        if (energyPerTick > 0) {
            out.main("spec.mio_icif.use", energyPerTick, SpecSheet.Unit.EU_PER_TICK, sense);
            if (baseMaxProgress > 1) {
                out.main("spec.mio_icif.time", baseMaxProgress, SpecSheet.Unit.TICKS, sense);
                out.detail("spec.mio_icif.per_operation", (double) energyPerTick * baseMaxProgress, SpecSheet.Unit.EU, sense);
            }
        }
        if (getUpgradeSlotCount() > 0) out.detail("spec.mio_icif.upgrades", getUpgradeSlotCount(), SpecSheet.Unit.COUNT);
        out.redstone("stops");   // 0.1.11.446: a machine with another rule says so
    }

    /** The share of the installed overclockers that work. */
    @Override
    protected void settings(SettingSheet out) {
        super.settings(out);
        out.number("setting.mio_icif.overclock", overclock.throttle(), 100, 0, 100, v -> setOverclockThrottle((int) v), v -> Component.literal(v + "%"));
    }

    public static final int WORK_SOUND_INTERVAL = 40;
    protected int workSoundTick;

    /** Override for an addon-specific sound, or return null for a silent machine. */
    protected @Nullable SoundEvent getWorkSound() {
        return MachinePresentation.workSound();
    }

    /** Minimum ticks between two completion cues of one machine (fast, overclocked machines stay quiet). */
    public static final int COMPLETE_SOUND_COOLDOWN = 60;
    private long lastCompleteSound = Long.MIN_VALUE / 2;

    /** Plays the "operation complete" cue, at most once per {@link #COMPLETE_SOUND_COOLDOWN} ticks. */
    protected void playCompletionCue() {
        Level level = getLevel();
        if (level == null || level.isClientSide) return;
        long now = level.getGameTime();
        if (now - lastCompleteSound < COMPLETE_SOUND_COOLDOWN) return;
        lastCompleteSound = now;
        level.playSound(null, getBlockPos(),
            CoreSounds.MACHINE_COMPLETE.get(),
            SoundSource.BLOCKS, 0.35F, 0.96F + level.random.nextFloat() * 0.08F);
    }

    // ------------------------------------------------------------------ slots

    protected MachineItemHandler createItemHandler(SlotLayout layout) {
        MachineItemHandler handler = new MachineItemHandler(layout) {
            @Override protected void onContentsChanged(int slot) {
                AbstractProcessingMachineBlockEntity.this.onInventoryChanged(slot);
            }
        };
        handler.setValidator(this);
        return handler;
    }

    /** Custom inventories must propagate this hook, including deserialization and atomic commits. */
    protected final void onInventoryChanged(int slot) {
        if (slotLayout.isType(slot, SlotType.UPGRADE)) upgradeStatsDirty = true;
        automation.wake();
        setChanged();
    }

    @Override
    public ISlotLayout getSlotLayout() {
        return slotLayout;
    }

    /** All slots, without the rules of the sides. */
    public IItemHandler getItemHandler() { return itemHandler; }

    /** The slots as the block on {@code side} may use them (hoppers, pipes); without a side ({@code null}) by the same rules. */
    public IItemHandler getItemHandlerCapability(@Nullable Direction side) {
        if (side == null) {
            if (unsidedItemHandler == null) unsidedItemHandler = new SidedItemHandler(null);
            return unsidedItemHandler;
        }
        return sidedItemHandlers.computeIfAbsent(side, SidedItemHandler::new);
    }

    /** The input slots; never modify the array. */
    protected int[] getInputSlots() { return inputSlotIndices; }

    /** The output slots; never modify the array. */
    protected int[] getOutputSlots() { return outputSlotIndices; }

    @Override
    public boolean isValidForSlot(int slot, ItemStack stack, SlotType type) {
        return isItemValidForSlot(slot, stack);
    }

    protected boolean isItemValidForSlot(int slot, ItemStack stack) {
        return true;
    }

    /**
     * 0.1.11.415: the rule of the slots that mean the same in every machine: the battery slot takes batteries, the upgrade
     * slots take upgrades, and all the others refuse. A machine's {@link #isItemValidForSlot} answers for its own slots
     * and leaves the rest to this.
     */
    protected final boolean acceptsCommonSlot(int slot, ItemStack stack) {
        SlotType type = slotLayout.getInternalSlotType(slot);
        return type == SlotType.BATTERY ? isBattery(stack) : type == SlotType.UPGRADE && getItemAPI().isUpgrade(stack);
    }

    protected int getSlotLimit(int slot) {
        SlotType type = slotLayout.getInternalSlotType(slot);
        // Scanner slots, memory slots, tool slots and similar slots hold only 1 item
        if (type == SlotType.SCANNER || type == SlotType.MEMORY || type == SlotType.TOOL) {
            return 1;
        }
        return 64;
    }

    /**
     * Gets the slots that are accessible from the given side.
     * The default (0.1.11.415) is the same for all sides: the input slots, the battery slot and the output slots of the
     * layout, in this order. Hoppers try the slots in the order of the array.
     * @param side the side
     * @return the array of accessible slots; never modify it
     */
    protected int[] getSlotsForDirection(Direction side) {
        return sideSlotIndices;
    }

    /**
     * Checks if an item can be inserted into the given slot from the given side.
     * It finds the slot type automatically from the SlotLayout.
     */
    protected boolean canInsertItem(int slot, ItemStack stack, @Nullable Direction side) {
        SlotType type = slotLayout.getInternalSlotType(slot);
        if (type == null) return false;

        if (!itemHandler.isItemValid(slot, stack)) {
            return false;
        }

        ItemStack currentStack = itemHandler.getStackInSlot(slot);
        if (!currentStack.isEmpty()) {
            if (!ItemStack.isSameItem(currentStack, stack)) {
                return false;
            }
            if (currentStack.getCount() >= currentStack.getMaxStackSize()) {
                return false;
            }
        }

        return switch (type) {
            case INPUT -> !isBattery(stack);
            case BATTERY -> isBattery(stack);
            case UPGRADE -> false; // Automation cannot insert into upgrade slots (same as original IC2)
            case OUTPUT -> false;
            case FILTER -> isItemValidForSlot(slot, stack);
            default -> isItemValidForSlot(slot, stack);
        };
    }

    protected boolean canExtractItem(int slot, @Nullable Direction side) {
        SlotType type = slotLayout.getInternalSlotType(slot);
        return type == SlotType.OUTPUT;
    }

    /** 0.1.11.446: automation takes a battery out of a machine only when it is empty; before, a hopper took a full one at once. */
    protected final boolean emptyBattery(int slot) {
        ItemStack stack = itemHandler.getStackInSlot(slot);
        return !stack.isEmpty() && apiGetBatteryStored(stack) <= 0;
    }

    /**
     * IItemHandler wrapper with side restrictions.
     * The capability system uses it to limit item insertion and extraction.
     */
    protected class SidedItemHandler implements IItemHandler {
        protected final Direction side;

        /**
         * {@code side} is the capability context: the face of this machine being
         * accessed (a hopper above inserts through UP). It is passed through
         * unchanged, as {@link #canPlaceItemThroughFace} does; the former
         * {@code getOpposite()} mirrored every side rule, so e.g. the Cropmatron's
         * and Crop Harvester's top-only slots accepted items only from below.
         */
        public SidedItemHandler(@Nullable Direction side) {
            this.side = side;
        }

        @Override
        public int getSlots() {
            return itemHandler.getSlots();
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            return itemHandler.getStackInSlot(slot);
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            // Check if items can be inserted from the given side
            if (!canInsertItem(slot, stack, side)) {
                return stack;
            }
            return itemHandler.insertItem(slot, stack, simulate);
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            // Check if items can be extracted from the given side
            if (!canExtractItem(slot, side)) {
                return ItemStack.EMPTY;
            }
            return itemHandler.extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return itemHandler.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return AbstractProcessingMachineBlockEntity.this.isItemValidForSlot(slot, stack);
        }
    }

    // ------------------------------------------------------------------ automation upgrades (MachineAutomation)

    /** Ticks after a transfer with a processing machine during which items do not go the other way. */
    public static final int PING_PONG_TICKS = 200;

    public static final TagKey<Block> AUTOMATION_STORAGE =
        TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath("mio_icif", "automation/storage"));

    public static final TagKey<Block> AUTOMATION_PROCESSOR =
        TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath("mio_icif", "automation/processor"));

    /**
     * Runs the automation upgrades.
     * Subclasses can override it to add more specific fluid or item interaction.
     */
    protected void handleAutomationUpgrades() {
        holdChanges();
        try { automation.run(); } finally { releaseChanges(); }
    }

    /**
     * 0.1.10.7: tells the item automation pacing that an item upgrade moved something (subclasses
     * with their own item transfers call it; the built-in transfers do).
     */
    protected final void noteAutomationMove() {
        automation.noteMove();
    }

    /** 0.1.11.286: items an ejector or pulling upgrade moves per slot and run: a whole stack while the machine runs parallel. */
    protected final int automationBatch(int upgradeCount) {
        return runsParallel() ? MAX_OPERATIONS_PER_TICK : Math.max(1, upgradeCount);
    }

    /**
     * Ejector upgrade: pushes output slot items into adjacent containers.
     * @param upgradeCount the number of ejector upgrades
     */
    protected void ejectItems(int upgradeCount) {
        automation.ejectItems(automationBatch(upgradeCount));
    }

    /**
     * Import upgrade: pulls items from adjacent containers into the input slots.
     * @param upgradeCount the number of import upgrades
     */
    protected void pullItems(int upgradeCount) {
        automation.pullItems(automationBatch(upgradeCount));
    }

    /**
     * Runs the fluid automation upgrades.
     * Subclasses with more than one fluid tank or special output sides can override it.
     */
    protected void handleFluidUpgrades() {
        automation.runFluids();
    }

    /**
     * Fluid ejector upgrade: pushes fluid from the output tank into adjacent tanks.
     * By default, the last tank is the output tank.
     * @param own the fluid handler of this machine
     * @param upgradeCount the number of fluid ejector upgrades
     */
    protected void ejectFluids(IFluidHandler own, int upgradeCount) {
        automation.ejectFluids(own, upgradeCount);
    }

    /**
     * Fluid import upgrade: pulls fluid from adjacent tanks into the input tank.
     * By default, the first tank is the input tank.
     * @param own the fluid handler of this machine
     * @param upgradeCount the number of fluid import upgrades
     */
    protected void pullFluids(IFluidHandler own, int upgradeCount) {
        automation.pullFluids(own, upgradeCount);
    }

    /**
     * Subclasses return the fluid handler of this machine, or null if the machine does not support fluids.
     */
    @Nullable
    protected IFluidHandler getFluidHandlerCapability(@Nullable Direction side) {
        return null;
    }

    /** Gives the fluid handler of this machine to other code, so that addons can register a fluid capability. It is null if the machine has no fluid support. */
    @Nullable
    public final IFluidHandler fluidHandler(@Nullable Direction side) {
        return getFluidHandlerCapability(side);
    }

    /**
     * Kind of the neighbour on {@code face} for the routing order: 0 storage, 1 other, 2 processing
     * machine. 0.1.10.7: kept per face until the block there changes (capability invalidation of
     * that position), at most 200 ticks.
     */
    protected int neighbourKind(Direction face) {
        return automation.kind(face);
    }

    /** {@code faces} sorted by target priority: storage, other, processing machine (stable). */
    protected Direction[] byTargetPriority(Iterable<Direction> faces) {
        return automation.sorted(faces);
    }

    /** True when an eject ({@code eject}) or a pull on {@code face} would send items back and forth with a machine. */
    protected boolean pingPong(Direction face, boolean eject) {
        return automation.returns(face, eject);
    }

    /** True when an item ejector of this machine can put items out through {@code face}. */
    public boolean ejectsToward(Direction face) {
        if (upgradeStats.getEjectorCount() <= 0) return false;
        List<Direction> dirs = upgradeStats.getEjectorDirections();
        return dirs.isEmpty() || dirs.contains(face);
    }

    /**
     * Gets the item handler at the adjacent position.
     */
    @Nullable
    protected IItemHandler getAdjacentItemHandler(BlockPos pos, @Nullable Direction side) {
        return automation.items.at(pos, side);
    }

    /**
     * Gets the fluid handler at the adjacent position.
     */
    @Nullable
    protected IFluidHandler getAdjacentFluidHandler(BlockPos pos, @Nullable Direction side) {
        return automation.fluids.at(pos, side);
    }

    // ------------------------------------------------------------------ container

    @Override
    public int getContainerSize() { return itemHandler.getSlots(); }

    /** The container is these slots; see {@link ItemHandlerContainer}. */
    @Override
    public IItemHandlerModifiable containerItems() { return itemHandler; }

    @Override
    public int[] getSlotsForFace(Direction side) {
        // Internal hot paths may reuse arrays; public automation must not mutate
        // the machine's cached layout (or a subclass's shared static layout).
        return getSlotsForDirection(side).clone();
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) { return canInsertItem(slot, stack, side); }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) { return canExtractItem(slot, side); }

    // ------------------------------------------------------------------ saved state and removal

    @Override
    protected void state(StateIO s) {
        super.state(s);
        s.items("inventory", itemHandler, syncInventoryToClient() ? StateIO.SYNC : 0);
        automation.state(s);
        progress = s.io("progress", progress, StateIO.SYNC, StateIO.PLACE);
        isWorking = s.io("is_working", isWorking, StateIO.SYNC, StateIO.PLACE);
        overclock.state(s);
        cycle.state(s);
        drive.state(s);
        if (s.loading()) afterLoad(s);
    }

    private void afterLoad(StateIO s) {
        upgradeStatsDirty = true;
        lastInputStacks = null;   // the next tick fills the cache of the input slots
        recalculateUpgradeStats();
        // The energy base class loads before the upgrade inventory. Restore against
        // the final capacity so a reload does not truncate an upgraded machine's EU.
        if (s.has("energy")) {
            long saved = s.tag().getLong("energy");
            IEnergyTileAccess api = getEnergyAPI();
            long cap = api.getMaxEnergy();
            if (saved > cap) {
                // 0.1.11.294: a buffer that shrank (overclockers no longer grow it past one tick) keeps the energy it
                // holds: the machine spends it and takes no more until it is below the new size
                api.setCapacity(saved);
                apiSetEnergy(saved);
                api.setCapacity(cap);
            } else {
                apiSetEnergy(saved);
            }
        }
        energyStorage.scexLoadFraction(s.tag().getLong("scex_energy_fraction"));
        if (s.receiving()) upgradeStatsDirty = true;
    }

    /**
     * 0.1.10.17 (E-2): whether {@link #getUpdateTag} includes the inventory. Default false: no SI client
     * code reads the items of a machine outside its menu, and the menu gets them from the vanilla slot
     * sync. Return true when a client renderer (or other client code) reads the items of this block
     * entity. The loaders apply an inventory only when the tag has one, so a tag without it never clears
     * the client's items.
     */
    protected boolean syncInventoryToClient() {
        return false;
    }

    /** Called only for block replacement, never for chunk unload or normal save. */
    public final void dropPendingItems() {
        if (level == null || level.isClientSide) return;
        dropMachineSpecificPending(stack -> Containers.dropItemStack(
                level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), stack));
    }

    /** Machines buffering items outside their inventory (mined loot, ...) spill them here on removal. */
    protected void dropMachineSpecificPending(Consumer<ItemStack> drop) {
    }

    // ------------------------------------------------------------------ the services that a machine asks; override one to change its answer for this machine

    protected IRecipeAPI getRecipeAPI() { return MioIcifAPI.instance().getRecipeAPI(); }

    protected IItemAPI getItemAPI() { return MioIcifAPI.instance().getItemAPI(); }

    /** Override it for a recipe lookup of your own. */
    @SuppressWarnings("deprecation")
    protected <T extends Recipe<?>> Optional<RecipeHolder<T>> apiFindRecipe(RecipeType<T> type, ItemStack input, Level level) {
        return getRecipeAPI().findRecipe(type, input, level);
    }

    protected ItemStack apiGetRecipeOutput(RecipeHolder<?> recipe) { return getRecipeAPI().getRecipeOutput(recipe); }

    protected int apiGetRecipeProcessTime(RecipeHolder<?> recipe) { return getRecipeAPI().getRecipeProcessTime(recipe); }

    protected long apiGetRecipeEnergyCost(RecipeHolder<?> recipe) { return getRecipeAPI().getRecipeEnergyCost(recipe); }

    /** Override it for battery types of your own. */
    protected boolean apiIsBattery(ItemStack stack) { return getItemAPI().isBattery(stack); }

    protected long apiChargeBattery(ItemStack stack, long amount, boolean simulate) { return getItemAPI().chargeBattery(stack, amount, simulate); }

    protected long apiDischargeBattery(ItemStack stack, long amount, boolean simulate) { return getItemAPI().dischargeBattery(stack, amount, simulate); }

    protected long apiGetBatteryCapacity(ItemStack stack) { return getItemAPI().getBatteryCapacity(stack); }

    protected long apiGetBatteryStored(ItemStack stack) { return getItemAPI().getBatteryStored(stack); }

    protected long apiGetChargeRate(ItemStack stack) { return getItemAPI().getChargeRate(stack); }

    protected long apiChargeElectricArmor(ItemStack stack, long amount, boolean simulate) {
        return getItemAPI().chargeElectricArmor(stack, amount, simulate);
    }

    protected long apiDischargeElectricArmor(ItemStack stack, long amount, boolean simulate) {
        return getItemAPI().dischargeElectricArmor(stack, amount, simulate);
    }

    protected boolean apiIsElectricArmor(ItemStack stack) { return getItemAPI().isElectricArmor(stack); }

    protected boolean apiIsElectricTool(ItemStack stack) { return getItemAPI().isElectricTool(stack); }

    /** Uses energy for the machine's own work, whatever its output limit; true when all of it was there. */
    protected boolean apiConsumeEnergy(long amount) { return apiUseEnergy(amount, false) >= amount; }

    /** 0.1.11.456: for {@link #vitals}: the piece in the window of this machine and what it becomes, as far as it is now; {@code each} go into one operation. */
    protected final void showWork(MachineVitals out, ItemStack piece, int each, ItemStack product) {
        if (!isWorking()) return;
        double load = drive.meter.load(drive.now()), speed = overclock.operationsPerTick() * (1 + drive.bonus()) * (load > 0 ? Math.min(1, load) : 1);
        out.work(piece, product, (double) progress / Math.max(1, maxProgress), 1 / Math.max(1e-9, speed), piece.getCount() < 2 * each);
    }

    /** 0.1.11.448: the power against the power without overclockers. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        double nominal = baseEnergyPerTick();
        if (!isWorking() || nominal <= 0) return;
        double load = drive.meter.load(drive.now());
        out.load(getDisplayedEnergyPerTick() / nominal * (load > 0 ? Math.min(1, load) : 1)   // 0.1.11.455: a slow machine sounds slow, one that has run up quicker
            * (1 + momentumBonus() * momentumLevel()));
    }
}
