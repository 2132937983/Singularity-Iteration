package sitest.content;

import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_blast_furnace_advanced;
import com.miophas.singularity_iteration.common.recipe.blast_furnace.mio_icif_BlastFurnaceRecipe;
import com.miophas.singularity_iteration.common.recipe.mio_icif_ModRecipes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.375: the advanced blast furnace checks and fills its two outputs through the shared slot rules (item and
 * components, slot limit). Before, it compared the item only, so the steel was added to a renamed stack and took its name.
 */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class BlastFurnaceOutputGameTests {
    private BlastFurnaceOutputGameTests() {}

    /** A hot furnace with air, a full input for {@code recipe} and one tick of work left. */
    private static mio_icif_blast_furnace_advanced ready(GameTestHelper h, BlockPos at, mio_icif_BlastFurnaceRecipe recipe) {
        h.setBlock(at, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "producer/block_blast_furnace_advanced")));
        var furnace = (mio_icif_blast_furnace_advanced) h.getBlockEntity(at);
        furnace.getHeatStorageCapability(null).setHeat(mio_icif_blast_furnace_advanced.HEAT_STORAGE_CAPACITY);
        furnace.getAirTank().fill(new FluidStack(mio_icif_fluids.AIR.get(), 100_000), IFluidHandler.FluidAction.EXECUTE);
        ItemStack input = recipe.getIngredient().getItems()[0].copyWithCount(recipe.getIngredientCount());
        furnace.getItemHandler().setStackInSlot(mio_icif_blast_furnace_advanced.INPUT_SLOT, input);
        var saved = furnace.saveWithoutMetadata(h.getLevel().registryAccess());
        saved.putInt("progress", recipe.getDuration() - 1);
        furnace.loadWithComponents(saved, h.getLevel().registryAccess());
        return furnace;
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void aRenamedOutputBlocksTheAdvancedBlastFurnace(GameTestHelper h) {
        var recipe = h.getLevel().getRecipeManager().getAllRecipesFor(mio_icif_ModRecipes.BLAST_FURNACE_TYPE.get()).stream()
            .map(holder -> holder.value()).filter(r -> !r.getResult().isEmpty() && r.getResult().getMaxStackSize() > r.getResult().getCount())
            .findFirst().orElseThrow();
        ItemStack result = recipe.getResult(), secondary = recipe.getSecondaryResult();

        var blocked = ready(h, new BlockPos(1, 2, 1), recipe);
        ItemStack named = result.copy();
        named.set(DataComponents.CUSTOM_NAME, Component.literal("other components"));
        blocked.getItemHandler().setStackInSlot(mio_icif_blast_furnace_advanced.OUTPUT_SLOT_1, named.copy());
        ItemStack blockedInput = blocked.getItemHandler().getStackInSlot(mio_icif_blast_furnace_advanced.INPUT_SLOT).copy();

        var open = ready(h, new BlockPos(4, 2, 1), recipe);
        int openInput = open.getItemHandler().getStackInSlot(mio_icif_blast_furnace_advanced.INPUT_SLOT).getCount();

        h.runAfterDelay(5, () -> {
            var items = blocked.getItemHandler();
            h.assertTrue(ItemStack.matches(items.getStackInSlot(mio_icif_blast_furnace_advanced.OUTPUT_SLOT_1), named),
                "the renamed output changed: " + items.getStackInSlot(mio_icif_blast_furnace_advanced.OUTPUT_SLOT_1)
                    + " " + items.getStackInSlot(mio_icif_blast_furnace_advanced.OUTPUT_SLOT_1).get(DataComponents.CUSTOM_NAME));
            h.assertTrue(ItemStack.matches(items.getStackInSlot(mio_icif_blast_furnace_advanced.INPUT_SLOT), blockedInput), "the blocked furnace took its input");
            h.assertTrue(items.getStackInSlot(mio_icif_blast_furnace_advanced.OUTPUT_SLOT_2).isEmpty(), "the blocked furnace gave a by-product");

            var done = open.getItemHandler();
            h.assertTrue(ItemStack.matches(done.getStackInSlot(mio_icif_blast_furnace_advanced.OUTPUT_SLOT_1), result),
                "the open furnace gave " + done.getStackInSlot(mio_icif_blast_furnace_advanced.OUTPUT_SLOT_1) + ", expected " + result);
            h.assertTrue(secondary.isEmpty() || ItemStack.matches(done.getStackInSlot(mio_icif_blast_furnace_advanced.OUTPUT_SLOT_2), secondary),
                "the by-product is " + done.getStackInSlot(mio_icif_blast_furnace_advanced.OUTPUT_SLOT_2));
            h.assertTrue(done.getStackInSlot(mio_icif_blast_furnace_advanced.INPUT_SLOT).getCount() == openInput - recipe.getIngredientCount(),
                "the open furnace took " + (openInput - done.getStackInSlot(mio_icif_blast_furnace_advanced.INPUT_SLOT).getCount()));
            h.succeed();
        });
    }
}
