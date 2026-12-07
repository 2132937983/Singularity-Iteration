package example.sicore;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.244: a collab blade with EU does not wear in ordinary use, but a super art (half of its durability at once) is
 * always paid. The rule only ({@code BladeResources.wear}); that SlashBlade follows it needs SlashBlade: capture scenes
 * {@code sb_balance} and {@code sb_wingman}.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111244GameTests {
    private Round111244GameTests() {}

    @GameTest(template = "empty", batch = "round111244_wear", timeoutTicks = 20)
    public static void aBladeWithEuWearsOnlyForSuperArts(GameTestHelper h) throws ReflectiveOperationException {
        Class<?> rules = Round33GameTests.common("armory.blade.BladeResources"), core = Round33GameTests.common("armory.blade.BladeCore");
        Object[] blades = Round33GameTests.common("armory.blade.CollabBlade").getEnumConstants();
        for (Object blade : blades) {
            String id = (String) blade.getClass().getField("id").get(blade);
            long hit = blade.getClass().getField("hitEu").getLong(blade), full = blade.getClass().getField("euMax").getLong(blade);
            int max = Round111231GameTests.json("data/siteration/slashblade/named_blades/" + id + ".json").getAsJsonObject("properties").get("max_damage").getAsInt();
            for (long eu : new long[]{full, hit, hit - 1, 0}) {
                Object c = core.getConstructor(String.class, long.class).newInstance(id, eu);
                boolean powered = eu >= hit;
                for (int amount : new int[]{1, 2})
                    h.assertTrue((Integer) Round33GameTests.call(rules, "wear", c, blade, amount, max) == (powered ? 0 : amount),
                        id + " with " + eu + " EU does not wear as it should by " + amount);
                h.assertTrue((Integer) Round33GameTests.call(rules, "wear", c, blade, max / 2, max) == max / 2,
                    id + " with " + eu + " EU does not pay for a super art");
            }
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111244_mixin", timeoutTicks = 20)
    public static void theWearMixinIsListed(GameTestHelper h) {
        h.assertTrue(Round111231GameTests.json("siteration.compat.mixins.json").getAsJsonArray("mixins").toString().contains("\"SlashBladeWearMixin\""),
            "the mixin is not listed");
        h.succeed();
    }
}
