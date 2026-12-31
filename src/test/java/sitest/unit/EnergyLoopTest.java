package sitest.unit;

import static org.junit.jupiter.api.Assertions.*;

import com.miophas.singularity_iteration.common.block.generator.mio_icif_block_steam_turbine_rotor;
import com.miophas.singularity_iteration.common.blockentity.generator.SteamTunnelBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_advanced_stirling_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_steam_turbine;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_stirling_generator;
import com.miophas.singularity_iteration.common.blockentity.huentity.hugenerator.mio_icif_heat_generator_elc;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_Stirling_Kinetic_Generator;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_steam_kinetic_generator;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_steam_generator;
import com.miophas.singularity_iteration.common.energy.SteamPhysics;
import com.miophas.singularity_iteration.common.energy.StirlingPhysics;
import com.miophas.singularity_iteration.common.machine.generator.KineticGenerator;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * 0.1.11.455: no route from EU to heat or motion and back gives more than went in. The numbers are the machines' own constants, at
 * their best point (hot engine, condenser, best rotors, best generator), so a balance change that opens a loop fails here.
 */
class EnergyLoopTest {
    /** HU of an EU into a heat engine. */
    private static final double HU = 1 / mio_icif_heat_generator_elc.ENGINE_EU_PER_HU;
    private static final double HOT = StirlingPhysics.MAX_RELATIVE;

    private static double bestShaft() {
        double best = 0;
        for (var g : KineticGenerator.values()) best = Math.max(best, g.otherEuPerKu);
        return best;
    }

    /** The boiler at the pressure that gives the most: EU per HU of a use of its steam. */
    private static double boiler(double perMbSteam, double perMbHot) {
        double best = 0;
        for (int bar = 0; bar <= mio_icif_steam_generator.MAX_PRESSURE; bar++) {
            double mbPerHu = mio_icif_steam_generator.STEAM_EXPANSION / mio_icif_steam_generator.huPerMb(bar);
            best = Math.max(best, mbPerHu * (bar >= mio_icif_steam_generator.SUPERHEATED_PRESSURE ? perMbHot : perMbSteam));
        }
        return best;
    }

    private static double turbine(SteamPhysics.State steam) {
        return SteamPhysics.euPerMb(steam, SteamPhysics.VACUUM, SteamPhysics.TURBINE_EFFICIENCY) * mio_icif_steam_turbine.YIELD;
    }

    private static double kinetic(SteamPhysics.State steam, int ku, double bar) {
        double eta = mio_icif_steam_kinetic_generator.KINETIC_TURBINE_EFFICIENCY;
        return ku * SteamPhysics.work(steam, bar, eta) / SteamPhysics.work(steam, SteamPhysics.ATMOSPHERE, eta);
    }

    @Test void noRouteGivesBackMoreThanItTook() {
        Map<String, Double> back = new LinkedHashMap<>();
        for (var g : KineticGenerator.values())
            back.put("motor -> " + g, 4 * Math.min(KineticGenerator.MOTOR_EU_PER_KU, g.otherEuPerKu));
        back.put("heater -> Stirling", HU * HOT * mio_icif_stirling_generator.EU_PER_HU);
        back.put("heater -> advanced Stirling", HU * HOT * mio_icif_advanced_stirling_generator.EU_PER_CONVERSION
            / mio_icif_advanced_stirling_generator.HU_PER_CONVERSION);
        back.put("heater -> Stirling kinetic -> shaft", HU * HOT * mio_icif_Stirling_Kinetic_Generator.KU_PER_OPERATION
            / mio_icif_Stirling_Kinetic_Generator.HU_PER_OPERATION * bestShaft());
        back.put("heater -> boiler -> turbine", HU * boiler(turbine(SteamPhysics.STEAM), turbine(SteamPhysics.SUPERHEATED)));
        double tunnel = (mio_icif_block_steam_turbine_rotor.BASE_STEP_EU + 3 * 200) / 1024.0;
        back.put("heater -> boiler -> tunnel", HU * boiler(tunnel, tunnel * SteamPhysics.work(SteamPhysics.SUPERHEATED, SteamPhysics.ATMOSPHERE,
            SteamPhysics.TURBINE_EFFICIENCY) / SteamPhysics.work(SteamPhysics.STEAM, SteamPhysics.ATMOSPHERE, SteamPhysics.TURBINE_EFFICIENCY)));
        int wet = mio_icif_steam_kinetic_generator.KU_PER_MB_STEAM, hot = mio_icif_steam_kinetic_generator.KU_PER_MB_SUPERHEATED;
        double wetVacuum = kinetic(SteamPhysics.STEAM, wet, SteamPhysics.VACUUM), hotVacuum = kinetic(SteamPhysics.SUPERHEATED, hot, SteamPhysics.VACUUM);
        back.put("heater -> boiler -> steam kinetic -> shaft", HU * bestShaft() * boiler(wetVacuum, hotVacuum));
        // superheated steam through one turbine into a second one, which has the condenser
        back.put("heater -> boiler -> two steam kinetics -> shaft", HU * bestShaft() * boiler(wetVacuum, hot + wetVacuum));
        back.forEach((route, eu) -> System.out.printf("[loop] %-50s %.3f%n", route, eu));
        back.forEach((route, eu) -> assertTrue(eu < 1, route + " gives back " + eu));
    }
}
