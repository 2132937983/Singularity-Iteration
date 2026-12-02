package com.miophas.singularity_iteration.common.blockentity.producer;

import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_resources;
import com.miophas.singularity_iteration.common.recipe.block_cutter.mio_icif_BlockCutterRecipe;
import com.miophas.singularity_iteration.common.recipe.block_cutter.mio_icif_BlockCutterRecipeInput;
import com.miophas.singularity_iteration.common.recipe.block_cutter.mio_icif_BlockCutterRecipes;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.runtime.processing.RecipeSlots;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

@SuppressWarnings("null")
public class mio_icif_block_cutter extends AbstractProcessingMachineBlockEntity {
    // Per-call-site recipe memo: canWork() runs every tick, getRecipeFor is a linear scan.
    private final com.miophas.singularity_iteration.core.runtime.processing.RecipeLookupCache<com.miophas.singularity_iteration.common.recipe.block_cutter.mio_icif_BlockCutterRecipeInput, com.miophas.singularity_iteration.common.recipe.block_cutter.mio_icif_BlockCutterRecipe> recipeCache1 = new com.miophas.singularity_iteration.core.runtime.processing.RecipeLookupCache<>(mio_icif_BlockCutterRecipes.BLOCK_CUTTER_TYPE);
    private final com.miophas.singularity_iteration.core.runtime.processing.RecipeLookupCache<com.miophas.singularity_iteration.common.recipe.block_cutter.mio_icif_BlockCutterRecipeInput, com.miophas.singularity_iteration.common.recipe.block_cutter.mio_icif_BlockCutterRecipe> recipeCache2 = new com.miophas.singularity_iteration.core.runtime.processing.RecipeLookupCache<>(mio_icif_BlockCutterRecipes.BLOCK_CUTTER_TYPE);

    private static final SlotLayout LAYOUT = SlotLayout.builder()
        .input(1)
        .extra(1)
        .output(1)
        .battery()
        .upgrade(4)
        .build();

    // 槽位定义（对应 IC2 block_cutter.xml 布局）
    public static final int TOTAL_SLOTS = 8;
    public static final int INPUT_SLOT = 0;        // 输入槽(26, 16)
    public static final int BLADE_SLOT = 1;        // 刀片槽(70, 34)
    public static final int OUTPUT_SLOT = 2;       // 输出槽(111, 34)
    public static final int BATTERY_SLOT = 3;      // 电池槽(26, 52)
    public static final int UPGRADE_SLOT_1 = 4;    // 升级槽1 (151, 7)
    public static final int UPGRADE_SLOT_2 = 5;    // 升级槽2 (151, 25)
    public static final int UPGRADE_SLOT_3 = 6;    // 升级槽3 (151, 43)
    public static final int UPGRADE_SLOT_4 = 7;    // 升级槽4 (151, 61)

    // 能量参数
    public static final long ENERGY_CAPACITY = 43200;
    public static final long MAX_RECEIVE = 128; // MV 级
    public static final long ENERGY_PER_TICK = 48;
    public static final int MAX_PROGRESS = 900;

    public mio_icif_block_cutter(BlockPos pos, BlockState state) {
        this(pos, state, mio_icif_block_entities.BLOCK_CUTTER_ENTITY_TYPE.get());
    }

    public mio_icif_block_cutter(BlockPos pos, BlockState state, BlockEntityType<?> type) {
        super(pos, state, type, ENERGY_CAPACITY, MAX_RECEIVE, 0, MAX_PROGRESS, LAYOUT, ENERGY_PER_TICK, CableTier.MV);
    }



    @Override
    public boolean isItemValidForSlot(int slot, ItemStack stack) {
        return switch (slot) {
            case INPUT_SLOT -> isCuttable(stack);
        case BLADE_SLOT -> isValidBlade(stack);
            case OUTPUT_SLOT -> false;
            case BATTERY_SLOT -> isBattery(stack);
            case UPGRADE_SLOT_1, UPGRADE_SLOT_2, UPGRADE_SLOT_3, UPGRADE_SLOT_4 -> stack.getItem() instanceof com.miophas.singularity_iteration.common.item.upgrade.mio_icif_upgrade;
            default -> true;
        };
    }

    private boolean isValidBlade(ItemStack stack) {
        return bladeHardness(stack) > 0;
    }

    /**
     * 判断物品是否可以被切割
     */
    private boolean isCuttable(ItemStack stack) {
        if (stack.isEmpty()) return true;
        if (level == null) return true;

        ItemStack checkStack = stack.copyWithCount(64);
        mio_icif_BlockCutterRecipeInput recipeInput = new mio_icif_BlockCutterRecipeInput(checkStack);
        return recipeCache1.find(level, recipeInput).isPresent();
    }

    /**
     * 获取锯片的硬度上限
     */
    private int getBladeHardness(ItemStack stack) {
        return bladeHardness(stack);
    }

    /**
     * The hardest material a blade cuts (0: not a blade), as in IC2's block cutter: iron 2 (logs and planks, 1; copper, tin, gold,
     * lead, silver blocks, 2), refined iron 5 (also iron, bronze, refined iron and lapis blocks; 0.1.11.179, it was not accepted before),
     * diamond 8 (also obsidian). The screen asks here too.
     */
    public static int bladeHardness(ItemStack stack) {
        if (stack.is(mio_icif_resources.IRON_CUT_BLADE.get())) return 2;
        if (stack.is(mio_icif_resources.ADVIRON_CUTBLADE.get())) return 5;
        if (stack.is(mio_icif_resources.DIAMOND_CUT_BLADE.get())) return 8;
        return 0;
    }

    /**
     * 从配方管理器中查找当前输入对应的配方
     */
    @Nullable
    private mio_icif_BlockCutterRecipe getCurrentRecipe() {
        if (this.level == null) return null;
        ItemStack input = itemHandler.getStackInSlot(INPUT_SLOT);
        if (input.isEmpty()) return null;

        RecipeManager recipeManager = this.level.getRecipeManager();
        mio_icif_BlockCutterRecipeInput recipeInput = new mio_icif_BlockCutterRecipeInput(input);
        Optional<RecipeHolder<mio_icif_BlockCutterRecipe>> recipe = recipeCache2.find(this.level, recipeInput);
        return recipe.map(RecipeHolder::value).orElse(null);
    }

    @Override
    protected int[] getSlotsForDirection(Direction side) {
        return new int[]{INPUT_SLOT, BLADE_SLOT, OUTPUT_SLOT, BATTERY_SLOT};
    }

    @Override
    protected int[] getInputSlots() {
        return new int[]{INPUT_SLOT};
    }

    @Override
    protected int[] getOutputSlots() {
        return new int[]{OUTPUT_SLOT};
    }

    @Override
    protected int getBatterySlot() {
        return BATTERY_SLOT;
    }

    @Override
    protected boolean canExtractItem(int slot, @Nullable Direction side) {
        return slot == OUTPUT_SLOT;
    }

    @Override
    protected boolean canInsertItem(int slot, ItemStack stack, @Nullable Direction side) {
        if (!isItemValidForSlot(slot, stack)) return false;
        if (slot == BATTERY_SLOT) return isBattery(stack);
        if (slot == OUTPUT_SLOT) return false;
        if (isUpgradeSlot(slot)) return false; // 升级槽不允许自动插入（与IC2原版一致）
        return true;
    }

    // ---- 0.1.11.115 (processing overhaul M8): the recipe's time and power, and blade wear ----

    /**
     * A recipe that writes its own time and EU/t runs them (logs to planks and planks to sticks 100 t × 2 EU/t; since
     * 0.1.11.117 the metal blocks and obsidian 150 t × hardness at 16 EU/t: copper 150 t, iron 750 t, obsidian 1,200 t);
     * a recipe without them runs the cutter's 900 t at 48 EU/t.
     */
    public int recipeTicks() {
        var recipe = getCurrentRecipe();
        return recipe != null && recipe.processingTimeOverride().isPresent() ? recipe.processingTimeOverride().getAsInt() : MAX_PROGRESS;
    }

    public long recipePower() {
        var recipe = getCurrentRecipe();
        return recipe != null && recipe.energyPerTickOverride().isPresent() ? recipe.energyPerTickOverride().getAsInt() : ENERGY_PER_TICK;
    }

    /** The operation's length follows the recipe (with the work cycle factor; the overclock speeds the progress). */
    @Override
    protected void updateProcessingParameters() {
        int target = cycleScaledTicks(recipeTicks());
        if (maxProgress != target) {
            maxProgress = target;
            if (progress > maxProgress) progress = maxProgress;
        }
    }

    /** The recipe's power at the overclock's energy multiplier. */
    @Override
    public long getEffectiveEnergyPerTick() {
        long base = super.getEffectiveEnergyPerTick();
        return Math.max(1, Math.round(base * (double) recipePower() / ENERGY_PER_TICK));
    }

    /**
     * Blade wear: a cut wears the blade by (material hardness ÷ blade hardness)², in units of the blade's durability
     * (iron 64, refined iron 256, diamond 1,024): the iron blade cuts 64 blocks of hardness 2 or 256 of hardness 1, the
     * refined iron blade 256 of hardness 5, the diamond blade 1,024 of hardness 8. Fractions are carried; a blade worn
     * through breaks.
     */
    private double wearCarry;

    /** Hardness of the current material (0 without a recipe). */
    public int materialHardness() {
        var recipe = getCurrentRecipe();
        return recipe == null ? 0 : recipe.getHardness();
    }

    public double wearPerCut() {
        var recipe = getCurrentRecipe();
        int blade = getBladeHardness(itemHandler.getStackInSlot(BLADE_SLOT));
        if (recipe == null || blade <= 0) return 0;
        double r = (double) Math.max(1, recipe.getHardness()) / blade;
        return r * r;
    }

    private void wearBlade(double wear) {
        ItemStack blade = itemHandler.getStackInSlot(BLADE_SLOT);
        if (blade.isEmpty() || !blade.isDamageableItem()) return;
        wearCarry += wear;
        int whole = (int) Math.floor(wearCarry);
        if (whole <= 0) return;
        wearCarry -= whole;
        int damage = blade.getDamageValue() + whole;
        if (damage >= blade.getMaxDamage()) {
            itemHandler.setStackInSlot(BLADE_SLOT, ItemStack.EMPTY);
            if (level != null) level.playSound(null, worldPosition, net.minecraft.sounds.SoundEvents.ITEM_BREAK, net.minecraft.sounds.SoundSource.BLOCKS, 0.8F, 1.0F);
            wearCarry = 0;
        } else {
            ItemStack worn = blade.copy();
            worn.setDamageValue(damage);
            itemHandler.setStackInSlot(BLADE_SLOT, worn);
        }
    }

    /** Why the cutter runs or stands (a {@link com.miophas.singularity_iteration.common.processing.ProcessStatus} code); 9 is no or too soft a blade. */
    public int processStatus() {
        if (level == null) return com.miophas.singularity_iteration.common.processing.ProcessStatus.NO_INPUT;
        if (!canWorkRedstone()) return com.miophas.singularity_iteration.common.processing.ProcessStatus.REDSTONE_OFF;
        if (itemHandler.getStackInSlot(INPUT_SLOT).isEmpty()) return com.miophas.singularity_iteration.common.processing.ProcessStatus.NO_INPUT;
        var recipe = getCurrentRecipe();
        if (recipe == null) return com.miophas.singularity_iteration.common.processing.ProcessStatus.NO_RECIPE;
        ItemStack blade = itemHandler.getStackInSlot(BLADE_SLOT);
        if (!isValidBlade(blade) || getBladeHardness(blade) < recipe.getHardness()) return com.miophas.singularity_iteration.common.processing.ProcessStatus.NO_BLADE;
        if (prepareOperation().isEmpty()) return com.miophas.singularity_iteration.common.processing.ProcessStatus.OUTPUT_FULL;
        if (isWorking()) return com.miophas.singularity_iteration.common.processing.ProcessStatus.RUNNING;
        // 0.1.11.174: idle with everything ready means it starts on the next tick; "not enough power" only when it is short
        return hasEnoughEnergy() ? com.miophas.singularity_iteration.common.processing.ProcessStatus.RUNNING : com.miophas.singularity_iteration.common.processing.ProcessStatus.NO_POWER;
    }

    @Override
    protected void doWork() {
        updateProcessingParameters();   // 0.1.11.115: the length follows the current recipe
        if (prepareOperation().isEmpty()) { stopWork(); return; }
        if (progress < maxProgress) {
            if (getEffectiveEnergyPerTick() <= 0 || !hasEnoughEnergy() || !consumeEnergy()) { stopWork(); return; }
            progress = (int) Math.min(maxProgress, (long) progress + takeProgressStep());   // 0.1.11.111: exact 0.7^n
        }
        isWorking = true;
        if (progress >= maxProgress) finishCutting();
    }

    @Override
    protected void updateProgress() { /* doWork owns the paid increment. */ }

    /** 0.1.11.286: past one operation a tick it runs several in the same tick (overclock parallel). */
    @Override
    protected boolean parallelCapable() {
        return true;
    }

    /**
     * 0.1.11.295: the batch of one tick in one step, as the macerator does. The blade wears as before: the batch stops at
     * the cut that wears it through (that cut is done, the blade breaks), and the wear of all cuts is taken at once.
     */
    @Override
    protected int runParallelOperations(int operations, long energyPerOperation) {
        var recipe = getCurrentRecipe();
        ItemStack blade = itemHandler.getStackInSlot(BLADE_SLOT);
        if (level == null || recipe == null || !isValidBlade(blade) || getBladeHardness(blade) < recipe.getHardness()) return 0;
        ItemStack output = recipe.resultFor(level, itemHandler.getStackInSlot(INPUT_SLOT));
        if (output.isEmpty()) return 0;
        double wear = wearPerCut();
        int cuts = operations;
        if (blade.isDamageableItem() && wear > 0) {
            for (int k = 1; k <= operations; k++) {
                if (blade.getDamageValue() + (int) Math.floor(wearCarry + k * wear) >= blade.getMaxDamage()) { cuts = k; break; }
            }
        }
        int n = settleBatch(cuts, energyPerOperation, INPUT_SLOT, recipe.getIngredientCount(), new int[]{OUTPUT_SLOT}, java.util.List.of(output));
        if (n > 0) wearBlade(wear * n);
        return n;
    }


    /**
     * 判断当前输入是否有有效的配方
     * 用于判断当前物品是否更该设置进度
     */
    @Override
    protected boolean hasValidRecipe() {
        return getCurrentRecipe() != null;
    }

    @Override
    protected boolean canWork() {
        return getEffectiveEnergyPerTick() > 0 && (progress >= maxProgress || hasEnoughEnergy())
            && prepareOperation().isPresent();
    }

    private Optional<RecipeSlots.Prepared> prepareOperation() {
        var recipe = getCurrentRecipe();
        var blade = itemHandler.getStackInSlot(BLADE_SLOT);
        if (recipe == null || !isValidBlade(blade) || getBladeHardness(blade) < recipe.getHardness()) return Optional.empty();
        // 0.1.10.29: a wood recipe gives the planks of the log in the input slot.
        ItemStack output = recipe.resultFor(this.level, itemHandler.getStackInSlot(INPUT_SLOT));
        if (output.isEmpty()) return Optional.empty();
        return RecipeSlots.prepare(itemHandler, INPUT_SLOT, recipe.getIngredientCount(),
            new int[]{OUTPUT_SLOT}, java.util.List.of(output));
    }

    /**
     * 完成一次切割
     */
    private void finishCutting() {
        var operation = prepareOperation();
        if (operation.isEmpty()) { stopWork(); return; }
        int completed = progress;
        double wear = wearPerCut();   // 0.1.11.115: taken before the input changes
        progress = 0;
        if (!operation.get().commit()) { progress = completed; stopWork(); return; }
        wearBlade(wear);
        finishWork();
        // 0.1.11.174: goes on at once when it can, as the compressor does: it stood still for a tick after each operation
        // (the screen read "not enough power" then, and the advanced metal former seemed to switch off once per item)
        if (canWork()) isWorking = true;
        setChanged();
    }

    /**
     * Runs the machine logic on each tick.
     */
    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_block_cutter blockEntity) {
        if (level.isClientSide()) return;
        // 调用父类 tick
        AbstractProcessingMachineBlockEntity.tick(level, pos, state, blockEntity);
    }

    @Override
    public void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putDouble("blade_wear_carry", wearCarry);   // 0.1.11.115
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        wearCarry = Math.max(0, Math.min(1, tag.getDouble("blade_wear_carry")));
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.mio_icif.block_cutter");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInventory, Player player) {
        return new com.miophas.singularity_iteration.common.menu.producer.BlockCutterMenu(id, playerInventory, this);
    }
}