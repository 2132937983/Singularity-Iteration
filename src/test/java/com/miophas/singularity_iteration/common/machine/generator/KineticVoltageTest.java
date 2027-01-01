package com.miophas.singularity_iteration.common.machine.generator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.miophas.singularity_iteration.common.blockentity.kuentity.mio_icif_lathe;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.WaterPhysics;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.WindPhysics;
import com.miophas.singularity_iteration.common.energy.ElectricMotorKinetics;
import com.miophas.singularity_iteration.core.runtime.energy.grid.EnergyNetGlobal;
import org.junit.jupiter.api.Test;

/**
 * 0.1.11.455: no line that was good before gets a larger packet. 0.1.11.460: the same holds now that a KU is worth the same whatever
 * made it, and no rotor or engine gives less EU than it gave.
 */
class KineticVoltageTest {
    /** Of 0.1.11.454: EU per KU of wind and water, and of the rest; the packets followed the EU. */
    private static final double[][] BEFORE = {{0.25, 0.25}, {0.85, 0.35}, {1.2, 0.45}};
    /** Of 0.1.11.459: EU per KU of wind and water, and of a heat engine, and the KU/t a generator took. */
    private static final double[][] RATES = {{0.35, 0.25}, {0.85, 0.35}, {1.2, 0.45}};
    private static final int[] TOOK = {1000, 2000, 4000};
    /** KU of wind or water for each one before; a heat engine gives 1.6 times the KU of 0.1.11.454 for the same heat. */
    private static final double NATURAL = WindPhysics.OUTPUT_MODIFIER / 10, ENGINE = 1.6;

    private static int before(KineticGenerator g, double ku, boolean natural) {
        return Math.max(EnergyNetGlobal.getTierFromPower(Math.min(ku, TOOK[g.ordinal()]) * BEFORE[g.ordinal()][natural ? 0 : 1]), g.voltage.getTier() + 1);
    }

    @Test void theSameDriveSendsNoLargerPacket() {
        for (var g : KineticGenerator.values()) for (int ku = 0; ku <= g.maxKu; ku++) {
            assertTrue(g.sourceTier(ku, true) <= before(g, Math.ceil(ku / NATURAL), true), g + " on wind at " + ku);
            assertTrue(g.sourceTier(ku, false) <= before(g, Math.ceil(Math.min(ku, TOOK[g.ordinal()]) / ENGINE), false), g + " on an engine at " + ku);
            if (ku <= ElectricMotorKinetics.MAX_KU) assertTrue(g.sourceTier(ku, false) <= before(g, 2 * ku, false), g + " on a motor at " + ku);
        }
    }

    @Test void allThatItMakesGoesOut() {
        for (var g : KineticGenerator.values()) for (var natural : new boolean[] {true, false}) for (int ku = 0; ku <= g.maxKu; ku++) {
            double eu = ku * g.euPerKu, packet = EnergyNetGlobal.getPowerFromTier(g.sourceTier(ku, natural));
            int packets = KineticGenerator.packets(eu, g.sourceTier(ku, natural));
            assertTrue(packets * packet >= eu, g + " at " + ku + " KU/t makes " + eu + " and sends " + packets + " of " + packet);
            assertTrue(eu <= g.maxExtract, g + " may not give " + eu);
        }
    }

    @Test void noRotorAndNoEngineGivesLess() {
        for (var g : KineticGenerator.values()) for (int ku = 0; ku <= TOOK[g.ordinal()]; ku++) {
            double[] was = RATES[g.ordinal()];
            assertTrue(Math.min(g.maxKu, ku * NATURAL) * g.euPerKu >= ku * was[0], g + " on wind at " + ku);
            assertTrue(ku * g.euPerKu >= ku * was[1], g + " on an engine at " + ku);
        }
    }

    /** The water rotor keeps to the wind's measure: 2.7 times the KU of before, in whole numbers. */
    @Test void waterRoseWithTheWind() {
        for (int d = 5; d <= WaterPhysics.MAX_DIAMETER; d += 2) {
            assertTrue(WaterPhysics.meanOutput(d, WaterPhysics.Source.RIVER) == Math.round(((d - 3) * 25 + 100) * NATURAL), "river, " + d);
            assertTrue(WaterPhysics.meanOutput(d, WaterPhysics.Source.OCEAN) == Math.round(((d - 3) * 25 + 150) * NATURAL), "ocean, " + d);
        }
    }

    /** A cut of the lathe on a motor costs the 250 EU that it cost; idling (1 % of the buffer a tick) costs no more either. */
    @Test void aCutCostsTheSameEu() {
        assertEquals(250, ElectricMotorKinetics.cost(mio_icif_lathe.KU_COST_PER_OPERATION).whole());
        assertEquals(2 * mio_icif_lathe.ACTIVE_THRESHOLD, mio_icif_lathe.KU_COST_PER_OPERATION);
        assertEquals(10 * mio_icif_lathe.KU_COST_PER_OPERATION, mio_icif_lathe.MAX_KU_BUFFER);
        assertEquals(10000 / 4, mio_icif_lathe.MAX_KU_BUFFER / ElectricMotorKinetics.KU_PER_EU, "EU in a full buffer");
    }
}
