// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.armory.WingmanTumble;
import com.miophas.singularity_iteration.common.armory.WingmanGunnery;
import com.miophas.singularity_iteration.common.armory.WingmanAnimation;
import com.miophas.singularity_iteration.common.client.render.WorldFxEvent;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.armory.WingmanImpact;
import com.miophas.singularity_iteration.common.armory.WingmanStrikes;
import com.miophas.singularity_iteration.common.client.render.FxDraw;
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
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import org.joml.Quaternionf;
import com.miophas.singularity_iteration.common.armory.WingmanTension;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import java.util.Arrays;
import net.minecraft.core.particles.DustParticleOptions;

/**
 * 0.1.11.302 (Wingman combat batch 1, the feel): the client side of {@link WingmanImpact} and the cues before a blow.
 *
 * <ul>
 *   <li><b>Hit-stop.</b> A melee blow that lands holds the Wingman's pose for 2 to 6 ticks ({@link WingmanAnimation#hitStop}) and
 *       shakes its target along the blow.</li>
 *   <li><b>Flashes.</b> A cut flashes in the colour of the weapon; a heavy blow flashes wider; the dive slam throws a ring along
 *       the ground; a shot that hits sparks; a kill bursts on the body with a ring round it.</li>
 *   <li><b>Strikes.</b> 0.1.11.428: what a cut, a heavy blow and a slam leave is {@link WingmanStrikeFx}'s; the flashes here are for
 *       the rest.</li>
 *   <li><b>Wind-up.</b> While a Wingman climbs for a dive slam and falls, a warning ring lies round its target.</li>
 *   <li><b>Tones (the owner only).</b> A shot of one's own Wingman that hits ticks; a kill rings; its squad card flashes.</li>
 * </ul>
 * Client option {@code suit_visuals.wingman_fx}; flashes follow the reduced-flashes option.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class WingmanImpactFx {
    private WingmanImpactFx() {}

    private record Flash(Vec3 at, byte kind, float[] rgb, float start) { }

    private record Shake(float start, float length, Vec3 dir, float amplitude) { }

    private static final List<Flash> FLASHES = ClientState.perLevel(new ArrayList<>());
    private static final Int2ObjectOpenHashMap<Shake> SHAKES = ClientState.perLevel(new Int2ObjectOpenHashMap<>());
    /** 0.1.11.303: staggered mobs, the tick their stagger began and its length. */
    private static final Int2ObjectOpenHashMap<float[]> STAGGERS = ClientState.perLevel(new Int2ObjectOpenHashMap<>());
    /** 0.1.11.318 (T1): finisher targets gathering (by target: the tick it began, its length), and the Wingmen whose blade glows. */
    private static final Int2ObjectOpenHashMap<float[]> GATHERS = ClientState.perLevel(new Int2ObjectOpenHashMap<>());
    private static final Int2ObjectOpenHashMap<float[]> GLINTS = ClientState.perLevel(new Int2ObjectOpenHashMap<>());
    /** 0.1.11.432: the wear of a stance, moving {@code from} one value {@code to} the next since {@code at}; whole: broken. */
    private record Stance(float from, float to, int at) {
        boolean broken() { return to >= 1; }

        float now(float time) { return Mth.lerp(Mth.clamp((time - at) / 4, 0, 1), from, to); }

        /** Ticks it is shown: while it is broken, or till a little after the wear begins to go. */
        int life() { return broken() ? 40 : 100; }
    }

    private static final Int2ObjectOpenHashMap<Stance> STANCES = ClientState.perLevel(new Int2ObjectOpenHashMap<>());
    /** 0.1.11.430: the thrown bodies, and the death time of a dead one while it is drawn (its own fall onto its side is left out). */
    private static final Int2ObjectOpenHashMap<WingmanTumble> TUMBLES = ClientState.perLevel(new Int2ObjectOpenHashMap<>());
    /** A thrown body's blow on a wall or the ground, shown when the drawn body, which lags {@link #BEHIND} ticks, is there. */
    private record Crash(int body, Vec3 at, boolean wall, boolean driven, int when) { }

    private static final int BEHIND = 4;
    private static final List<Crash> CRASHES = ClientState.perLevel(new ArrayList<>());
    private static LivingEntity dying;
    private static int dyingFor, hurtFor;
    private static int ticks, lastShotTone = -100, lastComboTone = -100, lastKillTone = -100, killStreak;
    /** 0.1.11.309 (audit U8): ticks between two kill tones; kills closer than the streak gap are a streak; its pitch steps. */
    static final int KILL_TONE_GAP = 3, KILL_STREAK_GAP = 40, KILL_STREAK_STEPS = 6;

    /** Ticks each kind of flash lasts. */
    static int life(byte kind) {
        return switch (kind) {
            case WingmanImpact.SHOT -> 3;
            case WingmanImpact.STRIKE -> 5;
            case WingmanImpact.HEAVY, WingmanImpact.COMBO -> 7;
            case WingmanImpact.FINISH -> 16;
            case WingmanImpact.SHIELD_BREAK -> 8;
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
            case WingmanImpact.FINISH -> 0.16F;
            default -> 0F;
        };
    }

    public static void accept(WingmanImpact.Packet p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Entity e = mc.level.getEntity(p.wingman());
        WingmanEntity w = e instanceof WingmanEntity we ? we : null;
        // 0.1.11.304 (batch 3): the owner's own Wingman was hit, calls for help, or is shot down (the squad card shows it)
        if (p.kind() == WingmanImpact.HURT || p.kind() == WingmanImpact.HELP) {
            SquadHud.onHurt(p.wingman(), (p.stop() & 0xFF) / 100F);
            if (p.kind() == WingmanImpact.HELP) {
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BIT.value(), 0.75F, 0.7F));
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BIT.value(), 0.6F, 0.55F));
            }
            return;
        }
        if (p.kind() == WingmanImpact.DOWN) {
            SquadHud.onHurt(p.wingman(), 0F);
            if (mine(p.wingman())) {
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ITEM_BREAK, 0.6F, 0.7F));
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BASS.value(), 0.5F, 0.8F));
            }
            return;
        }
        // 0.1.11.318 (T1): the gathering before a squad finisher: the gold ring on the target, the Wingman's blade lights up
        if (p.kind() == WingmanImpact.GATHER) {
            float[] g = {ticks, Math.max(1, p.stop() & 0xFF)};
            if (p.victim() >= 0) GATHERS.put(p.victim(), g);
            GLINTS.put(p.wingman(), g);
            return;
        }
        // 0.1.11.318 (T3): a Wingman's shield breaks: cyan shards and a flash (the server plays the sound)
        if (p.kind() == WingmanImpact.SHIELD_BREAK) {
            var r = mc.level.getRandom();
            var shard = new DustParticleOptions(new org.joml.Vector3f(0.35F, 0.9F, 1.0F), 0.9F);
            for (int i = 0; i < 18; i++)
                mc.level.addParticle(shard, p.x() + r.nextGaussian() * 0.3, p.y() + r.nextGaussian() * 0.4, p.z() + r.nextGaussian() * 0.3,
                    r.nextGaussian() * 0.25, r.nextDouble() * 0.2, r.nextGaussian() * 0.25);
            if (FcsClientConfig.wingmanFx()) FLASHES.add(new Flash(p.at(), p.kind(), PhaseRules.CYAN, ticks));
            return;
        }
        // 0.1.11.430: a thrown body tumbles; it strikes a wall or the ground
        if (p.kind() == WingmanImpact.THROWN) {
            if (p.victim() >= 0 && mc.level.getEntity(p.victim()) instanceof LivingEntity body) {
                WingmanTumble t = new WingmanTumble(p.at(), p.stop(), body.getBbHeight() > body.getBbWidth() * 1.2F), last = TUMBLES.get(p.victim());
                TUMBLES.put(p.victim(), last == null ? t : t.from(last));
            }
            return;
        }
        // 0.1.11.432: how far a boss's stance is worn; it breaks
        if (p.kind() == WingmanImpact.STANCE) {
            if (p.victim() < 0) return;
            Stance last = STANCES.get(p.victim());
            STANCES.put(p.victim(), new Stance(last == null || last.broken() ? 0 : last.now(ticks), p.stop() / 100F, ticks));
            Entity body = mc.level.getEntity(p.victim());
            if (p.stop() >= 100 && body != null) {
                BladeShake.add(p.at(), 1.6F, 9);
                WingmanStrikeFx.bodyStrikes(mc.level, body, p.at(), false, true);
            }
            return;
        }
        if (p.kind() == WingmanImpact.WALL || p.kind() == WingmanImpact.GROUND) {
            if (p.victim() >= 0) CRASHES.add(new Crash(p.victim(), p.at(), p.kind() == WingmanImpact.WALL, p.stop() > 0, ticks + BEHIND));
            return;
        }
        if (mine(p.wingman())) heat(p.kind());   // 0.1.11.318 (T6)
        // 0.1.11.317 (T2): only your own Wingman's slam, or one that lands within SHAKE_NEAR blocks of you, shakes the view
        boolean near = mc.player != null && mc.player.position().distanceToSqr(p.at()) < SHAKE_NEAR * SHAKE_NEAR;
        if (p.kind() == WingmanImpact.FINISH && (near || mine(p.wingman()))) BladeShake.add(p.at(), 2.2F, 12);   // 0.1.11.311 (P8): the squad finisher   // 0.1.11.304 (B4): the slam lands near you
        if (w != null && p.stop() > 0) w.anim.hitStop(p.stop(), mc.getTimer().getGameTimeDeltaPartialTick(false));
        Entity victim = p.victim() >= 0 ? mc.level.getEntity(p.victim()) : null;
        if (p.kind() == WingmanImpact.STAGGER) {
            if (victim != null) STAGGERS.put(victim.getId(), new float[]{ticks, p.stop() & 0xFF});
            return;
        }
        boolean shown = w != null && WingmanStrikeFx.hit(w, victim, p.kind(), p.stop(), p.at());   // 0.1.11.428: a strike's own traces
        float amp = shown ? 0 : amplitude(p.kind());
        if (victim != null && amp > 0) {
            Vec3 d = w == null ? Vec3.ZERO : victim.position().subtract(w.position()).multiply(1, 0, 1);
            d = d.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : d.normalize();
            SHAKES.put(victim.getId(), new Shake(ticks, Math.max(2, p.stop()) + 2, d, amp));
        }
        if (!shown && FcsClientConfig.wingmanFx()) {
            float[] rgb = switch (p.kind()) {
                case WingmanImpact.SHOT -> new float[]{1.0F, 0.85F, 0.5F};
                case WingmanImpact.KILL -> w != null ? WingmanFx.modeColour(w.mode()) : PhaseRules.CYAN;
                case WingmanImpact.COMBO -> PhaseRules.VIOLET;
                case WingmanImpact.FINISH -> PhaseRules.WHITE;
                default -> w != null ? Arrays.copyOf(WingmanFx.slashPalette(w), 3) : PhaseRules.CYAN;
            };
            FLASHES.add(new Flash(p.at(), p.kind(), rgb, ticks));
            if (FLASHES.size() > 64) FLASHES.remove(0);
        }
        if (!mine(p.wingman())) return;
        if (p.kind() == WingmanImpact.SHOT && ticks - lastShotTone >= 3) {
            lastShotTone = ticks;
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ARROW_HIT_PLAYER, 1.35F, 0.22F));
        } else if (p.kind() == WingmanImpact.COMBO && ticks - lastComboTone >= 6) {
            lastComboTone = ticks;
            mc.getSoundManager().play(SimpleSoundInstance.forUI(
                mio_icif_sounds.COMBO.get(), 1.35F, 0.4F));
        } else if (p.kind() == WingmanImpact.KILL) {
            // 0.1.11.309 (audit U8): one kill tone per KILL_TONE_GAP ticks (a slam that kills five rang ten sounds in one tick);
            // kills in a row climb in pitch
            killStreak = ticks - lastKillTone > KILL_STREAK_GAP ? 1 : killStreak + 1;
            if (ticks - lastKillTone >= KILL_TONE_GAP) {
                lastKillTone = ticks;
                float rise = Math.min(KILL_STREAK_STEPS, killStreak - 1) * 0.07F;
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ARROW_HIT_PLAYER, 0.7F + rise, 0.45F));
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_CLUSTER_BREAK, 1.3F + rise, 0.55F));
            }
            SquadHud.onKill(p.wingman());
        } else if (p.kind() == WingmanImpact.FINISH) {
            // 0.1.11.318 (T1): the low thunder is the server's, heard round the target; the owner keeps the bright crack
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_CLUSTER_BREAK, 0.8F, 0.8F));
        }
    }

    /** 0.1.11.318 (T6): what one of your Wingmen's impacts adds to the heat. */
    private static void heat(byte kind) {
        switch (kind) {
            case WingmanImpact.KILL -> WingmanHeat.add(WingmanTension.HEAT_KILL);
            case WingmanImpact.COMBO -> WingmanHeat.add(WingmanTension.HEAT_COMBO);
            case WingmanImpact.STAGGER -> WingmanHeat.add(WingmanTension.HEAT_STAGGER);
            case WingmanImpact.FINISH -> WingmanHeat.add(WingmanTension.HEAT_FINISH);
            case WingmanImpact.STRIKE, WingmanImpact.HEAVY, WingmanImpact.SLAM, WingmanImpact.SHOT ->
                WingmanHeat.add(WingmanTension.HEAT_HIT);
            default -> { }
        }
    }

    /** 0.1.11.317 (T2): blocks within which another player's Wingman's slam still shakes the view. */
    static final double SHAKE_NEAR = 6.0;

    /** 0.1.11.317 (T10): the aim laser shows in the last part of an aim of at least this many ticks only. */
    static final int LASER_MIN_AIM = 8;
    static final float LASER_FROM = 0.6F;

    /** True when the Wingman with this entity id is in the local player's squad. */
    private static boolean mine(int entityId) {
        for (var u : SquadClient.units()) if (u.entityId() == entityId) return true;
        return false;
    }

    public static void tick(Minecraft mc) {
        if (mc.level == null) {
            WingmanHeat.tick(mc);
            return;
        }
        ticks++;
        alive();
        WingmanStrikeFx.tick();
        WingmanHeat.tick(mc);   // 0.1.11.318 (T6)
        GATHERS.int2ObjectEntrySet().removeIf(en -> ticks - en.getValue()[0] > en.getValue()[1] + 2);
        GLINTS.int2ObjectEntrySet().removeIf(en -> ticks - en.getValue()[0] > en.getValue()[1] + 10);
        FLASHES.removeIf(f -> ticks - f.start() > life(f.kind()));
        SHAKES.int2ObjectEntrySet().removeIf(en -> ticks - en.getValue().start() > en.getValue().length());
        STAGGERS.int2ObjectEntrySet().removeIf(en -> ticks - en.getValue()[0] > en.getValue()[1]);
        STANCES.values().removeIf(s -> ticks - s.at() > s.life());
        CRASHES.removeIf(c -> {
            if (ticks < c.when()) return false;
            Entity body = mc.level.getEntity(c.body());
            if (body != null) WingmanStrikeFx.bodyStrikes(mc.level, body, c.at(), c.wall(), c.driven());
            return true;
        });
        TUMBLES.int2ObjectEntrySet().removeIf(en -> !(mc.level.getEntity(en.getIntKey()) instanceof LivingEntity body) || body.isPassenger()
            || !en.getValue().step(body.onGround() || body.isInWater(), body.isAlive()));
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
        WingmanTumble t = TUMBLES.get(event.getEntity().getId());
        if (t != null && t.seen()) { tumble(event, t, false); return; }
        Quaternionf back = turned(event.getEntity(), event.getPartialTick());
        if (back != null) event.getPoseStack().mulPose(back);
    }

    @SubscribeEvent
    static void onRenderPost(RenderLivingEvent.Post<?, ?> event) {
        WingmanTumble t = TUMBLES.get(event.getEntity().getId());
        Quaternionf back = t != null && t.seen() ? null : turned(event.getEntity(), event.getPartialTick());
        if (t != null && t.seen()) tumble(event, t, true);
        if (back != null) event.getPoseStack().mulPose(back.conjugate());
        Vec3 o = shake(event.getEntity().getId(), event.getPartialTick());
        if (o != null) event.getPoseStack().translate(-o.x, -o.y, -o.z);
    }

    /** 0.1.11.432: with its stance broken the body hangs forward and trembles; else as the last blow holds it. */
    private static Quaternionf turned(LivingEntity body, float partial) {
        Stance s = STANCES.get(body.getId());
        if (s == null || !s.broken()) return WingmanStrikeFx.recoil(body, partial);
        float age = ticks + partial - s.at(), k = Mth.clamp(age / 3, 0, 1) * Mth.clamp((s.life() - age) / 8, 0, 1), yaw = Mth.rotLerp(partial, body.yBodyRotO, body.yBodyRot) * Mth.DEG_TO_RAD;
        return new Quaternionf().rotationAxis(k * (0.3F + 0.03F * Mth.sin(age * 2.1F)), Mth.cos(yaw), 0, Mth.sin(yaw));
    }

    /**
     * 0.1.11.432: the stance on the ground round a boss: a thin line that closes from behind it to its front as the stance wears,
     * whiter near the end; when it breaks, the line bursts outward and is gone.
     */
    private static void stance(VertexConsumer vc, Entity e, Stance s, float now, float partial, Vec3 cam) {
        float age = now - s.at(), worn = s.now(now), r = e.getBbWidth() * 0.75F + 0.55F, alpha = 0.75F * Mth.clamp((s.life() - age) / 15, 0, 1), width = 0.035F;
        if (s.broken()) {
            float k = age / 7;
            if (k >= 1) return;
            r *= 1 + 0.9F * (1 - (1 - k) * (1 - k));
            alpha = 1 - k;
            width = 0.05F * (1 - k);
        }
        Vec3 at = e.getPosition(partial).add(0, 0.05, 0).subtract(cam);
        float yaw = e instanceof LivingEntity body ? Mth.rotLerp(partial, body.yBodyRotO, body.yBodyRot) * Mth.DEG_TO_RAD : 0, step = Mth.PI / 40;
        float[] rgb = PhaseRules.mix(GOLD, PhaseRules.WHITE, worn * worn);
        for (int side = -1; side <= 1; side += 2)
            for (int i = 0; i < Mth.ceil(40 * worn); i++) {
                float a = yaw + side * i * step, b = yaw + side * Math.min(i + 1, 40 * worn) * step;
                strip(vc, at, a, b, r, width * 3, rgb, alpha * 0.2F);
                strip(vc, at, a, b, r, width, rgb, alpha);
            }
    }

    /** A piece of a flat ring, from behind a body that looks along 0. */
    private static void strip(VertexConsumer vc, Vec3 at, float a, float b, float r, float width, float[] rgb, float alpha) {
        float in = r - width / 2, out = r + width / 2;
        for (float[] p : new float[][]{{a, in}, {a, out}, {b, out}, {b, in}})
            vc.addVertex((float) (at.x + Mth.sin(p[0]) * p[1]), (float) at.y, (float) (at.z - Mth.cos(p[0]) * p[1])).setColor(rgb[0], rgb[1], rgb[2], alpha);
    }

    /**
     * 0.1.11.430: turns the body about its middle, or ({@code after}) back. A dead one is drawn as if it had just been hurt:
     * vanilla would lay it on its side on top of that.
     */
    private static void tumble(RenderLivingEvent<?, ?> event, WingmanTumble t, boolean after) {
        LivingEntity body = event.getEntity();
        float partial = event.getPartialTick(), middle = body.getBbHeight() * 0.5F, sink = t.sink(partial, body.getBbHeight(), body.getBbWidth());
        Quaternionf turn = new Quaternionf(t.wasTurn).slerp(t.turn, partial);
        var pose = event.getPoseStack();
        if (after) {
            pose.translate(0, middle, 0);
            pose.mulPose(turn.conjugate());
            pose.translate(0, sink - middle, 0);
            alive();
            return;
        }
        pose.translate(0, middle - sink, 0);
        pose.mulPose(turn);
        pose.translate(0, -middle, 0);
        alive();
        if (body.deathTime <= 0) return;
        dying = body;
        dyingFor = body.deathTime;
        hurtFor = body.hurtTime;
        body.deathTime = 0;
        body.hurtTime = Math.max(1, hurtFor);
    }

    /** Gives the last dead body drawn its death time back (also when another mod stopped its drawing half way). */
    private static void alive() {
        if (dying == null) return;
        dying.deathTime = dyingFor;
        dying.hurtTime = hurtFor;
        dying = null;
    }

    // ---- light

    /** Render pass (after the particles, with {@link WingmanFx}). */
    public static void render(WorldFxEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !FcsClientConfig.wingmanFx()) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float now = ticks + partial, flash = FcsClientConfig.flashScale();
        Vec3 cam = event.getCamera().getPosition();
        var buffers = mc.renderBuffers().bufferSource();
        VertexConsumer vc = SiFxBuffers.glow(buffers);
        for (Flash f : FLASHES) flash(vc, f, now - f.start(), cam, flash);
        for (var en : STAGGERS.int2ObjectEntrySet()) {
            Entity e = mc.level.getEntity(en.getIntKey());
            if (e != null && e.isAlive()) reel(vc, e, now - en.getValue()[0], en.getValue()[1], partial, cam, flash);
        }
        for (var en : STANCES.int2ObjectEntrySet()) {   // 0.1.11.432
            Entity e = mc.level.getEntity(en.getIntKey());
            if (e != null && e.isAlive()) stance(vc, e, en.getValue(), now, partial, cam);
        }
        for (var en : GATHERS.int2ObjectEntrySet()) {   // 0.1.11.318 (T1)
            Entity e = mc.level.getEntity(en.getIntKey());
            if (e != null && e.isAlive()) gather(vc, e, now - en.getValue()[0], en.getValue()[1], partial, cam, flash);
        }
        for (WingmanEntity w : WingmanFx.near(mc)) {
            if (!w.isAlive()) continue;
            cues(vc, w, partial, cam, flash);
            shell(vc, w, partial, cam, flash);   // 0.1.11.318 (T3)
            float[] glint = GLINTS.get(w.getId());
            if (glint != null) glint(vc, w, now - glint[0], glint[1], partial, cam, flash);
        }
        SiFxBuffers.endGlow(buffers);
        WingmanStrikeFx.render(event);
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
            case WingmanImpact.COMBO -> {
                // 0.1.11.303 (A1): a blow the owner set up: a violet cross of two rings and a hot heart
                PhaseFx.blob(vc, at, 0.5F * (1 - k), f.rgb(), fade);
                Vec3 side = FxDraw.perp(view);
                PhaseFx.ring(vc, at, side, 0.25F + 0.75F * k, 0.05F, f.rgb(), fade);
                PhaseFx.ring(vc, at, view.cross(side), 0.25F + 0.75F * k, 0.05F, PhaseRules.WHITE, fade * 0.8F);
            }
            case WingmanImpact.FINISH -> {
                // 0.1.11.311 (P8): the closing blow of a squad finisher: a white core, a cyan cross and a wide ring on the ground
                PhaseFx.blob(vc, at, 1.4F * (1 - k * 0.6F), PhaseRules.WHITE, fade);
                Vec3 side = FxDraw.perp(view);
                PhaseFx.ring(vc, at, side, 0.4F + 2.2F * k, 0.08F, PhaseRules.CYAN, fade);
                PhaseFx.ring(vc, at, view.cross(side), 0.4F + 2.2F * k, 0.08F, PhaseRules.WHITE, fade * 0.9F);
                Vec3 ground = at.add(0, -1.0, 0);
                PhaseFx.ring(vc, ground, UP, 0.8F + 5.0F * k, 0.12F, PhaseRules.CYAN, fade);
                PhaseFx.ring(vc, ground, UP, 0.5F + 3.2F * k, 0.06F, PhaseRules.WHITE, fade * 0.7F);
            }
            case WingmanImpact.SHIELD_BREAK -> {   // 0.1.11.318 (T3)
                PhaseFx.blob(vc, at, 0.7F * (1 - k), f.rgb(), fade);
                PhaseFx.ring(vc, at, view, 0.6F + 0.9F * k, 0.05F, f.rgb(), fade);
            }
            case WingmanImpact.KILL -> {
                PhaseFx.blob(vc, at, 0.9F * (1 - k * 0.7F), f.rgb(), fade);
                PhaseFx.ring(vc, at, view, 0.3F + 1.4F * k, 0.05F, PhaseRules.WHITE, fade);
                PhaseFx.ring(vc, at.add(0, -0.4, 0), UP, 0.4F + 1.2F * k, 0.06F, f.rgb(), fade);
            }
            default -> { }
        }
    }

    /** 0.1.11.303 (A3): a staggered mob: three sparks circling over its head, fading at the end. */
    private static void reel(VertexConsumer vc, Entity e, float age, float length, float partial, Vec3 cam, float scale) {
        if (age < 0 || age > length) return;
        float fade = Mth.clamp((length - age) / 6F, 0, 1) * scale;
        Vec3 top = e.getPosition(partial).add(0, e.getBbHeight() + 0.25, 0).subtract(cam);
        float r = e.getBbWidth() * 0.55F + 0.12F;
        for (int i = 0; i < 3; i++) {
            double a = age * 0.45 + i * Math.PI * 2 / 3;
            PhaseFx.blob(vc, top.add(Math.cos(a) * r, Math.sin(age * 0.6 + i) * 0.04, Math.sin(a) * r), 0.09F, STAR, 0.9F * fade);
        }
        PhaseFx.ring(vc, top, UP, r, 0.02F, STAR, 0.45F * fade);
    }

    private static final float[] STAR = {1.0F, 0.9F, 0.45F};
    /** 0.1.11.318 (T1): the gold of the finisher's gathering. */
    private static final float[] GOLD = {1.0F, 0.78F, 0.3F};

    /** 0.1.11.318 (T1): the gathering on a finisher's target: a gold ring closing on its feet, a second one pulsing inside. */
    private static void gather(VertexConsumer vc, Entity e, float age, float length, float partial, Vec3 cam, float scale) {
        if (age < 0 || age > length + 2) return;
        float fade = Mth.clamp((length + 2 - age) / 3F, 0, 1) * scale;
        Vec3 feet = e.getPosition(partial).add(0, 0.06, 0).subtract(cam);
        float r = WingmanTension.ring(age) + e.getBbWidth() * 0.3F;
        float k = Mth.clamp(age / length, 0, 1);
        PhaseFx.ring(vc, feet, UP, r, 0.06F + 0.04F * k, GOLD, (0.5F + 0.5F * k) * fade);
        PhaseFx.ring(vc, feet, UP, r * 0.55F, 0.03F, PhaseRules.WHITE, (0.25F + 0.35F * Mth.sin(age * 1.1F) * Mth.sin(age * 1.1F)) * fade);
        PhaseFx.ring(vc, feet.add(0, e.getBbHeight() * 0.55, 0), UP, r * 0.8F, 0.025F, GOLD, 0.35F * k * fade);
    }

    /** 0.1.11.318 (T1): the blade (or muzzle) of a gathering Wingman glows gold, brighter to the strike, then fades. */
    private static void glint(VertexConsumer vc, WingmanEntity w, float age, float length, float partial, Vec3 cam, float scale) {
        if (age < 0) return;
        float k = age <= length ? age / length : Math.max(0, 1 - (age - length) / 10F);
        if (k <= 0.01F) return;
        Vec3 tip = WingmanFx.muzzle(w, partial).subtract(cam);
        PhaseFx.blob(vc, tip, 0.1F + 0.22F * k, GOLD, (0.4F + 0.6F * k) * scale);
        PhaseFx.blob(vc, tip, 0.05F + 0.08F * k, PhaseRules.WHITE, k * scale);
    }

    /**
     * 0.1.11.318 (T3): a Wingman with a shield wears a faint cyan shell, fainter as the shield runs down, flaring when it is
     * hit.
     */
    private static void shell(VertexConsumer vc, WingmanEntity w, float partial, Vec3 cam, float scale) {
        float s = w.shieldFraction();
        if (s <= 0) return;
        float hit = w.hurtTime > 0 ? w.hurtTime / (float) Math.max(1, w.hurtDuration) : 0;
        float a = (0.06F + 0.1F * s + 0.45F * hit) * scale;
        Vec3 mid = w.getPosition(partial).add(0, w.getBbHeight() * 0.5, 0).subtract(cam);
        float r = Math.max(w.getBbWidth(), w.getBbHeight()) * 0.55F + 0.15F;
        Vec3 view = mid.lengthSqr() < 1.0E-6 ? UP : mid;
        PhaseFx.ring(vc, mid, view, r, 0.03F, PhaseRules.CYAN, a);
        PhaseFx.ring(vc, mid, UP, r * 0.92F, 0.02F, PhaseRules.CYAN, a * 0.7F);
        PhaseFx.ring(vc, mid.add(0, r * 0.45, 0), UP, r * 0.8F, 0.015F, PhaseRules.CYAN, a * 0.5F);
        PhaseFx.ring(vc, mid.add(0, -r * 0.45, 0), UP, r * 0.8F, 0.015F, PhaseRules.CYAN, a * 0.5F);
    }

    /** 0.1.11.303 (A4): the sight of a ranged Wingman holding its aim: a laser from the muzzle, brighter to the shot. */
    private static void aimLaser(VertexConsumer vc, WingmanEntity w, float partial, Vec3 cam, float scale) {
        int left = w.aimLeft();
        if (left <= 0) return;
        Entity t = w.lockedTargetId() >= 0 ? w.level().getEntity(w.lockedTargetId()) : null;
        if (!(t instanceof LivingEntity target) || !target.isAlive()) return;
        int need = WingmanGunnery.aimTicks(w.getMainHandItem());
        // 0.1.11.317 (T10): your own Wingmen only, slow aims only, and only the last 40 % of it (four fast guns kept four
        // lasers on all the time); the brightness runs over that part
        Minecraft mc = Minecraft.getInstance();
        if (need < LASER_MIN_AIM || mc.player == null || !mc.player.getUUID().equals(w.syncedOwner())) return;
        float p = (Mth.clamp(1 - (left - partial) / need, 0, 1) - LASER_FROM) / (1 - LASER_FROM);
        if (p <= 0) return;
        float[] rgb = WingmanFx.modeColour(w.mode());
        Vec3 from = WingmanFx.muzzle(w, partial).subtract(cam);
        Vec3 to = target.getPosition(partial).add(0, target.getBbHeight() * 0.55, 0).subtract(cam);
        float a = (0.15F + 0.6F * p) * scale, last = left <= 2 ? 1.0F : 0.0F;
        FxDraw.beam(vc, new org.joml.Matrix4f(), from, to, Vec3.ZERO, 0.008F + 0.014F * p + 0.01F * last, rgb[0], rgb[1], rgb[2], a, a * 0.6F);
        PhaseFx.blob(vc, to.add(from.subtract(to).normalize().scale(target.getBbWidth() * 0.5 + 0.1)), 0.06F + 0.1F * p, rgb, a + 0.2F * last);
    }

    /** The cues before a blow: the warning ring of a dive slam, the aim of a shot (a blade gathers its light in {@link WingmanStrikeFx}). */
    private static void cues(VertexConsumer vc, WingmanEntity w, float partial, Vec3 cam, float scale) {
        aimLaser(vc, w, partial, cam, scale);
        WingmanStrikes.Action a = w.action();
        float since = w.anim.sinceAction(partial);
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
        }
    }
}
