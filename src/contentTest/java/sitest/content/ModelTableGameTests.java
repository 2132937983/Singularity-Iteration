package sitest.content;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import com.miophas.singularity_iteration.common.block.energycontainer.GesuPortBlock;
import com.miophas.singularity_iteration.common.block.oilrig.OilRigPartBlock;
import com.miophas.singularity_iteration.common.machine.storage.ChargePadBlock;
import com.miophas.singularity_iteration.common.machine.storage.StorageBoxBlock;
import com.miophas.singularity_iteration.common.machine.storage.StorageBoxBlockEntity;
import com.miophas.singularity_iteration.common.machine.storage.StorageTier;
import com.miophas.singularity_iteration.common.machine.solar.SolarPanel;
import com.miophas.singularity_iteration.common.machine.solar.SolarFootprint;
import com.miophas.singularity_iteration.common.machine.solar.SolarPanelBlock;
import com.miophas.singularity_iteration.common.machine.solar.SolarPanelBlockEntity;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** 0.1.11.414: the families that became one class with a table (storage boxes, solar panels, kinetic generators, GESU modules, oil rigs). */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class ModelTableGameTests {
    private ModelTableGameTests() {}

    private static Block block(String path) { return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", path)); }

    /** The columns a rig drills, in order: below the world's floor every step ends a column, so nothing is drilled. */
    private static List<String> columns(GameTestHelper h, String rig, int steps) {
        Block block = block(rig);
        BlockPos at = new BlockPos(0, h.getLevel().getMinBuildHeight() + 1, 0);
        BlockEntity core = ((EntityBlock) block).newBlockEntity(at, block.defaultBlockState());
        List<String> out = new ArrayList<>();
        try {
            Method drill = null;
            for (Class<?> c = core.getClass(); drill == null; c = c.getSuperclass())
                try { drill = c.getDeclaredMethod("tryDrill", Level.class, BlockPos.class); } catch (NoSuchMethodException e) { /* the superclass */ }
            drill.setAccessible(true);
            Method where = core.getClass().getMethod("getDrillCoordinate");
            for (int i = 0; i < steps; i++) {
                drill.invoke(core, h.getLevel(), at);
                BlockPos target = (BlockPos) where.invoke(core);
                out.add(target.getX() + "," + target.getZ());
            }
        } catch (ReflectiveOperationException e) { throw new AssertionError(rig, e); }
        return out;
    }

    private static BlockEntity entity(Block block) { return ((EntityBlock) block).newBlockEntity(BlockPos.ZERO, block.defaultBlockState()); }

    /** The plain rig: nine columns at each of five distances, then it stays where it is. The dimension rig: a square spiral. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void rigsKeepTheirDrillingPath(GameTestHelper h) {
        List<String> plain = new ArrayList<>();
        int[][] round = {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
        for (int distance = 1; distance <= 5; distance++) for (int[] d : round) plain.add(d[0] * distance + "," + d[1] * distance);
        for (int i = 0; i < 3; i++) plain.add("-5,-5");
        List<String> drilled = columns(h, "oilrig/block_oil_rig_core", 48);
        h.assertTrue(drilled.equals(plain), "oil rig columns " + drilled);

        List<String> spiral = List.of("0,0 0,1 1,1 1,0 1,-1 0,-1 -1,-1 -1,0 -1,1 -1,2 0,2 1,2 2,2 2,1 2,0 2,-1 2,-2 1,-2 0,-2 -1,-2 -2,-2 -2,-1 -2,0 -2,1 -2,2 -2,3 -1,3 0,3 1,3 2,3".split(" "));
        drilled = columns(h, "oilrig/block_dimension_oil_rig_core", 30);
        h.assertTrue(drilled.equals(spiral), "dimension oil rig columns " + drilled);
        h.succeed();
    }

    /** Each tier has a box and a pad that hold its numbers (a store for high power has no pad); no two tiers share a bank. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void eachStorageTierHasABoxAndAPad(GameTestHelper h) {
        Map<StorageTier, List<Boolean>> found = new EnumMap<>(StorageTier.class);
        Set<Integer> codes = new HashSet<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            if (!(block instanceof StorageBoxBlock box)) continue;
            StorageTier tier = box.tier();
            StorageBoxBlockEntity be = (StorageBoxBlockEntity) entity(block);
            found.computeIfAbsent(tier, k -> new ArrayList<>()).add(block instanceof ChargePadBlock);
            codes.add(be.bankTierCode());
            h.assertTrue(be.tier() == tier && be.bankTierCode() == tier.ordinal() && be.bankCapacity() == tier.capacity
                && be.getPacketSize() == tier.rate() && be.getPacketCount() == tier.packets && be.peakStore() == tier.peak && be.getType().isValid(block.defaultBlockState()),
                block + ": holds " + be.bankCapacity() + " EU, packets of " + be.getPacketSize() + ", bank " + be.bankTierCode());
        }
        for (StorageTier tier : StorageTier.values())
            h.assertTrue(tier.peak ? List.of(false).equals(found.get(tier)) : found.getOrDefault(tier, List.of()).size() == 2 && new HashSet<>(found.get(tier)).size() == 2,
                tier + ": box and pad " + found.get(tier));
        h.assertTrue(codes.size() == StorageTier.values().length, "bank codes " + codes);
        h.succeed();
    }

    /** Each row of the solar table is its own registered block, block entity and menu. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void eachSolarPanelIsItsOwnRow(GameTestHelper h) {
        Set<Object> types = new HashSet<>();
        for (SolarPanel panel : SolarPanel.values()) {
            Block block = block(panel.path);
            h.assertTrue(block instanceof SolarPanelBlock p && p.panel() == panel, panel + ": " + block);
            SolarPanelBlockEntity be = (SolarPanelBlockEntity) entity(block);
            types.add(be.getType());
            h.assertTrue(be.getType().isValid(block.defaultBlockState()), panel + ": block entity " + BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(be.getType()));
            h.assertTrue(block.defaultBlockState().hasProperty(panel.lamp), panel + ": no " + panel.lamp);
            h.assertTrue(block.defaultBlockState().hasProperty(BlockStateProperties.NORTH) == (panel.tie != SolarFootprint.Tie.NONE), panel + ": linked states");
        }
        h.assertTrue(types.size() == SolarPanel.values().length, "two panels share a block entity type");
        h.succeed();
    }

    /** The GESU modules and the oil rig parts, now one block class each, still make their own block entities. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void eachModuleMakesItsOwnBlockEntity(GameTestHelper h) {
        Set<Object> types = new HashSet<>();
        int modules = 0;
        for (Block block : BuiltInRegistries.BLOCK) {
            if (!(block instanceof GesuPortBlock || block instanceof OilRigPartBlock)) continue;
            modules++;
            BlockEntity be = entity(block);
            types.add(be.getType());
            h.assertTrue(be.getType().isValid(block.defaultBlockState()), block + ": " + BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(be.getType()));
            h.assertTrue(block.defaultBlockState().getTicker(h.getLevel(), be.getType()) != null, block + " does not tick");
        }
        h.assertTrue(modules == 7 && types.size() == 7, modules + " modules, " + types.size() + " block entity types");
        h.succeed();
    }
}
