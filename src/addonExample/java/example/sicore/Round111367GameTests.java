package example.sicore;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.367 (structure review, group 5): the dead [Scanner] config section is gone. The EU text and market save tests
 * moved in 0.1.11.370 to the JUnit EuTextTest and the content GameTest MarketAndConfigGameTests.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111367GameTests {
    private Round111367GameTests() {}

    private static final String COMMON = "com.miophas.singularity_iteration." + "common.";

    private static Class<?> common(String name) {
        try { return Class.forName(COMMON + name); } catch (ClassNotFoundException e) { throw new IllegalStateException(e); }
    }

    /** The common config has no [Scanner] section any more. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void theDeadScannerSectionIsGone(GameTestHelper h) throws ReflectiveOperationException {
        var field = common("Singularity_Iteration_Config").getDeclaredField("SPEC");
        field.setAccessible(true);
        ModConfigSpec spec = (ModConfigSpec) field.get(null);
        h.assertTrue(!spec.getSpec().contains("Scanner"), "the [Scanner] section is still in the spec");
        h.assertTrue(spec.getSpec().contains("ScannerPricing"), "the live [ScannerPricing] section is missing");
        h.succeed();
    }
}
