package example.sicore;

import static example.sicore.Round33GameTests.call;

import com.miophas.singularity_iteration.core.api.energy.grid.LoadPriority;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.276: the priority comes before the kind. A battery box set to critical charges before a deferrable load; with
 * both normal the load still comes first.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111276GameTests {
    private Round111276GameTests() {}

    @GameTest(template = "empty", batch = "round111276", timeoutTicks = 160)
    public static void aCriticalBatteryChargesBeforeADeferrableLoad(GameTestHelper h) {
        BlockPos src = new BlockPos(1, 1, 2), cable = new BlockPos(2, 1, 2), load = new BlockPos(3, 1, 2), box = new BlockPos(2, 1, 3);
        h.setBlock(src, CoreExampleMod.SOURCE.get());
        h.setBlock(cable, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "wiring/cable/block_tin_cable_1")));
        h.setBlock(load, CoreExampleMod.SINK.get());
        h.setBlock(box, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "wiring/block_bat_box"))
            .defaultBlockState().setValue(BlockStateProperties.FACING, Direction.SOUTH));   // the output away from the cable
        InheritedSource source = h.getBlockEntity(src);
        InheritedSink sink = h.getBlockEntity(load);
        BlockEntity battery = h.getBlockEntity(box);
        long[] loadGot = new long[2], boxAt = new long[3];
        int[] tick = {0};
        h.onEachTick(() -> {
            int now = ++tick[0];
            source.generate(32);
            long got = sink.stored();
            sink.getEnergyStorageInternal().setStored(0);
            long held = (Long) call(call(battery, "getEnergyStorageInternal"), "getAmount");
            if (now == 20) boxAt[0] = held;
            if (now > 20 && now <= 60) loadGot[0] += got;
            if (now == 60) {
                boxAt[1] = held;
                h.assertTrue(loadGot[0] > 0 && boxAt[1] - boxAt[0] <= 32, "both normal: the load must come first (load " + loadGot[0] + ", box +" + (boxAt[1] - boxAt[0]) + ")");
                sink.setLoadPriority(LoadPriority.DEFERRABLE);
                call(battery, "setLoadPriority", LoadPriority.CRITICAL);
            }
            if (now > 70 && now <= 110) loadGot[1] += got;
            if (now == 70) boxAt[1] = held;
            if (now == 110) {
                boxAt[2] = held;
                h.assertTrue(boxAt[2] - boxAt[1] > 32 * 30 && loadGot[1] == 0,
                    "the critical battery did not come first (box +" + (boxAt[2] - boxAt[1]) + ", load " + loadGot[1] + ")");
                h.succeed();
            }
        });
    }

    /**
     * A battery box gets its rated share before a load fills the rest of its buffer: two 32 EU/t sources, a load (rated 32,
     * 1,024 EU of room) and a BatBox (rated 32), all normal. The load gets 32 a tick and the box 32; before, the load took
     * all 64 while it had room and the box waited.
     */
    @GameTest(template = "empty", batch = "round111276", timeoutTicks = 120)
    public static void storageGetsItsShareBeforeALoadsBuffer(GameTestHelper h) {
        BlockPos a = new BlockPos(1, 1, 2), b = new BlockPos(2, 1, 1), cable = new BlockPos(2, 1, 2), load = new BlockPos(3, 1, 2), box = new BlockPos(2, 1, 3);
        h.setBlock(a, CoreExampleMod.SOURCE.get());
        h.setBlock(b, CoreExampleMod.SOURCE.get());
        h.setBlock(cable, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "wiring/cable/block_tin_cable_1")));
        h.setBlock(load, CoreExampleMod.SINK.get());
        h.setBlock(box, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "wiring/block_bat_box"))
            .defaultBlockState().setValue(BlockStateProperties.FACING, Direction.SOUTH));
        InheritedSource sa = h.getBlockEntity(a), sb = h.getBlockEntity(b);
        InheritedSink sink = h.getBlockEntity(load);
        BlockEntity battery = h.getBlockEntity(box);
        long[] loadGot = {0}, boxAt = {0, 0};
        int[] tick = {0};
        h.onEachTick(() -> {
            int now = ++tick[0];
            sa.generate(32);
            sb.generate(32);
            long got = sink.stored();
            if (got >= 1000) sink.getEnergyStorageInternal().setStored(0);   // keep room in the load
            long held = (Long) call(call(battery, "getEnergyStorageInternal"), "getAmount");
            if (now == 20) { boxAt[0] = held; loadGot[0] = -got; }
            if (now == 80) {
                boxAt[1] = held;
                long box60 = boxAt[1] - boxAt[0];
                h.assertTrue(box60 >= 32 * 50, "the box got " + box60 + " EU in 60 ticks: it waited behind the load's buffer");
                h.succeed();
            }
        });
    }
}
