package example.sicore;

import static example.sicore.Round33GameTests.call;
import static example.sicore.Round33GameTests.common;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * 0.1.11.258: what may not be copied is refused by the machines (a cell of 1000 mB UU-matter cost 100 mB). The prices themselves
 * are tested in UuPriceGameTests.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111258GameTests {
    private Round111258GameTests() {}

    private static ItemStack si(String path) {
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", path));
        if (item == Items.AIR) throw new AssertionError("no item " + path);
        return item.getDefaultInstance();
    }

    /** The reason that the screen of the scanner shows. */
    private static String reason(GameTestHelper h, BlockEntity scanner) {
        Object view = call(common("processing.scanner.ScannerDetails"), "of", h.getLevel().getServer(), call(scanner, "viewedItem"));
        return call(call(view, "detail"), "kind").toString();
    }

    /** The real machines: the scanner refuses, and an old crystal does nothing in the replicator. */
    @GameTest(template = "empty", batch = "round111258_machines", timeoutTicks = 200)
    public static void theMachinesRefuseAUuMatterCell(GameTestHelper h) {
        BlockPos scannerAt = new BlockPos(1, 1, 1), replicatorAt = new BlockPos(3, 1, 1);
        h.setBlock(scannerAt, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "producer/block_scanner_elc")));
        h.setBlock(replicatorAt, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "producer/block_replicator_elc")));
        BlockEntity scanner = h.getBlockEntity(scannerAt), replicator = h.getBlockEntity(replicatorAt);
        IItemHandlerModifiable scanned = (IItemHandlerModifiable) call(scanner, "getItemHandler"), copied = (IItemHandlerModifiable) call(replicator, "getItemHandler");
        ItemStack cell = si("cell/item_cell_uumatter"), crystal = si("resource/item_crystal_memory");
        h.assertTrue(scanned.insertItem(0, cell.copy(), false).isEmpty(), "the scanner did not take the cell");
        h.assertTrue((Boolean) call(crystal.getItem(), "tryStoreData", crystal, cell, 0.1, 844_800L), "the crystal refused the cell");
        copied.setStackInSlot(2, crystal);
        FluidTank tank = (FluidTank) call(replicator, "getUuMatterTank");
        tank.fill(new FluidStack(BuiltInRegistries.FLUID.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "uumatter")), 1000), IFluidHandler.FluidAction.EXECUTE);
        call(replicator, "generateOnce");
        h.onEachTick(() -> {
            call(call(scanner, "getEnergyStorageInternal"), "setStored", 100_000L);
            call(call(replicator, "getEnergyStorageInternal"), "setStored", 1_000_000L);
        });
        h.runAfterDelay(60, () -> {
            h.assertTrue(call(scanner, "getScanState").toString().equals("FAILED") && (int) call(scanner, "getPercentageDone") == 0, "scan: " + call(scanner, "getScanState"));
            h.assertTrue(reason(h, scanner).equals("HOLDS_FLUID"), "the screen does not say that it holds a fluid");
            h.assertTrue(tank.getFluidAmount() == 1000 && (Double) call(replicator, "getProcessedUuBuckets") == 0 && copied.getStackInSlot(3).isEmpty(), "the replicator copies the cell");
            h.assertTrue(scanned.getStackInSlot(0).is(cell.getItem()), "the cell is gone");
            scanned.setStackInSlot(0, ItemStack.EMPTY);
            h.assertTrue(scanned.insertItem(0, si("generator/block_steam_turbine_rotor_netherite"), false).isEmpty(), "the scanner did not take the rotor");
        });
        h.runAfterDelay(80, () -> {
            h.assertTrue(call(scanner, "getScanState").toString().equals("FAILED")
                && reason(h, scanner).equals("UNREADABLE"), "the screen does not say that it cannot read the recipe");
            h.succeed();
        });
    }
}
