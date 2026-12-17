package example.sicore;

import com.miophas.singularity_iteration.core.api.energy.EnergyPacketPolicy;
import com.miophas.singularity_iteration.core.runtime.energy.IndependentSiEnergy;
import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyAmount;
import com.miophas.singularity_iteration.core.runtime.energy.engine.FairShareDistributor;
import com.miophas.singularity_iteration.core.runtime.energy.engine.PacketAllowance;
import java.lang.reflect.Method;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.285: a source whose allowance is below what a fair round can move counts as spent, so its group stops walking the
 * receiver windows of the tick: below one step of the round's grid (2^-24 EU) always, below two steps with proportional line
 * loss (a credit of one step costs it and its loss). One whole EU is never spent.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111285GameTests {
    private Round111285GameTests() {}

    private static final String LINE_LOSS = "scex.independent.lineLoss";

    private static boolean spent(Method m, long steps) throws ReflectiveOperationException {
        long unit = 1L << (EnergyAmount.FRACTION_BITS - FairShareDistributor.COARSE_BITS);
        var allowance = new PacketAllowance(new EnergyPacketPolicy(32, 1, true), new EnergyAmount(0, unit * steps));
        return (boolean) m.invoke(null, allowance);
    }

    @GameTest(template = "empty", batch = "round111285", timeoutTicks = 20)
    public static void dustThatCannotMoveCountsAsSpent(GameTestHelper h) throws ReflectiveOperationException {
        Method m = Class.forName(IndependentSiEnergy.class.getPackageName() + ".FairInputs").getDeclaredMethod("spent", PacketAllowance.class);
        m.setAccessible(true);
        String before = System.getProperty(LINE_LOSS);
        try {
            System.setProperty(LINE_LOSS, "lossless");
            h.assertTrue(spent(m, 0), "nothing left is spent");
            h.assertTrue(!spent(m, 1), "lossless: one step can still move");
            System.setProperty(LINE_LOSS, "proportional");
            h.assertTrue(spent(m, 1), "proportional: one step can never move");
            h.assertTrue(!spent(m, 2), "proportional: two steps can move");
            h.assertTrue(!(boolean) m.invoke(null, new PacketAllowance(new EnergyPacketPolicy(32, 1, true), EnergyAmount.of(1))),
                "one whole EU is not spent");
            h.assertTrue((boolean) m.invoke(null, (Object) null), "no allowance is spent");
        } finally {
            if (before == null) System.clearProperty(LINE_LOSS); else System.setProperty(LINE_LOSS, before);
        }
        h.succeed();
    }
}
