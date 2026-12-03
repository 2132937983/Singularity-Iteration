// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.armory.WingmanImpact;
import com.miophas.singularity_iteration.common.armory.WingmanStrikes;
import com.miophas.singularity_iteration.common.client.render.PhaseFx;
import com.miophas.singularity_iteration.common.client.render.SiFxBuffers;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.suit.PhaseRules;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

/**
 * 0.1.11.302 (Wingman combat batch 1, the feel): the client side of {@link WingmanImpact} and the cues before a blow.
 *
 * <ul>
 *   <li><b>Hit-stop.</b> A melee blow that lands holds the Wingman's pose for 2 to 6 ticks ({@link WingmanEntity#hitStop}) and
 *       shakes its target along the blow.</li>
 *   <li><b>Flashes.</b> A cut flashes in the colour of the weapon; a heavy blow flashes wider; the dive slam throws a ring along
 *       the ground; a shot that hits sparks; a kill bursts on the body with a ring round it.</li>
 *   <li><b>Wind-up.</b> Before a cut the blade gathers light where its arc will start (a heavy blow longer, with a ring
 *       closing on it); while a Wingman climbs for a dive slam and falls, a warning ring lies round its target.</li>
 *   <li><b>Tones (the owner only).</b> A shot of one's own Wingman that hits ticks; a kill rings; its squad card flashes.</li>
 * </ul>
 * Client option {@code suit_visuals.wingman_fx}; flashes follow the reduced-flashes option.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class WingmanImpactFx {
    private WingmanImpactFx() {}

    private record Flash(Vec3 at, byte kind, float[] rgb, float start) { }

    private record Shake(float start, float length, Vec3 dir, float amplitude) { }

    private static final List<Flash> FLASHES = new ArrayList<>();
    private static final Int2ObjectOpenHashMap<Shake> SHAKES = new Int2ObjectOpenHashMap<>();
    private static int ticks, lastShotTone = -100;

    /** Ticks each kind of flash lasts. */
    static int life(byte kind) {
        return switch (kind) {
            case WingmanImpact.SHOT -> 3;
            case WingmanImpact.STRIKE -> 5;
            case WingmanImpact.HEAVY -> 7;
            default -> 9;
        };
    }

    /** The blocks a target shakes by (at the start of the shake). */
    static float amplitude(byte kind) {
        return switch (kind) {
            case WingmanImpact.SHOT -> 0.04F;
            case WingmanImpact.STRIKE -> 0.05F;
            case WingmanImpact.HEAVY -> 0.08F;
            case WingmanImpact.SLAM -> 0.1F;
            default -> 0F;
        };
    }

    public static void accept(WingmanImpact.Packet p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Entity e = mc.level.getEntity(p.wingman());
        WingmanEntity w = e instanceof WingmanEntity we ? we : null;
        if (w != null && p.stop() > 0) w.hitStop(p.stop());
        Entity victim = p.victim() >= 0 ? mc.level.getEntity(p.victim()) : null;
        float amp = amplitude(p.kind());
        if (victim != null && amp > 0) {
            Vec3 d = w == null ? Vec3.ZERO : victim.position().subtract(w.position()).multiply(1, 0, 1);
            d = d.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : d.normalize();
            SHAKES.put(victim.getId(), new Shake(ticks, Math.max(2, p.stop()) + 2, d, amp));
        }
        if (FcsClientConfig.wingmanFx()) {
            float[] rgb = switch (p.kind()) {
                case WingmanImpact.SHOT -> new float[]{1.0F, 0.85F, 0.5F};
                case WingmanImpact.KILL -> w != null ? WingmanFx.modeColour(w.mode()) : PhaseRules.CYAN;
                default -> w != null ? java.util.Arrays.copyOf(WingmanFx.slashPalette(w), 3) : PhaseRules.CYAN;
            };
            FLASHES.add(new Flash(p.at(), p.kind(), rgb, ticks));
            if (FLASHES.size() > 64) FLASHES.remove(0);
        }
        if (!mine(p.wingman())) return;
        if (p.kind() == WingmanImpact.SHOT && ticks - lastShotTone >= 3) {
            lastShotTone = ticks;
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ARROW_HIT_PLAYER, 1.35F, 0.22F));
        } else if (p.kind() == WingmanImpact.KILL) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ARROW_HIT_PLAYER, 0.7F, 0.45F));
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_CLUSTER_BREAK, 1.3F, 0.55F));
            SquadHud.onKill(p.wingman());
        }
    }

    /** True when the Wingman with this entity id is in the local player's squad. */
    private static boolean mine(int entityId) {
        for (var u : SquadClient.units()) if (u.entityId() == entityId) return true;
        return false;
    }

    public static void tick(Minecraft mc) {
        if (mc.level == null) { FLASHES.clear(); SHAKES.clear(); return; }
        ticks++;
        FLASHES.removeIf(f -> ticks - f.start() > life(f.kind()));
        SHAKES.int2ObjectEntrySet().removeIf(en -> ticks - en.getValue().start() > en.getValue().length());
    }

    // ---- the target's shake

    /** The offset of a shaking target now (blocks), or null. */
    @org.jetbrains.annotations.Nullable
    static Vec3 shake(int entityId, float partial) {
        Shake s = SHAKES.get(entityId);
        if (s == null) return null;
        float age = ticks + partial - s.start();
        if (age < 0 || age >= s.length()) return null;
        float sign = ((int) (age * 3) & 1) == 0 ? 1 : -1;
        return s.dir().scale(s.amplitude() * (1 - age / s.length()) * sign);
    }

    @SubscribeEvent
    static void onRenderPre(RenderLivingEvent.Pre<?, ?> event) {
        Vec3 o = shake(event.getEntity().getId(), event.getPartialTick());
        if (o != null) event.getPoseStack().translate(o.x, o.y, o.z);
    }

    @SubscribeEvent
    static void onRenderPost(RenderLivingEvent.Post<?, ?> event) {
        Vec3 o = shake(event.getEntity().getId(), event.getPartialTick());
        if (o != null) event.getPoseStack().translate(-o.x, -o.y, -o.z);
    }

    // ---- light

    /** Render pass (after the particles, with {@link WingmanFx}). */
    public static void render(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !FcsClientConfig.wingmanFx()) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float now = ticks + partial, flash = FcsClientConfig.flashScale();
        Vec3 cam = event.getCamera().getPosition();
        var buffers = mc.renderBuffers().bufferSource();
        VertexConsumer vc = SiFxBuffers.glow(buffers);
        for (Flash f : FLASHES) flash(vc, f, now - f.start(), cam, flash);
        for (WingmanEntity w : WingmanFx.near(mc)) {
            if (!w.isAlive()) continue;
            cues(vc, w, partial, cam, flash);
        }
        SiFxBuffers.endGlow(buffers);
    }

    private static final Vec3 UP = new Vec3(0, 1, 0);

    private static void flash(VertexConsumer vc, Flash f, float age, Vec3 cam, float scale) {
        float k = Mth.clamp(age / life(f.kind()), 0, 1), fade = (1 - k) * scale;
        if (fade <= 0.01F) return;
        Vec3 at = f.at().subtract(cam), view = at.lengthSqr() < 1.0E-6 ? UP : at;
        switch (f.kind()) {
            case WingmanImpact.SHOT -> {
                PhaseFx.blob(vc, at, 0.3F * (1 - k * 0.5F), f.rgb(), fade);
                PhaseFx.ring(vc, at, view, 0.12F + 0.35F * k, 0.03F, f.rgb(), fade);
            }
            case WingmanImpact.STRIKE -> {
                PhaseFx.blob(vc, at, 0.38F * (1 - k), f.rgb(), fade);
                PhaseFx.ring(vc, at, view, 0.2F + 0.6F * k, 0.04F, f.rgb(), fade);
            }
            case WingmanImpact.HEAVY -> {
                PhaseFx.blob(vc, at, 0.6F * (1 - k), f.rgb(), fade);
                PhaseFx.ring(vc, at, view, 0.25F + 1.0F * k, 0.06F, f.rgb(), fade);
            }
            case WingmanImpact.SLAM -> {
                PhaseFx.blob(vc, at, 0.75F * (1 - k), f.rgb(), fade);
                Vec3 ground = at.add(0, -0.9, 0);
                PhaseFx.ring(vc, ground, UP, 0.5F + 2.8F * k, 0.08F, f.rgb(), fade);
                PhaseFx.ring(vc, ground, UP, 0.3F + 1.6F * k, 0.05F, PhaseRules.WHITE, fade * 0.7F);
            }
            case WingmanImpact.KILL -> {
                PhaseFx.blob(vc, at, 0.9F * (1 - k * 0.7F), f.rgb(), fade);
                PhaseFx.ring(vc, at, view, 0.3F + 1.4F * k, 0.05F, PhaseRules.WHITE, fade);
                PhaseFx.ring(vc, at.add(0, -0.4, 0), UP, 0.4F + 1.2F * k, 0.06F, f.rgb(), fade);
            }
            default -> { }
        }
    }

    /** The cues before a blow: the blade gathering light, the warning ring of a dive slam. */
    private static void cues(VertexConsumer vc, WingmanEntity w, float partial, Vec3 cam, float scale) {
        WingmanStrikes.Action a = w.action();
        float since = w.sinceAction(partial);
        if (since < 0 || since >= a.length) return;
        if (a == WingmanStrikes.Action.SLAM_RISE || a == WingmanStrikes.Action.SLAM_FALL) {
            Entity t = w.lockedTargetId() >= 0 ? w.level().getEntity(w.lockedTargetId()) : null;
            if (!(t instanceof LivingEntity target) || !target.isAlive()) return;
            Vec3 feet = target.getPosition(partial).add(0, 0.05, 0).subtract(cam);
            float[] rgb = WingmanFx.modeColour(w.mode());
            float pulse = 0.65F + 0.35F * Mth.sin((w.tickCount + partial) * 1.2F);
            float closing = (since * 0.12F) % 1F;
            PhaseFx.ring(vc, feet, UP, 3.0F, 0.05F, rgb, 0.8F * pulse * scale);
            PhaseFx.ring(vc, feet, UP, 3.0F * (1 - closing), 0.04F, rgb, 0.6F * scale);
            PhaseFx.ring(vc, feet, UP, 0.5F, 0.05F, PhaseRules.WHITE, 0.6F * pulse * scale);
            return;
        }
        float charge = WingmanStrikes.charge(a, since);
        if (Float.isNaN(charge)) return;
        boolean heavy = a == WingmanStrikes.Action.HEAVY;
        double yaw = Math.toRadians(Mth.lerp(partial, w.yBodyRotO, w.yBodyRot));
        Vec3 fwd = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)), right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        Vec3 centre = w.getPosition(partial).add(0, 1.15, 0);
        int arc = WingmanStrikes.arc(a);
        Vec3 start = arc == 2 ? centre.add(0, 1.0, 0).add(fwd.scale(0.25))   // the cleave starts overhead
            : centre.add(right.scale(arc == 1 ? -1.5 : 1.5)).add(fwd.scale(0.2));
        start = start.subtract(cam);
        float[] pal = WingmanFx.slashPalette(w);
        float[] rgb = {pal[0], pal[1], pal[2]};
        float r = heavy ? 0.12F + 0.3F * charge : 0.08F + 0.18F * charge;
        PhaseFx.blob(vc, start, r, rgb, (0.4F + 0.6F * charge) * scale);
        if (heavy) PhaseFx.ring(vc, start, start, 0.9F * (1 - charge) + 0.15F, 0.035F, rgb, 0.8F * charge * scale);
    }
}
