// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit.nano;

import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.miophas.singularity_iteration.common.suit.nano.NanoPackets;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumPackets;
import com.miophas.singularity_iteration.core.runtime.state.EntityState;
import java.util.EnumMap;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/** Short mechanical envelopes driven by the existing suit effect packets. */
public final class NanoModuleSignals {
    private NanoModuleSignals() {}

    private record Pulse(long start, long end) {}
    private static final EntityState<EnumMap<SuitModuleType, Pulse>> PULSES = EntityState.perLife();

    private static void pulse(LivingEntity e, SuitModuleType type, int ticks) {
        var signals = PULSES.getOrCreate(e, () -> new EnumMap<>(SuitModuleType.class));
        long now = e.level().getGameTime();
        Pulse old = signals.get(type);
        if (ticks <= 0) {
            if (old != null && old.end > now + 3) signals.put(type, new Pulse(old.start, now + 3));
            return;
        }
        // Keep-alive packets extend the hold without restarting the opening stroke.
        long start = old != null && old.end > now ? old.start : now;
        signals.put(type, new Pulse(start, now + ticks));
    }

    /** Two ticks to open, three to close. Each sample is independent of render order and frame rate. */
    public static float stroke(LivingEntity e, SuitModuleType type, float partial) {
        var signals = PULSES.get(e);
        Pulse p = signals == null ? null : signals.get(type);
        if (p == null) return 0;
        long now = e.level().getGameTime();
        float t = Mth.clamp(Math.min((now - p.start + partial) / 2F, (p.end - now - partial) / 3F), 0F, 1F);
        return t * t * (3F - 2F * t);
    }

    static void onFx(NanoPackets.Fx fx) {
        var world = Minecraft.getInstance().level;
        // These two events use the projectile or the mob as entityId. The wearer is in b.
        int owner = switch (fx.kind()) {
            case NanoPackets.FX_GUIDED, NanoPackets.FX_JAM_LOST -> (int) fx.b();
            default -> fx.entityId();
        };
        if (world == null || !(world.getEntity(owner) instanceof LivingEntity e)) return;
        switch (fx.kind()) {
            case NanoPackets.FX_DASH -> pulse(e, SuitModuleType.MYOFIBER, 6);
            case NanoPackets.FX_EMP -> pulse(e, SuitModuleType.EMP_EMITTER, 8);
            case NanoPackets.FX_RECON_CLOUD -> pulse(e, SuitModuleType.RECON_CLOUD, 11);
            case NanoPackets.FX_REBOUND, NanoPackets.FX_GEL_LAND -> pulse(e, SuitModuleType.SHOCK_GEL, 7);
            case NanoPackets.FX_FILTER -> pulse(e, SuitModuleType.TOXIN_FILTER, 8);
            case NanoPackets.FX_THERMO -> pulse(e, SuitModuleType.THERMOREGULATOR, 12);
            case NanoPackets.FX_JAM_LOST -> pulse(e, SuitModuleType.EMP_EMITTER, 9);
            case NanoPackets.FX_TELEMETRY_SCAN -> pulse(e, SuitModuleType.GRID_TELEMETRY, 10);
            case NanoPackets.FX_GUIDED -> pulse(e, SuitModuleType.SMART_GUIDANCE, 6);
            case NanoPackets.FX_HOLO_VIEW -> pulse(e, SuitModuleType.HOLOMAP, fx.a() > .5F ? 60 : 0);
            case NanoPackets.FX_CAMO_ON, NanoPackets.FX_CAMO_KEEP -> pulse(e, SuitModuleType.OPTICAL_CAMO, 42);
            case NanoPackets.FX_CAMO_OFF -> pulse(e, SuitModuleType.OPTICAL_CAMO, 0);
            case NanoPackets.FX_MESH_ON -> pulse(e, SuitModuleType.KINETIC_MESH, (int) fx.a());
            case NanoPackets.FX_MESH_OFF -> pulse(e, SuitModuleType.KINETIC_MESH, 0);
            case QuantumPackets.FX_BLINK -> pulse(e, SuitModuleType.PHASE_JUMP_DRIVE, 9);
            case QuantumPackets.FX_PHASE_ON -> pulse(e, SuitModuleType.PHASE_MODULATOR, (int) fx.a());
            case QuantumPackets.FX_PHASE_OFF -> pulse(e, SuitModuleType.PHASE_MODULATOR, 0);
            case QuantumPackets.FX_FIELD_ON, QuantumPackets.FX_FIELD_KEEP -> pulse(e, SuitModuleType.DEFLECTOR, 45);
            case QuantumPackets.FX_FIELD_OFF -> pulse(e, SuitModuleType.DEFLECTOR, 0);
            case QuantumPackets.FX_DILATION_ON, QuantumPackets.FX_DILATION_KEEP ->
                pulse(e, SuitModuleType.BEHAVIOR_PREDICTOR, (int) fx.b());
            case QuantumPackets.FX_DILATION_OFF -> pulse(e, SuitModuleType.BEHAVIOR_PREDICTOR, 0);
            case QuantumPackets.FX_VOLLEY -> {
                int ticks = 0;
                for (int i = 1; i < fx.points().length; i += 3) ticks = Math.max(ticks, Math.round(fx.points()[i]));
                if (ticks > 0) pulse(e, SuitModuleType.ENTANGLEMENT_RELAY, ticks + 3);
            }
        }
    }
}
