package example.sicore;

import static example.sicore.Round33GameTests.call;

import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.268: battery boxes of one tier next to each other are one bank. The energy goes to the box it is drawn from, one
 * output face sends a packet a tick for every box, an output face against a box of the bank is inside it, the redstone
 * thresholds read the bank, and breaking a box takes only its share.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111268GameTests {
    private Round111268GameTests() {}

    private static Block block(String path) { return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", path)); }

    private static BlockState box(String path, Direction facing) {
        BlockState s = block(path).defaultBlockState();
        if (s.hasProperty(BlockStateProperties.FACING)) s = s.setValue(BlockStateProperties.FACING, facing);
        else if (s.hasProperty(BlockStateProperties.HORIZONTAL_FACING) && facing.getAxis().isHorizontal()) s = s.setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
        return s;
    }

    private static Object storage(BlockEntity be) { return call(be, "getEnergyStorageInternal"); }

    private static long stored(BlockEntity be) { return (Long) call(storage(be), "getAmount"); }

    private static void set(BlockEntity be, long eu) { call(storage(be), "setStored", eu); }

    private static int bank(BlockEntity be) { return (Integer) call(be, "getBankSize"); }

    private static long sum(List<BlockEntity> all) {
        long s = 0;
        for (BlockEntity be : all) s += stored(be);
        return s;
    }

    private static List<BlockEntity> place(GameTestHelper h, String path, Direction facing, BlockPos... at) {
        List<BlockEntity> all = new ArrayList<>();
        for (BlockPos p : at) {
            h.setBlock(p, box(path, facing));
            all.add(h.getBlockEntity(p));
        }
        return all;
    }

    /** A row and one on top join; another tier beside them does not; the middle one's output into the top one is inside the bank. */
    @GameTest(template = "empty", batch = "round111268", timeoutTicks = 100)
    public static void oneTierJoinsOnAnyFace(GameTestHelper h) {
        List<BlockEntity> row = place(h, "wiring/block_mfsu", Direction.NORTH, new BlockPos(1, 1, 2), new BlockPos(2, 1, 2), new BlockPos(3, 1, 2));
        List<BlockEntity> top = place(h, "wiring/block_mfsu_charger", Direction.NORTH, new BlockPos(2, 2, 2));
        h.setBlock(new BlockPos(2, 1, 2), box("wiring/block_mfsu", Direction.UP));
        row.set(1, h.getBlockEntity(new BlockPos(2, 1, 2)));
        List<BlockEntity> other = place(h, "wiring/block_cesu", Direction.NORTH, new BlockPos(4, 1, 2));
        List<BlockEntity> lesu = place(h, "wiring/block_lesu", Direction.NORTH, new BlockPos(1, 1, 4));
        List<BlockEntity> eesu = place(h, "wiring/block_eesu_charger", Direction.NORTH, new BlockPos(2, 1, 4), new BlockPos(3, 1, 4));
        h.runAfterDelay(4, () -> {
            for (BlockEntity be : row) h.assertTrue(bank(be) == 4, "a row box is in a bank of " + bank(be));
            h.assertTrue(bank(top.get(0)) == 4, "the charge pad on top: " + bank(top.get(0)));
            h.assertTrue(bank(other.get(0)) == 1, "the CESU joined: " + bank(other.get(0)));
            h.assertTrue(bank(lesu.get(0)) == 1 && bank(eesu.get(0)) == 2, "LESU and EESU: " + bank(lesu.get(0)) + ", " + bank(eesu.get(0)));
            h.assertTrue((Integer) call(eesu.get(0), "bankTierCode") == 5 && (Integer) call(lesu.get(0), "bankTierCode") == 4, "tier codes");
            h.assertTrue(!(Boolean) call(row.get(1), "canProvidePowerFromSide", Direction.UP), "the face into the bank still outputs");
            h.assertTrue((Boolean) call(row.get(0), "canProvidePowerFromSide", Direction.NORTH), "an outer output face is closed");
            h.succeed();
        });
    }

    /** With nothing drawn the energy spreads by capacity, exactly; a redstone threshold reads the bank; breaking one takes its share. */
    @GameTest(template = "empty", batch = "round111268", timeoutTicks = 100)
    public static void theBankSpreadsAndReadsAsOne(GameTestHelper h) {
        List<BlockEntity> row = place(h, "wiring/block_cesu", Direction.UP, new BlockPos(1, 1, 1), new BlockPos(2, 1, 1), new BlockPos(3, 1, 1), new BlockPos(4, 1, 1));
        h.runAfterDelay(3, () -> {
            set(row.get(0), 300_000L);
            for (int i = 1; i < 4; i++) set(row.get(i), 0L);
            call(row.get(0), "setRedstoneMode", (byte) 1);
        });
        h.runAfterDelay(8, () -> {
            for (BlockEntity be : row) h.assertTrue(stored(be) == 75_000L, "not spread: " + stored(be));
            h.assertTrue(sum(row) == 300_000L, "energy made or lost: " + sum(row));
            h.assertTrue(!(Boolean) call(row.get(0), "shouldEmitRedstone"), "full by itself, not the bank");
            h.assertTrue((Long) call(row.get(2), "bankAmount") == 300_000L && (Long) call(row.get(2), "bankCapacity") == 1_200_000L, "bank numbers");
            for (BlockEntity be : row) set(be, 300_000L);
        });
        h.runAfterDelay(12, () -> {
            h.assertTrue((Boolean) call(row.get(0), "shouldEmitRedstone"), "a full bank sends no signal");
            h.setBlock(new BlockPos(2, 1, 1), Blocks.AIR);
        });
        h.runAfterDelay(16, () -> {
            h.assertTrue(bank(row.get(0)) == 1 && bank(row.get(2)) == 2, "after the break: " + bank(row.get(0)) + ", " + bank(row.get(2)));
            h.assertTrue(stored(row.get(0)) + stored(row.get(2)) + stored(row.get(3)) == 900_000L, "the others changed");
            h.succeed();
        });
    }

    /** A battery in an empty box of the bank is charged from the others. */
    @GameTest(template = "empty", batch = "round111268", timeoutTicks = 120)
    public static void aChargeSlotDrawsOnTheBank(GameTestHelper h) {
        List<BlockEntity> row = place(h, "wiring/block_bat_box", Direction.UP, new BlockPos(1, 1, 1), new BlockPos(2, 1, 1), new BlockPos(3, 1, 1));
        ItemStack battery = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "normal/item_lithium_battery")).getDefaultInstance();
        h.runAfterDelay(3, () -> {
            set(row.get(0), 0L);
            set(row.get(1), 40_000L);
            set(row.get(2), 40_000L);
            ((Container) row.get(0)).setItem(0, battery.copy());
        });
        h.runAfterDelay(60, () -> {
            ItemStack in = ((Container) row.get(0)).getItem(0);
            long charged = MioIcifAPI.instance().getItemAPI().getBatteryStored(in);
            h.assertTrue(charged > 0, "the battery got nothing: " + in);
            h.assertTrue(sum(row) + charged == 80_000L, "energy made or lost: " + sum(row) + " + " + charged);
            h.succeed();
        });
    }

    /** One cable on one box of four takes a packet a tick for every box (the independent network). */
    @GameTest(template = "empty", batch = "round111268_flow", timeoutTicks = 200)
    public static void oneFaceSendsForTheBank(GameTestHelper h) {
        List<BlockEntity> bank = place(h, "wiring/block_mfsu", Direction.UP, new BlockPos(1, 1, 1), new BlockPos(1, 1, 2), new BlockPos(1, 1, 3));
        h.setBlock(new BlockPos(1, 1, 4), box("wiring/block_mfsu", Direction.SOUTH));
        bank.add(h.getBlockEntity(new BlockPos(1, 1, 4)));
        h.setBlock(new BlockPos(1, 1, 5), block("wiring/cable/block_glass_cable"));
        h.setBlock(new BlockPos(1, 1, 6), box("wiring/block_eesu", Direction.SOUTH));
        BlockEntity sink = h.getBlockEntity(new BlockPos(1, 1, 6));
        h.runAfterDelay(3, () -> {
            for (BlockEntity be : bank) set(be, 10_000_000L);
            set(sink, 0L);
        });
        h.runAfterDelay(83, () -> {
            boolean network = (Boolean) call(storage(sink), "scexNetworkControlled");
            long got = stored(sink);
            // alone one MFSU face sends 2048 EU a tick: 80 ticks give 163,840 EU at most
            if (network) h.assertTrue(got > 3 * 163_840L, "the bank sent only " + got + " EU through one face");
            else h.assertTrue(got > 0, "nothing came out");
            h.assertTrue(sum(bank) + got == 40_000_000L, "energy made or lost: " + (sum(bank) + got));
            h.succeed();
        });
    }

    /** 0.1.11.275: a bank's packets are shared: two cables on a bank of four take four packets a tick in all, not eight. */
    @GameTest(template = "empty", batch = "round111268_flow", timeoutTicks = 200)
    public static void twoFacesShareTheBank(GameTestHelper h) {
        List<BlockEntity> bank = place(h, "wiring/block_mfsu", Direction.EAST, new BlockPos(1, 1, 1), new BlockPos(1, 1, 2), new BlockPos(1, 1, 3), new BlockPos(1, 1, 4));
        h.setBlock(new BlockPos(2, 1, 1), block("wiring/cable/block_glass_cable"));
        h.setBlock(new BlockPos(2, 1, 4), block("wiring/cable/block_glass_cable"));
        h.setBlock(new BlockPos(3, 1, 1), box("wiring/block_eesu", Direction.EAST));
        h.setBlock(new BlockPos(3, 1, 4), box("wiring/block_eesu", Direction.EAST));
        BlockEntity a = h.getBlockEntity(new BlockPos(3, 1, 1)), b = h.getBlockEntity(new BlockPos(3, 1, 4));
        h.runAfterDelay(3, () -> {
            for (BlockEntity be : bank) set(be, 10_000_000L);
            set(a, 0L);
            set(b, 0L);
        });
        h.runAfterDelay(83, () -> {
            long got = stored(a) + stored(b);
            // four packets of 2,048 EU a tick for 80 ticks at most (a tick or two of start-up aside)
            h.assertTrue(got <= 4L * 2048 * 82, "the bank sent " + got + " EU through two faces: more than its four packets a tick");
            h.assertTrue(got >= 4L * 2048 * 60, "the bank sent only " + got + " EU");
            h.assertTrue(sum(bank) + got == 40_000_000L, "energy made or lost");
            h.succeed();
        });
    }

    /** 0.1.11.275: a cable from one box of a bank to another box of the same bank moves nothing. */
    @GameTest(template = "empty", batch = "round111268_flow", timeoutTicks = 120)
    public static void aBankDoesNotChargeItself(GameTestHelper h) {
        List<BlockEntity> bank = place(h, "wiring/block_mfsu", Direction.UP, new BlockPos(1, 1, 1), new BlockPos(2, 1, 1));
        for (BlockPos p : new BlockPos[]{new BlockPos(1, 2, 1), new BlockPos(1, 2, 0), new BlockPos(1, 1, 0), new BlockPos(2, 1, 0)})
            h.setBlock(p, block("wiring/cable/block_glass_cable"));
        h.runAfterDelay(3, () -> {
            set(bank.get(0), 30_000_000L);
            set(bank.get(1), 0L);
        });
        h.runAfterDelay(60, () -> {
            h.assertTrue((Long) call(bank.get(0), "getBankOut") == 0L && (Long) call(bank.get(0), "getBankIn") == 0L,
                "the bank moved power through its own cable: out " + call(bank.get(0), "getBankOut") + ", in " + call(bank.get(0), "getBankIn"));
            h.assertTrue(sum(bank) == 30_000_000L, "energy made or lost: " + sum(bank));
            h.succeed();
        });
    }
}
