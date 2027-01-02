package example.sicore;

import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.api.energy.facility.EnergyFacility;
import com.miophas.singularity_iteration.core.api.energy.facility.FacilitySpec;
import com.miophas.singularity_iteration.core.api.energy.facility.FacilityStatus;
import com.miophas.singularity_iteration.core.api.multiblock.mega.ZoneState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * GameTests of 0.1.11.473: shared accounts and large buildings with real blocks. The arithmetic is in the unit tests
 * ({@code AccountLedgerTest}, {@code ZoneSurveyTest}). Written without a run: see docs/design/grid.md.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111473GameTests {
    private Round111473GameTests() {}

    private static Block cable() { return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "wiring/cable/block_glass_cable")); }

    private static EnergyFacility account(GameTestHelper h, BlockPos at, long capacity) {
        h.setBlock(at, StationExample.CONTROLLER.get());
        StationController controller = h.getBlockEntity(at);
        var facility = controller.facility();
        h.assertTrue(facility != null, "a loaded controller has an account");
        facility.setCapacity(capacity);
        return facility;
    }

    /** Two networks at two outputs of one account: together they never get more than there is. */
    @GameTest(batch = "round111473", template = "reactor", timeoutTicks = 100)
    public static void twoNetworksShareOneAccount(GameTestHelper h) {
        var spec = FacilitySpec.of(StationExample.id("test_account"), 10_000);
        BlockPos seat = new BlockPos(3, 5, 3);
        h.setBlock(seat, CoreExampleMod.STORAGE.get());
        var facility = MioIcifAPI.instance().getEnergyFacilities().claim(h.getBlockEntity(seat), null, spec);
        long put = facility.generate(h.absolutePos(seat), 500, false);
        h.assertTrue(put == 500, "the account took " + put + " of 500 EU");
        InheritedSink[] sinks = new InheritedSink[2];
        for (int side = 0; side < 2; side++) {
            int z = 1 + side * 3;
            h.setBlock(new BlockPos(1, 2, z), StationExample.OUTPUT.get());
            h.assertTrue(facility.connect(h.getBlockEntity(new BlockPos(1, 2, z))), "the output did not join");
            for (int x = 2; x <= 4; x++) h.setBlock(new BlockPos(x, 2, z), cable());
            h.setBlock(new BlockPos(5, 2, z), CoreExampleMod.SINK.get());
            sinks[side] = h.getBlockEntity(new BlockPos(5, 2, z));
        }
        h.runAfterDelay(60, () -> {
            long got = sinks[0].stored() + sinks[1].stored();
            h.assertTrue(got + facility.stored() == 500, "500 EU became " + got + " + " + facility.stored());
            h.assertTrue(sinks[0].stored() > 0 && sinks[1].stored() > 0, "one network got nothing: " + sinks[0].stored() + ", " + sinks[1].stored());
            facility.dissolve();
            h.succeed();
        });
    }

    /** The energy stays in the account when the controller is broken, and comes back with a controller at the same place. */
    @GameTest(batch = "round111473", template = "empty", timeoutTicks = 60)
    public static void aBrokenControllerLosesNothing(GameTestHelper h) {
        BlockPos at = new BlockPos(2, 2, 2);
        var facility = account(h, at, 1_000_000);
        facility.generate(h.absolutePos(at), 777, false);
        h.setBlock(at, Blocks.AIR);
        h.assertTrue(facility.status() == FacilityStatus.RELEASED, "the account should wait for a controller");
        h.assertTrue(facility.generate(h.absolutePos(at), 5, false) == 0, "an account without a controller makes nothing");
        h.runAfterDelay(5, () -> {
            h.setBlock(at, StationExample.CONTROLLER.get());
            StationController again = h.getBlockEntity(at);
            h.assertTrue(again.facility().id().equals(facility.id()) && again.facility().stored() == 777, "the account did not come back");
            h.setBlock(at, Blocks.AIR);
            facility.dissolve();
            h.succeed();
        });
    }

    /** The core of the station: whole, damaged by one block, repaired. */
    @GameTest(batch = "round111473", template = "reactor", timeoutTicks = 100)
    public static void oneBlockDamagesAndRepairsAZone(GameTestHelper h) {
        BlockPos at = new BlockPos(3, 3, 1);
        h.setBlock(at, StationExample.CONTROLLER.get());
        StationController controller = h.getBlockEntity(at);
        StationController.drawing().zone("core").forEach((cell, rule) -> h.setBlock(at.offset(cell), rule.example()));
        BlockPos hit = at.offset(-1, -1, 1);
        h.runAfterDelay(20, () -> {
            h.assertTrue(controller.site().zone("core").state() == ZoneState.WHOLE, "core: " + controller.site().zone("core"));
            h.setBlock(hit, Blocks.AIR);
            h.runAfterDelay(3, () -> {
                h.assertTrue(controller.site().zone("core").state() == ZoneState.DAMAGED, "core: " + controller.site().zone("core"));
                h.assertTrue(controller.site().gaps("core", 9).size() == 1, "one gap");
                h.setBlock(hit, Blocks.IRON_BLOCK);
                h.runAfterDelay(3, () -> {
                    h.assertTrue(controller.site().isWorking(), "the repaired core does not work");
                    var facility = controller.facility();
                    h.setBlock(at, Blocks.AIR);
                    facility.dissolve();
                    h.succeed();
                });
            });
        });
    }
}
