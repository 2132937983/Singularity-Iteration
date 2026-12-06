package example.siae2;

import appeng.api.config.Actionable;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.ids.AEComponents;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.StorageCells;
import appeng.crafting.pattern.AECraftingPattern;
import appeng.me.cells.BasicCellInventory;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Ae2TestMod.ID)
@PrefixGameTestTemplate(false)
public final class MachineStackingAe2GameTests {
    private static final String FABRICATOR = "producer/block_matter_elc";
    private static final String THERMAL = "generator/block_thermal_generator";
    private static final BlockPos AT = new BlockPos(2, 2, 2);

    private MachineStackingAe2GameTests() {}

    @GameTest(template = "empty", batch = "machine_stacking", timeoutTicks = 20)
    public static void strictQuantumGeneratorPatternUsesARecoveredFabricator(GameTestHelper h) {
        ItemStack fresh = si(FABRICATOR);
        AEItemKey freshKey = AEItemKey.of(fresh);
        h.setBlock(AT, BuiltInRegistries.BLOCK.get(id(FABRICATOR)));
        h.startSequence().thenIdle(3).thenExecute(() -> {
            var registries = h.getLevel().registryAccess();
            AEItemKey loaded = AEItemKey.fromTag(registries, legacyFabricatorKey(h));
            h.assertTrue(freshKey.equals(loaded), "AE2 reloaded a legacy fabricator as a separate storage key: " + loaded);

            ItemStack iridium = si("resource/item_iridium_ingot");
            ItemStack core = si("resource/item_quantum_core");
            ItemStack[] grid = {
                iridium.copy(), core.copy(), iridium.copy(),
                si("generator/block_quantum_solar_panel"), fresh, si("generator/block_ultimate_photon_resonance_solar_generator"),
                iridium.copy(), core.copy(), iridium.copy()
            };
            assertStrictPatternCrafts(h, "block_quantum_generator", grid, 4, recover(h, fresh));
        }).thenSucceed();
    }

    @GameTest(template = "empty", batch = "machine_stacking", timeoutTicks = 20)
    public static void strictSolarGeneratorPatternUsesARecoveredThermalGenerator(GameTestHelper h) {
        ItemStack fresh = si(THERMAL);
        h.setBlock(AT, BuiltInRegistries.BLOCK.get(id(THERMAL)));
        h.startSequence().thenIdle(3).thenExecute(() -> {
            ItemStack coal = si("resource/item_coal_dust");
            ItemStack glass = new ItemStack(Items.GLASS);
            ItemStack circuit = si("normal/item_circuit");
            ItemStack[] grid = {
                coal.copy(), glass.copy(), coal.copy(),
                glass.copy(), coal.copy(), glass.copy(),
                circuit.copy(), fresh, circuit.copy()
            };
            assertStrictPatternCrafts(h, "shaped_24_solar_generator", grid, 7, recover(h, fresh));
        }).thenSucceed();
    }

    @GameTest(template = "empty", batch = "machine_stacking", timeoutTicks = 20)
    public static void aLegacyStorageCellKeepsBothStacksOfFabricators(GameTestHelper h) {
        h.setBlock(AT, BuiltInRegistries.BLOCK.get(id(FABRICATOR)));
        var registries = h.getLevel().registryAccess();
        AEItemKey fabricator = AEItemKey.of(si(FABRICATOR));
        AEItemKey iron = AEItemKey.of(Items.IRON_INGOT);
        ItemStack cell = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("ae2", "item_storage_cell_64k")));
        cell.set(AEComponents.STORAGE_CELL_INV, List.of(new GenericStack(fabricator, 3), new GenericStack(fabricator, 7),
            new GenericStack(iron, 11)));

        // Apply the pre-fix components on the disk form so creating the fixture does not normalize them early.
        CompoundTag saved = (CompoundTag) cell.save(registries);
        var storageId = BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(AEComponents.STORAGE_CELL_INV);
        var entries = saved.getCompound("components").getList(storageId.toString(), Tag.TAG_COMPOUND);
        var oldEntry = entries.getCompound(1);
        h.assertTrue(oldEntry.getString("id").equals(id(FABRICATOR).toString()), "AE2's saved cell did not contain the expected second entry");
        oldEntry.put("components", legacyFabricatorKey(h).getCompound("components"));

        ItemStack loaded = ItemStack.parseOptional(registries, saved);
        var inventory = StorageCells.getCellInventory(loaded, null);
        h.assertTrue(inventory instanceof BasicCellInventory, "AE2 did not load the saved storage cell");
        h.assertTrue(((BasicCellInventory) inventory).getStoredItemTypes() == 2, "The cell counted the fabricators as two storage types");
        var stacks = inventory.getAvailableStacks();
        h.assertTrue(stacks.size() == 2 && stacks.get(fabricator) == 10 && stacks.get(iron) == 11,
            "Loading the cell changed its contents: " + stacks.get(fabricator) + " fabricators, " + stacks.get(iron) + " iron");
        h.assertTrue(inventory.extract(fabricator, 1, Actionable.MODULATE, IActionSource.empty()) == 1,
            "AE2 could not extract a fabricator from the merged storage entry");
        var savedAgain = loaded.get(AEComponents.STORAGE_CELL_INV);
        h.assertTrue(savedAgain.size() == 2 && savedAgain.contains(new GenericStack(fabricator, 9))
            && savedAgain.contains(new GenericStack(iron, 11)), "Saving after extraction did not preserve the merged cell counts");
        h.succeed();
    }

    private static AEItemKey recover(GameTestHelper h, ItemStack fresh) {
        var level = h.getLevel();
        var player = h.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        ItemStack wrench = si("item_tool_wrench");
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
        BlockPos pos = h.absolutePos(AT);
        Direction face = h.getBlockState(AT).getValue(BlockStateProperties.HORIZONTAL_FACING);
        Vec3 hit = Vec3.atCenterOf(pos).relative(face, 0.5);
        player.gameMode.useItemOn(player, level, wrench, InteractionHand.MAIN_HAND, new BlockHitResult(hit, face, pos, false));
        h.assertTrue(h.getBlockState(AT).isAir(), "The SI wrench did not dismantle " + fresh);
        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(1), drop -> drop.getItem().is(fresh.getItem()));
        h.assertTrue(drops.size() == 1, "The SI wrench did not drop a single " + fresh);
        ItemEntity drop = drops.getFirst();
        AEItemKey recovered = AEItemKey.of(drop.getItem());
        drop.discard();
        return recovered;
    }

    private static void assertStrictPatternCrafts(GameTestHelper h, String recipeId, ItemStack[] grid, int slot, AEItemKey recovered) {
        var level = h.getLevel();
        AEItemKey fresh = AEItemKey.of(grid[slot]);
        h.assertTrue(fresh.equals(recovered), "AE2 gave the recovered machine a different storage key: " + recovered);
        var holder = level.getRecipeManager().byKey(id(recipeId)).orElseThrow();
        var recipe = new RecipeHolder<>(holder.id(), (CraftingRecipe) holder.value());
        CraftingInput ingredients = CraftingInput.of(3, 3, List.of(grid));
        h.assertTrue(recipe.value().matches(ingredients, level), "The real recipe did not match " + recipeId);
        ItemStack output = recipe.value().assemble(ingredients, level.registryAccess());
        ItemStack encoded = PatternDetailsHelper.encodeCraftingPattern(recipe, grid, output, false, false);
        var decoded = PatternDetailsHelper.decodePattern(encoded, level);
        h.assertTrue(decoded instanceof AECraftingPattern, "AE2 did not decode the crafting pattern for " + recipeId);
        var pattern = (AECraftingPattern) decoded;
        h.assertTrue(!pattern.canSubstitute() && recovered.equals(pattern.getSparseInputs().get(slot).what())
            && pattern.isItemValid(slot, recovered, level), "The strict pattern did not recognize the recovered machine for " + recipeId);

        var inputs = pattern.getInputs();
        var available = new KeyCounter[inputs.length];
        for (int i = 0; i < inputs.length; i++) {
            var input = inputs[i];
            var key = input.getPossibleInputs()[0].what();
            available[i] = new KeyCounter();
            available[i].add(fresh.equals(key) ? recovered : key, input.getMultiplier());
        }
        var filled = NonNullList.withSize(9, ItemStack.EMPTY);
        pattern.fillCraftingGrid(available, filled::set);
        h.assertTrue(recovered.matches(filled.get(slot)), "AE2 did not put the recovered machine into the pattern's slot for " + recipeId);
        h.assertTrue(ItemStack.matches(output, pattern.assemble(CraftingInput.of(3, 3, filled), level)),
            "AE2 could not assemble " + recipeId + " from the recovered machine");
    }

    private static CompoundTag legacyFabricatorKey(GameTestHelper h) {
        var registries = h.getLevel().registryAccess();
        var fabricator = (AbstractEnergyBlockEntity) h.getBlockEntity(AT);
        CompoundTag legacyData = fabricator.saveCustomOnly(registries);
        // Match the 0.1.11.354 wrench's runtime stripping for processing machines.
        List.of("scex_fe_uncertain_output", "is_power_source", "power_output", "cable_tier", "remote_disabled",
            "progress", "is_working", "scex_item_output_pending", "scex_item_input_pending", "scex_fluid_output_pending",
            "scex_fluid_input_pending", "scex_machine_action_owner").forEach(legacyData::remove);
        legacyData.putLong("energy", fabricator.getEnergyStorageInternal().getAmount());
        legacyData.putString("id", BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(fabricator.getType()).toString());
        ItemStack legacy = si(FABRICATOR);
        legacy.set(DataComponents.BLOCK_ENTITY_DATA, CustomData.of(legacyData));
        CompoundTag saved = (CompoundTag) legacy.save(registries);
        saved.remove("count");
        return saved;
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("mio_icif", path);
    }

    private static ItemStack si(String path) {
        return new ItemStack(BuiltInRegistries.ITEM.get(id(path)));
    }
}
