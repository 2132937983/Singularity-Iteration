package example.sicore;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.351 (nano audit, N4 myofiber looks): the step-up the fibers now show is there (a block without jumping, not
 * while sneaking).
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111351GameTests {
    private Round111351GameTests() {}

    @GameTest(template = "empty", batch = "round111351_myofiber", timeoutTicks = 20)
    public static void myofiberStepsUpABlock(GameTestHelper h) {
        ServerPlayer p = Round33GameTests.survivalPlayer(h);
        ItemStack legs = Round33GameTests.charged("armor/item_armor_nano_leggings");
        h.assertTrue(Round1100GameTests.install(legs, "MYOFIBER", 1), "no myofiber on the leggings");
        p.setItemSlot(EquipmentSlot.LEGS, legs);
        Class<?> nano = Round33GameTests.common("suit.nano.NanoSuit");
        Round33GameTests.call(nano, "tick", p);
        double step = p.getAttributeValue(Attributes.STEP_HEIGHT);
        h.assertTrue(step >= 1.0, "the myofiber does not step up a block: " + step);
        p.setShiftKeyDown(true);
        Round33GameTests.call(nano, "tick", p);
        double sneak = p.getAttributeValue(Attributes.STEP_HEIGHT);
        h.assertTrue(sneak < 1.0, "the myofiber steps up a block while sneaking: " + sneak);
        Round33GameTests.remove(p);
        h.succeed();
    }
}
