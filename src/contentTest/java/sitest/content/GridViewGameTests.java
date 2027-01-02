// SPDX-License-Identifier: Apache-2.0
package sitest.content;

import com.miophas.singularity_iteration.common.machine.storage.StorageBoxBlockEntity;
import com.miophas.singularity_iteration.common.machine.storage.StorageTier;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.core.runtime.energy.GridView;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.DirectionalBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** 0.1.11.478: the grid view of real blocks; how the flow is added up is tested without the game in FlowFieldTest. */
@GameTestHolder("mio_icif")
@PrefixGameTestTemplate(false)
public final class GridViewGameTests {
    private static final BlockPos STORE = new BlockPos(1, 1, 1), MACHINE = new BlockPos(1, 1, 5);

    private GridViewGameTests() {}

    /** A battery box, three cables along +Z and a machine: one stroke with the flow toward the machine, and both blocks with their numbers. */
    @GameTest(template = "empty", batch = "grid_view", timeoutTicks = 200)
    public static void theFlowPointsToTheMachine(GameTestHelper h) {
        h.setBlock(STORE, mio_icif_blocks.BAT_BOX.get().defaultBlockState().setValue(DirectionalBlock.FACING, Direction.SOUTH));
        StorageBoxBlockEntity box = h.getBlockEntity(STORE);
        box.getEnergyStorageInternal().setStored(StorageTier.BATBOX.capacity);
        for (int z = 2; z < 5; z++) h.setBlock(new BlockPos(1, 1, z), BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "wiring/cable/block_glass_cable")));
        h.setBlock(MACHINE, mio_icif_blocks.POWDER_ELC.get());
        var view = new GridView();
        var eye = h.absolutePos(new BlockPos(1, 1, 3));
        h.onEachTick(() -> { if (h.getTick() % 10 == 5 && h.getTick() < 35) view.look(h.getLevel(), eye, 4, true); });
        h.runAfterDelay(35, () -> {
            var seen = view.look(h.getLevel(), eye, 4, true);
            h.assertTrue(seen != null && seen.lines().size() == 1 && seen.lines().getFirst().state().cables() == 3, "one line of three cables");
            h.assertTrue(seen.blocks().size() == 2, seen.blocks().size() + " blocks on it");
            h.assertTrue(seen.joints().size() == 2, seen.joints().size() + " joints");
            boolean turned = h.absolutePos(MACHINE).getZ() < h.absolutePos(STORE).getZ() || h.absolutePos(MACHINE).getX() < h.absolutePos(STORE).getX();
            h.assertTrue(seen.strokes().size() == 1 && (turned ? seen.strokes().getFirst().flow() < 0 : seen.strokes().getFirst().flow() > 0), "the flow: " + seen.strokes());
            var store = seen.blocks().stream().filter(b -> b.kind() == GridView.Kind.STORE).findFirst().orElse(null);
            var load = seen.blocks().stream().filter(b -> b.kind() == GridView.Kind.LOAD).findFirst().orElse(null);
            h.assertTrue(store != null && store.out() > 0 && store.fill() > 0, "the battery box: " + store);
            h.assertTrue(load != null && load.in() > 0, "the machine: " + load);
            h.assertTrue(view.look(h.getLevel(), eye, 0, true).strokes().isEmpty(), "a view without reach is empty");
            h.succeed();
        });
    }
}
