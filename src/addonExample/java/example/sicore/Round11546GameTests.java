package example.sicore;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.46: every kind of weapon is held in its own way, and a melee Wingman stays at its target for a moment after a hit before
 * it boosts away; the textures of its endoskeleton are shipped. (Its motions: {@code WingmanMovesGameTests} and
 * {@code WingmanBearingGameTests}.)
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round11546GameTests {
    private Round11546GameTests() {}

    private static String hold(ItemStack stack) { return String.valueOf(Round33GameTests.call(Round33GameTests.common("armory.WingmanHold"), "of", stack)); }

    /** Every weapon gets its own pose kind. */
    @GameTest(template = "empty", batch = "round11546_kinds", timeoutTicks = 20)
    public static void weaponsHaveTheirHoldKinds(GameTestHelper h) {
        h.assertTrue("BOW".equals(hold(new ItemStack(Items.BOW))), "bow " + hold(new ItemStack(Items.BOW)));
        h.assertTrue("CROSSBOW".equals(hold(new ItemStack(Items.CROSSBOW))), "crossbow");
        h.assertTrue("SPEAR".equals(hold(new ItemStack(Items.TRIDENT))), "trident");
        h.assertTrue("RANGED".equals(hold(Round33GameTests.item("item_tool_laser_miner"))), "laser");
        h.assertTrue("HELD".equals(hold(new ItemStack(Items.IRON_SWORD))), "sword");
        h.succeed();
    }

    /**
     * After a hit the Wingman pauses ({@code hitPause}), then boosts away. 0.1.11.229 (AN1 part 2): only after the combo's
     * finisher, which winds up first and lands on its fifth tick (the first two cuts chain on without a pause); the dive slam
     * is kept off here.
     */
    @GameTest(template = "empty", batch = "round11546_pause", timeoutTicks = 20)
    public static void meleeHitPausesBeforeTheBoost(GameTestHelper h) {
        ServerPlayer owner = Round33GameTests.survivalPlayer(h);
        Mob w = (Mob) Round1102GameTests.wingman(h, owner, new Vec3(1.5, 2, 1.5));
        w.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        Zombie zombie = EntityType.ZOMBIE.create(h.getLevel());
        zombie.moveTo(w.getX() + 1.0, w.getY(), w.getZ());
        zombie.setNoAi(true);
        h.getLevel().addFreshEntity(zombie);
        setIntField(w, "slamCooldown", 1000);
        setIntField(w, "comboStep", 2);              // the next strike is the finisher
        setIntField(w, "lastStrikeAt", w.tickCount); // within the combo
        int boosts = (Integer) Round33GameTests.call(w, "boostCount");
        Round33GameTests.call(w, "engageMelee", zombie, owner);   // the wind-up starts
        h.assertTrue(intField(w, "hitPause") == 0 && ((Enum<?>) Round33GameTests.call(w, "action")).name().equals("MELEE_3"),
            "the finisher does not wind up: pause " + intField(w, "hitPause") + ", action " + Round33GameTests.call(w, "action"));
        for (int i = 0; i < 7; i++) Round33GameTests.call(w, "engageMelee", zombie, owner);   // it lands on the seventh tick (0.1.11.428)
        h.assertTrue(intField(w, "hitPause") == 2 && (Integer) Round33GameTests.call(w, "boostCount") == boosts,
            "after the hit: pause " + intField(w, "hitPause") + ", boosts " + Round33GameTests.call(w, "boostCount"));
        // 0.1.11.302: the hit-stop of the finisher (4 ticks) comes first, then the pause
        h.assertTrue(intField(w, "freeze") == 4, "hit-stop " + intField(w, "freeze"));
        for (int i = 0; i < 4; i++) Round33GameTests.call(w, "engageMelee", zombie, owner);
        h.assertTrue(intField(w, "freeze") == 0 && intField(w, "hitPause") == 2, "after the hit-stop: pause " + intField(w, "hitPause"));
        for (int i = 0; i < 2; i++) Round33GameTests.call(w, "engageMelee", zombie, owner);
        h.assertTrue(intField(w, "hitPause") == 0 && (Integer) Round33GameTests.call(w, "boostCount") == boosts + 1,
            "after the pause: " + intField(w, "hitPause") + ", boosts " + Round33GameTests.call(w, "boostCount"));
        zombie.discard();
        w.discard();
        Round33GameTests.remove(owner);
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round11546_textures", timeoutTicks = 20)
    public static void theEndoskeletonTexturesAreShipped(GameTestHelper h) {
        var modFile = net.neoforged.fml.ModList.get().getModFileById("mio_icif").getFile();
        h.assertTrue(java.nio.file.Files.exists(modFile.findResource("assets/mio_icif/textures/entity/wingman_endoskeleton.png")),
            "missing wingman_endoskeleton.png");
        h.assertTrue(java.nio.file.Files.exists(modFile.findResource("assets/mio_icif/textures/entity/wingman_endoskeleton_glow.png")),
            "missing wingman_endoskeleton_glow.png");
        h.succeed();
    }

    private static void setIntField(Object o, String name, int v) { ArmoryServiceGameTests.set(o, name, v); }

    private static int intField(Object target, String name) { return (Integer) ArmoryServiceGameTests.field(target, name); }
}
