package sitest.content;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.TreeMap;
import java.util.TreeSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.SnbtPrinterTagVisitor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.406: the ids the mod registers and what players notice of them stay the same while the registration code is
 * rewritten. {@code golden/registries.snbt} has, for every block, its hardness, blast resistance, sound, map colour, light
 * and tool need; for every item its stack size, durability and rarity; for every block entity type its blocks; and the ids
 * of the menus. A world loses a block whose id goes away. Write it again as {@link SaveFormatGameTests} tells.
 */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class RegistryFormatGameTests {
    private RegistryFormatGameTests() {}

    private static final String FILE = "golden/registries.snbt";

    private interface Line<T> { String of(T entry); }

    private static <T> CompoundTag list(Registry<T> registry, Line<T> line) {
        var sorted = new TreeMap<String, String>();
        for (ResourceLocation id : registry.keySet()) if (id.getNamespace().equals("mio_icif")) sorted.put(id.getPath(), line.of(registry.get(id)));
        CompoundTag out = new CompoundTag();
        sorted.forEach(out::putString);
        return out;
    }

    @SuppressWarnings("deprecation")
    private static String block(Block block) {
        BlockState state = block.defaultBlockState();
        return state.getDestroySpeed(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) + " " + block.getExplosionResistance()
            + " " + state.getSoundType().getBreakSound().getLocation().getPath() + " map" + state.getMapColor(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).id
            + (state.getLightEmission() > 0 ? " light" + state.getLightEmission() : "") + (state.requiresCorrectToolForDrops() ? " tool" : "")
            + (state.canOcclude() ? "" : " see-through") + (state.isRandomlyTicking() ? " random" : "") + (state.ignitedByLava() ? " burns" : "")
            + " " + state.getPistonPushReaction().name().toLowerCase(java.util.Locale.ROOT);
    }

    private static String item(Item item) {
        ItemStack stack = new ItemStack(item);
        return stack.getMaxStackSize() + (stack.getMaxDamage() > 0 ? " damage" + stack.getMaxDamage() : "") + " " + stack.getRarity().getSerializedName();
    }

    private static String blocks(BlockEntityType<?> type) {
        var ids = new TreeSet<String>();
        for (Block block : BuiltInRegistries.BLOCK) if (type.isValid(block.defaultBlockState())) ids.add(BuiltInRegistries.BLOCK.getKey(block).toString());
        return String.join(" ", ids);
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void everyIdKeepsItsProperties(GameTestHelper h) throws Exception {
        CompoundTag now = new CompoundTag();
        now.put("blocks", list(BuiltInRegistries.BLOCK, RegistryFormatGameTests::block));
        now.put("items", list(BuiltInRegistries.ITEM, RegistryFormatGameTests::item));
        now.put("block_entities", list(BuiltInRegistries.BLOCK_ENTITY_TYPE, RegistryFormatGameTests::blocks));
        now.put("menus", list(BuiltInRegistries.MENU, type -> ""));
        if ("write".equals(System.getenv("SI_GOLDEN"))) {
            Path file = SaveFormatGameTests.source(FILE);
            Files.writeString(file, new SnbtPrinterTagVisitor("  ", 0, new java.util.ArrayList<>()).visit(now) + "\n");
            h.fail("wrote " + file + "; run the tests again without SI_GOLDEN");
        }
        CompoundTag golden = ScreenFormatGameTests.read(FILE);
        int wrong = 0;
        for (String kind : now.getAllKeys()) {
            CompoundTag was = golden.getCompound(kind), is = now.getCompound(kind);
            var ids = new TreeSet<>(was.getAllKeys());
            ids.addAll(is.getAllKeys());
            for (String id : ids) if (was.contains(id) != is.contains(id) || !was.getString(id).equals(is.getString(id))) {
                System.out.println("[golden] " + kind + " " + id + ": " + (was.contains(id) ? was.getString(id) : "new") + " -> " + (is.contains(id) ? is.getString(id) : "gone"));
                wrong++;
            }
        }
        h.assertTrue(wrong == 0, wrong + " ids differ, see the [golden] lines");
        h.assertTrue(golden.getCompound("blocks").size() > 250, "only " + golden.getCompound("blocks").size() + " blocks");
        h.succeed();
    }
}
