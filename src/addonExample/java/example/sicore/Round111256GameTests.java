package example.sicore;

import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** 0.1.11.256: the effects of an advanced miner: how they move, what the server sends for them, and their limits. */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111256GameTests {
    private Round111256GameTests() {}

    private static final int MINED = 1, ORE = 2, LEFT = 4, BLOCKED = 8;
    private static final int REST = 0, STOPPED = 1, SCANNING = 2, MINING = 3;

    private static Class<?> core() { return Round33GameTests.common("machine.MinerCore"); }
    private static Class<?> packet() { return Round33GameTests.common("machine.MinerFxPacket"); }
    private static Class<?> nested(Class<?> in, String name) {
        for (Class<?> c : in.getDeclaredClasses()) if (c.getSimpleName().equals(name)) return c;
        throw new AssertionError("no class " + name);
    }

    private static Object make(Class<?> type, Object... args) {
        try {
            return type.getDeclaredConstructors()[0].newInstance(args);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(type.getName(), e);
        }
    }

    private static Object run(Object target, Class<?> type, String name, Object... args) {
        for (var method : type.getMethods())
            if (method.getName().equals(name) && method.getParameterCount() == args.length)
                try {
                    return method.invoke(target, args);
                } catch (InvocationTargetException e) {
                    throw new AssertionError(name, e.getCause());
                } catch (ReflectiveOperationException e) {
                    throw new AssertionError(name, e);
                }
        throw new AssertionError("no method " + name);
    }

    private static Object on(Object target, String name, Object... args) { return run(target, target.getClass(), name, args); }
    private static float number(Object target, String name, Object... args) { return (float) on(target, name, args); }
    private static Object entry(int x, int y, int z, Block block, int flags) {
        return make(nested(packet(), "Entry"), x, y, z, Block.getId(block.defaultBlockState()), flags);
    }

    /** Every shard starts at its block, goes round the machine and not through its middle, and ends in the core. */
    @GameTest(batch = "round111256_rules", template = "empty", timeoutTicks = 20)
    public static void shardsGoRoundTheMachineIntoTheCore(GameTestHelper h) {
        h.assertTrue(Math.abs((float) run(null, core(), "frame", 0F) - 1.9F) < 1e-4F && Math.abs((float) run(null, core(), "frame", 1F) - 1.02F) < 1e-4F, "the frame closes");
        float[] p = new float[3];
        int[][] places = {{0, -1, 0}, {5, -3, -2}, {-48, -120, 48}, {1, -1, 1}};
        for (int[] at : places) for (int id = 0; id < 40; id++) for (float height : new float[]{1.5F, 1.85F}) {
            Object lock = make(nested(core(), "Lock"), at[0], at[1], at[2], 1, true, 10.0, 8, id);
            run(null, core(), "path", lock, id % 8, 0F, height, p);
            h.assertTrue(Math.abs(p[0] - at[0]) <= 0.5F && Math.abs(p[1] - at[1] - 0.5F) <= 0.5F && Math.abs(p[2] - at[2]) <= 0.5F, "starts in its block: " + p[0] + " " + p[1] + " " + p[2]);
            run(null, core(), "path", lock, id % 8, 1F, height, p);
            h.assertTrue(Math.hypot(p[0], p[2]) < 0.1 && Math.abs(p[1] - height) < 0.1F, "ends in the core: " + p[0] + " " + p[1] + " " + p[2]);
            for (float t = 0.5F; t < 1; t += 0.01F) {
                run(null, core(), "path", lock, id % 8, t, height, p);
                if (p[1] > 0.05F && p[1] < 0.6F) h.assertTrue(Math.hypot(p[0], p[2]) > 0.55, "through the machine at " + t + ": " + p[0] + " " + p[1] + " " + p[2]);
            }
            h.assertTrue(Float.isNaN((float) run(null, core(), "shard", lock, 0, 10.2)) && !Float.isNaN((float) run(null, core(), "shard", lock, 0, 10.6))
                && Float.isNaN((float) run(null, core(), "shard", lock, 7, 12.0)), "the time of a shard");
        }
        h.succeed();
    }

    @GameTest(batch = "round111256_rules", template = "empty", timeoutTicks = 20)
    public static void theCoreFitsAboveTheMachine(GameTestHelper h) {
        float outer = 0.56F + 0.034F;
        for (int free = 0; free <= 2; free++) {
            Object core = make(core());
            on(core, "step", 5.0, free);
            float size = number(core, "size"), height = number(core, "height");
            if (free == 0) h.assertTrue(size == 0 && height == 0.5F, "covered: " + size + " at " + height);
            else h.assertTrue(height - outer * size > 1 && height + outer * size < 1 + free, free + " free blocks: " + size + " at " + height);
        }
        Object core = make(core());
        on(core, "mode", MINING, 20);
        on(core, "step", 5.0, 2);
        h.assertTrue(number(core, "depth") == 20 && number(core, "power") > 0.9F, "seen for the first time while it mines");
        on(core, "mode", STOPPED, 20);
        for (int i = 1; i <= 40; i++) on(core, "step", 5 + i * 0.05, 2);
        h.assertTrue(number(core, "alarm") == 1 && number(core, "power") < 0.01F && number(core, "outlines") == 1, "stopped: red, without its light");
        on(core, "mode", REST, 20);
        for (int i = 1; i <= 40; i++) on(core, "step", 7 + i * 0.05, 2);
        h.assertTrue(number(core, "alarm") == 0 && number(core, "outlines") == 0, "nothing left to do: no outlines");
        on(core, "mode", 99, 1);
        h.assertTrue((int) on(core, "mode") == REST, "an unknown mode");
        h.succeed();
    }

    /** Far more than it can show: the lists and the shards stay within their limits, and all of it goes away. */
    @GameTest(batch = "round111256_rules", template = "empty", timeoutTicks = 40)
    public static void theClientKeepsALimitedNumber(GameTestHelper h) {
        Object core = make(core());
        on(core, "mode", MINING, 1);
        int marks = 0;
        for (int tick = 0; tick < 150; tick++) {
            List<Object> entries = new ArrayList<>();
            for (int i = 0; i < 8; i++) entries.add(entry(i, -1 - tick, 0, Blocks.STONE, MINED | (tick % 2 == 0 ? ORE : 0)));
            for (int i = 0; i < 64; i++) entries.add(entry(i - 32, -1 - tick, 1, Blocks.IRON_ORE, ORE));
            on(core, "see", 10 + tick * 0.01, 1 + tick, false, false, entries);
            int shards = 0;
            for (Object lock : (Iterable<?>) on(core, "locks")) shards += (int) on(lock, "shards");
            h.assertTrue((int) on(core, "lockCount") <= 256 && shards <= 480, on(core, "lockCount") + " locks with " + shards + " shards");
            marks = ((java.util.Collection<?>) on(core, "marks")).size();
        }
        h.assertTrue(marks == 6000, "outlines: " + marks);
        h.assertTrue(((List<?>) on(core, "broken", 11.6)).size() > 0 && ((List<?>) on(core, "broken", 11.6)).isEmpty(), "each block breaks up once");
        on(core, "step", 20.0, 2);
        h.assertTrue((int) on(core, "lockCount") == 0, "locks stay");
        // a mined ore loses its outline, a new scan starts without any
        on(core, "see", 21.0, 150, false, false, List.of(entry(0, -150, 1, Blocks.IRON_ORE, MINED | ORE)));
        h.assertTrue(((java.util.Collection<?>) on(core, "marks")).size() == 5999 && (int) on(core, "lockCount") == 1, "mined: " + on(core, "lockCount"));
        // its shards did not use up the limit
        for (Object lock : (Iterable<?>) on(core, "locks")) h.assertTrue((int) on(lock, "shards") == 8, "shards: " + on(lock, "shards"));
        on(core, "see", 22.0, 1, true, true, List.of());
        h.assertTrue(((java.util.Collection<?>) on(core, "marks")).isEmpty() && (boolean) on(core, "scanning", 22.1) && !(boolean) on(core, "scanning", 23.0), "a new scan");
        h.succeed();
    }

    /** At most 8 mined and 64 found blocks a tick, within a kilobyte; with nobody near nothing at all. */
    @GameTest(batch = "round111256_packet", template = "empty", timeoutTicks = 20)
    @SuppressWarnings("unchecked")
    public static void theServerSendsFewBlocks(GameTestHelper h) throws ReflectiveOperationException {
        BlockPos at = new BlockPos(100, 64, -200);
        Object log = make(nested(packet(), "Log"), at);
        Predicate<BlockPos> blocked = pos -> pos.getX() == at.getX() + 1;
        on(log, "mined", at.below(), Blocks.STONE.defaultBlockState(), false);
        on(log, "scanned", 1, true);
        h.assertTrue(on(log, "take", 1, blocked) == null, "with nobody near");
        var watched = log.getClass().getDeclaredField("watched");
        watched.setAccessible(true);
        watched.setBoolean(log, true);
        h.assertTrue(on(log, "take", 1, blocked) == null, "nothing happened");
        for (int i = 0; i < 32; i++) on(log, "mined", at.offset(i, -5, 0), Blocks.STONE.defaultBlockState(), false);
        for (int i = 0; i < 500; i++)
            on(log, "found", at.getX() + i % 97 - 48, at.getY() - 319, at.getZ() + i / 97 - 48, Blocks.DEEPSLATE_DIAMOND_ORE.defaultBlockState(), i % 2 == 0 ? LEFT : 0);
        Object sent = on(log, "take", 6, blocked);
        List<Object> entries = (List<Object>) on(sent, "entries");
        int mined = 0, last = -1, late = 0;
        for (Object e : entries) {
            int flags = (int) on(e, "flags"), x = (int) on(e, "x");
            if ((flags & MINED) != 0) { mined++; h.assertTrue(x > last, "in order"); last = x; }
            else {
                h.assertTrue((flags & ORE) != 0 && ((flags & BLOCKED) != 0) == ((flags & LEFT) == 0 && x == 1), "flags " + flags + " at " + x);
                if ((int) on(e, "z") > -46) late++;
            }
        }
        h.assertTrue(mined == 8 && last >= 28 && entries.size() == 72 && late > 10, mined + " mined to " + last + " of " + entries.size() + ", " + late + " from the end of the layer");
        var buf = new FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        var codec = (StreamCodec<FriendlyByteBuf, Object>) packet().getField("CODEC").get(null);
        codec.encode(buf, sent);
        h.assertTrue(buf.readableBytes() < 1024, "a full packet has " + buf.readableBytes() + " bytes");
        Object read = codec.decode(buf);
        h.assertTrue(read.equals(sent) && buf.readableBytes() == 0, "read differently: " + read);
        h.assertTrue(on(log, "take", 6, blocked) == null, "sent twice");
        h.succeed();
    }

    /** What the machine does goes to the client and not into the save; mining without the vanilla break effect still gives the loot. */
    @GameTest(batch = "round111256_machine", template = "reactor_loop", timeoutTicks = 200)
    public static void theMachineTellsWhatItDoes(GameTestHelper h) {
        BlockPos at = new BlockPos(5, 4, 5), ore = at.below();
        Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "producer/block_advanced_miner_elc"));
        for (BlockPos q : BlockPos.betweenClosed(at.offset(-1, -2, -1), at.offset(1, -1, 1))) h.setBlock(q, Blocks.STONE);
        h.setBlock(ore, Blocks.ANCIENT_DEBRIS);
        h.setBlock(at.east(), Blocks.BARREL);
        h.setBlock(at, block);
        BlockEntity miner = h.getBlockEntity(at);
        var registries = h.getLevel().registryAccess();
        h.assertTrue(miner.getUpdateTag(registries).getInt("scex_core") == STOPPED, "without a scanner: " + miner.getUpdateTag(registries).getInt("scex_core"));
        h.assertTrue(!miner.saveWithFullMetadata(registries).contains("scex_core"), "in the save");
        call(miner, "setFilterStack", 0, new net.minecraft.world.item.ItemStack(Blocks.ANCIENT_DEBRIS));
        call(miner, "handleButtonClick", 1);
        call(miner, "handleButtonClick", 1);   // the whitelist
        ((net.neoforged.neoforge.items.IItemHandler) call(miner, "getItemHandler")).insertItem(1, scanner(), false);
        call(miner, "chooseRadius", 1);
        boolean[] scanned = new boolean[1];
        h.onEachTick(() -> {
            var energy = ((AbstractEnergyBlockEntity) miner).getEnergyStorageInternal();
            energy.setStored(energy.getCapacity());
            scanned[0] |= miner.getUpdateTag(registries).getInt("scex_core") == SCANNING;
        });
        h.succeedWhen(() -> {
            h.assertTrue(scanned[0], "never scanned");
            h.assertBlockPresent(Blocks.AIR, ore);
            h.assertContainerContains(at.east(), net.minecraft.world.item.Items.ANCIENT_DEBRIS);
            h.assertTrue(miner.getUpdateTag(registries).getInt("scex_core") == REST, "after the last block: " + miner.getUpdateTag(registries).getInt("scex_core"));
        });
    }

    private static Object call(Object target, String name, Object... args) { return ArmoryServiceGameTests.call(target, name, args); }

    private static net.minecraft.world.item.ItemStack scanner() {
        var tool = new net.minecraft.world.item.ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "item_tool_od_scanner")));
        var api = com.miophas.singularity_iteration.core.api.MioIcifAPI.instance().getItemAPI();
        for (int i = 0; i < 10_000 && api.getElectricToolStored(tool) < api.getElectricToolMaxEnergy(tool); i++)
            if (api.chargeElectricTool(tool, 1_000_000, false) <= 0) break;
        return tool;
    }
}
