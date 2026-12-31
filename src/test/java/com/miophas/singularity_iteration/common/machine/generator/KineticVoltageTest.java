package com.miophas.singularity_iteration.common.machine.generator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.miophas.singularity_iteration.common.machine.generator.KineticGenerator.Drive;
import com.miophas.singularity_iteration.core.runtime.energy.grid.EnergyNetGlobal;
import org.junit.jupiter.api.Test;

/** 0.1.11.455: kinetic generators make more, and no line that was good before gets a larger packet. */
class KineticVoltageTest {
    /** EU per KU of wind and water, and of the rest, before 0.1.11.455. */
    private static final double[][] BEFORE = {{0.25, 0.25}, {0.85, 0.35}, {1.2, 0.45}};

    private static int before(KineticGenerator g, double ku, boolean natural) {
        return Math.max(EnergyNetGlobal.getTierFromPower(ku * BEFORE[g.ordinal()][natural ? 0 : 1]), g.voltage.getTier() + 1);
    }

    @Test void theSameDriveSendsNoLargerPacket() {
        for (var g : KineticGenerator.values()) for (int ku = 0; ku <= g.maxKu; ku++) {
            assertEquals(before(g, ku, true), g.sourceTier(ku, Drive.NATURAL), g + " on wind at " + ku);
            assertEquals(before(g, ku, false), g.sourceTier(ku, Drive.MOTOR), g + " on a motor at " + ku);
            // the same fire gives 1.6 times the KU now
            assertTrue(g.sourceTier(Math.min(g.maxKu, ku * KineticGenerator.ENGINE_GAIN), Drive.ENGINE) <= before(g, ku, false), g + " on an engine at " + ku);
        }
    }

    @Test void allThatItMakesGoesOut() {
        for (var g : KineticGenerator.values()) for (var drive : Drive.values()) for (int ku = 0; ku <= g.maxKu; ku++) {
            double eu = ku * g.euPerKu(drive), packet = EnergyNetGlobal.getPowerFromTier(g.sourceTier(ku, drive));
            int packets = KineticGenerator.packets(eu, g.sourceTier(ku, drive));
            assertTrue(packets * packet >= eu, g + " " + drive + " at " + ku + " KU/t makes " + eu + " and sends " + packets + " of " + packet);
            assertTrue(eu <= g.maxExtract, g + " may not give " + eu);
        }
    }
}
