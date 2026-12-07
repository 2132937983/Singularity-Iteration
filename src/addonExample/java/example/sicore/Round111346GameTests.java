package example.sicore;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.346 (nano audit, N4 micro-capacitor looks): the capacitor share the lattice, the tooltip bar and the detail view
 * mark in gold is read per piece: none without the unit, the Mk.I and Mk.II amounts with it.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111346GameTests {
    private Round111346GameTests() {}

    private static long bonus(ItemStack piece) {
        return (Long) Round33GameTests.call(Round33GameTests.common("suit.SuitModules"), "capacityBonus", piece);
    }

    @GameTest(template = "empty", batch = "round111346_cap", timeoutTicks = 20)
    public static void capacitorShareIsReadPerPiece(GameTestHelper h) {
        ItemStack bare = Round33GameTests.charged("armor/item_armor_nano_chestplate");
        ItemStack mk1 = Round33GameTests.charged("armor/item_armor_nano_chestplate");
        ItemStack mk2 = Round33GameTests.charged("armor/item_armor_nano_leggings");
        h.assertTrue(Round1100GameTests.install(mk1, "MICRO_CAPACITOR", 1), "no capacitor on the chest");
        h.assertTrue(Round1100GameTests.install(mk2, "MICRO_CAPACITOR", 2), "no Mk.II capacitor on the legs");
        h.assertTrue(bonus(bare) == 0, "a bare chest has a capacitor share: " + bonus(bare));
        h.assertTrue(bonus(mk1) == 250_000L, "Mk.I share " + bonus(mk1));
        h.assertTrue(bonus(mk2) == 400_000L, "Mk.II share " + bonus(mk2));
        h.succeed();
    }
}
