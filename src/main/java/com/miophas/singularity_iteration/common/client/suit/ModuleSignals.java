// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.suit.rule.UnitLineage;
import com.miophas.singularity_iteration.common.client.suit.nano.NanoClient;
import com.miophas.singularity_iteration.common.client.suit.nano.NanoModuleSignals;
import com.miophas.singularity_iteration.common.client.suit.nano.QuantumClient;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.SuitSensorData;
import com.miophas.singularity_iteration.common.suit.nano.NanoConfig;
import com.miophas.singularity_iteration.common.suit.nano.NanoSuit;
import com.miophas.singularity_iteration.core.prefab.item.AbstractElectricArmor;
import com.miophas.singularity_iteration.core.prefab.item.ArmorFeatureState;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Read-only inputs for the socketed hardware. Only the local wearer owns HUD sensor results. */
public final class ModuleSignals {
    private ModuleSignals() {}

    public static float level(LivingEntity e, ItemStack stack, String id, float partial) {
        // The expansion bay has its own component and no entry in the module registry.
        if ("quantum_bay_expander".equals(id))
            return SuitModules.bayLevel(stack) > 0 && SuitModules.energy(stack) > 0 ? 1F : 0F;
        return sample(e, stack, id, partial, false);
    }

    static float travel(LivingEntity e, ItemStack stack, String id, float partial) {
        return sample(e, stack, id, partial, true);
    }

    private static float sample(LivingEntity e, ItemStack stack, String id, float partial, boolean motion) {
        SuitModuleType type = SuitModuleType.byId(UnitLineage.current(id));
        if (type == null || !(e instanceof Player p) || p.isSpectator() || !SuitModules.has(stack, type)) return 0;
        if (type.nanoUnit() && !NanoConfig.enabled(type)) return 0;
        boolean local = p == Minecraft.getInstance().player;
        // a unit that the scheme stowed folds its mechanism and goes dark
        if (!SuitModules.runs(stack, type.id())) return 0;
        // Each capacitor holds its own charge. Fins on the legs and chest also work together.
        if (type != SuitModuleType.MICRO_CAPACITOR && !"heat_sink_fins".equals(id)) {
            if (SuitModules.wornPieceWith(p, type) != stack) return 0;
            if (!(local ? FcsState.active(type) : SuitModules.isActive(p, type))) return 0;
        }
        float pulse = NanoModuleSignals.stroke(p, type, partial);
        float reading = switch (id) {
            case "heat_sink_fins" -> {
                if (NanoSuit.finTier(stack) == 0) yield 0F;
                yield motion ? HeatSinkFinsFx.spread(e, partial) : HeatSinkFinsFx.heat(e);
            }
            case "jammer" -> pulse;
            case "kinetic_generator" -> stride(p, partial, motion);
            case "thermal_camo" -> p.isShiftKeyDown() ? (motion ? 1F : .12F) : (motion ? 0F : .48F);
            case "gecko_setae" -> GeckoFx.gripping(p) ? 1F : 0F;
            case "hydrophobic" -> p.isInWater() ? 1F : 0F;
            case "solar_skin" -> {
                BlockPos at = BlockPos.containing(p.getEyePosition());
                yield p.level().isDay() && !p.level().isRainingAt(at) && p.level().canSeeSky(at) ? 1F : 0F;
            }
            case "ballistic" -> {
                if (!local || !targetingEnabled(stack, type)) yield 0F;
                var shot = FcsState.ballistic;
                if (shot == null) yield 0F;
                if (!motion) yield 1F;
                if (shot.impact() == null || shot.path().isEmpty()) yield 0F;
                yield TargetingDrive.elevation(shot.path().getFirst().distanceTo(shot.impact()), shot.drop());
            }
            case "blast_warning" -> local ? warning(p, partial, motion) : 0F;
            default -> reading(type, e, stack, p, local, pulse, partial, motion);
        };
        return unit(reading);
    }

    private static float reading(SuitModuleType type, LivingEntity e, ItemStack stack, Player p, boolean local, float pulse, float partial, boolean motion) {
        return switch (type) {
            case MICRO_CAPACITOR -> stack.getItem() instanceof AbstractElectricArmor armor
                ? SuitModules.energy(stack) / (float) Math.max(1L, armor.getMaxEnergy(stack)) : 0F;
            case TOXIN_FILTER -> motion ? 1F : Math.max(.18F, pulse);
            case EMP_EMITTER, RECON_CLOUD, HOLOMAP,
                 PHASE_JUMP_DRIVE, ENTANGLEMENT_RELAY, OPTICAL_CAMO, KINETIC_MESH, PHASE_MODULATOR -> pulse;
            case SHOCK_GEL -> motion ? pulse : Math.max(pulse, ShockGelFx.sole(p, partial));
            case MYOFIBER -> Math.max(pulse, stride(p, partial, motion));
            case THERMOREGULATOR -> {
                var core = local ? NanoClient.sync() : null;
                yield Math.max(pulse, core == null ? 0 : core.heat() / Math.max(1F, core.heatCap()));
            }
            case SELF_REPAIR -> {
                float age = SelfRepairClient.scanAge(p, partial);
                float scan = age < 0 ? 0F : unit(1 - age / 8F);
                yield Math.max(scan, SelfRepairClient.repairing(p) ? .45F : 0F);
            }
            case SMART_GUIDANCE -> {
                if (!targetingEnabled(stack, type)) yield 0F;
                if (!local || !SmartGuidanceClient.active()) yield motion ? 0F : pulse;
                float acquisition = SmartGuidanceClient.acquisition();
                yield motion ? TargetingDrive.guidance(e.tickCount, partial, acquisition)
                    : Math.max(pulse, .3F + .7F * acquisition);
            }
            case ORE_SCANNER -> {
                if (!local || !FcsClientConfig.hudEnabled()) yield 0F;
                if (motion) yield OreScanner.probe(partial);
                yield OreScanner.echoProgress() >= 0 ? 1F : OreScanner.hits().isEmpty() ? .18F : .65F;
            }
            case RESONANCE_FIELD -> ResonanceFieldClient.strength(p, partial);
            case GRID_TELEMETRY -> Math.max(pulse, local && !motion && SuitSensorData.chunkGrid() != null ? .5F : 0F);
            case ENTITY_ESP -> local && !SensorTracker.tracks().isEmpty() ? 1F : 0F;
            case THREAT_SENSOR -> local && (!ProjectileWatch.alerts().isEmpty() || !SuitSensorData.threats().isEmpty()) ? 1F : 0F;
            case BEHAVIOR_PREDICTOR -> Math.max(pulse, local ? prediction() : 0F);
            case DEFLECTOR -> Math.max(pulse, local && !motion && SuitSensorData.shieldMax() > 0
                ? SuitSensorData.shieldPoints() / SuitSensorData.shieldMax() : 0F);
            case COHERENCE_CAPACITOR -> {
                var core = local ? QuantumClient.sync() : null;
                yield core != null && core.online() && core.max() > 0 ? core.coherence() / core.max() : 0F;
            }
            case COMPUTE_CORE -> local ? QuantumClient.load() : 0F;
        };
    }

    private static float unit(float x) { return Mth.clamp(x, 0F, 1F); }

    private static boolean targetingEnabled(ItemStack stack, SuitModuleType type) {
        return FcsClientConfig.hudEnabled() && SuitModules.energy(stack) > 0
            && ArmorFeatureState.isEnabled(stack, type.featureKey());
    }

    private static float prediction() {
        for (var track : SensorTracker.tracks()) {
            if (track.intent() != null || !track.path().isEmpty()) return 1F;
        }
        return 0;
    }

    private static float warning(Player p, float partial, boolean motion) {
        if (SensorTracker.blasts().isEmpty()) return 0F;
        float seconds = Float.MAX_VALUE;
        for (var b : SensorTracker.blasts()) if (b.timed()) seconds = Math.min(seconds, b.seconds());
        if (motion) return 1F;
        int period = seconds < 1 ? 3 : seconds < 3 ? 6 : 12;
        return (p.tickCount % period + partial) < period * .5F ? 1F : .2F;
    }

    private static float stride(Player p, float partial, boolean motion) {
        if (!p.onGround() || p.isPassenger()) return 0;
        double dx = p.getX() - p.xo, dz = p.getZ() - p.zo;
        double distance = dx * dx + dz * dz;
        if (distance < .0001 || distance >= 2.25) return 0;
        float load = unit((float) Math.sqrt(distance) * 4F);
        return motion ? load * Math.abs(Mth.sin(p.walkAnimation.position(partial) * .6662F)) : load;
    }
}
