// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.NetworkWalker;
import com.miophas.singularity_iteration.common.client.hud.HudInk;
import com.miophas.singularity_iteration.common.client.hud.Visor;
import com.miophas.singularity_iteration.common.menu.tool.MeterHudPacket;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Where a shot will go (0.1.11.444), and what the wire looked at carries. A shot is a wave as long as the weapon is not ready: its
 * circle on the ground is wide and broken; ready, it closes; on a target it is one sharp ring.
 */
public final class AimHud {
    private AimHud() {}

    public static void world(HudInk ink, Visor.Frame f) {
        if (SensorHud.on(SuitModuleType.GRID_TELEMETRY) && FcsClient.telemetryPos() != null) wire(ink, new AABB(FcsClient.telemetryPos()));
        var shot = FcsState.ballistic;
        if (shot == null || !SensorHud.on(SuitModuleType.SMART_GUIDANCE)) return;
        boolean hit = shot.target() != null, ready = shot.profile().ready();
        int rgb = hit ? HudInk.BLUE : ready ? HudInk.REST : HudInk.DIM;
        ink.push();
        ink.gui();
        for (var side : FcsState.spread) path(ink, side.path(), HudInk.DIM, 0.5F, false);
        path(ink, shot.path(), rgb, 1, true);
        for (var side : FcsState.spread) if (side.impact() != null) {
            float[] p = FcsProjection.project(side.impact());
            if (p != null) ink.dot(p[0], p[1], 1.6F, side.target() != null ? HudInk.BLUE : HudInk.DIM, 0.9F);
        }
        if (shot.impact() != null) landing(ink, shot, rgb, hit, ready);
        if (hit) target(ink, f, shot.target().getBoundingBox());
        lead(ink);
        ink.pop();
    }

    /** The edges of the block the telemetry reads. */
    private static void wire(HudInk ink, AABB box) {
        float[][] p = new float[8][];
        for (int i = 0; i < 8; i++) p[i] = corner(box, i);
        ink.push();
        ink.gui();
        for (int i = 0; i < 8; i++) for (int bit = 1; bit < 8; bit <<= 1) {
            if ((i & bit) != 0 || p[i] == null || p[i | bit] == null) continue;
            ink.hair(p[i][0], p[i][1], p[i | bit][0], p[i | bit][1], 1, HudInk.REST, 0.75F);
        }
        ink.pop();
    }

    /** A corner of a box on the screen, by bits: x 1, y 2, z 4. */
    private static float[] corner(AABB box, int i) {
        return FcsProjection.project((i & 1) == 0 ? box.minX : box.maxX, (i & 2) == 0 ? box.minY : box.maxY, (i & 4) == 0 ? box.minZ : box.maxZ);
    }

    /** A thin thread, and crests that run along it with the shot. */
    private static void path(HudInk ink, List<Vec3> path, int rgb, float alpha, boolean crests) {
        double gap = 1.7, next = 1.6 + (crests ? ink.time * 2.4 % 1 * gap : 0), run = 0;
        Vec3 cam = FcsProjection.camera();
        float[] last = null;
        int n = path.size();
        for (int i = 1; i < n; i++) {
            Vec3 a = path.get(i - 1), b = path.get(i);
            float[] p = FcsProjection.project(b);
            float t = i / (float) n;
            if (p != null && last != null) ink.hair(last[0], last[1], p[0], p[1], 0.9F, rgb, (0.14F + 0.4F * t) * alpha);
            last = p;
            double length = a.distanceTo(b);
            for (; crests && run + length >= next; next += gap) {
                Vec3 q = a.lerp(b, (next - run) / Math.max(1.0E-6, length));
                float[] at = FcsProjection.project(q);
                if (at != null) ink.dot(at[0], at[1], (float) Mth.clamp(15 / Math.max(1, q.distanceTo(cam)), 0.7, 1.9), rgb, (0.4F + 0.6F * t) * alpha);
            }
            run += length;
        }
    }

    private static void landing(HudInk ink, BallisticSolver.Solution shot, int rgb, boolean hit, boolean ready) {
        Vec3 n = shot.normal() != null ? shot.normal() : SensorHud.Y, at = shot.impact().add(n.scale(0.03));
        Vec3 u = (Math.abs(n.y) < 0.9 ? n.cross(SensorHud.Y) : n.cross(SensorHud.X)).normalize(), v = n.cross(u).normalize();
        float turn = ink.time * (ready ? 0.6F : 2.2F), r = hit ? 0.42F : ready ? 0.55F : 0.85F, open = hit ? HudInk.TAU / 3 : ready ? 1.5F : 0.7F;
        for (int k = 0; k < 3; k++) {
            float a = turn + k * HudInk.TAU / 3;
            SensorHud.circle(ink, at, u, v, r, a, a + open, hit ? 2 : 1.5F, rgb, 0.95F);
        }
        if (ready) SensorHud.circle(ink, at, u, v, r * 0.45F, 0, HudInk.TAU, 0.8F, rgb, 0.6F);
        float[] p = FcsProjection.project(at);
        if (p == null) return;
        ink.push();
        ink.at(p[0], p[1]);
        ink.dot(0, 0, 1.2F, rgb, 1);
        double range = shot.path().isEmpty() ? 0 : shot.impact().distanceTo(shot.path().get(0));
        ink.digits(Integer.toString((int) Math.round(range)), 11, -7, 6.5F, 0, rgb, 0.95F);
        ink.digits(String.format(Locale.ROOT, "%.1f", shot.ticks() / 20.0), 11, 2, 5, 0, HudInk.DIM, 0.85F);
        ink.pop();
    }

    /** Corners that lie close round what will be hit. */
    private static void target(HudInk ink, Visor.Frame f, AABB box) {
        float x0 = Float.MAX_VALUE, y0 = Float.MAX_VALUE, x1 = -Float.MAX_VALUE, y1 = -Float.MAX_VALUE;
        for (int i = 0; i < 8; i++) {
            float[] q = corner(box, i);
            if (q == null) return;
            x0 = Math.min(x0, q[0]);
            y0 = Math.min(y0, q[1]);
            x1 = Math.max(x1, q[0]);
            y1 = Math.max(y1, q[1]);
        }
        float pad = 2 + (f.calm ? 0 : 1.2F * Mth.sin(ink.time * 8));
        ink.corners(x0 - pad, y0 - pad, x1 - x0 + 2 * pad, y1 - y0 + 2 * pad, 7, 1.9F, HudInk.BLUE, 1);
    }

    /** Aim here to hit what moves. */
    private static void lead(HudInk ink) {
        if (FcsState.leadPoint == null || FcsState.leadTarget == null) return;
        float[] p = FcsProjection.project(FcsState.leadPoint), from = FcsProjection.project(FcsState.leadTarget.getBoundingBox().getCenter());
        if (p == null) return;
        if (from != null) ink.line(from[0], from[1], p[0], p[1], 0.9F, HudInk.AMBER, 0.6F, 4, 0.5F, 0);
        ink.push();
        ink.at(p[0], p[1]);
        for (int i = 0; i < 4; i++) {
            float a = i * HudInk.PI / 2, s = Mth.sin(a) * 5, c = Mth.cos(a) * 5;
            ink.line(s, c, c, -s, 1.4F, HudInk.AMBER, 1);
        }
        ink.dot(0, 0, 1.1F, HudInk.AMBER, 1);
        ink.pop();
    }

    // ------------------------------------------------------------------ cards

    public static void cards(HudInk ink, Visor.Frame f) {
        if (FcsState.ballistic != null && SensorHud.on(SuitModuleType.SMART_GUIDANCE)) shot(ink, f, FcsState.ballistic);
        if (!f.flying && !f.detail && SensorHud.on(SuitModuleType.GRID_TELEMETRY)) grid(ink, f);
        if (f.detail) range(ink, f);
    }

    static final float SHOT_W = 96, SHOT_H = 31;

    private static void shot(HudInk ink, Visor.Frame f, BallisticSolver.Solution s) {
        boolean hit = s.target() != null;
        double range = s.impact() == null || s.path().isEmpty() ? -1 : s.impact().distanceTo(s.path().get(0));
        var panel = FcsClientConfig.Panel.BALLISTIC;
        shot(ink, (float) panel.x() * f.view.w() - SHOT_W / 2, (float) panel.y() * f.view.h() - SHOT_H / 2, f.order,
            hit ? "on_target" : range < 0 ? "far" : s.profile().ready() ? "ready" : "draw", (float) range, s.ticks() / 20F, (float) s.drop());
    }

    /** The card alone, for the layout screen too. */
    static void shot(HudInk ink, float x, float y, int order, String state, float range, float time, float drop) {
        int rgb = state.equals("on_target") ? HudInk.BLUE : state.equals("ready") ? HudInk.REST : HudInk.AMBER;
        float small = 5, tall = ink.height(small);
        ink.plate(x, y, SHOT_W, SHOT_H, order, rgb, 1);
        ink.plain(Component.translatable("hud.mio_icif.sight." + state), x + 6, y + 9 - tall / 2, small, 0, rgb, 0.95F);
        ink.digits(range < 0 ? "--" : String.format(Locale.ROOT, "%.0f", range), x + SHOT_W - 6, y + 4.5F, 9, 1, HudInk.REST, 0.95F);
        float mid = y + 23;
        float e = ink.plain(Component.translatable("hud.mio_icif.sight.time"), x + 6, mid - tall / 2, small, 0, HudInk.DIM, 0.85F);
        ink.digits(String.format(Locale.ROOT, "%.1f", time), e + 3, mid - 2.8F, 5.6F, 0, HudInk.REST, 0.9F);
        float r = ink.digits(String.format(Locale.ROOT, "%.1f", drop), 5.6F);
        ink.digits(String.format(Locale.ROOT, "%.1f", drop), x + SHOT_W - 6, mid - 2.8F, 5.6F, 1, HudInk.REST, 0.9F);
        ink.plain(Component.translatable("hud.mio_icif.sight.drop"), x + SHOT_W - 9 - r, mid - tall / 2, small, 1, HudInk.DIM, 0.85F);
    }

    /** What the grid carries where the wearer looks: how hard it is pressed, how much flows, what the wire takes. */
    private static void grid(HudInk ink, Visor.Frame f) {
        var pos = FcsClient.telemetryPos();
        MeterHudPacket.Reply reply = MeterHudPacket.latest();
        if (pos == null || reply == null || !reply.pos().equals(pos)) return;
        boolean over = reply.ratedPacket() > 0 && reply.voltage() > reply.ratedPacket(), idle = reply.throughput() <= 0;
        int rgb = over ? HudInk.RED : idle ? HudInk.DIM : HudInk.REST;
        float w = 104, h = 40, x = f.cx - 24 - w, y = f.cy + 12, small = 5, tall = ink.height(small);
        ink.plate(x, y, w, h, f.order, rgb, 1);
        ink.plain(Component.translatable("hud.mio_icif.telemetry.title"), x + 6, y + 8 - tall / 2, small, 0, HudInk.DIM, 0.9F);
        ink.plain(Component.translatable("hud.mio_icif.telemetry." + (over ? "over" : idle ? "idle" : "live")), x + w - 6, y + 8 - tall / 2, small, 1, rgb, 0.95F);
        String flow = Quantity.compact(reply.throughput()) + " EU/t";
        ink.plain(flow, x + 6, y + 19 - ink.height(7) / 2, 7, 0, HudInk.REST, 0.95F);
        ink.plain(NetworkWalker.tierName(reply.voltage()) + "  " + Quantity.compact(reply.voltage()) + " EU/p", x + w - 6, y + 19 - tall / 2, small, 1, rgb, 0.95F);
        // how much of what the wire takes one packet is; past its end the wire burns
        float share = reply.ratedPacket() > 0 ? reply.voltage() / (float) reply.ratedPacket() : 0;
        ink.band(x + 6, y + 31, x + w - 40, y + 31, 1.7F, HudInk.RELAY, Math.min(1, share), 0, 1, 0, rgb, over && !f.calm ? 0.7F + 0.3F * Mth.sin(ink.time * 12) : 0.95F);
        ink.plain(reply.ratedPacket() > 0 ? NetworkWalker.tierName(reply.ratedPacket()) : "-", x + w - 6, y + 31 - tall / 2, small, 1, HudInk.DIM, 0.9F);
    }

    /** In the detail view: how far it is to what the wearer looks at, and how steep. */
    private static void range(HudInk ink, Visor.Frame f) {
        HitResult hit = f.player.pick(160, f.partial, false);
        String m = hit.getType() == HitResult.Type.MISS ? "--" : String.format(Locale.ROOT, "%.1f", hit.getLocation().distanceTo(f.player.getEyePosition(f.partial)));
        ink.digits(m, f.cx + 12, f.cy + 6, 6.5F, 0, HudInk.REST, 0.95F);
        ink.digits(String.format(Locale.ROOT, "%+.0f\u00b0", -f.player.getViewXRot(f.partial)), f.cx + 12, f.cy - 12, 5.5F, 0, HudInk.DIM, 0.9F);
    }
}
