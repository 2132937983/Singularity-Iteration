// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.google.gson.JsonParser;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.suit.flight.Flyers;
import com.miophas.singularity_iteration.common.client.suit.flight.ThrustLight;
import com.miophas.singularity_iteration.common.suit.FlightVisual;
import com.miophas.singularity_iteration.common.suit.QuantumNozzles;
import com.miophas.singularity_iteration.common.suit.SuitAnimation;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.mojang.blaze3d.vertex.PoseStack;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.io.Reader;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.125 (E2): how a quantum suit flies, as it is seen: a {@link FlightVisual} state machine per flyer (stowed, hover, maneuver, high speed) over the clips in
 * {@code animations/quantum_armor.animation.json}. The pods swing out at the sound barrier; where they are is where the main nozzles push ({@link #podOpening}). The light of the
 * nozzles themselves sets out from here ({@link #flames}). 0.1.11.469: what the suit is made of is drawn elsewhere ({@code client.armament}).
 */
public final class QuantumFlight {
    private QuantumFlight() {}

    private static final ResourceLocation ANIMATIONS = ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "animations/quantum_armor.animation.json");
    @Nullable private static Map<String, SuitAnimation.Clip> clips;
    private static final Int2ObjectOpenHashMap<FlightVisual> STATES = ClientState.perLevel(new Int2ObjectOpenHashMap<>());

    static { ClientState.onReload(() -> clips = null); }

    private static Map<String, SuitAnimation.Clip> clips() {
        if (clips != null) return clips;
        try (Reader reader = Minecraft.getInstance().getResourceManager().openAsReader(ANIMATIONS)) {
            clips = SuitAnimation.parse(JsonParser.parseReader(reader).getAsJsonObject());
        } catch (Exception e) {
            Singularity_Iteration.LOGGER.warn("Cannot load quantum armor animations {}", ANIMATIONS, e);
            clips = Map.of();
        }
        return clips;
    }

    /** The flyer's state, brought up to now; null for anything but a player in a quantum chestplate. */
    @Nullable
    private static FlightVisual state(@Nullable LivingEntity e, float partial) {
        if (!(e instanceof Player p) || !SuitModules.isQuantumPiece(p.getItemBySlot(EquipmentSlot.CHEST))) return null;
        FlightVisual s = STATES.computeIfAbsent(p.getId(), k -> new FlightVisual());
        boolean flying = Flyers.inManeuver(p) && FcsClientConfig.suitGimmicks();
        float throttle = flying ? Flyers.throttleOf(p, partial) : 0;
        boolean pods = NozzleDraw.variant(e) != QuantumNozzles.Variant.GRAVITON;
        s.update(FlightVisual.mode(flying, throttle, flying && Flyers.supersonic(p), pods), now(e, partial));
        if (STATES.size() > 256) STATES.clear();
        return s;
    }

    private static double now(LivingEntity e, float partial) { return (e.tickCount + partial) / 20.0; }

    /**
     * How far the pods are out, 0..1: their x rotation in the clips over {@link QuantumNozzles#POD_ANGLE} (0.1.11.125, E2:
     * from the animation; it was the full-burn throttle). The main nozzles ({@link QuantumNozzles#chest}) follow it.
     */
    public static float podOpening(LivingEntity e, float partial) {
        FlightVisual s = state(e, partial);
        if (s == null || !FcsClientConfig.suitGimmicks() || NozzleDraw.variant(e) == QuantumNozzles.Variant.GRAVITON) return 0;
        return Mth.clamp(s.sample(clips(), "module_mach_pod_left", "rotation", now(e, partial))[0] / QuantumNozzles.POD_ANGLE, 0, 1);
    }

    /**
     * 0.1.11.126 (E3): how much the flyer hovers, 0..1: the hover clip's boot-strip glow, which the flight state machine
     * crossfades in and out.
     */
    public static float hoverWeight(LivingEntity e, float partial) {
        FlightVisual s = state(e, partial);
        if (s == null || s.mode() != FlightVisual.Mode.HOVER && !s.posed(now(e, partial), clips())) return 0F;
        return Mth.clamp(s.sample(clips(), "module_flight_boots_left_glow", "scale", now(e, partial))[1], 0, 1);
    }

    /** The light of the nozzles of {@code entity}, whose body is drawn now ({@link SuitGlowLayer}). */
    static void flames(HumanoidModel<?> model, PoseStack pose, LivingEntity entity, float partial) {
        if (!(entity instanceof Player p) || !SuitModules.isQuantumPiece(p.getItemBySlot(EquipmentSlot.CHEST))) return;
        if (!Flyers.inManeuver(p)) {
            ThrustLight.quantum(p, model, pose, partial);
            return;
        }
        if (!FcsClientConfig.motionFx() && !FcsClientConfig.suitGlow()) return;
        var nozzles = NozzleDraw.worn(p, partial);
        float[] powers = Flyers.nozzleOutput(p, nozzles, partial);
        if (powers != null) ThrustLight.maneuver(p, model, pose, nozzles, powers);
    }
}
