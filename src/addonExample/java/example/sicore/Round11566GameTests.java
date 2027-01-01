package example.sicore;

import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Checks the flight allocator against the shipped rig: ten independent RCS apertures, two opening
 * acceleration pods, heel lift and the mutually exclusive graviton field emitters.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round11566GameTests {
    private Round11566GameTests() {}

    private static Object variant(String name) {
        return Enum.valueOf(cast(Round33GameTests.common("suit.QuantumNozzles$Variant")), name);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Class<Enum> cast(Class<?> c) { return (Class<Enum>) c; }

    private static List<?> chest(String v) {
        return (List<?>) Round33GameTests.call(Round33GameTests.common("suit.QuantumNozzles"), "chest", variant(v));
    }

    private static List<?> boots(String v) {
        return (List<?>) Round33GameTests.call(Round33GameTests.common("suit.QuantumNozzles"), "boots", variant(v));
    }

    private static Object get(Object n, String accessor) { return Round33GameTests.call(n, accessor); }

    private static float f(Object n, String accessor) { return (Float) get(n, accessor); }

    private static String s(Object n, String accessor) { return String.valueOf(get(n, accessor)); }

    private static Vec3 point(Object nozzle) {
        return new Vec3(f(nozzle, "x"), f(nozzle, "y"), f(nozzle, "z"));
    }

    private static Vec3 axis(Object nozzle) {
        return new Vec3(f(nozzle, "dx"), f(nozzle, "dy"), f(nozzle, "dz"));
    }

    private static void matches(GameTestHelper h, Vec3 actual, Vec3 expected, String what) {
        h.assertTrue(actual.distanceTo(expected) < .001, what + ": " + actual + " vs " + expected);
    }

    /** Each nozzle on the right has its mirror on the left. */
    private static void mirrored(GameTestHelper h, List<?> nozzles, String what) {
        for (Object n : nozzles) {
            String name = s(n, "name");
            if (!name.contains("right")) continue;
            Object twin = nozzles.stream().filter(o -> s(o, "name").equals(name.replace("right", "left"))).findFirst().orElse(null);
            h.assertTrue(twin != null, what + ": " + name + " has no left twin");
            h.assertTrue(Math.abs(f(n, "x") + f(twin, "x")) < 1e-4F && f(n, "y") == f(twin, "y") && f(n, "z") == f(twin, "z")
                && Math.abs(f(n, "dx") + f(twin, "dx")) < 1e-4F
                && f(n, "dy") == f(twin, "dy") && f(n, "dz") == f(twin, "dz"), what + ": " + name + " is not mirrored");
        }
    }

    /** The pods swing out on their hinges, and every set is the same on both sides. 0.1.11.469: which engine a flame comes out of is checked by ArmamentTest. */
    @GameTest(template = "empty", batch = "round11566_nozzles", timeoutTicks = 20)
    public static void thePodsSwingOut(GameTestHelper h) {
        Class<?> all = Round33GameTests.common("suit.QuantumNozzles");
        for (String v : List.of("BASE", "PROPULSION")) for (String side : List.of("left", "right")) {
            String name = "thruster_nozzle_" + side;
            Vec3 shut = point(named(chest(v), name));
            double length = 0;
            for (float opening : new float[]{0F, .5F, 1F}) {
                Object nozzle = named((List<?>) Round33GameTests.call(all, "chest", variant(v), opening), name);
                double angle = Math.toRadians(38 * opening);
                matches(h, axis(nozzle), new Vec3(0, Math.cos(angle), Math.sin(angle)), name + " exhaust axis");
                // where the hinge is, which slides out with the pod: the same length behind the nozzle at every opening
                Vec3 hinge = new Vec3(shut.x, 5.35 + .55 * opening, 7.29 + .42 * opening);
                double now = point(nozzle).distanceTo(hinge);
                if (opening == 0) length = now;
                h.assertTrue(Math.abs(now - length) < .01, name + " at " + opening + " is " + now + " from its hinge, not " + length);
            }
        }
        for (String v : List.of("BASE", "PROPULSION", "GRAVITON")) {
            mirrored(h, chest(v), v);
            mirrored(h, boots(v), v + " boots");
        }
        h.succeed();
    }

    private static long count(List<?> nozzles, String kind) {
        return nozzles.stream().filter(n -> s(n, "kind").equals(kind)).count();
    }

    @GameTest(template = "empty", batch = "round11566_variants", timeoutTicks = 20)
    public static void eachCoreHasItsNozzles(GameTestHelper h) {
        Class<?> variant = Round33GameTests.common("suit.QuantumNozzles$Variant");
        Class<?> core = Round33GameTests.common("suit.core.FrameCore");
        h.assertTrue(variant(("BASE")) == Round33GameTests.call(variant, "of", (Object) null), "no core is not the base set");
        h.assertTrue(variant("PROPULSION") == Round33GameTests.call(variant, "of", Enum.valueOf(cast(core), "PROPULSION")), "propulsion");
        h.assertTrue(variant("GRAVITON") == Round33GameTests.call(variant, "of", Enum.valueOf(cast(core), "GRAVITON")), "graviton");
        List<?> base = chest("BASE"), prop = chest("PROPULSION"), grav = chest("GRAVITON");
        for (List<?> jets : List.of(base, prop)) {
            h.assertTrue(jets.size() == 8 && count(jets, "RCS") == 6 && count(jets, "MAIN") == 2, "wrong chest exhausts");
            for (String side : List.of("left", "right")) {
                Object nozzle = named(jets, "thruster_nozzle_" + side);
                h.assertTrue(s(nozzle, "kind").equals("MAIN") && s(nozzle, "part").equals("BODY"), "unbound main nozzle");
            }
        }
        h.assertTrue(f(named(prop, "thruster_nozzle_left"), "size") > f(named(base, "thruster_nozzle_left"), "size"),
            "the propulsion frame lost its larger main exhaust");
        for (String v : List.of("BASE", "PROPULSION")) {
            List<?> feet = boots(v);
            h.assertTrue(feet.size() == 6 && count(feet, "RCS") == 4 && count(feet, "LIFT") == 2, "wrong boot ports");
        }
        h.assertTrue(grav.size() == 3 && count(grav, "FIELD") == 3 && boots("GRAVITON").size() == 2 && count(boots("GRAVITON"), "FIELD") == 2,
            "the graviton rig must emit fields only");
        h.succeed();
    }

    private static float out(Object n, float[] limbs, float throttle) {
        return (Float) Round33GameTests.call(Round33GameTests.common("suit.QuantumNozzles"), "output", n, limbs, throttle);
    }

    private static Object named(List<?> nozzles, String name) {
        return nozzles.stream().filter(n -> s(n, "name").equals(name)).findFirst().orElseThrow();
    }

    @GameTest(template = "empty", batch = "round11566_output", timeoutTicks = 20)
    public static void hoverLiftsAndCruisePushes(GameTestHelper h) {
        List<?> base = chest("BASE"), feet = boots("BASE");
        float[] hover = {0.45F, 0.45F, 0.75F, 0.75F}, cruise = {0.75F, 0.75F, 1F, 1F};
        Object pod = named(base, "thruster_nozzle_right");
        h.assertTrue(out(pod, hover, 0) == 0 && out(named(base, "thruster_nozzle_left"), hover, 0) == 0, "main thrust burns in hover");
        float[] asymmetrical = {0, 0, .2F, .8F};
        h.assertTrue(out(named(feet, "sole_right"), asymmetrical, 0) == .2F && out(named(feet, "sole_left"), asymmetrical, 0) == .8F,
                "heel lift does not follow the individual foot");
        h.assertTrue(out(pod, cruise, 1F) > .9F && out(named(base, "thruster_nozzle_left"), cruise, 1F) > .9F, "cruise does not push");
        h.assertTrue(out(named(base, "rcs_locator_shoulder_right_up"), cruise, 1F) == 0, "RCS fires before allocation");
        float nan = out(pod, new float[]{Float.NaN}, Float.NaN);
        h.assertTrue(nan == 0 && out(pod, null, 2F) <= 1F, "the output is not bounded");
        h.succeed();
    }
}
