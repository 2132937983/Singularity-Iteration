package example.sicore;

import com.miophas.singularity_iteration.core.runtime.energy.IndependentSiEnergy;
import com.miophas.singularity_iteration.core.runtime.energy.SupplyProbe;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.284: a settlement that stops early is visible. A load's probe counts the ticks in which no window reached it while
 * the settlement of the tick stopped early; ticks with a window, or without a cut, do not count. The cap counters can be read
 * for any dimension.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111284GameTests {
    private Round111284GameTests() {}

    private static SupplyProbe probe() throws ReflectiveOperationException {
        Constructor<SupplyProbe> c = SupplyProbe.class.getDeclaredConstructor(long.class);
        c.setAccessible(true);
        return c.newInstance(0L);
    }

    @GameTest(template = "empty", batch = "round111284", timeoutTicks = 20)
    public static void aProbeCountsTheTicksTheNetworkDidNotReach(GameTestHelper h) throws ReflectiveOperationException {
        Method close = SupplyProbe.class.getDeclaredMethod("close", long.class, double.class, double.class, boolean.class);
        Method window = SupplyProbe.class.getDeclaredMethod("window", long.class, double.class, boolean.class);
        close.setAccessible(true);
        window.setAccessible(true);
        var probe = probe();
        // 12 ticks cut short without a window, 4 cut short with a window, 4 without a window and without a cut
        for (long tick = 1; tick <= 20; tick++) {
            boolean windowed = tick > 12 && tick <= 16, cut = tick <= 16;
            if (windowed) window.invoke(probe, tick, 32.0, false);
            close.invoke(probe, tick, windowed ? 32.0 : 0.0, 0.0, cut);     // 0.1.11.446: received, given
        }
        var reading = probe.reading();
        h.assertTrue(reading.ticks() == 20, "20 ticks recorded, was " + reading.ticks());
        h.assertTrue(reading.notReachedTicks() == 12, "12 ticks were not reached, counted " + reading.notReachedTicks());
        h.assertTrue(reading.windowTicks() == 4, "4 ticks had a window, counted " + reading.windowTicks());
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111284", timeoutTicks = 20)
    public static void capCountersCanBeRead(GameTestHelper h) {
        var engine = IndependentSiEnergy.current(h.getLevel().getServer());
        h.assertTrue(engine != null, "no energy engine");
        var caps = engine.capMetrics(h.getLevel());
        h.assertTrue(caps.cutLastMinute() >= 0 && caps.cutLastMinute() <= 1200
            && caps.cutTicks() >= caps.cutLastMinute(), "cap counters out of range: " + caps);
        h.succeed();
    }
}
