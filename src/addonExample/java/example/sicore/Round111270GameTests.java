package example.sicore;

import static example.sicore.Round33GameTests.call;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.270: the independent network is the only one. An energy block of an addon built on this mod joins it without a
 * profile of its own (the example's fluid machine registers none).
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111270GameTests {
    private Round111270GameTests() {}

    @GameTest(template = "empty", batch = "round111270", timeoutTicks = 20)
    public static void anAddonEnergyBlockJoinsTheNetwork(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 1, 1);
        h.setBlock(at, CoreExampleMod.FLUID_MACHINE.get());
        h.runAfterDelay(2, () -> {
            BlockEntity be = h.getBlockEntity(at);
            h.assertTrue((Boolean) call(call(be, "getEnergyStorageInternal"), "scexNetworkControlled"), "the addon machine stayed outside the network");
            h.succeed();
        });
    }
}
