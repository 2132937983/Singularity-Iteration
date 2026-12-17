package sitest.content;

import com.miophas.singularity_iteration.core.api.capability.IMioIcifCapabilities;
import com.miophas.singularity_iteration.core.api.energy.storage.EUApi;
import com.miophas.singularity_iteration.core.api.energy.storage.ILongEnergyStorage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.TreeMap;
import java.util.TreeSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.SnbtPrinterTagVisitor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * 0.1.11.406: the ids the mod registers and what players notice of them stay the same while the registration code is
 * rewritten. {@code golden/registries.snbt} has, for every block, its hardness, blast resistance, sound, map colour, light
 * and tool need; for every item its stack size, durability and rarity; for every block entity type its blocks; and the ids
 * of the menus; which sides of a block give which capability (with the number of slots or tanks); and the creative tab in
 * its order. A world loses a block whose id goes away. Write it again as {@link SaveFormatGameTests} tells.
 */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class RegistryFormatGameTests {
    private RegistryFormatGameTests() {}

    private static final String FILE = "golden/registries.snbt";

    private interface Line<T> { String of(T entry); }

    private static <T> CompoundTag list(Registry<T> registry, Line<T> line) {
        var sorted = new TreeMap<String, String>();
        for (ResourceLocation id : registry.keySet()) {
            String text = id.getNamespace().equals("mio_icif") ? line.of(registry.get(id)) : null;
            if (text != null) sorted.put(id.getPath(), text);
        }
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

    /** The capabilities of a block as placed, with no neighbours: name, sides ({@code -} is no side), slots or tanks. */
    private static String capabilities(GameTestHelper h, Block block) {
        if (!(block instanceof EntityBlock)) return null;
        BlockPos at = new BlockPos(2, 2, 2);
        h.setBlock(at, Blocks.AIR);
        h.setBlock(at, block);
        var out = new ArrayList<String>();
        for (var cap : List.of(EUApi.SIDED, ILongEnergyStorage.BLOCK, Capabilities.EnergyStorage.BLOCK, Capabilities.ItemHandler.BLOCK, Capabilities.FluidHandler.BLOCK,
                IMioIcifCapabilities.HEAT_STORAGE_BLOCK, IMioIcifCapabilities.KINETIC_STORAGE_BLOCK)) {
            String sides = "";
            int size = 0;
            for (int side = -1; side < 6; side++) {
                Object got = h.getLevel().getCapability(cap, h.absolutePos(at), side < 0 ? null : Direction.from3DDataValue(side));
                if (got == null) continue;
                sides += side < 0 ? "-" : Direction.from3DDataValue(side).getName().substring(0, 1);
                size = Math.max(size, got instanceof IItemHandler items ? items.getSlots() : got instanceof IFluidHandler tanks ? tanks.getTanks() : 0);
            }
            if (!sides.isEmpty()) out.add(cap.name().getPath() + ":" + sides + (size > 0 ? ":" + size : ""));
        }
        h.setBlock(at, Blocks.AIR);
        return out.isEmpty() ? null : String.join(" ", out);
    }

    private static Collection<ItemStack> tab(GameTestHelper h) {
        CreativeModeTab tab = BuiltInRegistries.CREATIVE_MODE_TAB.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "icif_tab"));
        tab.buildContents(new CreativeModeTab.ItemDisplayParameters(h.getLevel().enabledFeatures(), true, h.getLevel().registryAccess()));
        return tab.getDisplayItems();
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void everyIdKeepsItsProperties(GameTestHelper h) throws Exception {
        CompoundTag now = new CompoundTag();
        now.put("blocks", list(BuiltInRegistries.BLOCK, RegistryFormatGameTests::block));
        now.put("items", list(BuiltInRegistries.ITEM, RegistryFormatGameTests::item));
        now.put("block_entities", list(BuiltInRegistries.BLOCK_ENTITY_TYPE, RegistryFormatGameTests::blocks));
        now.put("menus", list(BuiltInRegistries.MENU, type -> ""));
        now.put("capabilities", list(BuiltInRegistries.BLOCK, block -> capabilities(h, block)));
        CompoundTag tab = new CompoundTag();
        StringBuilder all = new StringBuilder();
        int n = 0;
        for (ItemStack stack : tab(h)) {
            all.append(BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath());
            if (!stack.getComponentsPatch().isEmpty()) all.append(((CompoundTag) stack.save(h.getLevel().registryAccess())).get("components"));
            all.append(++n % 20 == 0 ? '\n' : ' ');
        }
        String[] lines = all.toString().split("\n");
        for (int i = 0; i < lines.length; i++) tab.putString("%03d".formatted(i), lines[i].trim());
        now.put("creative_tab", tab);
        if ("write".equals(System.getenv("SI_GOLDEN"))) {
            Path file = SaveFormatGameTests.source(FILE);
            Files.writeString(file, new SnbtPrinterTagVisitor("  ", 0, new ArrayList<>()).visit(now) + "\n");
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
