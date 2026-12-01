package example.siae2;

import appeng.api.config.Actionable;
import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.GridHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.networking.crafting.ICraftingSimulationRequester;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_replicator_elc;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_memory;
import com.miophas.singularity_iteration.common.menu.producer.ReplicatorElcMenu;
import com.miophas.singularity_iteration.common.network.ReplicatorPackets.Action;
import com.miophas.singularity_iteration.common.processing.NetworkCopies;
import com.miophas.singularity_iteration.core.runtime.uu.UuQuoteBook;
import java.util.List;
import java.util.concurrent.Future;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.263: AE2 orders for the Replicator against the real AE2: a creative energy cell, a crafting CPU and a drive that stand
 * side by side are the network, with a Replicator (or two) beside the energy cell.
 */
@GameTestHolder(Ae2TestMod.ID)
@PrefixGameTestTemplate(false)
public final class Ae2ReplicatorGameTests {
    private Ae2ReplicatorGameTests() {}

    private static final BlockPos CELL = new BlockPos(1, 2, 1), CPU = new BlockPos(2, 2, 1), DRIVE = new BlockPos(1, 3, 1),
        A = new BlockPos(0, 2, 1), B = new BlockPos(1, 2, 2);

    private static ResourceLocation ae2(String path) { return ResourceLocation.fromNamespaceAndPath("ae2", path); }

    private static ItemStack stack(ResourceLocation id) {
        Item item = BuiltInRegistries.ITEM.get(id);
        if (item == Items.AIR) throw new AssertionError("no item " + id);
        return new ItemStack(item);
    }

    private static ItemStack si(String path) { return stack(ResourceLocation.fromNamespaceAndPath("mio_icif", path)); }

    private static void place(GameTestHelper h, BlockPos at, ResourceLocation id) {
        Block block = BuiltInRegistries.BLOCK.get(id);
        if (block == Blocks.AIR) throw new AssertionError("no block " + id);
        h.setBlock(at, block);
    }

    private static void network(GameTestHelper h, boolean itemCell) {
        place(h, CELL, ae2("creative_energy_cell"));
        place(h, CPU, ae2("64k_crafting_storage"));
        place(h, DRIVE, ae2("drive"));
        var cells = ((DriveBlockEntity) h.getBlockEntity(DRIVE)).getInternalInventory();
        cells.setItemDirect(0, stack(ae2("fluid_storage_cell_64k")));
        if (itemCell) cells.setItemDirect(1, stack(ae2("item_storage_cell_64k")));
    }

    private static mio_icif_replicator_elc replicator(GameTestHelper h, BlockPos at, Item item) {
        place(h, at, ResourceLocation.fromNamespaceAndPath("mio_icif", "producer/block_replicator_elc"));
        mio_icif_replicator_elc machine = machine(h, at);
        ItemStack crystal = si("resource/item_crystal_memory");
        double price = price(h, item);
        h.assertTrue(((mio_icif_memory) crystal.getItem()).tryStoreData(crystal, new ItemStack(item), price, 844_800L), "the crystal refused " + item);
        var slots = (net.neoforged.neoforge.items.IItemHandlerModifiable) machine.getItemHandler();
        slots.setStackInSlot(mio_icif_replicator_elc.MEMORY_SLOT, crystal);
        slots.insertItem(mio_icif_replicator_elc.UPGRADE_SLOT_START, si("upgrade/overclocker_upgrade").copyWithCount(8), false);
        machine.getEnergyStorageInternal().setStored(2_000_000L);
        return machine;
    }

    private static mio_icif_replicator_elc machine(GameTestHelper h, BlockPos at) { return (mio_icif_replicator_elc) h.getBlockEntity(at); }

    private static double price(GameTestHelper h, Item item) { return UuQuoteBook.quote(h.getLevel().getServer(), new ItemStack(item)).buckets(); }

    private static AEFluidKey uu() { return AEFluidKey.of(mio_icif_fluids.UUMATTER.get()); }

    private static IGrid grid(GameTestHelper h) {
        var host = GridHelper.getNodeHost(h.getLevel(), h.absolutePos(CELL));
        IGridNode node = host == null ? null : host.getGridNode(Direction.UP);
        h.assertTrue(node != null && node.isActive() && node.getGrid() != null, "the network is not ready");
        return node.getGrid();
    }

    private static void ready(GameTestHelper h, BlockPos... machines) {
        IGrid grid = grid(h);
        h.assertTrue(!grid.getCraftingService().getCpus().isEmpty(), "no crafting CPU");
        for (BlockPos at : machines) h.assertTrue(machine(h, at).isNetworkOnline(), "the Replicator at " + at + " is not in the network");
    }

    private static void give(GameTestHelper h, AEKey key, long amount) {
        long in = grid(h).getStorageService().getInventory().insert(key, amount, Actionable.MODULATE, IActionSource.empty());
        h.assertTrue(in == amount, "stored " + in + " of " + amount + " " + key);
    }

    private static long stored(GameTestHelper h, AEKey key) { return grid(h).getStorageService().getInventory().getAvailableStacks().get(key); }

    private static long stored(GameTestHelper h, Item item) { return stored(h, AEItemKey.of(item)); }

    private static Future<ICraftingPlan> calculate(GameTestHelper h, Item item, int count) {
        // as a terminal: AE2 reads the network through the node of the one who asks
        IGridNode node = grid(h).getPivot();
        ICraftingSimulationRequester requester = new ICraftingSimulationRequester() {
            @Override
            public IActionSource getActionSource() { return IActionSource.empty(); }

            @Override
            public IGridNode getGridNode() { return node; }
        };
        return grid(h).getCraftingService().beginCraftingCalculation(h.getLevel(), requester, AEItemKey.of(item), count, CalculationStrategy.REPORT_MISSING_ITEMS);
    }

    private static ICraftingPlan plan(GameTestHelper h, Future<ICraftingPlan> future) {
        h.assertTrue(future.isDone(), "AE2 is still calculating");
        try {
            return future.get();
        } catch (Exception e) {
            throw new AssertionError("the calculation", e);
        }
    }

    private static void submit(GameTestHelper h, ICraftingPlan plan) {
        h.assertTrue(!plan.simulation() && plan.missingItems().isEmpty(), "missing: " + plan.missingItems().keySet());
        var result = grid(h).getCraftingService().submitJob(plan, null, null, false, IActionSource.empty());
        h.assertTrue(result.successful(), "AE2 refused the job: " + result.errorCode());
    }

    private static boolean working(GameTestHelper h) { return grid(h).getCraftingService().getCpus().stream().anyMatch(cpu -> cpu.isBusy()); }

    /** The UU-matter the Replicators hold for the network, in buckets. */
    private static double held(mio_icif_replicator_elc... machines) {
        double sum = 0;
        for (var machine : machines) {
            NetworkCopies network = machine.network();
            sum += network.credit() + (network.current() == null ? 0 : network.current().paid()) + (network.waiting() == null ? 0 : network.waiting().paid());
        }
        return sum;
    }

    private static void paidFor(GameTestHelper h, long before, int made, Item item, mio_icif_replicator_elc... machines) {
        double used = (before - stored(h, uu())) / 1000.0 - held(machines);
        h.assertTrue(Math.abs(used - made * price(h, item)) < 1e-6, made + " " + item + " used " + used + " B, not " + made * price(h, item));
        for (var machine : machines) h.assertTrue(machine.network().credit() < 0.001, "not given back: " + machine.network().credit());
    }

    /** The whole way: listed, planned with its UU-matter, switched to, copied, delivered, the rest of the UU-matter given back. */
    @GameTest(template = "empty", batch = "ae2_order", timeoutTicks = 600)
    public static void anOrderIsCopiedAndDelivered(GameTestHelper h) {
        network(h, true);
        var machine = replicator(h, A, Items.DIAMOND);
        machine.setNetworkEnabled(true);
        Future<?>[] future = {null, null};
        boolean[] submitted = {false};
        h.startSequence().thenWaitUntil(() -> {
            ready(h, A);
            h.assertTrue(grid(h).getCraftingService().isCraftable(AEItemKey.of(Items.DIAMOND)), "diamonds are not offered");
        }).thenExecute(() -> {
            give(h, uu(), 60);
            future[0] = calculate(h, Items.DIAMOND, 3);
        }).thenWaitUntil(() -> {
            @SuppressWarnings("unchecked") ICraftingPlan plan = plan(h, (Future<ICraftingPlan>) future[0]);
            long each = NetworkCopies.wholeMb(price(h, Items.DIAMOND));
            h.assertTrue(plan.simulation() && plan.missingItems().get(uu()) == 3 * each - 60, "missing UU-matter: " + plan.missingItems().get(uu()));
        }).thenExecute(() -> {
            give(h, uu(), 940);
            future[1] = calculate(h, Items.DIAMOND, 3);
        }).thenWaitUntil(() -> {
            if (!submitted[0]) {
                @SuppressWarnings("unchecked") ICraftingPlan plan = plan(h, (Future<ICraftingPlan>) future[1]);
                submit(h, plan);
                submitted[0] = true;
            }
            h.assertTrue(!working(h) && stored(h, Items.DIAMOND) == 3, "delivered " + stored(h, Items.DIAMOND) + ", status " + machine.statusCode());
        }).thenIdle(25).thenExecute(() -> {
            paidFor(h, 1000, 3, Items.DIAMOND, machine);
            h.assertTrue(machine.getUuMatterAmount() == 0 && machine.getUuCreditBuckets() == 0 && machine.outputCount(Items.DIAMOND) == 0 && machine.queue().isEmpty(),
                "the player's side changed: " + machine.getUuCreditBuckets());
        }).thenSucceed();
    }

    /** Off at first: it stands beside the network without joining it. */
    @GameTest(template = "empty", batch = "ae2_off", timeoutTicks = 300)
    public static void itIsOffAtFirstAndCanBeLimited(GameTestHelper h) {
        network(h, true);
        var machine = replicator(h, A, Items.DIAMOND);
        AEItemKey diamond = AEItemKey.of(Items.DIAMOND);
        h.startSequence().thenWaitUntil(() -> ready(h)).thenIdle(40).thenExecute(() -> {
            h.assertTrue(machine.networkLink() != null && !machine.isNetworkOnline() && GridHelper.getExposedNode(h.getLevel(), h.absolutePos(A), Direction.EAST) == null
                && !grid(h).getCraftingService().isCraftable(diamond), "it joined by itself");
            h.assertTrue(grid(h).getMachines(machine.networkLink().getClass()).isEmpty(), "it is in the network");
            machine.setNetworkEnabled(true);
        }).thenWaitUntil(() -> h.assertTrue(grid(h).getCraftingService().isCraftable(diamond), "not offered"))
        .thenExecute(() -> machine.setNetworkExcluded(new ItemStack(Items.DIAMOND), true))
        .thenWaitUntil(() -> h.assertTrue(!grid(h).getCraftingService().isCraftable(diamond), "still offered without its tick"))
        .thenExecute(() -> machine.setNetworkExcluded(new ItemStack(Items.DIAMOND), false))
        .thenWaitUntil(() -> h.assertTrue(grid(h).getCraftingService().isCraftable(diamond), "not offered again"))
        .thenExecute(() -> ((net.neoforged.neoforge.items.IItemHandlerModifiable) machine.getItemHandler()).setStackInSlot(mio_icif_replicator_elc.MEMORY_SLOT, ItemStack.EMPTY))
        .thenWaitUntil(() -> h.assertTrue(!grid(h).getCraftingService().isCraftable(diamond), "still offered without its pattern"))
        .thenExecute(() -> machine.setNetworkEnabled(false))
        .thenWaitUntil(() -> h.assertTrue(!machine.isNetworkOnline() && grid(h).getMachines(machine.networkLink().getClass()).isEmpty(), "still in the network"))
        .thenSucceed();
    }

    @GameTest(template = "empty", batch = "ae2_share", timeoutTicks = 800)
    public static void twoMachinesShareAJob(GameTestHelper h) {
        network(h, true);
        var a = replicator(h, A, Items.DIAMOND);
        var b = replicator(h, B, Items.DIAMOND);
        a.setNetworkEnabled(true);
        b.setNetworkEnabled(true);
        run(h, Items.DIAMOND, 8, 1000, A, B).thenWaitUntil(() -> h.assertTrue(!working(h) && stored(h, Items.DIAMOND) == 8, "delivered " + stored(h, Items.DIAMOND)))
            .thenIdle(25).thenExecute(() -> {
                h.assertTrue(a.getTotalProcessed() + b.getTotalProcessed() == 8 && a.getTotalProcessed() >= 3 && b.getTotalProcessed() >= 3,
                    a.getTotalProcessed() + " and " + b.getTotalProcessed());
                paidFor(h, 1000, 8, Items.DIAMOND, a, b);
            }).thenSucceed();
    }

    /** Waits for the network, stores the UU-matter, plans and starts the job. */
    private static net.minecraft.gametest.framework.GameTestSequence run(GameTestHelper h, Item item, int count, int mb, BlockPos... machines) {
        Future<?>[] future = {null};
        boolean[] submitted = {false};
        return h.startSequence().thenWaitUntil(() -> {
            ready(h, machines);
            for (BlockPos at : machines) h.assertTrue(offers(machine(h, at)), "nothing is offered at " + at);
        }).thenExecute(() -> {
            give(h, uu(), mb);
            future[0] = calculate(h, item, count);
        }).thenWaitUntil(() -> {
            if (submitted[0]) return;
            @SuppressWarnings("unchecked") ICraftingPlan plan = plan(h, (Future<ICraftingPlan>) future[0]);
            submit(h, plan);
            submitted[0] = true;
        });
    }

    private static boolean offers(mio_icif_replicator_elc machine) { return !((ICraftingProvider) machine.networkLink()).getAvailablePatterns().isEmpty(); }

    /** AE2 gets the UU-matter of what it has not handed out; what the machine has taken on is made and delivered. */
    @GameTest(template = "empty", batch = "ae2_cancel", timeoutTicks = 800)
    public static void aCancelledJobLosesNothing(GameTestHelper h) {
        network(h, true);
        var machine = replicator(h, A, Items.DIAMOND);
        machine.setNetworkEnabled(true);
        long[] made = {0};
        run(h, Items.DIAMOND, 20, 1000, A).thenWaitUntil(() -> h.assertTrue(machine.getTotalProcessed() >= 2 && machine.network().current() != null, "made " + machine.getTotalProcessed()))
            .thenExecute(() -> grid(h).getCraftingService().getCpus().forEach(cpu -> cpu.cancelJob()))
            .thenWaitUntil(() -> h.assertTrue(!working(h) && machine.network().current() == null && machine.network().waiting() == null, "still working"))
            .thenIdle(40).thenExecute(() -> {
                made[0] = machine.getTotalProcessed();
                h.assertTrue(made[0] >= 3 && made[0] <= 6 && stored(h, Items.DIAMOND) == made[0], "made " + made[0] + ", stored " + stored(h, Items.DIAMOND));
                paidFor(h, 1000, (int) made[0], Items.DIAMOND, machine);
            }).thenSucceed();
    }

    /** Without the network the items wait in the output slots; only as many as it is owed go back, not the player's own. */
    @GameTest(template = "empty", batch = "ae2_offline", timeoutTicks = 1200)
    public static void offlineItemsWaitForTheNetwork(GameTestHelper h) {
        network(h, true);
        var machine = replicator(h, A, Items.DIAMOND);
        machine.setNetworkEnabled(true);
        ItemStack diamond = new ItemStack(Items.DIAMOND);
        run(h, Items.DIAMOND, 2, 1000, A).thenWaitUntil(() -> h.assertTrue(machine.network().current() != null, "not taken on"))
            .thenExecute(() -> machine.setNetworkEnabled(false))
            .thenWaitUntil(() -> h.assertTrue(machine.network().current() == null && machine.network().waiting() == null && machine.network().owed(diamond) > 0,
                "owed " + machine.network().owed(diamond)))
            .thenExecute(() -> {
                h.assertTrue(working(h) && machine.outputCount(Items.DIAMOND) == machine.network().owed(diamond), "in the output: " + machine.outputCount(Items.DIAMOND));
                // a diamond of the player's own in the same slot
                machine.getUuMatterTank().fill(new net.neoforged.neoforge.fluids.FluidStack(mio_icif_fluids.UUMATTER.get(), 100),
                    net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                machine.getEnergyStorageInternal().setStored(2_000_000L);
                h.assertTrue(machine.addToQueue(diamond, 1), "not added");
            })
            .thenWaitUntil(() -> h.assertTrue(machine.queue().isEmpty() && machine.outputCount(Items.DIAMOND) == machine.network().owed(diamond) + 1, "the player's diamond"))
            .thenExecute(() -> machine.setNetworkEnabled(true))
            .thenWaitUntil(() -> h.assertTrue(!working(h) && stored(h, Items.DIAMOND) == 2 && !machine.network().owes(), "delivered " + stored(h, Items.DIAMOND)))
            .thenIdle(30).thenExecute(() -> {
                h.assertTrue(machine.outputCount(Items.DIAMOND) == 1, "the player's diamond is gone: " + machine.outputCount(Items.DIAMOND));
                paidFor(h, 1000, 2, Items.DIAMOND, machine);
                // taken out by someone: not owed any more
                machine.network().owe(diamond, 1);
                machine.takeOutput(Items.DIAMOND, 1);
                h.assertTrue(!machine.network().owes(), "still owed: " + machine.network().owed(diamond));
            }).thenSucceed();
    }

    /** Cobblestone comes in batches of 64 for 1 mB, still one a tick. Ordered at a terminal it must fit the network; until then the job waits. */
    @GameTest(template = "empty", batch = "ae2_full", timeoutTicks = 1200)
    public static void aFullNetworkIsWaitedFor(GameTestHelper h) {
        network(h, false);
        var machine = replicator(h, A, Items.COBBLESTONE);
        machine.setNetworkEnabled(true);
        long[] start = {0, 0};
        ItemStack cobble = new ItemStack(Items.COBBLESTONE);
        int batch = NetworkCopies.batch(cobble, price(h, Items.COBBLESTONE));
        h.assertTrue(batch == 64, "a batch of " + batch);
        run(h, Items.COBBLESTONE, 10, 100, A).thenWaitUntil(() -> h.assertTrue(machine.network().current() != null, "not taken on"))
            .thenExecute(() -> start[0] = h.getTick())
            .thenWaitUntil(() -> h.assertTrue(machine.network().current() == null, "not made"))
            .thenExecute(() -> {
                h.assertTrue(h.getTick() - start[0] >= 60, "64 in " + (h.getTick() - start[0]) + " ticks");
                h.assertTrue(machine.network().owed(cobble) == 64 && machine.outputCount(Items.COBBLESTONE) == 64, "owed " + machine.network().owed(cobble));
            })
            .thenIdle(30).thenExecute(() -> {
                h.assertTrue(working(h) && machine.network().owed(cobble) == 64 && !machine.canTakeNetworkCopies() == (machine.network().waiting() != null),
                    "the job did not wait: owed " + machine.network().owed(cobble));
                h.assertTrue(stored(h, uu()) == 99, "UU-matter before there is room: " + stored(h, uu()));
                // a second drive: a drive that gets another cell reads all its cells again, also what they have not saved yet
                place(h, DRIVE.west(), ae2("drive"));
                ((DriveBlockEntity) h.getBlockEntity(DRIVE.west())).getInternalInventory().setItemDirect(0, stack(ae2("item_storage_cell_64k")));
            })
            .thenWaitUntil(() -> h.assertTrue(!working(h) && stored(h, Items.COBBLESTONE) == 64 && machine.outputCount(Items.COBBLESTONE) == 0 && !machine.network().owes(),
                "stored " + stored(h, Items.COBBLESTONE)))
            .thenIdle(15).thenExecute(() -> paidFor(h, 100, 64, Items.COBBLESTONE, machine)).thenSucceed();
    }

    /** The player's queue goes first; a pattern that is no longer offered, or inputs that do not fit it, are refused. */
    @GameTest(template = "empty", batch = "ae2_refuse", timeoutTicks = 800)
    public static void itRefusesWhatDoesNotFit(GameTestHelper h) {
        network(h, true);
        var machine = replicator(h, A, Items.DIAMOND);
        machine.setNetworkEnabled(true);
        ItemStack diamond = new ItemStack(Items.DIAMOND);
        h.startSequence().thenWaitUntil(() -> { ready(h, A); h.assertTrue(offers(machine), "nothing is offered"); }).thenExecute(() -> {
            ICraftingProvider provider = (ICraftingProvider) machine.networkLink();
            IPatternDetails details = provider.getAvailablePatterns().getFirst();
            long mb = NetworkCopies.wholeMb(price(h, Items.DIAMOND));
            h.assertTrue(!provider.isBusy() && provider.getPatternPriority() == -10, "busy, or priority " + provider.getPatternPriority());
            h.assertTrue(!provider.pushPattern(details, inputs(uu(), mb - 1)) && !provider.pushPattern(details, inputs(uu(), mb + 1))
                && !provider.pushPattern(details, inputs(AEItemKey.of(Items.DIRT), mb)) && !provider.pushPattern(details, new KeyCounter[0]), "inputs that do not fit");
            // the same pattern, read from its definition (as AE2 does after a restart), is the same
            CompoundTag saved = details.getDefinition().toTag(h.getLevel().registryAccess());
            IPatternDetails read = PatternDetailsHelper.decodePattern(AEItemKey.fromTag(h.getLevel().registryAccess(), saved), h.getLevel());
            h.assertTrue(details.equals(read) && read.hashCode() == details.hashCode() && read.getInputs()[0].getMultiplier() == mb, "read: " + read);
            // a player's row is waiting for UU-matter
            h.assertTrue(machine.addToQueue(diamond, 1), "not added");
            h.assertTrue(provider.isBusy() && !provider.pushPattern(details, inputs(uu(), mb)), "taken on with a queue");
        }).thenIdle(5).thenExecute(() -> {
            ICraftingProvider provider = (ICraftingProvider) machine.networkLink();
            h.assertTrue(provider.isBusy(), "free while it waits for the player's UU-matter");
            machine.removeFromQueue(machine.queue().rows().getFirst().id());
            machine.setPaused(true);
            h.assertTrue(provider.isBusy(), "free while paused");
            machine.setPaused(false);
        }).thenIdle(3).thenExecute(() -> {
            ICraftingProvider provider = (ICraftingProvider) machine.networkLink();
            IPatternDetails details = provider.getAvailablePatterns().getFirst();
            long mb = NetworkCopies.wholeMb(price(h, Items.DIAMOND));
            // no longer allowed, though the list is not new yet
            machine.network().setExcluded(diamond, true);
            h.assertTrue(!provider.pushPattern(details, inputs(uu(), mb)), "taken on without its tick");
            machine.network().setExcluded(diamond, false);
            h.assertTrue(provider.pushPattern(details, inputs(uu(), mb)) && provider.isBusy() && !provider.pushPattern(details, inputs(uu(), mb)), "one at a time");
            h.assertTrue(!machine.canTakeOrder(diamond), "a build order beside it");
        }).thenWaitUntil(() -> h.assertTrue(stored(h, Items.DIAMOND) == 1, "not delivered")).thenSucceed();
    }

    private static KeyCounter[] inputs(AEKey key, long amount) {
        KeyCounter counter = new KeyCounter();
        counter.add(key, amount);
        return new KeyCounter[]{counter};
    }

    /** Ordinary patterns go first, with the rest from UU-matter; with a higher priority it is the other way round. */
    @GameTest(template = "empty", batch = "ae2_priority", timeoutTicks = 800)
    public static void ordinaryPatternsGoFirst(GameTestHelper h) {
        network(h, true);
        place(h, B, ae2("pattern_provider"));
        var machine = replicator(h, A, Items.IRON_INGOT);
        machine.setNetworkEnabled(true);
        var provider = (appeng.blockentity.crafting.PatternProviderBlockEntity) h.getBlockEntity(B);
        ItemStack ordinary = PatternDetailsHelper.encodeProcessingPattern(List.of(new appeng.api.stacks.GenericStack(AEItemKey.of(Items.RAW_IRON), 1)),
            List.of(new appeng.api.stacks.GenericStack(AEItemKey.of(Items.IRON_INGOT), 1)));
        provider.getLogic().getPatternInv().setItemDirect(0, ordinary);
        Future<?>[] future = {null};
        AEItemKey iron = AEItemKey.of(Items.IRON_INGOT);
        h.startSequence().thenWaitUntil(() -> {
            ready(h, A);
            h.assertTrue(grid(h).getCraftingService().getCraftingFor(iron).size() == 2, "patterns: " + grid(h).getCraftingService().getCraftingFor(iron).size());
        }).thenExecute(() -> {
            give(h, uu(), 1000);
            give(h, AEItemKey.of(Items.RAW_IRON), 10);
            future[0] = calculate(h, Items.IRON_INGOT, 30);
        }).thenWaitUntil(() -> {
            @SuppressWarnings("unchecked") ICraftingPlan plan = plan(h, (Future<ICraftingPlan>) future[0]);
            h.assertTrue(!plan.simulation() && plan.usedItems().get(AEItemKey.of(Items.RAW_IRON)) == 10 && plan.usedItems().get(uu()) == 20,
                "raw iron " + plan.usedItems().get(AEItemKey.of(Items.RAW_IRON)) + ", UU-matter " + plan.usedItems().get(uu()));
        }).thenExecute(() -> machine.setNetworkPriority(10))
        .thenWaitUntil(() -> h.assertTrue(((ICraftingProvider) machine.networkLink()).getPatternPriority() == 10, "the priority"))
        .thenIdle(5).thenExecute(() -> future[0] = calculate(h, Items.IRON_INGOT, 30))
        .thenWaitUntil(() -> {
            @SuppressWarnings("unchecked") ICraftingPlan plan = plan(h, (Future<ICraftingPlan>) future[0]);
            h.assertTrue(plan.usedItems().get(AEItemKey.of(Items.RAW_IRON)) == 0 && plan.usedItems().get(uu()) == 30,
                "raw iron " + plan.usedItems().get(AEItemKey.of(Items.RAW_IRON)) + ", UU-matter " + plan.usedItems().get(uu()));
        }).thenSucceed();
    }

    /** The CPU and the machine are saved in the middle of a job, taken away and read again. */
    @GameTest(template = "empty", batch = "ae2_reload", timeoutTicks = 1200)
    public static void aJobGoesOnAfterSavingAndLoading(GameTestHelper h) {
        network(h, true);
        replicator(h, A, Items.DIAMOND).setNetworkEnabled(true);
        long[] before = {0};
        run(h, Items.DIAMOND, 6, 1000, A).thenWaitUntil(() -> h.assertTrue(machine(h, A).getTotalProcessed() >= 2 && machine(h, A).network().current() != null
                && machine(h, A).getProcessedUuBuckets() > 0.005, "made " + machine(h, A).getTotalProcessed()))
            .thenExecute(() -> {
                var registries = h.getLevel().registryAccess();
                for (var cpu : grid(h).getCraftingService().getCpus()) {
                    CompoundTag tag = new CompoundTag();
                    ((CraftingCPUCluster) cpu).writeToNBT(tag, registries);
                    ((CraftingCPUCluster) cpu).readFromNBT(tag, registries);
                    h.assertTrue(cpu.isBusy(), "the CPU lost its job");
                }
                CompoundTag saved = machine(h, A).saveCustomOnly(registries);
                before[0] = machine(h, A).getTotalProcessed();
                double paid = machine(h, A).getProcessedUuBuckets();
                h.getLevel().removeBlockEntity(h.absolutePos(A));
                h.getLevel().setBlock(h.absolutePos(A), Blocks.AIR.defaultBlockState(), 2);
                place(h, A, ResourceLocation.fromNamespaceAndPath("mio_icif", "producer/block_replicator_elc"));
                machine(h, A).loadCustomOnly(saved, registries);
                h.assertTrue(!machine(h, A).hasHeldReplicationData() && machine(h, A).network().current() != null && machine(h, A).getProcessedUuBuckets() == paid,
                    "the machine lost its copy");
            })
            .thenWaitUntil(() -> h.assertTrue(!working(h) && stored(h, Items.DIAMOND) == 6, "delivered " + stored(h, Items.DIAMOND) + ", status " + machine(h, A).statusCode()))
            .thenIdle(30).thenExecute(() -> {
                h.assertTrue(machine(h, A).getTotalProcessed() == 6 && before[0] < 6, "made " + machine(h, A).getTotalProcessed());
                paidFor(h, 1000, 6, Items.DIAMOND, machine(h, A));
            }).thenSucceed();
    }

    /** What the screen may change, and what it is told. */
    @GameTest(template = "empty", batch = "ae2_screen", timeoutTicks = 400)
    public static void theScreenSetsItUp(GameTestHelper h) {
        network(h, true);
        var machine = replicator(h, A, Items.DIAMOND);
        var player = h.makeMockServerPlayerInLevel();
        player.moveTo(h.absolutePos(A.above()).getCenter());
        var menu = (ReplicatorElcMenu) machine.createMenu(7, player.getInventory(), player);
        player.containerMenu = menu;
        ItemStack diamond = new ItemStack(Items.DIAMOND);
        h.startSequence().thenWaitUntil(() -> ready(h)).thenExecute(() -> {
            menu.broadcastChanges();
            h.assertTrue(menu.network() != null && menu.network().available() && !menu.network().enabled() && !menu.network().online()
                && menu.network().priority() == -10, "told: " + menu.network());
            h.assertTrue(menu.act(player, new Action(7, Action.ALLOW, 0, 0, 1)) && !menu.act(player, new Action(7, Action.ALLOW, 0, 0, 2))
                && menu.act(player, new Action(7, Action.PRIORITY, 0, 0, 5)) && !menu.act(player, new Action(7, Action.PRIORITY, 0, 0, 1000))
                && !menu.act(player, new Action(7, Action.PRIORITY, 0, 0, Integer.MIN_VALUE)), "allowing or the priority");
            h.assertTrue(!menu.act(player, new Action(7, Action.OFFER, 0, 0, 0)), "a pattern before the list was sent");
            menu.act(player, new Action(7, Action.WATCH, 0, 0, 1));
            int serial = menu.patterns().serial();
            h.assertTrue(!menu.act(player, new Action(7, Action.OFFER, serial, 1, 0)) && !menu.act(player, new Action(7, Action.OFFER, serial, 0, 3))
                && menu.act(player, new Action(7, Action.OFFER, serial, 0, 0)) && machine.network().excluded(diamond)
                && !menu.patterns().patterns().getFirst().offered() && menu.patterns().serial() == serial + 1, "leaving one out");
            h.assertTrue(!menu.act(player, new Action(7, Action.OFFER, serial, 0, 1)) && menu.act(player, new Action(7, Action.OFFER, serial + 1, 0, 1))
                && !machine.network().excluded(diamond), "a late click");
        }).thenWaitUntil(() -> {
            menu.broadcastChanges();
            h.assertTrue(menu.network().enabled() && menu.network().online() && menu.network().priority() == 5, "told: " + menu.network());
        }).thenExecute(() -> {
            var details = ((ICraftingProvider) machine.networkLink()).getAvailablePatterns().getFirst();
            h.assertTrue(((ICraftingProvider) machine.networkLink()).pushPattern(details, inputs(uu(), NetworkCopies.wholeMb(price(h, Items.DIAMOND)))), "not taken on");
            menu.broadcastChanges();
            var row = menu.queue().rows().getFirst();
            h.assertTrue(row.network() && row.item().is(Items.DIAMOND) && row.total() == 1 && !menu.act(player, new Action(7, Action.REMOVE, 0, row.id(), 0))
                && !menu.act(player, new Action(7, Action.MOVE, 0, row.id(), 1)), "the row: " + row);
        }).thenWaitUntil(() -> h.assertTrue(stored(h, Items.DIAMOND) == 1, "not delivered")).thenSucceed();
    }
}
