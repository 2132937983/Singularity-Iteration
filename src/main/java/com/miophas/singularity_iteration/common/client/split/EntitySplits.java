// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.split;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.render.FxDraw;
import com.miophas.singularity_iteration.common.client.render.IrisCompat;
import com.miophas.singularity_iteration.common.client.render.SiFxBuffers;
import com.miophas.singularity_iteration.common.split.EntitySplitPacket;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.Tags;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.239 (SlashBlade collab R1): models split by a cut ({@link EntitySplitPacket}).
 *
 * <p>The entity's renderer draws it once into a {@link SplitMesh}, as it stands and without the red of the hit. From then on
 * the entity itself is not drawn ({@link #hides}, asked by a mixin of the render dispatcher) and its two halves are: the
 * lower stays, the upper slides down the cut, tips and falls ({@link SplitMotion}), the cut faces are closed and glow, and
 * both halves burn away from the cut outward. It works on whatever the renderer draws as entity boxes, with any model system.
 *
 * <p>When that does not work (a boss, whose own death matters; a model that draws something else, is too heavy or throws; a
 * plane that misses it; too many splits at once), and on entities that survive the cut, a glowing seam runs round the entity
 * where the plane crosses it, and the entity keeps its own look.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class EntitySplits {
    private EntitySplits() {}

    private static final int MAX_SPLITS = 16, SEAM_LIFE = 12;
    /** A split entity stays hidden this long at most (its death takes 20 ticks); one that is alive after all is shown. */
    private static final int HIDE = 60, REVIVE = 6;

    private static final List<Split> SPLITS = new ArrayList<>();
    private static final List<Seam> SEAMS = new ArrayList<>();
    private static int ticks;

    static {
        EntitySplitPacket.HOOK = EntitySplits::accept;
    }

    private static final class Split {
        final Entity entity;
        final Vec3 origin;
        final float nx, ny, nz, d, reachUp, reachDown, scale;
        final Vector3f slide, axis, pivot;
        final List<SplitMesh.Face> faces;
        final int start = ticks;
        /** The halves before they burn. */
        List<SplitMesh.Face> lower, upper;
        List<float[]> caps;
        /** The faces that close each half this frame, and the upper half's movement. */
        List<float[]> lowerCaps = List.of(), upperCaps = List.of();
        final Matrix4f move = new Matrix4f();

        Split(Entity entity, Vec3 origin, List<SplitMesh.Face> faces, float[] plane, float reachUp, float reachDown, List<float[]> caps) {
            this.entity = entity;
            this.origin = origin;
            this.faces = faces;
            this.nx = plane[0];
            this.ny = plane[1];
            this.nz = plane[2];
            this.d = plane[3];
            this.reachUp = reachUp;
            this.reachDown = reachDown;
            this.caps = caps;
            this.scale = SplitMotion.scale(entity.getBbWidth());
            Vector3f down = new Vector3f(nx * ny, ny * ny - 1, nz * ny);   // gravity along the plane
            if (down.length() < 0.05F) down.set(1, 0, 0).sub(new Vector3f(nx, ny, nz).mul(nx));
            this.slide = down.normalize();
            Vector3f a = new Vector3f(slide.z, 0, -slide.x);               // up x slide: the top tips downhill
            this.axis = a.length() < 0.01F ? new Vector3f(1, 0, 0) : a.normalize();
            this.pivot = new Vector3f();
            int n = 0;
            for (float[] cap : caps) for (int i = 0; i < cap.length; i += 3, n++) pivot.add(cap[i], cap[i + 1], cap[i + 2]);
            if (n > 0) pivot.div(n);
        }

        void cut(float age) {
            float burn = SplitMotion.burn(age);
            if (burn <= 0) {
                if (lower == null) {
                    lower = half(false, 0, null);
                    upper = half(true, 0, null);
                }
                lowerCaps = upperCaps = caps;
            } else {
                List<float[]> low = new ArrayList<>(), up = new ArrayList<>();
                lower = half(false, burn * reachDown * 1.02F, low);
                upper = half(true, burn * reachUp * 1.02F, up);
                lowerCaps = SplitClip.caps(low, nx, ny, nz);
                upperCaps = SplitClip.caps(up, nx, ny, nz);
            }
            float s = SplitMotion.slide(age) * scale;
            move.identity()
                .translate(slide.x * s + nx * 0.015F, slide.y * s + ny * 0.015F - SplitMotion.drop(age) * scale, slide.z * s + nz * 0.015F)
                .translate(pivot).rotate(SplitMotion.tip(age), axis).translate(-pivot.x, -pivot.y, -pivot.z);
        }

        /** The faces of one half, less what lies within {@code burnt} of the cut. */
        private List<SplitMesh.Face> half(boolean above, float burnt, List<float[]> cuts) {
            float s = above ? 1 : -1;
            List<SplitMesh.Face> out = new ArrayList<>();
            for (SplitMesh.Face f : faces) {
                float[] p = SplitClip.clip(f.poly(), s * nx, s * ny, s * nz, s * d - burnt, cuts);
                if (p.length > 0) out.add(new SplitMesh.Face(f.type(), p, f.overlay(), f.light()));
            }
            return out;
        }
    }

    /** A glowing line round an entity, in coordinates relative to it. */
    private record Seam(Entity entity, List<float[]> lines, int start) {}

    /** True while this entity's halves stand in for it. */
    public static boolean hides(Entity entity) {
        if (SPLITS.isEmpty()) return false;
        for (Split s : SPLITS)
            if (s.entity == entity) return !(ticks - s.start > REVIVE && entity.isAlive());
        return false;
    }

    private static void accept(EntitySplitPacket p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || p.normal().lengthSqr() < 1.0E-6) return;
        Vec3 n = p.normal().normalize();
        if (n.y < 0) n = n.scale(-1);
        for (int id : p.killed()) {
            Entity e = mc.level.getEntity(id);
            if (e != null && !split(mc, e, p.point(), n)) seam(e, p.point(), n);
        }
        for (int id : p.wounded()) {
            Entity e = mc.level.getEntity(id);
            if (e != null) seam(e, p.point(), n);
        }
    }

    /** Splits the entity's model; false when it cannot be split. */
    private static boolean split(Minecraft mc, Entity e, Vec3 point, Vec3 n) {
        if (e == mc.player || e.isInvisible() || e.isMultipartEntity() || e.getType().is(Tags.EntityTypes.BOSSES)
            || SPLITS.size() >= MAX_SPLITS || hides(e)) return false;
        float partial = mc.getTimer().getGameTimeDeltaPartialTick(false);
        Vec3 origin = e.getPosition(partial);
        float[] plane = plane(point, n, origin);
        SplitMesh mesh = new SplitMesh();
        LivingEntity living = e instanceof LivingEntity l ? l : null;
        int hurt = living == null ? 0 : living.hurtTime, death = living == null ? 0 : living.deathTime;
        try {
            if (living != null) living.hurtTime = living.deathTime = 0;   // neither red nor falling over
            record(mc, e, partial, mesh);
        } catch (RuntimeException | LinkageError t) {
            Singularity_Iteration.LOGGER.debug("Cannot split the model of {}: {}", e.getType(), t.toString());
            return false;
        } finally {
            if (living != null) {
                living.hurtTime = hurt;
                living.deathTime = death;
            }
        }
        if (!mesh.finish()) return false;
        float up = 0, down = 0;
        List<float[]> cuts = new ArrayList<>();
        for (SplitMesh.Face f : mesh.faces) {
            SplitClip.clip(f.poly(), plane[0], plane[1], plane[2], plane[3], cuts);
            for (int i = 0; i < f.poly().length; i += SplitClip.STRIDE) {
                float dist = f.poly()[i] * plane[0] + f.poly()[i + 1] * plane[1] + f.poly()[i + 2] * plane[2] + plane[3];
                up = Math.max(up, dist);
                down = Math.max(down, -dist);
            }
        }
        List<float[]> caps = SplitClip.caps(cuts, plane[0], plane[1], plane[2]);
        if (caps.isEmpty() || up < 0.05F || down < 0.05F) return false;
        // one draw call for each render type
        mesh.faces.sort(java.util.Comparator.comparingInt(f -> System.identityHashCode(f.type())));
        SPLITS.add(new Split(e, origin, mesh.faces, plane, up, down, caps));
        return true;
    }

    private static <E extends Entity> void record(Minecraft mc, E e, float partial, SplitMesh mesh) {
        var dispatcher = mc.getEntityRenderDispatcher();
        EntityRenderer<? super E> renderer = dispatcher.getRenderer(e);
        PoseStack pose = new PoseStack();
        Vec3 offset = renderer.getRenderOffset(e, partial);
        pose.translate(offset.x, offset.y, offset.z);
        renderer.render(e, e.getViewYRot(partial), partial, pose, mesh, dispatcher.getPackedLightCoords(e, partial));
    }

    /** The plane in coordinates relative to {@code origin}: its normal and d. */
    private static float[] plane(Vec3 point, Vec3 n, Vec3 origin) {
        return new float[]{(float) n.x, (float) n.y, (float) n.z, (float) -n.dot(point.subtract(origin))};
    }

    private static void seam(Entity e, Vec3 point, Vec3 n) {
        float[] plane = plane(point, n, e.position());
        AABB b = e.getBoundingBox().move(e.position().scale(-1)).inflate(0.03);
        List<float[]> cuts = new ArrayList<>();
        for (float[] face : box(b)) SplitClip.clip(face, plane[0], plane[1], plane[2], plane[3], cuts);
        List<float[]> lines = SplitClip.caps(cuts, plane[0], plane[1], plane[2]);
        if (!lines.isEmpty()) SEAMS.add(new Seam(e, lines, ticks));
    }

    private static float[][] box(AABB b) {
        double[][] c = {{b.minX, b.minY, b.minZ}, {b.maxX, b.minY, b.minZ}, {b.maxX, b.minY, b.maxZ}, {b.minX, b.minY, b.maxZ},
            {b.minX, b.maxY, b.minZ}, {b.maxX, b.maxY, b.minZ}, {b.maxX, b.maxY, b.maxZ}, {b.minX, b.maxY, b.maxZ}};
        int[][] f = {{0, 1, 2, 3}, {4, 5, 6, 7}, {0, 1, 5, 4}, {1, 2, 6, 5}, {2, 3, 7, 6}, {3, 0, 4, 7}};
        float[][] out = new float[6][4 * SplitClip.STRIDE];
        for (int i = 0; i < 6; i++)
            for (int v = 0; v < 4; v++)
                for (int k = 0; k < 3; k++) out[i][v * SplitClip.STRIDE + k] = (float) c[f[i][v]][k];
        return out;
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            SPLITS.clear();
            SEAMS.clear();
            return;
        }
        if (mc.isPaused()) return;
        ticks++;
        for (Iterator<Split> it = SPLITS.iterator(); it.hasNext(); ) {
            Split s = it.next();
            int age = ticks - s.start;
            // the halves are gone; the entity stays hidden until its own death ends
            if (s.entity.level() != mc.level || age > HIDE || age > SplitMotion.LIFE && (s.entity.isRemoved() || s.entity.isAlive())) it.remove();
        }
        SEAMS.removeIf(s -> ticks - s.start > SEAM_LIFE || s.entity.isRemoved() || s.entity.level() != mc.level);
    }

    @SubscribeEvent
    static void onRender(RenderLevelStageEvent event) {
        if (SPLITS.isEmpty() && SEAMS.isEmpty() || IrisCompat.isShadowPass()) return;
        boolean solid = event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES, fx = IrisCompat.isFxStage(event);
        if (!solid && !fx) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float now = ticks + (mc.isPaused() ? 0 : partial);
        Vec3 cam = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        PoseStack pose = event.getPoseStack();
        if (solid) {
            for (Split s : SPLITS) {
                float age = now - s.start;
                if (age > SplitMotion.LIFE) continue;
                s.cut(age);
                pose.pushPose();
                pose.translate(s.origin.x - cam.x, s.origin.y - cam.y, s.origin.z - cam.z);
                draw(buffers, pose, s.lower);
                pose.mulPose(s.move);
                draw(buffers, pose, s.upper);
                pose.popPose();
            }
            buffers.endBatch();
        }
        if (fx) {
            VertexConsumer faces = SiFxBuffers.translucent(buffers);
            for (Split s : SPLITS) caps(s, now, faces, pose, cam, false);
            SiFxBuffers.endTranslucent(buffers);
            VertexConsumer glow = SiFxBuffers.glow(buffers);
            for (Split s : SPLITS) caps(s, now, glow, pose, cam, true);
            for (Seam s : SEAMS) seam(s, now, partial, glow, pose, cam);
            SiFxBuffers.endGlow(buffers);
        }
    }

    private static void draw(MultiBufferSource buffers, PoseStack pose, List<SplitMesh.Face> faces) {
        Matrix4f m = pose.last().pose();
        Matrix3f normal = new Matrix3f(m).invert().transpose();
        Vector3f at = new Vector3f(), dir = new Vector3f();
        RenderType type = null;
        VertexConsumer vc = null;
        boolean quads = true;
        for (SplitMesh.Face f : faces) {
            if (f.type() != type) {
                type = f.type();
                vc = buffers.getBuffer(type);
                quads = type.mode() == VertexFormat.Mode.QUADS;
            }
            int n = f.poly().length / SplitClip.STRIDE;
            // a fan from the first vertex, two triangles to a quad
            for (int i = 1; i + 1 < n; i += quads ? 2 : 1) {
                vertex(vc, m, normal, at, dir, f, 0);
                vertex(vc, m, normal, at, dir, f, i);
                vertex(vc, m, normal, at, dir, f, i + 1);
                if (quads) vertex(vc, m, normal, at, dir, f, Math.min(i + 2, n - 1));
            }
        }
    }

    private static void vertex(VertexConsumer vc, Matrix4f m, Matrix3f normal, Vector3f at, Vector3f dir, SplitMesh.Face f, int i) {
        float[] p = f.poly();
        int o = i * SplitClip.STRIDE;
        m.transformPosition(p[o], p[o + 1], p[o + 2], at);
        normal.transform(p[o + 5], p[o + 6], p[o + 7], dir).normalize();
        vc.addVertex(at.x, at.y, at.z).setColor(p[o + 8], p[o + 9], p[o + 10], p[o + 11]).setUv(p[o + 3], p[o + 4])
            .setOverlay(f.overlay()).setLight(f.light()).setNormal(dir.x, dir.y, dir.z);
    }

    /** The cut faces: a dark, cooling base, or ({@code glow}) their light and a bright rim. */
    private static void caps(Split s, float now, VertexConsumer vc, PoseStack pose, Vec3 cam, boolean glow) {
        float age = now - s.start;
        if (age > SplitMotion.LIFE) return;
        float heat = SplitMotion.heat(age);
        for (int half = 0; half < 2; half++) {
            pose.pushPose();
            pose.translate(s.origin.x - cam.x, s.origin.y - cam.y, s.origin.z - cam.z);
            Matrix4f world = new Matrix4f().translation((float) (s.origin.x - cam.x), (float) (s.origin.y - cam.y), (float) (s.origin.z - cam.z));
            if (half == 1) {
                pose.mulPose(s.move);
                world.mul(s.move);
            }
            Matrix4f m = pose.last().pose();
            for (float[] cap : half == 0 ? s.lowerCaps : s.upperCaps) {
                float r = glow ? heat * 0.8F : 0.16F + 0.84F * heat, g = glow ? heat * 0.2F : 0.05F + 0.33F * heat, b = glow ? heat * 0.02F : 0.03F + 0.04F * heat;
                int n = cap.length / 3;
                for (int i = 1; i + 1 < n; i += 2) {
                    int[] q = {0, i, i + 1, Math.min(i + 2, n - 1)};
                    for (int k = 0; k < 8; k++) {   // both sides
                        int v = q[k < 4 ? k : 7 - k] * 3;
                        vc.addVertex(m, cap[v], cap[v + 1], cap[v + 2]).setColor(r, g, b, glow ? 0.45F * heat : 1F);
                    }
                }
            }
            pose.popPose();
            if (glow && heat > 0.02F)
                for (float[] cap : half == 0 ? s.lowerCaps : s.upperCaps) outline(vc, pose, world, cap, 0.022F, heat);
        }
    }

    private static void outline(VertexConsumer vc, PoseStack pose, Matrix4f toCamera, float[] loop, float width, float alpha) {
        int n = loop.length / 3;
        Vector3f a = new Vector3f(), b = new Vector3f();
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            toCamera.transformPosition(loop[i * 3], loop[i * 3 + 1], loop[i * 3 + 2], a);
            toCamera.transformPosition(loop[j * 3], loop[j * 3 + 1], loop[j * 3 + 2], b);
            FxDraw.line(vc, pose.last().pose(), a.x, a.y, a.z, b.x, b.y, b.z, Vec3.ZERO, width, 1F, 0.72F, 0.36F, alpha);
        }
    }

    private static void seam(Seam s, float now, float partial, VertexConsumer glow, PoseStack pose, Vec3 cam) {
        float t = (now - s.start) / SEAM_LIFE;
        if (t < 0 || t > 1) return;
        Vec3 at = s.entity.getPosition(partial).subtract(cam);
        Matrix4f world = new Matrix4f().translation((float) at.x, (float) at.y, (float) at.z);
        if (s.entity instanceof LivingEntity living && living.deathTime > 0) {   // it falls over with the body, as LivingEntityRenderer does
            float fall = Math.min(1, (float) Math.sqrt((living.deathTime + partial - 1) / 20F * 1.6F)) * Mth.HALF_PI;
            float yaw = Mth.PI - Mth.rotLerp(partial, living.yBodyRotO, living.yBodyRot) * Mth.DEG_TO_RAD;
            world.rotateY(yaw).rotateZ(Float.isNaN(fall) ? 0 : fall).rotateY(-yaw);
        }
        float alpha = (1 - t) * (1 - t);
        for (float[] loop : s.lines) {
            outline(glow, pose, world, loop, 0.07F * (1 - t) + 0.015F, alpha * 0.55F);
            outline(glow, pose, world, loop, 0.018F, alpha);
        }
    }

    /** For the capture scene: how many models are split and how many seams glow. */
    public static String status() {
        StringBuilder out = new StringBuilder();
        for (Split s : SPLITS) out.append(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(s.entity.getType()).getPath())
            .append(" (").append(s.faces.size()).append(" faces, ").append(s.caps.size()).append(" caps) ");
        for (Seam s : SEAMS) out.append("seam:").append(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(s.entity.getType()).getPath()).append(' ');
        return out.toString().trim();
    }
}
