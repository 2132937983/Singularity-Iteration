package sitest.content;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_pattern_storage;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_scanner_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_scanner_elc.State;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_memory;
import com.miophas.singularity_iteration.common.processing.StoredPattern;
import com.miophas.singularity_iteration.core.runtime.uu.UuQuoteBook;
import com.miophas.singularity_iteration.core.runtime.uu.UuScanResult;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/** 0.1.11.442: a finished scan saves its pattern by itself, and the screen says why when it cannot. */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class PatternSavingGameTests {
    private PatternSavingGameTests() {}

    private static final int ITEM = mio_icif_scanner_elc.SCANNER_SLOT, CRYSTAL = mio_icif_scanner_elc.MEMORY_SLOT;
    private static final long COST = mio_icif_scanner_elc.TOTAL_ENERGY_COST;
    private static final BlockPos AT = new BlockPos(1, 1, 1), BESIDE = AT.east();

    private static ItemStack si(String path) {
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, path));
        if (item == Items.AIR) throw new AssertionError("no item " + path);
        return new ItemStack(item);
    }

    private static void place(GameTestHelper h, BlockPos at, String path) { h.setBlock(at, Block.byItem(si(path).getItem())); }

    private static mio_icif_scanner_elc scanner(GameTestHelper h) {
        place(h, AT, "producer/block_scanner_elc");
        mio_icif_scanner_elc scanner = h.getBlockEntity(AT);
        scanner.getEnergyStorageInternal().setStored(400_000);
        return scanner;
    }

    /** A pattern storage beside the scanner, without any power, with this many patterns. */
    private static mio_icif_pattern_storage storage(GameTestHelper h, int patterns) {
        place(h, BESIDE, "producer/block_pattern_storage");
        mio_icif_pattern_storage storage = h.getBlockEntity(BESIDE);
        List<Item> items = BuiltInRegistries.ITEM.stream().filter(i -> i != Items.AIR && i != Items.DIAMOND && i != Items.GOLD_INGOT).limit(patterns).toList();
        for (Item item : items) h.assertTrue(storage.storePattern(new UuScanResult(new ItemStack(item), 0.1, COST)), item + " was not stored");
        h.assertTrue(storage.getStoredCount() == patterns && storage.getEnergyStorage().getAmount() == 0, "the storage: " + storage.getStoredCount());
        return storage;
    }

    private static ItemStack written(Item item) {
        ItemStack crystal = si("resource/item_crystal_memory");
        ((mio_icif_memory) crystal.getItem()).storeData(crystal, new ItemStack(item), 0.1, COST);
        return crystal;
    }

    private static ItemStack read(ItemStack crystal) { return ((mio_icif_memory) crystal.getItem()).getStoredItemStack(crystal); }

    private static IItemHandlerModifiable slots(mio_icif_scanner_elc scanner) { return scanner.containerItems(); }

    private static long eu(mio_icif_scanner_elc scanner) { return scanner.getEnergyStorage().getAmount(); }

    /** Saves the machine, changes its own part of the save and loads it again. */
    private static void edit(GameTestHelper h, mio_icif_scanner_elc scanner, Consumer<CompoundTag> change) {
        var registries = h.getLevel().registryAccess();
        CompoundTag tag = scanner.saveWithoutMetadata(registries);
        change.accept(tag.getCompound("scex_scanner_v1"));
        scanner.loadWithComponents(tag, registries);
    }

    /** The scan that runs has three ticks left. */
    private static void nearlyDone(GameTestHelper h, mio_icif_scanner_elc scanner) {
        h.assertTrue(scanner.getScanState() == State.SCANNING, "not scanning: " + scanner.getScanState());
        edit(h, scanner, own -> own.getCompound("session").putInt("progress", mio_icif_scanner_elc.DEFAULT_SCAN_TIME - 3));
    }

    private static void state(GameTestHelper h, mio_icif_scanner_elc scanner, State expected) {
        h.assertTrue(scanner.getScanState() == expected, expected + " expected: " + scanner.getScanState());
    }

    @GameTest(template = "empty", batch = "pattern_saving", timeoutTicks = 100)
    public static void aFinishedScanWritesTheCrystal(GameTestHelper h) {
        mio_icif_scanner_elc scanner = scanner(h);
        slots(scanner).insertItem(CRYSTAL, si("resource/item_crystal_memory"), false);
        slots(scanner).insertItem(ITEM, new ItemStack(Items.DIAMOND), false);
        h.startSequence().thenIdle(3).thenExecute(() -> nearlyDone(h, scanner)).thenIdle(10).thenExecute(() -> {
            state(h, scanner, State.SAVED_CRYSTAL);
            ItemStack crystal = slots(scanner).getStackInSlot(CRYSTAL);
            var quote = UuQuoteBook.quote(h.getLevel().getServer(), new ItemStack(Items.DIAMOND));
            h.assertTrue(read(crystal).is(Items.DIAMOND) && ((mio_icif_memory) crystal.getItem()).getUuMatterCost(crystal) == quote.buckets(), "the crystal: " + crystal);
            h.assertTrue(slots(scanner).getStackInSlot(ITEM).isEmpty() && !scanner.isScanComplete() && scanner.getProgress() == 0, "the scan is not over");
            // the screen and a comparator still show it
            h.assertTrue(scanner.viewedItem().is(Items.DIAMOND) && h.getBlockState(AT).getAnalogOutputSignal(h.getLevel(), h.absolutePos(AT)) == 15, "nothing to see of it");
            h.assertTrue(!slots(scanner).extractItem(CRYSTAL, 1, false).isEmpty(), "the crystal is stuck");
        }).thenIdle(2).thenExecute(() -> {
            state(h, scanner, State.IDLE);
            h.assertTrue(scanner.viewedItem().isEmpty(), "still shown: " + scanner.viewedItem());
        }).thenSucceed();
    }

    @GameTest(template = "empty", batch = "pattern_saving", timeoutTicks = 200)
    public static void aStorageWithoutPowerTakesThePatterns(GameTestHelper h) {
        mio_icif_scanner_elc scanner = scanner(h);
        mio_icif_pattern_storage storage = storage(h, 2);
        // a written crystal in the slot is no obstacle, and stays as it is
        slots(scanner).insertItem(CRYSTAL, written(Items.IRON_INGOT), false);
        slots(scanner).insertItem(ITEM, new ItemStack(Items.DIAMOND), false);
        long[] eu = new long[1];
        h.startSequence().thenIdle(3).thenExecute(() -> nearlyDone(h, scanner)).thenIdle(10).thenExecute(() -> {
            state(h, scanner, State.SAVED_STORAGE);
            h.assertTrue(storage.getStoredCount() == 3 && storage.hasPattern(new ItemStack(Items.DIAMOND)) && storage.getEnergyStorage().getAmount() == 0, "the storage: " + storage.getStoredCount());
            h.assertTrue(read(slots(scanner).getStackInSlot(CRYSTAL)).is(Items.IRON_INGOT), "the crystal changed");
            eu[0] = eu(scanner);
            slots(scanner).insertItem(ITEM, new ItemStack(Items.DIAMOND), false);
        }).thenIdle(45).thenExecute(() -> {
            state(h, scanner, State.ALREADY_RECORDED);
            h.assertTrue(eu(scanner) == eu[0] && slots(scanner).extractItem(ITEM, 1, false).is(Items.DIAMOND), "a second scan of the same item");
            slots(scanner).insertItem(ITEM, new ItemStack(Items.GOLD_INGOT), false);
        }).thenIdle(3).thenExecute(() -> state(h, scanner, State.SCANNING)).thenSucceed();
    }

    @GameTest(template = "empty", batch = "pattern_saving", timeoutTicks = 200)
    public static void theReasonStaysOnTheScreen(GameTestHelper h) {
        mio_icif_scanner_elc scanner = scanner(h);
        slots(scanner).insertItem(CRYSTAL, written(Items.IRON_INGOT), false);
        slots(scanner).insertItem(ITEM, new ItemStack(Items.DIAMOND), false);
        h.startSequence().thenIdle(3).thenExecuteFor(40, () -> state(h, scanner, State.CRYSTAL_USED)).thenExecute(() -> {
            slots(scanner).extractItem(CRYSTAL, 1, false);
            storage(h, mio_icif_pattern_storage.MAX_PATTERNS);
        }).thenIdle(3).thenExecuteFor(40, () -> state(h, scanner, State.STORAGE_FULL)).thenExecute(() -> {
            h.assertTrue(eu(scanner) == 400_000 && slots(scanner).getStackInSlot(ITEM).is(Items.DIAMOND), "it cost something: " + eu(scanner));
            h.destroyBlock(BESIDE);
        }).thenIdle(25).thenExecute(() -> state(h, scanner, State.NO_STORAGE)).thenSucceed();
    }

    /** A scan without a place for its pattern waits: it keeps its progress, uses no EU, and goes on by itself. */
    @GameTest(template = "empty", batch = "pattern_saving", timeoutTicks = 100)
    public static void aScanWaitsForAPlace(GameTestHelper h) {
        mio_icif_scanner_elc scanner = scanner(h);
        slots(scanner).insertItem(CRYSTAL, si("resource/item_crystal_memory"), false);
        slots(scanner).insertItem(ITEM, new ItemStack(Items.DIAMOND), false);
        int[] progress = new int[1];
        long[] eu = new long[1];
        h.startSequence().thenIdle(6).thenExecute(() -> {
            state(h, scanner, State.SCANNING);
            slots(scanner).extractItem(CRYSTAL, 1, false);
            progress[0] = scanner.getProgress();
            eu[0] = eu(scanner);
        }).thenIdle(30).thenExecute(() -> {
            state(h, scanner, State.NO_STORAGE);
            h.assertTrue(progress[0] > 0 && scanner.getProgress() == progress[0] && eu(scanner) == eu[0], "it went on or began again: " + scanner.getProgress());
            storage(h, 0);
        }).thenIdle(25).thenExecute(() -> {
            state(h, scanner, State.SCANNING);
            h.assertTrue(scanner.getProgress() > progress[0], "it began again: " + scanner.getProgress());
            h.assertTrue(slots(scanner).extractItem(ITEM, 1, false).is(Items.DIAMOND), "the item is stuck");
        }).thenIdle(2).thenExecute(() -> {
            state(h, scanner, State.IDLE);
            h.assertTrue(scanner.getProgress() == 0, "progress without an item");
        }).thenSucceed();
    }

    /** Before 0.1.11.442 a finished pattern waited for a click: such a save is saved as soon as there is a place. */
    @GameTest(template = "empty", batch = "pattern_saving", timeoutTicks = 200)
    public static void aPatternOfAnOldSaveIsKept(GameTestHelper h) {
        mio_icif_scanner_elc scanner = scanner(h);
        var registries = h.getLevel().registryAccess();
        CompoundTag old = new StoredPattern(new ItemStack(Items.DIAMOND), 0.5, COST).save(registries);
        edit(h, scanner, own -> own.put("result", old.copy()));
        h.startSequence().thenIdle(30).thenExecute(() -> {
            state(h, scanner, State.COMPLETED);
            h.assertTrue(scanner.isScanComplete() && scanner.viewedItem().is(Items.DIAMOND), "the pattern is gone");
            // it is still there after another save
            edit(h, scanner, own -> h.assertTrue(own.contains("result"), "not saved: " + own));
            slots(scanner).insertItem(CRYSTAL, written(Items.IRON_INGOT), false);
        }).thenIdle(3).thenExecuteFor(25, () -> state(h, scanner, State.CRYSTAL_USED)).thenExecute(() -> {
            h.assertTrue(scanner.isScanComplete(), "the pattern is gone");
            slots(scanner).extractItem(CRYSTAL, 1, false);
            slots(scanner).insertItem(CRYSTAL, si("resource/item_crystal_memory"), false);
        }).thenIdle(3).thenExecute(() -> {
            state(h, scanner, State.SAVED_CRYSTAL);
            h.assertTrue(read(slots(scanner).getStackInSlot(CRYSTAL)).is(Items.DIAMOND) && !scanner.isScanComplete(), "not written");
            slots(scanner).extractItem(CRYSTAL, 1, false);
            edit(h, scanner, own -> own.put("result", old.copy()));
        }).thenIdle(3).thenExecute(() -> {
            state(h, scanner, State.COMPLETED);
            scanner.discardResult();
            h.assertTrue(!scanner.isScanComplete() && scanner.getScanState() == State.IDLE, "not discarded");
        }).thenSucceed();
    }

    /** Until 0.1.11.441 it had no recipe. A crystal with a pattern is not taken for a blank one. */
    @GameTest(template = "empty", batch = "pattern_saving")
    public static void thePatternStorageCanBeMade(GameTestHelper h) {
        ItemStack iron = si("resource/item_iron_plate"), glass = si("build/block_alloy_glass"), blank = si("resource/item_crystal_memory"),
            circuit = si("normal/item_advcircuit"), hull = si("producer/block_machine_hull_advanced");
        for (ItemStack middle : List.of(blank, written(Items.DIAMOND))) {
            var grid = CraftingInput.of(3, 3, List.of(iron, glass, iron, blank, middle, blank, circuit, hull, circuit));
            var recipe = h.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, h.getLevel());
            boolean made = recipe.isPresent() && recipe.get().value().assemble(grid, h.getLevel().registryAccess()).is(si("producer/block_pattern_storage").getItem());
            h.assertTrue(made == (middle == blank), middle + ": " + recipe);
        }
        h.assertTrue(UuQuoteBook.quote(h.getLevel().getServer(), si("producer/block_pattern_storage")) != null, "no price");
        h.succeed();
    }
}
