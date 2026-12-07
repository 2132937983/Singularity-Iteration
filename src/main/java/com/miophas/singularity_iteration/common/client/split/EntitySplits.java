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
import net.minecraft.client.renderer.rendertype.RenderType;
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
 * lower stays, the upper slides down the cut, tips and falls ({@link SplitMotion}), a piece of the lower half with nothing
 * under it (a cut off hand) drops to the ground (0.1.11.240), the cut faces are closed and glow, and all of it burns away from the cut outward. It works on whatever the renderer draws as entity boxes, with any model system.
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
    /** The longest time one frame spent on this since {@link #status} was last asked, in nanoseconds. */
    private static long slowest, frame;

    static {
        EntitySplitPacket.HOOK = EntitySplits::accept;
    }

    /** Some of the model's faces, on one side of the cut, that move together. */
    private static final class Part {
        final List<SplitMesh.Face> source;
        final boolean above;
        final float reach;
        /** The faces before they burn, and what closes them. */
        private List<SplitMesh.Face> whole;
        private List<float[]> wholeCaps;
        /** This frame's faces, the faces that close them, and the movement. */
        List<SplitMesh.Face> faces = List.of();
        List<float[]> caps = List.of();
        final Matrix4f move = new Matrix4f();

        Part(List<SplitMesh.Face> source, boolean above, float reach) {
            this.source = source;
            this.above = above;
            this.reach = reach;
        }

        void cut(float[] plane, float burn) {
            if (burn <= 0 && whole != null) {
                faces = whole;
                caps = wholeCaps;
                return;
            }
            float s = above ? 1 : -1;
            List<float[]> cuts = new ArrayList<>();
            faces = half(source, s * plane[0], s * plane[1], s * plane[2], s * plane[3] - burn * reach * 1.02F, cuts);
            caps = SplitClip.caps(cuts, plane[0], plane[1], plane[2]);
            if (burn <= 0) {
                whole = faces;
                wholeCaps = caps;
            }
        }
    }

    private static List<SplitMesh.Face> half(List<SplitMesh.Face> source, float nx, float ny, float nz, float d, List<float[]> cuts) {
        List<SplitMesh.Face> out = new ArrayList<>();
        for (SplitMesh.Face f : source) {
            float[] p = SplitClip.clip(f.poly(), nx, ny, nz, d, cuts);
            if (p.length > 0) out.add(new SplitMesh.Face(f.type(), p, f.overlay(), f.light()));
        }
        return out;
    }

    private static final class Split {
        final Entity entity;
        final Vec3 origin;
        final float[] plane;
        final float scale, looseHeight;
        final Vector3f slide, axis, pivot = new Vector3f();
        final int start = ticks, size, closed;
        final Part lower, upper, loose;

        Split(Entity entity, Vec3 origin, List<SplitMesh.Face> faces, float[] plane, float reachUp, float reachDown, List<float[]> caps) {
            this.entity = entity;
            this.origin = origin;
            this.plane = plane;
            this.size = faces.size();
            this.closed = caps.size();
            this.scale = SplitMotion.scale(entity.getBbWidth());
            // the lower half's pieces with nothing under them
            List<SplitMesh.Face> below = new ArrayList<>(), stays = new ArrayList<>(), falls = new ArrayList<>();
            List<float[]> clipped = new ArrayList<>();
            for (SplitMesh.Face f : faces) {
                float[] p = SplitClip.clip(f.poly(), -plane[0], -plane[1], -plane[2], -plane[3], null);
                if (p.length == 0) continue;
                below.add(f);
                clipped.add(p);
            }
            boolean[] loose = SplitClip.loose(clipped, 0.04F);
            float ground = Float.MAX_VALUE, bottom = Float.MAX_VALUE;
            for (int i = 0; i < loose.length; i++) {
                (loose[i] ? falls : stays).add(below.get(i));
                for (int o = 1; o < clipped.get(i).length; o += SplitClip.STRIDE) {
                    ground = Math.min(ground, clipped.get(i)[o]);
                    if (loose[i]) bottom = Math.min(bottom, clipped.get(i)[o]);
                }
            }
            this.looseHeight = falls.isEmpty() ? 0 : bottom - ground;
            this.lower = new Part(stays, false, reachDown);
            this.loose = new Part(falls, false, reachDown);
            this.upper = new Part(faces, true, reachUp);
            float nx = plane[0], ny = plane[1], nz = plane[2];
            Vector3f down = new Vector3f(nx * ny, ny * ny - 1, nz * ny);   // gravity along the plane
            if (down.length() < 0.05F) down.set(1, 0, 0).sub(new Vector3f(nx, ny, nz).mul(nx));
            this.slide = down.normalize();
            Vector3f a = new Vector3f(slide.z, 0, -slide.x);               // up x slide: the top tips downhill
            this.axis = a.length() < 0.01F ? new Vector3f(1, 0, 0) : a.normalize();
            int n = 0;
            for (float[] cap : caps) for (int i = 0; i < cap.length; i += 3, n++) pivot.add(cap[i], cap[i + 1], cap[i + 2]);
            if (n > 0) pivot.div(n);
        }

        Part[] parts() { return new Part[]{lower, upper, loose}; }

        void cut(float age) {
            float burn = SplitMotion.burn(age);
            for (Part p : parts()) p.cut(plane, burn);
            float s = SplitMotion.slide(age) * scale;
            upper.move.identity()
                .translate(slide.x * s + plane[0] * 0.015F, slide.y * s + plane[1] * 0.015F - SplitMotion.drop(age) * scale, slide.z * s + plane[2] * 0.015F)
                .translate(pivot).rotate(SplitMotion.tip(age), axis).translate(-pivot.x, -pivot.y, -pivot.z);
            loose.move.identity().translate(0, -SplitMotion.fall(age, looseHeight), 0);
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
        if (SPLITS.size() >= MAX_SPLITS || hides(e) || EntityShatters.hides(e)) return false;
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 origin = e.getPosition(partial);
        float[] plane = plane(point, n, origin);
        SplitMesh mesh = body(mc, e, partial);
        if (mesh == null) return false;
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

    /**
     * The model of an entity whose body takes the place of its death, as it stands and without the red of the hit; null for
     * the own player, bosses, invisible and multipart entities, and models that cannot be recorded.
     */
    static SplitMesh body(Minecraft mc, Entity e, float partial) {
        if (e == mc.player || e.isInvisible() || e.isMultipartEntity() || e.getType().builtInRegistryHolder().is(Tags.EntityTypes.BOSSES)) return null;
        LivingEntity living = e instanceof LivingEntity l ? l : null;
        int hurt = living == null ? 0 : living.hurtTime, death = living == null ? 0 : living.deathTime;
        try {
            if (living != null) living.hurtTime = living.deathTime = 0;   // neither red nor falling over
            return record(mc, e, partial);
        } finally {
            if (living != null) {
                living.hurtTime = hurt;
                living.deathTime = death;
            }
        }
    }

    /** True when a model is being recorded into these buffers: what only looks right where it is drawn is left out. */
    public static boolean records(net.minecraft.client.renderer.MultiBufferSource buffers) { return buffers instanceof SplitMesh; }

    /** What the entity's renderer draws now, relative to the entity; null when there is nothing, too much, or it throws. */
    static <E extends Entity> SplitMesh record(Minecraft mc, E e, float partial) {
        SplitMesh mesh = new SplitMesh();
        try {
            var dispatcher = mc.getEntityRenderDispatcher();
            PoseStack pose = new PoseStack();
            com.miophas.singularity_iteration.common.client.render.NativeModelDraw.entity(e, partial, pose, mesh,
                dispatcher.getPackedLightCoords(e, partial));
        } catch (RuntimeException | LinkageError t) {
            Singularity_Iteration.LOGGER.debug("Cannot record the model of {}: {}", e.getType(), t.toString());
            return null;
        }
        return mesh.finish() ? mesh : null;
    }

    /** The faces {@link #record} gives but for glowing layers (they lie over others), for effects outside this package: x y z of each corner. */
    public static List<float[]> outline(Entity e, float partial) {
        SplitMesh mesh = record(Minecraft.getInstance(), e, partial);
        List<float[]> out = new ArrayList<>();
        RenderType last = null;
        boolean skip = false;
        if (mesh != null)
            for (SplitMesh.Face f : mesh.faces) {
                if (f.type() != last) {
                    last = f.type();
                    skip = com.miophas.singularity_iteration.common.client.render.SiRenderTypes.isBladeGlow(last) || last.toString().startsWith("RenderType[eyes:");
                }
                if (skip) continue;
                int n = f.poly().length / SplitClip.STRIDE;
                float[] p = new float[n * 3];
                for (int i = 0; i < n; i++) System.arraycopy(f.poly(), i * SplitClip.STRIDE, p, i * 3, 3);
                out.add(p);
            }
        return out;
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
    static void onRenderAfterOpaqueFeatures(RenderLevelStageEvent.AfterOpaqueFeatures event) {
        onRender(event);
    }

    @SubscribeEvent
    static void onRenderAfterTranslucentBlocks(RenderLevelStageEvent.AfterTranslucentBlocks event) {
        onRender(event);
    }

    @SubscribeEvent
    static void onRenderAfterTranslucentParticles(RenderLevelStageEvent.AfterTranslucentParticles event) {
        onRender(event);
    }

    static void onRender(RenderLevelStageEvent event) {
        if (SPLITS.isEmpty() && SEAMS.isEmpty() || IrisCompat.isShadowPass()) return;
        boolean solid = event instanceof RenderLevelStageEvent.AfterOpaqueFeatures, fx = IrisCompat.isFxStage(event);
        if (!solid && !fx) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        long began = System.nanoTime();
        float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float now = ticks + (mc.isPaused() ? 0 : partial);
        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        PoseStack pose = event.getPoseStack();
        if (solid) {
            for (Split s : SPLITS) {
                float age = now - s.start;
                if (age > SplitMotion.LIFE) continue;
                s.cut(age);
                pose.pushPose();
                pose.translate(s.origin.x - cam.x, s.origin.y - cam.y, s.origin.z - cam.z);
                for (Part p : s.parts()) {
                    pose.pushPose();
                    pose.mulPose(p.move);
                    draw(buffers, pose, p.faces);
                    pose.popPose();
                }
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
        frame = solid ? System.nanoTime() - began : frame + System.nanoTime() - began;
        slowest = Math.max(slowest, frame);
    }

    static void draw(MultiBufferSource buffers, PoseStack pose, List<SplitMesh.Face> faces) {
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
        for (Part part : s.parts()) {
            pose.pushPose();
            pose.translate(s.origin.x - cam.x, s.origin.y - cam.y, s.origin.z - cam.z);
            Matrix4f world = new Matrix4f().translation((float) (s.origin.x - cam.x), (float) (s.origin.y - cam.y), (float) (s.origin.z - cam.z));
            pose.mulPose(part.move);
            world.mul(part.move);
            Matrix4f m = pose.last().pose();
            for (float[] cap : part.caps) {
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
                for (float[] cap : part.caps) outline(vc, pose, world, cap, 0.022F, heat);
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

    /** For the capture scene: which models are split, which seams glow, and the slowest frame since the last call. */
    public static String status() {
        StringBuilder out = new StringBuilder();
        for (Split s : SPLITS) out.append(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(s.entity.getType()).getPath())
            .append(" (").append(s.size).append(" faces, ").append(s.closed).append(" caps, ").append(s.loose.source.size()).append(" loose) ");
        for (Seam s : SEAMS) out.append("seam:").append(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(s.entity.getType()).getPath()).append(' ');
        out.append("| slowest frame ").append(slowest / 1000).append(" us");
        slowest = 0;
        return out.toString().trim();
    }
}
