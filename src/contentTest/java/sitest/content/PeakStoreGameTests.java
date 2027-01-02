// SPDX-License-Identifier: Apache-2.0
package sitest.content;

import com.miophas.singularity_iteration.common.machine.storage.StorageBoxBlockEntity;
import com.miophas.singularity_iteration.common.machine.storage.StorageTier;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DirectionalBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** 0.1.11.476: the stores for short, high power on real lines (docs/design/grid.md, 3.7). */
@GameTestHolder("mio_icif")
@PrefixGameTestTemplate(false)
public final class PeakStoreGameTests {
    private PeakStoreGameTests() {}

    private static StorageBoxBlockEntity box(GameTestHelper h, Block block, BlockPos at, Direction front, long eu) {
        h.setBlock(at, block.defaultBlockState().setValue(DirectionalBlock.FACING, front));
        StorageBoxBlockEntity box = h.getBlockEntity(at);
        set(box, eu);
        return box;
    }

    private static void set(StorageBoxBlockEntity box, long eu) { box.getEnergyStorageInternal().setStored(eu); }

    private static long eu(StorageBoxBlockEntity box) { return box.getEnergyStorage().getAmount(); }

    private static void cable(GameTestHelper h, BlockPos at) {
        h.setBlock(at, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "wiring/cable/block_glass_cable")));
    }

    /** A full MFSU and an empty flywheel, in and out on one line: the wheel fills, a packet a tick, and never gives it back. */
    @GameTest(template = "empty", batch = "peak_store", timeoutTicks = 200)
    public static void aBatteryFillsTheWheelAndNotTheOtherWay(GameTestHelper h) {
        for (int x = 1; x <= 3; x++) cable(h, new BlockPos(x, 1, 2));
        var battery = box(h, mio_icif_blocks.MFSU.get(), new BlockPos(1, 1, 1), Direction.SOUTH, StorageTier.MFSU.capacity);
        var wheel = box(h, mio_icif_blocks.FLYWHEEL.get(), new BlockPos(3, 1, 1), Direction.SOUTH, 0);
        cable(h, new BlockPos(2, 1, 1));   // joins the line to a side of both
        h.runAfterDelay(85, () -> {
            long got = eu(wheel);
            h.assertTrue(got >= 60 * 2048L && got <= 86 * 2048L, "the wheel got " + got + " EU from one MFSU");
            h.assertTrue(got + eu(battery) == StorageTier.MFSU.capacity, "energy made or lost");
            set(battery, 0);
            set(wheel, StorageTier.FLYWHEEL.capacity);
        });
        h.runAfterDelay(140, () -> {
            h.assertTrue(eu(wheel) == StorageTier.FLYWHEEL.capacity && eu(battery) == 0, "the wheel charged the battery with " + eu(battery) + " EU");
            h.succeed();
        });
    }

    /** One flywheel in front of an empty EESU on a line of its own: sixteen packets a tick; with a second one beside it thirty-two. */
    @GameTest(template = "empty", batch = "peak_store", timeoutTicks = 200)
    public static void eachWheelSendsSixteenPackets(GameTestHelper h) {
        var wheel = box(h, mio_icif_blocks.FLYWHEEL.get(), new BlockPos(1, 1, 1), Direction.SOUTH, 0);
        cable(h, new BlockPos(1, 1, 2));
        var sink = box(h, mio_icif_blocks.EESU.get(), new BlockPos(1, 1, 3), Direction.SOUTH, 0);
        h.runAfterDelay(5, () -> set(wheel, StorageTier.FLYWHEEL.capacity));
        h.runAfterDelay(45, () -> {
            long got = eu(sink);
            h.assertTrue(wheel.getPacketCount() == 16 && wheel.bankPackets() == 16, "one wheel: " + wheel.getPacketCount() + " packets");
            h.assertTrue(got >= 30 * 32_768L && got <= 42 * 32_768L, "one wheel sent " + got + " EU in two seconds");
            h.assertTrue(got + eu(wheel) == StorageTier.FLYWHEEL.capacity, "energy made or lost");
            box(h, mio_icif_blocks.FLYWHEEL.get(), new BlockPos(2, 1, 1), Direction.UP, 0);
        });
        h.runAfterDelay(55, () -> {
            h.assertTrue(wheel.getBankSize() == 2 && wheel.bankPackets() == 32 && wheel.getPacketCount() == 32, "two wheels: " + wheel.getPacketCount() + " packets");
            h.succeed();
        });
    }
}
