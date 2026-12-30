package example.sicore;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.337 (quantum module look, time dilation): the clients count the last seconds (tick-tock, flicker) from the
 * remaining ticks the field reports every 20 ticks, so the field must count down one per tick and end exactly at 0,
 * with every change undone. The clock wave, the spinning hands, the afterimages, the rim ripple, the inward snap and
 * the white streaks are seen in game.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111337GameTests {
    private Round111337GameTests() {}

    private static int ticks(Object s) {
        try {
            return s.getClass().getField("dilationTicks").getInt(s);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @GameTest(template = "empty", batch = "round111337_count", timeoutTicks = 20)
    public static void theFieldCountsDownOnePerTick(GameTestHelper h) {
        ServerPlayer p = Round33GameTests.survivalPlayer(h);
        Class<?> dilation = Round33GameTests.common("suit.quantum.QuantumDilation");
        Object s = Round33GameTests.call(Round33GameTests.common("suit.quantum.QuantumCore"), "state", p);
        Round33GameTests.call(dilation, "start", p, s, 2);         // 0.1.11.447: the action starts at level 2 of the predictor
        int max = ticks(s);
        h.assertTrue(max == Math.round(Round33GameTests.figure("DILATION_TIME", 2) * 20), "the field lasts " + max + " ticks");
        h.assertTrue(max > 60, "a field shorter than the 3 s warning: " + max);
        for (int i = 1; i < max; i++) {
            Round33GameTests.call(dilation, "tick", p, s);
            h.assertTrue(ticks(s) == max - i, "tick " + i + ": " + ticks(s));
        }
        Round33GameTests.call(dilation, "tick", p, s);
        h.assertTrue(ticks(s) == 0, "not over at the end: " + ticks(s));
        var speed = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        h.assertTrue(speed.getModifiers().stream().noneMatch(m -> m.id().getPath().equals("quantum_dilation_haste")), "the haste stayed");
        Round33GameTests.remove(p);
        h.succeed();
    }
}
