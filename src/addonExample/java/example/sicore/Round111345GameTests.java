package example.sicore;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.345 (nano audit, N4 heat-sink fins looks): the fin state sent to the players near is in tenths of the cap with 11
 * for an overheat, and the per-piece fin share (used by the fin model and the hatched HUD segment) adds up to the cap.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111345GameTests {
    private Round111345GameTests() {}

    private static Class<?> nano() { return Round33GameTests.common("suit.nano.NanoSuit"); }

    private static int step(float heat, float cap, boolean over) {
        return (Integer) Round33GameTests.call(nano(), "finStep", heat, cap, over);
    }

    @GameTest(template = "empty", batch = "round111345_fins", timeoutTicks = 20)
    public static void finStepsAreTenthsOfTheCap(GameTestHelper h) {
        h.assertTrue(step(0F, 150F, false) == 0, "cool fins are not step 0");
        h.assertTrue(step(60F, 150F, false) == 4, "60 of 150 is not step 4: " + step(60F, 150F, false));
        h.assertTrue(step(150F, 150F, false) == 10, "a full bar is not step 10");
        h.assertTrue(step(80F, 150F, true) == 11, "an overheat is not step 11");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111345_fins", timeoutTicks = 20)
    public static void finSharesAddUpToTheCap(GameTestHelper h) {
        ServerPlayer p = Round33GameTests.survivalPlayer(h);
        ItemStack chest = Round33GameTests.charged("armor/item_armor_nano_chestplate");
        ItemStack legs = Round33GameTests.charged("armor/item_armor_nano_leggings");
        h.assertTrue(Round1100GameTests.install(chest, "HEAT_SINK_FINS", 1), "no fins on the chest");
        h.assertTrue(Round1100GameTests.install(legs, "HEAT_SINK_FINS", 2), "no Mk.II fins on the legs");
        p.setItemSlot(EquipmentSlot.CHEST, chest);
        p.setItemSlot(EquipmentSlot.LEGS, legs);
        int ct = (Integer) Round33GameTests.call(nano(), "finTier", chest);
        int lt = (Integer) Round33GameTests.call(nano(), "finTier", legs);
        float share = (Float) Round33GameTests.call(nano(), "finCap", ct) + (Float) Round33GameTests.call(nano(), "finCap", lt);
        float cap = (Float) Round33GameTests.call(nano(), "heatCap", p);
        h.assertTrue(ct == 1 && lt == 2, "fin tiers " + ct + " / " + lt);
        h.assertTrue(Math.abs(cap - (100F + share)) < 0.01F && Math.abs(cap - 225F) < 0.01F, "cap " + cap + ", shares " + share);
        Round33GameTests.remove(p);
        h.succeed();
    }
}
