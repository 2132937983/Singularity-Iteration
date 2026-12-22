// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit.nano;

import static com.miophas.singularity_iteration.common.client.field.FieldFrame.mix;
import static com.miophas.singularity_iteration.common.client.field.FieldFrame.sat;
import static com.miophas.singularity_iteration.common.client.field.FieldFrame.shiftColor;
import static com.miophas.singularity_iteration.common.client.field.FieldFrame.smooth;

import com.miophas.singularity_iteration.common.client.armory.BladeShake;
import com.miophas.singularity_iteration.common.client.field.ActionField;
import com.miophas.singularity_iteration.common.client.field.FieldFrame;
import com.miophas.singularity_iteration.common.client.field.FieldMoments;
import com.miophas.singularity_iteration.common.client.field.FieldPipeline;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.client.suit.SmartGuidanceClient;
import com.miophas.singularity_iteration.common.client.suit.SuitFieldLayer;
import com.miophas.singularity_iteration.common.client.suit.flight.FlightLight;
import com.miophas.singularity_iteration.common.client.suit.flight.Flyers;
import com.miophas.singularity_iteration.common.client.suit.flight.LocalFlight;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.UnitRef;
import com.miophas.singularity_iteration.common.suit.nano.NanoPackets;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumActions;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumLinks;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumSynergy;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * What the quantum actions look like (0.1.11.444, in the light of the coherent field; since 0.1.10.0). This class keeps what goes on
 * (from the packets) and hands it to {@link ActionField} and {@link FieldFrame} once a frame; the sounds of the actions are here too.
 *
 * <ul>
 *   <li><b>Quantum blink</b>: tunnelling. The body narrows to a slit, the light dies off along the way as a wave does in a wall,
 *       rings run together at the other end.</li>
 *   <li><b>Phase shift</b>: the body is out of step with the world, light goes through it and only its interference is left; for
 *       the wearer the world is pale. Back in step, what stood there is pushed out.</li>
 *   <li><b>Force field</b>: a standing wave; each stopped shot is a source of new rings on it. Low on coherence it blurs and
 *       reddens before it goes.</li>
 *   <li><b>Time dilation</b>: everything inside is slower, so its light is red; a dial of fringes on the ground closes with the
 *       time left.</li>
 *   <li><b>Entangled volley</b>: one state in many places: threads to the Wingmen with the same pulse at both ends, and shots that
 *       arrive in the same moment.</li>
 *   <li><b>Decoherence</b>: the pattern loses its edges and falls to speckle.</li>
 * </ul>
 *
 * <p><b>Several at once.</b> What a suit holds open (phase, field, dilation) is ranked by its age ({@link #share}): the newest has
 * its full light, the ones before step back. What happens in a moment (a blink, a hit, a volley) is never dimmed.
 *
 * Client option {@code quantum_fx_intensity}; {@code reduced_flashes} dims the flashes.
 */
final class QuantumActionFx {
    private QuantumActionFx() {}

    private static final FieldMoments LIGHT = new FieldMoments();

    // ------------------------------------------------------------------ state

    /** Something a suit holds open; {@code since} and {@code until} (-1: open) in seconds of {@link FieldPipeline#now()}. */
    private static class Held { double since, until = -1; }
    private static final class Phase extends Held { int on, off = -1, max, tier; }
    private static final class Field extends Held {
        int refresh, low;
        float radius, strain;
        final List<Hit> hits = new ArrayList<>();
        /** Where the shots hang that it caught, in the world: they do not follow the wearer. */
        final List<Vec3> shots = new ArrayList<>();
    }
    /** @param n from the middle of the field */
    private record Hit(Vec3 n, double born, float strength, float shift) {}
    private static final class Dilation extends Held { int refresh, left, max, lastTock = -1; float radius; final List<LivingEntity> still = new ArrayList<>(); }

    private static final Int2ObjectOpenHashMap<Phase> PHASES = ClientState.perSession(new Int2ObjectOpenHashMap<>());
    private static final Int2ObjectOpenHashMap<Field> FIELDS = ClientState.perSession(new Int2ObjectOpenHashMap<>());
    private static final Int2ObjectOpenHashMap<Dilation> DILATIONS = ClientState.perSession(new Int2ObjectOpenHashMap<>());
    /** 0.1.11.334: the phase shifts whose end warning already sounded. */
    private static final IntOpenHashSet WARNED = ClientState.perSession(new IntOpenHashSet());
    /** 0.1.11.334: ticks of the end warning (the body flickers back). */
    static final int WARN_TICKS = 6;
    /** Hits on a field that can be seen at once, and shots that hang in it. */
    private static final int FIELD_HITS = 6, FIELD_SHOTS = 24;
    /** 0.1.11.337: the own last 3 s of a dilation tick (at these ticks left). */
    private static final int[] TOCKS = {60, 40, 20, 10, 5};
    /** Recent positions of a projectile inside a dilation, of one that went through a phased body, of one thrown back. */
    private static final class Trail {
        final float shift;
        final int until, most;
        final ArrayDeque<Vec3> path = new ArrayDeque<>();
        Trail(float shift, int until, int most) { this.shift = shift; this.until = until; this.most = most; }
        void add(Vec3 at) {
            path.addLast(at);
            if (path.size() > most) path.removeFirst();
        }
    }
    private static final Int2ObjectOpenHashMap<Trail> SLOWED = ClientState.perLevel(new Int2ObjectOpenHashMap<>()), FREE = ClientState.perLevel(new Int2ObjectOpenHashMap<>());

    private static final class Bolt {
        final int wingman, target, fireAt, impactAt, bolts;
        boolean hit;
        Bolt(int wingman, int target, int fireAt, int impactAt, int bolts) {
            this.wingman = wingman;
            this.target = target;
            this.fireAt = fireAt;
            this.impactAt = impactAt;
            this.bolts = bolts;
        }
    }
    private static final class Volley {
        int owner, born, end;
        /** 0.1.11.336: Frozen Volley (time stands at the target), the Wingmen left out (out of range), the slot links heard. */
        boolean frozen, landed;
        final List<Bolt> bolts = new ArrayList<>();
        final IntArrayList out = new IntArrayList();
        int linked;
    }
    private static final List<Volley> VOLLEYS = ClientState.perLevel(new ArrayList<>());
    /** 0.1.11.336: thread timing per Wingman slot: starts at 1 + 2 * slot ticks, grows over 3 ticks. */
    static final int LINK_START = 1, LINK_STEP = 2, LINK_GROW = 3;

    private static final class Decoy { Vec3 pos; int born, until; int[] drawn; boolean ended; int endAt; }
    private static final Int2ObjectOpenHashMap<Decoy> DECOYS = ClientState.perLevel(new Int2ObjectOpenHashMap<>());
    private static final List<Vec3> PENDING_REFLECT = ClientState.perLevel(new ArrayList<>());
    /** 0.1.11.335: where the own blink would land (null: none). */
    private static Vec3 landing;
    private static int now;

    static {
        ClientState.onLevelEnd(() -> {
            landing = null;
            LIGHT.clear();
        });
    }

    static float fx() { return FcsClientConfig.quantumFx(); }

    private static double time() { return FieldPipeline.now(); }

    private static Entity entity(int id) {
        var level = Minecraft.getInstance().level;
        return level == null ? null : level.getEntity(id);
    }

    private static ActionField.Place place(int id) {
        return () -> {
            Entity e = entity(id);
            return e == null ? null : FlightLight.place(e);
        };
    }

    private static boolean self(int id) {
        var me = Minecraft.getInstance().player;
        return me != null && me.getId() == id;
    }

    private static boolean ownEyes(int id) { return self(id) && Minecraft.getInstance().options.getCameraType().isFirstPerson(); }

    /**
     * How much light something held open gets while its suit holds others open as well: all of it for the newest, less for each one
     * before. So the one that was just called reads first, and three together are not three times as loud.
     */
    private static float share(int id, Held mine) {
        int newer = 0;
        for (Held h : new Held[]{PHASES.get(id), FIELDS.get(id), DILATIONS.get(id)})
            if (h != null && h != mine && h.until < 0 && h.since > mine.since) newer++;
        return newer == 0 ? 1 : newer == 1 ? 0.62F : 0.42F;
    }

    // ------------------------------------------------------------------ packet entry points

    static void blink(NanoPackets.Fx fx, boolean self) {
        Vec3 from = new Vec3(fx.x(), fx.y(), fx.z()), to = new Vec3(fx.a(), fx.b(), fx.c());
        if (self && fx.points().length >= 3) {
            Vec3 pv = new Vec3(fx.points()[0], fx.points()[1], fx.points()[2]);
            LocalFlight.preserveMomentum(pv);
            var me = Minecraft.getInstance().player;
            if (me != null) me.setDeltaMovement(pv);
        }
        Entity e = entity(fx.entityId());
        ActionField.blink(LIGHT, time(), from.x, from.y, from.z, to.x, to.y, to.z, e == null ? 1 : e.getBbHeight() / 1.8F, self);
    }

    /**
     * 0.1.11.335: where the own blink would land now, with the server's rules ({@code QuantumActions.blinkSpot}); null when
     * no blink is ready (no charge, too little coherence, decoherent, riding, sleeping, gliding) or nothing fits.
     */
    static Vec3 landingPreview(Minecraft mc) {
        var q = QuantumClient.sync();
        var p = mc.player;
        if (q == null || p == null || fx() <= 0 || !q.online() || q.blinkMax() <= 0 || q.blinkCharges() <= 0 || q.blinkRange() <= 0
            || q.decoherent() > 0 || q.coherence() < q.blinkCost() || p.isPassenger() || p.isSleeping() || p.isFallFlying() || p.isSpectator())
            return null;
        if (now - QuantumClient.blinkAt < 4) return null;                    // not while the last one plays
        boolean momentum = LocalFlight.isFlying()
            && (Flyers.supersonic(p)
                || LocalFlight.isSlipstream());
        double range = q.blinkRange() * (momentum ? 1.35 : 1.0);
        return QuantumActions.blinkSpot(mc.level, p, range);
    }

    /** 0.1.11.335: the own blink found no landing: rings run ahead and break on what is in the way. */
    static void blinkBlocked() {
        Minecraft mc = Minecraft.getInstance();
        var p = mc.player;
        if (p == null || mc.level == null || fx() <= 0) return;
        var q = QuantumClient.sync();
        double range = q == null || q.blinkRange() <= 0 ? 12 : q.blinkRange();
        Vec3 eye = p.getEyePosition(), dir = p.getViewVector(1.0F);
        var hit = mc.level.clip(new ClipContext(eye, eye.add(dir.scale(range)), ClipContext.Block.COLLIDER,
            ClipContext.Fluid.NONE, p));
        double dist = Mth.clamp(hit.getLocation().distanceTo(eye) - 0.1, 1.2, range);
        float dx = (float) dir.x, dy = (float) dir.y, dz = (float) dir.z;
        LIGHT.add(time(), 0.6F, (f, age, t) -> {
            float run = sat(age / 0.25F), over = sat((age - 0.25F) / 0.35F);
            double at = mix(1.4F, (float) dist, run);
            f.light(1.3F * (1 - over));
            f.cone(eye.x + dx * at, eye.y + dy * at, eye.z + dz * at, -dx, -dy, -dz, 0.40F + 1.1F * over, 1.5705F, 1 - 0.8F * over, over > 0 ? -0.8F : 0.5F, age * 40, 0.1F + 0.8F * over);
        });
    }

    static void phaseOn(int entity, int ticks, int tier) {
        Phase p = new Phase();
        p.on = now;
        p.since = time();
        p.max = Math.max(1, ticks);
        p.tier = tier;
        PHASES.put(entity, p);
        Entity e = entity(entity);
        if (e != null && !ownEyes(entity)) ActionField.phaseShift(LIGHT, time(), place(entity), e.getBbHeight(), true);
    }

    /** 0.1.11.334 {@code FX_PHASE_PASS}: rings where it went through the body, a trail behind a projectile, a hollow hum. */
    static void phasePass(NanoPackets.Fx fx) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        ActionField.phasePass(LIGHT, time(), fx.x(), fx.y(), fx.z(), fx.a(), fx.b(), fx.c());
        if (fx.targets().length > 0 && fx.targets()[0] >= 0) FREE.put(fx.targets()[0], new Trail(0.6F, now + 9, 12));
        level.playLocalSound(fx.x(), fx.y(), fx.z(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.7F, 0.5F, false);
        level.playLocalSound(fx.x(), fx.y(), fx.z(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 0.25F, 1.5F, false);
    }

    static void phaseOff(NanoPackets.Fx fx) {
        Phase p = PHASES.get(fx.entityId());
        if (p != null && p.off < 0) {
            p.off = now;
            p.until = time();
        }
        Entity e = entity(fx.entityId());
        if (e != null && !ownEyes(fx.entityId())) ActionField.phaseShift(LIGHT, time(), place(fx.entityId()), e.getBbHeight(), false);
        if (fx.b() <= 0) return;
        double y = fx.y() + 0.9;
        ActionField.phaseBlast(LIGHT, time(), fx.x(), y, fx.z(), fx.b());
        // c > 0: the Phase Counter synergy put stored damage into the wave (0.1.10.1): a second, heavier one
        if (fx.c() > 0) ActionField.front(LIGHT, time() + 0.09, fx.x(), y, fx.z(), fx.b(), 0.9F, 1.3F, 0.8F);
        struck(new Vec3(fx.x(), y, fx.z()), fx.targets(), 0.4F);
    }

    /** From a wave to each creature it reached: the disc where it met them. */
    private static void struck(Vec3 from, int[] targets, float shift) {
        for (int i = 0; i < Math.min(12, targets.length); i++) {
            Entity t = entity(targets[i]);
            if (t == null) continue;
            Vec3 at = t.position().add(0, t.getBbHeight() * 0.55, 0), d = at.subtract(from);
            if (d.lengthSqr() < 1.0E-4) continue;
            Vec3 n = d.normalize();
            double when = time() + Math.min(0.3, d.length() * 0.03);
            ActionField.push(LIGHT, when, at.x, at.y, at.z, (float) n.x, (float) n.y, (float) n.z, 0.9F, shift);
        }
    }

    static void fieldOn(int entity, float radius, int tier, boolean fresh, int low) {
        Field f = FIELDS.get(entity);
        if (f == null || f.until >= 0) {
            f = new Field();
            f.since = time() - (fresh ? 0 : 2);
            FIELDS.put(entity, f);
        }
        f.radius = Math.max(1, radius);
        f.low = low;
        f.refresh = now;
    }

    /** 0.1.11.339: true while the own field is low on coherence (the HUD bar turns amber). */
    static boolean ownFieldLow() {
        Minecraft mc = Minecraft.getInstance();
        Field f = mc.player == null ? null : FIELDS.get(mc.player.getId());
        return f != null && f.until < 0 && f.low > 0;
    }

    /** The points of a field packet as hits on the wave: each is a new source on it. */
    private static void fieldHits(NanoPackets.Fx fx, float strength, float shift, boolean stays) {
        Field f = FIELDS.get(fx.entityId());
        Vec3 c = new Vec3(fx.x(), fx.y(), fx.z());
        float[] p = fx.points();
        for (int i = 0; i + 2 < p.length; i += 3) {
            Vec3 at = new Vec3(p[i], p[i + 1], p[i + 2]), n = at.subtract(c);
            n = n.lengthSqr() < 1.0E-4 ? new Vec3(0, 1, 0) : n.normalize();
            if (f != null) {
                if (f.hits.size() >= FIELD_HITS) f.hits.remove(0);
                f.hits.add(new Hit(n, time(), strength, shift));
                if (stays) {
                    if (f.shots.size() >= FIELD_SHOTS) f.shots.remove(0);
                    f.shots.add(at);
                }
            }
            if (i >= 24) continue;   // of a hail of shots the wave shows enough
            if (stays) ActionField.caught(LIGHT, time(), at.x, at.y, at.z, (float) n.x, (float) n.y, (float) n.z);
            else ActionField.deflect(LIGHT, time(), at.x, at.y, at.z, (float) n.x, (float) n.y, (float) n.z, strength * 0.8F);
        }
    }

    /** 0.1.11.339: creatures pushed out. */
    static void fieldPush(NanoPackets.Fx fx) { fieldHits(fx, 0.7F, 0.6F, false); }

    /** 0.1.11.339: a self-propelled shot burst on the field. */
    static void fieldBurst(NanoPackets.Fx fx) {
        fieldHits(fx, 1.5F, -0.8F, false);
        float[] p = fx.points();
        for (int i = 0; i + 2 < Math.min(12, p.length); i += 3) ActionField.volleyHit(LIGHT, time(), p[i], p[i + 1], p[i + 2], 1.1F);
    }

    static void fieldCatch(NanoPackets.Fx fx) { fieldHits(fx, 1, -0.5F, true); }

    /** @param reason 0 the key, 1 switched off, 2 out of coherence */
    static void fieldOff(int entity, int reason) {
        Field f = FIELDS.get(entity);
        if (f == null || f.until >= 0) return;
        f.until = time();
        Entity e = entity(entity);
        if (e == null) return;
        Vec3 c = middle(e, 1);
        ActionField.fieldEnd(LIGHT, time(), c.x, c.y, c.z, f.radius, SuitFieldLayer.coherence(e, time()), seed(entity), reason == 2, ownEyes(entity));
    }

    static void dilationOn(int entity, float radius, int left, int max, boolean fresh) {
        Dilation d = DILATIONS.get(entity);
        if (d == null || d.until >= 0) {
            d = new Dilation();
            d.since = time() - (fresh ? 0 : 2);
            DILATIONS.put(entity, d);
            // 0.1.11.337: a bell and a low resonance
            Entity e = entity(entity);
            if (fresh && e != null) {
                e.level().playLocalSound(e.getX(), e.getY(), e.getZ(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 0.55F, 1.5F, false);
                e.level().playLocalSound(e.getX(), e.getY(), e.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.7F, 0.5F, false);
            }
        }
        d.radius = Math.max(1, radius);
        d.left = left;
        d.max = Math.max(1, max);
        d.refresh = now;
    }

    static void dilationOff(int entity) {
        Dilation d = DILATIONS.get(entity);
        if (d == null || d.until >= 0) return;
        d.until = time();
        Entity e = entity(entity);
        if (e == null) return;
        // time runs again: a blue front, and what was held flies on with a blue trail
        Vec3 c = middle(e, 1);
        ActionField.front(LIGHT, time(), c.x, c.y, c.z, d.radius * 1.05F, 0.8F, 0.75F, 0.7F);
        for (Projectile pr : e.level().getEntitiesOfClass(Projectile.class, new AABB(c, c).inflate(d.radius), x -> x.distanceToSqr(c) <= d.radius * d.radius))
            if (pr.getOwner() != e) FREE.put(pr.getId(), new Trail(0.85F, now + 8, 6));
    }

    static void volley(NanoPackets.Fx fx, boolean self) {
        Volley v = new Volley();
        v.owner = fx.entityId();
        v.born = now;
        v.frozen = fx.b() > 0.5F;
        int[] ids = fx.targets();
        float[] t = fx.points();
        int end = now;
        for (int i = 0, j = 0; i + 1 < ids.length; i += 2) {
            if (ids[i + 1] < 0) {   // 0.1.11.336: out of range
                v.out.add(ids[i]);
                continue;
            }
            if (j + 2 >= t.length) continue;
            Bolt b = new Bolt(ids[i], ids[i + 1], now + Math.round(t[j]), now + Math.round(t[j + 1]), Math.max(1, Math.round(t[j + 2])));
            j += 3;
            v.bolts.add(b);
            end = Math.max(end, b.impactAt);
        }
        v.end = Math.max(end, now + LINK_START + LINK_STEP * (v.bolts.size() + v.out.size()) + 14) + 2;
        VOLLEYS.add(v);
    }

    /** 0.1.11.336: the own volley was refused: no target (0): waves run out ahead and meet nothing; no Wingman (1): a thread breaks. */
    static void volleyRefused(int kind) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || fx() <= 0) return;
        Vec3 eye = mc.player.getEyePosition(), d = mc.player.getViewVector(1.0F);
        if (kind == 0) {
            Vec3 at = eye.add(d.scale(3));
            ActionField.push(LIGHT, time(), at.x, at.y - 0.3, at.z, (float) d.x, (float) d.y, (float) d.z, 13, -0.6F);
            return;
        }
        Vec3 from = eye.add(d.scale(0.9)).add(0, -0.45, 0), to = from.add(d.scale(2.4)).add(0, 0.9, 0);
        LIGHT.add(time(), 0.7F, (f, age, t) -> thread(f, from, to, 0.65F * sat(age / 0.3F), 1.2F * (1 - smooth(0.4F, 1, t)), -0.7F, 1 - smooth(0.35F, 0.8F, t)));
    }

    static void decohere(int entity, int ticks) {
        Entity e = entity(entity);
        SuitFieldLayer.lost(entity, Math.max(20, ticks) / 20F);
        ActionField.decohere(LIGHT, time(), place(entity), e == null ? 1.8F : e.getBbHeight(), self(entity));
        if (!self(entity) && e != null) ActionField.recohere(LIGHT, time() + Math.max(20, ticks) / 20.0, place(entity), e.getBbHeight());   // only the wearer is told
    }

    static void recohere(int entity) {
        Entity e = entity(entity);
        SuitFieldLayer.found(entity);
        if (e != null && !ownEyes(entity)) ActionField.recohere(LIGHT, time(), place(entity), e.getBbHeight());
    }

    // ---- 0.1.10.1 synergies and combos

    /** 0 quantum tunnel, 1 frozen volley, 2 static barrage, 3 a blink that keeps the momentum, 4 kinetic release. */
    static void combo(int entity, int kind) {
        Entity e = entity(entity);
        if (e == null) return;
        Vec3 c = middle(e, 1), d = e.getViewVector(1);
        boolean eyes = ownEyes(entity);
        float dx = (float) d.x, dy = (float) d.y, dz = (float) d.z;
        switch (kind) {
            case 0 -> { if (!eyes) ActionField.phaseShift(LIGHT, time() + 0.1, place(entity), e.getBbHeight(), true); }
            case 1 -> ActionField.front(LIGHT, time(), c.x, c.y, c.z, 4.5F, -0.8F, 0.8F, 0.7F);
            case 3 -> ActionField.push(LIGHT, time(), c.x + dx, c.y + dy, c.z + dz, dx, dy, dz, 6, 0.8F);
            case 4 -> {
                ActionField.push(LIGHT, time(), c.x + dx, c.y + dy, c.z + dz, dx, dy, dz, 9, -0.7F);
                ActionField.front(LIGHT, time(), c.x, c.y, c.z, 3, -0.7F, 0.7F, 0.5F);
            }
            default -> ActionField.front(LIGHT, time(), c.x, c.y, c.z, 5, 0.6F, 1, 0.6F);
        }
    }

    static void resonance(NanoPackets.Fx fx) {
        ActionField.resonance(LIGHT, time(), fx.x(), fx.y(), fx.z(), fx.a());
        struck(new Vec3(fx.x(), fx.y(), fx.z()), fx.targets(), -0.5F);
    }

    static void decoy(NanoPackets.Fx fx) {
        Decoy d = new Decoy();
        d.pos = new Vec3(fx.x(), fx.y(), fx.z());
        d.born = now;
        d.until = now + Math.max(1, (int) fx.a());
        d.drawn = fx.targets();
        DECOYS.put(fx.entityId(), d);
    }

    static void decoyEnd(int entity) {
        Decoy d = DECOYS.get(entity);
        if (d == null || d.ended) return;
        d.ended = true;
        d.endAt = now;
        double[] at = {d.pos.x, d.pos.y, d.pos.z};
        ActionField.decohere(LIGHT, time(), () -> at, 1.8F, false);
    }

    static void barrage(NanoPackets.Fx fx) {
        float[] p = fx.points();
        for (int i = 0; i + 2 < p.length; i += 3) PENDING_REFLECT.add(new Vec3(p[i], p[i + 1], p[i + 2]));
    }

    // ------------------------------------------------------------------ tick

    static void tick(Minecraft mc, int ticks) {
        now = ticks;
        if (mc.level == null) return;
        if ((now & 1) == 0) landing = landingPreview(mc);
        FREE.int2ObjectEntrySet().removeIf(en -> {
            Trail t = en.getValue();
            Entity e = mc.level.getEntity(en.getIntKey());
            if (now > t.until || e == null) {
                if (!t.path.isEmpty()) t.path.removeFirst();   // it runs in
                return t.path.size() < 2;
            }
            t.add(e.position());
            return false;
        });
        // 0.1.11.339: the own field low on coherence beeps (faster under 0.4 s)
        Field own = mc.player == null ? null : FIELDS.get(mc.player.getId());
        if (own != null && own.until < 0 && own.low > 0 && now % (own.low >= 2 ? 4 : 8) == 0)
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BIT.value(), own.low >= 2 ? 1.5F : 1.2F, 0.4F));
        PHASES.values().removeIf(p -> p.off >= 0 ? now - p.off > 8 : now - p.on > p.max + 40);
        FIELDS.values().removeIf(f -> f.until >= 0 || now - f.refresh > 45);
        double time = time();
        for (Field f : FIELDS.values()) {
            f.hits.removeIf(h -> time - h.born > 1.6);
            f.strain += ((f.low >= 2 ? 0.95F : f.low > 0 ? 0.5F : 0) - f.strain) * 0.15F;
        }
        DILATIONS.values().removeIf(d -> d.until >= 0 || now - d.refresh > 45);
        WARNED.removeIf(id -> !PHASES.containsKey(id));
        // 0.1.11.334: the own end warning, a short rising tone
        Phase mine = mc.player == null ? null : PHASES.get(mc.player.getId());
        if (mine != null && mine.off < 0 && mine.max - (now - mine.on) <= WARN_TICKS && WARNED.add(mc.player.getId()))
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BEACON_ACTIVATE, 1.7F, 0.32F));
        tickDilations(mc);
        tickVolleys(mc);
        tickSynergies(mc);
    }

    /** The ticking of the own last seconds, the echoes of what is slowed, and the trails of the projectiles inside. */
    private static void tickDilations(Minecraft mc) {
        Set<Integer> seen = new HashSet<>();
        for (var e : DILATIONS.int2ObjectEntrySet()) {
            Dilation d = e.getValue();
            Entity ent = mc.level.getEntity(e.getIntKey());
            if (ent == null) continue;
            Vec3 c = middle(ent, 1);
            int left = d.left - (now - d.refresh);
            // 0.1.11.337: the own last 3 s tick like a clock (faster in the last half second)
            if (ent == mc.player) for (int tock : TOCKS) {
                if (left <= tock && d.lastTock != tock && (d.lastTock < 0 || d.lastTock > tock) && left > tock - 3) {
                    d.lastTock = tock;
                    mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_HAT.value(), tock % 40 == 0 ? 1.3F : 1.8F, 0.5F));
                }
            }
            // faint red echoes of the slowed hostile creatures (at most 12); one that stands still gets a ring at its feet
            int echoes = 0;
            d.still.clear();
            for (LivingEntity x : mc.level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(d.radius),
                    x -> x != ent && x instanceof Enemy && x.distanceToSqr(c) <= d.radius * d.radius)) {
                if (echoes >= 12) break;
                if (x.position().subtract(x.xo, x.yo, x.zo).lengthSqr() < 0.01 * 0.01) {
                    if (d.still.size() < 12) d.still.add(x);
                    continue;
                }
                if ((now + x.getId()) % 4 != 0) continue;
                NanoFx.ghost(x.getId(), x.position(), NanoFx.TIME_ECHO);
                echoes++;
            }
            for (Projectile pr : mc.level.getEntitiesOfClass(Projectile.class, new AABB(c, c).inflate(d.radius), x -> x.distanceToSqr(c) <= d.radius * d.radius)) {
                // 0.1.11.337: a projectile crossing in from outside: a ring on the rim and a sinking hum
                if (!SLOWED.containsKey(pr.getId()) && pr.getOwner() != ent && pr.distanceTo(ent) > d.radius - 2.5 && fx() > 0) {
                    Vec3 at = pr.position(), n = at.subtract(c).normalize();
                    ActionField.caught(LIGHT, time(), at.x, at.y, at.z, (float) n.x, (float) n.y, (float) n.z);
                    mc.level.playLocalSound(at.x, at.y, at.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.35F, 1.5F, false);
                }
                SLOWED.computeIfAbsent(pr.getId(), k -> new Trail(-0.75F, Integer.MAX_VALUE, 24)).add(pr.position());
                seen.add(pr.getId());
            }
        }
        SLOWED.keySet().removeIf((int id) -> !seen.contains(id));
    }

    private static void tickVolleys(Minecraft mc) {
        for (Iterator<Volley> it = VOLLEYS.iterator(); it.hasNext(); ) {
            Volley v = it.next();
            if (now > v.end) {
                it.remove();
                continue;
            }
            // 0.1.11.336: each Wingman answers when its thread reaches it (a light beep, pitch rising by slot)
            while (v.linked < v.bolts.size() && now >= v.born + LINK_START + LINK_STEP * v.linked + LINK_GROW) {
                Entity w = mc.level.getEntity(v.bolts.get(v.linked).wingman);
                if (w != null) mc.level.playLocalSound(w.getX(), w.getEyeY(), w.getZ(), SoundEvents.NOTE_BLOCK_BIT.value(),
                    SoundSource.NEUTRAL, 0.35F, 1.6F + 0.12F * v.linked, false);
                v.linked++;
            }
            List<Vec3> landed = new ArrayList<>();
            for (Bolt b : v.bolts) {
                if (b.hit || now < b.impactAt) continue;
                b.hit = true;
                Entity t = mc.level.getEntity(b.target);
                if (t == null) continue;
                Vec3 at = t.position().add(0, t.getBbHeight() * 0.55, 0);
                if (landed.contains(at)) continue;
                landed.add(at);
                ActionField.volleyHit(LIGHT, time(), at.x, at.y, at.z, 1.1F + t.getBbWidth() * 0.6F);
            }
            // 0.1.11.336: all bolts land at once: one heavier shake, one deep layered boom; and one state joins the targets
            if (landed.isEmpty() || v.landed) continue;
            v.landed = true;
            Vec3 c = Vec3.ZERO;
            for (int i = 0; i < landed.size(); i++) {
                Vec3 p = landed.get(i);
                c = c.add(p.scale(1.0 / landed.size()));
                if (i > 0) {
                    Vec3 q = landed.get(i - 1);
                    ActionField.volley(LIGHT, time(), new double[]{q.x, q.y, q.z}, new double[]{p.x, p.y, p.z}, v.frozen);
                }
            }
            BladeShake.add(c, landed.size() > 1 ? 0.9F : 0.75F, 8);   // 0.1.11.304 (B4), heavier
            mc.level.playLocalSound(c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.45F, 1.7F, false);
            mc.level.playLocalSound(c.x, c.y, c.z, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.PLAYERS, 0.5F, 0.7F, false);
        }
    }

    // ------------------------------------------------------------------ 0.1.10.1 synergy timeline

    /** Link threads on a body: the heights (share of the body height) of the two linked pieces and the synergy colour. */
    private record LinkThread(float h0, float h1, int color, int index) { }
    private static final Int2ObjectOpenHashMap<List<LinkThread>> THREADS = ClientState.perLevel(new Int2ObjectOpenHashMap<>());

    private static void tickSynergies(Minecraft mc) {
        DECOYS.int2ObjectEntrySet().removeIf(e -> {
            Decoy d = e.getValue();
            return d.ended ? now - d.endAt > 10 : now > d.until + 20;
        });
        // the decoy hologram: a flickering afterimage of its owner at the decoy point
        for (var e : DECOYS.int2ObjectEntrySet()) {
            Decoy d = e.getValue();
            if (!d.ended && (now - d.born) % 4 == 0) NanoFx.ghost(e.getIntKey(), d.pos, NanoFx.QUANTUM);
        }
        // reflected shots: find the projectiles at the reported points, then follow them for a second and a half
        for (Vec3 at : PENDING_REFLECT)
            for (Projectile p : mc.level.getEntitiesOfClass(Projectile.class, new AABB(at, at).inflate(1.2))) {
                FREE.put(p.getId(), new Trail(0.8F, now + 30, 16));
                break;
            }
        PENDING_REFLECT.clear();
        // link threads of the players near (every 5 ticks)
        if (now % 5 == 0 && mc.player != null) {
            THREADS.clear();
            int n = 0;
            for (Player p : mc.level.players()) {
                if (p.distanceToSqr(mc.player) > 48 * 48 || p.isInvisible()) continue;
                List<String> keys = p == mc.player ? QuantumClient.activeLinks
                    : QuantumLinks.activeKeys(p);
                if (keys.isEmpty()) continue;
                List<LinkThread> list = new ArrayList<>();
                int i = 0;
                for (String key : keys) {
                    String[] u = QuantumLinks.units(key);
                    if (u == null) continue;
                    var s = QuantumSynergy.byId(key);
                    list.add(new LinkThread(height(p, u[0]), height(p, u[1]), s == null ? 0x9EF0FF : s.color, i++));
                }
                THREADS.put(p.getId(), list);
                if (++n >= 8) break;
            }
        }
    }

    /** Height share of the worn piece that carries a unit: helmet 0.9, chestplate 0.62, leggings 0.38, boots 0.1. */
    private static float height(Player p, String key) {
        var unit = UnitRef.byKey(key);
        if (unit == null) return 0.62F;
        var piece = SuitModules.wornPieceWith(p, unit);
        var slot = SuitModules.slotOf(piece);
        if (slot == null) return 0.62F;
        return switch (slot) {
            case HEAD -> 0.9F;
            case LEGS -> 0.38F;
            case FEET -> 0.1F;
            default -> 0.62F;
        };
    }

    // ------------------------------------------------------------------ the body out of phase

    /** Phase-shift look of a player: [0] body visibility, [1] light of its interference, [2] how much it bends; null when not phased. */
    static float[] phaseLook(Player player, float partial) {
        Phase p = PHASES.get(player.getId());
        if (p == null) return null;
        float t = now + partial;
        if (p.off < 0) {
            float in = smooth(0, 4, t - p.on);
            // 0.1.11.334: the last ticks the body flickers back in, a frame solid, a frame not
            float body = p.max - (t - p.on) <= WARN_TICKS ? ((int) (t * 2) & 1) : 1 - in;
            return new float[]{body, (0.75F + 0.6F * (1 - in)) * fx(), in};
        }
        float out = sat((t - p.off) / 6F);
        return new float[]{smooth(0, 1, out), (1 - out) * 1.2F * fx(), 1 - out};
    }

    /** 0.1.11.334: true when the phased {@code player} shows its solid body this frame (always when not phased). */
    static boolean solidThisFrame(Player player, float partial) {
        float[] look = phaseLook(player, partial);
        if (look == null) return true;
        return look[0] >= 0.999F || look[0] > 0.001F && (NanoFx.hash(player.getId() * 31, (int) ((now + partial) * 2)) % 100) < look[0] * 100;
    }

    /** 0.1.11.334: the light of the interference on the own arm this frame (ARGB), 0 when not phased. */
    static int armLight(Player player, float partial) {
        float[] look = phaseLook(player, partial);
        if (look == null || look[1] <= 0.01F) return 0;
        float[] c = shiftColor(0.25F + 0.35F * (float) Math.sin((now + partial) * 0.35F));
        return Math.round(sat(look[1]) * 230) << 24 | Math.round(c[0] * 255) << 16 | Math.round(c[1] * 255) << 8 | Math.round(c[2] * 255);
    }

    // ------------------------------------------------------------------ what the field shows in this frame

    private static Vec3 middle(Entity e, float partial) { return e.getPosition(partial).add(0, e.getBbHeight() * 0.5, 0); }

    /** Where in the endless pattern the field of a suit lies: two suits do not show the same one. */
    private static float seed(int entity) { return (entity * 7 & 63) * 0.61F; }

    static void show(FieldFrame f, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || fx() <= 0) return;
        double time = FieldPipeline.now(partial);
        float t = now + partial;
        for (var e : PHASES.int2ObjectEntrySet()) {
            Phase p = e.getValue();
            if (self(e.getIntKey())) ActionField.phaseView(f, p.off < 0 ? smooth(0, 5, t - p.on) : 1 - smooth(0, 6, t - p.off));
        }
        for (var e : FIELDS.int2ObjectEntrySet()) {
            Entity ent = mc.level.getEntity(e.getIntKey());
            if (ent != null) field(f, ent, e.getValue(), partial, time);
        }
        for (var e : DILATIONS.int2ObjectEntrySet()) {
            Entity ent = mc.level.getEntity(e.getIntKey());
            if (ent == null) continue;
            Dilation d = e.getValue();
            Vec3 c = middle(ent, partial);
            float was = f.strength;
            f.strength *= share(e.getIntKey(), d);
            ActionField.dilation(f, c.x, c.y, c.z, d.radius, (float) (time - d.since), sat((d.left - (now - d.refresh) - partial) / d.max), ent.getPosition(partial).y);
            for (LivingEntity x : d.still) if (x.isAlive()) held(f, x.getPosition(partial), x.getBbWidth() * 0.75F + 0.12F);
            f.strength = was;
        }
        for (Trail trail : SLOWED.values()) trail(f, trail);
        for (Trail trail : FREE.values()) trail(f, trail);
        if (landing != null) landing(f, mc);
        for (Volley v : VOLLEYS) volley(f, v, t, partial, mc);
        for (Decoy d : DECOYS.values()) if (!d.ended) decoy(f, d, partial, mc);
        links(f, partial, mc);
        datalink(f, partial, mc);
        guided(f, partial, mc);
        LIGHT.show(f, time);
    }

    private static void field(FieldFrame f, Entity ent, Field fl, float partial, double time) {
        Vec3 c = middle(ent, partial);
        boolean inside = f.distanceTo(c.x, c.y, c.z) < fl.radius;
        int first = f.impacts(), count = 0;
        for (Hit h : fl.hits) if (f.impacts() < FieldFrame.IMPACTS) {
            f.hit((float) h.n.x, (float) h.n.y, (float) h.n.z, (float) Math.max(0, time - h.born), h.strength, h.shift);
            count++;
        }
        float was = f.strength, share = share(ent.getId(), fl);
        f.strength *= share;
        ActionField.field(f, c.x, c.y, c.z, fl.radius, SuitFieldLayer.coherence(ent, time), (float) (time - fl.since), fl.strain, seed(ent.getId()), inside, first, count);
        // what hangs in the wall: standing, so its light is red
        for (Vec3 s : fl.shots) {
            Vec3 out = s.subtract(c), n = out.lengthSqr() < 1.0E-4 ? new Vec3(0, 1, 0) : out.normalize();
            float[] col = shiftColor(-0.7F);
            f.tint(col[0], col[1], col[2], 1.2F);
            f.segment(FieldFrame.THREAD, s.x, s.y, s.z, s.x + n.x * 0.55, s.y + n.y * 0.55, s.z + n.z * 0.55, 0.03F, 0.012F, 1, 0.1F, 0);
        }
        f.strength = was;
    }

    /** Round the feet of someone whose time runs slowly and who does not move: a red ring that hardly turns. */
    private static void held(FieldFrame f, Vec3 at, float r) {
        float[] c = shiftColor(-0.7F);
        FieldFrame.Strand ring = f.tint(c[0], c[1], c[2], 0.55F).strand(FieldFrame.THREAD, 0.1F, 1, f.time * 0.6F, 0);
        for (int i = 0; i <= 16; i++) {
            double a = i * Math.PI / 8;
            ring.point(at.x + Math.cos(a) * r, at.y + 0.06, at.z + Math.sin(a) * r, 0.022F, 1);
        }
        ring.end();
    }

    /** Behind something that flies: its light stays in the air for a moment. */
    private static void trail(FieldFrame f, Trail trail) {
        if (trail.path.size() < 2) return;
        FieldFrame.Strand line = f.light(1.5F).strand(FieldFrame.FILAMENT, 0.3F, 1, f.time * 12, 0.6F);
        int i = 0, n = trail.path.size() - 1;
        for (Vec3 p : trail.path) {
            float u = (float) i++ / n;
            float[] c = shiftColor(trail.shift * (0.4F + 0.6F * u));
            line.point(p.x, p.y, p.z, 0.02F + 0.03F * u, u * u, c[0], c[1], c[2]);
        }
        line.end();
    }

    /** 0.1.11.335: where the own blink would land: rings that run together on the ground, and a thin line as high as the wearer. */
    private static void landing(FieldFrame f, Minecraft mc) {
        Vec3 at = landing;
        float far = (float) f.distanceTo(at.x, at.y, at.z), near = smooth(1.2F, 3, far);
        if (near <= 0) return;
        f.light(0.55F * near);
        f.ground(FieldFrame.INWARD, at.x, at.y + 0.02, at.z, 1.15F, f.time * 6, 1, 0.5F, 0, 0, 0, 0);
        float[] c = shiftColor(0.5F);
        f.tint(c[0], c[1], c[2], 0.55F * near);
        double h = mc.player == null ? 1.8 : mc.player.getBbHeight();
        f.segment(FieldFrame.THREAD, at.x, at.y + 0.05, at.z, at.x, at.y + h, at.z, 0.010F + 0.0012F * far, 0.010F + 0.0012F * far, 1, 0.15F, f.time * 6);
    }

    /** A thread of one state: the pulse runs from both ends at once. @param grow how much of the way it has reached */
    private static void thread(FieldFrame f, Vec3 a, Vec3 b, float grow, float light, float shift, float coherence) {
        if (light <= 0.01F || grow <= 0) return;
        Vec3 d = b.subtract(a).scale(grow);
        double way = d.length();
        if (way < 0.05) return;
        float[] c = shiftColor(shift);
        FieldFrame.Strand line = f.light(light).strand(FieldFrame.FILAMENT, 0.3F, coherence, f.time * 26, 0.7F);
        int n = (int) Mth.clamp(way * 1.5, 8, 32);
        float run = f.time * 1.7F % 1 * 0.5F, loose = (1 - coherence) * 0.22F;
        for (int i = 0; i <= n; i++) {
            float u = (float) i / n, pulse = (float) Math.exp(-Math.pow((Math.min(u, 1 - u) - run) / 0.06, 2));
            double w = loose * Math.sin(u * 23 + f.time * 9) * Math.sin(u * Math.PI);
            line.point(a.x + d.x * u + w, a.y + d.y * u - w * 0.6, a.z + d.z * u + w * 0.8, 0.018F + 0.03F * pulse, 0.45F + 1.1F * pulse, c[0], c[1], c[2]);
        }
        line.end();
    }

    private static void volley(FieldFrame f, Volley v, float t, float partial, Minecraft mc) {
        Entity owner = mc.level.getEntity(v.owner);
        float age = t - v.born, shift = v.frozen ? -0.55F : 0.5F;
        // from the relay on the chest, not from the eyes
        Vec3 chest = owner == null ? null : ownEyes(v.owner) ? owner.getEyePosition(partial).add(owner.getViewVector(partial).scale(0.7)).add(0, -0.5, 0) : middle(owner, partial).add(0, 0.3, 0);
        for (int slot = 0; chest != null && slot < v.bolts.size() + v.out.size(); slot++) {
            boolean out = slot >= v.bolts.size();
            Entity w = mc.level.getEntity(out ? v.out.getInt(slot - v.bolts.size()) : v.bolts.get(slot).wingman);
            float since = age - LINK_START - LINK_STEP * slot, grow = sat(since / LINK_GROW);
            if (w == null || grow <= 0) continue;
            // 0.1.11.336: one out of range: the thread does not reach it and falls apart
            if (out) thread(f, chest, middle(w, partial), 0.55F * grow, 1.2F * (1 - sat((since - LINK_GROW) / 9)), -0.8F, 1 - sat((since - 1) / 6));
            else thread(f, chest, middle(w, partial), grow, 1.1F * (1 - sat(age / 30)), shift, 1);
        }
        for (Bolt b : v.bolts) {
            Entity w = mc.level.getEntity(b.wingman), target = mc.level.getEntity(b.target);
            if (target == null || t >= b.impactAt) continue;
            Vec3 aim = target.getPosition(partial).add(0, target.getBbHeight() * 0.55, 0);
            float left = sat((b.impactAt - t) / Math.max(1, b.impactAt - v.born));
            // the ring over the target closes in; at the body they strike
            float ring = target.getBbWidth() * 0.6F + 0.2F + 1.7F * left;
            f.light(0.95F);
            f.cone(aim.x, aim.y, aim.z, 0, 1, 0, ring, 1.5705F, 1, v.frozen ? -0.7F : mix(1, -0.2F, left), f.time * 14, ring * 0.72F);
            if (v.frozen) f.ground(FieldFrame.DIAL, aim.x, target.getPosition(partial).y, aim.z, 2.1F, f.time, 1, -0.55F, 0, 0, 0, left);
            if (w == null) continue;
            Vec3 muzzle = w.getEyePosition(partial), d = aim.subtract(muzzle);
            if (d.lengthSqr() < 0.01) continue;
            Vec3 n = d.normalize();
            if (t < b.fireAt) {   // the light gathers before the shot
                float k = sat((t - v.born) / Math.max(1, b.fireAt - v.born));
                f.light(0.4F + 0.9F * k);
                f.cone(muzzle.x + n.x * 0.6, muzzle.y + n.y * 0.6, muzzle.z + n.z * 0.6, (float) n.x, (float) n.y, (float) n.z, 0.75F - 0.45F * k, 1.5705F, 1, k, -f.time * 20, 0.05F);
                continue;
            }
            float u = sat((t - b.fireAt) / Math.max(1, b.impactAt - b.fireAt));
            Vec3 side = n.cross(new Vec3(0, 1, 0));
            side = side.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : side.normalize();
            for (int k = 0; k < b.bolts; k++) {
                float spread = k - (b.bolts - 1) / 2F;
                Vec3 p1 = muzzle.add(0, 2.2 + Math.abs(spread) * 0.8, 0).add(side.scale(spread * 2.4));
                Vec3 p2 = aim.add(0, 2.6, 0).add(side.scale(spread * 1.1));
                FieldFrame.Strand line = f.light(2.4F).strand(FieldFrame.FILAMENT, 0.25F, 1, f.time * 40 + k, 0.8F);
                for (int s = 0; s <= 12; s++) {   // blue where it goes, red where it was
                    float back = s / 12F;
                    Vec3 q = bezier(muzzle, p1, p2, aim, Math.max(0, u - back * 0.34F));
                    float[] c = shiftColor(v.frozen ? -0.3F - 0.6F * back : mix(0.9F, -0.7F, back));
                    line.point(q.x, q.y, q.z, 0.085F * (1 - back) + 0.015F, (1 - back) * (1 - back), c[0], c[1], c[2]);
                }
                line.end();
            }
        }
    }

    private static Vec3 bezier(Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, float u) {
        float v = 1 - u;
        return p0.scale(v * v * v).add(p1.scale(3 * v * v * u)).add(p2.scale(3 * v * u * u)).add(p3.scale(u * u * u));
    }

    /** Afterimage Decoy: two soles of light where nobody stands, and the threads of attention that lead to it. */
    private static void decoy(FieldFrame f, Decoy d, float partial, Minecraft mc) {
        f.light(0.8F);
        f.ground(FieldFrame.PAIR, d.pos.x, d.pos.y + 0.02, d.pos.z, 2.2F, f.time * 5, 0.8F, -0.2F, 0.35F, 0, 0, 1.1F);
        if (d.drawn == null) return;
        for (int i = 0; i < Math.min(12, d.drawn.length); i++) {
            Entity e = mc.level.getEntity(d.drawn[i]);
            if (e != null) thread(f, e.getPosition(partial).add(0, e.getBbHeight() * 0.7, 0), d.pos.add(0, 1, 0), 1, 0.45F, -0.6F, 0.7F);
        }
    }

    /** Linked units: a thread of light winds around the body from the one piece to the other (not for the own eyes). */
    private static void links(FieldFrame f, float partial, Minecraft mc) {
        for (var e : THREADS.int2ObjectEntrySet()) {
            Entity p = mc.level.getEntity(e.getIntKey());
            if (p == null || ownEyes(e.getIntKey()) || f.distanceTo(p.getX(), p.getY() + 1, p.getZ()) > 28) continue;
            Vec3 base = p.getPosition(partial);
            float h = p.getBbHeight(), r = p.getBbWidth() * 0.5F + 0.16F;
            for (LinkThread th : e.getValue()) {
                float y0 = th.h0() * h, y1 = th.h1() * h;
                if (Math.abs(y1 - y0) < 0.05F) y1 = y0 + 0.35F;   // two units on one piece: a short loop
                // cold light with a breath of the colour of the synergy
                float cr = mix(0.8F, (th.color() >> 16 & 255) / 255F, 0.45F), cg = mix(0.9F, (th.color() >> 8 & 255) / 255F, 0.45F), cb = mix(1, (th.color() & 255) / 255F, 0.45F);
                FieldFrame.Strand line = f.light(0.8F).strand(FieldFrame.FILAMENT, 0.3F, 1, f.time * 8 + th.index(), 0.5F);
                float run = f.time * 0.8F % 1 * 0.5F;
                for (int i = 0; i <= 20; i++) {
                    float u = i / 20F, pulse = (float) Math.exp(-Math.pow((Math.min(u, 1 - u) - run) / 0.08, 2));
                    double a = th.index() * 2.1 + u * Math.PI * 2.2 + f.time * 0.7, rr = r + 0.06 * Math.sin(u * Math.PI);
                    line.point(base.x + Math.cos(a) * rr, base.y + mix(y0, y1, u), base.z + Math.sin(a) * rr, 0.010F + 0.010F * pulse, 0.25F + 0.9F * pulse, cr, cg, cb);
                }
                line.end();
            }
        }
    }

    /** Fleet Datalink: a short mark over each creature the Wingmen see, a ring around the marked one. */
    private static void datalink(FieldFrame f, float partial, Minecraft mc) {
        // 0.1.10.2: the plain data link feeds the maps and the holo table; the world markers stay the synergy's
        if (!QuantumClient.activeLinks.contains("fleet_datalink")) return;
        for (int id : QuantumClient.DATALINK) {
            Entity e = mc.level.getEntity(id);
            if (e == null || id == QuantumClient.datalinkMarked) continue;
            Vec3 top = e.getPosition(partial).add(0, e.getBbHeight() + 0.30, 0);
            float line = 0.012F + 0.0013F * (float) f.distanceTo(top.x, top.y, top.z);
            f.light(1.1F);
            f.segment(FieldFrame.THREAD, top.x, top.y, top.z, top.x, top.y + 0.35, top.z, line, line * 0.5F, 1, 0.2F, f.time * 5);
        }
        Entity e = QuantumClient.datalinkMarked < 0 ? null : mc.level.getEntity(QuantumClient.datalinkMarked);
        if (e == null) return;
        Vec3 c = middle(e, partial);
        float r = e.getBbWidth() * 0.8F + 0.55F;
        f.light(1.1F);
        f.cone(c.x, c.y, c.z, (float) Math.sin(f.time * 1.6) * 0.35F, 1, (float) Math.cos(f.time * 1.6) * 0.35F, r, 1.5705F, 1, 0.4F, f.time * 10, r * 0.72F);
    }

    /** Ballistic Sync: the way of the next shot to each locked creature, light that runs ahead on it. */
    private static void guided(FieldFrame f, float partial, Minecraft mc) {
        if (mc.player == null || !QuantumLinks.active(mc.player, QuantumSynergy.BALLISTIC_SYNC)) return;
        List<Integer> locked = SmartGuidanceClient.locked();
        if (locked.isEmpty()) return;
        Vec3 look = mc.player.getViewVector(partial), start = mc.player.getEyePosition(partial).add(look.scale(1.2)).add(0, -0.25, 0);
        for (int id : locked) {
            Entity e = mc.level.getEntity(id);
            if (e == null) continue;
            Vec3 end = middle(e, partial);
            double d = start.distanceTo(end);
            Vec3 bend = start.add(look.scale(d * 0.45)).add(0, d * 0.08, 0);
            FieldFrame.Strand line = f.light(0.9F).strand(FieldFrame.THREAD, 0.3F, 1, -f.time * 12, 0.4F);
            for (int i = 0; i <= 24; i++) {
                float u = i / 24F, ahead = (u * 3 - f.time * 1.4F) % 1;
                float pulse = (float) Math.exp(-Math.pow(((ahead + 1) % 1 - 0.5F) / 0.16, 2));
                Vec3 q = start.scale((1 - u) * (1 - u)).add(bend.scale(2 * u * (1 - u))).add(end.scale(u * u));
                float[] c = shiftColor(0.7F * u);
                line.point(q.x, q.y, q.z, 0.012F + 0.02F * u, u * (0.2F + 0.8F * pulse), c[0], c[1], c[2]);
            }
            line.end();
        }
    }
}
