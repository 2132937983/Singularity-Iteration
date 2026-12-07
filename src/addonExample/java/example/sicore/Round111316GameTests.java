package example.sicore;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.316 (Wingman pathing review): a straight line over lava is no straight way ({@code WingmanSpace.hazardFree}: lava
 * and fire have no collision shape, so the body sweep alone let a Wingman fly or walk into a pool), and the stall monitor keeps
 * counting while the goal of the same target moves on (the approach point of a mob running round a pillar reset it every
 * few ticks, so a Wingman circled for ever). The rest of the batch (stand-off point, owner clearance, catch-up flash,
 * partial paths, the shot line) is movement, seen in the capture scenes.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111316GameTests {
    private Round111316GameTests() {}

    @GameTest(template = "empty", batch = "round111316_lava", timeoutTicks = 20)
    public static void aLineOverLavaIsNoStraightWay(GameTestHelper h) {
        h.setBlock(new BlockPos(2, 1, 2), Blocks.LAVA);
        Mob probe = h.spawn(EntityType.ZOMBIE, new Vec3(0.5, 2, 2.5));
        probe.setNoAi(true);
        Class<?> space = Round33GameTests.common("armory.WingmanSpace");
        boolean over = (Boolean) Round33GameTests.call(space, "hazardFree", h.getLevel(), probe, h.absoluteVec(new Vec3(4.5, 2, 2.5)));
        boolean beside = (Boolean) Round33GameTests.call(space, "hazardFree", h.getLevel(), probe, h.absoluteVec(new Vec3(0.5, 2, 4.5)));
        probe.discard();
        h.assertTrue(!over, "the line over the lava counts as safe");
        h.assertTrue(beside, "a line beside the lava counts as unsafe");
        h.succeed();
    }

    private static Object monitor() {
        try {
            return Round33GameTests.common("armory.WingmanStuck").getDeclaredConstructor().newInstance();
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("WingmanStuck", e);
        }
    }

    @GameTest(template = "empty", batch = "round111316_stall", timeoutTicks = 20)
    public static void aMovingGoalOfOneTargetStillStalls(GameTestHelper h) {
        Object keyed = monitor(), plain = monitor();
        String keyedLast = "NONE", plainLast = "NONE";
        for (int i = 0; i < 40; i++) {
            Vec3 goal = new Vec3(20, 0, i % 2 == 0 ? 0 : 5);   // jumps 5 blocks every tick, as round a pillar
            String a = ((Enum<?>) Round33GameTests.call(keyed, "track", Vec3.ZERO, goal, 10.0, 7)).name();
            String b = ((Enum<?>) Round33GameTests.call(plain, "track", Vec3.ZERO, goal, 10.0)).name();
            if (!a.equals("NONE")) keyedLast = a;
            if (!b.equals("NONE")) plainLast = b;
        }
        h.assertTrue(keyedLast.equals("REPLAN"), "a stall on one target is not noticed: " + keyedLast);
        h.assertTrue(plainLast.equals("NONE"), "a goal without a key keeps its old reset: " + plainLast);
        h.succeed();
    }
}
