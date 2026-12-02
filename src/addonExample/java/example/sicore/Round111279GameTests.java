package example.sicore;

import static example.sicore.Round33GameTests.call;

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
 * 0.1.11.279: a new config file defaults to proportional line loss, and proportional loss is paid by the source: a load
 * behind a tin line gets less than the source's 32 EU/t, by the cable's loss over the packet (0.2 EU / 32 EU a block).
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111279GameTests {
    private Round111279GameTests() {}

    private static final String LINE_LOSS = "scex.independent.lineLoss";
    private static String before;

    @BeforeBatch(batch = "round111279_loss")
    public static void lossOn(ServerLevel level) {
        before = System.getProperty(LINE_LOSS);
        System.setProperty(LINE_LOSS, "proportional");
    }

    @AfterBatch(batch = "round111279_loss")
    public static void lossOff(ServerLevel level) {
        if (before == null) System.clearProperty(LINE_LOSS); else System.setProperty(LINE_LOSS, before);
    }

    @GameTest(template = "empty", batch = "round111279")
    public static void aNewConfigDefaultsToProportionalLoss(GameTestHelper h) {
        try {
            Object value = Round33GameTests.common("Singularity_Iteration_Config").getField("ENERGY_NET_LINE_LOSS").get(null);
            Object fallback = call(value, "getDefault");
            h.assertTrue("proportional".equals(fallback), "the default line loss model should be proportional, was " + fallback);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
        h.succeed();
    }

    /** 12 tin cables: 12 x 0.2 / 32 = 7.5 % loss, so the load gets 32 / 1.075 = 29.8 EU/t of the source's 32. */
    @GameTest(template = "empty", batch = "round111279_loss", timeoutTicks = 120)
    public static void proportionalLossIsPaidByTheSource(GameTestHelper h) {
        BlockPos src = new BlockPos(0, 1, 1), load = new BlockPos(13, 1, 1);
        h.setBlock(src, CoreExampleMod.SOURCE.get());
        var tin = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "wiring/cable/block_tin_cable_1"));
        for (int x = 1; x <= 12; x++) h.setBlock(new BlockPos(x, 1, 1), tin);
        h.setBlock(load, CoreExampleMod.SINK.get());
        InheritedSource source = h.getBlockEntity(src);
        InheritedSink sink = h.getBlockEntity(load);
        int[] tick = {0};
        long[] got = {0};
        h.onEachTick(() -> {
            int now = ++tick[0];
            source.generate(32);
            long stored = sink.getEnergyStorageInternal().getAmount();
            if (now > 40) got[0] += stored;
            sink.getEnergyStorageInternal().setStored(0);
            if (now == 100) {
                double perTick = got[0] / 60.0;
                h.assertTrue(perTick > 28.5 && perTick < 31.0,
                    "12 tin cables should cost 7.5 %, so about 29.8 EU/t should arrive, was " + perTick);
                h.succeed();
            }
        });
    }
}
