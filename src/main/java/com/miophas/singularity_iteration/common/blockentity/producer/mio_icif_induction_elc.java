package com.miophas.singularity_iteration.common.blockentity.producer;

import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotType;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.runtime.heat.HeatStorage;
import com.miophas.singularity_iteration.core.api.heat.IHeatStorage;
import com.miophas.singularity_iteration.core.runtime.processing.RecipeSlots;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import com.miophas.singularity_iteration.common.item.upgrade.mio_icif_upgrade;
import com.miophas.singularity_iteration.common.machine.StandardMachineBlock;
import com.miophas.singularity_iteration.common.processing.ProcessStatus;
import com.miophas.singularity_iteration.common.processing.StoredExperience;
import com.miophas.singularity_iteration.common.recipe.generic.ElectricSmelting;
import com.miophas.singularity_iteration.common.util.RecipeResults;
import com.miophas.singularity_iteration.core.api.util.BoundedUnits;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;

/**
 * 感应炉方块实体类
 * 使用感应生产热量来同时处理两个输入（可以同时冶炼两个物品）
 *
 * 特点：
 * - 持续耗电产生热量（不输出能量，热量仅用于内部加工）
 * - 温度范围 0-100%，影响加工速度
 * - 两个输入槽 + 两个输出槽 + 一个电池槽 + 两个升级槽
 * - 停电就停止加热，温度自然冷却
 * - 两个输入槽共用一个温度值（同时加工）
 *
 * 参数：
 * - 起始1%需要约1000EU，达到100%需要约95EU每刻维持
 * - 最低加热时间16EU/t，每次加工约0.609375s（2.1875ticks）
 * - 最低维持耗电约1EU/t
 * - 最大持续耗电约128EU/t（MV）
 */
@SuppressWarnings("null")
public class mio_icif_induction_elc extends AbstractProcessingMachineBlockEntity {
    // Per-call-site recipe memo: canWork() runs every tick, getRecipeFor is a linear scan.
    // electric_furnace recipes (recipe API, datapacks) first, then vanilla smelting
    private final ElectricSmelting recipeCache1 = new ElectricSmelting();
    private final ElectricSmelting recipeCache2 = new ElectricSmelting();

    private static final SlotLayout LAYOUT = SlotLayout.builder()
        .input(2)
        .battery()
        .output(2)
        .upgrade(2)
        .build();

    // 槽位定义
    public static final int INPUT_SLOT_1 = 0;      // 第一个输入槽
    public static final int INPUT_SLOT_2 = 1;      // 第二个输入槽
    public static final int BATTERY_SLOT = 2;      // 电池槽
    public static final int OUTPUT_SLOT_1 = 3;     // 第一个输出槽
    public static final int OUTPUT_SLOT_2 = 4;     // 第二个输出槽
    public static final int UPGRADE_SLOT_1 = 5;    // 升级槽
    public static final int UPGRADE_SLOT_2 = 6;    // 升级槽
    public static final int TOTAL_SLOTS = 7;       // 总槽位数

    public static final long DEFAULT_CAPACITY = 10000L;
    public static final long DEFAULT_MAX_RECEIVE = 128L;
    public static final long DEFAULT_MAX_EXTRACT = 0L;
    public static final long DEFAULT_ENERGY_PER_TICK = 15L;

    public static final int MAX_HEAT = 10000;
    public static final int PROGRESS_TARGET = 4000;
    public static final int WORK_ENERGY_COST = 15;

    public static final int HEAT_CAPACITY = 10000;
    public static final int HEAT_MAX_RECEIVE = 0;
    public static final int HEAT_MAX_EXTRACT = 0;
    public static final int HEAT_BASE_TEMP = 20;
    public static final int HEAT_MAX_TEMP = 1000;
    public static final float HEAT_LOSS_FACTOR = 0.005f;
    public static final int HEAT_UP_RATE = 1;

    // Heat storage of the machine.
    protected final HeatStorage heatStorage;

    /**
     * 0.1.9.1 heat hold (GUI switch): the furnace keeps heating while it has nothing to smelt and
     * holds full heat, so the next item smelts at full speed at once. 0.1.11.113: holding full temperature costs what the
     * furnace loses, 8 EU/t (2 EU/t with a Thermal Retention Unit; it was a flat 1 EU/t, nothing when insulated).
     */
    private boolean heatHold;

    /**
     * Constructor for BlockEntityType.Builder.
     */
    public mio_icif_induction_elc(BlockPos pos, BlockState state) {
        super(pos, state, mio_icif_block_entities.INDUCTION_ELC_ENTITY_TYPE.get(),
            DEFAULT_CAPACITY,
            DEFAULT_MAX_RECEIVE,
            DEFAULT_MAX_EXTRACT,
            PROGRESS_TARGET,
            LAYOUT,
            DEFAULT_ENERGY_PER_TICK,
            CableTier.MV);

        this.heatStorage = new HeatStorage(
            HEAT_CAPACITY,
            HEAT_MAX_RECEIVE,
            HEAT_MAX_EXTRACT,
            HEAT_BASE_TEMP,
            HEAT_MAX_TEMP,
            HEAT_LOSS_FACTOR
        );
    }

    /**
     * Returns the heat storage.
     */
    public HeatStorage getHeatStorage() {
        return heatStorage;
    }

    /**
     * Returns the heat storage for the capability system. All sides share the same storage.
     */
    @Nullable
    public IHeatStorage getHeatStorageCapability(@Nullable Direction side) {
        return heatStorage;
    }

    /**
     * 判断物品是否可以放入指定槽位
     */
    @Override
    public boolean isItemValidForSlot(int slot, ItemStack stack) {
        return slotLayout.isType(slot, SlotType.INPUT) ? isSmeltable(stack) : acceptsCommonSlot(slot, stack);
    }

    /**
     * 判断物品是否是升级件
     */
    /**
     * 判断物品是否可以冶炼
     */
    private boolean isSmeltable(ItemStack stack) {
        if (level == null || stack.isEmpty()) {
            return false;
        }
        return ElectricSmelting.smeltable(level, stack);   // 0.1.11.300: shared
    }

    /**
     * Finds the smelting recipe for the item in the input slot.
     */
    private Optional<RecipeHolder<SmeltingRecipe>> findRecipe(int inputSlot) {
        if (level == null) {
            return Optional.empty();
        }
        ItemStack input = itemHandler.getStackInSlot(inputSlot);
        if (input.isEmpty()) {
            return Optional.empty();
        }
        // 0.1.11.300: each lane its own memo (with different items in the two lanes they pushed each other out every tick)
        return (inputSlot == INPUT_SLOT_1 ? recipeCache1 : recipeCache2).find(level, input);
    }

    /**
     * 判断当前输入是否有有效的冶炼配方
     * 用于判断当前物品是否更该设置进度
     */
    @Override
    protected boolean hasValidRecipe() {
        return canProcessSlot(INPUT_SLOT_1, OUTPUT_SLOT_1) || canProcessSlot(INPUT_SLOT_2, OUTPUT_SLOT_2);
    }

    /**
     * Checks if the machine can work. At least one input slot must have a valid recipe.
     */
    @Override
    protected boolean canWork() {
        return canProcessSlot(INPUT_SLOT_1, OUTPUT_SLOT_1) || canProcessSlot(INPUT_SLOT_2, OUTPUT_SLOT_2);
    }

    /**
     * 判断指定槽位是否可以加工
     */
    private boolean canProcessSlot(int inputSlot, int outputSlot) {
        // 0.1.11.357: the check alone, without copying the stacks (RecipeSlots.fits; prepare copied five stacks a lane)
        ItemStack result = laneResult(inputSlot);
        return !result.isEmpty() && RecipeSlots.fits(itemHandler, inputSlot, 1, outputSlot == OUTPUT_SLOT_1 ? OUT_1 : OUT_2, List.of(result));
    }

    private static final int[] OUT_1 = {OUTPUT_SLOT_1}, OUT_2 = {OUTPUT_SLOT_2};

    /** 0.1.11.357: what a lane makes from its input now; EMPTY without input, recipe or result. */
    private ItemStack laneResult(int inputSlot) {
        var recipe = findRecipe(inputSlot);
        // 0.1.10.13: a smelting recipe of another mod may give a null result (GitHub issue #18)
        return recipe.isEmpty() ? ItemStack.EMPTY : RecipeResults.of(recipe.get().value(), level.registryAccess());
    }

    private Optional<RecipeSlots.Prepared> prepareLane(int inputSlot, int outputSlot) {
        ItemStack result = laneResult(inputSlot);
        if (result.isEmpty()) return Optional.empty();
        return RecipeSlots.prepare(itemHandler, inputSlot, 1, outputSlot == OUTPUT_SLOT_1 ? OUT_1 : OUT_2, List.of(result));
    }

    /**
     * Overclocker factor: the base machines turn the upgrade's process-time multiplier into whole
     * progress steps ({@link #getProgressPerTick()}); the induction furnace's heat model scales
     * continuously instead - heat builds up and converts into progress this many times faster.
     */
    private double overclockSpeed() {
        return 1.0 / Math.max(1.0e-300, upgradeStats.getProcessTimeMultiplier());   // 0.1.11.294: no clamp at 1,000x (it broke the frozen energy)
    }

    /** Energy cost scaled by the overclockers' energy multiplier (rounded up, at least the base). */
    private long scaledCost(long base) {
        return Math.max(base, (long) Math.ceil(base * upgradeStats.getEnergyUsageMultiplier()));
    }

    // ---- 0.1.11.113 (processing overhaul M6): the melt temperature ----

    /**
     * An induction furnace heats the charge itself (eddy currents in the crucible). Temperature, not a heat counter:
     * the 96 EU/t heater brings the crucible from 20 °C to 1,600 °C in about 20 seconds (heat capacity 24.3 EU/K); the
     * furnace loses heat in proportion to how hot it is (6 EU/t at 1,600 °C; a quarter with a Thermal Retention Unit),
     * so at temperature the thermostat only replaces that loss, and a furnace left alone cools with a time constant of
     * about 5 minutes. 0.1.11.455: it smelts from the first tick on, at {@link #COLD_RATE} of the full speed in a cold crucible and
     * at all of it at 1,600 °C (an item every 10 ticks per lane), and the 15 EU/t for the melt follow the speed, so a smelting
     * costs the same at every temperature. Before, it began at 600 °C, 11 seconds after the start.
     */
    public static final double AMBIENT = 20, MAX_TEMPERATURE = 1600, COLD_RATE = 0.4;
    public static final long HEATER_EU = 96;
    public static final double HEAT_CAPACITY_EU_PER_K = 24.3, LOSS_AT_MAX_EU = 6, RETENTION_LOSS_SHARE = 0.25;
    /** Progress per tick at full temperature: an operation in 10 ticks. */
    public static final double FULL_SPEED_PROGRESS = PROGRESS_TARGET / 10.0;

    private double temperature = AMBIENT;
    /** EU the heater drew in the last tick (for the screen). */
    private long heaterDraw;

    /** Heat loss now (EU/t): proportional to the temperature above ambient; a quarter with thermal retention. */
    public double heatLoss() {
        double k = LOSS_AT_MAX_EU / (MAX_TEMPERATURE - AMBIENT) * (thermalRetention() ? RETENTION_LOSS_SHARE : 1);
        return k * Math.max(0, temperature - AMBIENT);
    }

    public double temperature() { return temperature; }
    public long heaterDraw() { return heaterDraw; }

    /** Share of full smelting speed at the current temperature: {@link #COLD_RATE} cold, 1 at 1,600 °C. */
    public double smeltRate() {
        return COLD_RATE + (1 - COLD_RATE) * Math.clamp((temperature - AMBIENT) / (MAX_TEMPERATURE - AMBIENT), 0.0, 1.0);
    }

    @Override
    protected void onTick() {
        boolean remote = isRemotelyDisabled();   // 0.1.11.113: a remote stop stops the heater too
        boolean working = !remote && canWork();
        boolean heating = !remote && (working || heatHold || level != null && redstoneSignal());
        double loss = heatLoss();
        double before = temperature;
        heaterDraw = 0;
        if (heating) {
            // the thermostat: up to the heater's power, no more than reaches the top temperature
            double needed = (MAX_TEMPERATURE - temperature) * HEAT_CAPACITY_EU_PER_K + loss;
            long want = Math.min(HEATER_EU, (long) Math.ceil(Math.max(0, needed)));
            // 0.1.11.455: the melt comes first. With a supply near the heater's power nothing was left to smelt with until it was hot
            long left = apiGetStoredEnergy() - (working && progress < PROGRESS_TARGET ? meltNeed() : 0);
            long paid = want <= 0 || left <= 0 ? 0 : apiUseEnergy(Math.min(want, left), false);
            heaterDraw = paid;
            temperature += (paid - loss) / HEAT_CAPACITY_EU_PER_K;
        } else {
            temperature -= loss / HEAT_CAPACITY_EU_PER_K;
        }
        temperature = Math.max(AMBIENT, Math.min(MAX_TEMPERATURE, temperature));
        heatStorage.setHeat(Math.round((temperature - AMBIENT) / (MAX_TEMPERATURE - AMBIENT) * HEAT_CAPACITY));   // the old heat gauge, for other readers
        if (Math.abs(temperature - before) > 0.5) setChanged();
    }

    /** EU of this tick's melt at the present temperature. */
    private long meltNeed() {
        // 0.1.11.294: past one smelting a tick (a cold melt) a tick pays one smelting at its frozen energy, not 15 x 1.6^n
        long workCost = pastOneTick() ? parallelEnergyPerOperation() : scaledCost(WORK_ENERGY_COST);
        return Math.max(1L, (long) Math.ceil(workCost * smeltRate()));
    }

    /** 0.1.11.446: rounded up. A third of a point was lost each tick, so the full-speed smelting took 13 ticks and the energy of 13, not 12. */
    private static long progressGain(double exact) { return (long) Math.ceil(exact - 1e-6); }

    /** The time follows the temperature; the figures are those at full temperature, where it is shortest. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.redstone("heats");
        double ticks = Math.ceil(PROGRESS_TARGET / (double) progressGain(FULL_SPEED_PROGRESS));
        out.main("spec.mio_icif.use", WORK_ENERGY_COST, SpecSheet.Unit.EU_PER_TICK);
        out.main("spec.mio_icif.time", ticks, SpecSheet.Unit.TICKS, SpecSheet.Sense.FROM);
        out.main("spec.mio_icif.heater", HEATER_EU, SpecSheet.Unit.EU_PER_TICK, SpecSheet.Sense.UP_TO);
        out.detail("spec.mio_icif.per_operation", WORK_ENERGY_COST * ticks, SpecSheet.Unit.EU, SpecSheet.Sense.FROM);
        out.detail("spec.mio_icif.full_temperature", MAX_TEMPERATURE, SpecSheet.Unit.CELSIUS);
    }

    @Override
    protected void settings(SettingSheet out) {
        super.settings(out);
        out.flag("setting.mio_icif.heat_hold", heatHold, false, this::setHeatHold);
    }

    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        boolean first = !itemHandler.getStackInSlot(INPUT_SLOT_1).isEmpty(), second = !itemHandler.getStackInSlot(INPUT_SLOT_2).isEmpty();
        if (!first && !second) { out.add(MachineProblem.of(MachineProblem.Cause.NO_INPUT).at(INPUT_SLOT_1)); return; }
        boolean one = first && findRecipe(INPUT_SLOT_1).isPresent(), two = second && findRecipe(INPUT_SLOT_2).isPresent();
        if (!one && !two) out.add(Explain.item(MachineProblem.Cause.NO_RECIPE, itemHandler, first ? INPUT_SLOT_1 : INPUT_SLOT_2));
        else if (!canWork()) out.add(Explain.outputFull(itemHandler, one && two ? getOutputSlots() : one ? OUT_1 : OUT_2));
    }

    /** 0.1.11.113: why the furnace runs, heats or stands (a {@link com.miophas.singularity_iteration.common.processing.ProcessStatus} code). */
    public int processStatus() {
        if (level == null) return ProcessStatus.NO_INPUT;
        if (!canWorkRedstone()) return ProcessStatus.stopped(this);
        if (itemHandler.getStackInSlot(INPUT_SLOT_1).isEmpty() && itemHandler.getStackInSlot(INPUT_SLOT_2).isEmpty())
            return ProcessStatus.NO_INPUT;
        if (findRecipe(INPUT_SLOT_1).isEmpty() && findRecipe(INPUT_SLOT_2).isEmpty())
            return ProcessStatus.NO_RECIPE;
        if (!canWork()) return ProcessStatus.OUTPUT_FULL;
        if (isWorking()) return ProcessStatus.RUNNING;
        // 0.1.11.174: idle with everything ready means it starts on the next tick; "not enough power" only when it is short
        return hasEnoughEnergy() ? ProcessStatus.RUNNING : ProcessStatus.NO_POWER;
    }

    /** True with a Thermal Retention Unit in an upgrade slot (0.1.9.1). */
    public boolean thermalRetention() {
        for (int slot = UPGRADE_SLOT_1; slot <= UPGRADE_SLOT_2; slot++) {
            ItemStack stack = itemHandler.getStackInSlot(slot);
            if (stack.getItem() instanceof mio_icif_upgrade u
                    && u.getLocalUpgradeType() == mio_icif_upgrade.UpgradeType.THERMAL_RETENTION) return true;
        }
        return false;
    }

    public boolean heatHold() { return heatHold; }

    public void toggleHeatHold() { setHeatHold(!heatHold); }

    public void setHeatHold(boolean hold) {
        if (heatHold == hold) return;
        heatHold = hold;
        setChanged();
    }

    /** Ticks until full temperature at the heater's power (0 when there). */
    public int ticksToFullHeat() {
        if (temperature >= MAX_TEMPERATURE - 0.5) return 0;
        double net = Math.max(1, HEATER_EU - heatLoss());
        return (int) Math.ceil((MAX_TEMPERATURE - temperature) * HEAT_CAPACITY_EU_PER_K / net);
    }

    /**
     * 执行生产工作 - 两个槽位共用进度值（同时加工）
     */
    @Override
    protected void doWork() {
        if (!canWork()) { stopWork(); return; }   // 0.1.11.357: the check, not the plan (it copied every stack on every tick)
        if (progress < PROGRESS_TARGET) {
            // 0.1.11.455: the melt energy follows the speed, and a short supply gives a slower melt
            long need = meltNeed(), paid = apiUseEnergy(Math.min(need, apiGetStoredEnergy()), false);
            if (paid <= 0) { stopWork(); return; }
            double share = (double) paid / need;
            noteWork(share);
            long gain = progressGain(FULL_SPEED_PROGRESS * smeltRate() * overclockSpeed() * share);   // 0.1.11.113: by temperature
            progress = (int) Math.min(PROGRESS_TARGET, (long) progress + gain);
        }
        isWorking = true;
        if (progress >= PROGRESS_TARGET) finishSmeltingBoth();
    }

    /**
     * 完成冶炼 - 同一时间处理两个槽位
     */
    private void finishSmeltingBoth() {
        // 0.1.11.357: each lane planned once (both lanes were planned three times over)
        var lanes = new ArrayList<RecipeSlots.Prepared>(2);
        float xp = 0;
        for (int lane = 0; lane < 2; lane++) {
            int in = lane == 0 ? INPUT_SLOT_1 : INPUT_SLOT_2;
            var prepared = prepareLane(in, lane == 0 ? OUTPUT_SLOT_1 : OUTPUT_SLOT_2);
            if (prepared.isEmpty()) continue;
            lanes.add(prepared.get());
            xp += findRecipe(in).map(r -> r.value().getExperience()).orElse(0F);
        }
        var operation = RecipeSlots.combine(lanes);
        if (operation.isEmpty()) { stopWork(); return; }
        int completed = progress;
        progress = 0; isWorking = false;
        if (!operation.get().commit()) progress = completed;
        else {
            storedXp.add(xp);
            super.finishWork();   // 0.1.11.113: counted for the work cycle upgrades, with the completion cue
        }
        setChanged();
    }

    /** Banked smelting XP, collected straight into the player's experience bar. */
    private final StoredExperience storedXp = new StoredExperience();

    public float getStoredExperience() { return storedXp.get(); }

    public int collectExperience(ServerPlayer player) {
        int given = storedXp.collect(player);
        if (given > 0) setChanged();
        return given;
    }

    /**
     * 完成单个槽位的冶炼
     */

    /**
     * Runs the machine logic on each tick.
     */
    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_induction_elc blockEntity) {
        if (level.isClientSide()) {
            return;
        }

        AbstractProcessingMachineBlockEntity.tick(level, pos, state, blockEntity);

        blockEntity.syncLit(level, pos, state, StandardMachineBlock.LIT);   // 0.1.10.38: off after LIT_OFF_DELAY idle ticks
    }

    @Override
    protected boolean canWorkRedstone() {
        if (level == null) {
            return true;
        }
        if (isRemotelyDisabled()) return false;   // 0.1.11.113: the remote stop was ignored here
        boolean powered = redstoneSignal();
        if (upgradeStats.isRedstoneInverted()) {
            return powered;
        }
        return !powered;
    }

    @Override
    protected void stopWork() {
        isWorking = false;
    }

    /** 0.1.11.286: past one smelting a tick (hot and overclocked) it smelts several in the same tick, both lanes each. */
    @Override
    protected boolean parallelCapable() {
        return true;
    }

    /**
     * 0.1.11.357: the tick's smeltings in one step, as the electric furnace (one lookup per lane, take N, put N, one payment).
     * The default ran the full check and one smelting per operation, up to 64 times a tick: 67 us a tick for a furnace with
     * 32 overclockers. As before, an operation smelts in every lane that can, so a lane goes on alone when the other runs out
     * or its output is full, and an operation costs the same with one lane or two.
     */
    @Override
    protected int runParallelOperations(int operations, long energyPerOperation) {
        int max = affordableOperations(operations, energyPerOperation);
        if (max <= 0 || level == null) return 0;
        var r1 = findRecipe(INPUT_SLOT_1);
        var r2 = findRecipe(INPUT_SLOT_2);
        ItemStack res1 = laneResult(INPUT_SLOT_1), res2 = laneResult(INPUT_SLOT_2);
        int n1 = res1.isEmpty() ? 0 : RecipeSlots.batchFits(itemHandler, INPUT_SLOT_1, 1, OUT_1, List.of(res1), max);
        int n2 = res2.isEmpty() ? 0 : RecipeSlots.batchFits(itemHandler, INPUT_SLOT_2, 1, OUT_2, List.of(res2), max);
        int done = Math.max(n1, n2);
        if (done <= 0) return 0;
        if (n1 > 0) RecipeSlots.runBatch(itemHandler, INPUT_SLOT_1, 1, OUT_1, List.of(res1), n1);
        if (n2 > 0) RecipeSlots.runBatch(itemHandler, INPUT_SLOT_2, 1, OUT_2, List.of(res2), n2);
        payParallelOperations(done, energyPerOperation);
        countFinishedOperations(done);
        float xp = (n1 > 0 ? r1.get().value().getExperience() * n1 : 0) + (n2 > 0 ? r2.get().value().getExperience() * n2 : 0);
        if (xp > 0) storedXp.add(xp);
        return done;
    }

    @Override
    protected double overclockOperationsPerTick() {
        return FULL_SPEED_PROGRESS * overclockSpeed() / PROGRESS_TARGET;
    }

    /** The melt temperature scales the smeltings, not the energy of one. */
    @Override
    protected double speedShare() {
        return smeltRate();
    }

    /** 0.1.11.286: the melt's work energy of a tick for one smelting (the heater pays for itself; 0.1.11.287: as at one a tick). */
    @Override
    protected long parallelEnergyPerOperation() {
        return parallelEnergyFor(scaledCost(WORK_ENERGY_COST), WORK_ENERGY_COST);   // 0.1.11.294: unclocked cost for huge overclocks
    }

    @Override
    protected void finishWork() {
    }

    @Override
    protected void updateProgress() {
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        heatHold = s.io("heat_hold", heatHold);
        if (s.loading()) {
            CompoundTag tag = s.tag();
            if (tag.contains("heat", Tag.TAG_ANY_NUMERIC)) heatStorage.setHeat(tag.getLong("heat"));
            else if (tag.contains("heat_percent", Tag.TAG_ANY_NUMERIC))
                heatStorage.setHeat(BoundedUnits.multiplyDivide(Math.max(0, Math.min(100, tag.getLong("heat_percent"))), HEAT_CAPACITY, 100));
            // 0.1.11.113: the temperature; an old save carries its heat over as the same share of the range
            if (tag.contains("induction_temperature")) temperature = Math.max(AMBIENT, Math.min(MAX_TEMPERATURE, tag.getDouble("induction_temperature")));
            else temperature = AMBIENT + (MAX_TEMPERATURE - AMBIENT) * Math.max(0, Math.min(1, heatStorage.getHeatStored() / (double) HEAT_CAPACITY));
            if (!tag.contains("progress") && tag.contains("progress1")) progress = tag.getInt("progress1");
            progress = Math.max(0, Math.min(PROGRESS_TARGET, progress));
            storedXp.load(tag);
        }
        if (s.saving()) {
            CompoundTag tag = s.tag();
            tag.putLong("heat", heatStorage.getHeatStored());
            tag.putDouble("induction_temperature", temperature);   // 0.1.11.113
            tag.putInt("progress", progress);
            storedXp.save(tag);
        }
    }

    // ==================== Getters ====================

    public int getProgress1() {
        return progress;
    }

    public int getProgress2() {
        return progress;
    }

    public int getMaxProgress1() {
        return PROGRESS_TARGET;
    }

    public int getMaxProgress2() {
        return PROGRESS_TARGET;
    }

    public int getProgress() {
        return progress;
    }

    public int getMaxProgress() {
        return PROGRESS_TARGET;
    }

    /** Energy per tick now: the melt (15 EU/t at the overclock's multiplier while working) plus the heater. */
    public long getCurrentEnergyCost() {
        return (isWorking ? (pastOneTick() ? parallelEnergyPerOperation() : scaledCost(WORK_ENERGY_COST)) : 0) + heaterDraw;   // 0.1.11.294
    }

    /** 0.1.11.448: what the machine does now, for its sound. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        out.heat((temperature() - AMBIENT) / (MAX_TEMPERATURE - AMBIENT)).load(0.3 + 0.7 * heaterDraw() / HEATER_EU);
        if (!isWorking()) return;   // 0.1.11.456
        int lane = canProcessSlot(INPUT_SLOT_1, OUTPUT_SLOT_1) ? INPUT_SLOT_1 : INPUT_SLOT_2;
        ItemStack input = itemHandler.getStackInSlot(lane);
        out.work(input, laneResult(lane), (double) progress / PROGRESS_TARGET, PROGRESS_TARGET / Math.max(1, FULL_SPEED_PROGRESS * smeltRate() * overclockSpeed()), input.getCount() < 2);
    }
}