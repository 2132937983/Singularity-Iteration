package com.miophas.singularity_iteration.common.blockentity.producer;

import com.miophas.singularity_iteration.common.blockentity.MachineConversion;
import com.miophas.singularity_iteration.common.item.normal.mio_icif_normal;
import com.miophas.singularity_iteration.common.recipe.generic.RecyclerRecipe;
import com.miophas.singularity_iteration.common.recipe.generic.RecyclerRecipes;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.core.runtime.processing.RecipeSlots;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

@SuppressWarnings("null")
public class mio_icif_recycler_elc extends AbstractProcessingMachineBlockEntity {

    private static final SlotLayout LAYOUT = SlotLayout.builder()
        .input(1)
        .battery()
        .output(1)
        .upgrade(4)
        .build();

    public static final int SLOT_COUNT = 7;
    public static final int INPUT_SLOT = 0;
    public static final int BATTERY_SLOT = 1;
    public static final int OUTPUT_SLOT = 2;
    public static final int UPGRADE_SLOT_1 = 3;
    public static final int UPGRADE_SLOT_2 = 4;
    public static final int UPGRADE_SLOT_3 = 5;
    public static final int UPGRADE_SLOT_4 = 6;

// 默认配置（对应 IC2 原版）
    public static final long DEFAULT_CAPACITY = 45L;     // 1 EU/t × 45 ticks = 45 EU
    public static final long DEFAULT_MAX_RECEIVE = 32L;  // LV级最大输入
    public static final long DEFAULT_MAX_EXTRACT = 0L;
    public static final int DEFAULT_WORK_TIME = 45; // 2.25秒（45 ticks）
    public static final long DEFAULT_ENERGY_PER_TICK = 1L; // 每tick耗电（1 EU），对应 IC2 原版

    private static final int ITEMS_PER_SCRAP = 8;
    private static final double RECYCLE_CHANCE = 1.0 / ITEMS_PER_SCRAP;
    /** recycler recipes (recipe API, datapacks): their own product and chance for matching items */
    private final com.miophas.singularity_iteration.core.runtime.processing.RecipeLookupCache<
        com.miophas.singularity_iteration.common.recipe.mio_icif_SingleItemRecipeInput,
        RecyclerRecipe> recipes =
        new com.miophas.singularity_iteration.core.runtime.processing.RecipeLookupCache<>(
            RecyclerRecipes.RECYCLER_TYPE);
    /**
     * 0.1.11.116 (processing overhaul M9): the yield is counted, not rolled. Each item adds its share (the recipe's chance,
     * else 1/8) to the carry; a whole one makes a product. Eight items give exactly one scrap. The carry belongs to one
     * product: another product starts it again.
     */
    private double yieldCarry;
    private String yieldProduct = "";

    private final ContainerData containerData = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> getDisplayProgress();   // 0.1.10.6: fast (overclocked) cycles show a full bar
                case 1 -> maxProgress;
                case 2 -> (int) energyStorage.getAmount();
                case 3 -> (int) energyStorage.getCapacity();
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {}

        @Override
        public int getCount() { return 4; }
    };

    public mio_icif_recycler_elc(BlockPos pos, BlockState state) {
        this(pos, state, mio_icif_block_entities.RECYCLER_ELC_ENTITY_TYPE.get());
    }

    public mio_icif_recycler_elc(BlockPos pos, BlockState state, BlockEntityType<?> type) {
        super(pos, state, type,
            DEFAULT_CAPACITY,
            DEFAULT_MAX_RECEIVE,
            DEFAULT_MAX_EXTRACT,
            DEFAULT_WORK_TIME,
            LAYOUT,
            DEFAULT_ENERGY_PER_TICK,
            CableTier.LV);
    }

    public mio_icif_recycler_elc(BlockPos pos, BlockState state, BlockEntityType<?> type,
                                  long capacity, long maxReceive, long maxExtract,
                                  int workTime, long energyPerTick) {
        super(pos, state, type, capacity, maxReceive, maxExtract, workTime, LAYOUT, energyPerTick, CableTier.LV);
    }

    @Override
    public boolean isItemValidForSlot(int slot, ItemStack stack) {
        return switch (slot) {
            case INPUT_SLOT -> true;
            case BATTERY_SLOT -> isBattery(stack);
            case OUTPUT_SLOT -> false;
            case UPGRADE_SLOT_1, UPGRADE_SLOT_2, UPGRADE_SLOT_3, UPGRADE_SLOT_4 -> stack.getItem() instanceof com.miophas.singularity_iteration.common.item.upgrade.mio_icif_upgrade;
            default -> false;
        };
    }

    // 0.1.10.38: constant slot lists (they were new arrays on every call, several per tick); never modify them.
    private static final int[] SIDE_SLOTS = {INPUT_SLOT, BATTERY_SLOT, OUTPUT_SLOT}, INPUT_SLOTS = {INPUT_SLOT}, OUTPUT_SLOTS = {OUTPUT_SLOT};

    @Override
    protected int[] getSlotsForDirection(Direction side) {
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

    @Override
    protected boolean canExtractItem(int slot, @Nullable Direction side) {
        return slot == OUTPUT_SLOT;
    }

    /**
     * 判断当前输入是否可以被回收：任何非空物品都可以被回收
     * 用于判断当前物品是否更该设置进度
     */
    @Override
    protected boolean hasValidRecipe() {
        ItemStack input = itemHandler.getStackInSlot(INPUT_SLOT);
        return !input.isEmpty();
    }

    @Override
    protected boolean canWork() {
        ItemStack input = itemHandler.getStackInSlot(INPUT_SLOT);
        if (input.isEmpty()) {
            return false;
        }

        if (getEffectiveEnergyPerTick() <= 0 || progress < maxProgress && !hasEnoughEnergy()) {
            return false;
        }

        if (!hasOutputSpace()) {
            return false;
        }

        return true;
    }

    private boolean hasOutputSpace() {
        ItemStack product = product();
        return product.isEmpty() || RecipeSlots.fits(itemHandler, INPUT_SLOT, 1, OUTPUT_SLOTS,
            java.util.List.of(product));
    }

    /** The recycler recipe for the input item, if any. */
    private @Nullable RecyclerRecipe recipe() {
        ItemStack input = itemHandler.getStackInSlot(INPUT_SLOT);
        if (input.isEmpty() || level == null) return null;
        return recipes.findValue(level, new com.miophas.singularity_iteration.common.recipe.mio_icif_SingleItemRecipeInput(input.copyWithCount(1)));
    }

    /** What a successful recycle gives: the recipe's result, else scrap. */
    private ItemStack product() {
        var recipe = recipe();
        return recipe != null ? recipe.getResult().copy() : scrap();
    }

    private static ItemStack scrap() {
        return new ItemStack(mio_icif_normal.SCRAP.get());
    }

    /** The share that recycling adds toward the product. */
    private double chance() {
        return configuredYield(recipe());
    }

    private static double configuredYield(@Nullable RecyclerRecipe recipe) {
        return recipe != null && recipe.getChance() >= 0 ? recipe.getChance() : RECYCLE_CHANCE;
    }

    /** Display the fallback without indexing every item, followed by any explicit recycling recipes. */
    public static List<MachineConversion> conversions(@Nullable RecipeManager recipes) {
        var machine = mio_icif_blocks.RECYCLER_ELC.get();
        List<MachineConversion> conversions = new ArrayList<>();
        long energyPerItem = DEFAULT_ENERGY_PER_TICK * DEFAULT_WORK_TIME;
        int ticksPerScrap = ITEMS_PER_SCRAP * DEFAULT_WORK_TIME;
        conversions.add(MachineConversion.of(machine).itemOut(scrap()).time(ticksPerScrap)
            .note("conversion.siteration.recycler.default_input")
            .note("conversion.siteration.recycler.default_yield", ITEMS_PER_SCRAP)
            .note("conversion.siteration.recycler.default_cost", ticksPerScrap, ITEMS_PER_SCRAP * energyPerItem).build());
        if (recipes == null) return conversions;

        for (var holder : recipes.recipeMap().byType(RecyclerRecipes.RECYCLER_TYPE.get())) {
            var recipe = holder.value();
            double share = configuredYield(recipe);
            var result = recipe.getResult();
            if (share <= 0 || result.isEmpty()) continue;

            var inputs = recipe.getIngredient().items().map(ItemStack::new).toArray(ItemStack[]::new);
            if (inputs.length == 0) continue;

            String percentage = share < 0.0001 ? "<0.01%" : MachineConversion.percent(Math.min(share, 1));
            conversions.add(MachineConversion.of(machine).itemIn(inputs).itemOut(result.copy()).time(DEFAULT_WORK_TIME)
                .note("conversion.siteration.recycler.yield", percentage)
                .note("conversion.siteration.recycler.cost", DEFAULT_WORK_TIME, energyPerItem).build());
        }
        return conversions;
    }

    /** The share of a product one item gives (the recipe's chance, else 1/8). */
    public double yieldShare() { return chance(); }

    /** The carry towards the next product (0 to 1), counting a carry kept for another product as 0. */
    public double yieldCarry() {
        return productKey(product()).equals(yieldProduct) ? yieldCarry : 0;
    }

    private static String productKey(ItemStack product) {
        return product.isEmpty() ? "" : net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(product.getItem()).toString();
    }

    /** Why the recycler runs or stands (a {@link com.miophas.singularity_iteration.common.processing.ProcessStatus} code). */
    public int processStatus() {
        if (level == null) return com.miophas.singularity_iteration.common.processing.ProcessStatus.NO_INPUT;
        if (!canWorkRedstone()) return com.miophas.singularity_iteration.common.processing.ProcessStatus.REDSTONE_OFF;
        if (itemHandler.getStackInSlot(INPUT_SLOT).isEmpty()) return com.miophas.singularity_iteration.common.processing.ProcessStatus.NO_INPUT;
        if (!hasOutputSpace()) return com.miophas.singularity_iteration.common.processing.ProcessStatus.OUTPUT_FULL;
        if (isWorking) return com.miophas.singularity_iteration.common.processing.ProcessStatus.RUNNING;
        // 0.1.11.174: idle with everything ready means it starts on the next tick; "not enough power" only when it is short
        return hasEnoughEnergy() ? com.miophas.singularity_iteration.common.processing.ProcessStatus.RUNNING : com.miophas.singularity_iteration.common.processing.ProcessStatus.NO_POWER;
    }

    @Override
    protected void doWork() {
        if (!canWork()) { stopWork(); return; }
        if (progress < maxProgress) {
            if (!consumeEnergy()) { stopWork(); return; }
            progress = (int) Math.min(maxProgress, (long) progress + takeProgressStep());   // 0.1.11.111: exact 0.7^n
        }
        isWorking = true;
        if (progress >= maxProgress) finishRecycling();
    }

    @Override
    protected void updateProgress() { /* doWork owns the paid increment. */ }

    /** 0.1.11.286: past one operation a tick it runs several in the same tick (overclock parallel). */
    @Override
    protected boolean parallelCapable() {
        return true;
    }

    /**
     * 0.1.11.286: a parallel tick in one step: the yield is counted over the batch as one item at a time would (the carry
     * goes on), the batch stops before a product that would not fit, and the items and products move once.
     */
    @Override
    protected int runParallelOperations(int operations, long energyPerOperation) {
        if (level == null) return 0;
        ItemStack input = itemHandler.getStackInSlot(INPUT_SLOT);
        int n = Math.min(affordableOperations(operations, energyPerOperation), input.getCount());
        if (n <= 0) return 0;
        ItemStack product = product();
        String key = productKey(product);
        double chance = chance(), carry = key.equals(yieldProduct) ? yieldCarry : 0;
        int room = Integer.MAX_VALUE;
        if (!product.isEmpty()) {
            ItemStack out = itemHandler.getStackInSlot(OUTPUT_SLOT);
            int limit = Math.min(itemHandler.getSlotLimit(OUTPUT_SLOT), product.getMaxStackSize());
            room = out.isEmpty() ? limit / product.getCount()
                : ItemStack.isSameItemSameComponents(out, product) ? (limit - out.getCount()) / product.getCount() : 0;
        }
        int done = 0, made = 0;
        for (; done < n; done++) {
            double next = carry + chance;
            boolean yields = next >= 1 - 1e-9;
            if (yields && !product.isEmpty() && made >= room) break;
            if (yields) { made++; next = Math.max(0, next - 1); }
            carry = next;
        }
        if (done <= 0) return 0;
        var batch = made > 0 && !product.isEmpty()
            ? RecipeSlots.prepare(itemHandler, INPUT_SLOT, done, new int[]{OUTPUT_SLOT}, java.util.List.of(product.copyWithCount(product.getCount() * made)))
            : RecipeSlots.consumeOnly(itemHandler, INPUT_SLOT, done);
        if (batch.isEmpty() || !batch.get().commit()) return 0;
        yieldCarry = carry;
        yieldProduct = key;
        payParallelOperations(done, energyPerOperation);
        countFinishedOperations(done);
        return done;
    }


    private void finishRecycling() {
        if (level == null || !hasOutputSpace()) { stopWork(); return; }
        ItemStack product = product();
        String key = productKey(product);
        double carry = (key.equals(yieldProduct) ? yieldCarry : 0) + chance();
        boolean yields = carry >= 1 - 1e-9;   // 0.1.11.116: counted (exactly one in eight), not rolled
        if (yields) carry = Math.max(0, carry - 1);
        var operation = yields && !product.isEmpty() ? RecipeSlots.prepare(itemHandler, INPUT_SLOT, 1,
            new int[]{OUTPUT_SLOT}, java.util.List.of(product))
            : RecipeSlots.consumeOnly(itemHandler, INPUT_SLOT, 1);
        if (operation.isEmpty()) { stopWork(); return; }
        int completed = progress;
        progress = 0;
        if (!operation.get().commit()) { progress = completed; stopWork(); return; }
        yieldCarry = carry;
        yieldProduct = key;
        finishWork();
        // 0.1.11.174: goes on at once when it can, as the compressor does: it stood still for a tick after each operation
        // (the screen read "not enough power" then, and the advanced metal former seemed to switch off once per item)
        if (canWork()) isWorking = true;
        setChanged();
    }



    @Override
    public Component getDisplayName() {
        return Component.translatable("container.siteration.recycler");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new com.miophas.singularity_iteration.common.menu.producer.RecyclerElcMenu(containerId, playerInventory, this);
    }

    public ContainerData getContainerData() { return containerData; }

    @Override
    public void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Items", itemHandler.serializeNBT(registries));
        tag.putInt("Progress", progress);
        tag.putDouble("recycle_yield_carry", yieldCarry);   // 0.1.11.116
        tag.putString("recycle_yield_product", yieldProduct);
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (!tag.contains("inventory") && tag.contains("Items")) itemHandler.deserializeNBT(registries, tag.getCompoundOrEmpty("Items"));
        if (!tag.contains("progress") && tag.contains("Progress")) progress = tag.getIntOr("Progress", 0);
        progress = Math.max(0, Math.min(maxProgress, progress));
        yieldCarry = Math.max(0, Math.min(1, tag.getDoubleOr("recycle_yield_carry", 0.0D)));   // 0.1.11.116 (the old rolled outcome is dropped)
        yieldProduct = tag.getStringOr("recycle_yield_product", "");
    }

    /** 0.1.10.8: canWork depends only on the inventory, the saved state and the stored energy. */
    @Override
    protected boolean idleSleepAllowed() {
        return true;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_recycler_elc blockEntity) {
        if (level.isClientSide()) {
            return;
        }

        // 0.1.10.8: marked changed while it works or when its state changed (was: every tick, also idle)
        // 0.1.10.38: a full setChanged() (neighbours, comparators) only when it starts or stops; progress is a light save mark
        boolean wasWorking = blockEntity.isWorking;
        int wasProgress = blockEntity.progress;
        AbstractProcessingMachineBlockEntity.tick(level, pos, state, blockEntity);
        if (blockEntity.isWorking != wasWorking) blockEntity.setChanged();
        else if (blockEntity.isWorking || blockEntity.progress != wasProgress) com.miophas.singularity_iteration.core.runtime.TickMarks.saved(blockEntity);

        // 更新方块状态（运行/停止）
        blockEntity.syncLit(level, pos, state, com.miophas.singularity_iteration.common.block.producer.mio_icif_block_recycler_elc.LIT);   // 0.1.10.38: off after LIT_OFF_DELAY idle ticks
    }

    public int getProgress() {
        return progress;
    }

    public int getMaxProgress() {
        return maxProgress;
    }

    public boolean isWorking() {
        return isWorking;
    }
}
