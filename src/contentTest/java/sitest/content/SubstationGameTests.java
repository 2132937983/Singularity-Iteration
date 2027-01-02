// SPDX-License-Identifier: Apache-2.0
package sitest.content;

import com.miophas.singularity_iteration.common.machine.storage.StorageBoxBlockEntity;
import com.miophas.singularity_iteration.common.machine.storage.StorageTier;
import com.miophas.singularity_iteration.common.machine.substation.SubstationBlock;
import com.miophas.singularity_iteration.common.machine.substation.SubstationBlockEntity;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DirectionalBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** 0.1.11.477: a substation between real lines (docs/design/grid.md, 3.7); what it decides is tested without the game in SubstationLabTest. */
@GameTestHolder("mio_icif")
@PrefixGameTestTemplate(false)
public final class SubstationGameTests {
    private static final BlockPos LEFT = new BlockPos(1, 1, 2), RIGHT = new BlockPos(2, 1, 2), MACHINE = new BlockPos(2, 1, 4);

    private SubstationGameTests() {}

    private static SubstationBlockEntity cabinet(GameTestHelper h, BlockPos at, Direction front) {
        h.setBlock(at, mio_icif_blocks.SUBSTATION.get().defaultBlockState().setValue(SubstationBlock.FRONT, front));
        return h.getBlockEntity(at);
    }

    private static StorageBoxBlockEntity box(GameTestHelper h, Block block, BlockPos at, Direction front, long eu) {
        h.setBlock(at, block.defaultBlockState().setValue(DirectionalBlock.FACING, front));
        StorageBoxBlockEntity box = h.getBlockEntity(at);
        box.getEnergyStorageInternal().setStored(eu);
        return box;
    }

    private static long eu(StorageBoxBlockEntity box) { return box.getEnergyStorage().getAmount(); }

    private static void cable(GameTestHelper h, BlockPos at) {
        h.setBlock(at, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "wiring/cable/block_glass_cable")));
    }

    /** Two cabinets side by side: one station, and each has its line on its front alone. */
    @GameTest(template = "empty", batch = "substation", timeoutTicks = 100)
    public static void cabinetsSideBySideAreOneStation(GameTestHelper h) {
        var a = cabinet(h, LEFT, Direction.NORTH);
        var b = cabinet(h, RIGHT, Direction.SOUTH);
        h.runAfterDelay(5, () -> {
            h.assertTrue(a.station() != null && a.station() == b.station() && a.station().cabinets().size() == 2, "two cabinets, one station");
            h.assertTrue(a.canConnect(Direction.NORTH) && !a.canConnect(Direction.SOUTH) && !a.canConnect(Direction.EAST), "only the front takes a line");
            h.setBlock(RIGHT, b.getBlockState().setValue(SubstationBlock.FRONT, Direction.WEST));
        });
        h.runAfterDelay(10, () -> {
            h.assertTrue(a.station() != b.station() && b.station().cabinets().size() == 1, "a front that looks at the other cabinet parts them");
            h.assertTrue(a.station().cabinets().size() == 1, "the one that is left is a station by itself");
            h.succeed();
        });
    }

    /** Energy of one line reaches the machine on the other, at the voltage that it bears; a redstone signal stops it; nothing is lost. */
    @GameTest(template = "empty", batch = "substation", timeoutTicks = 200)
    public static void oneLineFeedsTheOther(GameTestHelper h) {
        var wheel = box(h, mio_icif_blocks.FLYWHEEL.get(), LEFT.north(2), Direction.SOUTH, StorageTier.FLYWHEEL.capacity);
        cable(h, LEFT.north());
        var a = cabinet(h, LEFT, Direction.NORTH);
        var b = cabinet(h, RIGHT, Direction.SOUTH);
        cable(h, RIGHT.south());
        h.setBlock(MACHINE, mio_icif_blocks.POWDER_ELC.get());
        h.runAfterDelay(60, () -> {
            h.assertTrue(a.line().packet() >= 2048, "the line of glass fibre bears " + a.line().packet());
            h.assertTrue(b.line().packet() == 32, "the line of the macerator bears " + b.line().packet());
            h.assertTrue(h.getBlockState(MACHINE).is(mio_icif_blocks.POWDER_ELC.get()), "the macerator exploded");
            AbstractEnergyBlockEntity machine = h.getBlockEntity(MACHINE);
            h.assertTrue(machine.getEnergyStorage().getAmount() > 0, "the macerator got nothing");
            h.assertTrue(eu(wheel) < StorageTier.FLYWHEEL.capacity, "the wheel gave nothing");
            h.setBlock(LEFT.above(), Blocks.REDSTONE_BLOCK);
        });
        h.runAfterDelay(65, () -> {
            h.assertTrue(a.signal() && !a.open() && b.open(), "the signal opens the cabinet beside it alone");
            h.succeed();
        });
    }
}
