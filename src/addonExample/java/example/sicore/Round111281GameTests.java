package example.sicore;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.281: with proportional line loss, sources of one class pool again; each still pays the loss of its own route. Two
 * 32 EU/t sources, one 2 cables from the load and one 10 cables away (on the same tin line), and one load that takes all:
 * the load gets 32 / (1 + 2 x 0.00625) + 32 / (1 + 10 x 0.00625) = 31.6 + 30.1 = 61.7 EU/t, and no source pays more than it
 * made (both spend all of it).
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111281GameTests {
    private Round111281GameTests() {}

    private static final String LINE_LOSS = "scex.independent.lineLoss";
    private static String before;

    @BeforeBatch(batch = "round111281_loss")
    public static void lossOn(ServerLevel level) {
        before = System.getProperty(LINE_LOSS);
        System.setProperty(LINE_LOSS, "proportional");
    }

    @AfterBatch(batch = "round111281_loss")
    public static void lossOff(ServerLevel level) {
        if (before == null) System.clearProperty(LINE_LOSS); else System.setProperty(LINE_LOSS, before);
    }

    @GameTest(template = "empty", batch = "round111281_loss", timeoutTicks = 120)
    public static void pooledSourcesEachPayTheirOwnLoss(GameTestHelper h) {
        var tin = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "wiring/cable/block_tin_cable_1"));
        // a line x 1..11 at z 1; the far source under x 1, the near one under x 9, the load at x 12
        for (int x = 1; x <= 11; x++) h.setBlock(new BlockPos(x, 2, 1), tin);
        BlockPos far = new BlockPos(1, 1, 1), near = new BlockPos(10, 1, 1), load = new BlockPos(12, 2, 1);
        h.setBlock(far, CoreExampleMod.SOURCE.get());
        h.setBlock(near, CoreExampleMod.SOURCE.get());
        h.setBlock(load, CoreExampleMod.SINK.get());
        InheritedSource a = h.getBlockEntity(far), b = h.getBlockEntity(near);
        InheritedSink sink = h.getBlockEntity(load);
        int[] tick = {0};
        long[] got = {0};
        h.onEachTick(() -> {
            int now = ++tick[0];
            a.generate(32);
            b.generate(32);
            long stored = sink.getEnergyStorageInternal().getAmount();
            if (now > 40) got[0] += stored;
            sink.getEnergyStorageInternal().setStored(0);
            if (now == 100) {
                double perTick = got[0] / 60.0;
                h.assertTrue(perTick > 59.5 && perTick < 63.5, "two sources with their own losses should deliver about 61.7 EU/t, was " + perTick);
                h.assertTrue(a.stored() <= 64 && b.stored() <= 64, "both sources should spend what they make, hold " + a.stored() + " and " + b.stored());
                h.succeed();
            }
        });
    }
}
