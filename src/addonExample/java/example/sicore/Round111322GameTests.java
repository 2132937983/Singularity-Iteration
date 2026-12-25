package example.sicore;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.322 (escort audit, batch A: the follow's faults): a Wingman that settles on foot keeps where its owner stood (it
 * took off again every 11 ticks); the formation flight brakes in time when a fast owner stops (it sailed about 18 blocks
 * past); a standing owner who looks round keeps the formation where it is until the view has been far off for a second.
 * The pace on foot, the owner's floor height, the ceiling ease and the quiet feet are movement, seen in game.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111322GameTests {
    private Round111322GameTests() {}


    private static Object get(Object target, String name) { return ArmoryServiceGameTests.field(target, name); }

    private static void set(Object target, String name, Object value) { ArmoryServiceGameTests.set(target, name, value); }

    @GameTest(template = "empty", batch = "round111322_foot", timeoutTicks = 20)
    public static void settlingOnFootKeepsTheOwnersPlace(GameTestHelper h) {
        ServerPlayer owner = Round33GameTests.survivalPlayer(h);
        Entity w = Round1102GameTests.wingman(h, owner, new Vec3(2.5, 2, 2.5));
        try {
            Round33GameTests.call(w, "touchDownOnFoot", owner, w.position(), false);
            h.assertTrue(get(w, "landOwner") != null && get(w, "landPost") != null, "the settle on foot forgot where the owner stood");
        } finally {
            w.discard();
            Round33GameTests.remove(owner);
        }
        h.succeed();
    }

    // 0.1.11.445: the braking of the formation flight is tested without a world (EscortTest)

    @GameTest(template = "empty", batch = "round111322_hold", timeoutTicks = 20)
    public static void aLookRoundKeepsTheFormation(GameTestHelper h) {
        ServerPlayer owner = Round33GameTests.survivalPlayer(h);
        Entity w = Round1102GameTests.wingman(h, owner, new Vec3(2.5, 2, 2.5));
        try {
            set(w, "ownerStill", 100);
            set(w, "formationYaw", 0F);
            owner.setYRot(50F);
            for (int i = 0; i < 30; i++) {
                set(w, "formationYawAt", -1 - i);
                Round33GameTests.call(w, "place", owner);
            }
            h.assertTrue((Float) get(w, "formationYaw") == 0F, "a look 50 degrees off turned the standing formation");
            owner.setYRot(120F);
            for (int i = 0; i < 40; i++) {
                set(w, "formationYawAt", -100 - i);
                Round33GameTests.call(w, "place", owner);
            }
            float yaw = (Float) get(w, "formationYaw");
            h.assertTrue(Math.abs(yaw - 120F) < 1F, "a look far off for a second did not re-anchor it: " + yaw);
        } finally {
            w.discard();
            Round33GameTests.remove(owner);
        }
        h.succeed();
    }
}
