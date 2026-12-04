package example.sicore;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.331 (quantum module look, the five passives): a poison the toxin filter stops is a filter event (sent to the
 * players near, none here), each blocked effect has its code, and the events of one wearer come at most every 10 ticks
 * (radiation 20). The puffs, the spine data, the air film, the coils and the sparks are seen in game.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111331GameTests {
    private Round111331GameTests() {}

    private static Class<?> suit() {
        return Round33GameTests.common("suit.nano.NanoSuit");
    }

    private static long filterFxAt(ServerPlayer p) {
        Object s = Round33GameTests.call(suit(), "state", p);
        try {
            return s.getClass().getField("filterFxAt").getLong(s);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static void filterFxAt(ServerPlayer p, long at) {
        Object s = Round33GameTests.call(suit(), "state", p);
        try {
            s.getClass().getField("filterFxAt").setLong(s, at);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @GameTest(template = "empty", batch = "round111331_pure", timeoutTicks = 20)
    public static void theFilterCodesAndGaps(GameTestHelper h) {
        Class<?> s = suit();
        int poison = (Integer) Round33GameTests.call(s, "filterCode", MobEffects.POISON), wither = (Integer) Round33GameTests.call(s, "filterCode", MobEffects.WITHER),
            hunger = (Integer) Round33GameTests.call(s, "filterCode", MobEffects.HUNGER), nausea = (Integer) Round33GameTests.call(s, "filterCode", MobEffects.CONFUSION);
        h.assertTrue(poison == 0 && wither == 1 && hunger == 2 && nausea == 3, "codes " + poison + wither + hunger + nausea);
        h.assertTrue((Integer) Round33GameTests.call(s, "filterGap", 0) == 10 && (Integer) Round33GameTests.call(s, "filterGap", 4) == 20, "gaps");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111331_filter", timeoutTicks = 20)
    public static void aStoppedPoisonIsAnEventAtMostEvery10Ticks(GameTestHelper h) {
        ServerPlayer p = Round33GameTests.survivalPlayer(h);
        p.getInventory().clearContent();
        p.setItemSlot(EquipmentSlot.HEAD, Round1101GameTests.piece("helmet", "TOXIN_FILTER"));
        p.setItemSlot(EquipmentSlot.CHEST, Round1101GameTests.piece("chestplate"));
        p.setItemSlot(EquipmentSlot.LEGS, Round1101GameTests.piece("leggings"));
        p.setItemSlot(EquipmentSlot.FEET, Round1101GameTests.piece("boots"));
        long now = p.level().getGameTime();
        filterFxAt(p, now - 100);
        p.addEffect(new MobEffectInstance(MobEffects.POISON, 200));
        h.assertTrue(!p.hasEffect(MobEffects.POISON), "the poison took hold");
        h.assertTrue(filterFxAt(p) == now, "no filter event: " + filterFxAt(p) + " / " + now);
        filterFxAt(p, now - 5);
        Round33GameTests.call(suit(), "filtered", p, 1);
        h.assertTrue(filterFxAt(p) == now - 5, "a second event within 10 ticks");
        filterFxAt(p, now - 10);
        Round33GameTests.call(suit(), "filtered", p, 1);
        h.assertTrue(filterFxAt(p) == now, "no event after 10 ticks");
        Round33GameTests.remove(p);
        h.succeed();
    }
}
