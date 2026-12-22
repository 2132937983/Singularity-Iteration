package example.sicore;

import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.api.crop.IPlanter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * 0.1.10.39: tick-cost benchmark of processing machines and crops, meant to run unchanged on older versions too (registry ids,
 * reflection and APIs that already existed in 0.1.10.37). Run alone: {@code ./gradlew runBenchGameTestServer} (namespace
 * si_bench). Each scenario places its blocks, lets the level tick them for a while (warm-up, idle sleep settles), then on each of
 * the next server ticks times one extra pass of every block entity's own ticker with System.nanoTime() (the level keeps ticking
 * them as usual, untimed). Reported: the mean cost of one tick of the whole group, as the median of five windows, and per block.
 */
@GameTestHolder(PerfBenchmarkGameTests.NAMESPACE)
public final class PerfBenchmarkGameTests {
    private PerfBenchmarkGameTests() {}

    static final String NAMESPACE = "si_bench";
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(PerfBenchmarkGameTests.class);
    private static final int MACHINES = 50, WARMUP = 300, WINDOWS = 5, WINDOW = 200, CROP_WINDOW = 256;
    private static final String FURNACE = "mio_icif:producer/block_furnace_elc", CENTRIFUGE = "mio_icif:producer/block_centrifuge_elc";

    @GameTestGenerator
    public static Collection<TestFunction> benchmarks() {
        List<TestFunction> tests = new ArrayList<>();
        tests.add(test("idle_furnaces", () -> machines(FURNACE, false, false, false)));
        tests.add(test("idle_centrifuges", () -> machines(CENTRIFUGE, false, false, false)));
        tests.add(test("active_furnaces", () -> machines(FURNACE, true, true, false)));
        tests.add(test("active_centrifuges", () -> machines(CENTRIFUGE, true, true, false)));
        tests.add(test("starved_furnaces", () -> machines(FURNACE, true, false, true)));
        tests.add(test("crop_field", PerfBenchmarkGameTests::crops));
        // 0.1.11.22: the generators of the 0.1.11.9..21 overhaul (the performance audit)
        tests.add(test("wind_rotors", PerfBenchmarkGameTests::windRotors));
        tests.add(test("water_generators", PerfBenchmarkGameTests::waterGenerators));
        tests.add(test("steam_turbines", PerfBenchmarkGameTests::steamTurbines));
        tests.add(test("water_rotors", PerfBenchmarkGameTests::waterRotors));
        // 0.1.11.23: the energy network (settlement and the terminal), the P2 batch of the performance audit
        tests.add(test("cable_network", () -> network(false)));
        tests.add(test("cable_network_terminal", () -> network(true)));
        // 0.1.11.280: a large base (P0 of the grid performance plan)
        tests.add(test("big_base", () -> bigBase(100, false)));
        // 0.1.11.399: the same base with most machines full, at rest, and as 37 separate networks (a player report)
        tests.add(test("big_base_mostly_full", () -> bigBase(10, false)));
        tests.add(test("big_base_at_rest", () -> bigBase(0, false)));
        tests.add(test("many_networks", () -> bigBase(10, true)));
        // 0.1.11.286: overclocked past one tick (overclock parallel plan)
        tests.add(test("overclocked_machines", () -> overclocked(new String[]{"mio_icif:producer/block_powder_elc", "mio_icif:producer/block_recycler_elc"},
            Items.COBBLESTONE, "macerators + recyclers")));
        // audit 2: a machine without its own batch (one doWork per operation) and a bank of si.bench.bank BatBoxes
        tests.add(test("overclocked_formers", () -> overclocked(new String[]{"mio_icif:producer/block_metal_former", "mio_icif:producer/block_metal_former"},
            Items.IRON_INGOT, "metal formers")));
        tests.add(test("storage_bank", PerfBenchmarkGameTests::storageBank));
        // 0.1.11.300: induction furnaces asked by an exporter for 32 kinds of item every tick (a player report)
        tests.add(test("probed_inductions", PerfBenchmarkGameTests::probedInductions));
        // 0.1.11.357: induction furnaces left alone (cold, and hot so they cool), working, and overclocked past one smelting a tick
        tests.add(test("idle_inductions", () -> inductions(false, false, 0)));
        tests.add(test("cooling_inductions", () -> inductions(false, true, 0)));
        tests.add(test("active_inductions", () -> inductions(true, true, 0)));
        tests.add(test("overclocked_inductions", () -> inductions(true, true, Integer.getInteger("si.bench.overclockers", 32))));
        // 0.1.11.361 (structure review, group 3): machines without their own batch or sleep, idle (no input, full buffer) and
        // overclocked (si.bench.overclockers, default 32) with their input topped up
        String[][] kinds = {
            {"blast_furnaces", "mio_icif:producer/block_blast_furnace_elc", "minecraft:deepslate_iron_ore"},
            {"advanced_formers", "mio_icif:producer/block_metal_former_advanced", "minecraft:iron_ingot"},
            {"advanced_macerators", "mio_icif:producer/block_powder_advanced_elc", "minecraft:cobblestone"},
            {"advanced_compressors", "mio_icif:producer/block_compressor_advanced_elc", "minecraft:sand"},
            {"block_cutters", "mio_icif:producer/block_block_cutter", null},
            {"magnetizers", "mio_icif:producer/block_magnetizer", null},
            {"molecular_transformers", "mio_icif:producer/block_molecular_transformer", null},
            {"electrolyzers", "mio_icif:producer/block_electrolyzer_elc", null},
            {"neutron_polymerizers", "mio_icif:producer/block_neutron_polymerizer", null}};
        for (String[] k : kinds) {
            tests.add(test("idle_" + k[0], () -> kind(k[1], null, 0)));
            if (k[2] != null) tests.add(test("overclocked_" + k[0], () -> kind(k[1], k[2], Integer.getInteger("si.bench.overclockers", 32))));
        }
        // 0.1.11.437: a whole factory (machines, barrels, item upgrades and one energy network), see FactoryBenchmark
        for (var load : FactoryBenchmark.Load.values())
            tests.add(test("factory_" + load.name().toLowerCase(java.util.Locale.ROOT), () -> FactoryBenchmark.factory(load)));
        tests.add(test("every_machine", FactoryBenchmark::everyMachine));
        // -Dsi.bench.only=big_base,cable_network: run only these scenarios
        String only = System.getProperty("si.bench.only", "");
        if (!only.isBlank()) {
            var keep = java.util.Set.of(only.split(","));
            tests.removeIf(t -> keep.stream().noneMatch(k -> t.testName().equals("perfbenchmarkgametests." + k.trim())));
        }
        return tests;
    }

    private static TestFunction test(String name, java.util.function.Supplier<Consumer<GameTestHelper>> body) {
        return new TestFunction("bench_" + name, "perfbenchmarkgametests." + name, NAMESPACE + ":empty", 2_400, 0, true, body.get());
    }

    private static ResourceLocation id(String path) { return ResourceLocation.parse(path); }

    private static Object call(Object target, String name, Object... args) { return Round33GameTests.call(target, name, args); }

    @SuppressWarnings("deprecation")
    private static void setEu(BlockEntity be, long eu) { call(call(be, "getEnergyStorageInternal"), "setStored", eu); }

    @SuppressWarnings("deprecation")
    private static long capacity(BlockEntity be) { return (Long) call(call(be, "getEnergyStorageInternal"), "getCapacity"); }

    private static void setField(Object target, String name, Object value) {
        try {
            for (Class<?> k = target.getClass(); k != null; k = k.getSuperclass()) {
                try { var f = k.getDeclaredField(name); f.setAccessible(true); f.set(target, value); return; }
                catch (NoSuchFieldException next) { /* superclass */ }
            }
        } catch (IllegalAccessException e) { throw new AssertionError(e); }
        throw new AssertionError("no field " + name);
    }

    /** One timed pass: every block entity's own ticker once; returns the nanoseconds. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static long pass(GameTestHelper h, List<BlockPos> positions) {
        var level = h.getLevel();
        long start = System.nanoTime();
        for (BlockPos at : positions) {
            BlockEntity be = level.getBlockEntity(at);
            if (be == null) continue;
            BlockState state = be.getBlockState();
            BlockEntityTicker ticker = state.getTicker(level, (BlockEntityType) be.getType());
            if (ticker != null) ticker.tick(level, at, state, be);
        }
        return System.nanoTime() - start;
    }

    /** Warm-up, then WINDOWS windows of {@code window} timed passes; logs the result and succeeds. */
    private static void measure(GameTestHelper h, String scenario, List<BlockPos> positions, int window, Runnable beforeEachTick) {
        measure(h, scenario, positions, window, beforeEachTick, null);
    }

    /** As above; {@code timed} runs after the tickers inside the timing (0.1.11.300). */
    private static void measure(GameTestHelper h, String scenario, List<BlockPos> positions, int window, Runnable beforeEachTick, Runnable timed) {
        int total = WARMUP + WINDOWS * window;
        long[] sums = new long[WINDOWS];
        long[] all = new long[WINDOWS * window];
        int[] tick = {0};
        // audit 2: -PsiBenchProfile samples the timed passes (top frame <- innermost mod frame)
        java.util.Map<String, int[]> profile = new java.util.HashMap<>();
        boolean[] inPass = {false};
        Thread serverThread = Thread.currentThread();
        if (Boolean.getBoolean("si.bench.profile")) {
            Thread sampler = new Thread(() -> {
                while (tick[0] < total) {
                    if (inPass[0]) {
                        StackTraceElement[] st = serverThread.getStackTrace();
                        if (inPass[0] && st.length > 0) {
                            String mod = "";
                            for (int i = 0; i < st.length && i < 80; i++)
                                if (st[i].getClassName().contains("singularity_iteration")) { mod = st[i].getClassName().substring(st[i].getClassName().lastIndexOf('.') + 1) + "." + st[i].getMethodName() + ":" + st[i].getLineNumber(); break; }
                            String key = st[0].getClassName().substring(st[0].getClassName().lastIndexOf('.') + 1) + "." + st[0].getMethodName() + " <- " + mod;
                            synchronized (profile) { profile.computeIfAbsent(key, k -> new int[1])[0]++; }
                            String modKey = "MOD " + mod;
                            synchronized (profile) { profile.computeIfAbsent(modKey, k -> new int[1])[0]++; }
                        }
                    }
                    try { Thread.sleep(0, 200_000); } catch (InterruptedException e) { return; }
                }
            }, "si-bench-sampler2");
            sampler.setDaemon(true);
            sampler.start();
        }
        h.onEachTick(() -> {
            int now = tick[0]++;
            if (beforeEachTick != null) beforeEachTick.run();
            if (now < WARMUP) return;
            if (now >= total) return;
            inPass[0] = true;
            long ns = pass(h, positions);
            if (timed != null) {
                long t0 = System.nanoTime();
                timed.run();
                ns += System.nanoTime() - t0;
            }
            inPass[0] = false;
            if (now == total - 1) synchronized (profile) {
                profile.entrySet().stream().sorted((x, y) -> y.getValue()[0] - x.getValue()[0]).limit(45)
                    .forEach(e -> LOG.info("[profile] {} {}", e.getValue()[0], e.getKey()));
            }
            sums[(now - WARMUP) / window] += ns;
            all[now - WARMUP] = ns;
            if (now == total - 1) {
                double[] means = new double[WINDOWS];
                for (int w = 0; w < WINDOWS; w++) means[w] = sums[w] / (double) window;
                double[] sorted = means.clone();
                Arrays.sort(sorted);
                long[] samples = all.clone();
                Arrays.sort(samples);
                double median = sorted[WINDOWS / 2];
                StringBuilder windows = new StringBuilder();
                for (double m : means) windows.append(windows.length() == 0 ? "" : " / ").append(String.format("%.1f", m / 1000));
                LOG.info("[bench] {} | blocks {} | mean per tick {} us (windows {} us) | p50 {} us p95 {} us | per block {} ns",
                    scenario, positions.size(), String.format("%.1f", median / 1000), windows,
                    String.format("%.1f", samples[samples.length / 2] / 1000.0), String.format("%.1f", samples[samples.length * 95 / 100] / 1000.0),
                    String.format("%.0f", median / positions.size()));
                h.succeed();
            }
        });
    }

    /**
     * 50 machines, 2 blocks apart, no cables. {@code input}: 64 cobblestone each. {@code fed}: the energy buffer is filled on every
     * tick (outside the timing). {@code starved}: only enough energy for one tick of work every second tick, so the machine starts
     * and stops all the time (lamp flicker). Without input the buffer is filled once.
     */
    private static Consumer<GameTestHelper> machines(String machine, boolean input, boolean fed, boolean starved) {
        return h -> {
            List<BlockPos> positions = new ArrayList<>();
            for (int i = 0; i < MACHINES; i++) {
                BlockPos at = new BlockPos((i % 10) * 2, 1, (i / 10) * 2);
                h.setBlock(at, BuiltInRegistries.BLOCK.get(id(machine)));
                positions.add(h.absolutePos(at));
            }
            var level = h.getLevel();
            for (BlockPos at : positions) {
                BlockEntity be = level.getBlockEntity(at);
                if (machine.equals(CENTRIFUGE)) setField(be, "heatStorage", 5000);   // a centrifuge that ran before: hot
                setEu(be, capacity(be));
                if (input) ((IItemHandler) call(be, "getItemHandler")).insertItem(0, new ItemStack(Items.COBBLESTONE, 64), false);
            }
            String scenario = (input ? fed ? "active " : "starved " : "idle ") + (machine.equals(FURNACE) ? "electric furnaces" : "thermal centrifuges");
            int[] tick = {0};
            measure(h, scenario, positions, WINDOW, !input ? null : () -> {
                int now = tick[0]++;
                for (BlockPos at : positions) {
                    BlockEntity be = level.getBlockEntity(at);
                    if (be == null) continue;
                    if (fed) setEu(be, capacity(be));
                    else if (starved) setEu(be, now % 2 == 0 ? 8 : 0);   // a little energy every second tick
                }
            });
        };
    }

    /**
     * 0.1.11.286: 50 macerators (cobblestone to gravel) and 50 recyclers, each with {@code si.bench.overclockers} (default 32)
     * overclockers, so one operation is far shorter than a tick. Before each tick (outside the timing) the input is topped up to
     * 64, the output emptied and the buffer filled; the log line adds the operations (inputs used) per machine and tick.
     */
    private static Consumer<GameTestHelper> overclocked(String[] kinds, net.minecraft.world.item.Item input, String label) {
        return h -> {
            int overclockers = Integer.getInteger("si.bench.overclockers", 32);
            int[] outputSlot = {2, 2};
            List<BlockPos> positions = new ArrayList<>();
            int[] kindOf = new int[100];
            for (int i = 0; i < 100; i++) {
                BlockPos at = new BlockPos((i % 10) * 2, 1, (i / 10) * 2);
                kindOf[i] = i % 2;
                h.setBlock(at, BuiltInRegistries.BLOCK.get(id(kinds[kindOf[i]])));
                positions.add(h.absolutePos(at));
            }
            var level = h.getLevel();
            var oc = BuiltInRegistries.ITEM.get(id("mio_icif:upgrade/overclocker_upgrade"));
            for (BlockPos at : positions) {
                BlockEntity be = level.getBlockEntity(at);
                var items = (net.neoforged.neoforge.items.IItemHandlerModifiable) call(be, "getItemHandler");
                int start = (Integer) call(be, "getUpgradeSlotStart");
                for (int left = overclockers, slot = start; left > 0; slot++) {
                    int n = Math.min(left, oc.getDefaultMaxStackSize());
                    items.setStackInSlot(slot, new ItemStack(oc, n));
                    left -= n;
                }
            }
            long[] made = {0};
            int[] tick = {0};
            Runnable refill = () -> {
                int now = tick[0]++;
                for (int i = 0; i < positions.size(); i++) {
                    BlockEntity be = level.getBlockEntity(positions.get(i));
                    if (be == null) continue;
                    var items = (net.neoforged.neoforge.items.IItemHandlerModifiable) call(be, "getItemHandler");
                    int used = 64 - items.getStackInSlot(0).getCount();
                    if (now > WARMUP) made[0] += used;
                    items.setStackInSlot(outputSlot[kindOf[i]], ItemStack.EMPTY);
                    items.setStackInSlot(0, new ItemStack(input, 64));
                    setEu(be, capacity(be));
                }
                if (now == WARMUP + WINDOWS * WINDOW - 1) {
                    LOG.info("[bench] overclocked machines | overclockers {} | operations per machine and tick {}", overclockers,
                        String.format("%.2f", made[0] / (double) positions.size() / (WINDOWS * WINDOW)));
                    for (int k = 0; k < 2; k++) {
                        BlockEntity be = level.getBlockEntity(positions.get(k));
                        LOG.info("[bench] {}: status {} stored {} capacity {} EU/t {} ticks/op {}", kinds[k], call(be, "processStatus"),
                            call(call(be, "getEnergyStorageInternal"), "getAmount"), capacity(be), call(be, "getEffectiveEnergyPerTick"), call(be, "getTicksPerOperation"));
                    }
                }
            };
            measure(h, "overclocked " + label + " (" + overclockers + " overclockers)", positions, WINDOW, refill);
        };
    }

    /**
     * 0.1.11.361: 50 machines of one kind. With {@code input} (an item id) its first input slot is topped up to 64, the output
     * slots emptied and the buffer filled before each tick (outside the timing), with {@code overclockers} in the upgrade
     * slots; the log adds the inputs used per machine and tick. Without input they stand with a full buffer. Run one at a time.
     */
    private static Consumer<GameTestHelper> kind(String machine, String input, int overclockers) {
        return h -> {
            Block block = BuiltInRegistries.BLOCK.get(id(machine));
            if (block == Blocks.AIR) { h.fail("no block " + machine); return; }
            List<BlockPos> positions = new ArrayList<>();
            for (int i = 0; i < MACHINES; i++) {
                BlockPos at = new BlockPos((i % 10) * 2, 1, (i / 10) * 2);
                h.setBlock(at, block);
                positions.add(h.absolutePos(at));
            }
            var level = h.getLevel();
            var oc = BuiltInRegistries.ITEM.get(id("mio_icif:upgrade/overclocker_upgrade"));
            var in = input == null ? null : BuiltInRegistries.ITEM.get(id(input));
            int[] inSlot = new int[MACHINES];
            int[][] outSlots = new int[MACHINES][];
            for (int i = 0; i < MACHINES; i++) {
                BlockEntity be = level.getBlockEntity(positions.get(i));
                setEu(be, capacity(be));
                if (in == null) continue;
                var items = (net.neoforged.neoforge.items.IItemHandlerModifiable) call(be, "getItemHandler");
                inSlot[i] = ((int[]) call(be, "getInputSlots"))[0];
                outSlots[i] = (int[]) call(be, "getOutputSlots");
                if (overclockers > 0) items.setStackInSlot((Integer) call(be, "getUpgradeSlotStart"), new ItemStack(oc, overclockers));
            }
            long[] used = {0};
            int[] tick = {0};
            String name = machine.substring(machine.indexOf('/') + 1);
            Runnable refill = in == null ? null : () -> {
                int now = tick[0]++;
                for (int i = 0; i < MACHINES; i++) {
                    BlockEntity be = level.getBlockEntity(positions.get(i));
                    if (be == null) continue;
                    var items = (net.neoforged.neoforge.items.IItemHandlerModifiable) call(be, "getItemHandler");
                    if (now > WARMUP) used[0] += 64 - items.getStackInSlot(inSlot[i]).getCount();
                    for (int o : outSlots[i]) items.setStackInSlot(o, ItemStack.EMPTY);
                    items.setStackInSlot(inSlot[i], new ItemStack(in, 64));
                    setEu(be, capacity(be));
                }
                if (now == WARMUP + WINDOWS * WINDOW - 1) {
                    BlockEntity be = level.getBlockEntity(positions.get(0));
                    LOG.info("[bench] {} | inputs used per machine and tick {} | runs parallel {}", name,
                        String.format("%.3f", used[0] / (double) MACHINES / (WINDOWS * WINDOW)), call(be, "runsParallel"));
                }
            };
            measure(h, (in == null ? "idle " : "overclocked (" + overclockers + ") ") + name, positions, WINDOW, refill);
        };
    }

    /**
     * 0.1.11.357: 50 induction furnaces. {@code input}: both lanes working (raw iron and sand), topped up, emptied and fed before
     * each tick (outside the timing); without it they stand empty with a full buffer. {@code hot}: they start at 1,600 degrees (a
     * furnace that just ran: it cools for minutes). {@code overclockers} in the upgrade slots. The log adds the smeltings per
     * furnace and tick, so a change can be checked to smelt as much as before. Run one at a time (-PsiBenchOnly=...): the
     * grids of scenarios run together overlap.
     */
    private static Consumer<GameTestHelper> inductions(boolean input, boolean hot, int overclockers) {
        return h -> {
            List<BlockPos> positions = new ArrayList<>();
            for (int i = 0; i < MACHINES; i++) {
                BlockPos at = new BlockPos((i % 10) * 2, 1, (i / 10) * 2);
                h.setBlock(at, BuiltInRegistries.BLOCK.get(id("mio_icif:producer/block_induction_elc")));
                positions.add(h.absolutePos(at));
            }
            var level = h.getLevel();
            var oc = BuiltInRegistries.ITEM.get(id("mio_icif:upgrade/overclocker_upgrade"));
            for (BlockPos at : positions) {
                BlockEntity be = level.getBlockEntity(at);
                var items = (net.neoforged.neoforge.items.IItemHandlerModifiable) call(be, "getItemHandler");
                int start = (Integer) call(be, "getUpgradeSlotStart");
                for (int left = overclockers, slot = start; left > 0; slot++) {
                    int n = Math.min(left, oc.getDefaultMaxStackSize());
                    items.setStackInSlot(slot, new ItemStack(oc, n));
                    left -= n;
                }
                if (hot) setField(be, "temperature", 1600.0D);
                setEu(be, capacity(be));
            }
            String scenario = (input ? overclockers > 0 ? "overclocked (" + overclockers + ")" : "active" : hot ? "cooling" : "idle") + " induction furnaces";
            long[] made = {0};
            int[] tick = {0};
            Runnable refill = !input ? null : () -> {
                int now = tick[0]++;
                for (BlockPos at : positions) {
                    BlockEntity be = level.getBlockEntity(at);
                    if (be == null) continue;
                    var items = (net.neoforged.neoforge.items.IItemHandlerModifiable) call(be, "getItemHandler");
                    if (now > WARMUP) made[0] += 128 - items.getStackInSlot(0).getCount() - items.getStackInSlot(1).getCount();
                    items.setStackInSlot(0, new ItemStack(Items.RAW_IRON, 64));
                    items.setStackInSlot(1, new ItemStack(Items.SAND, 64));
                    items.setStackInSlot(3, ItemStack.EMPTY);
                    items.setStackInSlot(4, ItemStack.EMPTY);
                    setEu(be, capacity(be));
                }
                if (now == WARMUP + WINDOWS * WINDOW - 1)
                    LOG.info("[bench] {} | smeltings per furnace and tick {}", scenario,
                        String.format("%.3f", made[0] / (double) positions.size() / (WINDOWS * WINDOW)));
            };
            measure(h, scenario, positions, WINDOW, refill);
        };
    }

    /**
     * 0.1.11.300: 22 induction furnaces, both lanes working on different items (raw iron and sand), fed and emptied every tick.
     * Timed: their own ticks plus what an exporter does each tick: ask both input slots of every furnace (through the block's
     * item capability, as a pipe or an ME interface does) whether each of 32 kinds of item may go in, half of them smeltable.
     */
    private static Consumer<GameTestHelper> probedInductions() {
        return h -> {
            List<BlockPos> positions = new ArrayList<>();
            for (int i = 0; i < 22; i++) {
                BlockPos at = new BlockPos((i % 11) * 2, 1, (i / 11) * 2);
                h.setBlock(at, BuiltInRegistries.BLOCK.get(id("mio_icif:producer/block_induction_elc")));
                positions.add(h.absolutePos(at));
            }
            var level = h.getLevel();
            var kinds = List.of(Items.RAW_IRON, Items.RAW_GOLD, Items.RAW_COPPER, Items.IRON_ORE, Items.GOLD_ORE, Items.COPPER_ORE, Items.SAND,
                Items.COBBLESTONE, Items.OAK_LOG, Items.BIRCH_LOG, Items.CLAY_BALL, Items.CACTUS, Items.KELP, Items.POTATO, Items.BEEF, Items.PORKCHOP,
                Items.NETHERRACK, Items.STONE_BRICKS, Items.DIRT, Items.STICK, Items.DIAMOND, Items.EMERALD, Items.COAL, Items.REDSTONE, Items.GLASS,
                Items.BRICK, Items.FLINT, Items.GRAVEL, Items.FEATHER, Items.STRING, Items.BONE, Items.ARROW);
            List<ItemStack> asked = kinds.stream().map(k -> new ItemStack(k, 16)).toList();
            List<IItemHandler> handlers = new ArrayList<>();
            for (BlockPos at : positions)
                handlers.add(level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, at, net.minecraft.core.Direction.UP));
            long[] probeNs = {0};
            int[] accepted = {0};
            int[] tick = {0};
            Runnable refill = () -> {
                int now = tick[0]++;
                for (BlockPos at : positions) {
                    BlockEntity be = level.getBlockEntity(at);
                    if (be == null) continue;
                    var items = (net.neoforged.neoforge.items.IItemHandlerModifiable) call(be, "getItemHandler");
                    items.setStackInSlot(0, new ItemStack(Items.RAW_IRON, 64));
                    items.setStackInSlot(1, new ItemStack(Items.SAND, 64));
                    items.setStackInSlot(3, ItemStack.EMPTY);
                    items.setStackInSlot(4, ItemStack.EMPTY);
                    setEu(be, capacity(be));
                }
                if (now == WARMUP + WINDOWS * WINDOW - 1)
                    LOG.info("[bench] probed induction furnaces | probes per tick {} | of them accepted {} | probes alone {} us per tick",
                        positions.size() * 2 * asked.size(), accepted[0] / Math.max(1, now - WARMUP),
                        String.format("%.1f", probeNs[0] / 1000.0 / Math.max(1, now - WARMUP)));
            };
            Runnable probe = () -> {
                long t0 = System.nanoTime();
                int ok = 0;
                for (IItemHandler handler : handlers) {
                    if (handler == null) continue;
                    for (ItemStack stack : asked) {
                        if (handler.isItemValid(0, stack)) ok++;
                        if (handler.isItemValid(1, stack)) ok++;
                    }
                }
                accepted[0] += ok;
                probeNs[0] += System.nanoTime() - t0;
            };
            measure(h, "probed induction furnaces (22, 32 kinds, both lanes)", positions, WINDOW, refill, probe);
        };
    }

    /** Audit 2: si.bench.bank (1024) BatBoxes in one block (16 wide, 8 deep): one bank, no cables; timed: the boxes' own ticks. */
    private static Consumer<GameTestHelper> storageBank() {
        return h -> {
            int n = Integer.getInteger("si.bench.bank", 1024);
            var batbox = BuiltInRegistries.BLOCK.get(id("mio_icif:wiring/block_bat_box"));
            List<BlockPos> positions = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                BlockPos at = new BlockPos(i % 16, 1 + i / 128, (i / 16) % 8);
                h.setBlock(at, batbox);
                positions.add(h.absolutePos(at));
            }
            int[] tick = {0};
            measure(h, "storage bank of " + n + " BatBoxes (bank size " + call(h.getLevel().getBlockEntity(positions.get(0)), "getBankSize") + " at start)",
                positions, WINDOW, () -> {
                    if (tick[0]++ == WARMUP) LOG.info("[bench] storage bank | bank size {}", call(h.getLevel().getBlockEntity(positions.get(0)), "getBankSize"));
                });
        };
    }

    /** A 20 x 20 field of wheat on crop sticks (farmland under them, water and nutrients full): 400 crop block entities. */
    private static Consumer<GameTestHelper> crops() {
        return h -> {
            var wheat = MioIcifAPI.instance().getCropAPI().getPlant("mio_icif", "wheat");
            List<BlockPos> positions = new ArrayList<>();
            for (int x = 0; x < 20; x++) for (int z = 0; z < 20; z++) {
                BlockPos at = new BlockPos(x, 1, z);
                h.setBlock(at.below(), Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 7));
                h.setBlock(at, BuiltInRegistries.BLOCK.get(id("mio_icif:crop/stick")));
                IPlanter crop = (IPlanter) h.getBlockEntity(at);
                crop.setPlant(wheat);
                crop.setGrowthStage(1 + (x + z) % 3);
                crop.setGrowthSpeed(10 + (x * 7 + z) % 20);
                crop.setYield(5 + (x + z * 3) % 20);
                crop.setResilience((x * z) % 25);
                crop.setWater(200);
                crop.setNutrients(100);
                positions.add(h.absolutePos(at));
            }
            measure(h, "crop field (wheat)", positions, CROP_WINDOW, null);
        };
    }

    private static Object field(Object target, String name) {
        for (Class<?> k = target.getClass(); k != null; k = k.getSuperclass()) {
            try { var f = k.getDeclaredField(name); f.setAccessible(true); return f.get(target); }
            catch (NoSuchFieldException next) { /* superclass */ }
            catch (IllegalAccessException e) { throw new AssertionError(e); }
        }
        throw new AssertionError("no field " + name);
    }

    private static ItemStack item(String path) { return new ItemStack(BuiltInRegistries.ITEM.get(id(path))); }

    /** 20 kinetic wind generators with carbon rotors (diameter 11), 24 blocks apart in the air, a kinetic generator behind each. */
    private static Consumer<GameTestHelper> windRotors() {
        return h -> {
            List<BlockPos> positions = new ArrayList<>();
            for (int i = 0; i < 20; i++) {
                BlockPos at = new BlockPos((i % 5) * 24, 30, (i / 5) * 40);
                h.setBlock(at, BuiltInRegistries.BLOCK.get(id("mio_icif:kugenerator/block_wind_kinetic_generator")));
                call(h.getBlockEntity(at), "setRotorStack", item("mio_icif:rotors/item_carbon_rotor"));
                positions.add(h.absolutePos(at));
            }
            measure(h, "kinetic wind generators (carbon rotors)", positions, WINDOW, null);
        };
    }

    /** 50 electric water generators, each with a water source in front. */
    private static Consumer<GameTestHelper> waterGenerators() {
        return h -> {
            List<BlockPos> positions = new ArrayList<>();
            for (int i = 0; i < MACHINES; i++) {
                BlockPos at = new BlockPos((i % 10) * 3, 1, (i / 10) * 3);
                h.setBlock(at, BuiltInRegistries.BLOCK.get(id("mio_icif:generator/block_water_generator")));
                var facing = h.getBlockState(at).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING);
                h.setBlock(at.relative(facing), Blocks.WATER);
                positions.add(h.absolutePos(at));
            }
            var level = h.getLevel();
            measure(h, "water generators", positions, WINDOW, () -> {
                for (BlockPos at : positions) if (level.getBlockEntity(at) != null) setEu(level.getBlockEntity(at), 0);
            });
        };
    }

    /** 20 steam turbines (EU) full of steam, a condenser beside every other one, the storage emptied each tick. */
    private static Consumer<GameTestHelper> steamTurbines() {
        return h -> {
            List<BlockPos> positions = new ArrayList<>();
            var steam = BuiltInRegistries.FLUID.get(id("mio_icif:steam"));
            for (int i = 0; i < 20; i++) {
                BlockPos at = new BlockPos((i % 5) * 3, 1, (i / 5) * 3);
                h.setBlock(at, BuiltInRegistries.BLOCK.get(id("mio_icif:generator/block_steam_turbine")));
                if (i % 2 == 0) h.setBlock(at.east(), BuiltInRegistries.BLOCK.get(id("mio_icif:producer/block_condenser")));
                positions.add(h.absolutePos(at));
            }
            var level = h.getLevel();
            measure(h, "steam turbines (half with a condenser)", positions, WINDOW, () -> {
                for (BlockPos at : positions) {
                    var be = level.getBlockEntity(at);
                    if (be == null) continue;
                    setEu(be, 0);
                    var tank = (net.neoforged.neoforge.fluids.capability.IFluidHandler) field(be, "fuelTank");
                    tank.fill(new net.neoforged.neoforge.fluids.FluidStack(steam, 2000), net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                }
            });
        };
    }

    /** 20 kinetic water generators with carbon rotors in a plane of water (diameter 11 discs). */
    private static Consumer<GameTestHelper> waterRotors() {
        return h -> {
            List<BlockPos> positions = new ArrayList<>();
            for (int i = 0; i < 20; i++) {
                BlockPos at = new BlockPos((i % 5) * 14, 8, (i / 5) * 4 + 2);
                h.setBlock(at, BuiltInRegistries.BLOCK.get(id("mio_icif:kugenerator/block_water_kinetic_generator")));
                for (int dx = -5; dx <= 5; dx++) for (int dy = -5; dy <= 5; dy++) h.setBlock(at.offset(dx, dy, -1), Blocks.WATER);
                call(h.getBlockEntity(at), "setRotorStack", item("mio_icif:rotors/item_carbon_rotor"));
                positions.add(h.absolutePos(at));
            }
            measure(h, "kinetic water generators (carbon rotors, water discs)", positions, WINDOW, null);
        };
    }

    // ---- 0.1.11.23: the energy network ------------------------------------------------------------------------------

    /** The level being timed, and the start of the timed part of its END (between the HIGH and LOWEST listeners). */
    private static volatile net.minecraft.server.level.ServerLevel timedLevel;
    private static long settleStart, settleNanos;
    private static boolean listening;

    private static final int ROWS = Integer.getInteger("si.bench.rows", 20), ROW = 16;
    /** 0.1.11.280: the START part of the level tick (the engine's beforeLevel), timed like the END. */
    private static long startStart, startNanos;
    /** 0.1.11.399: the bytes the server thread allocated in the two timed parts. */
    private static long allocStart, allocBytes;
    /** 0.1.11.399: the processor time of the server thread in the two timed parts (other programs do not disturb it). */
    private static long cpuStart, cpuNanos;
    private static void timed(boolean start) {
        long bytes = allocated(), cpu = java.lang.management.ManagementFactory.getThreadMXBean().getCurrentThreadCpuTime();
        if (start) { allocStart = bytes; cpuStart = cpu; } else { allocBytes += bytes - allocStart; cpuNanos += cpu - cpuStart; }
    }

    private static long allocated() {
        return ((com.sun.management.ThreadMXBean) java.lang.management.ManagementFactory.getThreadMXBean()).getCurrentThreadAllocatedBytes();
    }

    private static synchronized void listen() {
        if (listening) return;
        listening = true;
        var bus = net.neoforged.neoforge.common.NeoForge.EVENT_BUS;
        bus.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, net.neoforged.neoforge.event.tick.LevelTickEvent.Pre.class, e -> {
            if (e.getLevel() == timedLevel) { timed(true); startStart = System.nanoTime(); }
        });
        bus.addListener(net.neoforged.bus.api.EventPriority.LOWEST, net.neoforged.neoforge.event.tick.LevelTickEvent.Pre.class, e -> {
            if (e.getLevel() == timedLevel && startStart != 0) { startNanos += System.nanoTime() - startStart; startStart = 0; timed(false); }
        });
        bus.addListener(net.neoforged.bus.api.EventPriority.HIGH, net.neoforged.neoforge.event.tick.LevelTickEvent.Post.class, e -> {
            if (e.getLevel() == timedLevel) { timed(true); settleStart = System.nanoTime(); }
        });
        bus.addListener(net.neoforged.bus.api.EventPriority.LOWEST, net.neoforged.neoforge.event.tick.LevelTickEvent.Post.class, e -> {
            if (e.getLevel() == timedLevel && settleStart != 0) { settleNanos = System.nanoTime() - settleStart; settleStart = 0; timed(false); }
        });
    }

    /**
     * A 339-block glass fibre cable run (a standing serpentine) with 16 sources (32 EU/t each, topped up every tick) along its
     * first row and 16 sinks (drained every tick) along its last, so every delivery crosses about 300 to 339 cables; {@code terminal}: an energy terminal on the run. Timed: one pass
     * of the block entities (the terminal's own tick) plus the energy settlement at the level's END, as measured by
     * listeners around it (it runs at LOW priority).
     */
    private static Consumer<GameTestHelper> network(boolean terminal) {
        return h -> {
            listen();
            var cable = BuiltInRegistries.BLOCK.get(id(System.getProperty("si.bench.cable", "mio_icif:wiring/cable/block_glass_cable")));
            var level = h.getLevel();
            List<BlockPos> sources = new ArrayList<>(), sinks = new ArrayList<>(), timed = new ArrayList<>();
            // a serpentine standing in a 16 x 40 wall: the engine settles only when every conductor chunk ticks, and the test
            // server ticks only the chunks around the test. 20 rows of 16 cables at y 2, 4 .. 40, joined at alternate ends;
            // the sources beside row 0 (z 1), the sinks beside the last (z 3)
            List<BlockPos> run = new ArrayList<>();
            for (int row = 0; row < ROWS; row++) {
                for (int x = 0; x < ROW; x++) run.add(new BlockPos(x, 2 + row * 2, 2));
                if (row < ROWS - 1) run.add(new BlockPos(row % 2 == 0 ? ROW - 1 : 0, 3 + row * 2, 2));
            }
            for (BlockPos at : run) h.setBlock(at, cable);
            for (int i = 0; i < ROW; i++) {
                BlockPos at = new BlockPos(i, 2, 1);
                h.setBlock(at, CoreExampleMod.SOURCE.get());
                sources.add(h.absolutePos(at));
            }
            for (int i = 0; i < ROW; i++) {
                BlockPos at = new BlockPos(i, ROWS * 2, 3);
                h.setBlock(at, CoreExampleMod.SINK.get());
                sinks.add(h.absolutePos(at));
            }
            if (terminal) {
                BlockPos at = new BlockPos(8, 7, 2);
                h.setBlock(at, BuiltInRegistries.BLOCK.get(id("mio_icif:wiring/block_energy_terminal")));
                timed.add(h.absolutePos(at));
            }
            timed.addAll(sources);
            timed.addAll(sinks);
            int total = WARMUP + WINDOWS * WINDOW;
            long[] sums = new long[WINDOWS], settleSums = new long[WINDOWS], passSum = {0};
            long[] all = new long[WINDOWS * WINDOW];
            long[] pending = {-1}, delivered = {0};
            int[] tick = {0};
            timedLevel = level;
            Thread serverThread = Thread.currentThread();
            java.util.Map<String, int[]> profile = new java.util.HashMap<>();
            boolean profiling = Boolean.getBoolean("si.bench.profile");
            h.onEachTick(() -> {
                int now = tick[0]++;
                // last tick's settlement belongs to last tick's sample
                if (pending[0] >= 0) {
                    int k = (int) pending[0];
                    sums[k / WINDOW] += settleNanos;
                    settleSums[k / WINDOW] += settleNanos;
                    all[k] += settleNanos;
                    pending[0] = -1;
                }
                settleNanos = 0;
                for (BlockPos at : sources) if (level.getBlockEntity(at) instanceof InheritedSource src) src.generate(32);
                for (BlockPos at : sinks) if (level.getBlockEntity(at) instanceof InheritedSink sink) { delivered[0] += sink.stored(); setEu(sink, 0); }
                if (profiling && now == WARMUP) {
                    Thread sampler = new Thread(() -> {
                        while (timedLevel == level) {
                            StackTraceElement[] st = serverThread.getStackTrace();
                            // the innermost frame of the energy engine and the frame under it (self time by method)
                            String key = null;
                            for (int i = 0; i < st.length && i < 60; i++) {
                                String c = st[i].getClassName();
                                if (c.contains("runtime.energy") || c.contains("platform.network") || c.contains("wiring")) {
                                    key = c.substring(c.lastIndexOf('.') + 1) + "." + st[i].getMethodName() + ":" + st[i].getLineNumber()
                                        + " <- " + (i > 0 ? st[i - 1].getClassName().substring(st[i - 1].getClassName().lastIndexOf('.') + 1) + "." + st[i - 1].getMethodName() : "");
                                    break;
                                }
                            }
                            if (key != null) synchronized (profile) { profile.computeIfAbsent(key, k -> new int[1])[0]++; }
                            try { Thread.sleep(0, 200_000); } catch (InterruptedException e) { return; }
                        }
                    }, "si-bench-sampler");
                    sampler.setDaemon(true);
                    sampler.start();
                }
                if (now < WARMUP || now >= total) {
                    if (now == total) {
                        timedLevel = null;
                        if (profiling) synchronized (profile) {
                            profile.entrySet().stream().sorted((a, b) -> b.getValue()[0] - a.getValue()[0]).limit(40)
                                .forEach(e -> LOG.info("[profile] {} {}", e.getValue()[0], e.getKey()));
                        }
                        double[] means = new double[WINDOWS];
                        for (int w = 0; w < WINDOWS; w++) means[w] = sums[w] / (double) WINDOW;
                        double[] sorted = means.clone();
                        Arrays.sort(sorted);
                        long[] samples = all.clone();
                        Arrays.sort(samples);
                        double settle = 0;
                        for (long v : settleSums) settle += v;
                        StringBuilder windows = new StringBuilder();
                        for (double m : means) windows.append(windows.length() == 0 ? "" : " / ").append(String.format("%.1f", m / 1000));
                        LOG.info("[bench] {} | blocks {} | mean per tick {} us (windows {} us) | p50 {} us p95 {} us | settlement {} us | terminal tick {} us | per block {} ns",
                            terminal ? "cable network with a terminal" : "cable network", timed.size() + run.size(),
                            String.format("%.1f", sorted[WINDOWS / 2] / 1000), windows,
                            String.format("%.1f", samples[samples.length / 2] / 1000.0), String.format("%.1f", samples[samples.length * 95 / 100] / 1000.0),
                            String.format("%.1f", settle / (WINDOWS * WINDOW) / 1000), String.format("%.1f", passSum[0] / (double) (WINDOWS * WINDOW) / 1000),
                            String.format("%.0f", sorted[WINDOWS / 2] / (timed.size() + run.size())));
                        int cables = 0;
                        for (BlockPos at : run) if (level.getBlockState(h.absolutePos(at)).is(cable)) cables++;
                        long held = 0;
                        for (BlockPos at : sources) if (level.getBlockEntity(at) instanceof InheritedSource src) held += src.stored();
                        var engine = com.miophas.singularity_iteration.core.runtime.energy.IndependentSiEnergy.current(level.getServer());
                        LOG.info("[bench] {} | delivered {} EU/t ({} EU in all) | cables left {} | sources hold {} EU | first sink stats {} | last cable stats {}",
                            terminal ? "cable network with a terminal" : "cable network", delivered[0] / total, delivered[0], cables, held,
                            engine == null ? null : engine.nodeStats(level, sinks.get(0)),
                            engine == null ? null : engine.nodeStats(level, h.absolutePos(run.get(run.size() - 1))));
                        h.assertTrue(delivered[0] > 0, "the sinks get energy");
                        h.succeed();
                    }
                    return;
                }
                long ns = pass(h, terminal ? timed.subList(0, 1) : List.of());
                passSum[0] += ns;
                int k = now - WARMUP;
                sums[k / WINDOW] += ns;
                all[k] = ns;
                pending[0] = k;
            });
        };
    }

    /**
     * 0.1.11.280 (P0 of the grid performance plan): a large base on one network. {@code si.bench.layers} (37) layers of a 16 x 16
     * serpentine of glass fibre (8 rows of 16 at even z, joined at alternate ends, each layer joined to the next by a riser),
     * about 5,000 cables; in the free cells between the rows {@code si.bench.sources} (300) sources of 32 EU/t,
     * {@code si.bench.sinks} (500) sinks drained every tick, 4 banks of 8 BatBoxes and an energy terminal. Timed: START and END
     * of the level tick (the engine's two halves). Reported with the engine's counters over the timed ticks.
     * 0.1.11.399: {@code drained} percent of the sinks are emptied every tick, the others stay full; with 0 the sources are not
     * topped up either (a base at rest). {@code islands}: the layers are not joined, each is a network of its own.
     */
    private static Consumer<GameTestHelper> bigBase(int drained, boolean islands) {
        return h -> {
            listen();
            int layers = Integer.getInteger("si.bench.layers", 37), wantSources = Integer.getInteger("si.bench.sources", 300),
                wantSinks = Integer.getInteger("si.bench.sinks", 500);
            var cable = BuiltInRegistries.BLOCK.get(id(System.getProperty("si.bench.cable", "mio_icif:wiring/cable/block_glass_cable")));
            var batbox = BuiltInRegistries.BLOCK.get(id("mio_icif:wiring/block_bat_box"));
            var level = h.getLevel();
            java.util.Set<BlockPos> cables = new java.util.HashSet<>();
            List<BlockPos> free = new ArrayList<>();
            for (int layer = 0; layer < layers; layer++) {
                int y = 2 + layer * 2;
                for (int row = 0; row < 8; row++) {
                    for (int x = 0; x < 16; x++) cables.add(new BlockPos(x, y, row * 2));
                    if (row < 7) cables.add(new BlockPos(row % 2 == 0 ? 15 : 0, y, row * 2 + 1));
                }
                // the serpentine of a layer ends at x 0, z 14; the riser joins it to the next layer
                if (layer < layers - 1 && !islands) cables.add(new BlockPos(0, y + 1, 14));
                for (int row = 0; row < 7; row++) for (int x = 1; x < 15; x++) free.add(new BlockPos(x, y, row * 2 + 1));
            }
            for (BlockPos at : cables) h.setBlock(at, cable);
            List<BlockPos> sources = new ArrayList<>(), sinks = new ArrayList<>(), banks = new ArrayList<>();
            // banks: 8 BatBoxes in a row on 4 layers spread over the stack
            java.util.Set<BlockPos> used = new java.util.HashSet<>();
            for (int b = 0; b < 4; b++) {
                int y = 2 + (layers * (b + 1) / 5) * 2;
                for (int x = 3; x < 11; x++) { BlockPos at = new BlockPos(x, y, 5); h.setBlock(at, batbox); used.add(at); banks.add(h.absolutePos(at)); }
            }
            BlockPos terminalAt = new BlockPos(7, 2, 1);
            h.setBlock(terminalAt, BuiltInRegistries.BLOCK.get(id("mio_icif:wiring/block_energy_terminal")));
            used.add(terminalAt);
            int k = 0;
            for (BlockPos at : free) {
                if (used.contains(at)) continue;
                boolean source = (k % 8 < 3) && sources.size() < wantSources, sink = !source && sinks.size() < wantSinks;
                k++;
                if (source) { h.setBlock(at, CoreExampleMod.SOURCE.get()); sources.add(h.absolutePos(at)); }
                else if (sink) { h.setBlock(at, CoreExampleMod.SINK.get()); sinks.add(h.absolutePos(at)); }
                if (sources.size() >= wantSources && sinks.size() >= wantSinks) break;
            }
            var engine = com.miophas.singularity_iteration.core.runtime.energy.IndependentSiEnergy.current(level.getServer());
            int total = WARMUP + WINDOWS * WINDOW;
            long[] all = new long[WINDOWS * WINDOW], starts = new long[WINDOWS * WINDOW];
            long[] pending = {-1}, delivered = {0}, bytes = {0}, cpu = {0};
            long[] stores = {0, 0};
            int[] tick = {0};
            Object[] before = new Object[3];
            timedLevel = level;
            Thread serverThread = Thread.currentThread();
            java.util.Map<String, int[]> profile = new java.util.HashMap<>();
            boolean profiling = Boolean.getBoolean("si.bench.profile");
            h.onEachTick(() -> {
                int now = tick[0]++;
                if (pending[0] >= 0) {
                    int i = (int) pending[0];
                    all[i] = settleNanos + startNanos;
                    starts[i] = startNanos;
                    pending[0] = -1;
                }
                settleNanos = 0;
                startNanos = 0;
                if (now > WARMUP) { bytes[0] += allocBytes; cpu[0] += cpuNanos; }
                allocBytes = 0; cpuNanos = 0;
                if (drained > 0 || now < WARMUP / 2)
                    for (BlockPos at : sources) if (level.getBlockEntity(at) instanceof InheritedSource src) src.generate(32);
                long got = 0;
                for (int i = 0; i < sinks.size() && (i + 1) * 100 <= drained * sinks.size(); i++)
                    if (level.getBlockEntity(sinks.get(i)) instanceof InheritedSink sink) { got += sink.stored(); setEu(sink, 0); }
                if (drained < 100 && now < WARMUP)   // the others fill at once
                    for (int i = drained * sinks.size() / 100; i < sinks.size(); i++)
                        if (level.getBlockEntity(sinks.get(i)) instanceof InheritedSink sink) setEu(sink, capacity(sink));
                if (now >= WARMUP) delivered[0] += got;
                if (profiling && now == WARMUP) {
                    Thread sampler = new Thread(() -> {
                        while (timedLevel == level) {
                            StackTraceElement[] st = serverThread.getStackTrace();
                            String key = null;
                            for (int i = 0; i < st.length && i < 80; i++) {
                                String c = st[i].getClassName();
                                if (c.contains("runtime.energy") || c.contains("platform.network") || c.contains("wiring") || c.contains("energy.")) {
                                    key = c.substring(c.lastIndexOf('.') + 1) + "." + st[i].getMethodName() + ":" + st[i].getLineNumber()
                                        + " <- " + (i > 0 ? st[i - 1].getClassName().substring(st[i - 1].getClassName().lastIndexOf('.') + 1) + "." + st[i - 1].getMethodName() : "");
                                    break;
                                }
                            }
                            if (key != null) synchronized (profile) { profile.computeIfAbsent(key, ignored -> new int[1])[0]++; }
                            try { Thread.sleep(0, 200_000); } catch (InterruptedException e) { return; }
                        }
                    }, "si-bench-sampler");
                    sampler.setDaemon(true);
                    sampler.start();
                }
                // 0.1.11.285: where the energy goes besides the sinks: the BatBoxes' charge and the sources' own stores
                if (now == WARMUP || now == total) {
                    long banked = 0, held = 0;
                    for (BlockPos at : banks) {
                        var be = level.getBlockEntity(at);
                        if (be != null) banked += ((Number) Round33GameTests.call(Round33GameTests.call(be, "getEnergyStorage"), "getAmount")).longValue();
                    }
                    for (BlockPos at : sources) if (level.getBlockEntity(at) instanceof InheritedSource src) held += src.stored();
                    if (now == WARMUP) { stores[0] = banked; stores[1] = held; }
                    else LOG.info("[bench] big base | BatBoxes charged {} EU/t, source stores {} -> {} EU, engine loss {}",
                        (banked - stores[0]) / (WINDOWS * WINDOW), stores[1], held, engine == null ? "-" : engine.metrics().dissipated());
                }
                if (now == WARMUP && engine != null) {
                    before[0] = engine.settleCounters(level);
                    before[1] = engine.optimizationCounters();
                    before[2] = engine.gridReuseCounters();
                }
                if (now >= WARMUP && now < total) pending[0] = now - WARMUP;
                // 0.1.11.284: what the "why no power" readout says about the sinks over the last 40 ticks (the first read
                // starts the measurement); counted among the timed ticks, a small cost
                if (now == total - 40 || now == total) {
                    var reasons = new java.util.TreeMap<String, Integer>();
                    for (BlockPos at : sinks) {
                        Object result = Round33GameTests.call(Round33GameTests.common("energy.PowerDiagnosis"), "diagnose", level, at);
                        if (now == total) reasons.merge(result == null ? "none" : Round33GameTests.call(result, "reason").toString(), 1, Integer::sum);
                    }
                    if (now == total) LOG.info("[bench] big base | sink power reasons {}", reasons);
                }
                if (now == total) {
                    timedLevel = null;
                    if (profiling) synchronized (profile) {
                        profile.entrySet().stream().sorted((a, b) -> b.getValue()[0] - a.getValue()[0]).limit(40)
                            .forEach(e -> LOG.info("[profile] {} {}", e.getValue()[0], e.getKey()));
                    }
                    long[] sorted = all.clone();
                    Arrays.sort(sorted);
                    double mean = Arrays.stream(all).average().orElse(0), startMean = Arrays.stream(starts).average().orElse(0);
                    LOG.info("[bench] big base ({}% drained{}) | {} KB allocated, {} us processor time per tick | {} cables, {} sources, {} sinks, {} BatBoxes, 1 terminal | settlement mean {} us (START {} us) | p50 {} us p95 {} us p99 {} us max {} us",
                        drained, islands ? ", 37 networks" : "", bytes[0] / (WINDOWS * WINDOW) / 1024, cpu[0] / (WINDOWS * WINDOW) / 1000, cables.size(), sources.size(), sinks.size(), banks.size(),
                        String.format("%.1f", mean / 1000), String.format("%.1f", startMean / 1000),
                        String.format("%.1f", sorted[sorted.length / 2] / 1000.0), String.format("%.1f", sorted[sorted.length * 95 / 100] / 1000.0),
                        String.format("%.1f", sorted[sorted.length * 99 / 100] / 1000.0), String.format("%.1f", sorted[sorted.length - 1] / 1000.0));
                    long ticks = WINDOWS * WINDOW;
                    String counters = "no engine";
                    if (engine != null) {
                        var a = (com.miophas.singularity_iteration.core.runtime.energy.IndependentSiEnergy.SettleCounters) before[0];
                        var b = engine.settleCounters(level);
                        long[] oa = (long[]) before[1], ob = engine.optimizationCounters(), ra = (long[]) before[2], rb = engine.gridReuseCounters();
                        counters = String.format(java.util.Locale.ROOT,
                            "per tick: windows %.1f, plans built %.2f, plan cache hits %.2f, steady replays %.2f, path profiles built %.1f, quiet island deliveries %.1f, full windows %.1f | in %d ticks: time capped %d, 128-window stops %d, budget yields %d, port list identity changes %d, window shrinks %d",
                            (b.batchesRun() - a.batchesRun()) / (double) ticks, (b.plansBuilt() - a.plansBuilt()) / (double) ticks,
                            (ob[4] - oa[4]) / (double) ticks, (rb[2] - ra[2]) / (double) ticks, (b.profilesBuilt() - a.profilesBuilt()) / (double) ticks,
                            (b.quietIslandDeliveries() - a.quietIslandDeliveries()) / (double) ticks,
                            (ob[5] - oa[5]) / (double) ticks, ticks,
                            b.timeCapped() - a.timeCapped(), b.batchLimited() - a.batchLimited(), b.budgetYields() - a.budgetYields(),
                            b.portsGeneration() - a.portsGeneration(), b.windowShrinks() - a.windowShrinks());
                    }
                    // 0.1.11.283: the heap after a full collection, to compare the memory of the engine's caches between versions
                    System.gc();
                    long heapMb = (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) >> 20;
                    LOG.info("[bench] big base | delivered {} EU/t of {} EU/t made | {} | line loss {} | heap after GC {} MB", delivered[0] / ticks,
                        sources.size() * 32L, counters, System.getProperty("scex.independent.lineLoss", "config"), heapMb);
                    h.assertTrue(drained == 0 || delivered[0] > 0, "the sinks get energy");
                    h.succeed();
                }
            });
        };
    }
}
