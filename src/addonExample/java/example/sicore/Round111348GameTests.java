package example.sicore;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.348 (nano audit, N4 jammer looks): the wearer's client is told the jam range the server uses (the config is
 * not synced).
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111348GameTests {
    private Round111348GameTests() {}

    private static int sent(Object s) {
        try {
            return s.getClass().getField("jamRangeSent").getInt(s);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @GameTest(template = "empty", batch = "round111348_jam", timeoutTicks = 20)
    public static void jamRangeGoesToTheWearer(GameTestHelper h) {
        ServerPlayer p = Round33GameTests.survivalPlayer(h);
        ItemStack helmet = Round33GameTests.charged("armor/item_armor_nano_helmet");
        h.assertTrue(Round1100GameTests.install(helmet, "EMP_EMITTER", 2), "no Mk.II EMP emitter on the helmet");
        p.setItemSlot(EquipmentSlot.HEAD, helmet);
        Class<?> nano = Round33GameTests.common("suit.nano.NanoSuit");
        Object s = Round33GameTests.call(nano, "state", p);
        Round33GameTests.call(nano, "tick", p);
        double range = Round33GameTests.figure("JAM_RANGE", 2);
        h.assertTrue(sent(s) == Math.round(range * 10), "the Mk.II jam range sent is not " + range + " blocks: " + sent(s) / 10F);
        Round33GameTests.remove(p);
        h.succeed();
    }
}
