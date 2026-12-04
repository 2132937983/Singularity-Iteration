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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.354 (bow modes): the mode is kept on the bow and set by the wheel's pick; rapid fire spins up (4, 8, 11, then every
 * other tick) and takes one arrow every ten; the frame's three steps load 3, 6 and 9 arrows that leave one a tick; the sniper
 * shoots nothing before its full draw and then a fast arrow that pierces 5; the blast hurts mobs near but not the shooter and
 * breaks no blocks; the chain jumps only to enemies. The looks, the sounds, the HUD and the wheel page are seen in game.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111354GameTests {
    private Round111354GameTests() {}

    private static final String TOOLS = "com.miophas.singularity_iteration." + "common.item.tools.";

    private static Class<?> cls(String name) {
        try {
            return Class.forName(TOOLS + name);
        } catch (ClassNotFoundException e) {
            throw new AssertionError(e);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Object mode(String name) {
        return Enum.valueOf((Class) cls("NanoBowMode"), name);
    }

    private static String modeOf(ItemStack bow) {
        return ((Enum<?>) ArmoryServiceGameTests.call(cls("NanoBowMode"), "of", bow)).name();
    }

    private static ItemStack bowStack(long energy, String mode) {
        ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "item_tool_nano_bow")));
        ((IBatteryItem) stack.getItem()).setEnergy(stack, energy);
        ArmoryServiceGameTests.call(cls("NanoBowMode"), "set", stack, mode(mode));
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

    private static void loose(GameTestHelper h, ServerPlayer p, ItemStack bow, int ticks) {
        p.startUsingItem(InteractionHand.MAIN_HAND);
        bow.getItem().releaseUsing(bow, h.getLevel(), p, bow.getUseDuration(p) - ticks);
        p.stopUsingItem();
    }

    private static List<AbstractArrow> arrows(GameTestHelper h, ServerPlayer p) {
        return h.getLevel().getEntitiesOfClass(AbstractArrow.class, p.getBoundingBox().inflate(40));
    }

    @GameTest(template = "empty", batch = "round111354_pure", timeoutTicks = 20)
    public static void theRhythmsAndTheFrame(GameTestHelper h) {
        Class<?> m = cls("NanoBowMode");
        int fired = 0;
        for (int t = 0; t <= 60; t++) {
            if ((Boolean) ArmoryServiceGameTests.call(m, "rapidFiresAt", t)) fired++;
            int counted = (Integer) ArmoryServiceGameTests.call(m, "rapidShots", t);
            h.assertTrue(counted == fired, "rapid shots by tick " + t + ": " + counted + ", fired " + fired);
        }
        h.assertTrue(fired == 27, "rapid arrows in 3 s: " + fired);
        h.assertTrue((Integer) ArmoryServiceGameTests.call(m, "rapidRate", 20) == 10, "rapid rate after a second");
        int[] at = {4, 5, 9, 10, 14, 15, 40};
        int[] want = {0, 3, 3, 6, 6, 9, 9};
        for (int i = 0; i < at.length; i++) {
            int n = (Integer) ArmoryServiceGameTests.call(m, "frameArrows", at[i]);
            h.assertTrue(n == want[i], "frame arrows at " + at[i] + " ticks: " + n);
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111354_pick", timeoutTicks = 20)
    public static void thePickIsKeptOnTheBow(GameTestHelper h) {
        ServerPlayer p = shooter(h);
        ItemStack bow = bowStack(100_000, "NORMAL");
        h.assertTrue(!(Boolean) ArmoryServiceGameTests.call(cls("NanoBowPackets"), "pick", p, mode("SNIPER")), "picked with no bow in hand");
        p.setItemInHand(InteractionHand.OFF_HAND, bow);
        h.assertTrue((Boolean) ArmoryServiceGameTests.call(cls("NanoBowPackets"), "pick", p, mode("SNIPER")), "no pick with the bow in hand");
        h.assertTrue(modeOf(bow).equals("SNIPER") && modeOf(bow.copy()).equals("SNIPER"), "the mode is " + modeOf(bow));
        p.discard();
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111354_sniper", timeoutTicks = 20)
    public static void theSniperNeedsTheFullDraw(GameTestHelper h) {
        ServerPlayer p = shooter(h);
        ItemStack bow = bowStack(100_000, "SNIPER");
        p.setItemInHand(InteractionHand.MAIN_HAND, bow);
        p.getInventory().add(new ItemStack(Items.ARROW, 4));
        loose(h, p, bow, 10);
        h.assertTrue(arrows(h, p).isEmpty() && energy(bow) == 100_000, "shot before the full draw");
        loose(h, p, bow, 30);
        List<AbstractArrow> shots = arrows(h, p);
        h.assertTrue(shots.size() == 1, "one arrow, found " + shots.size());
        AbstractArrow a = shots.get(0);
        h.assertTrue(a.getPierceLevel() >= 5 && Math.abs(a.getBaseDamage() - 2.5 / 1.6) < 1.0E-6 && a.getDeltaMovement().length() > 20,
            "sniper arrow: pierce " + a.getPierceLevel() + ", damage " + a.getBaseDamage() + ", speed " + a.getDeltaMovement().length());
        h.assertTrue(100_000 - energy(bow) == 3_000 && p.getInventory().countItem(Items.ARROW) == 3, "paid " + (100_000 - energy(bow)));
        shots.forEach(AbstractArrow::discard);
        p.discard();
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111354_rapid", timeoutTicks = 20)
    public static void rapidFireSpinsUp(GameTestHelper h) {
        ServerPlayer p = shooter(h);
        ItemStack bow = bowStack(100_000, "RAPID");
        p.setItemInHand(InteractionHand.MAIN_HAND, bow);
        p.getInventory().add(new ItemStack(Items.ARROW, 4));
        p.startUsingItem(InteractionHand.MAIN_HAND);
        int dur = bow.getUseDuration(p);
        for (int t = 1; t <= 13; t++) bow.getItem().onUseTick(h.getLevel(), p, bow, dur - t);
        p.stopUsingItem();
        List<AbstractArrow> shots = arrows(h, p);
        h.assertTrue(shots.size() == 4, "rapid arrows by tick 13: " + shots.size());
        for (AbstractArrow a : shots)
            h.assertTrue(!a.isCritArrow() && Math.abs(a.getBaseDamage() - 0.3) < 1.0E-6 && a.pickup == AbstractArrow.Pickup.DISALLOWED,
                "rapid arrow: crit " + a.isCritArrow() + ", damage " + a.getBaseDamage());
        h.assertTrue(100_000 - energy(bow) == 1_000 && p.getInventory().countItem(Items.ARROW) == 3,
            "paid " + (100_000 - energy(bow)) + ", arrows left " + p.getInventory().countItem(Items.ARROW));
        shots.forEach(AbstractArrow::discard);
        p.discard();
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111354_frame", timeoutTicks = 40)
    public static void theFrameVolley(GameTestHelper h) {
        ServerPlayer p = shooter(h);
        ItemStack bow = bowStack(100_000, "FRAME");
        p.setItemInHand(InteractionHand.MAIN_HAND, bow);
        p.getInventory().add(new ItemStack(Items.ARROW, 4));
        // the hard-light arrows break on the test area's barriers within a tick or two: count them as they appear
        int[] seen = {0};
        java.util.function.Consumer<net.neoforged.neoforge.event.entity.EntityJoinLevelEvent> count = e -> {
            if (e.getEntity() instanceof AbstractArrow a && a.getOwner() == p) seen[0]++;
        };
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(count);
        loose(h, p, bow, 15);
        h.assertTrue(100_000 - energy(bow) == 2_250 && p.getInventory().countItem(Items.ARROW) == 3, "paid " + (100_000 - energy(bow)));
        h.runAfterDelay(12, () -> {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(count);
            h.assertTrue(seen[0] == 9, "frame arrows: " + seen[0]);
            arrows(h, p).forEach(AbstractArrow::discard);
            p.discard();
            h.succeed();
        });
    }

    @GameTest(template = "empty", batch = "round111354_blast", timeoutTicks = 20)
    public static void theBlastSparesTheShooterAndTheBlocks(GameTestHelper h) {
        ServerPlayer p = shooter(h);
        BlockPos floor = new BlockPos(3, 1, 2);
        h.setBlock(floor, Blocks.STONE);
        Zombie z = h.spawn(EntityType.ZOMBIE, new BlockPos(2, 2, 2));
        Cow pet = h.spawn(EntityType.COW, new BlockPos(3, 2, 3));
        float zombie = z.getHealth(), self = p.getHealth();
        Vec3 at = h.absoluteVec(new Vec3(3.0, 2.5, 2.5));
        int hurt = (Integer) ArmoryServiceGameTests.call(cls("NanoBowEffects"), "explode", h.getLevel(), p, at);
        h.assertTrue(hurt >= 1 && z.getHealth() < zombie, "the zombie was not hurt (" + hurt + ")");
        h.assertTrue(p.getHealth() == self, "the shooter was hurt");
        h.assertTrue(h.getBlockState(floor).is(Blocks.STONE), "a block was broken");
        z.discard();
        pet.discard();
        p.discard();
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111354_chain", timeoutTicks = 20)
    public static void theChainJumpsToEnemies(GameTestHelper h) {
        ServerPlayer p = shooter(h);
        Zombie a = h.spawn(EntityType.ZOMBIE, new BlockPos(1, 2, 1));
        Zombie b = h.spawn(EntityType.ZOMBIE, new BlockPos(1, 2, 3));
        Cow cow = h.spawn(EntityType.COW, new BlockPos(2, 2, 1));
        Zombie c = h.spawn(EntityType.ZOMBIE, new BlockPos(1, 2, 5));
        @SuppressWarnings("unchecked")
        List<LivingEntity> order = (List<LivingEntity>) ArmoryServiceGameTests.call(cls("NanoBowEffects"), "chainOrder", h.getLevel(), (Player) p, a);
        h.assertTrue(order.size() == 3 && order.get(0) == a && order.get(1) == b && order.get(2) == c,
            "chain order " + order.stream().map(e -> e.getType().toShortString()).toList());
        for (var e : new LivingEntity[]{a, b, c, cow}) e.discard();
        p.discard();
        h.succeed();
    }
}
