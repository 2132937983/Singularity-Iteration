package example.sicore;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.247: the singularity blade's new look: how many cells of its sheath are lit, that the model has each of them, and
 * that the files of the small hole's shader fit together. The look itself: capture scenes {@code blade_look} and
 * {@code blade_extra}.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111247GameTests {
    private Round111247GameTests() {}

    private static Object blade(int i) { return Round33GameTests.common("armory.blade.CollabBlade").getEnumConstants()[i]; }

    @GameTest(template = "empty", batch = "round111247_cells", timeoutTicks = 20)
    public static void eachBegunFifthOfTheEuLightsACell(GameTestHelper h) throws ReflectiveOperationException {
        Class<?> glow = Round33GameTests.common("armory.blade.BladeGlow"), core = Round33GameTests.common("armory.blade.BladeCore");
        Object blade = blade(2);
        long full = blade.getClass().getField("euMax").getLong(blade), hit = blade.getClass().getField("hitEu").getLong(blade);
        int cells = glow.getField("CELLS").getInt(null);
        long[] eu = {0, hit - 1, hit, full / 5, full / 5 + 1, full / 2, full * 4 / 5, full * 4 / 5 + 1, full};
        int[] lit = {0, 0, 1, 1, 2, 3, 4, 5, 5};
        for (int i = 0; i < eu.length; i++) {
            Object c = core.getConstructor(String.class, long.class).newInstance("singularity_blade", eu[i]);
            int got = (Integer) Round33GameTests.call(glow, "cells", c, blade);
            h.assertTrue(got == lit[i] && got <= cells, eu[i] + " EU lights " + got + " cells, not " + lit[i]);
        }
        Map<String, Integer> faces = new HashMap<>();
        String part = "";
        for (String line : Round33GameTests.resource("/assets/siteration/model/slashblade/singularity/model.obj").split("\n"))
            if (line.startsWith("o ")) part = line.substring(2);
            else if (line.startsWith("f ")) faces.merge(part, 1, Integer::sum);
        for (String of : new String[]{"sheath", "item_blade", "item_damaged"})
            for (int i = 0; i < cells; i++)
                h.assertTrue(faces.getOrDefault(of + "_cell" + i, 0) > 0, "the model has no " + of + "_cell" + i);
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111247_shader", timeoutTicks = 20)
    public static void theHolesShaderFitsTogether(GameTestHelper h) {
        String path = "/assets/siteration/shaders/core/blade_hole";
        String json = Round33GameTests.resource(path + ".json"), vsh = Round33GameTests.resource(path + ".vsh"), fsh = Round33GameTests.resource(path + ".fsh");
        h.assertTrue(json != null && vsh != null && fsh != null, "a file of the shader is missing");
        for (String uniform : new String[]{"ModelViewMat", "ProjMat"})
            h.assertTrue(json.contains("\"" + uniform + "\"") && vsh.contains("uniform mat4 " + uniform), uniform + " is not in both files");
        Set<String> given = new HashSet<>(), taken = new HashSet<>();
        for (String line : vsh.split("\n")) if (line.startsWith("out ")) given.add(line.substring(4));
        for (String line : fsh.split("\n")) if (line.startsWith("in ")) taken.add(line.substring(3));
        h.assertTrue(given.equals(taken) && given.size() == 4, "the vertex shader gives " + given + ", the fragment shader takes " + taken);
        h.succeed();
    }
}
