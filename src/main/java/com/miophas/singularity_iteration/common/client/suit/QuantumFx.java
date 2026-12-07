// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.client.render.FxDraw;
import com.miophas.singularity_iteration.common.client.render.SiRenderTypes;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.miophas.singularity_iteration.common.suit.SuitSensorData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * Quantum suit effects (0.1.9.1), drawn after the particles with additive light.
 *
 * <ul>
 *   <li><b>Photon barrier.</b> Each deflector hit raises a geodesic barrier (a subdivided
 *       icosahedron, 80 facets) around the wearer for {@link SuitSensorData#SHIELD_HIT_MS} ms. A
 *       wave front runs over the facets from the impact direction; the edges light up as it
 *       passes, with a prism fringe (a violet and a gold copy of the edges just outside the cyan
 *       one). A lens star marks the impact point and photon motes stream into it. A crystalline
 *       chime plays. The existing hex patch at the impact stays.</li>
 *   <li><b>Photon afterglow.</b> Special Maneuver flight past the shock barrier (0.1.11.5; was 1.1 blocks per tick) leaves the
 *       spatial distortion wake and photon afterimages ({@link com.miophas.singularity_iteration.common.client.suit.nano.NanoFx#photonWake}).</li>
 *   <li><b>Active scan.</b> 0.1.11.5: passive. With an entity sensor (ESP, threat sensor, behaviour predictor,
 *       holomap) on, one sweep runs when a sensor comes on, when a hostile creature comes into range that was not
 *       seen in the last 10 s, and when the detail key goes down; at most one every 4 s, none in Special Maneuver
 *       flight. The sweep is a thin horizontal radar ring at the feet with a soft trail inside, in the HUD colour.
 *       Where the front passes a hostile creature, corner brackets flash around it. (Up to 0.1.11.5 a full wire
 *       sphere with turning meridians expanded every 3 s for as long as any sensor ran.)</li>
 * </ul>
 * <p>0.1.10.30 (S-7): the barrier and the cells shine brighter where the view grazes the hull (Fresnel rim), dimmer where it
 * looks straight through; the cells at the impact flash full for the first moment of the hit.
 *
 * Client options {@code suit_visuals.photon_fx} and {@code suit_visuals.scan_fx}.
 */
public final class QuantumFx {
    private QuantumFx() {}

    /** Geodesic sphere: unit vertices and edge pairs (frequency 2 icosahedron). */
    private static final List<Vec3> VERTS = new ArrayList<>();
    private static final List<int[]> EDGES = new ArrayList<>();
    static { buildGeodesic(); }

    private static final Set<Long> SEEN = new HashSet<>();
    /** 0.1.11.5: minimum ticks between two sweeps, the sweep life, and the time a hostile stays known. */
    private static final int SCAN_COOLDOWN = 80, SCAN_TICKS = 30, HOSTILE_MEMORY = 200;
    private static final float SCAN_RADIUS = 24;
    private static int ticks, scanStart = -1000;
    private static boolean wasScanning, wasDetail;
    /** Hostile entity id → last tick it was in range. */
    private static final it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap KNOWN_HOSTILES = new it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap();

    // ------------------------------------------------------------------ tick

    public static void tick(Minecraft mc) {
        ticks++;
        if (mc.level == null || mc.player == null) return;
        if (FcsClientConfig.photonFx()) {
            // new deflector hits: chime and photon motes
            for (SuitSensorData.Hit hit : SuitSensorData.shieldHits()) {
                long key = hit.startMs() * 31 + hit.entityId();
                if (!SEEN.add(key)) continue;
                Entity e = mc.level.getEntity(hit.entityId());
                if (e == null) continue;
                Vec3 c = e.position().add(0, e.getBbHeight() * 0.55, 0);
                Vec3 at = c.add(hit.dx() * (e.getBbWidth() * 0.5 + 0.45), hit.dy() * (e.getBbHeight() * 0.62 + 0.15), hit.dz() * (e.getBbWidth() * 0.5 + 0.45));
                mc.level.playLocalSound(at.x, at.y, at.z, mio_icif_sounds.PHOTON_BARRIER.get(), SoundSource.PLAYERS,
                    0.5F + 0.5F * hit.strength(), 0.95F + mc.level.getRandom().nextFloat() * 0.1F, false);
                for (int i = 0; i < 16; i++) {
                    Vec3 from = at.add(mc.level.getRandom().nextGaussian() * 0.9, mc.level.getRandom().nextGaussian() * 0.9, mc.level.getRandom().nextGaussian() * 0.9);
                    Vec3 v = at.subtract(from).scale(0.16);
                    mc.level.addParticle(ParticleTypes.END_ROD, from.x, from.y, from.z, v.x, v.y, v.z);
                }
            }
            if (SEEN.size() > 256) SEEN.clear();
            // photon afterglow of fast maneuver flight (all players near)
            // 0.1.11.5: only past the shock barrier and half as often (it used to start at 1.1 blocks/t every 6 ticks and
            // buried the flyer in afterimages in third person)
            if (ticks % 12 == 0 && FcsClientConfig.classicFlightFx()) {   // 0.1.11.63 (Q2): no afterimages in the constructivist style
                for (Player p : mc.level.getEntitiesOfClass(Player.class, mc.player.getBoundingBox().inflate(128))) {
                    if (!ManeuverModeClient.inManeuver(p) || !ManeuverModeClient.supersonic(p)) continue;
                    Vec3 v = p.position().subtract(p.xo, p.yo, p.zo);
                    com.miophas.singularity_iteration.common.client.suit.nano.NanoFx.photonWake(p.getId(), p.position(), v.normalize());
                }
            }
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
                    x -> x instanceof net.minecraft.world.entity.monster.Enemy && x.isAlive() && x.distanceToSqr(c) < SCAN_RADIUS * SCAN_RADIUS)) {
                int last = KNOWN_HOSTILES.getOrDefault(e.getId(), Integer.MIN_VALUE);
                if (ticks - last > HOSTILE_MEMORY) want = true;
                KNOWN_HOSTILES.put(e.getId(), ticks);
            }
            if (KNOWN_HOSTILES.size() > 64) KNOWN_HOSTILES.int2IntEntrySet().removeIf(en -> ticks - en.getIntValue() > HOSTILE_MEMORY);
        }
        if (!on) KNOWN_HOSTILES.clear();
        if (want && FcsClientConfig.scanFx() && !ManeuverModeClient.isFlying() && ticks - scanStart >= SCAN_COOLDOWN) scanStart = ticks;
    }

    private static boolean scanning() {
        var active = FcsState.activeSet();
        return active.contains(SuitModuleType.ENTITY_ESP) || active.contains(SuitModuleType.THREAT_SENSOR)
            || active.contains(SuitModuleType.BEHAVIOR_PREDICTOR) || active.contains(SuitModuleType.HOLOMAP);
    }

    // ------------------------------------------------------------------ render

    public static void render(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        boolean photon = FcsClientConfig.photonFx();
        float scanAge = ticks - scanStart + Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        boolean scan = FcsClientConfig.scanFx() && scanAge < SCAN_TICKS;
        List<SuitSensorData.Hit> hits = photon ? SuitSensorData.shieldHits() : List.of();
        if (hits.isEmpty() && !scan) return;
        float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer vc = com.miophas.singularity_iteration.common.client.render.SiFxBuffers.glow(buffers);
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f m = pose.last().pose();
        long now = System.currentTimeMillis();
        boolean firstPerson = mc.options.getCameraType().isFirstPerson();
        for (SuitSensorData.Hit hit : hits) {
            Entity e = mc.level.getEntity(hit.entityId());
            if (e == null) continue;
            if (firstPerson && e == mc.player) continue;          // no shell over the camera
            barrier(vc, m, e, hit, now, cam, partial, event);
        }
        if (scan) scanSphere(vc, m, mc, scanAge / SCAN_TICKS, cam, partial, event);
        com.miophas.singularity_iteration.common.client.render.SiFxBuffers.endGlow(buffers);
        pose.popPose();
    }

    /** Geodesic photon barrier of one hit. */
    private static void barrier(VertexConsumer vc, Matrix4f m, Entity e, SuitSensorData.Hit hit, long now, Vec3 cam, float partial,
                                RenderLevelStageEvent event) {
        float age = hit.age(now);
        if (age >= 1) return;
        float flash = FcsClientConfig.flashScale();
        Vec3 c = e.getPosition(partial).add(0, e.getBbHeight() * 0.55, 0);
        double rx = e.getBbWidth() * 0.5 + 0.55, ry = e.getBbHeight() * 0.62 + 0.25;
        Vec3 impact = new Vec3(hit.dx(), hit.dy(), hit.dz());
        if (impact.lengthSqr() < 1.0E-4) impact = new Vec3(0, 0, 1);
        impact = impact.normalize();
        float front = age * 2.6F;                                  // wave front, in radians from the impact
        float fade = (1 - age) * (0.5F + 0.5F * hit.strength()) * flash;
        // 0.1.10.1: hex cell shield in the colour of the suit charge (cyan, amber below 50 %, red below 25 %)
        hexCells(vc, m, c, rx, ry, impact, front, fade, age, hit, cam);
        // the prism fringe of the photon barrier stays as a faint outer shell on the wave front
        float[][] fringe = {{0.72F, 0.48F, 1.0F, 1.06F}, {1.0F, 0.84F, 0.4F, 0.95F}};
        for (float[] f : fringe) {
            float scale = f[3];
            for (int ei = 0; ei < EDGES.size(); ei++) {
                int[] edge = EDGES.get(ei);
                Vec3 a = VERTS.get(edge[0]), b = VERTS.get(edge[1]);
                double[] mid = EDGE_MIDS[ei];
                float angle = (float) Math.acos(Mth.clamp(mid[0] * impact.x + mid[1] * impact.y + mid[2] * impact.z, -1, 1));
                float wave = Mth.clamp(1 - Math.abs(angle - front) * 2.2F, 0, 1);
                float alpha = wave * fade * 0.4F * rim(c, mid[0], mid[1], mid[2], rx, ry, cam);
                if (alpha < 0.02F) continue;
                FxDraw.line(vc, m, c.x + a.x * rx * scale, c.y + a.y * ry * scale, c.z + a.z * rx * scale,
                    c.x + b.x * rx * scale, c.y + b.y * ry * scale, c.z + b.z * rx * scale, cam, 0.018F, f[0], f[1], f[2], alpha);
            }
        }
        // lens star at the impact point and the inner glow of the struck facet
        Vec3 at = c.add(impact.x * rx, impact.y * ry, impact.z * rx);
        float hot = Mth.clamp(1 - age * 2.5F, 0, 1) * flash;
        if (hot > 0.02F) {
            FxDraw.star(vc, m, at, new org.joml.Vector3f(Minecraft.getInstance().gameRenderer.getMainCamera().leftVector()), new org.joml.Vector3f(Minecraft.getInstance().gameRenderer.getMainCamera().upVector()), 0.6F + 0.4F * hit.strength(),
                0.75F, 0.95F, 1.0F, hot);
            FxDraw.ring(vc, m, at, impact, 0.1F + age * 1.4F, 0.18F, 0.55F, 0.9F, 1.0F, hot * 0.8F, 24);
        }
    }

    /** 0.1.10.1: cell centres of the hex shield (a frequency-4 geodesic sphere, 162 cells: 150 hexagons and 12 pentagon spots). */
    private static final List<Vec3> CELLS = new ArrayList<>();
    /** 0.1.10.30: per cell the six corner directions (unit sphere, x y z each), the first tangent and the hash. */
    private static double[][] CORNERS, TANGENTS;
    private static int[] HASHES;
    /** 0.1.10.30: per geodesic edge its unit midpoint direction. */
    private static double[][] EDGE_MIDS;
    static {
        buildCells();
        double cell = 0.135;                                           // cell radius on the unit sphere
        CORNERS = new double[CELLS.size()][18];
        TANGENTS = new double[CELLS.size()][];
        HASHES = new int[CELLS.size()];
        for (int i = 0; i < CELLS.size(); i++) {
            Vec3 v = CELLS.get(i);
            int h = (i * 0x9E3779B1) >>> 8;
            HASHES[i] = h;
            Vec3 t1 = FxDraw.perp(v), t2 = v.cross(t1).normalize();
            TANGENTS[i] = new double[]{t1.x, t1.y, t1.z};
            for (int k = 0; k < 6; k++) {
                double ang = k * Math.PI / 3 + (h % 7) * 0.05;
                Vec3 d = v.add(t1.scale(Math.cos(ang) * cell)).add(t2.scale(Math.sin(ang) * cell)).normalize();
                CORNERS[i][k * 3] = d.x;
                CORNERS[i][k * 3 + 1] = d.y;
                CORNERS[i][k * 3 + 2] = d.z;
            }
        }
        EDGE_MIDS = new double[EDGES.size()][];
        for (int e = 0; e < EDGES.size(); e++) {
            Vec3 mid = VERTS.get(EDGES.get(e)[0]).add(VERTS.get(EDGES.get(e)[1])).normalize();
            EDGE_MIDS[e] = new double[]{mid.x, mid.y, mid.z};
        }
    }

    /**
     * 0.1.10.30 (S-7): Fresnel term of the hull at the unit direction {@code (dx, dy, dz)}: 0.55 where the view looks straight
     * through the hull, up to 1.3 where it grazes it (the rim of the bubble).
     */
    static float rim(Vec3 c, double dx, double dy, double dz, double rx, double ry, Vec3 cam) {
        double px = c.x + dx * rx - cam.x, py = c.y + dy * ry - cam.y, pz = c.z + dz * rx - cam.z;
        double nx = dx / rx, ny = dy / ry, nz = dz / rx;
        double pl = Math.sqrt(px * px + py * py + pz * pz), nl = Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (pl < 1.0E-6 || nl < 1.0E-9) return 1F;
        double cos = Math.abs((px * nx + py * ny + pz * nz) / (pl * nl));
        double graze = 1 - cos;
        return (float) (0.55 + 0.75 * graze * graze);
    }

    /**
     * Hex cell shield (0.1.10.1). Each cell is a hexagon tangent to the shell around its centre.
     * Light: a faint base near the impact, plus the wave front that runs out from the impact; a
     * cell fills softly while the front crosses it. Colour by the suit charge: cyan, amber below
     * 50 %, red below 25 %. Below 50 % more and more cells are cracked: two edges missing, a
     * jagged crack across, a flicker.
     */
    static void hexCells(VertexConsumer vc, Matrix4f m, Vec3 c, double rx, double ry, Vec3 impact, float front, float fade, float age,
                         SuitSensorData.Hit hit, Vec3 cam) {
        float charge = Mth.clamp(hit.charge(), 0, 1);
        float[] col = charge >= 0.5F ? new float[]{0.36F, 0.86F, 1.0F} : charge >= 0.25F ? new float[]{1.0F, 0.66F, 0.22F} : new float[]{1.0F, 0.26F, 0.2F};
        float crackShare = charge < 0.5F ? (0.5F - charge) * 1.6F : 0F;
        long time = System.currentTimeMillis();
        double[] corner = new double[18];
        for (int i = 0; i < CELLS.size(); i++) {
            Vec3 v = CELLS.get(i);
            float angle = (float) Math.acos(Mth.clamp(v.x * impact.x + v.y * impact.y + v.z * impact.z, -1, 1));
            float wave = Mth.clamp(1 - Math.abs(angle - front) * 2.6F, 0, 1);
            float base = 0.10F + 0.22F * Mth.clamp(1 - angle / 1.1F, 0, 1);
            // 0.1.10.30: Fresnel rim, and the struck cells flash full for the first moment of the hit
            float rim = rim(c, v.x, v.y, v.z, rx, ry, cam);
            float flash = age < 0.18F && angle < 0.34F ? (1 - age / 0.18F) * (1 - angle / 0.34F) : 0F;
            float alpha = (base + wave) * fade * rim + 0.6F * flash * fade;
            if (alpha < 0.02F) continue;
            int h = HASHES[i];
            boolean cracked = crackShare > 0 && (h % 1000) / 1000F < crackShare;
            if (cracked && ((time / 70 + i) % 5 == 0)) continue;           // a cracked cell flickers out now and then
            double[] d = CORNERS[i];
            for (int k = 0; k < 6; k++) {
                corner[k * 3] = c.x + d[k * 3] * rx;
                corner[k * 3 + 1] = c.y + d[k * 3 + 1] * ry;
                corner[k * 3 + 2] = c.z + d[k * 3 + 2] * rx;
            }
            double ox = c.x + v.x * rx, oy = c.y + v.y * ry, oz = c.z + v.z * rx;
            int skipA = cracked ? h % 6 : -1, skipB = cracked ? (h / 6 + 2) % 6 : -1;
            for (int k = 0; k < 6; k++) {
                if (k == skipA || k == skipB) continue;
                int n = (k + 1) % 6;
                FxDraw.line(vc, m, corner[k * 3], corner[k * 3 + 1], corner[k * 3 + 2], corner[n * 3], corner[n * 3 + 1], corner[n * 3 + 2],
                    cam, 0.02F, col[0], col[1], col[2], alpha);
            }
            float fill = Math.max(wave > 0.05F ? wave : 0F, flash);
            if (fill > 0.05F) {                                          // the front fills the cell softly (and the flash fully)
                float centreA = (0.28F * (wave > 0.05F ? wave : 0F) + 0.5F * flash) * fade, edgeA = (0.06F * (wave > 0.05F ? wave : 0F) + 0.2F * flash) * fade;
                for (int k = 0; k < 6; k++) {
                    int n = (k + 1) % 6;
                    put(vc, m, ox, oy, oz, col, centreA);
                    put(vc, m, corner[k * 3], corner[k * 3 + 1], corner[k * 3 + 2], col, edgeA);
                    put(vc, m, corner[n * 3], corner[n * 3 + 1], corner[n * 3 + 2], col, edgeA);
                    put(vc, m, ox, oy, oz, col, centreA);
                }
            }
            if (cracked) {                                               // a jagged crack across the cell
                int a = skipA, b = (skipA + 3) % 6;
                double[] t1 = TANGENTS[i];
                double vl = Math.sqrt(v.x * rx * v.x * rx + v.y * ry * v.y * ry + v.z * rx * v.z * rx);
                double mx = (corner[a * 3] + corner[b * 3]) * 0.5 + v.x * rx / vl * 0.02 + t1[0] * 0.03;
                double my = (corner[a * 3 + 1] + corner[b * 3 + 1]) * 0.5 + v.y * ry / vl * 0.02 + t1[1] * 0.03;
                double mz = (corner[a * 3 + 2] + corner[b * 3 + 2]) * 0.5 + v.z * rx / vl * 0.02 + t1[2] * 0.03;
                FxDraw.line(vc, m, corner[a * 3], corner[a * 3 + 1], corner[a * 3 + 2], mx, my, mz, cam, 0.016F, 1F, 1F, 1F, alpha * 0.8F);
                FxDraw.line(vc, m, mx, my, mz, corner[b * 3], corner[b * 3 + 1], corner[b * 3 + 2], cam, 0.016F, 1F, 1F, 1F, alpha * 0.8F);
            }
        }
    }

    private static void put(VertexConsumer vc, Matrix4f m, double x, double y, double z, float[] col, float a) {
        vc.addVertex(m, (float) x, (float) y, (float) z).setColor(col[0], col[1], col[2], Mth.clamp(a, 0, 1));
    }

    private static void buildCells() {
        // icosahedron, subdivided twice (each triangle into four): 162 vertices on the unit sphere
        double t = (1 + Math.sqrt(5)) / 2;
        List<Vec3> v = new ArrayList<>();
        double[][] base = {{-1, t, 0}, {1, t, 0}, {-1, -t, 0}, {1, -t, 0}, {0, -1, t}, {0, 1, t}, {0, -1, -t}, {0, 1, -t},
            {t, 0, -1}, {t, 0, 1}, {-t, 0, -1}, {-t, 0, 1}};
        for (double[] p : base) v.add(new Vec3(p[0], p[1], p[2]).normalize());
        List<int[]> faces = new ArrayList<>(List.of(new int[]{0, 11, 5}, new int[]{0, 5, 1}, new int[]{0, 1, 7}, new int[]{0, 7, 10}, new int[]{0, 10, 11},
            new int[]{1, 5, 9}, new int[]{5, 11, 4}, new int[]{11, 10, 2}, new int[]{10, 7, 6}, new int[]{7, 1, 8}, new int[]{3, 9, 4}, new int[]{3, 4, 2},
            new int[]{3, 2, 6}, new int[]{3, 6, 8}, new int[]{3, 8, 9}, new int[]{4, 9, 5}, new int[]{2, 4, 11}, new int[]{6, 2, 10}, new int[]{8, 6, 7},
            new int[]{9, 8, 1}));
        for (int pass = 0; pass < 2; pass++) {
            java.util.Map<Long, Integer> mids = new java.util.HashMap<>();
            List<int[]> next = new ArrayList<>();
            for (int[] f : faces) {
                int ab = cellMid(v, mids, f[0], f[1]), bc = cellMid(v, mids, f[1], f[2]), ca = cellMid(v, mids, f[2], f[0]);
                next.add(new int[]{f[0], ab, ca});
                next.add(new int[]{f[1], bc, ab});
                next.add(new int[]{f[2], ca, bc});
                next.add(new int[]{ab, bc, ca});
            }
            faces = next;
        }
        CELLS.addAll(v);
    }

    private static int cellMid(List<Vec3> v, java.util.Map<Long, Integer> cache, int a, int b) {
        long key = Math.min(a, b) * 100_000L + Math.max(a, b);
        Integer have = cache.get(key);
        if (have != null) return have;
        v.add(v.get(a).add(v.get(b)).normalize());
        cache.put(key, v.size() - 1);
        return v.size() - 1;
    }

    /**
     * 0.1.11.5: the sweep, a thin horizontal radar ring at the feet. The front runs out to {@link #SCAN_RADIUS} with an
     * ease-out; a soft trail 1.2 blocks wide lies inside it. Brackets flash on hostile creatures the front passes.
     */
    private static void scanSphere(VertexConsumer vc, Matrix4f m, Minecraft mc, float k, Vec3 cam, float partial, RenderLevelStageEvent event) {
        Player p = mc.player;
        Vec3 c = p.getPosition(partial).add(0, 0.08, 0);
        float r = 1.0F + SCAN_RADIUS * (1 - (1 - k) * (1 - k));   // ease out
        float a = (float) Math.pow(1 - k, 1.4) * 0.38F;
        float[] col = FxDraw.rgb(FcsClientConfig.primary());
        int seg = 96;
        float trail = 1.2F, edge = 0.07F;
        for (int i = 0; i < seg; i++) {
            double a0 = i * Math.PI * 2 / seg, a1 = (i + 1) * Math.PI * 2 / seg;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float ri = Math.max(0, r - trail);
            // trail: transparent inside, rising to the front
            sweepVertex(vc, m, c, c0 * ri, s0 * ri, col, 0);
            sweepVertex(vc, m, c, c1 * ri, s1 * ri, col, 0);
            sweepVertex(vc, m, c, c1 * r, s1 * r, col, a * 0.35F);
            sweepVertex(vc, m, c, c0 * r, s0 * r, col, a * 0.35F);
            // the crisp front line
            sweepVertex(vc, m, c, c0 * r, s0 * r, col, a);
            sweepVertex(vc, m, c, c1 * r, s1 * r, col, a);
            sweepVertex(vc, m, c, c1 * (r + edge), s1 * (r + edge), col, a);
            sweepVertex(vc, m, c, c0 * (r + edge), s0 * (r + edge), col, a);
        }
        // hostile creatures at the wave front (horizontal distance)
        for (LivingEntity e : mc.level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(SCAN_RADIUS + 2, 8, SCAN_RADIUS + 2),
                x -> x != p && x.isAlive() && x instanceof net.minecraft.world.entity.monster.Enemy)) {
            Vec3 ep = e.getPosition(partial);
            double d = Math.hypot(ep.x - c.x, ep.z - c.z);
            float near = Mth.clamp(1 - (float) Math.abs(d - r) / 1.6F, 0, 1);
            if (near <= 0) continue;
            brackets(vc, m, e, partial, cam, col, near * 0.9F);
        }
    }

    private static void sweepVertex(VertexConsumer vc, Matrix4f m, Vec3 c, float dx, float dz, float[] col, float alpha) {
        vc.addVertex(m, (float) (c.x + dx), (float) c.y, (float) (c.z + dz)).setColor(col[0], col[1], col[2], Math.max(0, Math.min(1, alpha)));
    }

    /** Corner brackets around an entity's box, facing the camera. */
    private static void brackets(VertexConsumer vc, Matrix4f m, LivingEntity e, float partial, Vec3 cam, float[] col, float alpha) {
        Vec3 base = e.getPosition(partial);
        float w = e.getBbWidth() * 0.5F + 0.15F, h = e.getBbHeight() + 0.2F;
        Vec3 view = base.add(0, h * 0.5, 0).subtract(cam);
        Vec3 side = new Vec3(-view.z, 0, view.x);
        side = side.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : side.normalize().scale(w);
        Vec3 up = new Vec3(0, 1, 0);
        float arm = Math.min(w, h) * 0.45F;
        Vec3[] corners = {base.subtract(side).add(0, -0.1, 0), base.add(side).add(0, -0.1, 0),
            base.add(side).add(0, h - 0.1, 0), base.subtract(side).add(0, h - 0.1, 0)};
        Vec3 sn = side.normalize();
        int[][] dirs = {{1, 1}, {-1, 1}, {-1, -1}, {1, -1}};
        for (int i = 0; i < 4; i++) {
            Vec3 q = corners[i];
            FxDraw.line(vc, m, q, q.add(sn.scale(arm * dirs[i][0])), cam, 0.035F, col[0], col[1], col[2], alpha);
            FxDraw.line(vc, m, q, q.add(up.scale(arm * dirs[i][1])), cam, 0.035F, col[0], col[1], col[2], alpha);
        }
    }

    // ------------------------------------------------------------------ geodesic sphere

    private static void buildGeodesic() {
        double t = (1 + Math.sqrt(5)) / 2;
        List<Vec3> ico = new ArrayList<>();
        double[][] v = {{-1, t, 0}, {1, t, 0}, {-1, -t, 0}, {1, -t, 0}, {0, -1, t}, {0, 1, t}, {0, -1, -t}, {0, 1, -t},
            {t, 0, -1}, {t, 0, 1}, {-t, 0, -1}, {-t, 0, 1}};
        for (double[] p : v) ico.add(new Vec3(p[0], p[1], p[2]).normalize());
        int[][] faces = {{0, 11, 5}, {0, 5, 1}, {0, 1, 7}, {0, 7, 10}, {0, 10, 11}, {1, 5, 9}, {5, 11, 4}, {11, 10, 2}, {10, 7, 6}, {7, 1, 8},
            {3, 9, 4}, {3, 4, 2}, {3, 2, 6}, {3, 6, 8}, {3, 8, 9}, {4, 9, 5}, {2, 4, 11}, {6, 2, 10}, {8, 6, 7}, {9, 8, 1}};
        java.util.Map<Long, Integer> midpoints = new java.util.HashMap<>();
        VERTS.addAll(ico);
        Set<Long> edges = new HashSet<>();
        for (int[] f : faces) {
            int a = f[0], b = f[1], c = f[2];
            int ab = mid(a, b, midpoints), bc = mid(b, c, midpoints), ca = mid(c, a, midpoints);
            int[][] tris = {{a, ab, ca}, {b, bc, ab}, {c, ca, bc}, {ab, bc, ca}};
            for (int[] tri : tris) {
                for (int i = 0; i < 3; i++) {
                    int x = tri[i], y = tri[(i + 1) % 3];
                    long key = Math.min(x, y) * 1000L + Math.max(x, y);
                    if (edges.add(key)) EDGES.add(new int[]{Math.min(x, y), Math.max(x, y)});
                }
            }
        }
    }

    private static int mid(int a, int b, java.util.Map<Long, Integer> cache) {
        long key = Math.min(a, b) * 1000L + Math.max(a, b);
        Integer have = cache.get(key);
        if (have != null) return have;
        VERTS.add(VERTS.get(a).add(VERTS.get(b)).normalize());
        cache.put(key, VERTS.size() - 1);
        return VERTS.size() - 1;
    }
}
