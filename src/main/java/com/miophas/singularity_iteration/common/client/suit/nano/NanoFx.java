// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit.nano;

import com.miophas.singularity_iteration.common.client.field.BodyRecorder;
import com.miophas.singularity_iteration.common.client.field.CellField;
import com.miophas.singularity_iteration.common.client.field.FieldFrame;
import com.miophas.singularity_iteration.common.client.field.FieldMoments;
import com.miophas.singularity_iteration.common.client.field.FieldPipeline;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.suit.nano.NanoBursts;
import com.miophas.singularity_iteration.common.suit.nano.NanoPackets;
import com.mojang.blaze3d.vertex.PoseStack;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.common.util.TriState;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import com.miophas.singularity_iteration.common.client.render.FxBudget;
import com.miophas.singularity_iteration.common.client.render.FxLodRules;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.client.suit.HeatSinkFinsFx;
import com.miophas.singularity_iteration.common.client.suit.ShockGelFx;
import com.miophas.singularity_iteration.common.client.suit.SuitFieldLayer;
import com.miophas.singularity_iteration.common.client.suit.flight.FlightLight;
import com.miophas.singularity_iteration.common.suit.nano.NanoSuit;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.entity.monster.Enemy;

/**
 * What the abilities of the nano suit look like in the world (0.1.8.5; since 0.1.11.444 in the light of the field, see
 * {@link CellField}). A nano suit has no wave to work with, only a great many small machines: nothing on it flows, everything is
 * handed on from cell to cell, in steps.
 *
 * <ul>
 *   <li><b>Kinetic Dash</b>: the ground is left cell by cell; every second tick the shape of the body stays behind as a shell of
 *       cells.</li>
 *   <li><b>EMP</b>: a front of cells, arcs with corners to everything it struck.</li>
 *   <li><b>Optical camouflage</b>: the cells become small screens, each a little askew: what is behind the body shows through it
 *       in facets, and the cells that change give it away to those who look closely.</li>
 *   <li><b>Kinetic armor mesh</b>: the cells lock, in amber, from the core outwards; a hit runs over them.</li>
 * </ul>
 *
 * This class also draws the shapes of bodies for the quantum actions ({@link QuantumActionFx}): out of phase, and the afterimages.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class NanoFx {
    private NanoFx() {}

    static final float[] CYAN = {0.36F, 0.92F, 1.0F}, EMP_BLUE = {0.48F, 0.7F, 1.0F}, WHITE = {0.92F, 0.98F, 1.0F};
    private static final Random RNG = new Random();
    /** Camouflage transition length (deploy and release), ticks. */
    static final int CAMO_TRANSITION = 14;

    // ------------------------------------------------------------------ state

    private record Ghost(int entity, Vec3 pos, int born, int tier) { }

    /**
     * 0.1.10.38: how much lower your own afterimages and wake ribbons are drawn in first person, in blocks. Recorded at the body,
     * they crossed the camera (the eye is 1.62 above the feet) and flashed in front of it while boosting; one block lower, the
     * afterimage's head passes under the camera. Other players and third person see them at the body as before.
     */
    private static final double OWN_FIRST_PERSON_DROP = 1.0;

    /** 0.1.10.38: the drop for the effects of entity {@code entity}: OWN_FIRST_PERSON_DROP for your own player in first person, else 0. */
    private static double drop(Minecraft mc, int entity) {
        return mc.player != null && entity == mc.player.getId() && mc.options.getCameraType().isFirstPerson() ? OWN_FIRST_PERSON_DROP : 0;
    }
    private static final class Dash {
        final int entity, born, tier;
        /** x, y, z of every tick, for the light. */
        final List<double[]> path = new ArrayList<>();
        final Vec3 dir;
        Dash(int entity, int born, Vec3 start, Vec3 dir, int tier) { this.entity = entity; this.born = born; this.dir = dir; this.tier = tier; path.add(new double[]{start.x, start.y, start.z}); }
    }
    /** 0.1.8.6: kinetic armor mesh run of a player; hits flash the plating. */
    private static final class Mesh {
        int on, off = -1, max, tier, lastHit = -100;
        double since;
    }
    private record Ping(int entity, int born, int color) { }
    static final float[] AMBER = {1.0F, 0.66F, 0.16F}, VIOLET = {0.72F, 0.48F, 1.0F};
    /** 0.1.10.0: the "tier" of the shape a decoy leaves; 0.1.11.337: that of a creature in slowed time. */
    static final int QUANTUM = 10, TIME_ECHO = 12;
    private static final class Camo {
        int on, off = -1, refresh;
        boolean hidden;
    }
    /** A body to be drawn once more, as light. */
    private record Queued(Player player, float partial, Matrix4f pose, Matrix3f normal, float light, float bends, float mesh, boolean quantum) { }

    private static final List<Ghost> GHOSTS = ClientState.perLevel(new ArrayList<>());
    private static final Int2ObjectOpenHashMap<Dash> DASHES = ClientState.perLevel(new Int2ObjectOpenHashMap<>());
    /** The light of the bursts, the dash and the gel (0.1.11.444). */
    private static final FieldMoments LIGHT = new FieldMoments();

    static {
        ClientState.onLevelEnd(LIGHT::clear);
    }

    private static final Int2IntOpenHashMap STUNNED = ClientState.perSession(new Int2IntOpenHashMap());
    private static final Int2ObjectOpenHashMap<Camo> CAMO = ClientState.perSession(new Int2ObjectOpenHashMap<>());
    private static final Int2IntOpenHashMap VENTS = ClientState.perSession(new Int2IntOpenHashMap());
    private static final List<Queued> QUEUE = ClientState.perLevel(new ArrayList<>());
    private static final Int2ObjectOpenHashMap<Mesh> MESH = ClientState.perSession(new Int2ObjectOpenHashMap<>());
    /** Recon glow of the local player: entity id -> last tick of the glow. */
    private static final Int2IntOpenHashMap RECON = ClientState.perSession(new Int2IntOpenHashMap());
    private static final List<Ping> PINGS = ClientState.perLevel(new ArrayList<>());
    /** True while this class draws an entity itself (guards the render events). */
    private static boolean drawing;
    private static int now;

    static float fx() {
        return NanoClient.NanoFxIntensity.get();
    }

    /** True while this class draws a body once more: the layers of the body leave the field alone then. */
    public static boolean redrawing() { return drawing; }

    /** 0.1.10.0: the effect clock (client ticks) for the quantum effects. */
    static int now() {
        return now;
    }

    /** 0.1.10.0: a hologram afterimage of {@code entity} at {@code pos} (quantum blink, phase echo). */
    static void ghost(int entity, Vec3 pos, int tier) {
        GHOSTS.add(new Ghost(entity, pos, now, tier));
    }

    // ------------------------------------------------------------------ packet entry points

    static void startDash(NanoPackets.Fx fx, boolean self) {
        Vec3 start = new Vec3(fx.x(), fx.y(), fx.z());
        Dash d = new Dash(fx.entityId(), now, start, new Vec3(fx.a(), 0, fx.b()), fx.targets().length > 0 ? fx.targets()[0] : 1);
        DASHES.put(fx.entityId(), d);
        CellField.dash(LIGHT, FieldPipeline.now(), d.path, d.tier >= 2 ? VIOLET : CYAN, self && Minecraft.getInstance().options.getCameraType().isFirstPerson());
    }

    static void startEmp(NanoPackets.Fx fx, boolean self) {
        int stun = fx.c() > 0 ? (int) fx.c() : 60;                             // 0.1.11.340: the real stun length
        for (int id : fx.targets()) STUNNED.put(id, now + stun);
        burst(fx, self, fx.b() >= 2 ? VIOLET : EMP_BLUE, 1);
        float[] p = fx.points();
        for (int i = 0; i + 2 < p.length; i += 3)   // what it took out: machines and shots
            CellField.burst(LIGHT, FieldPipeline.now() + 0.05, p[i], p[i + 1], p[i + 2], 1.3F, EMP_BLUE, 0.8F, new double[0][]);
    }

    /** 0.1.9.0: arc discharge of the advanced propulsion core: an amber wave with heavier arcs. */
    static void startDischarge(NanoPackets.Fx fx, boolean self) { burst(fx, self, AMBER, 1.3F); }

    private static void burst(NanoPackets.Fx fx, boolean self, float[] rgb, float force) {
        if (self) NanoHud.NanoFxEmpClock.last = NanoClient.ticks;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        List<double[]> to = new ArrayList<>();
        for (int id : fx.targets()) {
            Entity t = mc.level.getEntity(id);
            if (t != null && to.size() < 24) to.add(new double[]{t.getX(), t.getY() + t.getBbHeight() * 0.6, t.getZ()});
        }
        CellField.burst(LIGHT, FieldPipeline.now(), fx.x(), fx.y(), fx.z(), fx.a(), rgb, force * Math.min(1, fx()), to.toArray(new double[0][]));
    }

    static void camoOn(int entity, boolean hidden, boolean fresh) {
        Camo c = CAMO.get(entity);
        if (c == null || c.off >= 0) {
            c = new Camo();
            c.on = fresh ? now : now - CAMO_TRANSITION;
            CAMO.put(entity, c);
        }
        c.hidden = hidden;
        c.refresh = now;
    }

    static void camoOff(int entity, int reason) {
        Camo c = CAMO.get(entity);
        if (c == null || c.off >= 0) return;
        c.off = now;
        Minecraft mc = Minecraft.getInstance();
        Entity e = mc.level == null ? null : mc.level.getEntity(entity);
        if (e != null && reason == 1) {     // broken: the cells lose each other
            double[] at = {e.getX(), e.getY(), e.getZ()};
            CellField.shorted(LIGHT, FieldPipeline.now(), at, e.getBbWidth() * 0.6F, e.getBbHeight(), CYAN);
        }
    }

    static void overheat(int entity) {
        VENTS.put(entity, now + 30);
    }

    // ---- 0.1.8.6

    static void meshOn(int entity, int ticks, int tier) {
        Mesh m = new Mesh();
        m.on = now;
        m.since = FieldPipeline.now();
        m.max = Math.max(1, ticks);
        m.tier = tier;
        MESH.put(entity, m);
    }

    static void meshOff(int entity) {
        Mesh m = MESH.get(entity);
        if (m != null && m.off < 0) m.off = now;
    }

    static void meshHit(int entity, Vec3 dir) {
        Mesh m = MESH.get(entity);
        if (m != null) m.lastHit = now;
        Minecraft mc = Minecraft.getInstance();
        Entity e = mc.level == null ? null : mc.level.getEntity(entity);
        if (e == null) return;
        Vec3 n = dir.lengthSqr() < 1.0E-6 ? new Vec3(0, 0, 1) : dir.normalize(), at = e.position().add(0, e.getBbHeight() * 0.55, 0).add(n.scale(0.5));
        SuitFieldLayer.hit(entity, n, 1.2F, 1);
        CellField.struck(LIGHT, FieldPipeline.now(), at.x, at.y, at.z, (float) n.x, (float) n.y, (float) n.z, AMBER);
    }

    /** The local player's recon result: these creatures glow for {@code ticks}. */
    static void recon(int[] targets, int ticks) {
        Minecraft mc = Minecraft.getInstance();
        int until = now + ticks;
        for (int i = 0; i < targets.length; i++) {
            RECON.put(targets[i], until);
            Entity e = mc.level == null ? null : mc.level.getEntity(targets[i]);
            PINGS.add(new Ping(targets[i], now + i / 2, reconColor(e)));
        }
    }

    static void reconCloud(NanoPackets.Fx fx) {
        float range = fx.targets().length > 0 ? fx.targets()[0] : 24;
        boolean sphere = fx.targets().length > 1 && fx.targets()[1] == 1;
        CellField.search(LIGHT, FieldPipeline.now(), fx.x(), fx.y(), fx.z(), fx.a(), fx.b(), fx.c(), range, sphere, SWARM);
    }

    static void rebound(NanoPackets.Fx fx) {
        Vec3 at = new Vec3(fx.x(), fx.y() + 0.05, fx.z());
        CellField.rebound(LIGHT, FieldPipeline.now(), at.x, at.y, at.z, fx.a() >= 2 ? ShockGelFx.DEEP : CYAN, fx.a() >= 2 ? 1 : 0.7F);
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        for (int k = 0; k < 18 * fx(); k++) {
            double a = RNG.nextDouble() * Math.PI * 2;
            mc.level.addParticle(fx.a() >= 2 ? GEL_DEEP : GEL, at.x + Math.cos(a) * 0.3, at.y + 0.1, at.z + Math.sin(a) * 0.3, Math.cos(a) * 0.25, 0.15 + RNG.nextDouble() * 0.2,
                Math.sin(a) * 0.25);
        }
    }

    private static final DustParticleOptions GEL =
        new DustParticleOptions(new org.joml.Vector3f(0.31F, 0.76F, 0.97F), 0.9F);
    /** 0.1.11.350: Mk.II gel, a deeper blue. */
    private static final DustParticleOptions GEL_DEEP =
        new DustParticleOptions(new org.joml.Vector3f(0.12F, 0.61F, 1.0F), 0.9F);
    private static final float[] SWARM = {0.4F, 1.0F, 0.85F};

    /** Recon glow (local player only): the glow mixins ask this through {@code FcsState}. */
    public static boolean reconGlow(Entity entity) {
        return !RECON.isEmpty() && RECON.getOrDefault(entity.getId(), -1) >= now;
    }

    /** Outline colour of a recon contact: hostile red, player yellow, others teal. */
    public static int reconColor(@Nullable Entity entity) {
        if (entity instanceof Enemy) return 0xFF5A4C;
        if (entity instanceof Player) return 0xFFD23F;
        return 0x64FFDA;
    }

    /** Recon contacts still glowing (HUD). */
    static int reconCount() {
        int n = 0;
        for (var e : RECON.int2IntEntrySet()) if (e.getIntValue() >= now) n++;
        return n;
    }

    /** Camouflage state of a player for the HUD (ticks since on, or -1). */
    static boolean camoActive(int entity) {
        Camo c = CAMO.get(entity);
        return c != null && c.off < 0;
    }

    // ------------------------------------------------------------------ tick

    static void tick(Minecraft mc, int ticks) {
        now = ticks;
        // dash path capture and afterimages
        for (Iterator<Dash> it = DASHES.values().iterator(); it.hasNext(); ) {
            Dash d = it.next();
            Entity e = mc.level.getEntity(d.entity);
            int age = now - d.born;
            if (e == null || age > NanoBursts.DASH_TICKS + 1) { it.remove(); continue; }
            d.path.add(new double[]{e.getX(), e.getY(), e.getZ()});
            // 0.1.10.38: where the body was at the start of this tick. The position after this tick's move is up to 4 blocks ahead
            // of the camera (it sits between the two), so the afterimages led the player and rushed through the view.
            // every second one (0.1.11.444): it moves in steps, not in a smear
            if (age <= NanoBursts.DASH_TICKS && age % 2 == 0) GHOSTS.add(new Ghost(d.entity, new Vec3(e.xo, e.yo, e.zo), now, d.tier));
        }
        GHOSTS.removeIf(g -> now - g.born > 9);
        STUNNED.int2IntEntrySet().removeIf(e -> e.getIntValue() < now);
        VENTS.int2IntEntrySet().removeIf(e -> e.getIntValue() < now);
        RECON.int2IntEntrySet().removeIf(e -> e.getIntValue() < now);
        PINGS.removeIf(p -> now - p.born > 24);
        MESH.int2ObjectEntrySet().removeIf(e -> {
            Mesh m = e.getValue();
            return m.off >= 0 ? now - m.off > 10 : now - m.on > m.max + 40;
        });
        // camouflage: drop stale entries (no refresh for 2 s) and finished releases
        CAMO.int2ObjectEntrySet().removeIf(e -> {
            Camo c = e.getValue();
            if (c.off >= 0) return now - c.off > CAMO_TRANSITION;
            return now - c.refresh > 45;
        });
        // overheat: vent steam from the back
        for (var e : VENTS.int2IntEntrySet()) {
            Entity t = mc.level.getEntity(e.getIntKey());
            if (t == null) continue;
            // 0.1.11.345: with heat-sink fins the overheat throws sparks off the fins instead
            if (HeatSinkFinsFx.has(t)) continue;
            Vec3 back = Vec3.directionFromRotation(0, t.getYRot()).scale(-0.35);
            for (int k = 0; k < 2; k++) mc.level.addParticle(ParticleTypes.CLOUD, t.getX() + back.x, t.getY() + 1.3, t.getZ() + back.z,
                back.x * 0.3 + RNG.nextGaussian() * 0.02, 0.06, back.z * 0.3 + RNG.nextGaussian() * 0.02);
        }
        // HF sync: sparks at the blade of every player with an active saber and the myofiber
        if (now % 4 == 0) {
            for (Player p : mc.level.players()) {
                if (p.distanceToSqr(mc.player) > 48 * 48 || p.isInvisible()) continue;
                if (!NanoSuit.hfSync(p)) continue;
                Vec3 hand = p.getEyePosition().add(p.getViewVector(1.0F).scale(0.8)).add(0, -0.45, 0);
                if (p == mc.player && mc.options.getCameraType().isFirstPerson()) continue;
                mc.level.addParticle(ParticleTypes.ELECTRIC_SPARK, hand.x, hand.y, hand.z, RNG.nextGaussian() * 0.04, 0.02, RNG.nextGaussian() * 0.04);
            }
        }
    }

    // ------------------------------------------------------------------ bodies made of light

    /** Camouflage phase of a player: [0] how much of the body is there 0..1, [1] light of the cells, [2] how much they bend. */
    private static float[] camoPhase(Player player, float partial) {
        Camo c = CAMO.get(player.getId());
        if (c == null) return null;
        Minecraft mc = Minecraft.getInstance();
        boolean hide = c.hidden || player == mc.player;
        float t = now + partial;
        float body, light, bends;
        if (c.off < 0) {
            float k = Mth.clamp((t - c.on) / CAMO_TRANSITION, 0, 1);
            body = 1 - smooth(0.3F, 1.0F, k);
            light = k < 1 ? 0.4F + 1.4F * (float) Math.sin(k * Math.PI) : 0.22F;
            bends = smooth(0.4F, 1.0F, k);
        } else {
            float k = Mth.clamp((t - c.off) / CAMO_TRANSITION, 0, 1);
            body = smooth(0.0F, 0.75F, k);
            light = (1 - k) * (0.6F + 1.2F * (float) Math.sin((1 - k) * Math.PI));
            bends = 1 - smooth(0.0F, 0.6F, k);
        }
        if (!hide) {           // camouflage switched off against players: a light shimmer only
            body = 1;
            bends = 0;
            light *= 0.6F;
        }
        // now and then the cells lose step while active
        if (c.off < 0 && hash(player.getId(), (int) (t * 2)) % 23 == 0) light += 0.5F;
        return new float[]{body, light * fx(), FcsClientConfig.nanoRefraction() ? bends : 0};
    }

    /** Light of the locked cells of the kinetic armor mesh: bright as they lock, a faint pulse, bright at a hit, a fade at the end. */
    private static float meshIntensity(int entity, float partial) {
        Mesh m = MESH.get(entity);
        if (m == null) return 0;
        float t = now + partial;
        float v;
        if (m.off >= 0) {
            v = Mth.clamp(1 - (t - m.off) / 10F, 0, 1) * 0.5F;
        } else {
            float age = t - m.on;
            v = age < 8 ? 1.0F - age / 8F * 0.7F : 0.2F + 0.07F * (float) Math.sin(t * 0.5F);
        }
        float sinceHit = t - m.lastHit;
        if (sinceHit < 6) v += 0.6F * (1 - sinceHit / 6F);
        return v * fx() * (m.tier >= 2 ? 1.15F : 1F);
    }

    static float smooth(float e0, float e1, float x) {
        float t = Mth.clamp((x - e0) / (e1 - e0), 0, 1);
        return t * t * (3 - 2 * t);
    }

    static int hash(int a, int b) {
        int h = a * 0x9E3779B1 + b * 0x85EBCA77;
        h ^= h >>> 15;
        return h & 0x7FFFFFFF;
    }

    /** True between the solid-block stage and the end of the level pass: only world renders of a player get the camouflage. */
    private static boolean levelPass;

    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onRenderPlayer(RenderPlayerEvent.Pre event) {
        if (drawing || !levelPass) return;            // not the inventory preview or other GUI renders
        Player player = event.getEntity();
        float partial = event.getPartialTick();
        float[] look = camoPhase(player, partial);
        boolean quantum = false;
        if (look == null) {
            look = QuantumActionFx.phaseLook(player, partial);
            quantum = look != null;
        }
        float mesh = meshIntensity(player.getId(), partial);
        if (look == null && (mesh <= 0 || !FxBudget.allow(player))) return;   // 0.1.10.32 (P-3): the mesh is a budgeted pass
        PoseStack pose = event.getPoseStack();
        Matrix4f at = new Matrix4f(pose.last().pose());
        Matrix3f normal = new Matrix3f(pose.last().normal());
        if (look == null) {
            QUEUE.add(new Queued(player, partial, at, normal, 0, 0, mesh, false));
            return;
        }
        // the body flickers out: a stable on/off pattern per half tick, weighted by visibility
        int beat = hash(player.getId() * 31, (int) ((now + partial) * 2)) % 100;
        boolean there = look[0] >= 0.999F || look[0] > 0.001F && beat < look[0] * 100;
        // nothing can show the light in its place: out of phase, and your own body in camouflage, only flicker
        if (!there && beat < 50 && (quantum || player == Minecraft.getInstance().player)
            && (FieldPipeline.open() == null || (quantum ? FcsClientConfig.quantumFx() : fx()) <= 0)) there = true;
        QUEUE.add(new Queued(player, partial, at, normal, look[1], there ? 0 : look[2], there ? mesh : 0, quantum));
        if (!there) event.setCanceled(true);
    }

    @SubscribeEvent
    static void onNameTag(RenderNameTagEvent event) {
        if (drawing) { event.setCanRender(TriState.FALSE); return; }
        if (event.getEntity() instanceof Player p) {
            Camo c = CAMO.get(p.getId());
            if (c != null && c.off < 0 && c.hidden) event.setCanRender(TriState.FALSE);
        }
    }

    @SubscribeEvent
    static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) levelPass = false;
        else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SOLID_BLOCKS) {
            levelPass = true;
            QUEUE.clear();
            float t = now + event.getPartialTick().getGameTimeDeltaPartialTick(false);
            NanoRender.setScroll(t * 0.012F, t * 0.02F);
        }
    }

    // ------------------------------------------------------------------ what the field shows in this frame

    public static void show(FieldFrame f, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        QuantumActionFx.show(f, partial);
        double time = FieldPipeline.now(partial);
        for (Queued q : QUEUE) body(mc, f, q, time);
        QUEUE.clear();
        for (Ghost g : GHOSTS) ghost(mc, f, g, partial);
        if (fx() <= 0) return;
        float was = f.strength;
        f.strength = fx();
        for (var e : STUNNED.int2IntEntrySet()) stunned(f, mc.level.getEntity(e.getIntKey()), partial);
        for (Ping p : PINGS) ping(f, p, mc.level.getEntity(p.entity), partial);
        for (var e : VENTS.int2IntEntrySet()) heat(f, mc.level.getEntity(e.getIntKey()), e.getIntValue(), partial);
        LIGHT.show(f, time);
        f.strength = was;
    }

    /** The whole body once more, as light: hidden by its cells, out of phase, or locked in amber. */
    private static void body(Minecraft mc, FieldFrame f, Queued q, double time) {
        float order = q.quantum ? 2 : 1, was = f.strength;
        List<FieldFrame.Skin> skins = new ArrayList<>();
        List<float[]> colours = new ArrayList<>();
        f.strength = 1;   // each look has its own share in it already
        if (q.bends > 0.01F) {
            skins.add(new FieldFrame.Skin(order, 1, 1, f.time, 0, 0, true));
            colours.add(new float[]{1, 1, 1, q.bends});
        }
        if (q.light > 0.01F) {
            skins.add(new FieldFrame.Skin(order, 1, 1, f.time, 0, 0, false));
            float[] c = q.quantum ? FieldFrame.shiftColor(0.25F + 0.35F * (float) Math.sin(f.time * 7 + q.player.getId())) : CYAN;
            colours.add(new float[]{c[0], c[1], c[2], q.light});
        }
        if (q.mesh > 0.01F) {
            Mesh m = MESH.get(q.player.getId());
            int first = f.impacts(), hits = SuitFieldLayer.sources(f, q.player.getId(), time);
            skins.add(new FieldFrame.Skin(1, 1, m == null ? 1 : Math.min(1, (float) (time - m.since) / 0.5F), f.time, first, hits, false));
            colours.add(new float[]{AMBER[0], AMBER[1], AMBER[2], q.mesh * 3});
        }
        if (!skins.isEmpty()) {
            PoseStack pose = new PoseStack();
            pose.last().pose().set(q.pose);
            pose.last().normal().set(q.normal);
            double[] at = FlightLight.place(q.player);
            draw(mc, q.player, q.partial, pose, new BodyRecorder(f, at[0] - f.eyeX, at[1] - f.eyeY, at[2] - f.eyeZ, yaw(q.player, q.partial), skins, colours));
        }
        f.strength = was;
    }

    /** The shape of a body that is not there any more. */
    private static void ghost(Minecraft mc, FieldFrame f, Ghost g, float partial) {
        Entity e = mc.level.getEntity(g.entity);
        if (e == null || !(e instanceof AbstractClientPlayer) && g.tier != TIME_ECHO) return;
        Vec3 at = g.pos.subtract(0, drop(mc, g.entity), 0);         // 0.1.10.38: lower for your own first-person view
        if (f.distanceTo(at.x, at.y + 0.9, at.z) < 1.2) return;     // not inside the camera
        if (FxBudget.tier(g.pos) != FxLodRules.NEAR) return;        // 0.1.10.32 (P-3): afterimages only near
        boolean quantum = g.tier >= QUANTUM;
        float a = Mth.clamp(1 - (now - g.born + partial) / 9F, 0, 1) * (g.tier == TIME_ECHO ? 0.7F : 1.6F), was = f.strength;
        f.strength = quantum ? FcsClientConfig.quantumFx() : fx();
        if (a * f.strength > 0.02F) {
            // Mk.II of the dash: every second one is violet; slowed time is red, a decoy cold white
            float[] c = g.tier == TIME_ECHO ? FieldFrame.shiftColor(-0.6F) : quantum ? FieldFrame.shiftColor(0.15F) : g.tier >= 2 && (g.born & 1) == 1 ? VIOLET : CYAN;
            double x = at.x - f.eyeX, y = at.y - f.eyeY, z = at.z - f.eyeZ;
            PoseStack pose = new PoseStack();
            pose.translate(x, y, z);
            draw(mc, e, partial, pose, new BodyRecorder(f, x, y, z, yaw(e, partial), List.of(new FieldFrame.Skin(quantum ? 2 : 1, g.tier == TIME_ECHO ? 0.8F : 1, 1, f.time, 0, 0, false)),
                List.of(new float[]{c[0], c[1], c[2], a})));
        }
        f.strength = was;
    }

    private static float yaw(Entity e, float partial) { return e instanceof LivingEntity l ? Mth.rotLerp(partial, l.yBodyRotO, l.yBodyRot) : e.getViewYRot(partial); }

    /** Runs the renderer of the entity once more into {@code buffers}. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void draw(Minecraft mc, Entity e, float partial, PoseStack pose, MultiBufferSource buffers) {
        EntityRenderer renderer = mc.getEntityRenderDispatcher().getRenderer(e);
        drawing = true;
        try {
            renderer.render(e, Mth.lerp(partial, e.yRotO, e.getYRot()), partial, pose, buffers, LightTexture.FULL_BRIGHT);
        } catch (RuntimeException x) {
            Singularity_Iteration.LOGGER.debug("nano effect render of {} failed", e.getName().getString(), x);
        } finally {
            drawing = false;
        }
    }

    /** Arcs with corners over a creature the EMP has stunned. */
    private static void stunned(FieldFrame f, @Nullable Entity e, float partial) {
        if (e == null || f.distanceTo(e.getX(), e.getY(), e.getZ()) > 48) return;
        int beat = (now + e.getId() * 5) / 3;
        Random r = new Random(beat * 7919L + e.getId());
        if (r.nextInt(3) == 0) return;
        AABB box = e.getBoundingBox().move(e.getPosition(partial).subtract(e.position()));
        double[] p = new double[6];
        for (int i = 0; i < 6; i++) p[i] = Mth.lerp(r.nextDouble(), i % 3 == 0 ? box.minX : i % 3 == 1 ? box.minY : box.minZ, i % 3 == 0 ? box.maxX : i % 3 == 1 ? box.maxY : box.maxZ);
        CellField.arc(f, p[0], p[1], p[2], p[3], p[4], p[5], EMP_BLUE, 0.9F, f.time % 60, e.getId());
    }

    /** Recon contact: a cell opens around the creature and rises (local player only). */
    private static void ping(FieldFrame f, Ping p, @Nullable Entity e, float partial) {
        float age = now - p.born + partial;
        if (e == null || age < 0) return;
        Vec3 c = e.getPosition(partial);
        CellField.mark(f, c.x, c.y + 0.05, c.z, e.getBbWidth() * 0.8F + 0.3F, e.getBbHeight(), age / 24F, new float[]{(p.color >> 16 & 255) / 255F, (p.color >> 8 & 255) / 255F, (p.color & 255) / 255F});
    }

    /** Overheat: hot air rises from the back. */
    private static void heat(FieldFrame f, @Nullable Entity e, int until, float partial) {
        float s = Mth.clamp((until - now - partial) / 30F, 0, 1);
        if (e == null || s <= 0.01F) return;
        Vec3 base = e.getPosition(partial).add(Vec3.directionFromRotation(0, e.getYRot()).scale(-0.3));
        for (int i = 0; i < 5; i++) {
            FieldFrame.Strand line = f.light(0.5F * s).scar();
            for (int k = 0; k <= 6; k++) {
                float u = k / 6F, sway = 0.10F * (float) Math.sin(u * 7 + i * 1.7 - f.time * 6) * (0.4F + u);
                line.point(base.x + (i - 2) * 0.16 + sway, base.y + 1.0 + u * 1.5, base.z + sway * 0.6, 0.10F + 0.06F * u, (float) Math.sin(Math.PI * Math.min(1, u * 1.1 + 0.02)));
            }
            line.end();
        }
    }
}
