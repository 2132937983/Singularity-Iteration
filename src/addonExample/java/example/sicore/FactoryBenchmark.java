package example.sicore;

import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * 0.1.11.437: a factory as players build one, to see what a tick of all of it costs: {@code si.bench.layers} (2) floors of 140
 * machines side by side, each with a barrel of input on top and a barrel for the output under it, a pulling and an ejector
 * upgrade, {@code si.bench.overclockers} (32) overclockers, all on one run of superconducting cable with 5 Creative Generators
 * a floor. Timed: the whole tick of the level (block entities, energy, everything), and of it the energy network. The barrels
 * are filled and emptied between the ticks. Part of {@link PerfBenchmarkGameTests}; run one scenario at a time.
 */
final class FactoryBenchmark {
    private FactoryBenchmark() {}

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(FactoryBenchmark.class);
    private static final int WARMUP = 300, TICKS = Integer.getInteger("si.bench.ticks", 1000), REFILL = 8;
    /** Machine, input item. Every machine has the slot order of its own layout. */
    private static final String[][] KINDS = {
        {"producer/block_powder_elc", "minecraft:cobblestone"},
        {"producer/block_furnace_elc", "minecraft:cobblestone"},
        {"producer/block_compressor_elc", "minecraft:sand"},
        {"producer/block_metal_former", "minecraft:iron_ingot"},
        {"producer/block_recycler_elc", "minecraft:cobblestone"}};

    /** What the machines have to do. */
    enum Load {
        /** Everything flows. */ RUNNING,
        /** The output barrels are full: the machines stand with a full output slot and an ejector that finds no room. */ BLOCKED,
        /** The input barrels are empty: the machines stand empty with a puller that finds nothing. */ EMPTY,
        /** A tenth of the power they want. */ SHORT,
        /** As running, but the first 18 slots of each input barrel hold things the machine does not take. */ MIXED
    }

    private static ServerLevel timed;
    private static long tickStart, gridStart, tickNanos, gridNanos, cpuStart, cpu, allocStart, alloc;
    private static boolean listening;

    private static long allocated() {
        return ((com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean()).getCurrentThreadAllocatedBytes();
    }

    private static void listen() {
        if (listening) return;
        listening = true;
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, LevelTickEvent.Pre.class, e -> {
            if (e.getLevel() != timed) return;
            allocStart = allocated(); cpuStart = ManagementFactory.getThreadMXBean().getCurrentThreadCpuTime();
            tickStart = gridStart = System.nanoTime(); gridNanos = 0;
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, LevelTickEvent.Pre.class, e -> {
            if (e.getLevel() == timed) gridNanos += System.nanoTime() - gridStart;
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, LevelTickEvent.Post.class, e -> {
            if (e.getLevel() == timed) gridStart = System.nanoTime();
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, LevelTickEvent.Post.class, e -> {
            if (e.getLevel() != timed || tickStart == 0) return;
            long now = System.nanoTime();
            gridNanos += now - gridStart; tickNanos = now - tickStart;
            cpu = ManagementFactory.getThreadMXBean().getCurrentThreadCpuTime() - cpuStart; alloc = allocated() - allocStart;
        });
    }

    private static Block block(String path) { return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", path)); }

    private static ItemStack upgrade(String name, int count, Direction to) {
        var stack = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "upgrade/" + name)), count);
        if (to != null) {
            var tag = new CompoundTag();
            tag.putByte("dir", (byte) (to.ordinal() + 1));
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        }
        return stack;
    }

    private static void fill(ServerLevel level, BlockPos at, ItemStack stack, int junk) {
        if (level.getBlockEntity(at) instanceof Container box)
            for (int i = 0; i < box.getContainerSize(); i++) box.setItem(i, i < junk ? new ItemStack(Items.STICK, 64) : stack.copy());
    }

    static Consumer<GameTestHelper> factory(Load load) {
        return h -> {
            listen();
            int layers = Integer.getInteger("si.bench.layers", 2), overclockers = Integer.getInteger("si.bench.overclockers", 32);
            var level = h.getLevel();
            var cable = block("wiring/cable/block_superconducting_cable");
            var generator = block("generator/block_creative_generator");
            List<BlockPos> machines = new ArrayList<>(), generators = new ArrayList<>();
            List<Item> inputs = new ArrayList<>();
            for (int layer = 0; layer < layers; layer++) {
                int y = 2 + layer * 4;
                for (int z = 0; z < 15; z++) h.setBlock(new BlockPos(0, y, z), cable);
                if (layer < layers - 1) for (int up = 1; up < 4; up++) h.setBlock(new BlockPos(0, y + up, 0), cable);
                for (int z = 0; z < 15; z++) {
                    if (z % 3 == 1) {
                        for (int x = 1; x < 15; x++) h.setBlock(new BlockPos(x, y, z), cable);
                        var at = new BlockPos(15, y, z);
                        h.setBlock(at, generator);
                        generators.add(h.absolutePos(at));
                        continue;
                    }
                    for (int x = 1; x < 15; x++) {
                        var kind = KINDS[machines.size() % KINDS.length];
                        var at = new BlockPos(x, y, z);
                        h.setBlock(at.below(), Blocks.BARREL);
                        h.setBlock(at.above(), Blocks.BARREL);
                        h.setBlock(at, block(kind[0]));
                        machines.add(h.absolutePos(at));
                        inputs.add(BuiltInRegistries.ITEM.get(ResourceLocation.parse(kind[1])));
                    }
                }
            }
            long wanted = 0;
            for (int i = 0; i < machines.size(); i++) {
                var be = level.getBlockEntity(machines.get(i));
                var items = (IItemHandlerModifiable) Round33GameTests.call(be, "getItemHandler");
                int slot = (Integer) Round33GameTests.call(be, "getUpgradeSlotStart");
                items.setStackInSlot(slot, upgrade("overclocker_upgrade", overclockers, null));
                items.setStackInSlot(slot + 1, upgrade("ejector_upgrade", 4, Direction.DOWN));
                items.setStackInSlot(slot + 2, upgrade("pulling_upgrade", 4, Direction.UP));
                if (load == Load.BLOCKED) fill(level, machines.get(i).below(), new ItemStack(Items.DIRT, 64), 0);
            }
            var before = new long[]{0};
            long[] total = new long[TICKS], grid = new long[TICKS];
            long[] sums = {0, 0, 0};
            int[] tick = {0};
            timed = level;
            tickStart = 0;
            long[][] counted = {null};
            h.onEachTick(() -> {
                int now = tick[0]++;
                if (now == WARMUP) counted[0] = counters();
                if (now > WARMUP && now <= WARMUP + TICKS) {
                    int i = now - WARMUP - 1;
                    total[i] = tickNanos; grid[i] = gridNanos;
                    sums[0] += cpu; sums[1] += alloc;
                }
                if (now == 10) for (var at : generators) Round33GameTests.call(level.getBlockEntity(at), "configure", 1_000_000_000L, true);
                if (now == WARMUP - 100) {
                    // what the machines draw at full speed, once they are warm
                    long eu = 0;
                    for (var at : machines) eu += (Long) Round33GameTests.call(level.getBlockEntity(at), "getDisplayedEnergyPerTick");
                    long each = Math.max(1, (load == Load.SHORT ? eu / 10 : eu * 2) / generators.size());
                    for (var at : generators) Round33GameTests.call(level.getBlockEntity(at), "configure", each, true);
                    before[0] = eu;
                }
                // every barrel once in REFILL ticks, before its 9 to 27 stacks are used up at 64 items a tick
                for (int i = now % REFILL; i < machines.size(); i += REFILL) {
                    var at = machines.get(i);
                    if (load != Load.EMPTY) fill(level, at.above(), new ItemStack(inputs.get(i), 64), load == Load.MIXED ? 18 : 0);
                    if (load != Load.BLOCKED && level.getBlockEntity(at.below()) instanceof Container out) {
                        if (now > WARMUP) for (int s = 0; s < out.getContainerSize(); s++) sums[2] += out.getItem(s).getCount();
                        out.clearContent();
                    }
                }
                if (now < WARMUP + TICKS) return;
                timed = null;
                // the same work must give the same counts in two versions; the times above are noisy
                long[] after = counters();
                var counts = new StringBuilder();
                for (int i = 0; i < after.length; i++) if (after[i] != counted[0][i])
                    counts.append(' ').append(COUNTERS[i]).append(' ').append((after[i] - counted[0][i]) / TICKS);
                LOG.info("[bench] factory {} | counted a tick:{}", load, counts);
                long[] sorted = total.clone();
                Arrays.sort(sorted);
                double all = Arrays.stream(total).average().orElse(0) / 1000, net = Arrays.stream(grid).average().orElse(0) / 1000;
                LOG.info("[bench] factory {} | {} machines, {} overclockers, want {} EU/t, {} items out a tick | level tick {} us (grid {} us, the rest {} us) | p50 {} us p95 {} us | processor {} us | {} KB a tick | per machine {} ns",
                    load, machines.size(), overclockers, before[0], sums[2] / TICKS, f(all), f(net), f(all - net), f(sorted[TICKS / 2] / 1000.0), f(sorted[TICKS * 95 / 100] / 1000.0),
                    sums[0] / TICKS / 1000, sums[1] / TICKS / 1024, f((all - net) * 1000 / machines.size()));
                for (int k = 0; k < KINDS.length; k++) {
                    BlockEntity be = level.getBlockEntity(machines.get(k));
                    LOG.info("[bench] factory {} | {}: status {}, {} operations in the last tick, stored {} of {}, {} EU/t", load, KINDS[k][0], Round33GameTests.call(be, "processStatus"),
                        Round33GameTests.call(be, "getLastTickOperations"), Round33GameTests.call(Round33GameTests.call(be, "getEnergyStorageInternal"), "getAmount"),
                        Round33GameTests.call(Round33GameTests.call(be, "getEnergyStorageInternal"), "getCapacity"), Round33GameTests.call(be, "getDisplayedEnergyPerTick"));
                }
                h.succeed();
            });
        };
    }

    /** One kind of machine in the sweep: nanoseconds a tick, items used up a tick. */
    private record Kind(String name, double idle, double busy, double used, String input) {}

    /**
     * Every machine with upgrade slots there is, alone: 32 overclockers, an ejector and a pulling upgrade with a barrel each,
     * once with nothing to do and once with the first input that makes it work (found by trying every item). Slowest first.
     */
    static Consumer<GameTestHelper> everyMachine() {
        return h -> {
            var level = h.getLevel();
            var at = h.absolutePos(new BlockPos(2, 2, 2));
            level.setBlockAndUpdate(at.below(), Blocks.BARREL.defaultBlockState());
            level.setBlockAndUpdate(at.above(), Blocks.BARREL.defaultBlockState());
            long began = level.getGameTime();
            List<Kind> kinds = new ArrayList<>();
            // twice, and the second time counts: in the first the code is not compiled yet
            for (int pass = 0; pass < 2; pass++) for (Block block : BuiltInRegistries.BLOCK) {
                var id = BuiltInRegistries.BLOCK.getKey(block);
                if (!id.getNamespace().equals("mio_icif") || !(block instanceof net.minecraft.world.level.block.EntityBlock made)) continue;
                if (!(made.newBlockEntity(at, block.defaultBlockState()) instanceof AbstractProcessingMachineBlockEntity)) continue;
                level.setBlock(at, block.defaultBlockState(), 2);
                if (!(level.getBlockEntity(at) instanceof AbstractProcessingMachineBlockEntity be)) continue;
                try {
                    var kind = measure(level, at, id.getPath(), be);
                    if (pass == 1) kinds.add(kind);
                } catch (RuntimeException | AssertionError failure) {
                    LOG.info("[bench] machine {} left out: {}", id.getPath(), String.valueOf(failure.getMessage()));
                }
                for (var box : new BlockPos[]{at.above(), at.below()}) ((Container) level.getBlockEntity(box)).clearContent();
                level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
            }
            ((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(began);
            kinds.sort(java.util.Comparator.comparingDouble((Kind k) -> -Math.max(k.idle, k.busy)));
            for (var k : kinds) LOG.info("[bench] machine {} | idle {} ns | busy {} ns, {} items used a tick, {}", k.name, f(k.idle), f(k.busy), f(k.used), k.input);
            h.succeed();
        };
    }

    private static Kind measure(ServerLevel level, BlockPos at, String name, AbstractProcessingMachineBlockEntity be) {
        var items = (IItemHandlerModifiable) be.getItemHandler();
        int slot = (Integer) Round33GameTests.call(be, "getUpgradeSlotStart");
        for (var upgrade : List.of(upgrade("overclocker_upgrade", 32, null), upgrade("ejector_upgrade", 4, Direction.DOWN), upgrade("pulling_upgrade", 4, Direction.UP))) {
            while (slot < items.getSlots() && !items.isItemValid(slot, upgrade)) slot++;
            if (slot < items.getSlots()) items.setStackInSlot(slot++, upgrade);
        }
        for (var side : Direction.values()) {
            var tank = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK, at, side);
            if (tank != null) tank.fill(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 1_000_000), net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        }
        double idle = time(level, at, be, null)[0];
        int[] inputs = (int[]) Round33GameTests.call(be, "getInputSlots");
        if (inputs == null || inputs.length == 0) return new Kind(name, idle, 0, 0, "no input");
        for (Item item : BuiltInRegistries.ITEM) {
            var stack = new ItemStack(item, item.getDefaultMaxStackSize());
            if (stack.isEmpty() || !items.isItemValid(inputs[0], stack)) continue;
            items.setStackInSlot(inputs[0], stack.copy());
            for (int i = 0; i < 4; i++) { energy(be); tick(level, at, be); }
            boolean works = items.getStackInSlot(inputs[0]).getCount() < stack.getCount() || be.isWorking();
            items.setStackInSlot(inputs[0], ItemStack.EMPTY);
            if (!works) continue;
            double[] busy = time(level, at, be, stack);
            if (busy[1] > 0) return new Kind(name, idle, busy[0], busy[1], BuiltInRegistries.ITEM.getKey(item).toString());
        }
        return new Kind(name, idle, 0, 0, "no input found");
    }

    private static void energy(AbstractProcessingMachineBlockEntity be) {
        Object store = Round33GameTests.call(be, "getEnergyStorageInternal");
        Round33GameTests.call(store, "setStored", Round33GameTests.call(store, "getCapacity"));
    }

    @SuppressWarnings("unchecked")
    private static void tick(ServerLevel level, BlockPos at, AbstractProcessingMachineBlockEntity be) {
        // the whole sweep runs within one tick of the server: automation and sleep go by the game time
        ((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(level.getGameTime() + 1);
        var state = be.getBlockState();
        var ticker = (net.minecraft.world.level.block.entity.BlockEntityTicker<BlockEntity>) ((net.minecraft.world.level.block.EntityBlock) state.getBlock())
            .getTicker(level, state, (net.minecraft.world.level.block.entity.BlockEntityType<BlockEntity>) be.getType());
        if (ticker != null) ticker.tick(level, at, state, be);
    }

    /** Nanoseconds and used-up items a tick; {@code feed} lies in the barrel above, the output goes to the barrel below. */
    private static double[] time(ServerLevel level, BlockPos at, AbstractProcessingMachineBlockEntity be, ItemStack feed) {
        long nanos = 0, left = 0;
        int warmup = 3000, ticks = 3000;
        for (int i = 0; i < warmup + ticks; i++) {
            if (feed != null && i % REFILL == 0) {
                var in = (Container) level.getBlockEntity(at.above());
                if (i > warmup) for (int s = 0; s < in.getContainerSize(); s++) left += feed.getCount() - in.getItem(s).getCount();
                fill(level, at.above(), feed, 0);
                ((Container) level.getBlockEntity(at.below())).clearContent();
            }
            energy(be);
            long start = System.nanoTime();
            tick(level, at, be);
            if (i >= warmup) nanos += System.nanoTime() - start;
        }
        return new double[]{(double) nanos / ticks, (double) left / ticks};
    }

    private static String f(double v) { return String.format(Locale.ROOT, "%.1f", v); }

    private static final Object[] COUNTERS = kinds();

    private static Class<?> counterClass(String nested) {
        try { return Class.forName("com.miophas.singularity_iteration.core." + "runtime.PerfCounters" + nested); }
        catch (ClassNotFoundException e) { throw new AssertionError(e); }
    }

    private static Object[] kinds() { return counterClass("$Kind").getEnumConstants(); }

    private static long[] counters() {
        try {
            var total = counterClass("").getMethod("total", counterClass("$Kind"));
            long[] all = new long[COUNTERS.length];
            for (int i = 0; i < all.length; i++) all[i] = (Long) total.invoke(null, COUNTERS[i]);
            return all;
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }
}
