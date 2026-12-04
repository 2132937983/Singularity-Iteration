package example.sicore;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.333 (quantum module look, grid telemetry): a wearer who reads a new block is a visor scan for the players near;
 * the same block read again within a second is not, after a second away it is again, and a reader without the unit (the
 * meter in hand) shows none. The pulse, the arcs and the sounds are seen and heard in game.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111333GameTests {
    private Round111333GameTests() {}

    private static Class<?> meter() {
        return Round33GameTests.common("menu.tool.MeterHudPacket");
    }

    private static boolean scanned(ServerPlayer p, BlockPos pos) {
        return (Boolean) Round33GameTests.call(meter(), "scanned", p, pos);
    }

    @GameTest(template = "empty", batch = "round111333_scan", timeoutTicks = 20)
    public static void aNewBlockIsAScanTheSameOneNot(GameTestHelper h) {
        ServerPlayer p = Round33GameTests.survivalPlayer(h);
        p.getInventory().clearContent();
        BlockPos a = h.absolutePos(new BlockPos(1, 1, 1)), b = h.absolutePos(new BlockPos(2, 1, 1));
        h.assertTrue(!scanned(p, a), "a scan without the unit");
        p.setItemSlot(EquipmentSlot.HEAD, Round1101GameTests.piece("helmet", "GRID_TELEMETRY"));
        p.setItemSlot(EquipmentSlot.CHEST, Round1101GameTests.piece("chestplate"));
        p.setItemSlot(EquipmentSlot.LEGS, Round1101GameTests.piece("leggings"));
        p.setItemSlot(EquipmentSlot.FEET, Round1101GameTests.piece("boots"));
        h.assertTrue(scanned(p, a), "the first block is no scan");
        h.assertTrue(!scanned(p, a), "the same block scanned again");
        h.assertTrue(scanned(p, b), "another block is no scan");
        Round33GameTests.remove(p);
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111333_again", timeoutTicks = 60)
    public static void theSameBlockAfterASecondAwayIsAScanAgain(GameTestHelper h) {
        ServerPlayer p = Round33GameTests.survivalPlayer(h);
        p.getInventory().clearContent();
        p.setItemSlot(EquipmentSlot.HEAD, Round1101GameTests.piece("helmet", "GRID_TELEMETRY"));
        p.setItemSlot(EquipmentSlot.CHEST, Round1101GameTests.piece("chestplate"));
        p.setItemSlot(EquipmentSlot.LEGS, Round1101GameTests.piece("leggings"));
        p.setItemSlot(EquipmentSlot.FEET, Round1101GameTests.piece("boots"));
        BlockPos a = h.absolutePos(new BlockPos(1, 1, 1));
        h.assertTrue(scanned(p, a), "the first block is no scan");
        h.runAfterDelay(25, () -> {
            h.assertTrue(scanned(p, a), "the same block after a second away is no scan");
            Round33GameTests.remove(p);
            h.succeed();
        });
    }
}
