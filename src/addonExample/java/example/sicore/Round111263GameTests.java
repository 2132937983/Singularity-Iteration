package example.sicore;

import static example.sicore.Round33GameTests.call;
import static example.sicore.Round33GameTests.common;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.263: AE2 orders, as far as they work without AE2 (the rest: src/ae2GameTest, run with runAe2GameTestServer): the
 * account of the copies for a network, its saves, and a Replicator that stands in a world without AE2.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111263GameTests {
    private Round111263GameTests() {}

    private static final ItemStack GOLD = new ItemStack(Items.GOLD_INGOT), IRON = new ItemStack(Items.IRON_INGOT);

    private static ResourceLocation si(String path) { return ResourceLocation.fromNamespaceAndPath("mio_icif", path); }

    private static Object copies() {
        try {
            return common("processing.NetworkCopies").getConstructor().newInstance();
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @GameTest(template = "empty", batch = "round111263", timeoutTicks = 100)
    public static void batchesAndWholeMillibuckets(GameTestHelper h) {
        Class<?> type = common("processing.NetworkCopies");
        Object[][] rows = {{new ItemStack(Items.COBBLESTONE), 0.00001, 64}, {IRON, 0.00076, 2}, {IRON, 0.001, 1}, {GOLD, 0.4, 1},
            {new ItemStack(Items.ENDER_PEARL), 0.00001, 16}, {new ItemStack(Items.DIAMOND_SWORD), 0.00001, 1}};
        for (Object[] row : rows) h.assertTrue(call(type, "batch", row[0], row[1]).equals(row[2]), row[0] + " at " + row[1] + ": " + call(type, "batch", row[0], row[1]));
        h.assertTrue((long) call(type, "wholeMb", 0.401763) == 402 && (long) call(type, "wholeMb", 0.1) == 100 && (long) call(type, "wholeMb", 0.00064) == 1
            && (long) call(type, "wholeMb", 80.98122) == 80_982, "whole mB");
        h.succeed();
    }

    /** What is paid is the price and the rest; what is owed never exceeds what is there. */
    @GameTest(template = "empty", batch = "round111263", timeoutTicks = 100)
    public static void theAccountAddsUp(GameTestHelper h) {
        HolderLookup.Provider registries = h.getLevel().registryAccess();
        Object copies = copies();
        h.assertTrue(call(copies, "save", registries) == null, "a new one is saved");
        call(copies, "accept", GOLD, 2, 0.4005, 0.401);
        Object job = call(copies, "start");
        h.assertTrue(call(copies, "waiting") == null && call(copies, "current") == job && (int) call(job, "ticksLeft") == 2, "started");
        call(job, "tick");
        call(job, "delivered", 1);
        call(copies, "accept", IRON, 4, 0.003, 0.004);
        call(copies, "owe", GOLD, 5);
        call(copies, "owe", IRON, 3);
        call(copies, "setEnabled", true);
        call(copies, "setPriority", 5000);
        call(copies, "setExcluded", IRON, true);
        CompoundTag saved = (CompoundTag) call(copies, "save", registries);
        Object read = copies();
        call(read, "load", saved, registries);
        Object current = call(read, "current");
        h.assertTrue((Boolean) call(read, "enabled") && (int) call(read, "priority") == 999 && (Boolean) call(read, "excluded", IRON) && !(Boolean) call(read, "excluded", GOLD)
            && (int) call(read, "owed", GOLD) == 5 && (int) call(current, "undelivered") == 1 && (int) call(current, "ticksLeft") == 1
            && (Double) call(current, "paid") == 0.401 && call(read, "save", registries).equals(saved), "read: " + call(read, "save", registries));
        call(read, "finish");
        h.assertTrue(call(read, "current") == null && Math.abs((Double) call(read, "credit") - 0.0005) < 1e-12, "the rest: " + call(read, "credit"));
        call(read, "clampOwed", (java.util.function.ToIntFunction<ItemStack>) item -> item.is(Items.GOLD_INGOT) ? 2 : 0);
        h.assertTrue((int) call(read, "owed", GOLD) == 2 && (int) call(read, "owed", IRON) == 0, "owed after taking some");
        call(read, "owe", GOLD, -2);
        h.assertTrue(!(Boolean) call(read, "owes"), "still owed");
        // less paid than the price, or more delivered than made, cannot be
        for (String key : new String[]{"paid", "undelivered", "count", "price"}) {
            CompoundTag broken = saved.copy();
            CompoundTag row = broken.getCompound("current");
            if (key.equals("paid") || key.equals("price")) row.putDouble(key, key.equals("paid") ? 0.1 : Double.NaN);
            else row.putInt(key, key.equals("count") ? 65 : 3);
            call(read, "load", broken, registries);
            h.assertTrue(call(read, "current") == null && call(read, "waiting") != null, "a broken " + key + " is read");
        }
        call(read, "load", new CompoundTag(), registries);
        h.assertTrue(call(read, "save", registries) == null, "an empty save is not a new one");
        h.succeed();
    }

    /** A world that was played with AE2: the copy goes on, its items wait in the output slots, nothing is lost. */
    @GameTest(template = "empty", batch = "round111263", timeoutTicks = 300)
    public static void withoutAe2NothingIsLost(GameTestHelper h) {
        if (ModList.get().isLoaded("ae2")) { h.succeed(); return; }
        HolderLookup.Provider registries = h.getLevel().registryAccess();
        h.setBlock(new BlockPos(1, 1, 1), BuiltInRegistries.BLOCK.get(si("producer/block_replicator_elc")));
        BlockEntity machine = h.getBlockEntity(new BlockPos(1, 1, 1));
        Object job = copies();
        call(job, "accept", GOLD, 2, 0.02, 0.021);
        call(job, "start");
        h.startSequence().thenIdle(3).thenExecute(() -> {
            h.assertTrue(call(machine, "networkLink") == null && !machine.saveCustomOnly(registries).contains("scex_replication_network"), "a connection without AE2");
            CompoundTag tag = machine.saveCustomOnly(registries), own = tag.getCompound("scex_replication_v1"), queue = new CompoundTag();
            tag.put("scex_replication_network", (CompoundTag) call(job, "save", registries));
            queue.putInt("current", -1);
            tag.put("scex_replication_queue", queue);
            own.put("item", GOLD.save(registries));
            own.putDouble("price", 0.02);
            own.putDouble("processed", 0.015);
            machine.loadCustomOnly(tag, registries);
            call(call(machine, "getEnergyStorageInternal"), "setStored", 1_000_000L);
            h.assertTrue((Double) call(machine, "getProcessedUuBuckets") == 0.015 && call(call(machine, "network"), "current") != null, "the copy is not read");
        }).thenWaitUntil(() -> h.assertTrue((int) call(machine, "outputCount", Items.GOLD_INGOT) == 2, "made " + call(machine, "outputCount", Items.GOLD_INGOT)))
        .thenExecute(() -> {
            Object network = call(machine, "network");
            h.assertTrue((int) call(network, "owed", GOLD) == 2 && Math.abs((Double) call(network, "credit") - 0.001) < 1e-12 && (Double) call(machine, "getUuCreditBuckets") == 0
                && (int) call(machine, "currentRow") == 0, "owed " + call(network, "owed", GOLD) + ", kept " + call(network, "credit"));
            // the two parts of the save do not fit: the UU-matter that was paid stays the network's
            CompoundTag tag = machine.saveCustomOnly(registries), own = tag.getCompound("scex_replication_v1"), queue = new CompoundTag();
            queue.putInt("current", -1);
            tag.put("scex_replication_queue", queue);
            own.put("item", GOLD.save(registries));
            own.putDouble("price", 0.02);
            own.putDouble("processed", 0.015);
            machine.loadCustomOnly(tag, registries);
            h.assertTrue(Math.abs((Double) call(call(machine, "network"), "credit") - 0.016) < 1e-12 && (Double) call(machine, "getProcessedUuBuckets") == 0
                && (int) call(machine, "currentRow") == 0 && !(Boolean) call(machine, "hasHeldReplicationData"), "kept " + call(call(machine, "network"), "credit"));
        }).thenSucceed();
    }

    @GameTest(template = "empty", batch = "round111263", timeoutTicks = 100)
    public static void thePatternItemIsHidden(GameTestHelper h) {
        ItemStack item = new ItemStack(BuiltInRegistries.ITEM.get(si("resource/item_replication_pattern")));
        Class<?> type = common("item.resource.ReplicationPatternItem");
        var registries = h.getLevel().registryAccess();
        h.assertTrue(type.isInstance(item.getItem()) && call(type, "decode", item, registries) == null && call(type, "decode", GOLD, registries) == null, "an empty one is read");
        h.assertTrue((Boolean) call(common("processing.UuNeverReplicated"), "test", item)
            && item.is(net.minecraft.tags.ItemTags.create(ResourceLocation.parse("c:hidden_from_recipe_viewers"))), "it can be copied or is listed");
        h.succeed();
    }
}
