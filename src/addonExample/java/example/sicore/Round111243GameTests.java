package example.sicore;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.243 (SlashBlade collab R5): the ender dragon as a target of the collab blades' arts ({@code BladeTargets}), the
 * rest a Wingman takes for each art, and the manual's numbers. Super arts (what they cost) need SlashBlade: capture scene
 * {@code sb_balance}.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111243GameTests {
    private Round111243GameTests() {}

    private static Class<?> targets() { return Round33GameTests.common("armory.blade.BladeTargets"); }

    private static EnderDragon dragon(GameTestHelper h) {
        EnderDragon dragon = EntityType.ENDER_DRAGON.create(h.getLevel());   // not added to the level: it would fly off
        Vec3 at = h.absoluteVec(new Vec3(1, 2, 1));
        dragon.setPos(at);
        double x = 0;
        for (var part : dragon.getParts()) part.setPos(at.add(x += 3, 0, 0));
        return dragon;
    }

    @GameTest(template = "empty", batch = "round111243_parts", timeoutTicks = 20)
    public static void aDragonIsOneTargetHitOnItsNearestPart(GameTestHelper h) {
        EnderDragon dragon = dragon(h);
        for (var part : dragon.getParts()) {
            h.assertTrue(Round33GameTests.call(targets(), "whole", part) == dragon, part + " does not stand for its dragon");
            Vec3 inside = part.getBoundingBox().getCenter();
            h.assertTrue((Double) Round33GameTests.call(targets(), "distanceSqr", dragon, inside) == 0, "inside " + part + " the dragon is not reached");
        }
        Vec3 atHead = dragon.head.getBoundingBox().getCenter();
        h.assertTrue(Round33GameTests.call(targets(), "part", dragon, dragon.head.position().add(-1.5, 0.5, 0)) == dragon.head
            && dragon.head.getBoundingBox().contains(atHead), "a hit at its head does not land on it");
        h.assertTrue(!(Boolean) Round33GameTests.call(targets(), "movable", dragon), "the dragon would be pulled about");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111243_whole", timeoutTicks = 20)
    public static void anEnemyInOnePieceIsItself(GameTestHelper h) {
        LivingEntity husk = EntityType.HUSK.create(h.getLevel());
        husk.setPos(h.absoluteVec(new Vec3(1, 2, 1)));
        Vec3 from = husk.position().add(3, 0, 4);
        h.assertTrue(Round33GameTests.call(targets(), "whole", husk) == husk && Round33GameTests.call(targets(), "part", husk, from) == husk
            && (Boolean) Round33GameTests.call(targets(), "movable", husk), "a husk is not one movable target");
        h.assertTrue(Math.abs((Double) Round33GameTests.call(targets(), "distanceSqr", husk, from) - 25) < 1.0E-6, "the distance to it is not to its position");
        var arrow = EntityType.ARROW.create(h.getLevel());
        h.assertTrue(Round33GameTests.call(targets(), "whole", arrow) == null, "an arrow is a target");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111243_cut", timeoutTicks = 20)
    public static void theNanoCutGoesThroughThePartsOfADragon(GameTestHelper h) {
        EnderDragon dragon = dragon(h);
        Class<?> plane = Round33GameTests.common("armory.blade.CutPlane");
        Vec3 head = dragon.head.getBoundingBox().getCenter();
        Object through = Round33GameTests.call(plane, "of", head.add(0, 0, -4), new Vec3(0, 0, 1), 0.0, 8.0, 0.5);
        Object over = Round33GameTests.call(plane, "of", head.add(0, 20, -4), new Vec3(0, 0, 1), 0.0, 8.0, 0.5);
        h.assertTrue((Boolean) Round33GameTests.call(targets(), "crossed", dragon, through), "a cut through its head misses it");
        h.assertTrue(!(Boolean) Round33GameTests.call(targets(), "crossed", dragon, over), "a cut 20 blocks over it hits it");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111243_rest", timeoutTicks = 20)
    public static void aWingmanWaitsForTheWholeArtAndTheManualHasItsNumbers(GameTestHelper h) throws ReflectiveOperationException {
        Class<?> blade = Round33GameTests.common("armory.blade.CollabBlade");
        String[][] arts = {{"nano_cut", "NANO_CLICK_TICK"}, {"quantum_paths", "PATHS_CLICK_TICK"}, {"singularity_horizon", "HORIZON_BURST_TICK"}};
        Object[] blades = blade.getEnumConstants();
        for (int i = 0; i < 3; i++) {
            int rest = (Integer) Round33GameTests.call(blades[i], "artTicks"), hit = blade.getField(arts[i][1]).getInt(null);
            h.assertTrue(rest > hit, arts[i][0] + ": the Wingman moves on at " + rest + ", the art hits at " + hit);
            // 1.5 frames a tick; complete() checks that the motion has a key on every frame
            Round111239GameTests.complete(h, Round111239GameTests.vmd(arts[i][0] + ".vmd"), "hardpointA", rest * 3 / 2 + 1);
        }
        float[][] damage = {(float[]) blade.getField("NANO_CUT_DAMAGE").get(null), (float[]) blade.getField("PATHS_DAMAGE").get(null),
            (float[]) blade.getField("HORIZON_DAMAGE").get(null)};
        for (String lang : new String[]{"", "_zh_cn/", "_ja_jp/"}) {
            String page = Round33GameTests.resource("/assets/siteration/guides/siteration/manual/" + lang + "suit/collab_blades.md");
            for (float[] three : damage) {
                StringBuilder row = new StringBuilder();
                for (float d : three) row.append(row.isEmpty() ? "" : " / ").append(d == (int) d ? String.valueOf((int) d) : String.valueOf(d));
                h.assertTrue(page.contains(row), "the manual (" + lang + ") does not have " + row);
            }
        }
        h.succeed();
    }
}
