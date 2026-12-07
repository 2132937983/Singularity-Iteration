package example.sicore;

import java.lang.reflect.Field;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.319 (Wingman review 4, batch 1: travel): a following Wingman that stopped ticking (left in a chunk outside the
 * simulation distance after a teleport) is pulled back from the owner's side, one that ticks near its owner is left alone;
 * a Wingman that only follows does not drown (in a fight it does, unless it wears the hydrophobic coat). The formation turn,
 * the owner clearance, the click pass-through, the faster switch to flight and the spectator wait are movement and input,
 * checked in game.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111319GameTests {
    private Round111319GameTests() {}

    private static void setLong(Object target, String name, long value) {
        try {
            Field f = target.getClass().getDeclaredField(name);
            f.setAccessible(true);
            f.setLong(target, value);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(name, e);
        }
    }

    @GameTest(template = "empty", batch = "round111319_left", timeoutTicks = 20)
    public static void aFrozenWingmanIsPulledBack(GameTestHelper h) {
        ServerPlayer owner = Round33GameTests.survivalPlayer(h);
        Entity w = Round1102GameTests.wingman(h, owner, new Vec3(2.5, 2, 2.5));
        try {
            long now = h.getLevel().getGameTime();
            setLong(w, "lastTickedAt", now);
            h.assertTrue(!(Boolean) Round33GameTests.call(w, "pullUp", owner), "a ticking Wingman beside its owner jumped");
            setLong(w, "lastTickedAt", now - 100);
            h.assertTrue((Boolean) Round33GameTests.call(w, "pullUp", owner), "a Wingman that stopped ticking was not pulled back");
        } finally {
            w.discard();
            Round33GameTests.remove(owner);
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111319_drown", timeoutTicks = 20)
    public static void aFollowingWingmanDoesNotDrown(GameTestHelper h) {
        ServerPlayer owner = Round33GameTests.survivalPlayer(h);
        Entity w = Round1102GameTests.wingman(h, owner, new Vec3(2.5, 2, 2.5));
        try {
            boolean drowns = (Boolean) Round33GameTests.call(w, "canDrownInFluidType", NeoForgeMod.WATER_TYPE.value());
            h.assertTrue(!drowns, "a Wingman that only follows drowns");
        } finally {
            w.discard();
            Round33GameTests.remove(owner);
        }
        h.succeed();
    }
}
