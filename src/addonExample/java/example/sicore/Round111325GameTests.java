package example.sicore;

import com.miophas.singularity_iteration.core.api.item.IBatteryItem;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.325 (gun and Nano Bow audit, the fixes without a decision): a nano arrow stuck in a block stays to be picked up while
 * one still in flight is removed; the bow's middle draw stage is reached; a dry click sounds at most every half second; a
 * bolt flies along the view whatever the shooter's motion, and a gun without energy fires nothing. The effects and the
 * sounds are seen and heard in game.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111325GameTests {
    private Round111325GameTests() {}

    private static final String TOOLS = "com.miophas.singularity_iteration." + "common.item.tools.";

    private static Class<?> type(String name) {
        try {
            return Class.forName(TOOLS + name);
        } catch (ClassNotFoundException e) {
            throw new AssertionError(e);
        }
    }

    private static Object field(String type, String name) {
        try {
            var f = type(type).getDeclaredField(name);
            f.setAccessible(true);
            return f.get(null);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static Arrow nanoArrow(GameTestHelper h, Vec3 at, Vec3 velocity) {
        Arrow arrow = new Arrow(h.getLevel(), at.x, at.y, at.z, new ItemStack(Items.ARROW), null);
        arrow.setNoGravity(true);
        arrow.setDeltaMovement(velocity);
        arrow.getPersistentData().putBoolean((String) field("mio_icif_nano_bow", "ARROW_TAG"), true);
        h.getLevel().addFreshEntity(arrow);
        arrow.tickCount = (Integer) field("mio_icif_nano_bow", "ARROW_FLIGHT_TICKS") - 5;
        return arrow;
    }

    @GameTest(template = "empty", batch = "round111325_arrows", timeoutTicks = 60)
    public static void aStuckNanoArrowStays(GameTestHelper h) {
        BlockPos wall = new BlockPos(1, 2, 4);
        h.setBlock(wall, Blocks.STONE);
        Arrow stuck = nanoArrow(h, h.absoluteVec(new Vec3(1.5, 2.5, 1.5)), new Vec3(0, 0, 1.5));
        // slow, so that it is still in the air when its time runs out (the test area has a ceiling)
        Arrow flying = nanoArrow(h, h.absoluteVec(new Vec3(2.5, 2.5, 1.5)), new Vec3(0, 0.02, 0));
        h.runAtTickTime(30, () -> {
            h.assertTrue(!flying.isAlive(), "a nano arrow still in flight is kept past its time: t=" + flying.tickCount + " at " + flying.position()
                + " old " + new Vec3(flying.xo, flying.yo, flying.zo) + " v " + flying.getDeltaMovement() + " tag " + flying.getPersistentData());
            h.assertTrue(stuck.isAlive(), "a nano arrow stuck in a block was removed");
            stuck.discard();
            h.succeed();
        });
    }

    @GameTest(template = "empty", batch = "round111325_pure", timeoutTicks = 20)
    public static void theDrawStagesAndTheDryClick(GameTestHelper h) {
        Class<?> bow = type("mio_icif_nano_bow");
        float two = (Float) ArmoryServiceGameTests.call(bow, "drawProgress", 2), three = (Float) ArmoryServiceGameTests.call(bow, "drawProgress", 3),
            four = (Float) ArmoryServiceGameTests.call(bow, "drawProgress", 4);
        // the model shows pull1 from 0.3 and pull2 from 0.9 (item_tool_nano_bow.json)
        h.assertTrue(two >= 0.3F && two < 0.9F && three >= 0.3F && three < 0.9F && four >= 0.9F, "the draw " + two + ", " + three + ", " + four);
        Class<?> dry = type("DryFire");
        h.assertTrue(!(Boolean) ArmoryServiceGameTests.call(dry, "clicks", 0L, 5L) && (Boolean) ArmoryServiceGameTests.call(dry, "clicks", 0L, 10L)
            && (Boolean) ArmoryServiceGameTests.call(dry, "clicks", 100L, 3L), "the dry click's gap");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111325_shot", timeoutTicks = 20)
    public static void aBoltFliesAlongTheView(GameTestHelper h) {
        ServerPlayer p = ArmoryServiceGameTests.player(h);
        ItemStack rifle = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "item_tool_electric_rifle")));
        p.setItemInHand(InteractionHand.MAIN_HAND, rifle);
        p.setYRot(0);
        p.setXRot(0);
        AABB around = p.getBoundingBox().inflate(4);
        InteractionResult empty = rifle.getItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND).getResult();
        h.assertTrue(empty == InteractionResult.FAIL && h.getLevel().getEntitiesOfClass(Projectile.class, around).isEmpty(), "a gun without energy fired");
        ((IBatteryItem) rifle.getItem()).setEnergy(rifle, ((IBatteryItem) rifle.getItem()).getMaxEnergy(rifle));
        p.setDeltaMovement(1.0, 0, 0);   // strafing fast to the side
        rifle.getItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        List<Projectile> shots = h.getLevel().getEntitiesOfClass(Projectile.class, around);
        h.assertTrue(shots.size() == 1, "one bolt, found " + shots.size());
        Vec3 v = shots.get(0).getDeltaMovement();
        h.assertTrue(v.z > 0 && Math.abs(v.x) < 0.01 * v.length(), "the bolt drifts with the shooter: " + v);
        shots.forEach(Projectile::discard);
        p.discard();
        h.succeed();
    }
}
