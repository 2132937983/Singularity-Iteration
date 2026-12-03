package example.sicore;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.306 (AR2 b, hangar art): the top post of a stack shows the capital and the one under it the plain shaft, and the
 * state follows when a post is added or broken; a post is 5 px wide.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111306GameTests {
    private Round111306GameTests() {}

    @GameTest(template = "empty", batch = "round111306_post", timeoutTicks = 10)
    public static void postCapitalFollowsTheStack(GameTestHelper h) {
        Block post = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "producer/block_armory_hangar_post"));
        BooleanProperty top = (BooleanProperty) post.getStateDefinition().getProperty("top");
        h.assertTrue(top != null, "posts have a top state");
        BlockPos low = new BlockPos(2, 1, 2), high = low.above();
        h.setBlock(low, post.defaultBlockState());
        h.assertTrue(h.getBlockState(low).getValue(top), "a lone post shows its capital");
        h.setBlock(high, post.defaultBlockState());
        h.assertTrue(!h.getBlockState(low).getValue(top) && h.getBlockState(high).getValue(top), "only the upper post has the capital");
        BlockState s = h.getBlockState(low);
        var box = s.getShape(h.getLevel(), h.absolutePos(low)).bounds();
        h.assertTrue(Math.abs((box.maxX - box.minX) * 16 - 5) < 1e-6 && Math.abs((box.maxZ - box.minZ) * 16 - 5) < 1e-6, "5 px wide: " + box);
        h.destroyBlock(high);
        h.assertTrue(h.getBlockState(low).getValue(top), "the capital is back when the upper post goes");
        h.succeed();
    }
}
