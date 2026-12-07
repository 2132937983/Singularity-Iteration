package example.sicore;

import java.io.InputStream;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.237 (SlashBlade collab B5): a Wingman fires a collab blade's art only when the blade has the EU for it; the manual
 * page of the collab blades is shipped in three languages.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111237GameTests {
    private Round111237GameTests() {}

    private static Class<?> res() { return Round33GameTests.common("armory.blade.BladeResources"); }

    private static Object kind(String name) { return Round1102GameTests.constant("armory.blade.CollabBlade", name); }

    private static Object fresh(String kind) { return Round33GameTests.call(Round33GameTests.common("armory.blade.BladeCore"), "fresh", kind(kind)); }

    private static boolean affordable(Object core, String kind) { return (Boolean) Round33GameTests.call(res(), "affordable", core, kind(kind)); }

    @GameTest(template = "empty", batch = "round111237_wingman", timeoutTicks = 20)
    public static void aWingmanFiresOnlyWhatTheBladeCanPay(GameTestHelper h) {
        h.assertTrue(!affordable(fresh("NANO"), "NANO"), "an empty nano blade can pay its art");
        h.assertTrue(affordable(Round33GameTests.call(fresh("NANO"), "withEu", 10_000L), "NANO"), "a charged nano blade cannot pay its art");
        h.assertTrue(affordable(Round33GameTests.call(fresh("QUANTUM"), "withEu", 20_000L), "QUANTUM"), "a charged quantum blade cannot pay its art");
        h.assertTrue(affordable(Round33GameTests.call(fresh("SINGULARITY"), "withEu", 100_000L), "SINGULARITY"), "a charged singularity blade cannot pay its art");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111237_manual", timeoutTicks = 20)
    public static void theManualExplainsTheBlades(GameTestHelper h) {
        Class<?> anchor = Round33GameTests.common("armory.WingmanStrikes");
        for (String dir : new String[]{"", "_zh_cn/", "_ja_jp/"}) {
            String path = "/assets/siteration/guides/siteration/manual/" + dir + "suit/collab_blades.md";
            try (InputStream in = anchor.getResourceAsStream(path)) {
                h.assertTrue(in != null, "missing " + path);
                String text = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                h.assertTrue(text.contains("parent: suit/index.md") && text.contains("siteration:item_tool_nanosaber"), path + " is not a suit page");
            } catch (java.io.IOException e) {
                throw new AssertionError(path, e);
            }
        }
        h.succeed();
    }
}
