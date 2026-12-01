// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.armory.blade.BladeFxPacket;
import com.miophas.singularity_iteration.common.armory.blade.CollabBlade;
import com.miophas.singularity_iteration.common.armory.blade.HorizonMath;
import com.miophas.singularity_iteration.common.client.render.FxDraw;
import com.miophas.singularity_iteration.common.client.split.EntityTides;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The singularity blade's effects. 0.1.11.242 (R4), the event horizon:
 * <ul>
 *   <li>the cut: a magenta crescent, and a black slit with a bright rim ahead, which closes to a point;</li>
 *   <li>the hole: {@link EventHorizonRenderer} draws it with its light bending; where that is off, a black ball, a disk of
 *       turning threads, brighter on the side that comes toward the eye, and the arc of the disk's far side. Streaks fall
 *       in, and {@code EntityTides} stretches those drawn in;</li>
 *   <li>the click: it shrinks, hotter and hotter ({@link HorizonMath}), then all is dark but a point ({@link
 *       BladeScreen});</li>
 *   <li>the burst: a shell, a ring on the ground, a star and sparks, blue-white.</li>
 * </ul>
 * If the click or the burst does not come (the wielder put the blade away) the hole closes. And the arc of the tidal pull.
 */
final class SingularityBladeFx {
    private SingularityBladeFx() {}

    private static final float[] MAGENTA = {1.00F, 0.12F, 0.78F}, PINK = {1.00F, 0.84F, 0.97F}, ORANGE = {1.00F, 0.36F, 0.10F},
        DEEP = {0.36F, 0.02F, 0.28F}, EMBER = {0.86F, 0.22F, 0.05F}, BLUE = {0.72F, 0.87F, 1.00F}, WHITE = {1, 1, 1};
    /** Ticks from the cut. */
    private static final float POINT = since(CollabBlade.HORIZON_POINT_TICK), CLICK = since(CollabBlade.HORIZON_CLICK_TICK),
        DARK = since(CollabBlade.HORIZON_DARK_TICK), BURST = since(CollabBlade.HORIZON_BURST_TICK);
    /** The hole waits this long for a click or a burst that is late, then closes in {@link #CLOSE} ticks. */
    private static final float LATE = 4, CLOSE = 6;
    private static final float CRESCENT = 6, SHELL = 15, RING = 18, SPARKS = 22, FLASH = 7, RIPPLE = 16;

    private static float since(int tick) { return tick - CollabBlade.HORIZON_CUT_TICK; }

    private static final class Horizon {
        final int user;
        final Vec3 middle, look;
        final float radius, start;
        final long seed;
        boolean clicked;

        Horizon(int user, Vec3 middle, Vec3 look, float radius, float start, long seed) {
            this.user = user;
            this.middle = middle;
            this.look = look;
            this.radius = radius;
            this.start = start;
            this.seed = seed;
        }

        /** How far it has closed (0 to 1) because nothing came. */
        float closing(float age) { return Mth.clamp((age - (clicked ? BURST : CLICK) - LATE) / CLOSE, 0, 1); }

        /** How far it has evaporated (0 to 1). */
        float gone(float age) { return clicked ? Mth.clamp((age - CLICK) / (DARK - CLICK), 0, 1) : 0; }

        float grown(float age) { return out((age - POINT + 0.8F) / 5); }

        float size(float age) { return radius * grown(age) * HorizonMath.mass(gone(age)) * (1 - closing(age)); }
    }

    private record Burst(int user, Vec3 middle, float reach, float ground, float start, long seed) {}
    private record Tidal(Vec3 pos, Vec3 toward, float start, float life, long seed) {}

    /** What the end of the own hole does to the own screen. */
    record End(Vec3 hole, float dark, float star, float flash, float ripple, float wave) {}

    private static final List<Horizon> HORIZONS = new ArrayList<>();
    private static final List<Burst> BURSTS = new ArrayList<>();
    private static final List<Tidal> TIDALS = new ArrayList<>();

    static void accept(BladeFxPacket p, float now) {
        Minecraft mc = Minecraft.getInstance();
        long seed = Double.doubleToLongBits(p.x() * 17.7 + p.y() * 23.1 + p.z() * 11.3) ^ ((long) Float.floatToIntBits(now) << 15);
        int[] ids = p.entityIds();
        int user = ids.length > 0 ? ids[0] : -1;
        switch (p.kind()) {
            case BladeFxPacket.SINGULARITY_CUT -> {
                if (mc.level == null) return;
                HORIZONS.removeIf(h -> h.user == user);
                Horizon h = new Horizon(user, p.pos(), p.dir(), p.p1(), now, seed);
                HORIZONS.add(h);
                List<Entity> drawn = new ArrayList<>();
                for (int i = 1; i < ids.length; i++) {
                    Entity e = mc.level.getEntity(ids[i]);
                    if (e != null) drawn.add(e);
                }
                EntityTides.add(h.middle, drawn, partial -> tide(h, BladeFxRenderer.ticks() + partial));
                BladeShake.add(p.pos(), 0.9F, 5);
            }
            case BladeFxPacket.SINGULARITY_CLICK -> {
                for (Horizon h : HORIZONS) if (h.user == user) h.clicked = true;
                BladeShake.add(p.pos(), 0.6F, 14);
            }
            case BladeFxPacket.SINGULARITY_BURST -> {
                HORIZONS.removeIf(h -> h.user == user);
                float ground = (float) p.y() - 1.85F;
                BURSTS.add(new Burst(user, p.pos(), p.p1(), ground, now, seed));
                BladeShake.add(p.pos(), (p.flags() & BladeFxPacket.FLAG_SUPER) != 0 ? 3.6F : 2.8F, 18);
            }
            case BladeFxPacket.SINGULARITY_TIDAL -> TIDALS.add(new Tidal(
                p.pos(), p.dir().lengthSqr() > 1.0E-6 ? p.dir().normalize() : new Vec3(0, 1, 0), now, 6.0F, seed));
            default -> {}
        }
    }

    /** How strongly a hole stretches what it draws in; below 0 when it is over. */
    private static float tide(Horizon h, float now) {
        float age = now - h.start;
        if (!HORIZONS.contains(h) || age > BURST + LATE + CLOSE) return -1;
        return smooth((age - POINT + 1) / 14) * (1 - h.closing(age)) * (1 - smooth((age - DARK + 1) / 2));
    }

    static boolean isEmpty() { return HORIZONS.isEmpty() && BURSTS.isEmpty() && TIDALS.isEmpty(); }

    static void clear() {
        HORIZONS.clear();
        BURSTS.clear();
        TIDALS.clear();
    }

    static void prune(int ticks) {
        HORIZONS.removeIf(h -> h.closing(ticks - h.start) >= 1);
        BURSTS.removeIf(b -> ticks - b.start > SPARKS + 1);
        TIDALS.removeIf(t -> ticks - t.start > t.life + 1);
    }

    private static float out(float t) {
        float k = 1 - Mth.clamp(t, 0, 1);
        return 1 - k * k * k;
    }

    private static float smooth(float t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    // ------------------------------------------------------------------ the hole

    /** The hole's colour as it evaporates. */
    private static float[] hot(Horizon h, float age) { return HorizonMath.colour(HorizonMath.kelvin(HorizonMath.mass(h.gone(age)))); }

    private static float heat(Horizon h, float age) { return h.clicked ? smooth((age - CLICK) / 2) : 0; }

    private static boolean shows(Horizon h, float age) { return age > POINT - 0.8F && h.size(age) > 0.006F; }

    /** The holes there are now, for {@link EventHorizonRenderer}. */
    static List<EventHorizonRenderer.Hole> holes(float now) {
        List<EventHorizonRenderer.Hole> out = new ArrayList<>();
        for (Horizon h : HORIZONS) {
            float age = now - h.start;
            if (!shows(h, age)) continue;
            float x = h.gone(age);
            out.add(new EventHorizonRenderer.Hole(h.middle, h.size(age), smooth((age - POINT) / 5) * (1 - 0.25F * x) * (1 - h.closing(age)),
                hot(h, age), heat(h, age), heat(h, age) * (0.12F + 1.3F * x * x), age * 0.11F));
        }
        return out;
    }

    /** The end of the own hole, or null. */
    static End end(float now) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return null;
        for (Burst b : BURSTS) {
            float age = now - b.start;
            if (b.user != mc.player.getId() || age > RIPPLE) continue;
            float flash = Mth.clamp(1 - age / FLASH, 0, 1), ripple = 1 - age / RIPPLE;
            return new End(b.middle, 0, 0, flash * flash * 0.85F, ripple, out(age / RIPPLE) * 1.1F);
        }
        for (Horizon h : HORIZONS) {
            float age = now - h.start;
            if (h.user != mc.player.getId() || !h.clicked || age < DARK - 1.6F) continue;
            float open = 1 - Mth.clamp(h.closing(age) * 3, 0, 1);
            return new End(h.middle, smooth((age - DARK + 1.6F) / 1.6F) * 0.97F * open,
                smooth((age - DARK + 1.4F) / 1.2F) * (1 - 0.8F * smooth((age - DARK - 0.3F) / (BURST - DARK - 0.5F))) * open, 0, 0, 0);
        }
        return null;
    }

    // ------------------------------------------------------------------ black and blended

    /** What is black: the slit, and the hole where its light bending is off. */
    static void renderDark(VertexConsumer vc, Matrix4f m, Vec3 cam, float now) {
        boolean plain = !EventHorizonRenderer.active();
        for (Horizon h : HORIZONS) {
            float age = now - h.start;
            slit(vc, null, m, cam, h, age);
            if (plain && shows(h, age)) BladeFxRenderer.sphere(vc, m, h.middle, h.size(age), 12, 20, 0, 0, 0, 1);
        }
    }

    static void renderTranslucent(VertexConsumer vc, Matrix4f m, Vec3 cam, float now) {
        for (Horizon h : HORIZONS) {
            float age = now - h.start;
            crescent(vc, m, h, age, DEEP, MAGENTA, 0.85F);
            if (!EventHorizonRenderer.active() && shows(h, age)) {   // light alone hardly shows against a bright sky
                disk(vc, m, cam, h, age, false);
                halo(vc, m, cam, h, age, hot(h, age));
            }
        }
    }

    // ------------------------------------------------------------------ light

    static void renderGlow(VertexConsumer vc, Matrix4f m, Vec3 cam, Vector3f camLeft, Vector3f camUp, float now, boolean reduced) {
        for (Horizon h : HORIZONS) {
            float age = now - h.start;
            if (age < 0) continue;
            crescent(vc, m, h, age, MAGENTA, PINK, 1);
            slit(null, vc, m, cam, h, age);
            if (h.clicked) BladeFxRenderer.sheathGlint(vc, m, camLeft, camUp, h.user, age - CLICK, PINK, reduced);
            if (!shows(h, age) && age < DARK) continue;
            float x = h.gone(age), open = 1 - h.closing(age);
            streaks(vc, m, cam, h, age, open * (1 - x * x));
            float[] hot = hot(h, age);
            if (!EventHorizonRenderer.active()) {
                if (shows(h, age)) {
                    disk(vc, m, cam, h, age, true);
                    halo(vc, m, cam, h, age, hot);
                }
                // without the dark of the screen effect: the point that is left
                float point = h.clicked ? smooth((age - CLICK) / (DARK - CLICK)) * open : 0;
                if (point > 0.02F) FxDraw.star(vc, m, h.middle, camLeft, camUp, 0.3F + 1.5F * point, hot[0], hot[1], hot[2], point * (reduced ? 0.5F : 0.9F));
            }
        }
        for (Burst b : BURSTS) burst(vc, m, cam, camLeft, camUp, b, now - b.start, reduced);
        for (Tidal t : TIDALS) {
            float age = now - t.start;
            if (age >= 0 && age <= t.life) tidal(vc, m, cam, t, age);
        }
    }

    private static void crescent(VertexConsumer vc, Matrix4f m, Horizon h, float age, float[] rgb, float[] core, float alpha) {
        Minecraft mc = Minecraft.getInstance();
        if (age < 0 || age >= CRESCENT || mc.level == null || !(mc.level.getEntity(h.user) instanceof LivingEntity user)) return;
        Vec3 ahead = new Vec3(h.look.x, 0, h.look.z);
        ahead = ahead.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0, user.yBodyRot) : ahead.normalize();
        Vec3 right = new Vec3(-ahead.z, 0, ahead.x);
        double lean = 1.25;   // nearly upright: the cut goes up
        Vec3 across = right.scale(-Math.cos(lean)).add(0, Math.sin(lean), 0);
        float t = age / CRESCENT;
        SlashLight.crescent(vc, m, user.position().add(0, 1.35, 0), ahead, across, -1.5F, 1.75F, 3.2F, 1.15F,
            Mth.clamp(age / 1.0F + 0.15F, 0, 1), Mth.clamp((t - 0.25F) / 0.75F, 0, 1), (1 - t * t) * alpha, rgb, core, h.seed);
    }

    /** The slit in space: black, with a bright rim; it faces the eye. Either buffer may be null. */
    private static void slit(VertexConsumer black, VertexConsumer glow, Matrix4f m, Vec3 cam, Horizon h, float age) {
        if (age < 0.6F || age > POINT + 0.6F) return;
        float open = out((age - 0.6F) / 1.6F), close = Mth.clamp((age - 2.6F) / (POINT - 2.6F), 0, 1);
        close = close * close * close;
        float length = 2.5F * open * (1 - close), wide = 0.30F * open * (1 - 0.5F * close), fade = 1 - smooth((age - POINT + 0.2F) / 0.8F);
        if (length < 0.02F || fade <= 0.01F) return;
        Vec3 look = new Vec3(h.look.x, 0, h.look.z);
        look = look.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : look.normalize();
        Vec3 along = new Vec3(-look.z * 0.36, 1, look.x * 0.36).normalize();
        Vec3 side = along.cross(h.middle.subtract(cam));
        side = side.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : side.normalize();
        int parts = 26;
        Vec3 lastL = null, lastR = null;
        for (int i = 0; i <= parts; i++) {
            float u = i / (float) parts * 2 - 1;
            float w = wide * (float) Math.pow(Math.max(0, 1 - u * u), 0.8);
            float torn = wide * 0.5F * Math.max(0, 1 - u * u);
            Vec3 at = h.middle.add(along.scale(u * length));
            Vec3 l = at.subtract(side.scale(w + torn * (SlashPattern.noise(u * 5 + 9, age * 0.35F, h.seed) - 0.5F)));
            Vec3 r = at.add(side.scale(w + torn * (SlashPattern.noise(u * 5 + 9, age * 0.35F + 40, h.seed) - 0.5F)));
            if (lastL != null) {
                if (black != null) BladeFxRenderer.quad(black, m, lastL, lastR, r, l, 0, 0, 0, fade, 0, 0, 0, fade);
                if (glow != null)
                    for (Vec3[] e : new Vec3[][]{{lastL, l}, {lastR, r}}) {
                        FxDraw.line(glow, m, e[0], e[1], cam, 0.22F, MAGENTA[0], MAGENTA[1], MAGENTA[2], 0.45F * fade);
                        FxDraw.line(glow, m, e[0], e[1], cam, 0.05F, PINK[0], PINK[1], PINK[2], fade);
                    }
            }
            lastL = l;
            lastR = r;
        }
    }

    /** Light that falls in, in curves. */
    private static void streaks(VertexConsumer vc, Matrix4f m, Vec3 cam, Horizon h, float age, float alpha) {
        if (alpha <= 0.02F || age < POINT) return;
        alpha *= smooth((age - POINT) / 4);
        Vec3 a1 = EventHorizonRenderer.AXIS.cross(new Vec3(0.31, 0.1, 0.9)).normalize(), a2 = EventHorizonRenderer.AXIS.cross(a1);
        for (int i = 0; i < 42; i++) {
            long s = h.seed + i * 67L;
            float phase = (age * (0.055F + 0.03F * BladeFxRenderer.hash(s + 5)) + BladeFxRenderer.hash(s)) % 1;
            float from = 3.2F + 3.6F * BladeFxRenderer.hash(s + 1), angle = BladeFxRenderer.hash(s + 3) * Mth.TWO_PI, high = (BladeFxRenderer.hash(s + 7) - 0.5F) * 2.6F;
            Vec3 last = null;
            for (int k = 0; k < 5; k++) {
                float t = Mth.clamp(phase - k * 0.022F, 0, 1), r = Mth.lerp(t * t, from, h.radius * 1.4F), a = angle + t * t * 3.2F;
                Vec3 at = h.middle.add(a1.scale(Mth.cos(a) * r)).add(a2.scale(Mth.sin(a) * r)).add(EventHorizonRenderer.AXIS.scale(high * (1 - t)));
                if (last != null) {
                    float[] rgb = i % 4 == 0 ? PINK : i % 4 == 1 ? ORANGE : MAGENTA;
                    FxDraw.line(vc, m, last, at, cam, 0.022F, rgb[0], rgb[1], rgb[2], alpha * Mth.sin(phase * Mth.PI) * (1 - k * 0.18F) * 0.8F);
                }
                last = at;
            }
        }
    }

    // ------------------------------------------------------------------ the hole without its light bending

    private static void disk(VertexConsumer vc, Matrix4f m, Vec3 cam, Horizon h, float age, boolean glow) {
        float size = h.size(age), shown = smooth((age - POINT) / 5) * (1 - h.closing(age)), heat = heat(h, age);
        float[] hot = hot(h, age);
        Vec3 axis = EventHorizonRenderer.AXIS, a1 = axis.cross(new Vec3(0.31, 0.1, 0.9)).normalize(), a2 = axis.cross(a1);
        Vec3 sight = h.middle.subtract(cam).normalize();
        int around = 72, rings = 9;
        for (int i = 0; i < around; i++)
            for (int j = 0; j < rings; j++) {
                for (int k = 0; k < 4; k++) {
                    int di = k == 1 || k == 2 ? 1 : 0, dj = k >= 2 ? 1 : 0;
                    float a = (i + di) * Mth.TWO_PI / around, r = 1.7F + 4.1F * (j + dj) * (j + dj) / (rings * rings);
                    Vec3 d = a1.scale(Mth.cos(a)).add(a2.scale(Mth.sin(a))), p = h.middle.add(d.scale(r * size));
                    float turned = a - age * 0.8F / (float) Math.pow(r, 1.5);
                    float n = SlashPattern.noise(Mth.cos(turned) * 2.4F + r * 1.7F, Mth.sin(turned) * 2.4F + r * 0.6F, h.seed) * 0.6F
                        + SlashPattern.noise(r * 9, Mth.cos(turned) * 2 + Mth.sin(turned), h.seed + 1) * 0.5F;
                    float edge = smooth((r - 1.7F) / 0.4F) * smooth((5.8F - r) / 2.6F), inner = (float) Math.exp(-(r - 1.9) * 0.95);
                    float toward = (float) Math.pow(Mth.clamp(1 - 0.5 * axis.cross(d).dot(sight), 0.3, 1.6), 1.8);
                    float light = edge * Mth.clamp((n - 0.28F) * 2, 0, 1) * shown * (glow ? toward * (0.35F + 0.9F * inner) : 0.55F + 0.4F * inner);
                    vc.addVertex(m, (float) p.x, (float) p.y, (float) p.z).setColor(
                        Mth.lerp(heat, Mth.lerp(inner, glow ? ORANGE[0] : EMBER[0], 1), hot[0]), Mth.lerp(heat, Mth.lerp(inner, glow ? ORANGE[1] : EMBER[1], 0.78F), hot[1]),
                        Mth.lerp(heat, Mth.lerp(inner, glow ? ORANGE[2] : EMBER[2], 0.52F), hot[2]), Mth.clamp(light, 0, 1));
                }
            }
    }

    /** The photon ring and the arc of the disk's far side, round the hole as the eye sees it. */
    private static void halo(VertexConsumer vc, Matrix4f m, Vec3 cam, Horizon h, float age, float[] hot) {
        float size = h.size(age), shown = smooth((age - POINT) / 5) * (1 - h.closing(age)), heat = heat(h, age);
        Vec3 sight = h.middle.subtract(cam).normalize();
        Vec3 up = EventHorizonRenderer.AXIS.subtract(sight.scale(EventHorizonRenderer.AXIS.dot(sight)));
        up = up.lengthSqr() < 1.0E-4 ? new Vec3(0, 1, 0) : up.normalize();
        Vec3 right = sight.cross(up);
        int around = 64;
        for (int band = 0; band < 2; band++) {
            float in = band == 0 ? 1.04F : 1.35F, middle = band == 0 ? 1.13F : 1.72F, out = band == 0 ? 1.28F : 2.5F;
            for (int i = 0; i < around; i++) {
                float[] a = {i * Mth.TWO_PI / around, (i + 1) * Mth.TWO_PI / around};
                for (int half = 0; half < 2; half++) {
                    float[] r = half == 0 ? new float[]{in, middle} : new float[]{middle, out};
                    for (int k = 0; k < 4; k++) {
                        float an = a[k == 1 || k == 2 ? 1 : 0];
                        boolean outer = k >= 2, bright = half == 0 == outer;
                        float rise = Mth.sin(an) > 0 ? 1 : 0.55F, arc = band == 0 ? 0.8F : 0.6F * rise * Math.abs(Mth.sin(an)) * (0.6F + 0.4F * Mth.cos(an));
                        Vec3 p = h.middle.add(right.scale(Mth.cos(an) * r[outer ? 1 : 0] * size)).add(up.scale(Mth.sin(an) * r[outer ? 1 : 0] * size));
                        float[] rgb = band == 0 ? MAGENTA : ORANGE;
                        vc.addVertex(m, (float) p.x, (float) p.y, (float) p.z).setColor(Mth.lerp(heat, rgb[0], hot[0]), Mth.lerp(heat, rgb[1] + (band == 0 ? 0.25F : 0.2F), hot[1]),
                            Mth.lerp(heat, rgb[2], hot[2]), bright ? Mth.clamp(shown * arc * (1 + heat * 0.5F), 0, 1) : 0);
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ the burst

    private static void burst(VertexConsumer vc, Matrix4f m, Vec3 cam, Vector3f camLeft, Vector3f camUp, Burst b, float age, boolean reduced) {
        if (age < 0) return;
        float scale = reduced ? 0.5F : 1;
        if (age < FLASH) {
            float k = 1 - age / FLASH;
            FxDraw.star(vc, m, b.middle, camLeft, camUp, b.reach * (0.5F + 0.4F * k), BLUE[0], BLUE[1], BLUE[2], k * k * 0.95F * scale);
        }
        if (age < SHELL) {
            float t = age / SHELL;
            shell(vc, m, cam, b, 0.2F + out(t) * b.reach * 1.35F, (1 - t) * (1 - t) * scale);
        }
        if (age < RING) ground(vc, m, b, age / RING, scale);
        for (int i = 0; i < 170; i++) {
            long s = b.seed + i * 71L;
            float life = 7 + BladeFxRenderer.hash(s) * (SPARKS - 8);
            if (age > life) continue;
            float az = BladeFxRenderer.hash(s + 1) * Mth.TWO_PI, el = (BladeFxRenderer.hash(s + 2) - 0.45F) * 2.4F;
            float speed = (0.25F + 1.15F * BladeFxRenderer.hash(s + 3)) * b.reach / 5;
            Vec3 way = new Vec3(Mth.cos(az) * Mth.cos(el), Mth.sin(el), Mth.sin(az) * Mth.cos(el));
            Vec3 head = fly(b.middle, way, speed, age), tail = fly(b.middle, way, speed, Math.max(0, age - 1.4F));
            float left = 1 - age / life, cool = Mth.clamp(age / 10, 0, 1);
            FxDraw.line(vc, m, tail, head, cam, 0.02F + 0.035F * left, Mth.lerp(cool, BLUE[0], MAGENTA[0]), Mth.lerp(cool, BLUE[1], MAGENTA[1] + 0.2F),
                Mth.lerp(cool, BLUE[2], MAGENTA[2]), left);
        }
    }

    private static Vec3 fly(Vec3 from, Vec3 way, float speed, float t) {
        return from.add(way.scale(speed * (1 - Math.exp(-0.16 * t)) / 0.16)).add(0, -0.006 * t * t, 0);
    }

    /** A shell that shows where the eye looks along it, with torn light in it. */
    private static void shell(VertexConsumer vc, Matrix4f m, Vec3 cam, Burst b, float radius, float alpha) {
        if (alpha <= 0.01F) return;
        int stacks = 18, slices = 32;
        for (int i = 0; i < stacks; i++)
            for (int j = 0; j < slices; j++)
                for (int k = 0; k < 4; k++) {
                    float el = Mth.PI * (i + (k >= 2 ? 1 : 0)) / stacks - Mth.HALF_PI, az = Mth.TWO_PI * (j + (k == 1 || k == 2 ? 1 : 0)) / slices;
                    Vec3 n = new Vec3(Mth.cos(el) * Mth.cos(az), Mth.sin(el), Mth.cos(el) * Mth.sin(az)), p = b.middle.add(n.scale(radius));
                    float rim = (float) Math.pow(1 - Math.abs(n.dot(cam.subtract(p).normalize())), 3);
                    float torn = 0.55F + 0.8F * SlashPattern.noise((float) (n.x + n.z) * 4, (float) n.y * 6, b.seed);
                    vc.addVertex(m, (float) p.x, (float) p.y, (float) p.z).setColor(BLUE[0], BLUE[1], BLUE[2], Mth.clamp(rim * torn * alpha * 1.2F, 0, 1));
                }
    }

    private static void ground(VertexConsumer vc, Matrix4f m, Burst b, float t, float scale) {
        float radius = 0.4F + out(t) * b.reach * 1.6F, alpha = (float) Math.pow(1 - t, 1.6) * 0.8F * scale;
        int around = 72;
        Vec3 c = new Vec3(b.middle.x, b.ground, b.middle.z);
        float r = Mth.lerp(Mth.clamp(t * 1.4F, 0, 1), BLUE[0], MAGENTA[0]), g = Mth.lerp(Mth.clamp(t * 1.4F, 0, 1), BLUE[1], MAGENTA[1]), bl = Mth.lerp(t, BLUE[2], MAGENTA[2]);
        for (int i = 0; i < around; i++)
            for (int k = 0; k < 4; k++) {
                float a = (i + (k == 1 || k == 2 ? 1 : 0)) * Mth.TWO_PI / around;
                float torn = 0.4F + SlashPattern.noise(Mth.cos(a) * 7, Mth.sin(a) * 7, b.seed + 3);
                boolean outer = k >= 2;
                float at = outer ? radius : Math.max(0, radius - 0.5F - 1.3F * torn * (1 - t * 0.5F));
                vc.addVertex(m, (float) (c.x + Mth.cos(a) * at), (float) c.y, (float) (c.z + Mth.sin(a) * at)).setColor(r, g, bl, outer ? Mth.clamp(alpha * torn, 0, 1) : 0);
            }
    }

    // ------------------------------------------------------------------ the tidal pull

    private static void tidal(VertexConsumer vc, Matrix4f m, Vec3 cam, Tidal t, float age) {
        float n = age / t.life, alpha = (1 - n) * (1 - n);
        if (alpha <= 0.02F) return;
        Vec3 to = t.pos.add(t.toward.scale(1.6 + 0.5 * n));
        BladeFxRenderer.arc(vc, m, t.pos, to, cam, 5, 0.16F, 0.045F, MAGENTA[0], MAGENTA[1], MAGENTA[2], alpha * 0.85F, t.seed);
        BladeFxRenderer.arc(vc, m, t.pos, to, cam, 5, 0.10F, 0.020F, WHITE[0], WHITE[1], WHITE[2], alpha * 0.90F, t.seed + 3L);
    }
}
