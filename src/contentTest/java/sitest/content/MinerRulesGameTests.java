package sitest.content;

import com.miophas.singularity_iteration.common.machine.mining.AbstractMinerBlockEntity;
import com.miophas.singularity_iteration.common.machine.mining.AdvancedMinerBlockEntity;
import com.miophas.singularity_iteration.common.machine.mining.MinerBlockEntity;
import com.miophas.singularity_iteration.common.machine.mining.MiningRules;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * 0.1.11.374 (architecture audit P3): both miners take their block rules from {@link MiningRules} and share
 * {@link AbstractMinerBlockEntity}. A block that holds water is never mined: removing it leaves its water.
 */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class MinerRulesGameTests {
    private MinerRulesGameTests() {}

    private static final BlockState SLAB = Blocks.COBBLESTONE_SLAB.defaultBlockState();
    private static final BlockState WET_SLAB = SLAB.setValue(BlockStateProperties.WATERLOGGED, true);

    /** What no miner takes, and what counts as an ore. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void rulesRefuseFluidsBedrockAndAir(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(1, 2, 1));
        List<String> wrong = new ArrayList<>();
        if (!MiningRules.canMine(level, Blocks.STONE.defaultBlockState(), at)) wrong.add("stone refused");
        if (!MiningRules.canMine(level, SLAB, at)) wrong.add("dry slab refused");
        for (BlockState refused : List.of(Blocks.AIR.defaultBlockState(), Blocks.BEDROCK.defaultBlockState(), Blocks.WATER.defaultBlockState(),
                Blocks.LAVA.defaultBlockState(), WET_SLAB, Blocks.BARRIER.defaultBlockState()))
            if (MiningRules.canMine(level, refused, at) || MiningRules.canMineKind(refused)) wrong.add(refused + " allowed");
        if (!MiningRules.isOre(Blocks.IRON_ORE.defaultBlockState()) || !MiningRules.isOre(Blocks.DEEPSLATE_DIAMOND_ORE.defaultBlockState())
                || !MiningRules.isOre(mio_icif_blocks.BLOCK_ORE_TIN.get().defaultBlockState()))
            wrong.add("an ore is not one");
        if (MiningRules.isOre(Blocks.STONE.defaultBlockState())) wrong.add("stone is an ore");
        h.assertTrue(wrong.isEmpty(), "rules: " + wrong);
        h.succeed();
    }

    /** Both machines are miners of the shared base, so the range, owner and loot code is one copy. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void bothMinersShareTheBase(GameTestHelper h) {
        h.setBlock(1, 2, 1, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "producer/block_miner_elc")));
        h.setBlock(3, 2, 1, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "producer/block_advanced_miner_elc")));
        h.assertTrue(h.getBlockEntity(new BlockPos(1, 2, 1)) instanceof MinerBlockEntity, "basic miner entity");
        h.assertTrue(h.getBlockEntity(new BlockPos(3, 2, 1)) instanceof AdvancedMinerBlockEntity, "advanced miner entity");
        h.succeed();
    }

    /**
     * An advanced miner told to mine cobblestone slabs takes the dry one and leaves the waterlogged one, with no water
     * set free. Before 0.1.11.374 it mined both and left a water source in the second hole.
     */
    @GameTest(template = "reactor_loop", timeoutTicks = 600)
    public static void theAdvancedMinerLeavesAWaterloggedBlock(GameTestHelper h) {
        for (int x = 0; x <= 12; x++) for (int z = 0; z <= 12; z++) for (int y = 1; y <= 10; y++) h.setBlock(x, y, z, Blocks.STONE);
        BlockPos dry = new BlockPos(3, 5, 3), wet = new BlockPos(9, 5, 9);
        h.setBlock(dry, SLAB);
        h.setBlock(wet, WET_SLAB);
        BlockPos at = new BlockPos(6, 11, 6);
        h.setBlock(at, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "producer/block_advanced_miner_elc")));
        h.setBlock(at.above(), Blocks.BARREL);
        var miner = (AdvancedMinerBlockEntity) h.getBlockEntity(at);
        miner.setFilterStack(0, new ItemStack(Blocks.COBBLESTONE_SLAB));
        miner.setWhitelistMode(true);
        ItemStack scanner = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "item_tool_od_scanner")));
        var api = MioIcifAPI.instance().getItemAPI();
        for (int i = 0; i < 10_000 && api.getElectricToolStored(scanner) < api.getElectricToolMaxEnergy(scanner); i++)
            if (api.chargeElectricTool(scanner, 1_000_000, false) <= 0) break;
        h.assertTrue(((IItemHandler) miner.getItemHandler()).insertItem(1, scanner, false).isEmpty(), "the scanner slot refused the scanner");
        miner.getEnergyStorageInternal().setStored(4_000_000);
        h.startSequence()
            .thenWaitUntil(() -> h.assertTrue(miner.minerState().name().startsWith("DONE"), "state " + miner.minerState()))
            .thenExecute(() -> {
                h.assertTrue(h.getBlockState(dry).isAir(), "the dry slab is still there: " + h.getBlockState(dry));
                h.assertTrue(h.getBlockState(wet).getBlock() instanceof SlabBlock && h.getBlockState(wet).getValue(BlockStateProperties.WATERLOGGED),
                    "the waterlogged slab was mined: " + h.getBlockState(wet));
                h.assertTrue(h.getBlockState(dry).getFluidState().isEmpty(), "water in the dry hole");
            })
            .thenSucceed();
    }
}
