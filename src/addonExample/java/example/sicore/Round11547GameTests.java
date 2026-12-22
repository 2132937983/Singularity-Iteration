package example.sicore;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.47: a Wingman floats a little in the hover, not on the ground or at speed; its head turns first and the body follows at a
 * bounded rate (the aim follows the head).
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round11547GameTests {
    private Round11547GameTests() {}

    private static float bob(float age, float air, float flight, float ready) {
        return (Float) Round33GameTests.call(Round33GameTests.common("armory.WingmanPoise"), "hoverBob", age, air, flight, ready);
    }

    @GameTest(template = "empty", batch = "round11547_curves", timeoutTicks = 20)
    public static void onlyAHoverFloats(GameTestHelper h) {
        h.assertTrue(bob(33, 0, 0, 1) == 0 && bob(33, 1, 1, 1) == 0, "it floats on the ground or at speed");
        h.assertTrue(Math.abs(bob(14, 1, 0, 0)) <= 0.0351F && Math.abs(bob(14, 1, 0, 0)) > 0.03F, "a float of " + bob(14, 1, 0, 0));
        h.assertTrue(Math.abs(bob(14, 1, 0, 1)) <= 0.0601F && Math.abs(bob(14, 1, 0, 1)) > 0.05F, "ready it floats " + bob(14, 1, 0, 1));
        h.succeed();
    }

    /** The head turns to the aim at once, the body follows by at most 18 degrees per tick; the aim error reads the head. */
    @GameTest(template = "empty", batch = "round11547_turn", timeoutTicks = 20)
    public static void headTurnsFirst(GameTestHelper h) {
        ServerPlayer owner = Round33GameTests.survivalPlayer(h);
        Entity w = Round1102GameTests.wingman(h, owner, new Vec3(1.5, 4, 1.5));
        LivingEntity living = (LivingEntity) w;
        w.setYRot(0);
        living.yHeadRot = 0;
        living.yBodyRot = 0;
        Vec3 aside = w.getEyePosition().add(-10, 0, 0);   // west: yaw 90
        Round33GameTests.call(w, "face", aside);
        h.assertTrue(Math.abs(living.yHeadRot - 90) < 0.5F, "head " + living.yHeadRot);
        h.assertTrue(Math.abs(w.getYRot() - 18) < 0.5F, "body " + w.getYRot());
        h.assertTrue((Double) Round33GameTests.call(w, "facingError", aside) < 1.0, "the aim error reads the body");
        for (int i = 0; i < 5; i++) Round33GameTests.call(w, "face", aside);
        h.assertTrue(Math.abs(w.getYRot() - 90) < 0.5F, "the body did not follow: " + w.getYRot());
        w.discard();
        Round33GameTests.remove(owner);
        h.succeed();
    }
}
