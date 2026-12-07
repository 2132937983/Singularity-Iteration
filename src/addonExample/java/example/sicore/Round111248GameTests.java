package example.sicore;

import com.google.gson.JsonObject;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.248: the light of the echoes follows how much of them there is, and the singularity blade's summoned swords have
 * the colour of its new look. The tidal pull on its own target needs SlashBlade: capture scene {@code sb_balance}.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111248GameTests {
    private Round111248GameTests() {}

    @GameTest(template = "empty", batch = "round111248_echo", timeoutTicks = 20)
    public static void anEchoOfMoreFacesGivesEachLessLight(GameTestHelper h) throws ReflectiveOperationException {
        Class<?> light = Round33GameTests.common("armory.blade.EchoLight");
        float[] square = {0, 0, 0, 2, 0, 0, 2, 0, 2, 0, 0, 2}, triangle = {1, 1, 1, 1, 4, 1, 1, 1, 3};
        float area = (Float) light.getMethod("area", List.class).invoke(null, List.of(square, triangle));
        h.assertTrue(Math.abs(area - 7) < 1e-4, "a 2 x 2 square and a 3 x 2 triangle have an area of " + area + ", not 7");
        float plain = light.getField("PLAIN").getFloat(null), last = 1;
        var scale = light.getMethod("scale", float.class);
        for (float a : new float[]{0, plain / 2, plain})
            h.assertTrue((Float) scale.invoke(null, a) == 1F, "an echo of " + a + " has less than full light");
        for (float a = plain * 1.2F; a < plain * 4; a *= 1.2F) {
            float s = (Float) scale.invoke(null, a);
            h.assertTrue(s < last && Math.abs(s * a - plain) < 1e-3, "an echo of " + a + " has light " + s);
            last = s;
        }
        float least = (Float) scale.invoke(null, plain * 1000);
        h.assertTrue(least >= 0.1F && least <= last, "the least light is " + least);
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111248_colour", timeoutTicks = 20)
    public static void theSingularityBladesSwordsMatchItsLook(GameTestHelper h) throws ReflectiveOperationException {
        Class<?> blade = Round33GameTests.common("armory.blade.CollabBlade");
        int now = blade.getField("SWORDS").getInt(null), old = blade.getField("OLD_SWORDS").getInt(null);
        JsonObject json = Round111231GameTests.json("/data/siteration/slashblade/named_blades/singularity_blade.json");
        int named = colour(json);
        h.assertTrue(named == now, "a new blade has swords of " + Integer.toHexString(named) + ", an old one gets " + Integer.toHexString(now));
        h.assertTrue(now != old, "an old blade keeps its colour");
        h.succeed();
    }

    private static int colour(JsonObject json) {
        if (json.has("summon_sword_color")) return json.get("summon_sword_color").getAsInt();
        for (var e : json.entrySet())
            if (e.getValue().isJsonObject()) {
                int found = colour(e.getValue().getAsJsonObject());
                if (found != -1) return found;
            }
        return -1;
    }
}
