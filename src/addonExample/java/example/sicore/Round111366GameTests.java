package example.sicore;

import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.366 (structure review, group 2, batch 2): the named energy entry points that replace
 * getEnergyStorageInternal() in the mod content behave like the storage calls they wrap.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111366GameTests {
    private Round111366GameTests() {}

    private static final BlockPos AT = new BlockPos(1, 2, 1);

    private static AbstractEnergyBlockEntity machine(GameTestHelper h, String path, long eu) {
        h.setBlock(AT, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", path)));
        var be = (AbstractEnergyBlockEntity) h.getBlockEntity(AT);
        be.getEnergyStorage().generateEnergy(eu, false);
        return be;
    }

    /** A reserved payment leaves the storage at once; a commit keeps it out, a cancel puts it back. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void aReservedPaymentCommitsOrComesBack(GameTestHelper h) {
        var be = machine(h, "producer/block_powder_elc", 600);
        long start = be.getEnergyStorage().getAmount();
        h.assertTrue(start >= 500, "the macerator stored only " + start + " EU");
        var kept = be.reserveEnergy(300);
        h.assertTrue(kept != null && be.getEnergyStorage().getAmount() == start - 300, "the reserve did not take 300 EU");
        kept.commit();
        h.assertTrue(be.getEnergyStorage().getAmount() == start - 300, "the commit changed the balance");
        var dropped = be.reserveEnergy(200);
        h.assertTrue(dropped != null, "no second reserve");
        dropped.cancel();
        h.assertTrue(be.getEnergyStorage().getAmount() == start - 300, "the cancel did not give the 200 EU back");
        h.assertTrue(be.reserveEnergy(start) == null, "a reserve above the balance was accepted");
        h.succeed();
    }

    /** The exact balance has the same whole EU as the public view, and an exact use takes from it. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void theExactBalanceMatchesTheView(GameTestHelper h) {
        var be = machine(h, "producer/block_powder_elc", 500);
        var exact = be.exactEnergy();
        h.assertTrue(exact.whole() == be.getEnergyStorage().getAmount(), "exact " + exact + " but the view says " + be.getEnergyStorage().getAmount());
        var half = new com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyAmount(100, 0);
        h.assertTrue(be.useExactEnergy(half, false).equals(half), "the exact use did not take 100 EU");
        h.assertTrue(be.exactEnergy().whole() == exact.whole() - 100, "the balance did not drop by 100 EU");
        h.succeed();
    }

    /** The output rate is what the grid sees as the most it may take. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void theOutputRateIsTheMaxExtract(GameTestHelper h) {
        var be = machine(h, "wiring/block_wireless_power_transmission_node", 0);
        be.setOutputRate(1234);
        h.assertTrue(be.getEnergyStorage().getMaxExtract() == 1234, "max extract " + be.getEnergyStorage().getMaxExtract());
        be.setOutputRate(0);
        h.assertTrue(be.getEnergyStorage().getMaxExtract() == 0, "the output did not stop");
        h.succeed();
    }
}
