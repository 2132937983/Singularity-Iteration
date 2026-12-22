// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.client.hud.Bearings;
import com.miophas.singularity_iteration.common.client.hud.HudInk;
import com.miophas.singularity_iteration.common.client.hud.Visor;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.SuitSensorData;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumLinks;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumSynergy;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * What the sensors see, on the thing itself (0.1.11.444): creatures, charges, ore; and on the ring round the aim point what is out of
 * view. The form says what a creature is (a triangle hostile, a diamond neutral, a point harmless, a circle a player), as on the
 * holomap. Only the one looked at and the ones that hunt the wearer get words.
 */
public final class SensorHud {
    private SensorHud() {}

    /** A unit shows once it is active and, during a suit-up, once its line of the self-check is there. */
    static boolean on(SuitModuleType type) { return FcsState.active(type) && SuitUpHud.online(type); }

    /** Something can kill the wearer within seconds. */
    public static boolean danger() {
        for (var a : ProjectileWatch.alerts()) if (a.warning().hit()) return true;
        var player = net.minecraft.client.Minecraft.getInstance().player;
        if (player != null) for (var b : SensorTracker.blasts()) if (b.entity().distanceTo(player) < b.radius()) return true;
        return false;
    }

    public static void world(HudInk ink, Visor.Frame f, Bearings ring) {
        if (on(SuitModuleType.ORE_SCANNER)) OreScanner.draw(ink, f);
        if (on(SuitModuleType.BLAST_WARNING)) blasts(ink, f, ring);
        boolean esp = on(SuitModuleType.ENTITY_ESP), predict = on(SuitModuleType.BEHAVIOR_PREDICTOR);
        if (esp || predict) {
            ink.push();
            ink.fade(Visor.FOCUS.marks);
            if (predict) ahead(ink, f);
            creatures(ink, f, esp, predict);
            ink.pop();
        }
        if (on(SuitModuleType.THREAT_SENSOR)) threats(f, ring);
    }

    // ------------------------------------------------------------------ creatures

    private static final int MOST = 24;

    private static void creatures(HudInk ink, Visor.Frame f, boolean esp, boolean predict) {
        boolean stats = esp && SuitModules.tier(f.player, SuitModuleType.ENTITY_ESP) >= 2;
        boolean sight = QuantumLinks.active(f.player, QuantumSynergy.THREAT_SIGHT);
        List<SensorTracker.Track> tracks = SensorTracker.tracks();
        // the one nearest to the aim point is looked at
        float gx = f.guiW() / 2, gy = f.guiH() / 2, best = 46 * f.guiH() / 360;
        SensorTracker.Track seen = null;
        for (var t : tracks) {
            float[] p = FcsProjection.project(t.entity().getPosition(f.partial).add(0, t.entity().getBbHeight() * 0.5, 0));
            if (p == null) continue;
            float d = (float) Math.hypot(p[0] - gx, p[1] - gy);
            if (d < best) {
                best = d;
                seen = t;
            }
        }
        int shown = 0;
        for (var t : tracks) {
            if (!esp && t.intent() == null) continue;
            if (shown == MOST) break;
            if (creature(ink, f, t, esp, predict, stats, sight, t == seen)) shown++;
        }
    }

    private static boolean creature(HudInk ink, Visor.Frame f, SensorTracker.Track t, boolean esp, boolean predict, boolean stats, boolean sight, boolean seen) {
        LivingEntity e = t.entity();
        Vec3 at = e.getPosition(f.partial);
        float[] top = FcsProjection.project(at.x, at.y + e.getBbHeight() + 0.12, at.z), foot = FcsProjection.project(at.x, at.y, at.z);
        if (top == null || foot == null || top[0] < -20 || top[0] > f.guiW() + 20 || foot[1] < -20 || top[1] > f.guiH() + 20) return false;
        int threat = SuitSensorData.threatLevel(e.getId()), rgb = threat == 2 ? HudInk.RED : threat == 1 ? HudInk.AMBER : color(t.kind());
        float h = f.unit(Math.max(5, foot[1] - top[1])), w = Math.max(6, h * Math.min(1.2F, e.getBbWidth() / Math.max(0.3F, e.getBbHeight())));
        float d = e.distanceTo(f.player), far = Mth.clamp(1.15F - d / 80F, 0.45F, 1);
        boolean close = seen || threat == 2 || f.detail;
        ink.push();
        ink.at(top[0], top[1]);   // now 0, 0 is over its head, in units
        if (esp) {
            if (close) ink.corners(-w / 2 - 2, 0, w + 4, h + 2, 6, threat == 2 ? 1.6F : 1.1F, rgb, 0.92F);
            else kind(ink, t.kind(), 0, -5, 2.3F, rgb, 0.85F * far);
            float y = close ? -4 : -10.5F, share = Mth.clamp(e.getHealth() / Math.max(1, e.getMaxHealth()), 0, 1);
            if (close || share < 0.995F) {   // whole: nothing to say
                float half = close ? Mth.clamp(w * 0.55F, 11, 26) : 7;
                ink.band(-half, y, half, y, close ? 1.5F : 1, f.order, share, share, 1, 0, rgb, 0.92F * (close ? 1 : far));
                y -= 2.5F;
            }
            if (close) {
                float size = 5.2F, tall = ink.height(size);
                String m = Integer.toString(Math.round(d));
                float name = ink.width(e.getDisplayName(), size), wide = name + 4 + ink.digits(m, 5.5F);
                ink.text(e.getDisplayName(), -wide / 2, y - tall, size, 0, rgb, 0.95F);
                ink.digits(m, wide / 2, y - tall / 2 - 2.75F, 5.5F, 1, HudInk.REST, 0.9F);
                if (stats) {   // health in numbers, and how much armour stands before it
                    int armor = e.getArmorValue();
                    float x = ink.digits(Math.round(e.getHealth()) + "/" + Math.round(e.getMaxHealth()), -w / 2 - 2, h + 5, 5, 0, HudInk.REST, 0.85F);
                    if (armor > 0) {
                        ink.line(x + 5, h + 5, x + 5, h + 10, 1.6F, HudInk.DIM, 0.8F);
                        ink.digits(Integer.toString(armor), x + 7.5F, h + 5, 5, 0, HudInk.DIM, 0.9F);
                    }
                }
            }
        }
        if (sight && threat == 2) approach(ink, f, t, d, h / 2, Math.max(w, h) * 0.6F + 5);
        if (predict) {
            if (t.intent() != null) {
                int ic = t.intentHot() ? HudInk.RED : HudInk.AMBER;
                float beat = t.intentHot() && !f.calm ? 0.65F + 0.35F * Mth.sin(ink.time * 11) : 1, x = w / 2 + 6;
                ink.line(x, 1, x + 3, 4, 1.3F, ic, beat);
                ink.line(x + 3, 4, x, 7, 1.3F, ic, beat);
                float end = ink.text(Component.translatable("hud.mio_icif.intent." + t.intent().toLowerCase(Locale.ROOT)), x + 6, 4 - ink.height(5.2F) / 2, 5.2F, 0, ic, beat);
                if (t.countdown() >= 0) ink.digits(String.format(Locale.ROOT, "%.1f", t.countdown() / 20F), end + 3, 1.2F, 5.6F, 0, ic, beat);
            }
            if (t.rank() > 0) {   // the order in which to deal with them; the way it will take is known: a thread leaves it
                int rc = t.rank() == 1 ? HudInk.RED : HudInk.AMBER;
                float x = -w / 2 - 8;
                ink.digits(Integer.toString(t.rank()), x, 1, 6.5F, 0.5F, rc, 0.95F);
                ink.line(x - 3, 10, x + 3, 10, 0.9F, t.linked() ? HudInk.BLUE : rc, 0.8F, t.linked() ? 0 : 2, 0.5F, 0);
            }
        }
        ink.pop();
        return true;
    }

    /**
     * The way each creature will take in the next second, a thread that thins out to an open ring where it ends; and the line along
     * which one aims.
     */
    private static void ahead(HudInk ink, Visor.Frame f) {
        ink.push();
        ink.gui();
        for (SensorTracker.Track t : SensorTracker.tracks()) {
            int rgb = t.intentHot() ? HudInk.RED : t.linked() ? HudInk.BLUE : color(t.kind());
            List<Vec3> path = t.path();
            int n = path.size();
            float[] last = null;
            for (int i = 0; i < n; i++) {
                float[] p = FcsProjection.project(path.get(i).add(0, 0.1, 0));
                if (p != null && last != null) ink.hair(last[0], last[1], p[0], p[1], 1.2F, rgb, 0.9F - 0.55F * i / n);
                last = p;
            }
            if (n > 0) circle(ink, path.get(n - 1).add(0, 0.1, 0), X, Z, 0.28, 0, HudInk.TAU, 1.1F, rgb, 0.8F);
            if (!"AIM".equals(t.intent()) && !"BEAM".equals(t.intent()) && !"FIRE".equals(t.intent())) continue;
            Vec3 eye = t.entity().getEyePosition(f.partial), way = t.entity().getViewVector(f.partial);
            last = null;
            for (int i = 0; i <= AIM_REACH * 2; i++) {   // in short pieces: it may well end behind the wearer
                float[] p = FcsProjection.project(eye.add(way.scale(i * 0.5)));
                if (p != null && last != null) ink.hair(last[0], last[1], p[0], p[1], 1.2F, HudInk.RED, 0.8F - 0.5F * i / (AIM_REACH * 2));
                last = p;
            }
        }
        ink.pop();
    }

    /** Blocks of the line along which a creature aims. */
    private static final int AIM_REACH = 16;

    /** A creature by its form. */
    static void kind(HudInk ink, SensorTracker.Kind kind, float x, float y, float r, int rgb, float a) {
        switch (kind) {
            case HOSTILE -> ink.triangle(x - r, y - r * 0.8F, x + r, y - r * 0.8F, x, y + r, rgb, a);
            case NEUTRAL -> {
                ink.line(x, y - r, x + r, y, 0.9F, rgb, a);
                ink.line(x + r, y, x, y + r, 0.9F, rgb, a);
                ink.line(x, y + r, x - r, y, 0.9F, rgb, a);
                ink.line(x - r, y, x, y - r, 0.9F, rgb, a);
            }
            case PLAYER -> ink.circle(x, y, r, 1, rgb, a);
            case PASSIVE -> ink.dot(x, y, r * 0.38F, rgb, a * 0.8F);
        }
    }

    private static int color(SensorTracker.Kind kind) {
        return switch (kind) {
            case HOSTILE -> HudInk.RED;
            case NEUTRAL -> HudInk.AMBER;
            case PASSIVE -> HudInk.DIM;
            case PLAYER -> HudInk.BLUE;
        };
    }

    /** Threat Sight: a ring closes in on a hunter as its attack comes near. */
    private static void approach(HudInk ink, Visor.Frame f, SensorTracker.Track t, float d, float cy, float r) {
        Vec3 to = f.player.position().subtract(t.entity().position());
        if (d < 1.0E-3) return;
        double closing = t.velocity().dot(to.scale(1 / d)) * 20;   // blocks a second towards the wearer
        float eta = closing > 0.3 ? (float) (Math.max(0, d - 1.5) / closing) : -1, k = eta < 0 ? 1 : Mth.clamp(eta / 3, 0, 1);
        float beat = eta >= 0 && eta < 0.8F && !f.calm ? 0.6F + 0.4F * Mth.sin(ink.time * 17) : 0.9F, wide = r + 14 * k;
        for (int i = 0; i < 4; i++) {
            float a = i * HudInk.PI / 2 + ink.time * 0.8F, open = 0.72F * (1 - 0.75F * k);
            ink.arc(0, cy, wide, a - open, a + open, 1.3F, HudInk.RED, 0.85F * beat);
        }
        if (eta >= 0) ink.digits(String.format(Locale.ROOT, "%.1f", eta), 0, cy + wide + 3, 6, 0.5F, HudInk.RED, beat);
    }

    // ------------------------------------------------------------------ what comes at the wearer

    private static boolean inView(Visor.Frame f, Vec3 at) {
        float[] p = FcsProjection.project(at);
        return p != null && p[0] > 0 && p[0] < f.guiW() && p[1] > 0 && p[1] < f.guiH();
    }

    private static void threats(Visor.Frame f, Bearings ring) {
        ProjectileWatch.Alert first = null;
        for (var a : ProjectileWatch.alerts()) {
            Vec3 p = a.projectile().getPosition(f.partial);
            boolean hit = a.warning().hit();
            if (hit && first == null) first = a;   // they come sorted, the soonest first
            ring.add(hit ? Bearings.Kind.HIT : Bearings.Kind.SHOT, f.azimuth(p), 1 - a.seconds() / 1.6F, a.seconds());
        }
        if (first != null) {
            ring.evade = Bearings.azimuth(first.warning().evadeX(), first.warning().evadeZ(), f.yaw);
            ring.evadeWord = Component.translatable("hud.mio_icif.sight.evade");
        }
        for (var en : SuitSensorData.threats().int2ByteEntrySet()) {
            Entity e = f.mc.level.getEntity(en.getIntKey());
            if (e == null) continue;
            Vec3 p = e.getPosition(f.partial).add(0, e.getBbHeight() * 0.6, 0);
            boolean hunts = en.getByteValue() == 2;
            if (!hunts && inView(f, p)) continue;
            float near = 1 - Mth.clamp((e.distanceTo(f.player) - 3) / 24, 0, 1);
            ring.add(hunts ? Bearings.Kind.HUNTER : Bearings.Kind.WATCH, f.azimuth(p), near, -1);
        }
    }

    // ------------------------------------------------------------------ charges

    private static void blasts(HudInk ink, Visor.Frame f, Bearings ring) {
        boolean inside = false, forecast = QuantumLinks.active(f.player, QuantumSynergy.BLAST_FORECAST);
        for (SensorTracker.Blast b : SensorTracker.blasts()) {
            double d = b.entity().distanceTo(f.player);
            boolean in = d < b.radius();
            inside |= in;
            int rgb = b.urgent() || in ? HudInk.RED : HudInk.AMBER;
            float beat = b.urgent() && !f.calm ? 0.65F + 0.35F * Mth.sin(ink.time * 18) : 1;
            Vec3 at = b.entity().getPosition(f.partial);
            ink.push();
            ink.gui();
            // where it ends; and a front that runs out and is there when it goes off
            Vec3 ground = at.add(0, 0.06, 0);
            float beats = Math.max(0.04F, b.burnt());
            zone(ink, ground, b.radius() * beats, b.radius(), rgb, beat);
            if (forecast) {
                Vec3 mid = at.add(0, b.entity().getBbHeight() * 0.5, 0);
                circle(ink, mid, X, Y, b.radius(), 0, HudInk.TAU, 0.8F, rgb, 0.34F * beat);
                circle(ink, mid, Z, Y, b.radius(), 0, HudInk.TAU, 0.8F, rgb, 0.34F * beat);
                circle(ink, mid, X, Z, b.radius(), 0, HudInk.TAU, 1, rgb, 0.5F * beat);
                if (d < b.radius() * 1.4F) escape(f, b, at, ring);
            }
            ink.pop();
            Vec3 above = at.add(0, b.entity().getBbHeight() + 0.9, 0);
            float[] p = FcsProjection.project(above);
            if (p != null && inView(f, above)) {
                ink.push();
                ink.at(p[0], p[1]);
                ink.soften(-4, -4, 8, 8, 0.4F);
                ink.circle(0, 0, 6.5F, 0.8F, rgb, 0.35F);
                ink.arc(0, 0, 6.5F, 0, HudInk.TAU * (1 - b.burnt()), 2, rgb, beat);
                ink.rect(-0.7F, -3.4F, 1.4F, 4.2F, rgb, beat);
                ink.rect(-0.7F, 2, 1.4F, 1.4F, rgb, beat);
                if (b.timed()) ink.digits(b.secondsText(), 10, -4, 8, 0, rgb, beat);
                ink.pop();
            }
            if (d < b.radius() * 2.5) {
                ring.add(Bearings.Kind.BLAST, f.azimuth(at), b.burnt(), b.timed() ? b.seconds() : -1, rgb, null);
            }
        }
        if (inside) ink.rim(HudInk.RIM_DARK, 0, 0, HudInk.PI, 0.45F, 1, ink.time, 0.7F, 0x6A1008, f.calm ? 0.5F : 0.55F + 0.2F * Mth.sin(ink.time * 12));
    }

    /** The nearest way out of the blast. */
    private static void escape(Visor.Frame f, SensorTracker.Blast b, Vec3 at, Bearings ring) {
        if (!Float.isNaN(ring.evade)) return;   // a shot comes first
        Vec3 me = f.player.getPosition(f.partial), away = new Vec3(me.x - at.x, 0, me.z - at.z);
        if (away.lengthSqr() < 1.0E-4) away = f.player.getViewVector(f.partial).multiply(-1, 0, -1);
        double run = Math.max(0, b.radius() - Math.hypot(me.x - at.x, me.z - at.z)) + 1;
        ring.evade = Bearings.azimuth(away.x, away.z, f.yaw);
        ring.evadeWord = Component.translatable("hud.mio_icif.sight.run", String.format(Locale.ROOT, "%.0f", Math.ceil(run)));
    }

    static final Vec3 X = new Vec3(1, 0, 0), Y = new Vec3(0, 1, 0), Z = new Vec3(0, 0, 1);

    /** Part of a circle in the world, in the frame of {@link HudInk#gui}. */
    static void circle(HudInk ink, Vec3 c, Vec3 u, Vec3 v, double r, float from, float to, float width, int rgb, float alpha) {
        int n = Math.max(3, (int) Math.ceil(Math.abs(to - from) / 0.2F));
        float[] last = null;
        for (int i = 0; i <= n; i++) {
            double a = from + (to - from) * i / (double) n, s = Math.sin(a) * r, k = Math.cos(a) * r;
            float[] p = FcsProjection.project(c.x + u.x * k + v.x * s, c.y + u.y * k + v.y * s, c.z + u.z * k + v.z * s);
            if (p != null && last != null) ink.hair(last[0], last[1], p[0], p[1], width, rgb, alpha);
            last = p;
        }
    }

    /** The ground a blast reaches: a faint disc behind the front, and the last circle in dashes. */
    private static void zone(HudInk ink, Vec3 c, float front, float reach, int rgb, float beat) {
        int n = 48;
        float[][] a = new float[n + 1][], b = new float[n + 1][];
        for (int i = 0; i <= n; i++) {
            double t = i * Math.PI * 2 / n, s = Math.sin(t), k = Math.cos(t);
            a[i] = FcsProjection.project(c.x + k * front * 0.72, c.y, c.z + s * front * 0.72);
            b[i] = FcsProjection.project(c.x + k * front, c.y, c.z + s * front);
        }
        for (int i = 0; i < n; i++) {
            if (a[i] == null || b[i] == null || a[i + 1] == null || b[i + 1] == null) continue;
            ink.fill(a[i][0], a[i][1], a[i + 1][0], a[i + 1][1], b[i + 1][0], b[i + 1][1], b[i][0], b[i][1], rgb, 0.14F * beat);
            ink.hair(b[i][0], b[i][1], b[i + 1][0], b[i + 1][1], 1.5F, rgb, 0.9F * beat);
        }
        for (int i = 0; i < n; i += 2) circle(ink, c, X, Z, reach, i * HudInk.TAU / n, (i + 1.1F) * HudInk.TAU / n, 1.4F, rgb, 0.85F * beat);
    }
}
