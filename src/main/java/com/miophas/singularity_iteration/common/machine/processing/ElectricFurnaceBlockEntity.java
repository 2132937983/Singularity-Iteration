package com.miophas.singularity_iteration.common.machine.processing;

import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import com.miophas.singularity_iteration.common.processing.StoredExperience;
import com.miophas.singularity_iteration.common.recipe.generic.ElectricSmelting;
import com.miophas.singularity_iteration.common.util.RecipeResults;

/**
 * 电方块实体
 * 使用电力进行冶炼，不需要燃
 */
@SuppressWarnings("null")
public class ElectricFurnaceBlockEntity extends SingleInputMachineBlockEntity<SmeltingRecipe> {
    // remembers the recipe of the last input; electric_furnace recipes (recipe API, datapacks) first, then vanilla smelting
    private final ElectricSmelting smelting = new ElectricSmelting();
    /** 0.1.11.372: the shared recipe step (find, fit, status, settle); one item per operation. */
    private final SingleInputRecipe<SmeltingRecipe> recipeLogic = new SingleInputRecipe<>(INPUT_SLOT, OUTPUT_SLOT,
        smelting::find, ElectricSmelting::smeltable, recipe -> 1,
        (recipe, registries) -> RecipeResults.of(recipe, registries));

    @Override
    protected SingleInputRecipe<SmeltingRecipe> recipeLogic() {
        return recipeLogic;
    }

    public static final int INPUT_SLOT = 0, BATTERY_SLOT = 1, OUTPUT_SLOT = 2, UPGRADE_SLOT_START = 3, SLOT_COUNT = 7;
    private static final SlotLayout LAYOUT = SlotLayout.builder().input(1).battery().output(1).upgrade(4).build();

    /** 70 ticks at 3 EU/t (100 before 0.1.11.455, and only in a hot chamber). */
    public static final int DEFAULT_COOK_TIME = 70;
    public static final long DEFAULT_ENERGY_PER_TICK = 3L;
    public static final long DEFAULT_CAPACITY = 300L, DEFAULT_MAX_RECEIVE = 32L;

    // 记录已使用的配方及其次数（用于经验计算）
    private final Object2IntOpenHashMap<ResourceLocation> recipesUsed = new Object2IntOpenHashMap<>();
    /** Banked smelting XP, collected straight into the player's experience bar. */
    private final StoredExperience storedXp = new StoredExperience();
    /** Saves from before 0.1.7.21 kept XP only as recipe counts: convert them once on first collection. */
    private boolean legacyXp;

    public ElectricFurnaceBlockEntity(BlockPos pos, BlockState state) {
        super(pos, state, mio_icif_block_entities.FURNACE_ELC_ENTITY_TYPE.get(), DEFAULT_CAPACITY, DEFAULT_MAX_RECEIVE, DEFAULT_COOK_TIME, LAYOUT,
            DEFAULT_ENERGY_PER_TICK, CableTier.LV);
    }

    /** Records the recipe and banks its experience, for one operation or a parallel batch. */
    @Override
    protected void onOperationsFinished(SingleInputRecipe.Operation<SmeltingRecipe> operation, int count) {
        recipesUsed.addTo(operation.recipe().id(), count);
        storedXp.add(operation.recipe().value().getExperience() * count);
    }

    // ---- the lining ----

    /**
     * The elements heat the charge itself, so a cold furnace smelts at its rated speed from the first item on. What they heat
     * besides is the lining: 10 °C a tick of work up to 1,100 °C, and a furnace left alone cools towards 20 °C (Newton's law,
     * time constant 60 s). 0.1.11.455: the heat of the lining comes on top: a hot furnace does {@link #LINING_BONUS} more work at
     * the same 3 EU/t. Before, a cold one took 5 seconds and 320 EU to warm up and smelted nothing meanwhile.
     */
    public static final double AMBIENT = 20, MAX_TEMPERATURE = 1100, HEAT_PER_TICK = 10, COOL_TAU_TICKS = 1200;
    public static final double LINING_BONUS = 0.35;

    private double temperature = AMBIENT;
    private long temperatureTime = Long.MIN_VALUE;

    /** Brings the temperature to game time {@code now}: an idle furnace (asleep too) cools by Newton's law. */
    private void coolTo(long now) {
        if (temperatureTime >= 0 && now > temperatureTime)
            temperature = AMBIENT + (temperature - AMBIENT) * Math.exp(-(now - temperatureTime) / COOL_TAU_TICKS);
        temperatureTime = now;
    }

    /** The temperature of the lining now (°C). */
    public double temperature() {
        if (level != null) coolTo(level.getGameTime());
        return temperature;
    }

    @Override
    protected double momentumBonus() { return LINING_BONUS; }

    /** The work that a lining of {@code celsius} adds (0.2 = a fifth more), for the window. */
    public static double liningBonus(double celsius) { return LINING_BONUS * Math.clamp((celsius - AMBIENT) / (MAX_TEMPERATURE - AMBIENT), 0, 1); }

    /** The heat of the lining. */
    @Override
    protected double momentumLevel() { return (temperature() - AMBIENT) / (MAX_TEMPERATURE - AMBIENT); }

    /** After the tick's work: what was paid heated the lining too. */
    @Override
    protected void afterWork() {
        double before = temperature();
        if (isWorking()) temperature = Math.min(MAX_TEMPERATURE, temperature + HEAT_PER_TICK * paidShare());
        if (Math.abs(temperature - before) > 0.5) setChanged();
    }

    /** 0.1.11.455: the heat of the lining. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        out.heat(momentumLevel());
    }

    @Override
    protected boolean idleSleepAllowed() {
        return true;
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        temperatureTime = s.io("furnace_temperature_time", temperatureTime);
        if (s.loading()) {
            CompoundTag tag = s.tag();
            // 0.1.11.113: the chamber temperature (an old save starts cold)
            temperature = tag.contains("furnace_temperature") ? Math.max(AMBIENT, Math.min(MAX_TEMPERATURE, tag.getDouble("furnace_temperature"))) : AMBIENT;
            // 加载已使用的配方记录
            recipesUsed.clear();
            if (tag.contains("RecipesUsed", CompoundTag.TAG_COMPOUND)) {
                CompoundTag recipesTag = tag.getCompound("RecipesUsed");
                for (String key : recipesTag.getAllKeys()) {
                    recipesUsed.put(ResourceLocation.parse(key), recipesTag.getInt(key));
                }
            }
            legacyXp = !storedXp.load(tag) && !recipesUsed.isEmpty();
        }
        if (s.saving()) {
            CompoundTag tag = s.tag();
            // 保存已使用的配方记录
            CompoundTag recipesTag = new CompoundTag();
            recipesUsed.forEach((recipeId, count) -> recipesTag.putInt(recipeId.toString(), count));
            tag.put("RecipesUsed", recipesTag);
            storedXp.save(tag);
            tag.putDouble("furnace_temperature", temperature());   // 0.1.11.113
        }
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
        for (Object2IntMap.Entry<ResourceLocation> entry : recipesUsed.object2IntEntrySet()) {
            player.serverLevel().getRecipeManager().byKey(entry.getKey()).ifPresent(holder -> {
                // electric_furnace recipes have no recipe book: their XP is already banked
                if (!(holder.value() instanceof SmeltingRecipe smelting)) return;
                list.add(holder);
                if (legacyXp) storedXp.add(entry.getIntValue() * smelting.getExperience());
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
}
