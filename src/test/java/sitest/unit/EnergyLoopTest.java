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
import com.miophas.singularity_iteration.common.energy.ElectricMotorKinetics;
import com.miophas.singularity_iteration.common.energy.SteamPhysics;
import com.miophas.singularity_iteration.common.energy.StirlingPhysics;
import com.miophas.singularity_iteration.common.machine.generator.KineticGenerator;
import com.google.gson.JsonParser;
import com.miophas.singularity_iteration.core.runtime.upgrade.MachineUpgradeStats;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_advanced_drop_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_drop_generator;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_neutron_polymerizer;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_steam_repressurizer;
import com.miophas.singularity_iteration.common.energy.IncineratorPhysics;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * 0.1.11.455: no route from EU to heat or motion and back gives more than went in. The numbers are the machines' own constants, at
 * their best point (hot engine, condenser, best rotors, best generator), so a balance change that opens a loop fails here.
 */
class EnergyLoopTest {
    /** HU of an EU into a Stirling engine that pays more for it, and into a boiler. */
    private static final double HU = 1 / mio_icif_heat_generator_elc.ENGINE_EU_PER_HU, BOILER_HU = 1 / mio_icif_heat_generator_elc.BOILER_EU_PER_HU;
    private static final double HOT = StirlingPhysics.MAX_RELATIVE;

    private static double bestShaft() {
        double best = 0;
        for (var g : KineticGenerator.values()) best = Math.max(best, g.euPerKu);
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

    /** EU of one iridium from titanium in a warm polymerizer, as the machine pays it: exact steps of 1 / 0.7^n a tick. */
    private static double iridium(int overclockers) {
        try (var in = EnergyLoopTest.class.getResourceAsStream("/data/mio_icif/recipe/neutron_polymerizer/titanium_to_iridium.json")) {
            var recipe = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            double ticks = recipe.get("processingtime").getAsInt() * Math.pow(0.7, overclockers) / (1 + mio_icif_neutron_polymerizer.BEAM_BONUS);
            return ticks * recipe.get("energyPerTick").getAsInt() * Math.pow(MachineUpgradeStats.OVERCLOCKER_ENERGY_MULTIPLIER, overclockers);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Test void noRouteGivesBackMoreThanItTook() {
        Map<String, Double> back = new LinkedHashMap<>();
        for (var g : KineticGenerator.values())
            back.put("motor -> " + g, ElectricMotorKinetics.KU_PER_EU * g.euPerKu);
        back.put("heater -> Stirling", HOT * mio_icif_stirling_generator.EU_PER_HU);
        back.put("heater -> advanced Stirling", HU * HOT * mio_icif_advanced_stirling_generator.EU_PER_CONVERSION
            / mio_icif_advanced_stirling_generator.HU_PER_CONVERSION);
        back.put("heater -> Stirling kinetic -> shaft", HU * HOT * mio_icif_Stirling_Kinetic_Generator.KU_PER_OPERATION
            / mio_icif_Stirling_Kinetic_Generator.HU_PER_OPERATION * bestShaft());
        double wetTurbine = turbine(SteamPhysics.STEAM), twice = mio_icif_steam_repressurizer.SUPERHEATED_OUTPUT_BATCH / (double) mio_icif_steam_repressurizer.INPUT_BATCH;
        back.put("heater -> boiler -> turbine", BOILER_HU * boiler(wetTurbine, turbine(SteamPhysics.SUPERHEATED)));
        // the repressurizer makes two of ordinary steam of one of superheated steam (its own heat, 0.1 HU a mB, left out)
        back.put("heater -> boiler -> repressurizer -> turbine", BOILER_HU * boiler(wetTurbine, twice * wetTurbine));
        double tunnel = (mio_icif_block_steam_turbine_rotor.BASE_STEP_EU + 3 * 200) / 1024.0;
        back.put("heater -> boiler -> tunnel", BOILER_HU * boiler(tunnel, tunnel * SteamPhysics.work(SteamPhysics.SUPERHEATED, SteamPhysics.ATMOSPHERE,
            SteamPhysics.TURBINE_EFFICIENCY) / SteamPhysics.work(SteamPhysics.STEAM, SteamPhysics.ATMOSPHERE, SteamPhysics.TURBINE_EFFICIENCY)));
        int wet = mio_icif_steam_kinetic_generator.KU_PER_MB_STEAM, hot = mio_icif_steam_kinetic_generator.KU_PER_MB_SUPERHEATED;
        double wetVacuum = kinetic(SteamPhysics.STEAM, wet, SteamPhysics.VACUUM), hotVacuum = kinetic(SteamPhysics.SUPERHEATED, hot, SteamPhysics.VACUUM);
        back.put("heater -> boiler -> repressurizer -> tunnel", BOILER_HU * boiler(tunnel, twice * tunnel));
        back.put("heater -> boiler -> steam kinetic -> shaft", BOILER_HU * bestShaft() * boiler(wetVacuum, hotVacuum));
        back.put("heater -> boiler -> repressurizer -> steam kinetic -> shaft", BOILER_HU * bestShaft() * boiler(wetVacuum, twice * wetVacuum));
        // superheated steam through one turbine into a second one, which has the condenser: the second counts as the vacuum of the first
        back.put("heater -> boiler -> two steam kinetics -> shaft", BOILER_HU * bestShaft() * boiler(wetVacuum, hotVacuum + wetVacuum));
        // titanium into iridium, and the iridium into the hot fire of an advanced incinerator
        double burnt = IncineratorPhysics.rarityTicks(mio_icif_drop_generator.EPIC_TICKS * mio_icif_advanced_drop_generator.VALUE_SCALE)
            * (double) mio_icif_advanced_drop_generator.PRODUCTION * (1 + IncineratorPhysics.HOT_BONUS);
        for (int n = 0; n <= 16; n += 4) back.put("polymerizer with " + n + " overclockers -> incinerator", burnt / iridium(n));
        back.forEach((route, eu) -> System.out.printf("[loop] %-50s %.3f%n", route, eu));
        back.forEach((route, eu) -> assertTrue(eu < 1, route + " gives back " + eu));
    }
}
