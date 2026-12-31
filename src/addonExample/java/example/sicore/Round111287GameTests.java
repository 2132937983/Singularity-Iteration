package example.sicore;

import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * 0.1.11.287: past one operation a tick the energy of an operation stops rising: further overclockers only add operations
 * at the energy of a tick-long one, and past 64 a tick they change nothing. (Common classes by reflection.)
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111287GameTests {
    private Round111287GameTests() {}

    private static Object call(Object target, String name, Object... args) { return Round33GameTests.call(target, name, args); }

    private static AbstractProcessingMachineBlockEntity macerator(GameTestHelper h, int x, int overclockers) {
        BlockPos at = new BlockPos(x, 2, 1);
        h.setBlock(at, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "producer/block_powder_elc")));
        var m = (AbstractProcessingMachineBlockEntity) h.getBlockEntity(at);
        var items = (IItemHandlerModifiable) m.getItemHandler();
        items.setStackInSlot(m.getUpgradeSlotStart(), new ItemStack(
            BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "upgrade/overclocker_upgrade")), overclockers));
        items.setStackInSlot(0, new ItemStack(Items.IRON_ORE, 64));
        return m;
    }

    /** 20, 28 and 40 overclockers: one parallel operation costs the same; 28 and 40 (both at 64 a tick) draw the same. */
    @GameTest(template = "empty", timeoutTicks = 30)
    public static void energyOfAnOperationStopsRisingPastOneTick(GameTestHelper h) {
        var a = macerator(h, 1, 20);
        var b = macerator(h, 3, 28);
        var c = macerator(h, 5, 40);
        var one = macerator(h, 7, 0);
        h.succeedWhen(() -> {   // 0.1.11.383: the machines may tick a little later than the second tick on a busy server
            h.assertTrue(a.runsParallel() && b.runsParallel() && c.runsParallel(), "all three parallel");
            long ea = (long) call(a, "parallelEnergyPerOperation"), eb = (long) call(b, "parallelEnergyPerOperation"),
                ec = (long) call(c, "parallelEnergyPerOperation");
            h.assertTrue(Math.abs(ea - eb) <= 1 && Math.abs(eb - ec) <= 1, "per operation " + ea + " / " + eb + " / " + ec);
            // the energy of a tick-long operation: the unclocked operation's energy x 1.05^n1 (0.1.11.455: 1.5 x 0.7; 1.12 before) with 0.7^n1 = 1 / base ticks
            double base = one.baseOperationTicks(), n1 = Math.log(1 / base) / Math.log(0.7);
            double expected = one.baseEnergyPerTick() * base * Math.pow(1.05, n1);
            h.assertTrue(Math.abs(eb - expected) / expected < 0.01, "per operation " + eb + ", a tick-long operation " + expected);
            h.assertTrue(b.getDisplayedEnergyPerTick() == c.getDisplayedEnergyPerTick(),
                "draw at 64 a tick: " + b.getDisplayedEnergyPerTick() + " / " + c.getDisplayedEnergyPerTick());
            h.assertTrue(b.getDisplayedEnergyPerTick() == 64 * eb, "draw " + b.getDisplayedEnergyPerTick() + " = 64 x " + eb);
        });
    }
}
