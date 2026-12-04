package example.sicore;

import com.miophas.singularity_iteration.core.api.item.IBatteryItem;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.328 (bow audit, batch C): with no arrow the nano bow makes an energy arrow for 1,000 EU more, and refuses to draw
 * when that cannot be paid; held a second past the full draw the arrow is overcharged (1.6 times the damage, pierces two
 * mobs, 1,000 EU more); a critical only at the full draw; a real arrow is still taken from the inventory. The look, the
 * sounds, the zoom and the draw are seen in game.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111328GameTests {
    private Round111328GameTests() {}

    private static final String TOOLS = "com.miophas.singularity_iteration." + "common.item.tools.";

    private static Class<?> bow() {
        try {
            return Class.forName(TOOLS + "mio_icif_nano_bow");
        } catch (ClassNotFoundException e) {
            throw new AssertionError(e);
        }
    }

    private static ItemStack bowStack(long energy) {
        ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "item_tool_nano_bow")));
        ((IBatteryItem) stack.getItem()).setEnergy(stack, energy);
        return stack;
    }

    private static long energy(ItemStack stack) {
        return ((IBatteryItem) stack.getItem()).getEnergy(stack);
    }

    private static ServerPlayer shooter(GameTestHelper h) {
        ServerPlayer p = ArmoryServiceGameTests.player(h);
        p.setGameMode(GameType.SURVIVAL);
        p.getInventory().clearContent();
        Vec3 at = h.absoluteVec(new Vec3(4.5, 2, 2.5));
        p.moveTo(at.x, at.y, at.z, 90, 0);
        return p;
    }

    /** Draws for {@code ticks} and lets go. */
    private static void loose(GameTestHelper h, ServerPlayer p, ItemStack bow, int ticks) {
        p.startUsingItem(InteractionHand.MAIN_HAND);
        bow.getItem().releaseUsing(bow, h.getLevel(), p, bow.getUseDuration(p) - ticks);
        p.stopUsingItem();
    }

    @GameTest(template = "empty", batch = "round111328_pure", timeoutTicks = 20)
    public static void theCostsAndTheOvercharge(GameTestHelper h) {
        Class<?> b = bow();
        long plain = (Long) ArmoryServiceGameTests.call(b, "shotCost", false, false), energyArrow = (Long) ArmoryServiceGameTests.call(b, "shotCost", true, false),
            both = (Long) ArmoryServiceGameTests.call(b, "shotCost", true, true);
        h.assertTrue(plain == 500 && energyArrow == 1500 && both == 2500, "costs " + plain + " / " + energyArrow + " / " + both);
        h.assertTrue(!(Boolean) ArmoryServiceGameTests.call(b, "overcharged", 24) && (Boolean) ArmoryServiceGameTests.call(b, "overcharged", 25),
            "overcharged from 25 ticks of draw");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111328_energy", timeoutTicks = 20)
    public static void noArrowMakesAnEnergyArrow(GameTestHelper h) {
        ServerPlayer p = shooter(h);
        ItemStack bow = bowStack(1_000);
        p.setItemInHand(InteractionHand.MAIN_HAND, bow);
        h.assertTrue(bow.getItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND).getResult() == InteractionResult.FAIL,
            "drew without an arrow and without the EU for an energy arrow");
        ((IBatteryItem) bow.getItem()).setEnergy(bow, 100_000);
        h.assertTrue(bow.getItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND).getResult() == InteractionResult.CONSUME, "no draw for an energy arrow");
        AABB around = p.getBoundingBox().inflate(8);
        loose(h, p, bow, 30);
        List<AbstractArrow> shots = h.getLevel().getEntitiesOfClass(AbstractArrow.class, around);
        h.assertTrue(shots.size() == 1, "one arrow, found " + shots.size());
        AbstractArrow a = shots.get(0);
        h.assertTrue(a.getClass().getSimpleName().equals("NanoEnergyArrow") && a.pickup == AbstractArrow.Pickup.DISALLOWED, "not an energy arrow: " + a);
        h.assertTrue(a.getPierceLevel() >= 2 && Math.abs(a.getBaseDamage() - 1.6) < 1.0E-6 && a.isCritArrow(), "not overcharged: pierce "
            + a.getPierceLevel() + ", damage " + a.getBaseDamage() + ", crit " + a.isCritArrow());
        h.assertTrue(100_000 - energy(bow) == 2_500, "paid " + (100_000 - energy(bow)));
        a.discard();
        p.discard();
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111328_real", timeoutTicks = 20)
    public static void aRealArrowAndAHalfDraw(GameTestHelper h) {
        ServerPlayer p = shooter(h);
        ItemStack bow = bowStack(100_000);
        p.setItemInHand(InteractionHand.MAIN_HAND, bow);
        p.getInventory().add(new ItemStack(Items.ARROW, 4));
        AABB around = p.getBoundingBox().inflate(8);
        loose(h, p, bow, 3);
        List<AbstractArrow> shots = h.getLevel().getEntitiesOfClass(AbstractArrow.class, around);
        h.assertTrue(shots.size() == 1, "one arrow, found " + shots.size());
        AbstractArrow a = shots.get(0);
        h.assertTrue(!a.getClass().getSimpleName().equals("NanoEnergyArrow") && !a.isCritArrow() && a.getPierceLevel() == 0
            && Math.abs(a.getBaseDamage() - 1.0) < 1.0E-6, "a half draw: crit " + a.isCritArrow() + ", pierce " + a.getPierceLevel());
        h.assertTrue(100_000 - energy(bow) == 500 && p.getInventory().countItem(Items.ARROW) == 3,
            "paid " + (100_000 - energy(bow)) + ", arrows left " + p.getInventory().countItem(Items.ARROW));
        a.discard();
        p.discard();
        h.succeed();
    }
}
