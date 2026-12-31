package example.sicore;

import com.miophas.singularity_iteration.core.runtime.processing.RecipeProbe;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * 0.1.11.300: the input checks of the machines are shared per recipe generation ({@link RecipeProbe}), so a pipe asking for
 * many items in a row no longer scans the recipes on every question; the two lanes of the Induction Furnace keep a memo each.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111300GameTests {
    private Round111300GameTests() {}

    private static Object call(Object target, String name, Object... args) { return Round33GameTests.call(target, name, args); }

    private static ItemStack item(String id, int n) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", id)), n);
    }

    private static BlockEntity place(GameTestHelper h, BlockPos at, String id) {
        h.setBlock(at, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", id)));
        return h.getBlockEntity(at);
    }

    private static IItemHandler outside(GameTestHelper h, BlockPos at) {
        return h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(at), Direction.UP);
    }

    @SuppressWarnings("deprecation")
    private static void fill(BlockEntity be) { call(call(be, "getEnergyStorageInternal"), "setStored", call(call(be, "getEnergyStorageInternal"), "getCapacity")); }

    /** Asked for many items every tick, the furnace answers the same each time and both lanes (different items) keep smelting. */
    @GameTest(template = "empty", timeoutTicks = 120)
    public static void probedInductionKeepsSmeltingBothLanes(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 2, 1);
        BlockEntity furnace = place(h, at, "producer/block_induction_elc");
        var hot = new net.minecraft.nbt.CompoundTag();
        hot.putDouble("induction_temperature", 1600);   // at full heat each lane smelts an item every 10 ticks (0.1.11.455)
        ((com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity) furnace).loadAdditional(hot, h.getLevel().registryAccess());
        var items = (IItemHandlerModifiable) call(furnace, "getItemHandler");
        items.setStackInSlot(0, new ItemStack(Items.RAW_IRON, 64));
        items.setStackInSlot(1, new ItemStack(Items.SAND, 64));
        IItemHandler pipe = outside(h, at);
        List<ItemStack> asked = List.of(new ItemStack(Items.RAW_GOLD, 3), new ItemStack(Items.DIRT, 5), new ItemStack(Items.COBBLESTONE, 1),
            new ItemStack(Items.STICK, 9), new ItemStack(Items.OAK_LOG, 64), new ItemStack(Items.DIAMOND, 2));
        boolean[] want = {true, false, true, false, true, false};
        h.onEachTick(() -> {
            fill(furnace);
            for (int i = 0; i < asked.size(); i++)
                for (int slot = 0; slot < 2; slot++)
                    if (pipe.isItemValid(slot, asked.get(i)) != want[i]) h.fail(asked.get(i) + " in slot " + slot + " should be " + want[i]);
        });
        h.runAfterDelay(60, () -> {
            h.assertTrue(items.getStackInSlot(3).is(Items.IRON_INGOT), "lane 1 made " + items.getStackInSlot(3));
            h.assertTrue(items.getStackInSlot(4).is(Items.GLASS), "lane 2 made " + items.getStackInSlot(4));
            h.succeed();
        });
    }

    /** One item at a time is accepted where a recipe takes it, whatever the count (a pipe inserts what it has). */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void inputChecksIgnoreTheCount(GameTestHelper h) {
        place(h, new BlockPos(1, 2, 1), "producer/block_washer_elc");
        place(h, new BlockPos(3, 2, 1), "producer/block_powder_elc");
        place(h, new BlockPos(5, 2, 1), "producer/block_furnace_elc");
        h.runAfterDelay(2, () -> {
            h.assertTrue(outside(h, new BlockPos(1, 2, 1)).isItemValid(0, item("resource/item_iron_ore_crushed", 1)), "the washer takes one crushed ore");
            h.assertTrue(!outside(h, new BlockPos(1, 2, 1)).isItemValid(0, new ItemStack(Items.DIRT, 1)), "the washer takes no dirt");
            h.assertTrue(outside(h, new BlockPos(3, 2, 1)).isItemValid(0, new ItemStack(Items.COBBLESTONE, 1)), "the macerator takes one cobblestone");
            h.assertTrue(outside(h, new BlockPos(5, 2, 1)).isItemValid(0, new ItemStack(Items.RAW_COPPER, 1)), "the furnace takes one raw copper");
            h.assertTrue(!outside(h, new BlockPos(5, 2, 1)).isItemValid(0, new ItemStack(Items.STICK, 1)), "the furnace takes no stick");
            h.succeed();
        });
    }

    /** An answer is kept until the recipes change (replaceRecipes or /reload starts a new generation). */
    @GameTest(template = "empty", timeoutTicks = 5)
    public static void answersStartAgainWithNewRecipes(GameTestHelper h) {
        var level = h.getLevel();
        Object kind = new Object();
        ItemStack stack = new ItemStack(Items.DIRT, 7);
        h.assertTrue(RecipeProbe.test(level, kind, stack, (l, s) -> s.getCount() == RecipeProbe.COUNT), "asked with 64 items");
        h.assertTrue(RecipeProbe.test(level, kind, new ItemStack(Items.DIRT, 1), (l, s) -> false), "kept for the same item, any count");
        h.assertTrue(!RecipeProbe.test(level, kind, new ItemStack(Items.STONE, 1), (l, s) -> false), "another item is asked anew");
        var manager = level.getRecipeManager();
        manager.replaceRecipes(List.copyOf(manager.getRecipes()));
        h.assertTrue(!RecipeProbe.test(level, kind, stack, (l, s) -> false), "new recipes: asked anew");
        h.succeed();
    }
}
