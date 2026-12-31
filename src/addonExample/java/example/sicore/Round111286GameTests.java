package example.sicore;

import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import java.util.ArrayList;
import java.util.List;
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
 * 0.1.11.286 (overclock parallel): past one operation a tick, a processing machine runs the exact number of operations a
 * tick (the fraction carried, at most 64), pays each one, drops what it cannot do instead of saving it up, and no longer
 * stops when its per-tick draw outgrows its buffer. (The mod's common classes by reflection: addon examples do not compile
 * against them.)
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111286GameTests {
    private Round111286GameTests() {}

    private static Object call(Object target, String name, Object... args) { return Round33GameTests.call(target, name, args); }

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

    private static ItemStack item(String id, int n) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", id)), n);
    }

    @SuppressWarnings("deprecation")
    private static void fill(AbstractProcessingMachineBlockEntity m) {
        m.getEnergyStorageInternal().setStored(m.getEnergyStorageInternal().getCapacity());
    }

    /** Feeds {@code m} (input slot 0, output slot {@code out}) and keeps it charged; records the operations of each tick. */
    private static List<Integer> run(GameTestHelper h, AbstractProcessingMachineBlockEntity m, int out, int ticks, Runnable done) {
        var items = (IItemHandlerModifiable) m.getItemHandler();
        List<Integer> seen = new ArrayList<>();
        int[] tick = {0};
        h.onEachTick(() -> {
            int now = ++tick[0];
            if (now > 1) seen.add(64 - items.getStackInSlot(0).getCount());
            items.setStackInSlot(0, new ItemStack(Items.COBBLESTONE, 64));
            items.setStackInSlot(out, ItemStack.EMPTY);
            fill(m);
            if (now == ticks) done.run();
        });
        return seen;
    }

    /**
     * A recycler between two and three operations a tick: over 40 ticks the count follows the exact speed (fraction carried).
     * 0.1.11.455: running on adds up to a quarter of the momentum it has reached (about 4 % after 50 ticks).
     */
    @GameTest(template = "empty", timeoutTicks = 80)
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void fractionalSpeedIsCarried(GameTestHelper h) {
        var m = place(h, new BlockPos(1, 2, 1), "producer/block_recycler_elc", 12);
        List<Integer>[] seen = new List[1];
        seen[0] = run(h, m, 2, 50, () -> {
            double rate = m.operationsPerTick();
            h.assertTrue(rate > 1 && rate < 64, "rate " + rate);
            List<Integer> tail = seen[0].subList(8, 48);
            int total = tail.stream().mapToInt(Integer::intValue).sum();
            double warm = 1 + 0.25 * m.getMomentum();
            h.assertTrue(warm > 1.02 && warm < 1.06, "momentum after 50 ticks: x" + warm);
            h.assertTrue(total >= rate * 40 - 1 && total <= rate * 40 * warm + 1, "40 ticks at " + rate + "/t, x" + warm + " at the end, gave " + total + ": " + tail);
            int lo = (int) Math.floor(rate), hi = (int) Math.ceil(rate * warm);
            h.assertTrue(tail.stream().allMatch(n -> n == lo || n == hi), "each tick " + lo + " or " + hi + ": " + tail);
            h.succeed();
        });
    }

    /**
     * Each parallel operation pays its share of the tick's draw: one tick of 64 takes 64 times the energy of one. 0.1.11.455: at 64 a
     * tick what running on adds shows in the price: one operation costs its energy over 1 + 25 % of the momentum.
     */
    @GameTest(template = "empty", timeoutTicks = 40)
    @SuppressWarnings("deprecation")
    public static void eachOperationPaysItsShare(GameTestHelper h) {
        var m = place(h, new BlockPos(1, 2, 1), "producer/block_powder_elc", 32);
        var items = (IItemHandlerModifiable) m.getItemHandler();
        items.setStackInSlot(0, new ItemStack(Items.COBBLESTONE, 64));
        fill(m);
        h.runAfterDelay(1, () -> {
            items.setStackInSlot(0, new ItemStack(Items.COBBLESTONE, 64));
            items.setStackInSlot(2, ItemStack.EMPTY);
            fill(m);
            long before = m.getEnergyStorageInternal().getAmount();
            long perOperation = (long) call(m, "parallelEnergyPerOperation");
            long price = (long) Math.ceil(perOperation / (1 + 0.25 * m.getMomentum()));
            h.runAfterDelay(1, () -> {
                long used = before - m.getEnergyStorageInternal().getAmount();
                h.assertTrue(m.getLastTickOperations() == 64, "operations " + m.getLastTickOperations());
                h.assertTrue(Math.abs(used - 64 * price) <= 64 && price <= perOperation && price > perOperation * 0.99,
                    "used " + used + " EU, 64 x " + price + " expected (" + perOperation + " cold)");
                h.assertTrue(perOperation < m.getEffectiveEnergyPerTick(), "one operation costs less than the tick's draw");
                h.succeed();
            });
        });
    }

    /** A full output stops the batch; the operations it could not do are not saved up for later. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void blockedOperationsAreDropped(GameTestHelper h) {
        var m = place(h, new BlockPos(1, 2, 1), "producer/block_powder_elc", 18);
        var items = (IItemHandlerModifiable) m.getItemHandler();
        List<Integer> seen = new ArrayList<>();
        int[] tick = {0};
        h.onEachTick(() -> {
            int now = ++tick[0];
            if (now > 1) seen.add(64 - items.getStackInSlot(0).getCount());
            items.setStackInSlot(0, new ItemStack(Items.COBBLESTONE, 64));
            // ticks 10..19: the output is full; then it is emptied every tick again
            items.setStackInSlot(2, now >= 10 && now < 20 ? new ItemStack(Items.GRAVEL, 64) : ItemStack.EMPTY);
            fill(m);
            if (now == 30) {
                double rate = m.operationsPerTick();
                h.assertTrue(rate > 1, "parallel at 18 overclockers: " + rate);
                h.assertTrue(seen.subList(10, 18).stream().allMatch(n -> n == 0), "blocked ticks: " + seen);
                h.assertTrue(seen.get(19) <= Math.ceil(rate), "first tick after the block: " + seen.get(19) + " at " + rate + "/t");
                h.succeed();
            }
        });
    }

    /** 64 cobblestone through a recycler in one tick: the counted yield gives exactly 8 scrap, as one at a time would. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void recyclerBatchCountsTheYield(GameTestHelper h) {
        var m = place(h, new BlockPos(1, 2, 1), "producer/block_recycler_elc", 32);
        var items = (IItemHandlerModifiable) m.getItemHandler();
        h.runAfterDelay(1, () -> {
            items.setStackInSlot(0, new ItemStack(Items.COBBLESTONE, 64));
            fill(m);
            h.runAfterDelay(1, () -> {
                h.assertTrue(items.getStackInSlot(0).isEmpty(), "left: " + items.getStackInSlot(0));
                h.assertTrue(items.getStackInSlot(2).getCount() == 8, "scrap: " + items.getStackInSlot(2));
                h.assertTrue(Math.abs((double) call(m, "yieldCarry")) < 1e-9, "carry " + call(m, "yieldCarry"));
                h.succeed();
            });
        });
    }

    /**
     * 0.1.11.455: an electric furnace with 32 overclockers smelts 64 a tick from cold on, and its lining heats meanwhile (it heated for
     * 100 ticks first and smelted nothing in them).
     */
    @GameTest(template = "empty", timeoutTicks = 180)
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void coldFurnaceRunsParallelAtOnce(GameTestHelper h) {
        var m = place(h, new BlockPos(1, 2, 1), "producer/block_furnace_elc", 32);
        List<Integer>[] seen = new List[1];
        seen[0] = run(h, m, 2, 130, () -> {
            List<Integer> s = seen[0];
            h.assertTrue(s.get(2) == 64, "cold furnace: " + s.subList(0, 10));
            h.assertTrue(s.get(s.size() - 1) == 64 && m.runsParallel(), "hot furnace: " + s.subList(s.size() - 10, s.size()));
            h.assertTrue((double) call(m, "temperature") > 1000, "the lining after 130 ticks of work: " + call(m, "temperature") + " °C");
            h.succeed();
        });
    }

    /** One ejector upgrade keeps up with a parallel macerator: about 64 gravel a tick reach the chest beside it. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void ejectorKeepsUpWithParallel(GameTestHelper h) {
        var m = place(h, new BlockPos(1, 2, 1), "producer/block_powder_elc", 32);
        var items = (IItemHandlerModifiable) m.getItemHandler();
        items.setStackInSlot(m.getUpgradeSlotStart() + 1, item("upgrade/ejector_upgrade", 1));
        h.setBlock(new BlockPos(2, 2, 1), net.minecraft.world.level.block.Blocks.CHEST);
        int[] tick = {0};
        h.onEachTick(() -> {
            int now = ++tick[0];
            items.setStackInSlot(0, new ItemStack(Items.COBBLESTONE, 64));
            fill(m);
            if (now == 20) {
                var chest = (net.minecraft.world.Container) h.getBlockEntity(new BlockPos(2, 2, 1));
                int gravel = 0;
                for (int i = 0; i < chest.getContainerSize(); i++) gravel += chest.getItem(i).getCount();
                h.assertTrue(gravel >= 15 * 64, "gravel in the chest after 20 ticks: " + gravel);
                h.succeed();
            }
        });
    }

    /** A macerator with 32 overclockers, fed and emptied every tick: 64 operations on every tick, none skipped. */
    @GameTest(template = "empty", timeoutTicks = 80)
    public static void fedMaceratorRuns64EveryTick(GameTestHelper h) {
        var m = place(h, new BlockPos(1, 2, 1), "producer/block_powder_elc", 32);
        var items = (IItemHandlerModifiable) m.getItemHandler();
        List<Integer> seen = new ArrayList<>();
        int[] tick = {0};
        h.onEachTick(() -> {
            int now = ++tick[0];
            if (now > 1) seen.add(64 - items.getStackInSlot(0).getCount());
            items.setStackInSlot(0, new ItemStack(Items.COBBLESTONE, 64));
            items.setStackInSlot(2, ItemStack.EMPTY);
            fill(m);
            if (now == 60) {
                List<Integer> tail = seen.subList(5, seen.size());
                h.assertTrue(tail.stream().allMatch(n -> n == 64), "operations per tick: " + seen);
                h.assertTrue(m.runsParallel() && m.getLastTickOperations() == 64, "last tick: " + m.getLastTickOperations());
                h.succeed();
            }
        });
    }
}
