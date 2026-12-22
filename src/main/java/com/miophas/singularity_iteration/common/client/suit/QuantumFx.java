// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.client.field.ActionField;
import com.miophas.singularity_iteration.common.client.field.FieldFrame;
import com.miophas.singularity_iteration.common.client.field.FieldMoments;
import com.miophas.singularity_iteration.common.client.field.FieldPipeline;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.suit.flight.FlightLight;
import com.miophas.singularity_iteration.common.client.suit.flight.LocalFlight;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.miophas.singularity_iteration.common.suit.SuitSensorData;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;

/**
 * The deflector and the active scan of the suits, in the light of the coherent field (0.1.11.444).
 *
 * <ul>
 *   <li><b>Deflector.</b> A stopped hit is a small disc where it would have come in, blue as it is pressed together and red as it
 *       lets go, and the wave runs on over the suit ({@link SuitFieldLayer#hit}); the less is left of the shield the redder both
 *       are. When its last point is gone the pattern breaks off the body, for everyone; that it fills again after a break only its
 *       wearer is told, and sees it from outside as the pattern closing in.</li>
 *   <li><b>Active scan.</b> 0.1.11.5: passive. With an entity sensor (ESP, threat sensor, behaviour predictor, holomap) on, one
 *       wave runs out over the ground when a sensor comes on, when a hostile creature comes into range that was not seen in the
 *       last 10 s, and when the detail key goes down; at most one every 4 s, none in Special Maneuver flight. Corner brackets
 *       flash around each hostile creature it passes.</li>
 * </ul>
 * Client options {@code suit_visuals.photon_fx} and {@code suit_visuals.scan_fx}.
 */
public final class QuantumFx {
    private QuantumFx() {}

    private static final FieldMoments LIGHT = new FieldMoments();
    private static final Set<Long> SEEN = ClientState.perLevel(new HashSet<>());
    /** 0.1.11.5: minimum ticks between two sweeps, the life of one in seconds, and the ticks a hostile stays known. */
    private static final int SCAN_COOLDOWN = 80, HOSTILE_MEMORY = 200;
    private static final float SCAN_RADIUS = 24, SCAN_SECONDS = 1.5F;
    private static int ticks, scanStart = -1000;
    private static boolean wasScanning, wasDetail;
    /** Hostile entity id → last tick it was in range. */
    private static final Int2IntOpenHashMap KNOWN_HOSTILES = ClientState.perLevel(new Int2IntOpenHashMap());

    static {
        ClientState.onLevelEnd(LIGHT::clear);
    }

    /** What the field shows of it in this frame. */
    public static void show(FieldFrame f, float partial) { LIGHT.show(f, FieldPipeline.now(partial)); }

    // ------------------------------------------------------------------ deflector

    private static void deflected(Minecraft mc, SuitSensorData.Hit hit) {
        Entity e = mc.level.getEntity(hit.entityId());
        if (e == null) return;
        Vec3 n = new Vec3(hit.dx(), hit.dy(), hit.dz());
        n = n.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : n.normalize();
        float shift = FieldFrame.mix(-0.85F, 0.8F, FieldFrame.smooth(0.15F, 0.6F, hit.charge()));   // everyone can see how much is left of it
        SuitFieldLayer.hit(hit.entityId(), n, 0.6F + 0.6F * hit.strength(), shift);
        // the own eyes are inside: further out, so that it shows the direction and does not cover it
        Vec3 at = eyes(mc, e) ? e.getEyePosition().add(n.scale(1.9))
            : e.position().add(n.x * (e.getBbWidth() * 0.5 + 0.35), e.getBbHeight() * (0.55 + 0.5 * n.y), n.z * (e.getBbWidth() * 0.5 + 0.35));
        ActionField.deflect(LIGHT, FieldPipeline.now(), at.x, at.y, at.z, (float) n.x, (float) n.y, (float) n.z, eyes(mc, e) ? 0.3F * hit.strength() : hit.strength(), shift);
        mc.level.playLocalSound(at.x, at.y, at.z, mio_icif_sounds.PHOTON_BARRIER.get(), SoundSource.PLAYERS, 0.5F + 0.5F * hit.strength(), 0.95F + mc.level.random.nextFloat() * 0.1F, false);
    }

    private static boolean eyes(Minecraft mc, Entity e) { return e == mc.player && mc.options.getCameraType().isFirstPerson(); }

    /** The shield points of {@code e} are gone, or begin to come back. The own eyes see it on the visor ({@link ShieldHud}). */
    public static void shield(Entity e, boolean back) {
        Minecraft mc = Minecraft.getInstance();
        if (!FcsClientConfig.photonFx() || eyes(mc, e)) return;
        ActionField.shield(LIGHT, FieldPipeline.now(), () -> e.isRemoved() ? null : FlightLight.place(e), e.getBbHeight(), back);
    }

    // ------------------------------------------------------------------ tick

    public static void tick(Minecraft mc) {
        ticks++;
        if (mc.level == null || mc.player == null) return;
        if (FcsClientConfig.photonFx()) {
            for (SuitSensorData.Hit hit : SuitSensorData.shieldHits()) if (SEEN.add(hit.startMs() * 31 + hit.entityId())) deflected(mc, hit);
            if (SEEN.size() > 256) SEEN.clear();
        }
        scanTriggers(mc);
    }

    /** 0.1.11.5: starts a sweep on a sensor switch-on, a new hostile in range or the detail key (see the class notes). */
    private static void scanTriggers(Minecraft mc) {
        boolean on = scanning();
        boolean detail = FcsClient.detailHeld();
        boolean want = on && !wasScanning || on && detail && !wasDetail;
        wasScanning = on;
        wasDetail = detail;
        if (on && ticks % 5 == 0) {
            Vec3 c = mc.player.position();
            for (LivingEntity e : mc.level.getEntitiesOfClass(LivingEntity.class, mc.player.getBoundingBox().inflate(SCAN_RADIUS),
                    x -> x instanceof Enemy && x.isAlive() && x.distanceToSqr(c) < SCAN_RADIUS * SCAN_RADIUS)) {
                int last = KNOWN_HOSTILES.getOrDefault(e.getId(), Integer.MIN_VALUE / 2);
                if (ticks - last > HOSTILE_MEMORY) want = true;
                KNOWN_HOSTILES.put(e.getId(), ticks);
            }
            if (KNOWN_HOSTILES.size() > 64) KNOWN_HOSTILES.int2IntEntrySet().removeIf(en -> ticks - en.getIntValue() > HOSTILE_MEMORY);
        }
        if (!on) KNOWN_HOSTILES.clear();
        if (want && FcsClientConfig.scanFx() && !LocalFlight.isFlying() && ticks - scanStart >= SCAN_COOLDOWN) {
            scanStart = ticks;
            scan(mc, mc.player.position());
        }
    }

    private static boolean scanning() {
        var active = FcsState.activeSet();
        return active.contains(SuitModuleType.ENTITY_ESP) || active.contains(SuitModuleType.THREAT_SENSOR)
            || active.contains(SuitModuleType.BEHAVIOR_PREDICTOR) || active.contains(SuitModuleType.HOLOMAP);
    }

    // ------------------------------------------------------------------ scan

    private static void scan(Minecraft mc, Vec3 c) {
        int rgb = FcsClientConfig.primary();
        float r = (rgb >> 16 & 255) / 255F, g = (rgb >> 8 & 255) / 255F, b = (rgb & 255) / 255F;
        LIGHT.add(FieldPipeline.now(), SCAN_SECONDS, (f, age, t) -> {
            f.light(0.42F * (1 - t));
            f.ground(FieldFrame.WAVE, c.x, c.y + 0.05, c.z, SCAN_RADIUS, t, 1, 0, 0, 0, 0, 0);
            if (mc.level == null || mc.player == null) return;
            // where the front of the wave is (ground.fsh)
            float front = SCAN_RADIUS * (1 - (1 - t) * (1 - t));
            for (LivingEntity e : mc.level.getEntitiesOfClass(LivingEntity.class, mc.player.getBoundingBox().move(c.subtract(mc.player.position())).inflate(SCAN_RADIUS + 2, 8, SCAN_RADIUS + 2),
                    x -> x.isAlive() && x instanceof Enemy)) {
                double[] at = FlightLight.place(e);
                float near = 1 - (float) Math.abs(Math.hypot(at[0] - c.x, at[2] - c.z) - front) / 1.8F;
                if (near > 0) brackets(f.tint(r, g, b, near * 1.6F), at, e.getBbWidth() * 0.5F + 0.15F, e.getBbHeight() + 0.1F);
            }
        });
    }

    /** The four corners of a frame around a creature, turned to the eye. */
    private static void brackets(FieldFrame f, double[] at, float half, float height) {
        double vx = at[0] - f.eyeX, vz = at[2] - f.eyeZ, l = Math.max(1.0E-4, Math.hypot(vx, vz)), sx = -vz / l, sz = vx / l;
        float arm = Math.min(half, height) * 0.45F, line = 0.012F + 0.0012F * (float) l;
        for (int i = 0; i < 4; i++) {
            double side = i % 2 == 0 ? -half : half, y = at[1] + (i < 2 ? 0 : height), x = at[0] + sx * side, z = at[2] + sz * side, in = -Math.signum(side) * arm;
            f.segment(FieldFrame.THREAD, x, y, z, x + sx * in, y, z + sz * in, line, line, 1, 1, 0);
            f.segment(FieldFrame.THREAD, x, y, z, x, y + (i < 2 ? arm : -arm), z, line, line, 1, 1, 0);
        }
    }
}
