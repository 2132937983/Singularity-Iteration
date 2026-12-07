package com.miophas.singularity_iteration.common.energy;

import com.miophas.singularity_iteration.core.platform.neoforge.energy.IndependentSubstitutions;

/** 内置方块接入独立能源平台的登记清单；替换机制本身在 core。 */
public final class BuiltinIndependentSubstitutions {

    private BuiltinIndependentSubstitutions() {}

    public static void install() {
        IndependentSubstitutions.registerTransformer("siteration:wiring/transformer_lv_mv", "siteration:transformer_lv_mv", 32);
        IndependentSubstitutions.registerTransformer("siteration:wiring/transformer_mv_hv", "siteration:transformer_mv_hv", 128);
        IndependentSubstitutions.registerTransformer("siteration:wiring/transformer_hv_ev", "siteration:transformer_hv_ev", 512);
        IndependentSubstitutions.registerTransformer("siteration:wiring/transformer_ev_sc", "siteration:transformer_ev_sc", 2048);
        IndependentSubstitutions.registerTransformer("siteration:wiring/transformer_iv_luv", "siteration:transformer_iv_luv", 8192);
        IndependentSubstitutions.registerTransformer("siteration:wiring/transformer_luv_zpmv", "siteration:transformer_luv_zpmv", 32768);
        IndependentSubstitutions.registerCable("siteration:wiring/block_eu_detector_cable", "siteration:wire_detector", true);
        IndependentSubstitutions.registerCable("siteration:wiring/block_eu_splitter_cable", "siteration:wire_splitter", false);
        // 0.1.10.22 (G5)
        IndependentSubstitutions.registerProtectiveCable("siteration:wiring/block_eu_breaker_cable", "siteration:wire_breaker",
            com.miophas.singularity_iteration.core.runtime.energy.engine.ProtectionRelay.Kind.BREAKER);
        IndependentSubstitutions.registerProtectiveCable("siteration:wiring/block_eu_fuse_cable", "siteration:wire_fuse",
            com.miophas.singularity_iteration.core.runtime.energy.engine.ProtectionRelay.Kind.FUSE);
    }
}