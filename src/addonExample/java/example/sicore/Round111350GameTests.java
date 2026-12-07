package example.sicore;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.350 (nano audit, N4 shock gel looks): the fall protection still costs 30 % (Mk.II 15 %) with the gel, now that
 * it also tells the wearer how much the gel saved.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111350GameTests {
    private Round111350GameTests() {}

    private static long fallCost(GameTestHelper h, int tier) {
        ServerPlayer p = Round33GameTests.survivalPlayer(h);
        ItemStack boots = Round33GameTests.charged("armor/item_armor_nano_boots");
        h.assertTrue(Round1100GameTests.install(boots, "SHOCK_GEL", tier), "no shock gel on the boots");
        p.setItemSlot(EquipmentSlot.FEET, boots);
        long before = energy(p.getItemBySlot(EquipmentSlot.FEET));
        float[] left = CommonHooks.onLivingFall(p, 8F, 1F);
        long after = energy(p.getItemBySlot(EquipmentSlot.FEET));
        h.assertTrue(left == null, "the nano boots did not take the 8-block fall");
        Round33GameTests.remove(p);
        return before - after;
    }

    private static long energy(ItemStack stack) {
        return (Long) Round33GameTests.call(Round33GameTests.common("suit.SuitModules"), "energy", stack);
    }

    @GameTest(template = "empty", batch = "round111350_gel", timeoutTicks = 20)
    public static void gelStillCutsTheFallCost(GameTestHelper h) {
        // 8 blocks: 4 over the free fall at 5000 EU each = 20000 EU without the gel
        long mk1 = fallCost(h, 1), mk2 = fallCost(h, 2);
        h.assertTrue(mk1 == 6000, "the Mk.I gel fall cost is not 6000 EU: " + mk1);
        h.assertTrue(mk2 == 3000, "the Mk.II gel fall cost is not 3000 EU: " + mk2);
        h.succeed();
    }
}
