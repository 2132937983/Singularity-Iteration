package sitest.content;

import com.miophas.singularity_iteration.common.item.tools.AbstractDrill;
import com.miophas.singularity_iteration.common.item.tools.ReachingTool;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_electric_hoe;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_items_tools;
import com.miophas.singularity_iteration.core.api.item.IBatteryItem;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** 0.1.11.464: the line round the blocks of an area tool shows what the blow takes, no more and no less. */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public class ToolReachGameTests {
    private static final BlockPos MIDDLE = new BlockPos(2, 2, 2);

    private static ServerPlayer facingWest(GameTestHelper h, ItemStack tool) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        BlockPos at = h.absolutePos(new BlockPos(5, 1, 2));
        p.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 90, 0);
        p.setItemInHand(InteractionHand.MAIN_HAND, tool);
        return p;
    }

    private static ItemStack tool(Item item, long energy, String key, int value) {
        ItemStack stack = new ItemStack(item);
        ((IBatteryItem) item).addEnergy(stack, energy - ((IBatteryItem) item).getEnergy(stack));
        if (key != null) CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt(key, value));
        return stack;
    }

    private static BlockHitResult hit(GameTestHelper h, BlockPos at, Direction face) {
        BlockPos pos = h.absolutePos(at);
        return new BlockHitResult(Vec3.atCenterOf(pos).relative(face, 0.5), face, pos, false);
    }

    private static Set<BlockPos> filled(GameTestHelper h) {
        Set<BlockPos> out = new HashSet<>();
        for (int x = 0; x < 5; x++) for (int y = 1; y < 7; y++) for (int z = 0; z < 5; z++) {
            BlockPos p = h.absolutePos(new BlockPos(x, y, z));
            if (!h.getLevel().getBlockState(p).isAir()) out.add(p);
        }
        return out;
    }

    private static void breaksWhatItShows(GameTestHelper h, ItemStack stack, BlockPos at) {
        ServerPlayer p = facingWest(h, stack);
        List<BlockPos> shown = ((ReachingTool) stack.getItem()).reach(h.getLevel(), p, stack, hit(h, at, Direction.EAST));
        Set<BlockPos> gone = filled(h);
        p.gameMode.destroyBlock(h.absolutePos(at));
        gone.removeAll(filled(h));
        p.discard();
        h.assertTrue(shown.size() == gone.size() && gone.equals(new HashSet<>(shown)), "shown " + shown + ", gone " + gone);
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void aDrillTakesWhatItShows(GameTestHelper h) {
        for (int y = 1; y <= 3; y++) for (int z = 1; z <= 3; z++) h.setBlock(new BlockPos(2, y, z), Blocks.STONE);
        h.setBlock(new BlockPos(2, 2, 1), Blocks.OBSIDIAN);
        h.setBlock(new BlockPos(2, 3, 2), Blocks.AIR);
        h.setBlock(new BlockPos(2, 3, 3), Blocks.OAK_PLANKS);
        breaksWhatItShows(h, tool(mio_icif_items_tools.IRIDIUM_DRILLER.get(), 100_000, AbstractDrill.AREA_KEY, 1), MIDDLE);
        h.succeed();
    }

    /** With energy for four uses it shows four blocks. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void aDrillShowsOnlyWhatItCanPayFor(GameTestHelper h) {
        for (int y = 1; y <= 3; y++) for (int z = 1; z <= 3; z++) h.setBlock(new BlockPos(2, y, z), Blocks.STONE);
        ItemStack drill = tool(mio_icif_items_tools.DIAMOND_DRILLER.get(), 4 * 80, AbstractDrill.AREA_KEY, 1);
        breaksWhatItShows(h, drill, MIDDLE);
        h.assertTrue(((IBatteryItem) drill.getItem()).getEnergy(drill) < 80, "energy left");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void aSawFellsWhatItShows(GameTestHelper h) {
        for (int y = 1; y <= 4; y++) h.setBlock(new BlockPos(2, y, 2), Blocks.OAK_LOG);
        h.setBlock(new BlockPos(3, 4, 3), Blocks.OAK_LOG);
        h.setBlock(new BlockPos(2, 5, 2), Blocks.OAK_LEAVES);
        ItemStack saw = tool(mio_icif_items_tools.IRON_CHAINSAW.get(), 30_000, null, 0);
        CustomData.update(DataComponents.CUSTOM_DATA, saw, tag -> tag.putBoolean("ChainsawFelling", true));
        breaksWhatItShows(h, saw, new BlockPos(2, 2, 2));
        h.succeed();
    }

    /** Who builds in creative breaks one block at a time, and one at a time is shown. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void creativeShowsNoArea(GameTestHelper h) {
        for (int y = 1; y <= 3; y++) for (int z = 1; z <= 3; z++) h.setBlock(new BlockPos(2, y, z), Blocks.STONE);
        ItemStack drill = tool(mio_icif_items_tools.IRIDIUM_DRILLER.get(), 100_000, AbstractDrill.AREA_KEY, 1);
        ServerPlayer p = facingWest(h, drill);
        p.setGameMode(GameType.CREATIVE);
        h.assertTrue(((ReachingTool) drill.getItem()).reach(h.getLevel(), p, drill, hit(h, MIDDLE, Direction.EAST)).isEmpty(), "an area in creative");
        p.discard();
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void aHoeTillsWhatItShows(GameTestHelper h) {
        for (int x = 1; x <= 3; x++) for (int z = 1; z <= 3; z++) h.setBlock(new BlockPos(x, 1, z), x == 3 ? Blocks.STONE : Blocks.DIRT);
        ItemStack hoe = tool(mio_icif_items_tools.IRON_HOE.get(), 10_000, "electric_hoe_range", mio_icif_electric_hoe.Range.RANGE_3X3.ordinal());
        ServerPlayer p = facingWest(h, hoe);
        BlockHitResult hit = hit(h, new BlockPos(2, 1, 2), Direction.UP);
        Set<BlockPos> shown = new HashSet<>(((ReachingTool) hoe.getItem()).reach(h.getLevel(), p, hoe, hit)), tilled = new HashSet<>();
        hoe.useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, hit));
        for (BlockPos pos : filled(h)) if (h.getLevel().getBlockState(pos).is(Blocks.FARMLAND)) tilled.add(pos);
        p.discard();
        h.assertTrue(tilled.size() == 6 && shown.equals(tilled), "shown " + shown + ", tilled " + tilled);
        h.succeed();
    }

    /** Every tool with a battery that is held in a hand has a built model; what has none is named here. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void noToolIsLeftFlat(GameTestHelper h) {
        List<String> flat = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            var id = BuiltInRegistries.ITEM.getKey(item);
            if (!id.getNamespace().equals("mio_icif") || !(item instanceof com.miophas.singularity_iteration.common.item.tools.mio_icif_tool_elc)
                || item instanceof ArmorItem || new ItemStack(item).getEquipmentSlot() != null && new ItemStack(item).getEquipmentSlot() != EquipmentSlot.MAINHAND) continue;
            String name = id.getPath().substring(id.getPath().lastIndexOf('/') + 1);
            var issue = com.miophas.singularity_iteration.common.armament.Issue.of(name);
            if (issue == null || ToolReachGameTests.class.getResource("/assets/mio_icif/armament/" + issue.file() + ".arms") == null) flat.add(name);
        }
        h.assertTrue(flat.isEmpty(), "without a model in the hand: " + new TreeSet<>(flat));
        h.succeed();
    }
}
