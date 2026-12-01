package example.sicore;

import static example.sicore.Round33GameTests.call;
import static example.sicore.Round33GameTests.common;

import com.miophas.singularity_iteration.core.runtime.uu.UuQuoteBook;
import com.miophas.singularity_iteration.core.runtime.uu.UuScanResult;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.network.connection.ConnectionType;

/**
 * 0.1.11.262: the Replicator's queue: in order, leaving out rows without a pattern or a price, waiting for UU; six output
 * slots; build orders are rows; saves of the old modes; what the open screen may do.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111262GameTests {
    private Round111262GameTests() {}

    private static final String STATE = "scex_replication_v1", QUEUE = "scex_replication_queue", ORDER = "scex_build_order";
    private static final ItemStack GOLD = new ItemStack(Items.GOLD_INGOT), IRON = new ItemStack(Items.IRON_INGOT), DIAMOND = new ItemStack(Items.DIAMOND);

    private static ItemStack si(String path) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", path)));
    }

    private static BlockEntity place(GameTestHelper h, BlockPos at, String path) {
        h.setBlock(at, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", path)));
        return h.getBlockEntity(at);
    }

    private static IItemHandlerModifiable slots(BlockEntity machine) { return (IItemHandlerModifiable) call(machine, "getItemHandler"); }
    private static void store(BlockEntity machine, long eu) { call(call(machine, "getEnergyStorageInternal"), "setStored", eu); }
    private static FluidTank tank(BlockEntity machine) { return (FluidTank) call(machine, "getUuMatterTank"); }
    private static double processed(BlockEntity machine) { return (Double) call(machine, "getProcessedUuBuckets"); }
    private static double uu(BlockEntity machine) { return (Double) call(machine, "getUuCreditBuckets") + tank(machine).getFluidAmount() / 1000.0 + processed(machine); }
    private static Object queue(BlockEntity machine) { return call(machine, "queue"); }
    private static List<?> rows(BlockEntity machine) { return (List<?>) call(queue(machine), "rows"); }
    private static boolean add(BlockEntity machine, ItemStack item, int count) { return (Boolean) call(machine, "addToQueue", item, count); }
    private static int id(Object row) { return (int) call(row, "id"); }
    private static ItemStack item(Object row) { return (ItemStack) call(row, "item"); }

    private static int status(String name) {
        try {
            return common("blockentity.producer.mio_icif_replicator_elc").getField(name).getInt(null);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(name, e);
        }
    }

    private static int[] outputs() { return (int[]) call(common("blockentity.producer.mio_icif_replicator_elc"), "outputSlots"); }

    private static int made(BlockEntity machine, Item item) { return (int) call(machine, "outputCount", item); }

    private static void fill(BlockEntity machine, int mb) {
        tank(machine).fill(new FluidStack(BuiltInRegistries.FLUID.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "uumatter")), mb), IFluidHandler.FluidAction.EXECUTE);
    }

    /** A replicator with eight overclockers, EU and UU-matter, and a pattern storage beside it with these patterns. */
    private static BlockEntity[] machines(GameTestHelper h, BlockPos at, int mb, ItemStack... patterns) {
        BlockEntity machine = place(h, at, "producer/block_replicator_elc"), storage = place(h, at.east(), "producer/block_pattern_storage");
        slots(machine).insertItem(5, si("upgrade/overclocker_upgrade").copyWithCount(8), false);
        store(machine, 2_000_000L);
        store(storage, 100_000L);
        fill(machine, mb);
        h.runAfterDelay(1, () -> {
            for (ItemStack pattern : patterns)
                h.assertTrue((Boolean) call(storage, "storePattern", new UuScanResult(pattern, 0.1, 844_800L)), pattern + " was not stored");
        });
        return new BlockEntity[]{machine, storage};
    }

    @GameTest(template = "empty", batch = "round111262_queue", timeoutTicks = 100)
    public static void theQueueKeepsItsLimitsAndItsOrder(GameTestHelper h) throws ReflectiveOperationException {
        HolderLookup.Provider registries = h.getLevel().registryAccess();
        Object queue = common("processing.ReplicationQueue").getConstructor().newInstance();
        for (int i = 1; i <= 8; i++) h.assertTrue(call(queue, "add", GOLD.copyWithCount(5), i, false) != null, "row " + i);
        h.assertTrue(call(queue, "add", GOLD, 1, false) == null && ((List<?>) call(queue, "rows")).size() == 8, "a ninth row");
        Object first = ((List<?>) call(queue, "rows")).getFirst(), second = ((List<?>) call(queue, "rows")).get(1);
        h.assertTrue(item(first).getCount() == 1, "a row of five items");
        h.assertTrue(!(Boolean) call(queue, "move", id(first), -1) && !(Boolean) call(queue, "move", id(first), 5) && (Boolean) call(queue, "move", id(first), 1)
            && ((List<?>) call(queue, "rows")).getFirst() == second, "moving");
        call(queue, "made", id(second));
        h.assertTrue((int) call(second, "made") == 1 && (int) call(second, "left") == 1, "counting: " + call(second, "left"));
        ListTag saved = (ListTag) call(queue, "save", registries);
        call(queue, "made", id(second));
        h.assertTrue(((List<?>) call(queue, "rows")).getFirst() == first, "a finished row stays");
        // junk in a save is left out
        for (String broken : new String[]{"id", "total", "made", "item"}) {
            CompoundTag row = saved.getCompound(0).copy();
            row.putInt("id", 100);
            if (broken.equals("id")) row.putInt("id", saved.getCompound(1).getInt("id"));
            else if (broken.equals("item")) row.remove("item");
            else row.putInt(broken, broken.equals("total") ? 10_000 : 2);
            ListTag list = new ListTag();
            list.add(saved.getCompound(1).copy());
            list.add(row);
            call(queue, "load", list, registries);
            h.assertTrue(((List<?>) call(queue, "rows")).size() == 1, "a broken " + broken + " is read");
        }
        call(queue, "load", saved, registries);
        Object read = ((List<?>) call(queue, "rows")).getFirst();
        h.assertTrue(((List<?>) call(queue, "rows")).size() == 8 && id(read) == id(second) && (int) call(read, "made") == 1, "not the same after loading");
        call(queue, "remove", id(read));
        Object added = call(queue, "add", IRON, 0, false);
        h.assertTrue((Boolean) call(added, "endless") && id(added) > id(read), "a new row: " + id(added));
        for (int bad : new int[]{-1, 10_000}) h.assertTrue(call(queue, "add", IRON, bad, false) == null, "a count of " + bad);
        h.succeed();
    }

    /** Whatever page the storage shows, the rows are made in order; each item has its own slot. */
    @GameTest(template = "empty", batch = "round111262_queue", timeoutTicks = 300)
    public static void rowsAreMadeInOrder(GameTestHelper h) {
        BlockEntity[] at = machines(h, new BlockPos(1, 1, 1), 2000, GOLD, IRON, DIAMOND);
        List<Item> order = new ArrayList<>();
        int[] seen = new int[3];
        Item[] items = {Items.IRON_INGOT, Items.DIAMOND, Items.GOLD_INGOT};
        h.onEachTick(() -> {
            for (int i = 0; i < 3; i++) if (made(at[0], items[i]) > seen[i]) { seen[i]++; order.add(items[i]); }
        });
        h.startSequence().thenIdle(3).thenExecute(() -> {
            h.assertTrue(((List<?>) call(at[0], "patterns")).size() == 3, "patterns: " + call(at[0], "patterns"));
            h.assertTrue(!add(at[0], new ItemStack(Items.EMERALD), 1), "an item without a pattern was added");
            h.assertTrue(add(at[0], IRON, 3) && add(at[0], DIAMOND, 2) && add(at[0], GOLD, 1), "the rows were not added");
        }).thenWaitUntil(() -> h.assertTrue(rows(at[0]).isEmpty(), "left: " + rows(at[0]).size() + ", status " + call(at[0], "statusCode")))
        .thenIdle(2).thenExecute(() -> {
            h.assertTrue(order.equals(List.of(Items.IRON_INGOT, Items.IRON_INGOT, Items.IRON_INGOT, Items.DIAMOND, Items.DIAMOND, Items.GOLD_INGOT)), "made: " + order);
            int[] out = outputs();
            h.assertTrue(slots(at[0]).getStackInSlot(out[0]).is(Items.IRON_INGOT) && slots(at[0]).getStackInSlot(out[1]).is(Items.DIAMOND)
                && slots(at[0]).getStackInSlot(out[2]).is(Items.GOLD_INGOT), "the slots");
            h.assertTrue((int) call(at[0], "statusCode") == status("STATUS_STOPPED"), "status " + call(at[0], "statusCode"));
        }).thenSucceed();
    }

    /** A row without a pattern or a price is left out; missing UU-matter is waited for, also when a later row is cheap. */
    @GameTest(template = "empty", batch = "round111262_queue", timeoutTicks = 300)
    public static void rowsAreLeftOutOrWaitedFor(GameTestHelper h) {
        BlockEntity[] at = machines(h, new BlockPos(1, 1, 1), 5, DIAMOND, IRON);
        h.startSequence().thenIdle(3).thenExecute(() -> {
            call(queue(at[0]), "add", new ItemStack(Items.EMERALD), 1, false);
            h.assertTrue(add(at[0], DIAMOND, 1) && add(at[0], IRON, 1), "the rows were not added");
        }).thenIdle(30).thenExecute(() -> {
            h.assertTrue((int) call(rows(at[0]).getFirst(), "issue") == 1 && rows(at[0]).size() == 3, "the emerald is not left out");
            h.assertTrue((int) call(at[0], "statusCode") == status("STATUS_NO_UU") && made(at[0], Items.IRON_INGOT) == 0 && Math.abs(processed(at[0]) - 0.005) < 1e-4,
                "not waiting: " + call(at[0], "statusCode") + ", paid " + processed(at[0]));
            // the first row may go before the second, but a copy that has begun is finished first
            h.assertTrue((Boolean) call(at[0], "moveInQueue", id(rows(at[0]).get(2)), -1), "the iron did not move");
        }).thenIdle(5).thenExecute(() -> {
            h.assertTrue(((ItemStack) call(at[0], "currentItem")).is(Items.DIAMOND) && made(at[0], Items.IRON_INGOT) == 0, "the copy changed");
            double before = uu(at[0]);
            h.assertTrue((Boolean) call(at[0], "removeFromQueue", call(at[0], "currentRow")) && Math.abs(uu(at[0]) - before) < 1e-9 && processed(at[0]) == 0,
                "removing lost UU: " + before + " -> " + uu(at[0]));
        }).thenWaitUntil(() -> h.assertTrue(made(at[0], Items.IRON_INGOT) == 1, "the iron was not made from the refund"))
        .thenIdle(25).thenExecute(() -> {
            h.assertTrue(rows(at[0]).size() == 1 && (int) call(at[0], "statusCode") == status("STATUS_NO_PATTERN"), "status " + call(at[0], "statusCode"));
            h.assertTrue((Boolean) call(at[1], "storePattern", new UuScanResult(new ItemStack(Items.EMERALD), 0.1, 844_800L)), "the emerald was not stored");
            fill(at[0], 2000);
        }).thenWaitUntil(() -> h.assertTrue(made(at[0], Items.EMERALD) == 1, "the pattern came and the emerald was not made"))
        .thenSucceed();
    }

    /** Six slots: they fill one after the other, hoppers and ejectors get all of them, nothing goes in. */
    @GameTest(template = "empty", batch = "round111262_queue", timeoutTicks = 300)
    public static void sixOutputSlots(GameTestHelper h) {
        BlockPos pos = new BlockPos(1, 1, 1);
        BlockEntity[] at = machines(h, pos, 2000, GOLD);
        int[] out = outputs();
        h.assertTrue(out.length == 6, out.length + " slots");
        Item[] fillers = {Items.STICK, Items.STONE, Items.DIRT, Items.SAND, Items.GRAVEL, Items.CLAY_BALL};
        h.startSequence().thenIdle(3).thenExecute(() -> {
            CompoundTag tag = at[0].saveCustomOnly(h.getLevel().registryAccess());
            fillSaved(h, tag, out, fillers, 6);
            at[0].loadCustomOnly(tag, h.getLevel().registryAccess());
            store(at[0], 2_000_000L);
            h.assertTrue(add(at[0], GOLD, 2), "gold was not added");
        }).thenWaitUntil(() -> h.assertTrue((int) call(at[0], "statusCode") == status("STATUS_OUTPUT_FULL"), "status " + call(at[0], "statusCode")))
        .thenExecute(() -> {
            var side = h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(pos), Direction.UP);
            h.assertTrue(side != null, "no items on the side");
            int taken = 0;
            boolean put = false;
            for (int i = 0; i < side.getSlots(); i++) {
                ItemStack in = side.getStackInSlot(i);
                if (in.is(Items.CLAY_BALL)) taken += side.extractItem(i, 64, false).getCount();
                if (!in.isEmpty()) put |= side.insertItem(i, in.copyWithCount(1), true).isEmpty();
            }
            h.assertTrue(taken == 1 && !put, "the last slot gave " + taken + ", took an item: " + put);
        }).thenWaitUntil(() -> h.assertTrue(made(at[0], Items.GOLD_INGOT) == 2 && slots(at[0]).getStackInSlot(out[5]).is(Items.GOLD_INGOT), "gold: " + made(at[0], Items.GOLD_INGOT)))
        .thenExecute(() -> {
            h.setBlock(pos.above(), Blocks.CHEST);
            h.assertTrue(slots(at[0]).insertItem(6, si("upgrade/ejector_upgrade"), false).isEmpty(), "the ejector was refused");
        }).thenWaitUntil(() -> {
            for (int slot : out) h.assertTrue(slots(at[0]).getStackInSlot(slot).isEmpty(), "slot " + slot + " still has " + slots(at[0]).getStackInSlot(slot));
        }).thenSucceed();
    }

    private static void fillSaved(GameTestHelper h, CompoundTag tag, int[] out, Item[] fillers, int count) {
        String key = tag.contains("inventory") ? "inventory" : "Inventory";
        CompoundTag inventory = tag.getCompound(key);
        h.assertTrue(inventory.contains("Items"), "the saved inventory: " + tag.getAllKeys());
        ListTag items = inventory.getList("Items", net.minecraft.nbt.Tag.TAG_COMPOUND);
        for (int i = 0; i < count; i++) {
            CompoundTag row = new CompoundTag();
            row.putInt("Slot", out[i]);
            row.put("Item", new ItemStack(fillers[i]).save(h.getLevel().registryAccess()));
            items.add(row);
        }
        inventory.put("Items", items);
        tag.put(key, inventory);
    }

    @GameTest(template = "empty", batch = "round111262_queue", timeoutTicks = 300)
    public static void buildOrdersAreRows(GameTestHelper h) {
        BlockEntity[] at = machines(h, new BlockPos(1, 1, 1), 2000, GOLD, IRON);
        h.startSequence().thenIdle(3).thenExecute(() -> {
            call(at[0], "setPaused", true);
            h.assertTrue(!(Boolean) call(at[0], "canTakeOrder", GOLD), "a paused machine takes an order");
            call(at[0], "setPaused", false);
            add(at[0], IRON, 64);
            h.assertTrue(!(Boolean) call(at[0], "placeOrder", GOLD, 3), "a machine with a queue takes an order");
            call(at[0], "removeFromQueue", id(rows(at[0]).getFirst()));
            h.assertTrue((Boolean) call(at[0], "placeOrder", GOLD, 3) && (int) call(at[0], "orderLeft", Items.GOLD_INGOT) == 3, "the order");
            h.assertTrue(!(Boolean) call(at[0], "canTakeOrder", IRON) && (Boolean) call(at[0], "placeOrder", GOLD, 100)
                && (int) call(at[0], "orderLeft", Items.GOLD_INGOT) == 64 && rows(at[0]).size() == 1, "more of it: " + call(at[0], "orderLeft", Items.GOLD_INGOT));
            h.assertTrue(add(at[0], IRON, 1) && !(Boolean) call(at[0], "moveInQueue", id(rows(at[0]).getFirst()), 1), "an order was moved");
        }).thenWaitUntil(() -> h.assertTrue(made(at[0], Items.GOLD_INGOT) >= 2, "no gold"))
        .thenExecute(() -> {
            ItemStack taken = (ItemStack) call(at[0], "takeOutput", Items.GOLD_INGOT, 2);
            h.assertTrue(taken.is(Items.GOLD_INGOT) && taken.getCount() == 2 && made(at[0], Items.IRON_INGOT) == 0, "taken: " + taken);
            // without its pattern the order is dropped, and the builder can ask another machine
            call(at[1], "clear");
        }).thenIdle(45).thenExecute(() -> {
            if ((int) call(at[0], "statusCode") == status("STATUS_PATTERN_PAUSED")) call(at[0], "removeFromQueue", call(at[0], "currentRow"));
            h.assertTrue((int) call(at[0], "orderLeft", Items.GOLD_INGOT) == 0 && rows(at[0]).size() == 1 && item(rows(at[0]).getFirst()).is(Items.IRON_INGOT),
                "left: " + rows(at[0]).size() + ", " + call(at[0], "orderLeft", Items.GOLD_INGOT));
        }).thenSucceed();
    }

    /** The state as 0.1.11.261 saved it. */
    private static CompoundTag old(GameTestHelper h, BlockEntity machine, ItemStack item, double processed, int mode) {
        CompoundTag tag = machine.saveCustomOnly(h.getLevel().registryAccess());
        tag.remove(QUEUE);
        CompoundTag own = tag.getCompound(STATE);
        own.putInt("mode", mode);
        own.remove("item");
        own.putDouble("price", 0);
        if (!item.isEmpty()) {
            own.put("item", item.save(h.getLevel().registryAccess()));
            own.putDouble("price", UuQuoteBook.quote(h.getLevel().getServer(), item).buckets());
        }
        own.putDouble("processed", processed);
        tag.put(STATE, own);
        return tag;
    }

    @GameTest(template = "empty", batch = "round111262_saves", timeoutTicks = 100)
    public static void oldSavesBecomeRows(GameTestHelper h) {
        HolderLookup.Provider registries = h.getLevel().registryAccess();
        BlockEntity[] at = machines(h, new BlockPos(1, 1, 1), 0, GOLD, DIAMOND);
        BlockEntity machine = at[0];
        h.startSequence().thenIdle(3).thenExecute(() -> {
            // Single and Loop with a copy that has begun
            for (int mode : new int[]{1, 2}) {
                machine.loadCustomOnly(old(h, machine, DIAMOND, 0.004, mode), registries);
                Object row = rows(machine).getFirst();
                h.assertTrue(!(Boolean) call(machine, "hasHeldReplicationData") && rows(machine).size() == 1 && item(row).is(Items.DIAMOND) && (int) call(row, "total") == (mode == 1 ? 1 : 0)
                    && processed(machine) == 0.004 && (int) call(machine, "currentRow") == id(row) && !(Boolean) call(machine, "isPaused"), "mode " + mode + ": " + call(row, "total"));
            }
            // paused by Stop, with and without a copy
            machine.loadCustomOnly(old(h, machine, DIAMOND, 0.004, 0), registries);
            h.assertTrue((Boolean) call(machine, "isPaused") && rows(machine).size() == 1 && processed(machine) == 0.004 && (int) call(rows(machine).getFirst(), "total") == 1, "a paused copy");
            machine.loadCustomOnly(old(h, machine, DIAMOND, 0, 0), registries);
            h.assertTrue(!(Boolean) call(machine, "isPaused") && rows(machine).isEmpty() && !(Boolean) call(machine, "hasHeldReplicationData"), "a stopped machine");
            // a build order, also beside a copy of something else
            CompoundTag order = new CompoundTag();
            order.put("item", GOLD.save(registries));
            order.putInt("left", 12);
            CompoundTag tag = old(h, machine, GOLD, 0.001, 2);
            tag.put(ORDER, order);
            machine.loadCustomOnly(tag, registries);
            h.assertTrue(rows(machine).size() == 1 && (int) call(machine, "orderLeft", Items.GOLD_INGOT) == 12 && (int) call(machine, "currentRow") == id(rows(machine).getFirst()), "an order");
            tag = old(h, machine, DIAMOND, 0.001, 2);
            tag.put(ORDER, order);
            machine.loadCustomOnly(tag, registries);
            h.assertTrue(rows(machine).size() == 2 && item(rows(machine).getFirst()).is(Items.DIAMOND) && (int) call(machine, "orderLeft", Items.GOLD_INGOT) == 12
                && processed(machine) == 0.001, "an order beside a copy");
            // saved again as it is now
            CompoundTag now = machine.saveCustomOnly(registries);
            h.assertTrue(now.contains(QUEUE) && !now.contains(ORDER), "saved: " + now.getAllKeys());
            machine.loadCustomOnly(now, registries);
            h.assertTrue(rows(machine).size() == 2 && processed(machine) == 0.001 && (int) call(machine, "currentRow") == id(rows(machine).getFirst()), "not the same after loading");
            // nine slots
            tag = old(h, machine, ItemStack.EMPTY, 0, 2);
            String key = tag.contains("inventory") ? "inventory" : "Inventory";
            fillSaved(h, tag, new int[]{3}, new Item[]{Items.EMERALD}, 1);
            tag.getCompound(key).putInt("Size", 9);
            machine.loadCustomOnly(tag, registries);
            h.assertTrue(slots(machine).getSlots() == 14 && slots(machine).getStackInSlot(3).is(Items.EMERALD) && slots(machine).getStackInSlot(5).getCount() == 8, "the old inventory");
            h.assertTrue(rows(machine).isEmpty(), "rows before the pattern is known");
        }).thenIdle(3).thenExecute(() -> {
            // Loop without an item: the pattern the storage shows
            h.assertTrue(rows(machine).size() == 1 && item(rows(machine).getFirst()).is(Items.GOLD_INGOT) && (Boolean) call(rows(machine).getFirst(), "endless"),
                "Loop without an item: " + rows(machine).size());
            // a wrench: everything but the inventory
            CompoundTag carried = (CompoundTag) call(common("block.MachineItemData"), "capture", machine, registries, false);
            BlockEntity placed = place(h, new BlockPos(5, 1, 1), "producer/block_replicator_elc");
            placed.loadCustomOnly(carried, registries);
            h.assertTrue(rows(placed).size() == 1 && (Boolean) call(rows(placed).getFirst(), "endless"), "the wrench lost the queue");
        }).thenSucceed();
    }

    @GameTest(template = "empty", batch = "round111262_menu", timeoutTicks = 100)
    @SuppressWarnings("unchecked")
    public static void theScreenMayOnlyNameWhatItWasSent(GameTestHelper h) {
        BlockEntity[] at = machines(h, new BlockPos(1, 1, 1), 0, GOLD, IRON);
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        player.moveTo(h.absolutePos(new BlockPos(1, 2, 1)).getCenter());
        AbstractContainerMenu menu = ((MenuProvider) at[0]).createMenu(7, player.getInventory(), player);
        player.containerMenu = menu;
        Class<?> action = common("network.ReplicatorPackets$Action");
        h.startSequence().thenIdle(3).thenExecute(() -> {
            menu.broadcastChanges();
            h.assertTrue(call(menu, "patterns") == null && !act(menu, player, action, 1, 0, 0, 1), "added before the patterns were sent");
            h.assertTrue(act(menu, player, action, 4, 0, 0, 1), "no patterns");
            Object patterns = call(menu, "patterns");
            int serial = (int) call(patterns, "serial");
            h.assertTrue(((List<?>) call(patterns, "patterns")).size() == 2, "patterns: " + patterns);
            for (int[] bad : new int[][]{{1, serial + 1, 0, 1}, {1, serial, 2, 1}, {1, serial, -1, 1}, {1, serial, 0, -1}, {1, serial, 0, 10_000}, {0, 0, 0, 2},
                    {2, 0, 99, 0}, {3, 0, 99, 1}, {9, 0, 0, 0}, {-1, 0, 0, 0}})
                h.assertTrue(!act(menu, player, action, bad[0], bad[1], bad[2], bad[3]), "action " + java.util.Arrays.toString(bad));
            h.assertTrue(rows(at[0]).isEmpty() && act(menu, player, action, 1, serial, 1, 9999) && act(menu, player, action, 1, serial, 0, 0), "not added");
            h.assertTrue(item(rows(at[0]).getFirst()).is(Items.IRON_INGOT) && (int) call(rows(at[0]).getFirst(), "total") == 9999 && (Boolean) call(rows(at[0]).get(1), "endless"), "added something else");
            menu.broadcastChanges();
            Object sent = call(menu, "queue");
            h.assertTrue(((List<?>) call(sent, "rows")).size() == 2, "sent: " + sent);
            for (Object packet : new Object[]{sent, patterns}) {
                try {
                    var codec = (StreamCodec<RegistryFriendlyByteBuf, Object>) packet.getClass().getField("CODEC").get(null);
                    var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess(), ConnectionType.NEOFORGE);
                    codec.encode(buf, packet);
                    Object read = codec.decode(buf);
                    boolean same = packet == sent ? (Boolean) call(sent, "sameRows", read) && (Boolean) call(sent, "sameNumbers", read)
                        : (Boolean) call(patterns, "samePatterns", call(read, "patterns"));
                    h.assertTrue(same && buf.readableBytes() == 0, "read: " + read);
                } catch (ReflectiveOperationException e) {
                    throw new AssertionError(e);
                }
            }
            h.assertTrue(act(menu, player, action, 3, 0, id(rows(at[0]).get(1)), -1) && act(menu, player, action, 2, 0, id(rows(at[0]).get(1)), 0)
                && rows(at[0]).size() == 1 && item(rows(at[0]).getFirst()).is(Items.GOLD_INGOT), "moving and removing");
            h.assertTrue(act(menu, player, action, 0, 0, 0, 1) && (Boolean) call(at[0], "isPaused"), "not paused");
            // too far away, or another menu
            player.moveTo(h.absolutePos(new BlockPos(1, 2, 1)).getCenter().add(20, 0, 0));
            h.assertTrue(!act(menu, player, action, 0, 0, 0, 0) && !menu.clickMenuButton(player, 1), "from 20 blocks away");
            player.moveTo(h.absolutePos(new BlockPos(1, 2, 1)).getCenter());
            player.containerMenu = player.inventoryMenu;
            h.assertTrue(!act(menu, player, action, 0, 0, 0, 0) && (Boolean) call(at[0], "isPaused"), "with the menu closed");
        }).thenSucceed();
    }

    private static boolean act(AbstractContainerMenu menu, ServerPlayer player, Class<?> type, int action, int serial, int target, int value) {
        try {
            return (Boolean) call(menu, "act", player, type.getConstructors()[0].newInstance(7, action, serial, target, value));
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }
}
