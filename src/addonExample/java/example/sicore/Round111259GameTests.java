package example.sicore;

import static example.sicore.Round33GameTests.call;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.259: scrap alone makes no UU-matter. The prices of what the machines make are tested in UuPriceGameTests.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111259GameTests {
    private Round111259GameTests() {}

    private static ItemStack si(String path) {
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", path));
        if (item == Items.AIR) throw new AssertionError("no item " + path);
        return item.getDefaultInstance();
    }

    /** Plain scrap saves 100,000 EU of a millibucket at most (the module's buffer), so scrap alone makes no UU-matter. */
    @GameTest(template = "reactor_loop", batch = "round111259_scrap", timeoutTicks = 200)
    public static void scrapAloneMakesNoUuMatter(GameTestHelper h) {
        BlockPos core = new BlockPos(5, 4, 5);
        for (Direction side : Direction.Plane.HORIZONTAL) h.setBlock(core.relative(side), block("producer/block_large_fabricator_input_iv"));
        h.setBlock(core.above(), block("producer/block_large_fabricator_tank"));
        h.setBlock(core.below(), block("producer/block_large_fabricator_scrap"));
        h.setBlock(core, block("producer/block_large_fabricator_core"));
        BlockEntity coreBlock = h.getBlockEntity(core), scrap = h.getBlockEntity(core.below()), tank = h.getBlockEntity(core.above());
        var slot = (net.neoforged.neoforge.items.IItemHandler) call(scrap, "getItemHandler");
        h.assertTrue(slot.insertItem(0, si("normal/item_scrap").copyWithCount(16), false).isEmpty(), "the module did not take the scrap");
        h.runAfterDelay(120, () -> {
            h.assertTrue((Boolean) call(coreBlock, "isStructureComplete"), "the structure did not form");
            h.assertTrue(((Number) call(scrap, "getScrapValue")).longValue() == 100_000 && slot.getStackInSlot(0).getCount() == 14, "buffered " + call(scrap, "getScrapValue"));
            h.assertTrue(((FluidTank) call(coreBlock, "getUuMatterTank")).isEmpty() && ((FluidTank) call(tank, "getUuMatterTank")).isEmpty(), "UU-matter without any power");
            h.succeed();
        });
    }

    private static Block block(String path) { return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", path)); }
}
