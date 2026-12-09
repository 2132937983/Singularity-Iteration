package example.sicore;

import com.miophas.singularity_iteration.core.api.capability.IMioIcifCapabilities;
import com.miophas.singularity_iteration.core.api.kinetic.KUCapabilities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.359 (structure review, group 1): a Blueprint Builder's plan is moved, turned, mirrored or previewed from outside
 * its screen only by its owner (any player within 256 blocks could, and the builder then placed with its owner's rights);
 * the Jade kinetic readout asks the capability the blocks register (it asked one that never was, so it showed nothing).
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111359GameTests {
    private Round111359GameTests() {}

    private static Block block(String id) { return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", id)); }

    private static Object call(Object target, String name, Object... args) { return ArmoryServiceGameTests.call(target, name, args); }

    /** The owner may adjust the plan; another player may not; a builder placed before owners were kept takes anyone. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void onlyTheOwnerAdjustsABuilder(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 2, 1);
        h.setBlock(at, block("producer/block_blueprint_builder"));
        BlockEntity builder = h.getBlockEntity(at);
        ServerPlayer owner = ArmoryServiceGameTests.player(h);
        ServerPlayer other = ArmoryServiceGameTests.player(h);
        h.assertTrue(!owner.getUUID().equals(other.getUUID()), "two players, one id");
        h.assertTrue((Boolean) call(builder, "mayAdjust", other), "a builder without an owner refused a player");
        call(builder, "setOwner", owner);
        h.assertTrue((Boolean) call(builder, "mayAdjust", owner), "its owner may not adjust the plan");
        h.assertFalse((Boolean) call(builder, "mayAdjust", other), "another player may adjust the plan");
        h.succeed();
    }

    /** A kinetic generator answers the kinetic capability Jade now reads, not the unregistered one it read. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void theKineticReadoutFindsTheStorage(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 2, 1);
        h.setBlock(at, block("producer/block_steam_kinetic_generator"));
        BlockPos abs = h.absolutePos(at);
        var level = h.getLevel();
        h.assertTrue(level.getCapability(IMioIcifCapabilities.KINETIC_STORAGE_BLOCK, abs, null) != null,
            "no kinetic storage on the registered capability");
        h.assertTrue(level.getCapability(KUCapabilities.KineticStorage.BLOCK, abs, null) == null,
            "the old KU capability is registered now: the Jade readout may use either");
        h.succeed();
    }
}
