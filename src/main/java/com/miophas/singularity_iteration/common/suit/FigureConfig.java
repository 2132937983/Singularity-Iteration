// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit;

import com.miophas.singularity_iteration.common.suit.nano.NanoConfig;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumConfig;
import com.miophas.singularity_iteration.common.suit.rule.Figure;

/**
 * The figures that the server config sets (0.1.11.447). The config keeps the keys it had: most give level 1, the blink and the
 * phase shift give level 2 as well. NaN: the figure stands as {@link Figure} has it.
 */
final class FigureConfig {
    private FigureConfig() {}

    static double of(Figure figure, int level) {
        if (level == 1) return switch (figure) {
            case SPRINT -> NanoConfig.sprintBonus();
            case DASH -> NanoConfig.dashDistance();
            case EMP_RADIUS -> NanoConfig.empRadius();
            case EMP_STUN -> NanoConfig.empStunTicks() / 20.0;
            case JAM_RANGE -> NanoConfig.jammerRange();
            case CAMO_HEAT -> NanoConfig.camoHeat();
            case SWIM -> NanoConfig.swimBonus();
            case STORAGE -> NanoConfig.capacitorBonus();
            case SUN_EU -> NanoConfig.solarEuPerTick();
            case RECON_RANGE -> NanoConfig.reconRange();
            case MESH_CUT -> NanoConfig.meshReduction();
            case BLINK_RANGE -> QuantumConfig.blinkRange(1);
            case PHASE_TIME -> QuantumConfig.phaseTicks(1) / 20.0;
            case COHERENCE_ROOM -> QuantumConfig.capacitorBonus();
            default -> Double.NaN;
        };
        if (level == 2) return switch (figure) {
            case BLINK_RANGE -> QuantumConfig.blinkRange(2);
            case PHASE_TIME -> QuantumConfig.phaseTicks(2) / 20.0;
            case DILATION_TIME -> QuantumConfig.dilationTicks() / 20.0;
            default -> Double.NaN;
        };
        return Double.NaN;
    }
}
