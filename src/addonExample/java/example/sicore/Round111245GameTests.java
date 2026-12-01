package example.sicore;

import java.io.IOException;
import java.io.InputStream;
import javax.imageio.ImageIO;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.245: the collab blades' glow follows their EU and slash art ({@code BladeGlow}), and the blades that dim have an
 * {@code idle.png}: their texture with a weaker glow (0.1.11.246: it may have another colour, but no texel is brighter). The models are checked offline by {@code tools/art/check_sb1.py};
 * that SlashBlade draws them so needs SlashBlade: capture scene {@code blade_look}.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111245GameTests {
    private Round111245GameTests() {}

    private static int light(int argb) { return 299 * (argb >> 16 & 255) + 587 * (argb >> 8 & 255) + 114 * (argb & 255); }

    private static Object[] blades() { return Round33GameTests.common("armory.blade.CollabBlade").getEnumConstants(); }

    @GameTest(template = "empty", batch = "round111245_glow", timeoutTicks = 20)
    public static void theGlowShowsEuAndArt(GameTestHelper h) throws ReflectiveOperationException {
        Class<?> glow = Round33GameTests.common("armory.blade.BladeGlow"), core = Round33GameTests.common("armory.blade.BladeCore");
        for (Object blade : blades()) {
            String id = (String) blade.getClass().getField("id").get(blade);
            long hit = blade.getClass().getField("hitEu").getLong(blade);
            int art = (Integer) Round33GameTests.call(blade, "artTicks");
            for (long eu : new long[]{0, hit - 1, hit}) {
                Object c = core.getConstructor(String.class, long.class).newInstance(id, eu);
                String rest = eu >= hit ? "IDLE" : "OFF";
                long[] ticks = {-1, 0, art - 1, art};
                String[] expected = {rest, "ART", "ART", rest};
                for (int i = 0; i < ticks.length; i++) {
                    Object got = Round33GameTests.call(glow, "of", c, blade, ticks[i]);
                    h.assertTrue(expected[i].equals(got.toString()), id + " with " + eu + " EU, " + ticks[i] + " ticks into its art: " + got);
                }
            }
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111245_idle", timeoutTicks = 20)
    public static void theIdleTextureOnlyDims(GameTestHelper h) throws IOException {
        int dims = 0;
        for (Object blade : blades()) {
            if (!(Boolean) Round33GameTests.call(blade, "dimsWhenIdle")) continue;
            dims++;
            String folder = "/assets/mio_icif/model/slashblade/" + Round33GameTests.call(blade, "folder") + "/";
            try (InputStream a = blade.getClass().getResourceAsStream(folder + "texture.png"); InputStream b = blade.getClass().getResourceAsStream(folder + "idle.png")) {
                h.assertTrue(a != null && b != null, folder + " has no texture.png or idle.png");
                var full = ImageIO.read(a);
                var idle = ImageIO.read(b);
                h.assertTrue(full.getWidth() == idle.getWidth() && full.getHeight() == idle.getHeight(), folder + ": the two differ in size");
                int changed = 0;
                for (int y = 0; y < full.getHeight(); y++) for (int x = 0; x < full.getWidth(); x++) {
                    int p = full.getRGB(x, y), q = idle.getRGB(x, y);
                    if (p != q) changed++;
                    h.assertTrue(p >>> 24 == q >>> 24 && light(q) <= light(p),
                        folder + ": the idle texture is brighter or has another outline at " + x + ", " + y);
                }
                h.assertTrue(changed > 50, folder + ": the idle texture is the same");
            }
        }
        h.assertTrue(dims > 0, "no blade dims when idle");
        h.succeed();
    }
}
