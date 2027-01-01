package com.miophas.singularity_iteration.common.blockentity.producer;

import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import net.minecraft.network.chat.Component;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.common.recipe.ItemRecipes;
import com.miophas.singularity_iteration.common.recipe.block_cutter.BlockCutterRecipe;
import com.miophas.singularity_iteration.common.recipe.mio_icif_SingleItemRecipeInput;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_resources;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.runtime.processing.RecipeSlots;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import com.miophas.singularity_iteration.common.processing.ProcessStatus;
import com.miophas.singularity_iteration.core.runtime.processing.RecipeLookupCache;
import com.miophas.singularity_iteration.core.runtime.processing.RecipeProbe;
import java.util.List;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

@SuppressWarnings("null")
public class mio_icif_block_cutter extends AbstractProcessingMachineBlockEntity {
    // Per-call-site recipe memo: canWork() runs every tick, getRecipeFor is a linear scan.
    private final RecipeLookupCache<mio_icif_SingleItemRecipeInput, BlockCutterRecipe> recipeCache2 = RecipeLookupCache.of(ItemRecipes.BLOCK_CUTTER.type());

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
    public static final int MAX_PROGRESS = 540;

    public mio_icif_block_cutter(BlockPos pos, BlockState state) {
        super(pos, state, mio_icif_block_entities.BLOCK_CUTTER_ENTITY_TYPE.get(), ENERGY_CAPACITY, MAX_RECEIVE, 0, MAX_PROGRESS, LAYOUT, ENERGY_PER_TICK, CableTier.MV);
    }

    @Override
    public boolean isItemValidForSlot(int slot, ItemStack stack) {
        return slot == INPUT_SLOT ? isCuttable(stack) : slot == BLADE_SLOT ? isValidBlade(stack) : acceptsCommonSlot(slot, stack);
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

        return RecipeProbe.has(level, ItemRecipes.BLOCK_CUTTER.type(), stack, mio_icif_SingleItemRecipeInput::new);   // 0.1.11.300: shared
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
    private BlockCutterRecipe getCurrentRecipe() {
        if (this.level == null) return null;
        ItemStack input = itemHandler.getStackInSlot(INPUT_SLOT);
        if (input.isEmpty()) return null;

        RecipeManager recipeManager = this.level.getRecipeManager();
        mio_icif_SingleItemRecipeInput recipeInput = new mio_icif_SingleItemRecipeInput(input);
        Optional<RecipeHolder<BlockCutterRecipe>> recipe = recipeCache2.find(this.level, recipeInput);
        return recipe.map(RecipeHolder::value).orElse(null);
    }

    @Override
    protected int[] getSlotsForDirection(Direction side) {
        return new int[]{INPUT_SLOT, BLADE_SLOT, OUTPUT_SLOT, BATTERY_SLOT};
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
     * A recipe that writes its own time and EU/t runs them (logs to planks and planks to sticks 60 t × 2 EU/t;
     * the metal blocks and obsidian 90 t × hardness at 16 EU/t: copper 90 t, iron 450 t, obsidian 720 t); a recipe without
     * them runs the cutter's 540 t at 48 EU/t.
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
            if (level != null) level.playSound(null, worldPosition, SoundEvents.ITEM_BREAK, SoundSource.BLOCKS, 0.8F, 1.0F);
            wearCarry = 0;
        } else {
            ItemStack worn = blade.copy();
            worn.setDamageValue(damage);
            itemHandler.setStackInSlot(BLADE_SLOT, worn);
        }
    }

    /** Every recipe sets its own time and power, and the hardness of the material wears the blade. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.words("spec.mio_icif.use", Component.translatable("spec.mio_icif.recipe"), true);
        out.words("spec.mio_icif.time", Component.translatable("spec.mio_icif.recipe"), true);
        out.words("spec.mio_icif.per_operation", Component.translatable("spec.mio_icif.recipe"), false);
        out.words("spec.mio_icif.blade_wear", Component.translatable("spec.mio_icif.blade_wear.value"), false);
    }

    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        ItemStack blade = itemHandler.getStackInSlot(BLADE_SLOT);
        if (!isValidBlade(blade)) out.add(MachineProblem.of(MachineProblem.Cause.NO_PART).about(Explain.about("blade")).at(BLADE_SLOT));
        if (itemHandler.getStackInSlot(INPUT_SLOT).isEmpty()) { out.add(MachineProblem.of(MachineProblem.Cause.NO_INPUT).at(INPUT_SLOT)); return; }
        var recipe = getCurrentRecipe();
        if (recipe == null) { out.add(Explain.item(MachineProblem.Cause.NO_RECIPE, itemHandler, INPUT_SLOT)); return; }
        if (isValidBlade(blade) && getBladeHardness(blade) < recipe.getHardness())
            out.add(Explain.item(MachineProblem.Cause.WEAK_PART, itemHandler, BLADE_SLOT).amount(getBladeHardness(blade), recipe.getHardness(), MachineProblem.Unit.NONE));
        else if (itemHandler.getStackInSlot(INPUT_SLOT).getCount() < recipe.getIngredientCount()) out.add(Explain.tooFew(itemHandler, INPUT_SLOT, recipe.getIngredientCount()));
        else if (isValidBlade(blade) && prepareOperation().isEmpty()) out.add(Explain.outputFull(itemHandler, OUTPUT_SLOT));
    }

    /** Why the cutter runs or stands (a {@link com.miophas.singularity_iteration.common.processing.ProcessStatus} code); 9 is no or too soft a blade. */
    public int processStatus() {
        if (level == null) return ProcessStatus.NO_INPUT;
        if (!canWorkRedstone()) return ProcessStatus.stopped(this);
        if (itemHandler.getStackInSlot(INPUT_SLOT).isEmpty()) return ProcessStatus.NO_INPUT;
        var recipe = getCurrentRecipe();
        if (recipe == null) return ProcessStatus.NO_RECIPE;
        ItemStack blade = itemHandler.getStackInSlot(BLADE_SLOT);
        if (!isValidBlade(blade) || getBladeHardness(blade) < recipe.getHardness()) return ProcessStatus.NO_BLADE;
        if (prepareOperation().isEmpty()) return ProcessStatus.OUTPUT_FULL;
        if (isWorking()) return ProcessStatus.RUNNING;
        // 0.1.11.174: idle with everything ready means it starts on the next tick; "not enough power" only when it is short
        return hasEnoughEnergy() ? ProcessStatus.RUNNING : ProcessStatus.NO_POWER;
    }

    @Override
    protected void doWork() {
        updateProcessingParameters();   // 0.1.11.115: the length follows the current recipe
        if (prepareOperation().isEmpty()) { stopWork(); return; }
        if (progress < maxProgress) {
            if (getEffectiveEnergyPerTick() <= 0 || !hasEnoughEnergy() || !consumeEnergy()) { stopWork(); return; }
            advanceProgress();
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
        int n = settleBatch(cuts, energyPerOperation, INPUT_SLOT, recipe.getIngredientCount(), new int[]{OUTPUT_SLOT}, List.of(output));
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
            new int[]{OUTPUT_SLOT}, List.of(output));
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
    protected void state(StateIO s) {
        super.state(s);
        wearCarry = s.io("blade_wear_carry", wearCarry);
        if (s.loading()) {
            wearCarry = Math.max(0, Math.min(1, wearCarry));
        }
    }

    /** 0.1.11.455: a short supply slows it down instead of stopping it, and running on adds work. */
    @Override
    protected boolean followsSupply() { return true; }

    /** 0.1.11.456: what is seen in its window. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        BlockCutterRecipe recipe = isWorking() ? getCurrentRecipe() : null;
        ItemStack input = itemHandler.getStackInSlot(INPUT_SLOT);
        if (recipe != null) showWork(out, input, 1, recipe.resultFor(level, input));
    }
}
