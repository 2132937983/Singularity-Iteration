package example.sicore;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * 0.1.11.108 (processing overhaul M1): the macerator's energy per operation follows the input's Bond work index at a
 * fixed 2 EU/t (0.1.11.455: iron ore and stone 400 EU, 200 t; clay 224 EU; cobblestone 454 EU; gravel 794 EU), a recipe's own
 * time overrides it, the buffer does not change with the input, and the material table reaches clients intact. (The
 * mod's common classes by reflection: addon examples do not compile against them.)
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111108GameTests {
    private Round111108GameTests() {}

    private static Class<?> common(String name) { return Round33GameTests.common(name); }
    private static Object call(Object target, String name, Object... args) { return Round33GameTests.call(target, name, args); }

    /** input, expected EU per operation, expected ticks */
    private static final Object[][] INPUTS = {
        {Items.IRON_ORE, 400L, 200}, {Items.CLAY, 224L, 112}, {Items.COBBLESTONE, 454L, 227}, {Items.STONE, 400L, 200},
        {Items.COAL, 359L, 180}, {Items.GRAVEL, 794L, 397}};

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void maceratorTimesByMaterial(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 2, 1);
        h.setBlock(at, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "producer/block_powder_elc")));
        BlockEntity be = h.getBlockEntity(at);
        IItemHandlerModifiable items = (IItemHandlerModifiable) call(be, "getItemHandler");
        long[] capacity = new long[INPUTS.length];
        step(h, be, items, capacity, 0);
    }

    private static void step(GameTestHelper h, BlockEntity be, IItemHandlerModifiable items, long[] capacity, int i) {
        if (i == INPUTS.length) {
            for (long c : capacity) h.assertTrue(c == capacity[0], "the buffer changed with the input: " + java.util.Arrays.toString(capacity));
            h.assertTrue(capacity[0] == 1800, "buffer " + capacity[0] + " (600 + 1,200, which the hardest operation of 794 EU did not shrink)");
            h.succeed();
            return;
        }
        Object[] row = INPUTS[i];
        items.setStackInSlot(0, new ItemStack((net.minecraft.world.item.Item) row[0], 4));
        h.runAfterDelay(3, () -> {
            Object cost = call(be, "processCost");
            String what = row[0] + ": " + cost + ", " + call(be, "getMaxProgress") + " t";
            h.assertTrue((long) call(cost, "energy") == (long) row[1] && (long) call(cost, "power") == 2, what);
            h.assertTrue((int) call(be, "getMaxProgress") == (int) row[2], what);
            h.assertTrue((long) call(be, "getEffectiveEnergyPerTick") == 2, what + " at " + call(be, "getEffectiveEnergyPerTick") + " EU/t");
            capacity[i] = (long) call(be, "getEffectiveCapacity");
            step(h, be, items, capacity, i + 1);
        });
    }

    /** Gravel to sand in the macerator, read as a data pack writes it. */
    private static Object powder(GameTestHelper h, String field) {
        return Recipe.CODEC.parse(h.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE), JsonParser.parseString(
            "{\"type\": \"mio_icif:powder\", \"ingredient\": {\"item\": \"minecraft:gravel\"}, \"result\": {\"id\": \"minecraft:sand\"}, " + field + "}"))
            .getOrThrow();
    }

    /** A recipe with its own time keeps it (at the machine's 2 EU/t); without one, the material decides. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void recipeTimeOverrides(GameTestHelper h) {
        Object timed = powder(h, "\"processingtime\": 100"), plain = powder(h, "\"count\": 2");
        Class<?> c = common("processing.Comminution");
        Object a = call(c, "maceratorCost", new ItemStack(Items.GRAVEL), timed, 2L, 1.0);
        Object b = call(c, "maceratorCost", new ItemStack(Items.GRAVEL), plain, 2L, 1.0);
        h.assertTrue((int) call(a, "ticks") == 100 && (long) call(a, "energy") == 200, "recipe time 100: " + a);
        h.assertTrue((long) call(b, "energy") == 1587, "two gravel by work index: " + b);
        h.assertTrue((int) call(timed, "getProcessingTime") == 100 && (int) call(plain, "getProcessingTime") == 200,
            "the old getter keeps its default (200) for recipes without a time");
        h.succeed();
    }

    /** The material table survives the client sync: encoded and decoded, the entries are the same. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void materialTableSync(GameTestHelper h) {
        Class<?> m = common("processing.SiMaterials");
        List<?> entries = (List<?>) call(m, "entries");
        h.assertTrue(entries.size() >= 18, "entries " + entries.size());
        Class<?> sync = common("processing.SiMaterials$Sync");
        try {
            Object packet = sync.getConstructors()[0].newInstance(entries);
            @SuppressWarnings("unchecked")
            var codec = (net.minecraft.network.codec.StreamCodec<io.netty.buffer.ByteBuf, Object>) sync.getField("CODEC").get(null);
            io.netty.buffer.ByteBuf buf = io.netty.buffer.Unpooled.buffer();
            codec.encode(buf, packet);
            Object back = codec.decode(buf);
            h.assertTrue(packet.equals(back), "the sync changed the table");
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        h.succeed();
    }
}
