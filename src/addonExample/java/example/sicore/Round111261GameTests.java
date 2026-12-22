package example.sicore;

import static example.sicore.Round33GameTests.call;
import static example.sicore.Round33GameTests.common;

import com.miophas.singularity_iteration.core.runtime.uu.UuQuoteBook;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * 0.1.11.261: overclockers make the Replicator faster (1 / 0.7^n, at most 16 times) without changing what a copy costs; its
 * status names redstone; the Scanner takes no EU for an item that the price table forbids.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111261GameTests {
    private Round111261GameTests() {}

    private static final long FULL = 2_000_000L;

    private static ItemStack si(String path) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", path)));
    }

    private static IItemHandlerModifiable slots(BlockEntity machine) { return (IItemHandlerModifiable) call(machine, "getItemHandler"); }
    private static long stored(BlockEntity machine) { return ((Number) call(call(machine, "getEnergyStorageInternal"), "getAmount")).longValue(); }
    private static void store(BlockEntity machine, long eu) { call(call(machine, "getEnergyStorageInternal"), "setStored", eu); }
    private static double processed(BlockEntity machine) { return (Double) call(machine, "getProcessedUuBuckets"); }
    private static long completed(BlockEntity machine) { return (Long) call(machine, "getTotalProcessed"); }
    private static FluidTank tank(BlockEntity machine) { return (FluidTank) call(machine, "getUuMatterTank"); }

    private static BlockEntity place(GameTestHelper h, BlockPos at, String path) {
        h.setBlock(at, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", path)));
        return h.getBlockEntity(at);
    }

    private static void fill(BlockEntity machine, int mb) {
        tank(machine).fill(new FluidStack(BuiltInRegistries.FLUID.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "uumatter")), mb), IFluidHandler.FluidAction.EXECUTE);
    }

    /** A replicator with {@code overclockers}, EU, UU-matter and the pattern of {@code item}; it stands still. */
    private static BlockEntity replicator(GameTestHelper h, BlockPos at, Wanted item, int overclockers, int mb) {
        BlockEntity machine = place(h, at, "producer/block_replicator_elc");
        var quote = UuQuoteBook.quote(h.getLevel().getServer(), item.stack());
        ItemStack crystal = si("resource/item_crystal_memory");
        h.assertTrue((Boolean) call(crystal.getItem(), "tryStoreData", crystal, item.stack(), quote.buckets(), 844_800L), "the crystal refused " + item);
        slots(machine).setStackInSlot(2, crystal);
        if (overclockers > 0) h.assertTrue(slots(machine).insertItem(5, si("upgrade/overclocker_upgrade").copyWithCount(overclockers), false).isEmpty(), "no room for overclockers");
        fill(machine, mb);
        store(machine, FULL);
        return machine;
    }

    private record Wanted(ItemStack stack) {}

    /** A diamond is 24.1 mB: 242 steps and 123,904 EU, at any speed. */
    @GameTest(template = "empty", batch = "round111261_speed", timeoutTicks = 400)
    public static void overclockersMakeItFasterForTheSamePrice(GameTestHelper h) {
        Wanted diamond = new Wanted(new ItemStack(Items.DIAMOND));
        double price = UuQuoteBook.quote(h.getLevel().getServer(), diamond.stack()).buckets();
        long eu = (long) call(common("processing.UuCopyCost"), "eu", price, -1L);
        int[] counts = {0, 3, 8, 20};
        double[] speeds = {1, Math.pow(0.7, -3), 16, 16};
        BlockEntity[] machines = new BlockEntity[counts.length];
        long[] done = new long[counts.length];
        for (int i = 0; i < counts.length; i++) machines[i] = replicator(h, new BlockPos(i, 1, i), diamond, counts[i], 1000);
        long[] start = {0};
        h.onEachTick(() -> {
            for (int i = 0; i < counts.length; i++) if (done[i] == 0 && completed(machines[i]) == 1) done[i] = h.getTick() - start[0];
        });
        h.startSequence().thenIdle(3).thenExecute(() -> {
            for (int i = 0; i < counts.length; i++) {
                h.assertTrue(Math.abs((Double) call(machines[i], "getSpeed") - speeds[i]) < 1e-9, counts[i] + " overclockers: x" + call(machines[i], "getSpeed"));
                h.assertTrue(((Number) call(machines[i], "getEffectiveEnergyPerTick")).longValue() == Math.round(512 * speeds[i]),
                    counts[i] + " overclockers show " + call(machines[i], "getEffectiveEnergyPerTick") + " EU/t");
                call(machines[i], "generateOnce");
            }
            start[0] = h.getTick();
        }).thenWaitUntil(() -> {
                for (int i = 0; i < counts.length; i++) {
                    h.assertTrue(done[i] > 0, counts[i] + " overclockers: not done, " + processed(machines[i]));
                    double ticks = Math.ceil(price / 1e-4) / speeds[i];
                    h.assertTrue(Math.abs(done[i] - ticks) <= 4, counts[i] + " overclockers: " + done[i] + " ticks, not " + ticks);
                    h.assertTrue(FULL - stored(machines[i]) == eu, counts[i] + " overclockers: " + (FULL - stored(machines[i])) + " EU, not " + eu);
                    double used = 1 - tank(machines[i]).getFluidAmount() / 1000.0 - (Double) call(machines[i], "getUuCreditBuckets");
                    h.assertTrue(Math.abs(used - price) < 1e-9, counts[i] + " overclockers: " + used + " B, not " + price);
                }
        }).thenSucceed();
    }

    /** With little UU or EU it pays the steps there is enough for; a cheap item is still one copy a tick at most. */
    @GameTest(template = "empty", batch = "round111261_speed", timeoutTicks = 100)
    public static void aFastReplicatorUsesWhatThereIs(GameTestHelper h) {
        BlockEntity poor = replicator(h, new BlockPos(0, 1, 0), new Wanted(new ItemStack(Items.DIAMOND)), 8, 1),
            weak = replicator(h, new BlockPos(2, 1, 0), new Wanted(new ItemStack(Items.DIAMOND)), 8, 1000),
            cheap = replicator(h, new BlockPos(4, 1, 0), new Wanted(new ItemStack(Items.COBBLESTONE)), 8, 1000);
        long[] start = {0, 0};
        h.runAfterDelay(3, () -> {
            store(weak, 512 * 5 + 100);
            call(poor, "generateOnce");
            call(weak, "generateOnce");
            call(cheap, "loopGeneration");
            start[0] = h.getTick();
            start[1] = completed(cheap);
        });
        h.runAfterDelay(23, () -> {
                h.assertTrue(Math.abs(processed(poor) - 0.001) < 1e-9, "1 mB paid " + processed(poor));
                h.assertTrue(Math.abs(processed(weak) - 0.0005) < 1e-9 && stored(weak) == 100, "5 steps of EU paid " + processed(weak) + ", left " + stored(weak));
                long made = completed(cheap) - start[1], ticks = h.getTick() - start[0];
                h.assertTrue(made >= ticks - 3 && made <= ticks + 1, made + " cobblestones in " + ticks + " ticks");
                h.succeed();
        });
    }

    /** A paid step of a fast machine loads; one that no speed explains is kept for a look, as before. */
    @GameTest(template = "empty", batch = "round111261_speed", timeoutTicks = 100)
    public static void aFastStepIsSaved(GameTestHelper h) {
        BlockEntity machine = replicator(h, new BlockPos(1, 1, 1), new Wanted(new ItemStack(Items.DIAMOND)), 8, 1000);
        call(machine, "generateOnce");
        h.runAfterDelay(4, () -> {
            var registries = h.getLevel().registryAccess();
            CompoundTag tag = machine.saveCustomOnly(registries);
            CompoundTag own = tag.getCompound("scex_replication_v1");
            h.assertTrue(own.contains("pending_uu"), "saved: " + tag.getAllKeys());
            own.putDouble("pending_uu", 0.0016);
            own.putLong("pending_eu", 8192);
            own.putLong("paid_eu", 100);
            machine.loadCustomOnly(tag, registries);
            h.assertTrue(!(Boolean) call(machine, "hasHeldReplicationData"), "16 steps are not read");
            own.putDouble("pending_uu", 0.005);
            machine.loadCustomOnly(tag, registries);
            h.assertTrue((Boolean) call(machine, "hasHeldReplicationData"), "50 steps are read");
            h.succeed();
        });
    }

    @GameTest(template = "empty", batch = "round111261_speed", timeoutTicks = 100)
    public static void redstoneIsNamed(GameTestHelper h) throws ReflectiveOperationException {
        int redstone = common("blockentity.producer.mio_icif_replicator_elc").getField("STATUS_REDSTONE").getInt(null);
        BlockEntity machine = replicator(h, new BlockPos(1, 1, 1), new Wanted(new ItemStack(Items.DIAMOND)), 0, 1000);
        call(machine, "generateOnce");
        h.runAfterDelay(5, () -> h.setBlock(new BlockPos(1, 2, 1), Blocks.REDSTONE_BLOCK));
        h.runAfterDelay(8, () -> h.assertTrue((int) call(machine, "statusCode") == redstone && !(Boolean) call(machine, "isReplicating"), "status " + call(machine, "statusCode")));
        h.runAfterDelay(10, () -> h.setBlock(new BlockPos(1, 2, 1), Blocks.AIR));
        h.runAfterDelay(15, () -> {
            h.assertTrue((int) call(machine, "statusCode") != redstone && (Boolean) call(machine, "isReplicating"), "it does not go on");
            h.succeed();
        });
    }

    /** The dragon egg is what the replication list of the mod forbids. */
    @GameTest(template = "empty", batch = "round111261_scanner", timeoutTicks = 100)
    public static void theScannerTakesNoEuForAForbiddenItem(GameTestHelper h) {
        BlockEntity scanner = place(h, new BlockPos(1, 1, 1), "producer/block_scanner_elc");
        ItemStack egg = new ItemStack(Items.DRAGON_EGG);
        slots(scanner).insertItem(2, si("resource/item_crystal_memory"), false);
        h.assertTrue(slots(scanner).insertItem(0, egg.copy(), false).isEmpty(), "the scanner did not take the egg");
        store(scanner, 400_000);
        h.runAfterDelay(20, () -> {
            h.assertTrue(stored(scanner) == 400_000 && call(scanner, "getScanState").toString().equals("FAILED") && (int) call(scanner, "getPercentageDone") == 0,
                (400_000 - stored(scanner)) + " EU used, " + call(scanner, "getScanState"));
            // a scan of an old save, which went on to the end and then failed
            var registries = h.getLevel().registryAccess();
            var tag = scanner.saveWithoutMetadata(registries);
            var session = tag.getCompound("scex_scanner_v1").getCompound("session");
            session.putString("completion_kind", "KNOWN_DENIED");
            session.putString("item_key", "minecraft:dragon_egg");
            session.put("item", egg.save(registries));
            session.putBoolean("item_backed", true);
            session.putInt("progress", 5);
            session.putInt("state", 1);
            session.remove("uu_buckets");
            scanner.loadWithComponents(tag, registries);
        });
        h.runAfterDelay(30, () -> {
            h.assertTrue(stored(scanner) == 400_000 && slots(scanner).getStackInSlot(0).is(egg.getItem()) && !(Boolean) call(scanner, "hasStoredScanData"),
                "the old scan goes on: " + (400_000 - stored(scanner)) + " EU");
            slots(scanner).extractItem(0, 1, false);
            slots(scanner).insertItem(0, new ItemStack(Items.DIAMOND), false);
        });
        h.runAfterDelay(40, () -> {
            h.assertTrue(stored(scanner) < 400_000 && call(scanner, "getScanState").toString().equals("SCANNING"), "a diamond is not scanned: " + call(scanner, "getScanState"));
            h.succeed();
        });
    }
}
