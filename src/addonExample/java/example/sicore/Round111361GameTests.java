package example.sicore;

import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * 0.1.11.361 (structure review, group 3, batch 2): the electric blast furnace and the advanced metal former overclocked.
 * From 8 overclockers one tick of the blast furnace cost more than its buffer held and it never worked again (0.1.11.455: at 1.5
 * times the power each and 25 ticks a smelting that begins at 10, where it runs several a tick); past one
 * operation a tick neither ran more than one. Now the buffer holds a working tick, both run the tick's operations in one
 * batch, and their lamp goes off 20 ticks after the work, as the other machines' (it flickered around every operation).
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111361GameTests {
    private Round111361GameTests() {}

    private static final BlockPos AT = new BlockPos(1, 2, 1);

    private static AbstractProcessingMachineBlockEntity machine(GameTestHelper h, String path, int overclockers) {
        h.setBlock(AT, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", path)));
        var m = (AbstractProcessingMachineBlockEntity) h.getBlockEntity(AT);
        var oc = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "upgrade/overclocker_upgrade"));
        if (overclockers > 0) items(m).setStackInSlot(m.getUpgradeSlotStart(), new ItemStack(oc, overclockers));
        return m;
    }

    @SuppressWarnings("deprecation")
    private static void fill(AbstractProcessingMachineBlockEntity m) {
        var storage = ((AbstractEnergyBlockEntity) m).getEnergyStorageInternal();
        storage.setStored(storage.getCapacity());
    }

    private static IItemHandlerModifiable items(AbstractProcessingMachineBlockEntity m) {
        return (IItemHandlerModifiable) m.getItemHandler();
    }

    private static int in(AbstractProcessingMachineBlockEntity m) { return ((int[]) Round33GameTests.call(m, "getInputSlots"))[0]; }

    private static int out(AbstractProcessingMachineBlockEntity m) { return ((int[]) Round33GameTests.call(m, "getOutputSlots"))[0]; }

    private static boolean lit(AbstractProcessingMachineBlockEntity m) {
        var state = m.getBlockState();
        for (var p : state.getProperties())
            if (p instanceof BooleanProperty b && "lit".equals(b.getName())) return state.getValue(b);
        throw new AssertionError("no lit property on " + state);
    }

    private static void check(GameTestHelper h, boolean ok, String what) {
        if (!ok) h.fail(what);
    }

    /** 8 overclockers (0.1.11.455: one tick 205,000 EU, 1.44 ticks a smelting): it smelts about 40 in 60 ticks, one ingot for each ore. */
    @GameTest(template = "empty", timeoutTicks = 80)
    public static void aBlastFurnaceWithEightOverclockersStillSmelts(GameTestHelper h) {
        var m = machine(h, "producer/block_blast_furnace_elc", 8);
        items(m).setStackInSlot(in(m), new ItemStack(Items.DEEPSLATE_IRON_ORE, 64));
        h.onEachTick(() -> fill(m));
        h.runAfterDelay(60, () -> {
            int left = items(m).getStackInSlot(in(m)).getCount();
            ItemStack made = items(m).getStackInSlot(out(m));
            check(h, made.getCount() >= 38, "smelted only " + made + " in 60 ticks");
            check(h, made.getCount() == 64 - left, "ore used " + (64 - left) + ", ingots " + made.getCount());
            h.succeed();
        });
    }

    /** 10 overclockers: one tick of its operations (621,000 EU) costs more than the stock buffer of 320,000; it still smelts, 1.4 a tick. */
    @GameTest(template = "empty", timeoutTicks = 80)
    public static void aTickDearerThanTheStockBufferStillRuns(GameTestHelper h) {
        var m = machine(h, "producer/block_blast_furnace_elc", 10);
        items(m).setStackInSlot(in(m), new ItemStack(Items.DEEPSLATE_IRON_ORE, 64));
        h.onEachTick(() -> fill(m));
        h.runAfterDelay(60, () -> {
            long capacity = ((AbstractEnergyBlockEntity) m).getEnergyStorageInternal().getCapacity();
            check(h, m.runsParallel() && capacity > 320_000, "10 overclockers: parallel " + m.runsParallel() + ", buffer " + capacity);
            check(h, items(m).getStackInSlot(in(m)).isEmpty() && items(m).getStackInSlot(out(m)).getCount() == 64,
                "after 60 ticks " + items(m).getStackInSlot(in(m)) + " left, made " + items(m).getStackInSlot(out(m)));
            h.succeed();
        });
    }

    /** 32 overclockers: a stack of ore goes through in a tick or two, as an overclocked electric furnace's. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void anOverclockedBlastFurnaceSmeltsABatchATick(GameTestHelper h) {
        var m = machine(h, "producer/block_blast_furnace_elc", 32);
        items(m).setStackInSlot(in(m), new ItemStack(Items.DEEPSLATE_IRON_ORE, 64));
        h.onEachTick(() -> fill(m));
        h.runAfterDelay(6, () -> {
            check(h, m.runsParallel(), "not in parallel mode");
            check(h, items(m).getStackInSlot(in(m)).isEmpty(), "ore left: " + items(m).getStackInSlot(in(m)));
            check(h, items(m).getStackInSlot(out(m)).getCount() == 64, "ingots: " + items(m).getStackInSlot(out(m)));
            h.succeed();
        });
    }

    /** 32 overclockers: the advanced metal former rolls a stack of iron in a tick or two. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void anOverclockedAdvancedFormerFormsABatchATick(GameTestHelper h) {
        var m = machine(h, "producer/block_metal_former_advanced", 32);
        items(m).setStackInSlot(in(m), new ItemStack(Items.IRON_INGOT, 64));
        h.onEachTick(() -> fill(m));
        h.runAfterDelay(6, () -> {
            ItemStack made = items(m).getStackInSlot(out(m));
            check(h, m.runsParallel(), "not in parallel mode");
            check(h, items(m).getStackInSlot(in(m)).isEmpty(), "iron left: " + items(m).getStackInSlot(in(m)));
            check(h, !made.isEmpty() && !made.is(Items.IRON_INGOT), "made: " + made);
            h.succeed();
        });
    }

    /** The lamp stays on between operations and goes off about 20 ticks after the last one. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theBlastFurnaceLampGoesOffAfterAWhile(GameTestHelper h) {
        var m = machine(h, "producer/block_blast_furnace_elc", 4);
        items(m).setStackInSlot(in(m), new ItemStack(Items.DEEPSLATE_IRON_ORE, 3));
        int[] tick = {0}, done = {-1};
        boolean[] dark = {false};
        h.onEachTick(() -> {
            int now = tick[0]++;
            fill(m);
            int made = items(m).getStackInSlot(out(m)).getCount();
            if (done[0] < 0) {
                if (made > 0 && !lit(m)) dark[0] = true;
                if (made == 3) done[0] = now;
                return;
            }
            if (now == done[0] + 5) check(h, lit(m), "dark 5 ticks after the work");
            if (now == done[0] + 30) {
                check(h, !dark[0], "the lamp went off between operations");
                check(h, !lit(m), "still lit 30 ticks after the work");
                h.succeed();
            }
        });
    }
}
