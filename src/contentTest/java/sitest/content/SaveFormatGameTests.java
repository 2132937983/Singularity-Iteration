package sitest.content;

import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;
import net.minecraft.world.phys.AABB;
import java.util.TreeSet;
import java.util.Set;
import com.miophas.singularity_iteration.common.block.MachineItemData;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.SnbtPrinterTagVisitor;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.387 (rewrite roadmap R0): worlds saved by this version still load. {@code golden/saves.snbt} has, for every block of
 * the mod with a block entity, a save with changed values ({@code in}), what the block saves after it loaded that
 * ({@code out}), what it sends to the clients ({@code sync}), what a client then has ({@code client}: the difference from
 * {@code out}), what it saves after a save without any key, as an old one may be ({@code empty}), and what a wrench puts on
 * the item ({@code item}). When a change of the format is wanted, read the
 * difference, then write the file again: {@code SI_GOLDEN=write ./gradlew runAddonGameTestServer}.
 */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class SaveFormatGameTests {
    private SaveFormatGameTests() {}

    private static final String FILE = "golden/saves.snbt";

    private static Map<String, Block> blocks() {
        Map<String, Block> found = new TreeMap<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            var id = BuiltInRegistries.BLOCK.getKey(block);
            if (id.getNamespace().equals("mio_icif") && block instanceof EntityBlock && fresh(block) != null) found.put(id.getPath(), block);
        }
        return found;
    }

    private static BlockEntity fresh(Block block) { return ((EntityBlock) block).newBlockEntity(BlockPos.ZERO, block.defaultBlockState()); }

    private static BlockEntity loaded(Block block, CompoundTag tag, HolderLookup.Provider provider) {
        BlockEntity be = fresh(block);
        be.loadCustomOnly(tag.copy(), provider);
        return be;
    }

    /** A save with a value other than the default wherever that is possible without knowing the machine. */
    private static CompoundTag changed(CompoundTag tag, HolderLookup.Provider provider) {
        CompoundTag out = new CompoundTag();
        for (String key : tag.getAllKeys()) {
            Tag value = tag.get(key);
            if (value instanceof CompoundTag c && c.contains("Items", Tag.TAG_LIST)) {
                CompoundTag inventory = changed(c, provider);
                ListTag items = new ListTag();
                for (int slot = 0; slot < Math.min(c.getInt("Size"), 64); slot++) {
                    CompoundTag entry = (CompoundTag) new ItemStack(Items.IRON_INGOT, slot % 64 + 1).save(provider);
                    entry.putInt("Slot", slot);
                    items.add(entry);
                }
                inventory.put("Items", items);
                if (c.contains("Size")) inventory.put("Size", c.get("Size"));
                out.put(key, inventory);
            } else if (value instanceof CompoundTag c && c.isEmpty() && key.toLowerCase(java.util.Locale.ROOT).matches(".*(tank|fluid).*")) {
                CompoundTag tank = new CompoundTag();
                tank.put("Fluid", new FluidStack(Fluids.WATER, 123).save(provider));
                out.put(key, tank);
            } else if (value instanceof CompoundTag c) {
                out.put(key, changed(c, provider));
            } else if (value instanceof ListTag l && l.isEmpty() && key.equals("Items")) {
                CompoundTag entry = (CompoundTag) new ItemStack(Items.IRON_INGOT, 5).save(provider);
                entry.putByte("Slot", (byte) 0);
                ListTag items = new ListTag();
                items.add(entry);
                out.put(key, items);
            } else if (value instanceof NumericTag n && !key.toLowerCase(java.util.Locale.ROOT).contains("version")) {
                switch (value.getId()) {
                    case Tag.TAG_BYTE -> out.putByte(key, (byte) (n.getAsByte() == 0 ? 1 : 0));
                    case Tag.TAG_SHORT -> out.putShort(key, (short) (n.getAsShort() + 1));
                    case Tag.TAG_INT -> out.putInt(key, n.getAsInt() + 1);
                    case Tag.TAG_LONG -> out.putLong(key, n.getAsLong() + 3);
                    case Tag.TAG_FLOAT -> out.putFloat(key, n.getAsFloat() + 0.5F);
                    default -> out.putDouble(key, n.getAsDouble() + 0.5);
                }
            } else {
                out.put(key, value.copy());
            }
        }
        return out;
    }

    private static CompoundTag golden() throws Exception {
        try (var in = SaveFormatGameTests.class.getClassLoader().getResourceAsStream(FILE)) {
            return in == null ? new CompoundTag() : TagParser.parseTag(new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
        }
    }

    /** What the block of {@code in} makes of it. */
    private static CompoundTag results(Block block, CompoundTag in, HolderLookup.Provider provider) {
        CompoundTag entry = new CompoundTag();
        BlockEntity be = loaded(block, in, provider);
        CompoundTag out = be.saveCustomOnly(provider), sync = be.getUpdateTag(provider), item = MachineItemData.capture(be, provider, true);
        sync.remove("PlanVersion");   // a new number for each object
        BlockEntity client = fresh(block);
        client.handleUpdateTag(sync.copy(), provider);
        entry.put("out", out);
        entry.put("sync", sync);
        entry.put("client", difference(out, client.saveCustomOnly(provider)));
        entry.put("empty", loaded(block, new CompoundTag(), provider).saveCustomOnly(provider));
        if (item != null) entry.put("item", item);
        return entry;
    }

    /** The keys of {@code b} that {@code a} has not or has with another value; a key that only {@code a} has is "-". */
    private static CompoundTag difference(CompoundTag a, CompoundTag b) {
        CompoundTag out = new CompoundTag();
        for (String key : b.getAllKeys()) if (!b.get(key).equals(a.get(key))) out.put(key, b.get(key).copy());
        for (String key : a.getAllKeys()) if (!b.contains(key)) out.putString(key, "-");
        return out;
    }

    /** The golden file in the source folder; the tests run in a folder below the project. */
    static Path source(String golden) {
        Path dir = Path.of(System.getProperty("user.dir"));
        while (!Files.exists(dir.resolve("build.gradle"))) dir = dir.getParent();
        return dir.resolve("src/contentTest/resources").resolve(golden);
    }

    private static void write(GameTestHelper h, HolderLookup.Provider provider) throws IOException {
        CompoundTag all = new CompoundTag();
        blocks().forEach((id, block) -> {
            CompoundTag in = changed(fresh(block).saveCustomOnly(provider), provider), entry = results(block, in, provider);
            entry.put("in", in);
            all.put(id, entry);
        });
        Path file = source(FILE);
        Files.writeString(file, new SnbtPrinterTagVisitor("  ", 0, new ArrayList<>()).visit(all) + "\n");
        h.fail("wrote " + file + " with " + all.size() + " blocks; run the tests again without SI_GOLDEN");
    }

    private static void compare(String path, Tag want, Tag got, List<String> wrong) {
        if (want instanceof CompoundTag a && got instanceof CompoundTag b) {
            for (String key : a.getAllKeys()) compare(path + "." + key, a.get(key), b.get(key), wrong);
            for (String key : b.getAllKeys()) if (!a.contains(key)) wrong.add(path + "." + key + " is new");
        } else if (!java.util.Objects.equals(want, got)) {
            wrong.add(path + " was " + want + ", is " + got);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void savesOfEveryBlockStillLoad(GameTestHelper h) throws Exception {
        var provider = h.getLevel().registryAccess();
        if ("write".equals(System.getenv("SI_GOLDEN"))) write(h, provider);
        CompoundTag golden = golden();
        Map<String, Block> blocks = blocks();
        List<String> wrong = new ArrayList<>();
        for (String id : golden.getAllKeys()) {
            Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", id));
            if (!blocks.containsKey(id)) { wrong.add(id + " is gone"); continue; }
            CompoundTag entry = golden.getCompound(id);
            CompoundTag got = results(block, entry.getCompound("in"), provider);
            got.put("in", entry.get("in"));
            compare(id, entry, got, wrong);
        }
        for (String id : blocks.keySet()) if (!golden.contains(id)) wrong.add(id + " has no entry");
        wrong.forEach(line -> System.out.println("[golden] " + line));
        h.assertTrue(wrong.isEmpty(), wrong.size() + " differences: " + wrong.subList(0, Math.min(12, wrong.size())));
        h.assertTrue(golden.size() > 150, "only " + golden.size() + " blocks");
        h.succeed();
    }

    /** 0.1.11.388: a save with a smaller size and an item outside the slots keeps both the size of the machine and the item. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void noInventoryLosesAnItem(GameTestHelper h) {
        var provider = h.getLevel().registryAccess();
        List<String> wrong = new ArrayList<>();
        int[] seen = {0};
        blocks().forEach((id, block) -> {
            CompoundTag fresh = fresh(block).saveCustomOnly(provider);
            for (String key : fresh.getAllKeys()) {
                if (!(fresh.get(key) instanceof CompoundTag inventory) || !inventory.contains("Items", Tag.TAG_LIST) || !inventory.contains("Size")) continue;
                seen[0]++;
                CompoundTag save = fresh.copy(), small = save.getCompound(key), entry = (CompoundTag) new ItemStack(Items.DIAMOND, 7).save(provider);
                entry.putInt("Slot", 999);
                small.getList("Items", Tag.TAG_COMPOUND).add(entry);
                small.putInt("Size", 0);
                CompoundTag after = loaded(block, save, provider).saveCustomOnly(provider).getCompound(key);
                if (!after.getList("Items", Tag.TAG_COMPOUND).contains(entry)) wrong.add(id + "." + key + " lost the item");
                if (after.getInt("Size") != inventory.getInt("Size")) wrong.add(id + "." + key + " has " + after.getInt("Size") + " slots");
            }
        });
        h.assertTrue(wrong.isEmpty(), wrong.size() + " of " + seen[0] + ": " + wrong);
        h.assertTrue(seen[0] > 80, "only " + seen[0] + " inventories");
        h.succeed();
    }

    /** 0.1.11.390: every inventory, not only the one the block spills; a removed block drops what has no slot. */
    @GameTest(template = "empty")
    public static void aRemovedBlockDropsItsOverflow(GameTestHelper h) {
        var level = h.getLevel();
        var provider = level.registryAccess();
        BlockPos at = h.absolutePos(new BlockPos(1, 2, 1));
        var area = new AABB(at).inflate(3);
        List<String> wrong = new ArrayList<>();
        blocks().forEach((id, block) -> {
            CompoundTag save = fresh(block).saveCustomOnly(provider);
            int added = 0;
            for (String key : save.getAllKeys()) {
                if (!(save.get(key) instanceof CompoundTag inventory) || !inventory.contains("Items", Tag.TAG_LIST) || !inventory.contains("Size")) continue;
                CompoundTag entry = (CompoundTag) new ItemStack(Items.DIAMOND).save(provider);
                entry.putInt("Slot", 999);
                inventory.getList("Items", Tag.TAG_COMPOUND).add(entry);
                added++;
            }
            if (added == 0 || id.startsWith("build/")) return;   // a storage box keeps its items, also these
            level.setBlock(at, block.defaultBlockState(), 2);
            if (!(level.getBlockEntity(at) instanceof BlockEntity placed)) { wrong.add(id + " has no block entity"); return; }
            placed.loadCustomOnly(save, provider);
            level.setBlock(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            int dropped = 0;
            for (var item : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, area)) {
                if (item.getItem().is(Items.DIAMOND)) dropped += item.getItem().getCount();
                item.discard();
            }
            if (dropped != added) wrong.add(id + " dropped " + dropped + " of " + added);
        });
        h.assertTrue(wrong.isEmpty(), wrong.size() + ": " + wrong);
        h.succeed();
    }

    /** 0.1.11.390: fields are named in {@code state}; four methods by hand are how they used to get out of step. */
    @GameTest(template = "empty")
    public static void noBlockWritesItsSaveByHand(GameTestHelper h) {
        Set<String> wrong = new TreeSet<>();
        blocks().forEach((id, block) -> {
            for (Class<?> type = fresh(block).getClass(); type != BlockEntity.class && type != StatefulBlockEntity.class; type = type.getSuperclass()) {
                if (!type.getPackageName().startsWith("com.miophas")) continue;   // a sign is the game's
                for (var method : type.getDeclaredMethods())
                    if (method.getName().equals("saveAdditional") || method.getName().equals("loadAdditional")) wrong.add(type.getSimpleName() + "." + method.getName());
            }
        });
        h.assertTrue(wrong.isEmpty(), "use state(StateIO): " + wrong);
        h.succeed();
    }
}
