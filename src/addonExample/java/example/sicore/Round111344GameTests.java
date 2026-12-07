package example.sicore;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.344 (nano audit, N4 thermoregulator looks): the steam (fire / lava cut) and frost-shell events are throttled each on
 * its own clock, so standing in fire does not flood the packets and a frost clear still shows right after a burn.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111344GameTests {
    private Round111344GameTests() {}

    private static long field(Object s, String name) {
        try {
            return s.getClass().getField(name).getLong(s);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @GameTest(template = "empty", batch = "round111344_thermo", timeoutTicks = 20)
    public static void thermoEventsAreThrottledApart(GameTestHelper h) {
        ServerPlayer p = Round33GameTests.survivalPlayer(h);
        Class<?> nano = Round33GameTests.common("suit.nano.NanoSuit");
        Object s = Round33GameTests.call(nano, "state", p);
        long now = p.level().getGameTime();
        Round33GameTests.call(nano, "thermo", p, 0, 1);                 // fire
        h.assertTrue(field(s, "thermoFxAt") == now, "the fire event was not sent");
        Round186GameTests.set(s, "thermoFxAt", now - 5);
        Round33GameTests.call(nano, "thermo", p, 1, 1);                 // lava 5 ticks later: still throttled
        h.assertTrue(field(s, "thermoFxAt") == now - 5, "the steam event is not throttled");
        Round33GameTests.call(nano, "thermo", p, 2, 2);                 // frost on its own clock
        h.assertTrue(field(s, "frostFxAt") == now, "the frost event waited on the steam clock");
        int heatGap = (Integer) Round33GameTests.call(nano, "thermoGap", 0);
        int frostGap = (Integer) Round33GameTests.call(nano, "thermoGap", 2);
        h.assertTrue(heatGap == 20 && frostGap == 30, "gaps " + heatGap + " / " + frostGap);
        Round33GameTests.remove(p);
        h.succeed();
    }
}
