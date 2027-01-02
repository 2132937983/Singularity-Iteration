package example.sicore;

import static example.sicore.Round33GameTests.call;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * GameTests of 0.1.11.491, what two audits of the blocks of a base found: water does not wash an open door away, what its owner said to a door stays when another drive works it, a lift
 * goes back when the floor it goes to is taken apart, and it brings nobody to a floor that is not for him. Written without a run: see docs/dev/bastion4/delivery.md.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111491GameTests {
    private Round111491GameTests() {}

    private static Block block(String name) { return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "bastion/" + name)); }

    private static void drive(GameTestHelper h, BlockPos at, Direction to) { h.setBlock(at, block("drive").defaultBlockState().setValue(BlockStateProperties.FACING, to)); }

    private static BlockEntity at(GameTestHelper h, BlockPos p) { return h.getLevel().getBlockEntity(h.absolutePos(p)); }

    /** A wall of shell with a frame round three by three of it, and a drive in the frame to the left of the door. */
    private static BlockPos door(GameTestHelper h) {
        for (int x = -1; x <= 5; x++) for (int y = 1; y <= 5; y++) {
            boolean in = x >= 1 && x <= 3 && y >= 2 && y <= 4, edge = x >= 0 && x <= 4 && !in;
            h.setBlock(new BlockPos(x, y, 2), block(edge ? "hull_dark" : "hull_light"));
        }
        BlockPos at = new BlockPos(0, 3, 2);
        drive(h, at, Direction.EAST);
        return at;
    }

    private static int free(GameTestHelper h) {
        int n = 0;
        for (int x = 1; x <= 3; x++) for (int y = 2; y <= 4; y++) { BlockPos p = h.absolutePos(new BlockPos(x, y, 2)); if (h.getLevel().getBlockState(p).getCollisionShape(h.getLevel(), p).isEmpty()) n++; }
        return n;
    }

    /** Water before an open door stays before it: all nine blocks are there, and it shuts. */
    @GameTest(template = "empty", batch = "round111491_water", timeoutTicks = 400)
    public static void waterDoesNotWashADoorAway(GameTestHelper h) {
        BlockPos power = door(h).north();
        h.setBlock(power, Blocks.REDSTONE_BLOCK);
        h.startSequence()
            .thenWaitUntil(() -> h.assertTrue(free(h) == 9, "open: " + free(h)))
            .thenExecute(() -> h.setBlock(new BlockPos(2, 4, 3), Blocks.WATER))
            .thenIdle(60)
            .thenExecute(() -> { for (int x = 1; x <= 3; x++) for (int y = 2; y <= 4; y++) h.assertBlockPresent(block("hull_light"), new BlockPos(x, y, 2)); })
            .thenExecute(() -> h.setBlock(new BlockPos(2, 4, 3), Blocks.AIR))
            .thenExecute(() -> h.setBlock(power, Blocks.AIR))
            .thenWaitUntil(() -> h.assertTrue(free(h) == 0, "shut: " + (9 - free(h))))
            .thenSucceed();
    }

    /** A stranger's drive in the same frame does not open to all what the owner keeps for himself; and it is his again when that one is gone. */
    @GameTest(template = "empty", batch = "round111491_owner", timeoutTicks = 200)
    public static void whatWasSaidToADoorStays(GameTestHelper h) {
        BlockPos first = door(h), second = new BlockPos(4, 2, 2);
        ServerPlayer p = Round33GameTests.survivalPlayer(h);
        h.startSequence()
            .thenIdle(5)
            .thenExecute(() -> {
                call(at(h, first), "builtFor", p.getUUID(), p.getScoreboardName());
                p.setShiftKeyDown(true);
                call(at(h, first), "use", p);
                p.setShiftKeyDown(false);
                h.assertTrue((boolean) call(at(h, first), "closed"), "it is not for him alone");
                drive(h, second, Direction.WEST);
                call(at(h, second), "builtFor", UUID.randomUUID(), "nobody");
            })
            .thenIdle(10)
            .thenExecute(() -> {
                h.assertTrue((boolean) call(at(h, second), "leads") && !(boolean) call(at(h, first), "leads"), "the lower one works it, and only that one");
                h.assertTrue((boolean) call(at(h, second), "closed") && (boolean) call(at(h, second), "belongsTo", p), "it is open to all now");
                h.setBlock(second, block("hull_dark"));
            })
            .thenIdle(10)
            .thenExecute(() -> {
                h.assertTrue((boolean) call(at(h, first), "leads") && (boolean) call(at(h, first), "closed"), "it forgot whose it is");
                Round33GameTests.remove(p);
            })
            .thenSucceed();
    }

    /** A piece of an open door that somebody copied here without its drive is a wall. */
    @GameTest(template = "empty", batch = "round111491_copy", timeoutTicks = 100)
    public static void aPieceOfADoorIsAWall(GameTestHelper h) {
        BlockState s = block("hull_light").defaultBlockState();
        IntegerProperty gap = (IntegerProperty) s.getBlock().getStateDefinition().getProperty("gap");
        BlockPos at = new BlockPos(2, 2, 2);
        h.setBlock(at, s.setValue(gap, 18));
        h.startSequence()
            .thenExecute(() -> h.assertTrue(h.getBlockState(at).getCollisionShape(h.getLevel(), h.absolutePos(at)).isEmpty(), "it is not open to begin with"))
            .thenWaitUntil(() -> h.assertTrue(h.getBlockState(at) == s, "it stays a hole"))
            .thenSucceed();
    }

    /** Two floors with a hatch of three by three each, four blocks apart. */
    private static BlockPos[] lift(GameTestHelper h) {
        BlockPos[] out = new BlockPos[2];
        for (int f = 0; f < 2; f++) {
            int y = 1 + 5 * f;
            for (int x = -2; x <= 6; x++) for (int z = -2; z <= 6; z++) {
                boolean in = x >= 1 && x <= 3 && z >= 1 && z <= 3, edge = x >= 0 && x <= 4 && z >= 0 && z <= 4 && !in;
                h.setBlock(new BlockPos(x, y, z), block(edge ? "hull_dark" : "deck_light"));
            }
            drive(h, out[f] = new BlockPos(0, y, 2), Direction.EAST);
        }
        return out;
    }

    private static boolean goes(GameTestHelper h) {
        return !h.getLevel().getEntitiesOfClass(Entity.class, new AABB(h.absolutePos(new BlockPos(2, 4, 2))).inflate(6), e -> BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath().equals("bastion_lift")).isEmpty();
    }

    /** The upper drive is taken away while the deck goes up: it comes back, and there is a floor again. */
    @GameTest(template = "empty", batch = "round111491_turn", timeoutTicks = 400)
    public static void aLiftWithoutItsFloorGoesBack(GameTestHelper h) {
        BlockPos[] at = lift(h);
        ServerPlayer p = Round33GameTests.survivalPlayer(h);
        h.startSequence()
            .thenWaitUntil(() -> h.assertTrue((boolean) call(at(h, at[0]), "here") && (boolean) call(at(h, at[1]), "landing"), "no lift"))
            .thenExecute(() -> call(at(h, at[1]), "use", p))
            .thenWaitUntil(() -> h.assertTrue(!(boolean) call(at(h, at[0]), "here"), "it does not leave"))
            .thenIdle(5)
            .thenExecute(() -> h.setBlock(at[1], block("hull_dark")))
            .thenWaitUntil(() -> h.assertTrue((boolean) call(at(h, at[0]), "here") && !goes(h), "it does not come back"))
            .thenExecute(() -> {
                for (int x = 1; x <= 3; x++) for (int z = 1; z <= 3; z++) {
                    BlockPos q = h.absolutePos(new BlockPos(x, 1, z));
                    h.assertTrue(!h.getLevel().getBlockState(q).getCollisionShape(h.getLevel(), q).isEmpty(), "a hole at " + x + " " + z);
                }
                Round33GameTests.remove(p);
            })
            .thenSucceed();
    }

    /** From the lower floor nobody gets to the upper one when its owner keeps that for himself. */
    @GameTest(template = "empty", batch = "round111491_closed", timeoutTicks = 200)
    public static void aLiftBringsNobodyWhereHeMayNotGo(GameTestHelper h) {
        BlockPos[] at = lift(h);
        ServerPlayer owner = Round33GameTests.survivalPlayer(h), other = Round33GameTests.survivalPlayer(h);
        h.startSequence()
            .thenWaitUntil(() -> h.assertTrue((boolean) call(at(h, at[0]), "here") && (boolean) call(at(h, at[1]), "landing"), "no lift"))
            .thenExecute(() -> {
                call(at(h, at[1]), "builtFor", owner.getUUID(), owner.getScoreboardName());
                owner.setShiftKeyDown(true);
                call(at(h, at[1]), "use", owner);
                owner.setShiftKeyDown(false);
                h.assertTrue(!owner.getUUID().equals(other.getUUID()), "two players are one");
                call(at(h, at[0]), "use", other);
            })
            .thenIdle(3)
            .thenExecute(() -> {
                h.assertTrue(!goes(h), "it goes up with somebody who may not be there");
                call(at(h, at[0]), "use", owner);
            })
            .thenIdle(3)
            .thenExecute(() -> {
                h.assertTrue(goes(h), "and it does not bring its owner");
                Round33GameTests.remove(owner);
                Round33GameTests.remove(other);
            })
            .thenSucceed();
    }
}
