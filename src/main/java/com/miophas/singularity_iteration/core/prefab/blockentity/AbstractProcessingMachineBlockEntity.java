package com.miophas.singularity_iteration.core.prefab.blockentity;

import org.jetbrains.annotations.ApiStatus;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.core.prefab.inventory.ISlotValidator;
import com.miophas.singularity_iteration.core.prefab.inventory.MachineItemHandler;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotType;
import com.miophas.singularity_iteration.core.prefab.item.EmergencyChargePolicy;
import com.miophas.singularity_iteration.core.runtime.upgrade.MachineUpgradeStats;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.api.energy.ICableTier;
import com.miophas.singularity_iteration.core.api.energy.IEnergyTileAccess;
import com.miophas.singularity_iteration.core.api.item.IItemAPI;
import com.miophas.singularity_iteration.core.api.machine.IMachineUpgradeStats;
import com.miophas.singularity_iteration.core.api.machine.ISlotLayout;
import com.miophas.singularity_iteration.core.api.machine.IWorkCompleteCallback;
import com.miophas.singularity_iteration.core.api.recipe.IRecipeAPI;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.List;
import com.miophas.singularity_iteration.core.api.energy.WirelessEnergySources;
import com.miophas.singularity_iteration.core.api.machine.INeighbourSignalTracking;
import com.miophas.singularity_iteration.core.api.machine.IProducerBlock;
import com.miophas.singularity_iteration.core.api.machine.MachineStatus;
import com.miophas.singularity_iteration.core.platform.neoforge.CoreSounds;
import com.miophas.singularity_iteration.core.runtime.PerfCounters;
import com.miophas.singularity_iteration.core.runtime.energy.FeMachineBridge;
import com.miophas.singularity_iteration.core.runtime.processing.MachineSleep;
import com.miophas.singularity_iteration.core.runtime.processing.ItemMoves;
import com.miophas.singularity_iteration.core.runtime.processing.RecipeSlots;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Containers;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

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
public abstract class AbstractProcessingMachineBlockEntity extends AbstractEnergyBlockEntity implements WorldlyContainer, ISlotValidator, IProducerBlock {
    /** The ejector and pulling upgrades, for items and for fluids. */
    private final MachineAutomation automation = new MachineAutomation(this);
    /**
     * 0.1.10.8 idle sleep (see {@code MachineSleep}): quiet idle ticks in a row, the change stamp
     * (every {@code setChanged}, so every inventory change too), the stored energy at the end of the
     * last full tick, and while asleep: the stamp at sleep and the game time of the safety recheck.
     */
    private int sleepQuietTicks;
    long sleepStamp;   // also read by MachineAutomation
    private long sleepStampSeen, sleepEnergy, sleepUntil;
    private boolean asleep;


    protected final SlotLayout slotLayout;
    protected MachineItemHandler itemHandler;
    // Capability wrappers are immutable views; reuse one per side instead of allocating on every lookup.
    private final EnumMap<Direction, SidedItemHandler> sidedItemHandlers = new EnumMap<>(Direction.class);
    private SidedItemHandler unsidedItemHandler;

    protected int progress;
    protected int maxProgress;
    protected final int baseMaxProgress;
    protected final long baseMaxReceive;

    protected final long baseCapacity;

    protected boolean isWorking;

    // Change detection for input slot items (used to reset progress)
    protected ItemStack[] lastInputStacks;

    public static final int WORK_SOUND_INTERVAL = 40;
    protected int workSoundTick;

    protected final long energyPerTick;
    protected final int slotCount;
    // SlotLayout is immutable. Keep the hot-path index arrays once per machine instead
    // of allocating a new int[] for every recipe and automation check.
    private final int[] inputSlotIndices;
    private final int[] outputSlotIndices;
    private final int[] sideSlotIndices;

    protected IMachineUpgradeStats upgradeStats = MachineUpgradeStats.empty();
    /** 0.1.11.158: wireless upgrades in the upgrade slots (see {@link #chargeWirelessly()}). */
    protected int wirelessUpgrades;
    // Upgrade slots change infrequently; rebuild the immutable snapshot only after a slot mutation.
    private boolean upgradeStatsDirty = true;

    // ==================== API method layer ====================
    // All recipe and energy operations go through these protected methods. Subclasses can override them to change the behavior.

    /**
     * Gets the recipe API instance.
     */
    protected IRecipeAPI getRecipeAPI() {
        return MioIcifAPI.instance().getRecipeAPI();
    }

    /**
     * Gets the item API instance.
     */
    protected IItemAPI getItemAPI() {
        return MioIcifAPI.instance().getItemAPI();
    }

    /**
     * Gets the energy API access interface (through the parent class).
     */
    @Override
    protected IEnergyTileAccess getEnergyAPI() {
        return super.getEnergyAPI();
    }

    /**
     * Finds a recipe through the API.
     * Subclasses can override this method to supply custom recipe lookup logic.
     */
    @SuppressWarnings("deprecation")
    protected <T extends Recipe<?>> Optional<RecipeHolder<T>> apiFindRecipe(
            RecipeType<T> type, ItemStack input, Level level) {
        return getRecipeAPI().findRecipe(type, input, level);
    }

    /**
     * Gets the recipe output through the API.
     */
    protected ItemStack apiGetRecipeOutput(RecipeHolder<?> recipe) {
        return getRecipeAPI().getRecipeOutput(recipe);
    }

    /**
     * Gets the recipe processing time through the API.
     */
    protected int apiGetRecipeProcessTime(RecipeHolder<?> recipe) {
        return getRecipeAPI().getRecipeProcessTime(recipe);
    }

    /**
     * Gets the recipe energy cost through the API.
     */
    protected long apiGetRecipeEnergyCost(RecipeHolder<?> recipe) {
        return getRecipeAPI().getRecipeEnergyCost(recipe);
    }

    /**
     * Checks through the API if the item is a battery.
     * Subclasses can override this method to support custom battery types.
     */
    protected boolean apiIsBattery(ItemStack stack) {
        return getItemAPI().isBattery(stack);
    }

    /**
     * Charges a battery through the API.
     */
    protected long apiChargeBattery(ItemStack stack, long amount, boolean simulate) {
        return getItemAPI().chargeBattery(stack, amount, simulate);
    }

    /**
     * Discharges a battery through the API.
     */
    protected long apiDischargeBattery(ItemStack stack, long amount, boolean simulate) {
        return getItemAPI().dischargeBattery(stack, amount, simulate);
    }

    /**
     * Gets the battery capacity through the API.
     */
    protected long apiGetBatteryCapacity(ItemStack stack) {
        return getItemAPI().getBatteryCapacity(stack);
    }

    /**
     * Gets the current battery energy through the API.
     */
    protected long apiGetBatteryStored(ItemStack stack) {
        return getItemAPI().getBatteryStored(stack);
    }

    /**
     * Gets the battery charge rate through the API.
     */
    protected long apiGetChargeRate(ItemStack stack) {
        return getItemAPI().getChargeRate(stack);
    }

    /**
     * Charges electric armor through the API.
     */
    protected long apiChargeElectricArmor(ItemStack stack, long amount, boolean simulate) {
        return getItemAPI().chargeElectricArmor(stack, amount, simulate);
    }

    /**
     * Discharges electric armor through the API.
     */
    protected long apiDischargeElectricArmor(ItemStack stack, long amount, boolean simulate) {
        return getItemAPI().dischargeElectricArmor(stack, amount, simulate);
    }

    /**
     * Checks through the API if the item is electric armor.
     */
    protected boolean apiIsElectricArmor(ItemStack stack) {
        return getItemAPI().isElectricArmor(stack);
    }

    /**
     * Checks through the API if the item is an electric tool.
     */
    protected boolean apiIsElectricTool(ItemStack stack) {
        return getItemAPI().isElectricTool(stack);
    }

    /**
     * Uses energy through the API (internal work).
     * It uses apiUseEnergy, which ignores the maxExtract limit.
     */
    protected boolean apiConsumeEnergy(long amount) {
        long consumed = apiUseEnergy(amount, false);
        return consumed >= amount;
    }

    /**
     * Gets the current stored energy through the API.
     * It accesses energyStorage directly, because a call through getEnergyAPI() causes infinite recursion.
     */
    @Override
    protected long apiGetStoredEnergy() {
        return energyStorage.getAmount();
    }

    /**
     * Receives energy through the API.
     * It accesses energyStorage directly, because a call through getEnergyAPI() causes infinite recursion.
     */
    @Override
    protected long apiReceiveEnergy(long amount, boolean simulate) {
        return energyStorage.receive(amount, simulate);
    }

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
        this.progress = 0;
        this.isWorking = false;
        this.workSoundTick = 0;
        this.lastInputStacks = null;

        this.setAsConsumer();

        this.itemHandler = createItemHandler(slotLayout);
    }

    public AbstractProcessingMachineBlockEntity(BlockPos pos, BlockState state, BlockEntityType<?> type,
                             long capacity, long maxReceive, long maxExtract,
                             int maxProgress, ISlotLayout slotLayout, long energyPerTick, ICableTier cableTier) {
        this(pos, state, type, capacity, maxReceive, maxExtract, maxProgress,
             SlotLayout.fromISlotLayout(slotLayout), energyPerTick, CableTier.fromICableTier(cableTier));
    }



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

    /**
     * 0.1.10.7: tells the item automation pacing that an item upgrade moved something (subclasses
     * with their own item transfers call it; the built-in transfers do).
     */
    protected final void noteAutomationMove() {
        automation.noteMove();
    }

    /** @deprecated Does nothing. The slot layout ({@code SlotType.UPGRADE}) sets the upgrade slots. */
    @Deprecated(since = "0.1.7.14")
    protected void initUpgradeSlots() {
    }

    /** @deprecated Does nothing. Put the upgrade slots in the slot layout ({@code SlotType.UPGRADE}). */
    @Deprecated(since = "0.1.7.14")
    protected void setUpgradeSlots(int start, int count) {
    }

    @Override
    public ISlotLayout getSlotLayout() {
        return slotLayout;
    }

    @Override
    public boolean isValidForSlot(int slot, ItemStack stack, SlotType type) {
        return isItemValidForSlot(slot, stack);
    }

    protected boolean isItemValidForSlot(int slot, ItemStack stack) {
        return true;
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
     * 0.1.11.415: the rule of the slots that mean the same in every machine: the battery slot takes batteries, the upgrade
     * slots take upgrades, and all the others refuse. A machine's {@link #isItemValidForSlot} answers for its own slots
     * and leaves the rest to this.
     */
    protected final boolean acceptsCommonSlot(int slot, ItemStack stack) {
        SlotType type = slotLayout.getInternalSlotType(slot);
        return type == SlotType.BATTERY ? isBattery(stack) : type == SlotType.UPGRADE && getItemAPI().isUpgrade(stack);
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

    protected boolean isUpgradeSlot(int slot) {
        return slotLayout.isType(slot, SlotType.UPGRADE);
    }

    /** This old constant stays for compatibility. For the real policy, see {@link EmergencyChargePolicy}. */
    public static final long REDSTONE_ENERGY_VALUE = EmergencyChargePolicy.DEFAULT_ENERGY_VALUE;

    protected boolean isBattery(ItemStack stack) {
        return getItemAPI().isBattery(stack)
            || EmergencyChargePolicy.applies(stack)
            || FeMachineBridge.dischargeable(stack);
    }

    protected boolean canExtractItem(int slot, @Nullable Direction side) {
        SlotType type = slotLayout.getInternalSlotType(slot);
        return type == SlotType.OUTPUT;
    }

    protected int getBatterySlot() {
        return slotLayout.getStart(SlotType.BATTERY);
    }

    /**
     * Update logic for each tick.
     */
    public static void tick(Level level, BlockPos pos, BlockState state, AbstractProcessingMachineBlockEntity blockEntity) {
        if (level.isClientSide()) {
            return;
        }
        blockEntity.holdChanges();
        try {
            serverTick(level, pos, state, blockEntity);
        } finally {
            blockEntity.releaseChanges();
        }
    }

    private static void serverTick(Level level, BlockPos pos, BlockState state, AbstractProcessingMachineBlockEntity blockEntity) {
        // 0.1.10.8: an idle machine sleeps (see MachineSleep). Its automation upgrades keep running;
        // anything they move changes the inventory and wakes the machine at the next tick.
        if (blockEntity.asleep) {
            if (blockEntity.stillAsleep(level)) {
                MachineSleep.noteSkipped();
                blockEntity.chargeWirelessly();
                blockEntity.handleAutomationUpgrades();
                return;
            }
            blockEntity.asleep = false;
            // 0.1.10.38: woken only by the recheck timer (nothing changed), one quiet tick puts it back to sleep. It used to
            // count QUIET_TICKS full ticks again, so an idle machine ran every second tick in full (20 awake, 20 asleep).
            blockEntity.sleepQuietTicks = blockEntity.wokeByTimerOnly()
                ? MachineSleep.QUIET_TICKS - 1 : 0;
        }
        long stampBefore = blockEntity.sleepStamp;
        boolean production = false;
        PerfCounters.add(PerfCounters.Kind.MACHINE_TICKS);

        // Refresh the upgrade statistics and apply their effects.
        blockEntity.recalculateUpgradeStats();
        blockEntity.chargeWirelessly();

        // Run the energy transfer logic of the parent class
        AbstractEnergyBlockEntity.tick(level, pos, state, blockEntity);

        // Detect changes of the input slot items. If they changed, reset the progress
        blockEntity.checkInputChanged();

        // Per-tick hook for subclasses (for example the tick callback of GenericMachineBlockEntity)
        blockEntity.onTick();

        // Redstone inversion upgrade: it controls whether the redstone signal stops the machine
        if (!blockEntity.canWorkRedstone()) {
            blockEntity.stopWork();
        } else {
            production = true;
            blockEntity.tickProduction();
        }

        // Discharge the battery slot (only take energy from the battery, do not charge the battery)
        blockEntity.handleBatterySlot();

        // Run automation upgrades (eject, import and similar)
        // Note: automation upgrades must continue to run also when the redstone signal stops the machine
        blockEntity.handleAutomationUpgrades();

        // Work sound: play it periodically while the machine works
        if (blockEntity.isWorking) {
            blockEntity.workSoundTick++;
            if (blockEntity.workSoundTick >= WORK_SOUND_INTERVAL) {
                blockEntity.workSoundTick = 0;
                var workSound = blockEntity.getWorkSound();
                if (workSound != null) level.playSound(null, pos, workSound,
                    SoundSource.BLOCKS, 0.5F, 1.0F);
            }
        } else {
            blockEntity.workSoundTick = 0;
        }
        blockEntity.noteQuiet(level, production, stampBefore);
    }

    /**
     * 0.1.10.8: true when this machine may sleep while idle (see {@code MachineSleep}). Return true
     * only when {@code canWork()} depends on nothing but the inventory, the saved state (every change
     * of it calls {@code setChanged()}) and the stored energy: those wake the machine. Otherwise a
     * change can be noticed up to {@code MachineSleep.RECHECK_TICKS} ticks late. Default: false.
     */
    protected boolean idleSleepAllowed() {
        return false;
    }

    /** 0.1.10.8: true while the machine sleeps (for tests and diagnostics). */
    public final boolean isIdleAsleep() {
        return asleep;
    }

    /** 0.1.10.8: wakes the machine for its next tick (for code that changes it without {@code setChanged()}). */
    public final void wakeFromIdleSleep() {
        asleep = false;
        sleepQuietTicks = 0;
    }

    /** The sleep holds while nothing changed: stamp, work, progress, stored energy, and the recheck time. */
    private boolean stillAsleep(Level level) {
        return MachineSleep.enabled()
            && sleepStamp == sleepStampSeen && !isWorking && progress == 0
            && level.getGameTime() < sleepUntil && apiGetStoredEnergy() == sleepEnergy && !isRemoved();
    }

    // ------------------------------------------------------------------ 0.1.10.38: redstone tracking and the lit state

    /** Ticks after which a tracked redstone input is read again anyway (inputs of mods that skip neighbour updates). */
    private static final int REDSTONE_REFRESH = 20;
    private boolean redstoneKnown, redstoneCached;
    private long redstoneReadAt;

    /**
     * 0.1.10.38: whether a neighbour powers this machine. On a block that reports neighbour changes (INeighbourSignalTracking)
     * the input is kept from those reports and read again at most every REDSTONE_REFRESH ticks; it used to cost six neighbour
     * signals (and their neighbours for conductors: up to 42 block reads) on every tick of every awake machine.
     */
    protected final boolean redstoneSignal() {
        if (level == null) return false;
        long now = level.getGameTime();
        boolean tracked = getBlockState().getBlock() instanceof INeighbourSignalTracking;
        if (!tracked || !redstoneKnown || now - redstoneReadAt >= REDSTONE_REFRESH) {
            redstoneCached = level.hasNeighborSignal(worldPosition);
            redstoneKnown = true;
            redstoneReadAt = now;
            PerfCounters.add(PerfCounters.Kind.REDSTONE_READS);
        }
        return redstoneCached;
    }

    /**
     * 0.1.10.38: a neighbour changed (called by the block, INeighbourSignalTracking). Reads the redstone input once; when it
     * changed, the machine wakes from its idle sleep, so a lever starts or stops it at its next tick.
     */
    public final void neighbourSignalChanged() {
        if (level == null || level.isClientSide()) return;
        boolean powered = level.hasNeighborSignal(worldPosition);
        boolean changed = !redstoneKnown || powered != redstoneCached;
        redstoneCached = powered;
        redstoneKnown = true;
        redstoneReadAt = level.getGameTime();
        if (changed) wakeFromIdleSleep();
    }

    /** 0.1.10.38: ticks a machine stays lit after it stopped working. */
    public static final int LIT_OFF_DELAY = LitLamp.OFF_DELAY;
    private final LitLamp lamp = new LitLamp();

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

    /** 0.1.10.38: the sleep ended only because its recheck time came: stamp, work, progress and stored energy are unchanged. */
    private boolean wokeByTimerOnly() {
        return MachineSleep.enabled()
            && sleepStamp == sleepStampSeen && !isWorking && progress == 0 && apiGetStoredEnergy() == sleepEnergy && !isRemoved();
    }

    /** After a full tick: count a quiet idle tick, and sleep after {@code MachineSleep.QUIET_TICKS} of them. */
    private void noteQuiet(Level level, boolean production, long stampBefore) {
        // most machines do not sleep: nothing more to do for them
        if (!idleSleepAllowed() || !MachineSleep.enabled()) {
            sleepQuietTicks = 0;
            return;
        }
        long energy = apiGetStoredEnergy();
        int battery = getBatterySlot();
        boolean quiet = production && !isWorking && progress == 0 && !cycle.held && sleepStamp == stampBefore && energy == sleepEnergy
            && (battery < 0 || battery >= itemHandler.getSlots() || itemHandler.getStackInSlot(battery).isEmpty());
        sleepEnergy = energy;
        if (!quiet) { sleepQuietTicks = 0; return; }
        if (++sleepQuietTicks < MachineSleep.QUIET_TICKS) return;
        asleep = true;
        sleepStampSeen = sleepStamp;
        sleepUntil = level.getGameTime() + MachineSleep.RECHECK_TICKS;
    }

    /** Override for an addon-specific sound, or return null for a silent machine. */
    protected @org.jetbrains.annotations.Nullable SoundEvent getWorkSound() {
        return MachinePresentation.workSound();
    }

    // SCEX: extension point for machines with a measured, discrete operation cycle.
    // Keep the existing scheduler for machines with their own heat/fluid/continuous logic.
    protected void tickProduction() {
        if (runsParallel()) { tickParallel(); return; }   // 0.1.11.286: one operation is shorter than a tick
        operationCarry = 0;
        lastTickOperations = 0;
        if (canWork()) {
            // 0.1.11.2: work cycle upgrades and MachineWorkStartEvent. A hold behaves like a wait for energy.
            if (!cycle.open && progress == 0 && !beginWorkCycle()) {
                stopWork();
                updateProgress();
                return;
            }
            int finished = finishedOperations;
            int progressBefore = progress;
            doWork();
            if (finished != finishedOperations) {
                completeWorkCycles(finishedOperations - finished);
                // The next cycle starts in this tick when the machine goes on working.
                if (isWorking && progress == 0 && !beginWorkCycle()) stopWork();
            } else if (cycle.open && progressBefore > 0 && progress == 0) {
                // 0.1.11.3: a machine that ends its operation without finishWork() or countFinishedOperation() (an
                // addon machine, for example) still ends the cycle; its factors stuck for good and a hold was never
                // asked again. No completion callback, since nothing says an output was made.
                closeWorkCycle();
            }
        } else {
            if (shouldResetProgress()) progress = 0;
            stopWork();
            cycle.held = false;   // 0.1.11.3: a hold ends with the work, so the idle machine can sleep again
            if (progress == 0) closeWorkCycle();
        }
        updateProgress();
    }

    // ------------------------------------------------------------------ 0.1.11.2: work cycle upgrades

    private final WorkCycle cycle = new WorkCycle(this);
    /** Operations finished through {@link #finishWork()} so far (not saved). */
    private int finishedOperations;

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
    protected final int finishedOperations() { return finishedOperations; }

    /**
     * 0.1.11.3: counts one finished operation that made an output, for a machine that ends its operation without
     * {@link #finishWork()} (it sets the progress back itself). The default scheduler then calls the work cycle
     * upgrades' {@code onCycleComplete} and posts MachineWorkCompleteEvent, as for {@code finishWork()}.
     */
    protected final void countFinishedOperation() { finishedOperations++; }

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
        ItemStack rest = bonus.copy();
        int[] outputs = getOutputSlots();
        for (int pass = 0; pass < 2 && !rest.isEmpty(); pass++) {
            for (int slot : outputs) {
                if (rest.isEmpty()) break;
                if (slot < 0 || slot >= itemHandler.getSlots()) continue;
                ItemStack current = itemHandler.getStackInSlot(slot);
                int limit = Math.min(itemHandler.getSlotLimit(slot), rest.getMaxStackSize());
                if (pass == 0 && !current.isEmpty() && ItemStack.isSameItemSameComponents(current, rest)) {
                    int move = Math.min(rest.getCount(), Math.min(itemHandler.getSlotLimit(slot), current.getMaxStackSize()) - current.getCount());
                    if (move <= 0) continue;
                    ItemStack grown = current.copyWithCount(current.getCount() + move);
                    itemHandler.setStackInSlot(slot, grown);
                    rest.shrink(move);
                } else if (pass == 1 && current.isEmpty() && limit > 0) {
                    int move = Math.min(rest.getCount(), limit);
                    itemHandler.setStackInSlot(slot, rest.copyWithCount(move));
                    rest.shrink(move);
                }
            }
        }
        setChanged();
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

    protected long getProcessingCapacity() {
        // 0.1.11.286: in parallel mode the buffer also holds one tick of operations
        return baseCapacity + upgradeStats.getEnergyCapacityBonus() + parallelBufferExtra();
    }

    /** 0.1.11.286: energy for one tick of parallel operations (0 in normal mode). */
    protected final long parallelBufferExtra() {
        // 0.1.11.294: sized by the overclock alone (a slow rotor or a cold chamber does not make it 1.6^n EU/t again)
        return pastOneTick() ? fullTickEnergy() : 0;
    }

    /**
     * 0.1.11.294: the energy of a tick at full overclock past one operation a tick: its operations (at most 64) at the
     * frozen energy of one. A tick that runs the normal way while past that point (a rotor spinning up) pays this, not the
     * overclock's 1.6^n EU/t.
     */
    protected final long fullTickEnergy() {
        long perOperation = parallelEnergyPerOperation();
        int operations = (int) Math.min(MAX_OPERATIONS_PER_TICK, Math.max(1, Math.ceil(overclockOperationsPerTick() - 1e-9)));
        return perOperation > Long.MAX_VALUE / 2 / operations ? Long.MAX_VALUE / 2 : perOperation * operations;
    }

    /** 0.1.11.294: the energy a normal (not parallel) working tick pays. */
    protected final long normalTickEnergy() {
        return pastOneTick() ? fullTickEnergy() : getEffectiveEnergyPerTick();
    }

    // ------------------------------------------------------------------ 0.1.11.286: overclock parallel
    /** At most this many operations in one tick (one stack): 1,280 a second. */
    public static final int MAX_OPERATIONS_PER_TICK = 64;
    /** Fraction of an operation carried to the next tick in parallel mode (not saved). */
    private double operationCarry;
    /** Operations done in the last tick (for the screen; not saved). */
    private int lastTickOperations;
    /** True while a parallel batch runs: the batch pays for each operation itself. */
    private boolean parallelPaid;
    /**
     * 0.1.11.437: how often changes are held now (nested), and whether one waits. A tick changes the same machine many times
     * (operations, slots, upgrades), and every {@code setChanged()} asks twelve blocks around it whether a comparator reads
     * the machine: 45 % of the time of a hall of overclocked machines. Held, they become one call at the end of the tick.
     */
    private int changesHeld;
    private boolean changeWaits;

    private void holdChanges() { changesHeld++; }

    private void releaseChanges() {
        if (--changesHeld > 0 || !changeWaits) return;
        changeWaits = false;
        super.setChanged();
    }

    /**
     * 0.1.11.286: whether this machine turns overclock speed beyond one operation a tick into several operations in the
     * same tick ({@link #tickParallel()}). Off by default: a machine opts in when one call of {@link #doWork()} with the
     * progress at {@code maxProgress} finishes exactly one operation, or it overrides {@link #runParallelOperations}.
     */
    protected boolean parallelCapable() {
        return false;
    }

    /** 0.1.11.286: operations per tick at the current speed; 1 or less means one operation takes a tick or longer. */
    public final double operationsPerTick() {
        return overclockOperationsPerTick() * speedShare();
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

    /**
     * 0.1.11.287: past one operation a tick the energy of an operation stops rising. Each overclocker multiplies the time by
     * 0.7 and the power by 1.6, so one operation costs 1.12 times more per overclocker; beyond the overclock that makes an
     * operation exactly one tick long, further overclockers only add operations at that energy. In closed form: the tick's
     * power divided by {@code ops^(1 + ln(1.6 x 0.7) / -ln 0.7)}, ops being the overclock's operations a tick.
     */
    public static final double PARALLEL_ENERGY_EXPONENT = 1 + Math.log(
        MachineUpgradeStats.OVERCLOCKER_ENERGY_MULTIPLIER
            * MachineUpgradeStats.OVERCLOCKER_SPEED_MULTIPLIER)
        / -Math.log(MachineUpgradeStats.OVERCLOCKER_SPEED_MULTIPLIER);

    /** 0.1.11.287: the energy of one parallel operation for a tick's power {@code power} (see {@link #PARALLEL_ENERGY_EXPONENT}). */
    protected final long parallelEnergyFor(long power) {
        return parallelEnergyFor(power, unclockedEnergyPerTick());
    }

    /**
     * 0.1.11.294: as {@link #parallelEnergyFor(long)}, with {@code unclocked} the same power with no overclocker. Past about
     * 88 overclockers the overclocked power no longer fits a long and stops at its limit, which made an operation cheaper
     * the more overclockers there were; then the power is taken from {@code unclocked} times the overclock's factor.
     */
    protected final long parallelEnergyFor(long power, double unclocked) {
        double ops = Math.max(1.0, overclockOperationsPerTick());
        double p = power;
        if (power >= SATURATED_POWER && unclocked > 0) p = unclocked * upgradeStats.getEnergyUsageMultiplier();
        if (p == energyOfPower && ops == energyOfOperations) return energyOfOne;   // asked several times a tick
        double e = Math.exp(Math.log(Math.max(1e-300, p)) - PARALLEL_ENERGY_EXPONENT * Math.log(ops));
        energyOfPower = p;
        energyOfOperations = ops;
        return energyOfOne = Math.max(0L, (long) Math.ceil(e - 1e-9));
    }

    /** 0.1.11.437: the last answer of {@link #parallelEnergyFor(long, double)} and what it was for. */
    private double energyOfPower = -1, energyOfOperations = -1;
    private long energyOfOne;

    /** 0.1.11.294: an overclocked power at or above this may have stopped at the long limit. */
    private static final long SATURATED_POWER = 1L << 52;

    /** 0.1.11.294: the machine's EU/t with no overclocker (the work cycle factor included). */
    protected long unclockedEnergyPerTick() {
        return cycleScaledEnergy(getEnergyPerTick());
    }

    /**
     * 0.1.11.294: the energy of one operation {@code raw} (at the current overclock, 1.12 times more per overclocker) as at
     * the overclock that makes it one tick: past that point it does not grow any more ({@link #PARALLEL_ENERGY_EXPONENT}).
     * Buffers sized from it stop growing there, so more overclockers no longer make a buffer the grid can never fill.
     */
    protected final double frozenOperationEnergy(double raw) {
        double ops = Math.max(1.0, overclockOperationsPerTick());
        return raw / Math.pow(ops, PARALLEL_ENERGY_EXPONENT - 1);
    }

    /** 0.1.11.294: true when the overclock alone makes an operation shorter than a tick (a slow rotor or a cold melt aside). */
    protected final boolean pastOneTick() {
        return parallelByOverclock() && overclockOperationsPerTick() > 1 + 1e-9;
    }

    /**
     * 0.1.11.294: whether this kind of machine runs several operations a tick once overclocked (a furnace does even while
     * its chamber is still cold, when {@link #parallelCapable()} says no for now). Sizes the buffer.
     */
    protected boolean parallelByOverclock() {
        return parallelCapable();
    }

    /**
     * 0.1.11.294: the buffer past one operation a tick: the stock buffer, the storage upgrades and one tick of operations
     * (at least one operation at its frozen energy, so it does not jump while a rotor spins up).
     */
    protected final long parallelCapacity() {
        long fixed = baseCapacity + (long) upgradeStats.getEnergyStorageCount() * MachineUpgradeStats.ENERGY_STORAGE_BONUS;
        long extra = Math.max(parallelEnergyPerOperation(), parallelBufferExtra());
        return extra > Long.MAX_VALUE - fixed ? Long.MAX_VALUE : fixed + extra;
    }

    /** 0.1.11.286: true when this machine runs several operations a tick now. */
    public final boolean runsParallel() {
        return parallelCapable() && operationsPerTick() > 1 + 1e-9;
    }

    /** 0.1.11.286: the energy of one operation in parallel mode (0.1.11.287: as at one operation a tick). */
    protected long parallelEnergyPerOperation() {
        return parallelEnergyFor(getEffectiveEnergyPerTick());   // 0.1.11.287: no dearer than at one operation a tick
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

    /** 0.1.11.287: the voltage tier the machine has without transformer upgrades (index into CableTier.allTiers()). */
    public final int baseCableTierIndex() {
        var tiers = CableTier.allTiers();
        long rating = ((ICableTier) energyStorage.getCableTier()).getPowerRating();
        for (int i = 0; i < tiers.size(); i++) if (tiers.get(i).powerRating >= rating) return i;
        return tiers.size() - 1;
    }

    /** 0.1.11.287: the installed transformer upgrades. */
    public final int getTransformerUpgrades() {
        recalculateUpgradeStats();
        return upgradeStats.getTransformerCount();
    }

    /** 0.1.11.287: in parallel mode the power the machine draws (the tick's operations at their energy), not the overclock's EU/t. */
    @Override
    public long getDisplayedEnergyPerTick() {
        if (!runsParallel()) return getEffectiveEnergyPerTick();
        long perOperation = parallelEnergyPerOperation();
        int operations = (int) Math.min(MAX_OPERATIONS_PER_TICK, Math.floor(operationsPerTick() + 1e-9));
        return perOperation > Long.MAX_VALUE / Math.max(1, operations) ? Long.MAX_VALUE : perOperation * operations;
    }

    /** 0.1.11.286: operations the buffer must hold for one tick: 1, or up to 64 in parallel mode. */
    protected final int bufferedOperations() {
        return runsParallel() ? (int) Math.min(MAX_OPERATIONS_PER_TICK, Math.ceil(operationsPerTick() - 1e-9)) : 1;
    }

    /** 0.1.11.286: operations done in the last tick (0 when idle; 1 a tick or less in normal mode reads 0 or 1). */
    public int getLastTickOperations() {
        return lastTickOperations;
    }

    /**
     * 0.1.11.286 (overclock parallel): one tick when an operation is shorter than a tick. The speed gives the operations of
     * this tick (the fraction is carried, at most {@link #MAX_OPERATIONS_PER_TICK}); they run while the input, the output
     * room and the energy last, and each one pays its own energy. Operations the machine could not do (no input, output
     * full, short of energy) are dropped, not saved up.
     */
    protected final void tickParallel() {
        long perOperation = parallelEnergyPerOperation();
        fitBuffer();
        boolean ready;
        parallelPaid = true;
        try { ready = canWork(); } finally { parallelPaid = false; }
        if (!ready || apiGetStoredEnergy() < perOperation) {
            boolean changed = isWorking || progress != 0;
            operationCarry = 0;
            lastTickOperations = 0;
            if (!ready) { progress = 0; closeWorkCycle(); cycle.held = false; }
            stopWork();
            if (changed) setChanged();
            return;
        }
        if (!cycle.open && !beginWorkCycle()) { stopWork(); return; }
        double v = operationsPerTick() + operationCarry;
        int wanted = (int) Math.min(MAX_OPERATIONS_PER_TICK, Math.floor(v + 1e-9));
        operationCarry = wanted >= MAX_OPERATIONS_PER_TICK ? 0 : Math.max(0, v - wanted);
        int finished = finishedOperations, done;
        parallelPaid = true;
        holdChanges();   // also for a machine with a tick of its own
        try {
            done = runParallelOperations(wanted, perOperation);
            if (done > 0) setChanged();
        } finally { parallelPaid = false; progress = 0; releaseChanges(); }
        if (done < wanted) operationCarry = 0;
        lastTickOperations = done;
        isWorking = done > 0;
        if (done > 0 && level != null) lastFinishTick = level.getGameTime();
        completeWorkCycles(finishedOperations - finished);
    }

    /**
     * 0.1.11.286: runs up to {@code operations} operations of one tick and returns how many were done. The default runs
     * {@link #doWork()} with the progress at its end once per operation, while {@link #canWork()} holds and the energy for the
     * next one is stored, and pays {@code energyPerOperation} after each one that finished. A machine that can do the batch
     * in one step (one recipe lookup, take N, put N) overrides it; it pays with {@link #payParallelOperations}.
     */
    protected int runParallelOperations(int operations, long energyPerOperation) {
        int done = 0;
        while (done < operations) {
            if (apiGetStoredEnergy() < energyPerOperation || !canWork() || !beforeParallelOperation()) break;
            int before = finishedOperations;
            progress = maxProgress;
            doWork();
            if (finishedOperations == before) break;
            payParallelOperations(1, energyPerOperation);
            done++;
        }
        return done;
    }

    /** 0.1.11.286: true inside a parallel batch (each {@link #doWork()} call is one whole, already paid operation). */
    protected final boolean inParallelBatch() {
        return parallelPaid;
    }

    /** 0.1.11.286: called before each operation of a default parallel batch; false stops the batch (washer: its water). */
    protected boolean beforeParallelOperation() {
        return true;
    }

    /**
     * 0.1.11.286: the batch of one tick in one step for a recipe that takes {@code consumed} items from {@code inputSlot}
     * and gives {@code results} (one stack per output slot) every time: as many operations as the input, the output room
     * and the stored energy allow, at most {@code operations}; one inventory change, one payment. Returns the count.
     */
    protected final int settleBatch(int operations, long energyPerOperation, int inputSlot, int consumed, int[] outputSlots,
                                    List<ItemStack> results) {
        int n = RecipeSlots.batchFits(itemHandler, inputSlot, consumed,
            outputSlots, results, affordableOperations(operations, energyPerOperation));
        if (n <= 0) return 0;
        RecipeSlots.runBatch(itemHandler, inputSlot, consumed, outputSlots, results, n);
        payParallelOperations(n, energyPerOperation);
        countFinishedOperations(n);
        return n;
    }

    /** 0.1.11.286: {@code n} operations a batch finished (work cycle count and the completion cue). */
    protected final void countFinishedOperations(int n) {
        if (n <= 0) return;
        finishedOperations += n;
        playCompletionCue();
    }

    /** 0.1.11.286: pays {@code operations} parallel operations. */
    protected final void payParallelOperations(int operations, long energyPerOperation) {
        if (operations > 0 && energyPerOperation > 0) apiUseEnergy(energyPerOperation * operations, false);
    }

    /** 0.1.11.286: the most operations the stored energy pays for, at most {@code operations}. */
    protected final int affordableOperations(int operations, long energyPerOperation) {
        if (energyPerOperation <= 0) return operations;
        return (int) Math.min(operations, apiGetStoredEnergy() / energyPerOperation);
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

    // ------------------------------------------------------------------ 0.1.10.6: overclock throttle
    /** Share of the installed overclockers that work, in percent (the overclock slider of the GUI; saved). */
    private int overclockThrottle = 100;
    /** Overclockers in the upgrade slots, before the throttle. */
    private int installedOverclockers;
    /** Game time of the last finished operation (for the progress display of fast machines). */
    private long lastFinishTick = Long.MIN_VALUE / 2;

    /** Active overclockers for {@code installed} ones at {@code percent} throttle: round(installed x percent / 100). */
    public static int activeOverclockers(int installed, int percent) {
        return (int) Math.round(Math.max(0, installed) * Math.max(0, Math.min(100, percent)) / 100.0);
    }

    /** The statistics with the throttle applied; records the installed overclocker count. */
    protected MachineUpgradeStats throttled(MachineUpgradeStats raw) {
        installedOverclockers = raw.getOverclockerCount();
        return raw.withActiveOverclockers(activeOverclockers(installedOverclockers, overclockThrottle));
    }

    public int getInstalledOverclockers() {
        recalculateUpgradeStats();
        return installedOverclockers;
    }

    public int getOverclockThrottle() { return overclockThrottle; }

    /** Overclockers that work now (installed x throttle). */
    public int getActiveOverclockers() { return activeOverclockers(getInstalledOverclockers(), overclockThrottle); }

    /** Sets the throttle (0..100 %); the speed and the energy use follow from the next tick. */
    public void setOverclockThrottle(int percent) {
        int value = Math.max(0, Math.min(100, percent));
        if (value == overclockThrottle) return;
        overclockThrottle = value;
        upgradeStatsDirty = true;
        recalculateUpgradeStats();
        setChanged();
    }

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

    /**
     * Progress for the GUI. An overclocked machine can finish an operation in the same tick in
     * which it starts the next one, so the progress the client receives is always 0 and the bar
     * looked still (0.1.10.5 report: the recycler). Right after an operation the bar shows full.
     */
    public int getDisplayProgress() {
        if (progress == 0 && level != null && level.getGameTime() - lastFinishTick <= 1) return maxProgress;
        return progress;
    }

    protected void updateProcessingParameters() {
        // The overclocker upgrade now adds more progress per tick. It does not decrease the maximum progress.
        // Thus this code only resets a maxProgress that an old save possibly changed back to the base value.
        int target = cycleScaledTicks(this.baseMaxProgress);   // 0.1.11.2: baseMaxProgress without a cycle factor
        if (this.maxProgress != target) {
            this.maxProgress = target;
            if (this.progress > this.maxProgress) {
                this.progress = this.maxProgress;
            }
        }
    }

    /**
     * Gets the work progress added per tick (the overclocker upgrade changes it).
     * The overclocker upgrade makes the machine do more progress in 1 tick and use more EU. The voltage tier does not change.
     */
    protected int getProgressPerTick() {
        return Math.max(1, (int) Math.ceil(1.0 / upgradeStats.getProcessTimeMultiplier()));
    }

    /** 0.1.11.111: fraction of a progress step carried to the next tick ({@link #takeProgressStep()}; not saved). */
    private double progressCarry;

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
    protected final int takeProgressStep() {
        double v = exactProgressPerTick() + progressCarry;
        int step = Math.max(1, (int) Math.floor(v));
        progressCarry = Math.max(0, v - step);
        return step;
    }

    /**
     * Gets the current upgrade statistics.
     */
    @Override
    public IMachineUpgradeStats getUpgradeStats() {
        return upgradeStats;
    }

    /**
     * Gets the start index of the upgrade slots.
     */
    public int getUpgradeSlotStart() {
        return slotLayout.getStart(SlotType.UPGRADE);
    }

    /**
     * Gets the number of upgrade slots.
     */
    public int getUpgradeSlotCount() {
        return slotLayout.getCount(SlotType.UPGRADE);
    }

    /** For the machine API: what {@link #canWorkRedstone()} says now. */
    @ApiStatus.Internal
    public final boolean redstoneAllowsWork() { return canWorkRedstone(); }

    /**
     * Checks if the machine can work under redstone control.
     * Default: the machine works when there is no redstone signal, and stops when there is a signal.
     * Redstone inversion upgrade: the machine works when there is a signal, and stops when there is no signal.
     */
    protected boolean canWorkRedstone() {
        if (level == null) {
            return true;
        }
        if (isRemotelyDisabled()) {
            return false;
        }
        boolean powered = redstoneSignal();
        if (upgradeStats.isRedstoneInverted()) {
            return powered;
        }
        return !powered;
    }

    /**
     * Gets the array of input slot indices. Subclasses can override it.
     */
    protected int[] getInputSlots() {
        return inputSlotIndices;
    }

    /**
     * Gets the array of output slot indices. Subclasses can override it.
     */
    protected int[] getOutputSlots() {
        return outputSlotIndices;
    }

    /**
     * Runs the automation upgrades.
     * Subclasses can override it to add more specific fluid or item interaction.
     */
    protected void handleAutomationUpgrades() {
        holdChanges();
        try { automation.run(); } finally { releaseChanges(); }
    }

    // ------------------------------------------------------------------ 0.1.10.6: item routing
    /*
     * Ping-pong: a furnace that pulls dust from a macerator and ejects its ingots back into it fed
     * the macerator, which made dust again, forever (the energy of both machines went nowhere).
     * Now (1) a directionless ejector tries storage neighbours first (chests, barrels, crates, the
     * block tag mio_icif:automation/storage), other blocks next and processing machines last; and
     * (2) items never go back and forth with a processing machine (an SI machine, a vanilla furnace
     * or brewing stand, the tag mio_icif:automation/processor): no eject into a machine that this
     * one pulled from in the last PING_PONG_TICKS, no pull from a machine that this one ejected
     * into, and no eject into a machine whose own ejector reaches this one. Storage neighbours are
     * never restricted, so "pull ore from a chest, put ingots into the same chest" keeps working.
     */

    /** Ticks after a transfer with a processing machine during which items do not go the other way. */
    public static final int PING_PONG_TICKS = 200;
    public static final TagKey<Block> AUTOMATION_STORAGE =
        TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath("mio_icif", "automation/storage"));
    public static final TagKey<Block> AUTOMATION_PROCESSOR =
        TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath("mio_icif", "automation/processor"));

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
     * Ejector upgrade: pushes output slot items into adjacent containers.
     * @param upgradeCount the number of ejector upgrades
     */
    protected void ejectItems(int upgradeCount) {
        automation.ejectItems(automationBatch(upgradeCount));
    }

    /** 0.1.11.286: items an ejector or pulling upgrade moves per slot and run: a whole stack while the machine runs parallel. */
    protected final int automationBatch(int upgradeCount) {
        return runsParallel() ? MAX_OPERATIONS_PER_TICK : Math.max(1, upgradeCount);
    }

    /**
     * Import upgrade: pulls items from adjacent containers into the input slots.
     * @param upgradeCount the number of import upgrades
     */
    protected void pullItems(int upgradeCount) {
        automation.pullItems(automationBatch(upgradeCount));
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
     * Updates the work progress.
     * The overclocker upgrade increases the progress added per tick.
     */
    protected void updateProgress() {
        if (isWorking) {
            progress = Math.min(maxProgress, progress + takeProgressStep());   // 0.1.11.111: exact 0.7^n
        }
        // Progress does not go back. It stays at the current value until the work completes
    }

    /**
     * Checks if the machine can work.
     * @return true if the machine can work
     */
    protected abstract boolean canWork();

    /**
     * Checks if there is a valid recipe (used to decide if the progress must be reset).
     * Subclasses must override this method to check if the input items match a recipe.
     * By default it returns true, which means that the progress is not reset (conservative policy).
     * @return true if there is a valid recipe
     */
    protected boolean hasValidRecipe() {
        return true;
    }

    /**
     * Does the production work.
     */
    protected abstract void doWork();

    /**
     * Stops the work.
     */
    protected void stopWork() {
        isWorking = false;
    }

    /**
     * Detects if the input slot items changed.
     * It resets the work progress only when the item type or NBT changes. A change of count does not reset it.
     * Thus, when automation adds more of the same item, the work progress continues.
     */
    protected void checkInputChanged() {
        int[] inputSlots = getInputSlots();
        if (inputSlots.length == 0) return;

        // Initialize lastInputStacks
        if (lastInputStacks == null || lastInputStacks.length != inputSlots.length) {
            lastInputStacks = new ItemStack[inputSlots.length];
            for (int i = 0; i < inputSlots.length; i++) {
                lastInputStacks[i] = itemHandler.getStackInSlot(inputSlots[i]).copy();
            }
            return;
        }

        // Check each input slot for a change
        boolean changed = false;
        for (int i = 0; i < inputSlots.length; i++) {
            ItemStack current = itemHandler.getStackInSlot(inputSlots[i]);
            ItemStack last = lastInputStacks[i];

            // Detect only item type or NBT changes, not count changes
            // Thus, when automation adds more of the same item, the progress is not reset
            if (!ItemMoves.same(current, last)) {
                changed = true;
                break;
            }
        }

        if (changed) {
            // The input items changed. Reset the progress
            progress = 0;
            isWorking = false;
            closeWorkCycle();   // 0.1.11.2
            // Update the cache
            for (int i = 0; i < inputSlots.length; i++) {
                lastInputStacks[i] = itemHandler.getStackInSlot(inputSlots[i]).copy();
            }
        }
    }

    /**
     * Checks if the progress must be reset (when the input slot items change).
     * Default implementation: reset only when the input slot is empty or the recipe does not match. Keep the progress when power is lost.
     * Subclasses can override this method to use custom reset logic.
     * @return true if the progress must be reset
     */
    protected boolean shouldResetProgress() {
        int[] inputSlots = getInputSlots();
        if (inputSlots.length == 0) return false;
        ItemStack input = itemHandler.getStackInSlot(inputSlots[0]);
        if (input.isEmpty()) {
            return true;
        }
        return !hasValidRecipe();
    }

    /**
     * Completes the production.
     */
    protected void finishWork() {
        countFinishedOperation();   // 0.1.11.2: counted for the work cycle dispatch
        progress = 0;
        isWorking = false;
        if (level != null) lastFinishTick = level.getGameTime();
        playCompletionCue();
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

    /**
     * Per-tick hook for subclasses (does nothing by default).
     */
    protected void onTick() {
        // hook for subclasses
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

    @Override
    public void setLit(boolean lit) {
        if (getLevel() != null && !getLevel().isClientSide) {
            BlockState state = getBlockState();
            for (var property : state.getProperties()) {
                if (property instanceof BooleanProperty boolProp
                    && "lit".equals(boolProp.getName())) {
                    if (state.getValue(boolProp) != lit) {
                        getLevel().setBlock(getBlockPos(), state.setValue(boolProp, lit), 3);
                    }
                    return;
                }
            }
        }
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
        long need = Math.max(1, runsParallel() ? parallelEnergyPerOperation() : normalTickEnergy());   // 0.1.11.294
        int[] inputs = getInputSlots();
        boolean hasInput = false;
        for (int slot : inputs) {
            if (slot >= 0 && slot < itemHandler.getSlots() && !itemHandler.getStackInSlot(slot).isEmpty()) { hasInput = true; break; }
        }
        if (inputs.length == 0 || hasInput) {
            return stored < need ? MachineStatus.NO_POWER
                : MachineStatus.BLOCKED;
        }
        return stored > 0 ? MachineStatus.BLOCKED
            : MachineStatus.OFF;
    }

    @Override
    public void serverTick() {
        if (getLevel() == null || getLevel().isClientSide) return;
        tick(getLevel(), getBlockPos(), getBlockState(), this);
    }

    /**
     * Gets the total number of processed items.
     * Subclasses must override this method to return the real total.
     */
    public long getTotalProcessed() {
        return 0;
    }

    /**
     * Discharges the battery slot (only takes energy from the battery into the machine, does not charge the battery).
     * A production machine can only use battery energy. It cannot charge the battery.
     *
     * <p>Battery operations go through IItemAPI, so addons can register custom battery types.
     */
    protected void handleBatterySlot() {
        int slot = getBatterySlot();
        if (slot >= 0 && !itemHandler.getStackInSlot(slot).isEmpty()) scexFeBridge().discharge(itemHandler, slot);
    }

    /**
     * Gets the item handler.
     *
     * @return the item handler
     */
    public IItemHandler getItemHandler() {
        return itemHandler;
    }

    /**
     * Gets the item handler for the given side (with side restrictions).
     * The capability system uses it to limit extraction.
     * @param side the side
     * @return the IItemHandler with side restrictions
     */
    public IItemHandler getItemHandlerCapability(@Nullable Direction side) {
        if (side == null) {
            if (unsidedItemHandler == null) unsidedItemHandler = new SidedItemHandler(null);
            return unsidedItemHandler;
        }
        return sidedItemHandlers.computeIfAbsent(side, SidedItemHandler::new);
    }

    /**
     * Gets the current work progress.
     * @return the work progress
     */
    public int getProgress() {
        return progress;
    }

    /**
     * Gets the maximum work progress.
     * @return the maximum work progress
     */
    public int getMaxProgress() {
        return maxProgress;
    }

    /**
     * Gets the base maximum progress (upgrades do not change it).
     * @return the base maximum progress
     */
    public int getBaseMaxProgress() {
        return baseMaxProgress;
    }

    /**
     * Checks if the machine is working.
     * @return true if the machine is working
     */
    public boolean isWorking() {
        return isWorking;
    }

    /**
     * Gets the energy that each work operation uses.
     * @return the energy cost
     */
    public long getEnergyPerTick() {
        return energyPerTick;
    }

    /**
     * Gets the work progress as a percentage (for GUI display).
     * @return a value from 0 to 100
     */
    public int getWorkProgress() {
        if (maxProgress <= 0) {
            return 0;
        }
        return (progress * 100) / maxProgress;
    }

    /**
     * Gets the real energy use per tick (with the overclocker upgrade effect), in EU/tick.
     */
    public long getEffectiveEnergyPerTick() {
        // Use the overridable getEnergyPerTick(), not the field, so that machines whose energy use changes with their state (for example the condenser, which charges per heat vent) are included in the overclocker statistics.
        return cycleScaledEnergy(upgradeStats.getEnergyPerTick(getEnergyPerTick()));   // 0.1.11.2: cycle energy factor
    }

    /**
     * Checks if there is sufficient energy to work.
     * @return true if there is sufficient energy
     */
    protected boolean hasEnoughEnergy() {
        if (parallelPaid) return true;   // 0.1.11.286: the batch checks and pays each operation itself
        return apiGetStoredEnergy() >= (runsParallel() ? parallelEnergyPerOperation() : normalTickEnergy());   // 0.1.11.294
    }

    /**
     * Uses energy.
     * @return true if the energy was used
     */
    protected boolean consumeEnergy() {
        if (parallelPaid) return true;   // 0.1.11.286: paid per operation by the batch
        long effectiveEnergy = normalTickEnergy();   // 0.1.11.294: not 1.6^n EU/t past one operation a tick
        long used = getEnergyAPI().useEnergy(effectiveEnergy, false);
        return used >= effectiveEnergy;
    }

    @Override
    public ICableTier getEffectiveCableTier() {
        ICableTier baseTier = (ICableTier) energyStorage.getCableTier();
        return upgradeStats.getEffectiveCableTier(baseTier);
    }

    @Override
    public long getEffectiveMaxReceive() {
        // The transformer upgrade increases the maximum receive rate to the voltage rating of the effective tier
        return Math.max(baseMaxReceive, getEffectiveCableTier().getPowerRating());
    }

    // 0.1.11.272: getDemandedEnergy (the old grid's demand: the free buffer) is gone; the independent network reads the
    // machine's storage itself, and the base class answers 0.

    // ==================== Container interface implementation ====================

    @Override
    public int getContainerSize() {
        return itemHandler.getSlots();
    }

    @Override
    public boolean isEmpty() {
        for (int i = 0; i < itemHandler.getSlots(); i++) {
            if (!itemHandler.getStackInSlot(i).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        return itemHandler.getStackInSlot(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        return itemHandler.extractItem(slot, amount, false);
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        ItemStack stack = itemHandler.getStackInSlot(slot);
        itemHandler.setStackInSlot(slot, ItemStack.EMPTY);
        return stack;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        itemHandler.setStackInSlot(slot, stack);
    }

    @Override
    public void setChanged() {
        sleepStamp++;   // 0.1.10.8: wakes a sleeping machine (see MachineSleep)
        if (changesHeld > 0) changeWaits = true;   // 0.1.11.437: once at the end of the tick
        else super.setChanged();
    }

    @Override
    public boolean stillValid(Player player) {
        if (player == null || this.level == null || this.isRemoved()
                || this.level.getBlockEntity(this.worldPosition) != this) {
            return false;
        }
        return player.distanceToSqr(
            this.worldPosition.getX() + 0.5,
            this.worldPosition.getY() + 0.5,
            this.worldPosition.getZ() + 0.5
        ) <= 64.0;
    }

    @Override
    public void clearContent() {
        for (int i = 0; i < itemHandler.getSlots(); i++) {
            itemHandler.setStackInSlot(i, ItemStack.EMPTY);
        }
    }

    // ==================== WorldlyContainer interface implementation ====================

    @Override
    public int[] getSlotsForFace(Direction side) {
        // Internal hot paths may reuse arrays; public automation must not mutate
        // the machine's cached layout (or a subclass's shared static layout).
        return getSlotsForDirection(side).clone();
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        return canInsertItem(slot, stack, side);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return canExtractItem(slot, side);
    }

    // ==================== SidedItemHandler inner class ====================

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

    @Override
    protected void state(StateIO s) {
        super.state(s);
        s.items("inventory", itemHandler, syncInventoryToClient() ? StateIO.SYNC : 0);
        automation.state(s);
        progress = s.io("progress", progress, StateIO.SYNC, StateIO.PLACE);
        isWorking = s.io("is_working", isWorking, StateIO.SYNC, StateIO.PLACE);
        overclockThrottle = s.opt("scex_oc_throttle", overclockThrottle, 100);   // 0.1.10.6
        cycle.state(s);
        if (s.loading()) afterLoad(s);
    }

    private void afterLoad(StateIO s) {
        overclockThrottle = Math.max(0, Math.min(100, overclockThrottle));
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

    // ==================== IProducerBlock interface implementation ====================

    @Override
    public List<ItemStack> getUpgrades() {
        List<ItemStack> upgrades = new ArrayList<>();
        int start = getUpgradeSlotStart();
        int count = getUpgradeSlotCount();
        for (int i = 0; i < count; i++) {
            ItemStack stack = itemHandler.getStackInSlot(start + i);
            if (!stack.isEmpty()) {
                upgrades.add(stack);
            }
        }
        return upgrades;
    }

    @Override
    public IWorkCompleteCallback getWorkCompleteCallback() {
        return null; // The base class has no callback. Subclasses can override it
    }
}
