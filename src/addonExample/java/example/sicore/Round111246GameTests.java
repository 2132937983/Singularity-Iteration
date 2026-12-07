package example.sicore;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.246: the thread the nano blade draws out of its tip ({@code NanoThread}): out with the cut, in before the blade is
 * sheathed, and it begins at the spinneret of the model.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111246GameTests {
    private Round111246GameTests() {}

    private static float length(float ticks) { return (Float) Round33GameTests.call(Round33GameTests.common("armory.blade.NanoThread"), "length", ticks); }

    @GameTest(template = "empty", batch = "round111246_thread", timeoutTicks = 20)
    public static void theThreadIsInBeforeTheBladeIsSheathed(GameTestHelper h) throws ReflectiveOperationException {
        Class<?> thread = Round33GameTests.common("armory.blade.NanoThread"), blade = Round33GameTests.common("armory.blade.CollabBlade");
        int cut = blade.getField("NANO_CUT_TICK").getInt(null), click = blade.getField("NANO_CLICK_TICK").getInt(null);
        int out = thread.getField("OUT").getInt(null), in = thread.getField("IN").getInt(null), gone = thread.getField("GONE").getInt(null);
        float full = thread.getField("LENGTH").getFloat(null);
        h.assertTrue(cut < out && out < in && in < gone && gone < click, "the ticks are out of order");
        for (float t = -1; t <= cut; t += 0.5F) h.assertTrue(length(t) == 0, "it is out at " + t + ", before the cut");
        for (float t = gone; t < 45; t += 0.5F) h.assertTrue(length(t) == 0, "it is still out at " + t);
        for (float t = out; t <= in; t += 0.5F) h.assertTrue(Math.abs(length(t) - full) < 1.0E-3F, "it is not full at " + t);
        for (float t = cut; t < out; t += 0.25F) h.assertTrue(length(t + 0.25F) > length(t), "it does not run out at " + t);
        for (float t = in; t < gone; t += 0.25F) h.assertTrue(length(t + 0.25F) < length(t), "it does not run in at " + t);
        // the blade leaves its place in the motion (1.5 frames a tick) no earlier than the thread is in
        var motion = Round111239GameTests.vmd("nano_cut.vmd");
        h.assertTrue(Round111239GameTests.apart(motion, gone * 3 / 2) > 3, "the blade is in its sheath when the thread is gone");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111246_spinneret", timeoutTicks = 20)
    public static void theThreadBeginsAtTheSpinneret(GameTestHelper h) throws ReflectiveOperationException {
        Class<?> thread = Round33GameTests.common("armory.blade.NanoThread");
        float x = thread.getField("TIP_X").getFloat(null), y = thread.getField("TIP_Y").getFloat(null);
        String obj = Round33GameTests.resource("/assets/siteration/model/slashblade/nano/model.obj");
        Map<Integer, float[]> vertices = new HashMap<>();
        double nearest = Double.MAX_VALUE;
        String part = "";
        for (String line : obj.split("\n")) {
            String[] w = line.split(" ");
            if ("v".equals(w[0])) vertices.put(vertices.size() + 1, new float[]{Float.parseFloat(w[1]), Float.parseFloat(w[2]), Float.parseFloat(w[3])});
            else if ("o".equals(w[0])) part = w[1];
            else if ("f".equals(w[0]) && "blade_luminous".equals(part))
                for (int i = 1; i < w.length; i++) {
                    float[] v = vertices.get(Integer.parseInt(w[i].split("/")[0]));
                    nearest = Math.min(nearest, Math.hypot(Math.hypot(v[0] - x, v[1] - y), v[2]));
                }
        }
        h.assertTrue(nearest < 1, "the spinneret is " + nearest + " from where the thread begins");
        h.succeed();
    }
}
