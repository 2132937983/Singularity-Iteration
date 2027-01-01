// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.render;

import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.item.tools.GunImpact;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import net.neoforged.bus.api.EventPriority;

/**
 * Client side of {@link GunImpact} (0.1.11.327, the demo choice "restrained at the hand, force at the target").
 *
 * <ul>
 *   <li><b>Hit-stop.</b> The struck mob is drawn where it was hit for 2 / 3 / 4 ticks (a kill 2 more) while the bolt head
 *   glows on it; the burst comes when it lets go. Only the look: the server moved it on already.</li>
 *   <li><b>Burst</b>, in layers: a white core, a glow over the area, a shockwave ring in the gun colour on the face hit
 *   (medium and heavy; two for heavy), sparks, chips of the block hit, a fading glow; a crack and a thud layered from
 *   vanilla sounds for medium and heavy.</li>
 *   <li><b>Stagger.</b> The mob rocks back along the bolt and settles; a heavy hit lifts it a little. No extra knockback.</li>
 *   <li><b>Kill.</b> The mob is flung along the bolt, shrinks and dissolves into motes of the gun colour.</li>
 *   <li><b>Shake.</b> A heavy impact shakes the view of players near it, less with distance; its shooter always feels a
 *   little. A heavy kill of the own shot holds the view for one frame. Scaled by the {@code recoil_camera} option.</li>
 *   <li><b>Scorch.</b> A heavy impact on a block leaves a dark mark that glows for a moment and fades in 8 s.</li>
 * </ul>
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class GunImpactClient {
    private GunImpactClient() {}

    // per tier: light, medium, heavy
    static final float[] PUSH = {0.05F, 0.10F, 0.16F}, TILT = {4F, 7F, 11F}, CORE = {0.10F, 0.15F, 0.22F}, AREA = {0.5F, 0.9F, 1.4F},
        RING = {0F, 0.6F, 1.05F};
    static final int[] SPARKS = {6, 12, 18}, CHIPS = {3, 6, 10};
    /** Heavy shake at the impact (degrees), and its reach (blocks); the shooter feels at least {@link #SHAKE_SHOOTER}. */
    static final float SHAKE = 1.4F, SHAKE_REACH = 28F, SHAKE_SHOOTER = 0.35F, SHAKE_SECONDS = 0.25F;
    static final int SCORCH_TICKS = 160, MAX_SCORCH = 48, MAX_BURSTS = 96;
    /** Ticks a kill takes to fling and dissolve after its hold. */
    static final int DISSOLVE = 9;

    private record Stop(int entity, double start, int hold, Vec3 pos, Vec3 dir, int tier, boolean kill, int color) { }
    private record Burst(GunImpact.Hit hit, double start, int hold, Vec3 normal) { }
    private record Scorch(Vec3 at, Vec3 normal, double start, float size) { }

    private static final Map<Integer, Stop> STOPS = ClientState.perLevel(new HashMap<>());
    /** 0.1.11.461: who a discharge runs through: when it struck (ticks), and for how long it shakes them. */
    private record Shock(double start, int life) { }
    private static final Map<Integer, Shock> SHOCKS = ClientState.perLevel(new HashMap<>());
    private static final List<Burst> BURSTS = ClientState.perLevel(new ArrayList<>());
    private static final List<Scorch> SCORCHES = ClientState.perLevel(new ArrayList<>());
    private static final Set<Integer> PUSHED = ClientState.perLevel(new HashSet<>());

    private static float shake;
    private static long shakeStart, freezeUntil;
    private static float frozenYaw, frozenPitch;
    private static int freezeColor;

    private static double now(float partial) {
        ClientLevel level = Minecraft.getInstance().level;
        return level == null ? 0 : level.getGameTime() + partial;
    }

    public static void play(GunImpact.Hit hit) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;
        double start = level.getGameTime();
        Vec3 dir = new Vec3(hit.dir());
        Direction face = hit.direction();
        Vec3 normal = face != null ? Vec3.atLowerCornerOf(face.getNormal()) : dir.scale(-1);
        int hold = 0;
        Entity victim = hit.victim() >= 0 ? level.getEntity(hit.victim()) : null;
        if (victim != null && victim != mc.player) {
            hold = GunImpact.hold(hit.tier(), hit.kill());
            STOPS.put(victim.getId(), new Stop(victim.getId(), start, hold, victim.position(), dir, hit.tier(), hit.kill(), hit.color()));
        }
        if (BURSTS.size() >= MAX_BURSTS) BURSTS.remove(0);
        BURSTS.add(new Burst(hit, start, hold, normal));
        // the sound at once (the user's choice: no sound delay); light hits keep the bolt's own hit sound
        if (hit.tier() >= GunImpact.MEDIUM) {
            boolean heavy = hit.tier() == GunImpact.HEAVY;
            Vec3 at = hit.at();
            level.playLocalSound(at.x, at.y, at.z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, heavy ? 0.8F : 0.45F,
                heavy ? 1.15F : 1.5F, false);
            level.playLocalSound(at.x, at.y, at.z, SoundEvents.WARDEN_ATTACK_IMPACT, SoundSource.PLAYERS, heavy ? 1.0F : 0.5F,
                (heavy ? 0.65F : 0.95F) - (hit.kill() ? 0.1F : 0F), false);
            if (heavy) level.playLocalSound(at.x, at.y, at.z, mio_icif_sounds.COMBAT_BLAST_SMALL.get(), SoundSource.PLAYERS, 0.5F, 1.15F, false);
        }
        if (hold == 0) release(level, hit, normal);
    }

    /** 0.1.11.461: only what the blow of a gun does to a body: the hit-stop, the stagger and the end of it. The turrets draw the rest themselves. */
    public static void strike(Entity victim, Vec3 dir, int tier, boolean kill, int color) {
        Minecraft mc = Minecraft.getInstance();
        if (victim == null || victim == mc.player || mc.level == null) return;
        Stop old = STOPS.get(victim.getId());
        if (old != null && old.kill) return;
        STOPS.put(victim.getId(), new Stop(victim.getId(), mc.level.getGameTime(), GunImpact.hold(tier, kill), victim.position(), dir, tier, kill, color));
    }

    /** 0.1.11.461: a current runs through the body: it twitches for {@code life} ticks. */
    public static void shock(Entity victim, int life) {
        Minecraft mc = Minecraft.getInstance();
        if (victim != mc.player && mc.level != null) SHOCKS.put(victim.getId(), new Shock(mc.level.getGameTime(), life));
    }

    /** The burst particles, the shake and the scorch, when the hit-stop lets go. */
    private static void release(ClientLevel level, GunImpact.Hit hit, Vec3 n) {
        Minecraft mc = Minecraft.getInstance();
        RandomSource r = level.random;
        int t = hit.tier();
        float k = 1 + 0.35F * t;
        Vec3 at = hit.at();
        int c = hit.color();
        Vector3f rgb = new Vector3f((c >> 16 & 255) / 255F, (c >> 8 & 255) / 255F, (c & 255) / 255F);
        for (int i = 0; i < SPARKS[t]; i++) {
            Vec3 v = n.scale(0.12 * k).add((r.nextDouble() - 0.5) * 0.45 * k, (r.nextDouble() - 0.3) * 0.4 * k, (r.nextDouble() - 0.5) * 0.45 * k);
            level.addParticle(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, v.x, v.y, v.z);
        }
        BlockState state = hit.block() > 0 ? Block.stateById(hit.block()) : null;
        for (int i = 0; i < CHIPS[t]; i++) {
            Vec3 v = n.scale(0.1 + 0.1 * r.nextDouble()).add((r.nextDouble() - 0.5) * 0.25, 0.1 + 0.15 * r.nextDouble(), (r.nextDouble() - 0.5) * 0.25);
            if (state != null && !state.isAir()) level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, state), at.x, at.y, at.z, v.x, v.y, v.z);
            else if (t > GunImpact.LIGHT) level.addParticle(ParticleTypes.CRIT, at.x, at.y, at.z, v.x * 2, v.y * 2, v.z * 2);
        }
        for (int i = 0; i < 3 + 2 * t; i++) {
            level.addParticle(new DustParticleOptions(rgb, 0.8F + 0.5F * t), at.x + (r.nextDouble() - 0.5) * 0.2, at.y + (r.nextDouble() - 0.5) * 0.2,
                at.z + (r.nextDouble() - 0.5) * 0.2, n.x * 0.02, 0.01, n.z * 0.02);
        }
        if (t == GunImpact.HEAVY) {
            if (hit.face() >= 0) {
                if (SCORCHES.size() >= MAX_SCORCH) SCORCHES.remove(0);
                SCORCHES.add(new Scorch(at.add(n.scale(0.012)), n, level.getGameTime(), 0.35F + 0.1F * r.nextFloat()));
                for (int i = 0; i < 4; i++) level.addParticle(ParticleTypes.WHITE_SMOKE, at.x, at.y, at.z, n.x * 0.03, 0.04, n.z * 0.03);
                for (int i = 0; i < 3; i++) level.addParticle(ParticleTypes.SMALL_FLAME, at.x, at.y, at.z,
                    (r.nextDouble() - 0.5) * 0.06 + n.x * 0.04, 0.03, (r.nextDouble() - 0.5) * 0.06 + n.z * 0.04);
            }
            if (mc.player != null) {
                float d = (float) Math.sqrt(mc.player.distanceToSqr(at));
                float a = SHAKE * Mth.clamp(1 - d / SHAKE_REACH, 0, 1) * (hit.kill() ? 1.3F : 1F);
                if (hit.shooter() == mc.player.getId()) a = Math.max(a, SHAKE_SHOOTER);
                a *= FcsClientConfig.recoilCamera();
                if (a > 0.02F) {
                    float t0 = (System.nanoTime() - shakeStart) / 1.0E9F;
                    float left = t0 < SHAKE_SECONDS ? shake * (1 - t0 / SHAKE_SECONDS) : 0;
                    shake = Math.min(3F, Math.max(left, a));
                    shakeStart = System.nanoTime();
                }
                // a heavy kill of the own shot holds the view one frame
                if (hit.kill() && hit.shooter() == mc.player.getId() && FcsClientConfig.recoilCamera() > 0) {
                    freezeUntil = System.nanoTime() + 50_000_000L;
                    frozenYaw = mc.player.getViewYRot(1F);
                    frozenPitch = mc.player.getViewXRot(1F);
                    freezeColor = c;
                }
            }
        }
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        long time = level.getGameTime();
        for (Burst b : BURSTS) if (b.hold > 0 && time - (long) b.start == b.hold) release(level, b.hit, b.normal);
        BURSTS.removeIf(b -> time - b.start > b.hold + 20);
        SCORCHES.removeIf(s -> time - s.start > SCORCH_TICKS);
        SHOCKS.values().removeIf(s -> time - s.start > s.life);
        RandomSource r = level.random;
        for (Iterator<Stop> it = STOPS.values().iterator(); it.hasNext(); ) {
            Stop s = it.next();
            double u = time - s.start - s.hold;
            if (u > (s.kill ? DISSOLVE + 6 : 12)) { it.remove(); continue; }
            if (!s.kill || u < 1 || u > DISSOLVE + 2) continue;
            Entity e = level.getEntity(s.entity);
            if (e == null) continue;
            // motes of the gun colour from the body as it dissolves
            AABB box = e.getBoundingBox().move(fling(s, u, e));
            int c = s.color;
            Vector3f rgb = new Vector3f((c >> 16 & 255) / 255F, (c >> 8 & 255) / 255F, (c & 255) / 255F);
            for (int i = 0; i < 5; i++) {
                double x = Mth.lerp(r.nextDouble(), box.minX, box.maxX), y = Mth.lerp(r.nextDouble(), box.minY, box.maxY), z = Mth.lerp(r.nextDouble(), box.minZ, box.maxZ);
                level.addParticle(new DustParticleOptions(rgb, 1.0F + r.nextFloat() * 0.6F), x, y, z, s.dir.x * 0.03, 0.04, s.dir.z * 0.03);
            }
            if (u % 2 == 0) level.addParticle(ParticleTypes.ELECTRIC_SPARK, e.getX(), e.getY(0.5), e.getZ(), s.dir.x * 0.1, 0.1, s.dir.z * 0.1);
        }
    }

    /** Where a killed mob is flung {@code u} ticks after its hold, from its body (blocks). */
    private static Vec3 fling(Stop s, double u, Entity e) {
        float f = ease((float) u / 7F);
        Vec3 h = horizontal(s.dir);
        return h.scale(0.15 + 0.85 * f).add(0, Math.sin(Mth.clamp(u / 8, 0, 1) * Math.PI) * 0.4, 0);
    }

    private static Vec3 horizontal(Vec3 dir) {
        Vec3 h = new Vec3(dir.x, 0, dir.z);
        return h.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 0) : h.normalize();
    }

    /** The axis about which a body tips over along {@code h}. 0.1.11.461: a blow from straight above has no such direction, and a zero axis would make the body vanish. */
    private static Axis over(Vec3 h) { return h.lengthSqr() < 1.0E-4 ? Axis.XP : Axis.of(new Vector3f((float) h.z, 0, (float) -h.x)); }

    private static float ease(float t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    // ---- the struck mob: hold, stagger, fling and dissolve

    // last, so that no listener cancels the render after the pose was pushed (Post would not come to pop it)
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onRenderPre(RenderLivingEvent.Pre<?, ?> event) {
        if (STOPS.isEmpty() && SHOCKS.isEmpty()) return;
        LivingEntity e = event.getEntity();
        Stop s = STOPS.get(e.getId());
        float partial = event.getPartialTick();
        Shock shock = SHOCKS.get(e.getId());
        float left = shock == null ? 0 : (float) (1 - (now(partial) - shock.start) / shock.life);
        if (left > 0 && !(s != null && s.kill && now(partial) - s.start - s.hold >= DISSOLVE)) {
            RandomSource r = RandomSource.create((long) Math.floor(now(partial) * 3) * 7919 + e.getId());
            PoseStack pose = event.getPoseStack();
            pose.pushPose();
            PUSHED.add(e.getId());
            pose.translate((r.nextFloat() - 0.5F) * 0.07F * left, 0, (r.nextFloat() - 0.5F) * 0.07F * left);
            pose.mulPose(Axis.ZP.rotationDegrees((r.nextFloat() - 0.5F) * 14 * left));
            pose.mulPose(Axis.XP.rotationDegrees((r.nextFloat() - 0.5F) * 10 * left));
        }
        if (s == null) return;
        double t = now(partial) - s.start;
        if (t < 0) return;
        double u = t - s.hold;
        if (s.kill && u >= DISSOLVE) { event.setCanceled(true); return; }
        PoseStack pose = event.getPoseStack();
        if (PUSHED.add(e.getId())) pose.pushPose();
        Vec3 drawn = e.getPosition(partial);
        // hold: drawn where it was struck; then it eases into place over 3 ticks
        Vec3 back = s.pos.subtract(drawn).scale(u < 0 ? 1 : Math.max(0, 1 - u / 3));
        pose.translate(back.x, back.y, back.z);
        if (u < 0) return;
        Vec3 h = horizontal(s.dir);
        if (s.kill) {
            Vec3 f = fling(s, u, e);
            pose.translate(f.x, f.y, f.z);
            float shrink = 1 - 0.8F * ease((float) u / DISSOLVE);
            float half = e.getBbHeight() / 2;
            pose.translate(0, half, 0);
            pose.mulPose(over(h).rotationDegrees(40F * ease((float) u / 6F)));
            pose.scale(shrink, shrink, shrink);
            pose.translate(0, -half, 0);
            return;
        }
        // stagger: quick rock back along the bolt, slow settle
        float env = (float) (u < 1.2 ? u / 1.2 : Math.exp(-(u - 1.2) / 4.4));
        Vec3 push = h.scale(PUSH[s.tier] * env);
        double lift = s.tier == GunImpact.HEAVY ? Math.sin(Mth.clamp(u / 8, 0, 1) * Math.PI) * 0.12 : 0;
        pose.translate(push.x, lift, push.z);
        pose.mulPose(over(h).rotationDegrees(TILT[s.tier] * env));
    }

    @SubscribeEvent
    static void onRenderPost(RenderLivingEvent.Post<?, ?> event) {
        if (PUSHED.remove(event.getEntity().getId())) event.getPoseStack().popPose();
    }

    // ---- the view: shake and the one-frame hold

    @SubscribeEvent
    static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        long nanos = System.nanoTime();
        if (nanos < freezeUntil) {
            event.setYaw(frozenYaw);
            event.setPitch(frozenPitch);
            return;
        }
        if (shake <= 0) return;
        float t = (nanos - shakeStart) / 1.0E9F;
        if (t >= SHAKE_SECONDS) { shake = 0; return; }
        float a = shake * (1 - t / SHAKE_SECONDS);
        long frame = (nanos - shakeStart) / 16_700_000L;
        RandomSource r = RandomSource.create(shakeStart + frame * 31);
        event.setYaw(event.getYaw() + (r.nextFloat() - 0.5F) * 2 * a);
        event.setPitch(event.getPitch() + (r.nextFloat() - 0.5F) * 2 * a);
        event.setRoll(event.getRoll() + (r.nextFloat() - 0.5F) * a);
    }

    @SubscribeEvent
    static void layers(RegisterGuiLayersEvent event) {
        event.registerBelow(VanillaGuiLayers.CROSSHAIR, ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "gun_impact_frame"),
            GunImpactClient::frame);
    }

    /** The held frame: a faint wash of the gun colour. */
    private static void frame(GuiGraphics g, DeltaTracker delta) {
        if (System.nanoTime() >= freezeUntil) return;
        g.fill(0, 0, g.guiWidth(), g.guiHeight(), 0x22000000 | freezeColor);
    }

    // ---- the burst and the scorch marks in the world

    @SubscribeEvent
    static void onRenderLevel(WorldFxEvent event) {
        if (BURSTS.isEmpty() && SCORCHES.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double time = now(partial);
        Vec3 cam = event.getCamera().getPosition();
        Matrix4f m = event.getPoseStack().last().pose();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        if (!SCORCHES.isEmpty()) {
            VertexConsumer flat = SiFxBuffers.flat(buffers);
            for (Scorch s : SCORCHES) {
                float age = (float) (time - s.start);
                float a = age < SCORCH_TICKS - 40 ? 1 : Mth.clamp((SCORCH_TICKS - age) / 40F, 0, 1);
                disc(flat, m, s.at.subtract(cam), s.normal, s.size, 0, 0, 0, (int) (200 * a), 0);
            }
            SiFxBuffers.endFlat(buffers);
        }
        VertexConsumer vc = SiFxBuffers.beam(buffers);
        Vector3f left = new Vector3f(event.getCamera().getLeftVector()), up = new Vector3f(event.getCamera().getUpVector());
        float scale = FcsClientConfig.flashScale();
        for (Scorch s : SCORCHES) {
            float age = (float) (time - s.start);
            if (age < 14) disc(vc, m, s.at.subtract(cam), s.normal, s.size * 0.6F, 255, 138, 48, (int) (200 * (1 - age / 14)), 0);
        }
        for (Burst b : BURSTS) {
            GunImpact.Hit hit = b.hit;
            int t = hit.tier(), c = hit.color(), cr = c >> 16 & 255, cg = c >> 8 & 255, cb = c & 255;
            float k = 1 + 0.35F * t;
            Vec3 at = hit.at().subtract(cam);
            double since = time - b.start;
            if (since < b.hold) {
                // the bolt head pinned on the mob, pulsing
                float pl = 0.8F + 0.2F * Mth.sin((float) since * 4.5F);
                billboard(vc, m, at, left, up, CORE[t] * k * 0.8F, cr, cg, cb, (int) (230 * pl * scale));
                billboard(vc, m, at, left, up, CORE[t] * 0.35F, 255, 255, 255, (int) (255 * scale));
                continue;
            }
            float dt = (float) (since - b.hold) / 20F;   // seconds after it let go
            if (dt < 0.035F) billboard(vc, m, at, left, up, CORE[t] * 1.6F, 255, 255, 255, (int) (255 * scale));
            if (dt < 0.22F) billboard(vc, m, at, left, up, AREA[t], cr, cg, cb, (int) ((t == 0 ? 50 : 90) * (1 - dt / 0.22F) * scale));
            if (t > GunImpact.LIGHT) for (int j = 0; j < (t == GunImpact.HEAVY ? 2 : 1); j++) {
                float q = (dt - 0.02F - j * 0.05F) / 0.3F;
                if (q < 0 || q > 1) continue;
                float rad = 0.08F + RING[t] * ease(q * 1.4F);
                ring(vc, m, at.add(b.normal.scale(0.02)), b.normal, rad, rad * (0.12F + 0.1F * t) * (1 - q) + 0.02F, cr, cg, cb,
                    (int) (240 * (1 - q) * (j == 0 ? 1 : 0.6F) * scale));
            }
            if (dt < 0.6F) billboard(vc, m, at, left, up, CORE[t] * k, cr, cg, cb, (int) (140 * (1 - dt / 0.6F) * scale));
        }
        SiFxBuffers.endBeam(buffers);
    }

    private static void billboard(VertexConsumer vc, Matrix4f m, Vec3 c, Vector3f l, Vector3f u, float w, int r, int g, int b, int a) {
        if (a <= 2) return;
        int n = 12;
        for (int i = 0; i < n; i++) {
            float a0 = i * Mth.TWO_PI / n, a1 = (i + 1) * Mth.TWO_PI / n;
            float c0 = Mth.cos(a0) * w, s0 = Mth.sin(a0) * w, c1 = Mth.cos(a1) * w, s1 = Mth.sin(a1) * w;
            vc.addVertex(m, (float) c.x, (float) c.y, (float) c.z).setColor(r, g, b, a);
            vc.addVertex(m, (float) c.x + l.x * c0 + u.x * s0, (float) c.y + l.y * c0 + u.y * s0, (float) c.z + l.z * c0 + u.z * s0).setColor(r, g, b, 0);
            vc.addVertex(m, (float) c.x + l.x * c1 + u.x * s1, (float) c.y + l.y * c1 + u.y * s1, (float) c.z + l.z * c1 + u.z * s1).setColor(r, g, b, 0);
            vc.addVertex(m, (float) c.x, (float) c.y, (float) c.z).setColor(r, g, b, a);
        }
    }

    /** Two unit vectors across the plane of normal {@code n}. */
    private static Vec3[] plane(Vec3 n) {
        Vec3 ref = Math.abs(n.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 a = n.cross(ref).normalize();
        return new Vec3[] {a, n.cross(a).normalize()};
    }

    /** A disc on the plane of {@code n}: alpha {@code a} at the centre, {@code edge} at the rim. */
    private static void disc(VertexConsumer vc, Matrix4f m, Vec3 c, Vec3 n, float w, int r, int g, int b, int a, int edge) {
        if (a <= 2) return;
        Vec3[] p = plane(n);
        int seg = 16;
        for (int i = 0; i < seg; i++) {
            double a0 = i * Math.PI * 2 / seg, a1 = (i + 1) * Math.PI * 2 / seg;
            Vec3 e0 = c.add(p[0].scale(Math.cos(a0) * w)).add(p[1].scale(Math.sin(a0) * w));
            Vec3 e1 = c.add(p[0].scale(Math.cos(a1) * w)).add(p[1].scale(Math.sin(a1) * w));
            vc.addVertex(m, (float) c.x, (float) c.y, (float) c.z).setColor(r, g, b, a);
            vc.addVertex(m, (float) e0.x, (float) e0.y, (float) e0.z).setColor(r, g, b, edge);
            vc.addVertex(m, (float) e1.x, (float) e1.y, (float) e1.z).setColor(r, g, b, edge);
            vc.addVertex(m, (float) c.x, (float) c.y, (float) c.z).setColor(r, g, b, a);
        }
    }

    /** A ring on the plane of {@code n}, of radius {@code rad} and width {@code w}, soft on both edges. */
    private static void ring(VertexConsumer vc, Matrix4f m, Vec3 c, Vec3 n, float rad, float w, int r, int g, int b, int a) {
        if (a <= 2) return;
        Vec3[] p = plane(n);
        int seg = 28;
        for (int i = 0; i < seg; i++) {
            double a0 = i * Math.PI * 2 / seg, a1 = (i + 1) * Math.PI * 2 / seg;
            Vec3 d0 = p[0].scale(Math.cos(a0)).add(p[1].scale(Math.sin(a0))), d1 = p[0].scale(Math.cos(a1)).add(p[1].scale(Math.sin(a1)));
            for (int side = -1; side <= 1; side += 2) {
                Vec3 i0 = c.add(d0.scale(rad)), i1 = c.add(d1.scale(rad));
                Vec3 o0 = c.add(d0.scale(rad + side * w)), o1 = c.add(d1.scale(rad + side * w));
                vc.addVertex(m, (float) i0.x, (float) i0.y, (float) i0.z).setColor(r, g, b, a);
                vc.addVertex(m, (float) o0.x, (float) o0.y, (float) o0.z).setColor(r, g, b, 0);
                vc.addVertex(m, (float) o1.x, (float) o1.y, (float) o1.z).setColor(r, g, b, 0);
                vc.addVertex(m, (float) i1.x, (float) i1.y, (float) i1.z).setColor(r, g, b, a);
            }
        }
    }
}
