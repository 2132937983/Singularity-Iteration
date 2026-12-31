package example.sicore;

import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * 0.1.11.295 (performance audit 2, Q1): the metal former, block cutter, centrifuge and washer settle the parallel batch of a
 * tick in one step, as the macerator does, with the same result as one operation at a time: the blade breaks on the cut
 * that wears it through, the washer washes as often as its water allows.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111295GameTests {
    private Round111295GameTests() {}

    private static Object call(Object target, String name, Object... args) { return Round33GameTests.call(target, name, args); }

    private static ItemStack item(String id, int n) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", id)), n);
    }

    private static AbstractProcessingMachineBlockEntity place(GameTestHelper h, BlockPos at, String id, int overclockers) {
        h.setBlock(at, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", id)));
        var m = (AbstractProcessingMachineBlockEntity) h.getBlockEntity(at);
        var items = (IItemHandlerModifiable) m.getItemHandler();
        for (int left = overclockers, slot = m.getUpgradeSlotStart(); left > 0; slot++) {
            int n = Math.min(left, 64);
            items.setStackInSlot(slot, item("upgrade/overclocker_upgrade", n));
            left -= n;
        }
        return m;
    }

    @SuppressWarnings("deprecation")
    private static void fill(AbstractProcessingMachineBlockEntity m) {
        m.getEnergyStorageInternal().setStored(m.getEnergyStorageInternal().getCapacity());
    }

    /** 64 iron plates in one tick, each operation paid at its frozen price (0.1.11.455: less what running on adds). */
    @GameTest(template = "empty", timeoutTicks = 40)
    @SuppressWarnings("deprecation")
    public static void metalFormerBatchMatchesOneAtATime(GameTestHelper h) {
        var m = place(h, new BlockPos(1, 2, 1), "producer/block_metal_former", 64);
        var items = (IItemHandlerModifiable) m.getItemHandler();
        items.setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 64));
        fill(m);
        h.runAfterDelay(2, () -> {
            items.setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 64));
            items.setStackInSlot(2, ItemStack.EMPTY);
            fill(m);
            long before = m.getEnergyStorageInternal().getAmount();
            long perOperation = (long) call(m, "parallelEnergyPerOperation");
            long price = (long) Math.ceil(perOperation / (1 + 0.25 * m.getMomentum()));
            h.runAfterDelay(1, () -> {
                int done = m.getLastTickOperations();
                h.assertTrue(done == 64, "operations " + done);
                h.assertTrue(items.getStackInSlot(0).isEmpty(), "ingots left " + items.getStackInSlot(0));
                h.assertTrue(items.getStackInSlot(2).getCount() == 64, "plates " + items.getStackInSlot(2));
                long used = before - m.getEnergyStorageInternal().getAmount();
                h.assertTrue(Math.abs(used - 64 * price) <= 64 && price <= perOperation && price > perOperation * 0.99,
                    "used " + used + " EU, 64 x " + price + " expected (" + perOperation + " cold)");
                h.succeed();
            });
        });
    }

    /** An iron blade with 2 points left cuts 8 logs (0.25 a cut) in one overclocked tick and breaks on the eighth. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void overclockedCutterBreaksTheBladeOnTheRightCut(GameTestHelper h) {
        var m = place(h, new BlockPos(1, 2, 1), "producer/block_block_cutter", 64);
        var items = (IItemHandlerModifiable) m.getItemHandler();
        ItemStack blade = item("resource/item_iron_cut_blade", 1);
        blade.setDamageValue(blade.getMaxDamage() - 2);
        items.setStackInSlot(1, blade);
        items.setStackInSlot(0, new ItemStack(Items.OAK_LOG, 64));
        h.onEachTick(() -> fill(m));
        h.runAfterDelay(6, () -> {
            h.assertTrue(items.getStackInSlot(1).isEmpty(), "the blade is still there: " + items.getStackInSlot(1));
            h.assertTrue(items.getStackInSlot(0).getCount() == 56, "logs left " + items.getStackInSlot(0).getCount() + " (8 cuts)");
            h.succeed();
        });
    }

    /** Water for 5 washings: an overclocked washer washes 5, keeps the rest of the water and waits for more. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void overclockedWasherWashesAsOftenAsItsWaterAllows(GameTestHelper h) {
        var m = place(h, new BlockPos(1, 2, 1), "producer/block_washer_elc", 64);
        var items = (IItemHandlerModifiable) m.getItemHandler();
        items.setStackInSlot(0, item("resource/item_iron_ore_crushed", 64));
        int need = (int) call(m, "netWaterPerOperation");
        h.assertTrue(need > 0, "water a washing " + need);
        var tank = (IFluidHandler) call(m, "getFluidHandler");
        tank.fill(new FluidStack(Fluids.WATER, need * 5 + need - 1), IFluidHandler.FluidAction.EXECUTE);
        h.onEachTick(() -> fill(m));
        h.runAfterDelay(6, () -> {
            h.assertTrue(items.getStackInSlot(0).getCount() == 59, "ore left " + items.getStackInSlot(0).getCount() + " (5 washings)");
            int left = tank.getFluidInTank(0).getAmount();
            h.assertTrue(left == need - 1, "water left " + left + " of " + (need * 6 - 1) + " (" + need + " a washing)");
            h.assertTrue((int) call(m, "processStatus") == 8,   // no water
                "status " + call(m, "processStatus"));
            h.succeed();
        });
    }
}
