package com.miophas.singularity_iteration.common.blockentity.producer;

import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractStandardMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 电方块实体
 * 使用电力进行冶炼，不需要燃
 */
@SuppressWarnings("null")
public class mio_icif_furnace_elc extends AbstractStandardMachineBlockEntity {
    // Per-call-site recipe memo: canWork() runs every tick, getRecipeFor is a linear scan.
    // electric_furnace recipes (recipe API, datapacks) first, then vanilla smelting
    private final com.miophas.singularity_iteration.common.recipe.generic.ElectricSmelting recipeCache2 = new com.miophas.singularity_iteration.common.recipe.generic.ElectricSmelting();

    private static final SlotLayout LAYOUT = SlotLayout.builder()
        .input(1)
        .battery()
        .output(1)
        .upgrade(4)
        .build();

    // 槽位数量：输入槽 + 电池
    public static final int SLOT_COUNT = 7;
    // 输入槽索
public static final int INPUT_SLOT = 0;
    // 电池槽索
public static final int BATTERY_SLOT = 1;
    // 输出槽索
public static final int OUTPUT_SLOT = 2;
    // 插件槽起始索
public static final int UPGRADE_SLOT_START = 3;

    // 默认配置（对
public static final long DEFAULT_CAPACITY = 300L;    // 3 EU/t × 100 ticks = 300 EU（对齐IC2原版
public static final long DEFAULT_MAX_RECEIVE = 32L;  // LV级最大输
public static final long DEFAULT_MAX_EXTRACT = 0L;   // 电炉不输出能
public static final int DEFAULT_COOK_TIME = 100;     // 5秒（100 ticks，对齐IC2原版电炉
public static final long DEFAULT_ENERGY_PER_TICK = 3L; // 每tick消


    // 当前配方
    private Optional<RecipeHolder<SmeltingRecipe>> currentRecipe = Optional.empty();
    /** Input-keyed snapshot: canWork(), doWork() and progress checks may all
     * ask for the same recipe during one machine tick. */
    private ItemStack recipeInputSnapshot = ItemStack.EMPTY;
    private RecipeManager recipeManagerSnapshot;

    // 记录已使用的配方及其次数（用于经验计算）
    private final Object2IntOpenHashMap<Identifier> recipesUsed = new Object2IntOpenHashMap<>();
    /** Banked smelting XP, collected straight into the player's experience bar. */
    private final com.miophas.singularity_iteration.common.processing.StoredExperience storedXp = new com.miophas.singularity_iteration.common.processing.StoredExperience();
    /** Saves from before 0.1.7.21 kept XP only as recipe counts: convert them once on first collection. */
    private boolean legacyXp;

    /**
     * 用于 BlockEntityType.Builder 的构造函
 * 自动获取已注册的方块实体类型
     */
    public mio_icif_furnace_elc(BlockPos pos, BlockState state) {
        this(pos, state, mio_icif_block_entities.FURNACE_ELC_ENTITY_TYPE.get());
    }

    public mio_icif_furnace_elc(BlockPos pos, BlockState state, BlockEntityType<?> type) {
        super(pos, state, type,
            DEFAULT_CAPACITY,
            DEFAULT_MAX_RECEIVE,
            DEFAULT_MAX_EXTRACT,
            DEFAULT_COOK_TIME,
            LAYOUT,
            DEFAULT_ENERGY_PER_TICK,
            CableTier.LV);
    }

    public mio_icif_furnace_elc(BlockPos pos, BlockState state, BlockEntityType<?> type,
                                 long capacity, long maxReceive, long maxExtract,
                                 int cookTime, long energyPerTick) {
        super(pos, state, type, capacity, maxReceive, maxExtract, cookTime, LAYOUT, energyPerTick, CableTier.LV);
    }



    @Override
    public boolean isItemValidForSlot(int slot, ItemStack stack) {
        if (slot == INPUT_SLOT) {
            // 输入槽：检查是否是有效的冶炼原
        return isSmeltable(stack);
        } else if (slot == BATTERY_SLOT) {
            // 电池槽：接受能量存储物品（电池）
            return isBattery(stack);
        } else if (slot == OUTPUT_SLOT) {
            // 输出槽：不允许手动放入物
        return false;
        } else if (slot >= UPGRADE_SLOT_START && slot < UPGRADE_SLOT_START + 4) {
            return getItemAPI().isUpgrade(stack);
        }
        return false;
    }

    // 0.1.10.38: constant slot lists (they were new arrays on every call, several per tick); never modify them.
    private static final int[] SIDE_SLOTS = {INPUT_SLOT, BATTERY_SLOT, OUTPUT_SLOT}, INPUT_SLOTS = {INPUT_SLOT}, OUTPUT_SLOTS = {OUTPUT_SLOT};

    /**
     * 获取指定方向可访问的槽位
 * 电槽位结构：0=输入, 1=电池, 2=输出, 3-6=插件
     * @param side 方向
     * @return 可访问的槽位数组
     */
    @Override
    protected int[] getSlotsForDirection(Direction side) {
        // 所有面都可以访问所有槽位（升级槽除外，与IC2原版一致）
        return SIDE_SLOTS;
    }

    @Override
    protected int[] getInputSlots() {
        return INPUT_SLOTS;
    }

    @Override
    protected int[] getOutputSlots() {
        return OUTPUT_SLOTS;
    }

    @Override
    protected int getBatterySlot() {
        return BATTERY_SLOT;
    }

    /**
     * 检查指定槽位是否可以从指定方向提取物品
     * @param slot 槽位
     * @param side 方向
     * @return 是否可以提取
     */
    @Override
    protected boolean canExtractItem(int slot, @Nullable Direction side) {
        // 输出槽可以从任何方向提取
        return slot == OUTPUT_SLOT;
    }

    /**
     * 检查物品是否可以冶
 * @param stack 物品
 * @return 是否可以冶炼
     */
    private boolean isSmeltable(ItemStack stack) {
        if (level == null || stack.isEmpty()) {
            return false;
        }
        return com.miophas.singularity_iteration.common.recipe.generic.ElectricSmelting.smeltable(level, stack);   // 0.1.11.300: shared
    }

    /**
     * 查找当前输入物品的冶炼配
 *
     * @return 配方（如果存在）
     */
    /** 0.1.11.2: the id of the smelting recipe of the current input (for work cycle upgrades). */
    @Override
    protected @Nullable Identifier currentRecipeId() {
        return findRecipe().map(holder -> holder.id().identifier()).orElse(null);
    }

    private Optional<RecipeHolder<SmeltingRecipe>> findRecipe() {
        if (level == null) {
            currentRecipe = Optional.empty();
            recipeInputSnapshot = ItemStack.EMPTY;
            recipeManagerSnapshot = null;
            return Optional.empty();
        }
        ItemStack input = itemHandler.getStackInSlot(INPUT_SLOT);
        if (input.isEmpty()) {
            currentRecipe = Optional.empty();
            recipeInputSnapshot = ItemStack.EMPTY;
            recipeManagerSnapshot = level.getServer().getRecipeManager();
            return Optional.empty();
        }

        RecipeManager manager = level.getServer().getRecipeManager();
        if (recipeManagerSnapshot == manager
                && !recipeInputSnapshot.isEmpty()
                && ItemStack.isSameItemSameComponents(recipeInputSnapshot, input)) {
            return currentRecipe;
        }

        currentRecipe = recipeCache2.find(level, input);
        recipeInputSnapshot = input.copy();
        recipeManagerSnapshot = manager;
        return currentRecipe;
    }

    /**
     * 检查当前输入物品是否有有效的冶炼配
     * 用于判断当输入物品变更时是否应该重置进度
     */
    @Override
    protected boolean hasValidRecipe() {
        return findRecipe().isPresent();
    }

    @Override
    protected boolean canWork() {
        // 检查是否有输入物品
        ItemStack input = itemHandler.getStackInSlot(INPUT_SLOT);
        if (input.isEmpty()) {
            return false;
        }

        // 检查是否有足够能量
        if (!hasEnoughEnergy()) {
            return false;
        }

        // 查找配方
        Optional<RecipeHolder<SmeltingRecipe>> recipe = findRecipe();
        if (recipe.isEmpty()) {
            return false;
        }

        // 检查输出槽是否可以容纳结果
        // 0.1.10.13: a smelting recipe of another mod may give a null result (GitHub issue #18)
        ItemStack result = com.miophas.singularity_iteration.common.util.RecipeResults.of(recipe.get().value(), level.registryAccess());
        if (result.isEmpty()) {
            return false;
        }
        ItemStack currentOutput = itemHandler.getStackInSlot(OUTPUT_SLOT);

        if (currentOutput.isEmpty()) {
            return true;
        }

        if (!ItemStack.isSameItem(currentOutput, result)) {
            return false;
        }

        int newCount = currentOutput.getCount() + result.getCount();
        return newCount <= currentOutput.getMaxStackSize();
    }

    /** 0.1.11.286: a parallel tick in one step: one recipe lookup, the inputs taken and the outputs put once. */
    @Override
    protected int runParallelOperations(int operations, long energyPerOperation) {
        var recipe = findRecipe();
        if (recipe.isEmpty() || level == null) return 0;
        ItemStack result = com.miophas.singularity_iteration.common.util.RecipeResults.of(recipe.get().value(), level.registryAccess());
        if (result.isEmpty()) return 0;
        currentRecipe = recipe;
        advancedThisTick = true;   // a hot, paid tick: the chamber keeps its heat
        int n = settleBatch(operations, energyPerOperation, INPUT_SLOT, 1, new int[]{OUTPUT_SLOT}, java.util.List.of(result));
        if (n > 0) {
            recipesUsed.addTo(recipe.get().id().identifier(), n);
            storedXp.add(recipe.get().value().experience() * n);
        }
        return n;
    }

    @Override
    protected void doWork() {
        // 消耗能
    if (!consumeEnergy()) {
            stopWork();
            return;
        }

        isWorking = true;

        // 获取当前配方
        Optional<RecipeHolder<SmeltingRecipe>> recipe = findRecipe();
        if (recipe.isEmpty()) {
            stopWork();
            return;
        }

        currentRecipe = recipe;

        // 检查是否完
    if (progress >= maxProgress) {
            finishSmelting(recipe.get());
        }
    }

    /**
     * 完成冶炼
     * @param recipe 冶炼配方
     */
    private void finishSmelting(RecipeHolder<SmeltingRecipe> recipe) {
        ItemStack result = com.miophas.singularity_iteration.common.util.RecipeResults.of(recipe.value(), level.registryAccess());
        if (result.isEmpty()) {   // 0.1.10.13: no usable result, nothing is consumed
            stopWork();
            return;
        }
        ItemStack currentOutput = itemHandler.getStackInSlot(OUTPUT_SLOT);

        // 添加结果到输出槽
        if (currentOutput.isEmpty()) {
            itemHandler.setStackInSlot(OUTPUT_SLOT, result.copy());
        } else {
            currentOutput.grow(result.getCount());
        }

        // 消耗输入物
    ItemStack input = itemHandler.getStackInSlot(INPUT_SLOT);
        input.shrink(1);

        // 记录配方使用（用于经验计算）
        Identifier recipeId = recipe.id().identifier();
        recipesUsed.addTo(recipeId, 1);
        storedXp.add(recipe.value().experience());

        // 重置进度
        finishWork();

        // 检查是否还可以继续工作
        if (canWork()) {
            isWorking = true;
        }
    }

    /**
     * 获取当前配方的结果物品（用于客户端显示）
     * @return 结果物品
     */
    public ItemStack getResultItem() {
        if (level == null) {
            return ItemStack.EMPTY;
        }
        Optional<RecipeHolder<SmeltingRecipe>> recipe = findRecipe();
        return recipe.map(r -> com.miophas.singularity_iteration.common.util.RecipeResults.of(r.value(), level.registryAccess())).orElse(ItemStack.EMPTY);
    }

    /**
      * 获取输入槽物品
 * @return 输入槽物品
 */
    public ItemStack getInputItem() {
        return itemHandler.getStackInSlot(INPUT_SLOT);
    }

    /**
      * 获取输出槽物品
 * @return 输出槽物品
 */
    public ItemStack getOutputItem() {
        return itemHandler.getStackInSlot(OUTPUT_SLOT);
    }

    /**
     * 
tick 更新逻辑
     */
    // ---- 0.1.11.113 (processing overhaul M6): the chamber temperature ----

    /**
     * A resistance furnace heats its chamber: the 3 EU/t heater raises it 10 °C a tick up to 1,100 °C, and a chamber
     * left alone cools towards 20 °C (Newton's law, time constant 30 s). Food cooks from 250 °C; ores, metals and the rest
     * need 1,000 °C. Below that the furnace heats (paying the 3 EU/t) and does not advance; once hot it runs 100 ticks at
     * 3 EU/t as before.
     */
    public static final double AMBIENT = 20, MAX_TEMPERATURE = 1100, HEAT_PER_TICK = 10, COOL_TAU_TICKS = 600;
    public static final double FOOD_TEMPERATURE = 250, SMELT_TEMPERATURE = 1000;

    private double temperature = AMBIENT;
    private long temperatureTime = Long.MIN_VALUE;
    private boolean advancedThisTick;

    /** Brings the temperature to game time {@code now}: an idle chamber (asleep too) cools by Newton's law. */
    private void coolTo(long now) {
        if (temperatureTime != Long.MIN_VALUE && now > temperatureTime)
            temperature = AMBIENT + (temperature - AMBIENT) * Math.exp(-(now - temperatureTime) / COOL_TAU_TICKS);
        temperatureTime = now;
    }

    /** The chamber temperature now (°C). */
    public double temperature() {
        if (level != null) coolTo(level.getGameTime());
        return temperature;
    }

    /** The temperature the current item needs: food 250 °C, everything else 1,000 °C. */
    public double requiredTemperature() {
        if (level == null) return SMELT_TEMPERATURE;
        var recipe = findRecipe();
        if (recipe.isEmpty()) return SMELT_TEMPERATURE;
        ItemStack result = com.miophas.singularity_iteration.common.util.RecipeResults.of(recipe.get().value(), level.registryAccess());
        return result.has(net.minecraft.core.component.DataComponents.FOOD) ? FOOD_TEMPERATURE : SMELT_TEMPERATURE;
    }

    /** 0.1.11.286: several operations a tick only in a hot enough chamber; a cold one heats first as before. */
    @Override
    protected boolean parallelCapable() {
        return temperature() >= requiredTemperature();
    }

    /** 0.1.11.294: a cold chamber does not run parallel yet, but the buffer is sized as if it did (not 1.6^n EU/t). */
    @Override
    protected boolean parallelByOverclock() {
        return true;
    }

    /** 0.1.11.286: a parallel operation is a paid, hot tick: the chamber keeps its heat as in a normal working tick. */
    @Override
    protected boolean beforeParallelOperation() {
        advancedThisTick = true;
        return true;
    }

    /** Advances only in a hot enough chamber. */
    @Override
    protected boolean advanceThisTick() {
        advancedThisTick = temperature() >= requiredTemperature();
        return advancedThisTick;
    }

    /** After the tick's work: a working furnace heats (paying its 3 EU/t itself while it waits for the temperature). */
    private void heat() {
        double before = temperature();
        if (isWorking() && canWorkRedstone()) {
            boolean paid = advancedThisTick || apiUseEnergy(DEFAULT_ENERGY_PER_TICK, true) >= DEFAULT_ENERGY_PER_TICK
                && apiUseEnergy(DEFAULT_ENERGY_PER_TICK, false) >= DEFAULT_ENERGY_PER_TICK;
            if (paid) temperature = Math.min(MAX_TEMPERATURE, temperature + HEAT_PER_TICK);
        }
        advancedThisTick = false;
        if (Math.abs(temperature - before) > 0.5) setChanged();
    }

    /** Why the furnace runs, heats or stands (a {@link com.miophas.singularity_iteration.common.processing.ProcessStatus} code). */
    public int processStatus() {
        if (level == null) return com.miophas.singularity_iteration.common.processing.ProcessStatus.NO_INPUT;
        if (!canWorkRedstone()) return com.miophas.singularity_iteration.common.processing.ProcessStatus.REDSTONE_OFF;
        ItemStack input = itemHandler.getStackInSlot(INPUT_SLOT);
        if (input.isEmpty()) return com.miophas.singularity_iteration.common.processing.ProcessStatus.NO_INPUT;
        var recipe = findRecipe();
        if (recipe.isEmpty()) return com.miophas.singularity_iteration.common.processing.ProcessStatus.NO_RECIPE;
        ItemStack result = com.miophas.singularity_iteration.common.util.RecipeResults.of(recipe.get().value(), level.registryAccess());
        ItemStack out = itemHandler.getStackInSlot(OUTPUT_SLOT);
        if (!out.isEmpty() && (!ItemStack.isSameItemSameComponents(out, result) || out.getCount() + result.getCount() > out.getMaxStackSize()))
            return com.miophas.singularity_iteration.common.processing.ProcessStatus.OUTPUT_FULL;
        if (isWorking()) return temperature() < requiredTemperature()
            ? com.miophas.singularity_iteration.common.processing.ProcessStatus.HEATING : com.miophas.singularity_iteration.common.processing.ProcessStatus.RUNNING;
        // 0.1.11.174: idle with everything ready means it starts on the next tick; "not enough power" only when it is short
        return hasEnoughEnergy() ? com.miophas.singularity_iteration.common.processing.ProcessStatus.RUNNING : com.miophas.singularity_iteration.common.processing.ProcessStatus.NO_POWER;
    }

    /** 0.1.10.8: canWork depends only on the inventory, the saved state and the stored energy. */
    @Override
    protected boolean idleSleepAllowed() {
        return true;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_furnace_elc blockEntity) {
        if (level.isClientSide()) {
            return;
        }

        // 先调用父类的 tick 逻辑（消耗能量进行工作，包含电池槽放电）
        AbstractProcessingMachineBlockEntity.tick(level, pos, state, blockEntity);
        blockEntity.heat();   // 0.1.11.113: the chamber temperature

        // 更新方块状态（运行/停止
    blockEntity.syncLit(level, pos, state, com.miophas.singularity_iteration.common.block.producer.mio_icif_block_furnace_elc.LIT);   // 0.1.10.38: off after LIT_OFF_DELAY idle ticks
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        // 保存已使用的配方记录
        CompoundTag recipesTag = new CompoundTag();
        recipesUsed.forEach((recipeId, count) -> recipesTag.putInt(recipeId.toString(), count));
        tag.put("RecipesUsed", recipesTag);
        storedXp.save(tag);
        tag.putDouble("furnace_temperature", temperature());   // 0.1.11.113
        tag.putLong("furnace_temperature_time", temperatureTime);
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        // 0.1.11.113: the chamber temperature (an old save starts cold)
        temperature = tag.contains("furnace_temperature") ? Math.max(AMBIENT, Math.min(MAX_TEMPERATURE, tag.getDoubleOr("furnace_temperature", 0.0D))) : AMBIENT;
        temperatureTime = tag.contains("furnace_temperature_time") ? tag.getLongOr("furnace_temperature_time", 0L) : Long.MIN_VALUE;
        currentRecipe = Optional.empty();
        recipeInputSnapshot = ItemStack.EMPTY;
        recipeManagerSnapshot = null;
        // 加载已使用的配方记录
        recipesUsed.clear();
        if (com.miophas.singularity_iteration.common.util.SavedTagAccess.contains(tag, "RecipesUsed", CompoundTag.TAG_COMPOUND)) {
            CompoundTag recipesTag = tag.getCompoundOrEmpty("RecipesUsed");
            for (String key : recipesTag.keySet()) {
                recipesUsed.put(Identifier.parse(key), recipesTag.getIntOr(key, 0));
            }
        }
        legacyXp = !storedXp.load(tag) && !recipesUsed.isEmpty();
    }

    // ==================== 经验给予功能 ====================

    /**
     * 给予玩家使用配方获得的经
     * 在玩家取出物品时调用
     * @param player 玩家
     */
    public void awardUsedRecipesAndPopExperience(ServerPlayer player) {
        collectExperience(player);
    }

    /**
     * Unlocks the smelted recipes for the player and adds the banked XP directly to their
     * experience bar (no orbs). Called from the GUI button, when taking the output and on close.
     */
    public int collectExperience(ServerPlayer player) {
        List<RecipeHolder<?>> list = new ArrayList<>();
        for (Object2IntMap.Entry<Identifier> entry : recipesUsed.object2IntEntrySet()) {
            player.level().getServer().getRecipeManager().byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, entry.getKey())).ifPresent(holder -> {
                // electric_furnace recipes have no recipe book: their XP is already banked
                if (!(holder.value() instanceof SmeltingRecipe smelting)) return;
                list.add(holder);
                if (legacyXp) storedXp.add(entry.getIntValue() * smelting.experience());
            });
        }
        legacyXp = false;
        if (!list.isEmpty()) {
            player.awardRecipes(list);
            List<ItemStack> items = new ArrayList<>();
            for (int i = 0; i < itemHandler.getSlots(); i++) items.add(itemHandler.getStackInSlot(i));
            for (RecipeHolder<?> holder : list) player.triggerRecipeCrafted(holder, items);
        }
        recipesUsed.clear();
        int given = storedXp.collect(player);
        setChanged();
        return given;
    }

    /** Banked XP (points, fractional). */
    public float getStoredExperience() {
        return storedXp.get();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.siteration.furnace_elc");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInventory, Player player) {
        return new com.miophas.singularity_iteration.common.menu.producer.FurnaceElcMenu(id, playerInventory, this);
    }
}
