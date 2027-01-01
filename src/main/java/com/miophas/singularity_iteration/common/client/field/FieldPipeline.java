// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.field;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.render.IrisCompat;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import java.nio.FloatBuffer;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL33;
import org.lwjgl.system.MemoryUtil;

/**
 * Draws the coherent field (0.1.11.444): once a frame, when the level is finished and before the hand and the screen elements.
 *
 * <p><b>Why so late.</b> The effects need the finished picture (they bend it) and its depth (a wave runs over the world itself).
 * At this point both are there and the same with and without a shader pack: Iris has written its result into the main target and
 * given the vanilla state back. So there is one way of drawing and nothing depends on a certain pack.
 *
 * <p><b>The passes.</b> Light (half floats, premultiplied: a wave can also take light away), bending (half size), glow, and one
 * pass that puts them together with the motion of the picture. The depth is read in the shaders and never attached. A frame
 * without effects costs nothing: no copy, no pass. A frame that shows only suits at rest has no glow, and copies and draws no more
 * than the rectangle they stand in.
 *
 * <p><b>Afterwards</b> everything that vanilla counts on is as before: main target, blending, depth, culling, texture unit 0, no
 * program, no vertex array.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class FieldPipeline {
    private FieldPipeline() {}

    private static final FieldFrame FRAME = new FieldFrame();
    /** Between the sky and the end of the level: the layers of the bodies may add their skin. */
    private static boolean open;
    private static boolean broken;

    /** By fragment file; null for one that cannot be built. */
    private static final Map<String, FieldProgram> PROGRAMS = ClientState.perReload(new HashMap<>(), p -> { if (p != null) p.delete(); });
    private static @Nullable FieldTarget scene, light, warp, out;
    /** Each half the size of the one before. */
    private static final FieldTarget[] GLOW = new FieldTarget[5];
    private static int width, height, lightWidth;
    private static int vao, vbo, screenVao, screenVbo;
    private static @Nullable FloatBuffer upload;

    private static final FieldQuality QUALITY = new FieldQuality();
    /** Pairs of time stamps, read some frames later; with {@link Clock#ELAPSED} only the first of a pair. */
    private static final int[] STAMPS = new int[8];
    private static int stamp;
    private static boolean timing;
    /** Apple's driver knows time stamps, but they are always 0. */
    private enum Clock { NONE, STAMPS, ELAPSED }
    private static Clock clock = Clock.NONE;

    /** Ticks without effects after which the pictures are given back (30 s). */
    private static final int IDLE = 600;
    private static long drawnAt;
    /** 0..1 how much of the glow there is: at once when something happens, and it fades when only suits at rest are left. */
    private static float glowShare;
    private static double glowAt;
    private static final float[] BOUNDS = new float[6];
    /** The rectangle that is drawn: least x y, greatest x y as shares of the picture; null for all of it. */
    private static float @Nullable [] window;

    static {
        ClientState.onReload(FieldPipeline::reset);
    }

    // ------------------------------------------------------------------ collecting

    /** The frame that is open for the skins of the bodies; null outside the level (a player in the inventory, a shadow map). */
    public static @Nullable FieldFrame open() { return open && !broken && !IrisCompat.isShadowPass() ? FRAME : null; }

    /**
     * Ticks of this client that were not paused. Not the time of the level: the server corrects that every second, and each
     * correction would make every wave jump.
     */
    private static long ticks;

    @SubscribeEvent
    static void tick(ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused()) return;
        ticks++;
        if (scene != null && ticks - drawnAt > IDLE) free();
        if (mc.level != null && !broken && !PROGRAMS.isEmpty() && ticks % 3 == 0) warm();
    }

    /** Once one of the programs was needed the others are built too, one at a time, so that the first take-off does not stop the picture. */
    private static void warm() {
        for (FieldMaterial m : FieldMaterial.values()) if (built(m.vertex, m.fragment)) return;
        for (String s : new String[]{"resolve", "bloom_down", "bloom_up"}) if (built("screen", s)) return;
    }

    private static boolean built(String vertex, String fragment) {
        if (PROGRAMS.containsKey(fragment)) return false;
        program(vertex, fragment);
        return true;
    }

    /** The time of the effects in seconds; it stands when the game is paused. An entity gets to where this tick puts it at {@code now(1)}. */
    public static double now(float partial) { return (ticks + (double) partial) / 20.0; }

    /** For what happens in a tick. */
    public static double now() { return now(0); }

    @SubscribeEvent
    static void begin(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY) return;
        Camera camera = event.getCamera();
        var at = camera.getPosition();
        var look = camera.getLookVector();
        FRAME.begin(at.x, at.y, at.z, look.x(), look.y(), look.z(), (float) (now(event.getPartialTick().getGameTimeDeltaPartialTick(false)) % (1024 * Math.PI)));
        FRAME.detail = FieldQuality.detail(QUALITY.level(FcsClientConfig.fieldQuality()));
        FRAME.strength = FcsClientConfig.quantumFx();
        FRAME.flash = FcsClientConfig.flashScale();
        open = true;
    }

    /** Before the effects that draw on the finished level themselves. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void end(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL || !open) return;
        Minecraft mc = Minecraft.getInstance();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        try {
            if (broken || mc.level == null) return;
            FieldSources.collect(FRAME, partial);
            if (FRAME.isEmpty()) return;
            draw(mc.getMainRenderTarget(), event.getModelViewMatrix(), event.getProjectionMatrix());
        } catch (RuntimeException e) {
            broken = true;
            Singularity_Iteration.LOGGER.error("Coherent field: off until the resource packs load again", e);
            stop();
            restore(mc.getMainRenderTarget());
        } finally {
            open = false;
        }
    }

    // ------------------------------------------------------------------ drawing

    private static void draw(RenderTarget main, Matrix4f modelView, Matrix4f projection) {
        FieldQuality.Level level = QUALITY.level(FcsClientConfig.fieldQuality());
        boolean bends = level != FieldQuality.Level.LOW && FRAME.has(FieldMaterial.Target.WARP), lights = FRAME.has(FieldMaterial.Target.LIGHT);
        boolean calm = FRAME.isCalm();
        double now = now();
        glowShare = calm ? Math.max(0, glowShare - (float) Math.max(0, now - glowAt) * 2) : 1;
        glowAt = now;
        drawnAt = ticks;
        begin(!calm);
        targets(main, level);
        Matrix4f viewProj = new Matrix4f(projection).mul(modelView), inverse = new Matrix4f(viewProj).invert();
        float pixel = 2F / Math.abs(projection.m11());   // of the height of the view, at its middle

        int steps = lights && glowShare > 0.01F ? FieldQuality.glow(level) : 0;
        window = calm && steps == 0 ? window(FRAME.mesh(FieldMaterial.BODY), viewProj) : null;

        // the picture so far
        cut(scene);
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, out.buffer);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, scene.buffer);
        GlStateManager._glBlitFrameBuffer(0, 0, width, height, 0, 0, width, height, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);

        GlStateManager._enableBlend();
        pass(light, FieldMaterial.Target.LIGHT, lights, main, viewProj, inverse, pixel);
        if (bends) pass(warp, FieldMaterial.Target.WARP, true, main, viewProj, inverse, pixel);
        GlStateManager._disableCull();
        if (steps > 0 && !glow(steps)) steps = 0;

        FieldProgram p = program("screen", "resolve");
        if (p != null) {
            GlStateManager._disableBlend();
            out.bind();
            p.use();
            common(p, out, main, viewProj, inverse, pixel);
            sampler(p, "Scene", 1, scene.texture);
            sampler(p, "Light", 2, light.texture);
            sampler(p, "Bloom", 3, steps > 0 ? GLOW[0].texture : light.texture);
            sampler(p, "Warp", 4, warp != null ? warp.texture : light.texture);
            FieldPost q = FRAME.post;
            float optics = level == FieldQuality.Level.LOW ? 0 : 1;
            p.set("Flow", q.flowX, q.flowY, q.flowZ, q.flows() ? FieldQuality.taps(level) : 0);
            p.set("Body", q.bodyX, q.bodyY, q.bodyZ, q.bodyReach);
            p.set("Optics", q.aberration * optics, q.blue, q.edge, q.pulse * optics);
            p.set("Grade", q.red, q.drain, steps > 0 ? 0.16F * q.bloom * glowShare : 0, 1);
            p.set("HasWarp", bends ? 1F : 0F);
            cut(out);
            screen();
        }
        stop();
        restore(main);
    }

    /** Where a mesh is on the screen, or null when it is all round the eye. */
    private static float @Nullable [] window(FieldMesh mesh, Matrix4f viewProj) {
        mesh.bounds(BOUNDS);
        float x0 = 1, y0 = 1, x1 = -1, y1 = -1;
        Vector4f v = new Vector4f();
        for (int i = 0; i < 8; i++) {
            viewProj.transform(v.set(BOUNDS[(i & 1) * 3], BOUNDS[1 + (i >> 1 & 1) * 3], BOUNDS[2 + (i >> 2) * 3], 1));
            if (v.w < 0.05F) return null;
            x0 = Math.min(x0, v.x / v.w);
            y0 = Math.min(y0, v.y / v.w);
            x1 = Math.max(x1, v.x / v.w);
            y1 = Math.max(y1, v.y / v.w);
        }
        return new float[]{x0 * 0.5F + 0.5F, y0 * 0.5F + 0.5F, x1 * 0.5F + 0.5F, y1 * 0.5F + 0.5F};
    }

    /** Leaves out what of a target lies outside the {@link #window}; a few pixels more, since the light is read between its pixels. */
    private static void cut(FieldTarget target) {
        if (window == null) {
            GlStateManager._disableScissorTest();
            return;
        }
        int x0 = Math.clamp((long) Math.floor(window[0] * target.width) - 4, 0, target.width), y0 = Math.clamp((long) Math.floor(window[1] * target.height) - 4, 0, target.height),
            x1 = Math.clamp((long) Math.ceil(window[2] * target.width) + 4, 0, target.width), y1 = Math.clamp((long) Math.ceil(window[3] * target.height) + 4, 0, target.height);
        GlStateManager._enableScissorTest();
        GlStateManager._scissorBox(x0, y0, Math.max(0, x1 - x0), Math.max(0, y1 - y0));
    }

    /** All materials of one target. */
    private static void pass(FieldTarget target, FieldMaterial.Target kind, boolean any, RenderTarget main, Matrix4f viewProj, Matrix4f inverse, float pixel) {
        target.bind();
        cut(target);
        GlStateManager._colorMask(true, true, true, true);
        GlStateManager._clearColor(0, 0, 0, 0);
        GlStateManager._clear(GL11.GL_COLOR_BUFFER_BIT, false);
        if (!any) return;
        // light lies over light, front to back does not matter much; bending adds up
        GlStateManager._blendFuncSeparate(GL11.GL_ONE, kind == FieldMaterial.Target.LIGHT ? GL11.GL_ONE_MINUS_SRC_ALPHA : GL11.GL_ONE,
            GL11.GL_ONE, kind == FieldMaterial.Target.LIGHT ? GL11.GL_ONE_MINUS_SRC_ALPHA : GL11.GL_ONE);
        for (FieldMaterial m : FieldMaterial.values()) {
            FieldMesh mesh = FRAME.mesh(m);
            if (m.target != kind || mesh.isEmpty()) continue;
            FieldProgram p = program(m.vertex, m.fragment);
            if (p == null) continue;
            p.use();
            common(p, target, main, viewProj, inverse, pixel);
            if (FRAME.impacts() > 0) {
                p.set("Impact", FRAME.impact);
                p.set("ImpactGain", FRAME.impactGain);
            }
            if (m.volume) GlStateManager._enableCull(); else GlStateManager._disableCull();
            fill(mesh);
            GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, mesh.vertices());
        }
    }

    private static void common(FieldProgram p, FieldTarget target, RenderTarget main, Matrix4f viewProj, Matrix4f inverse, float pixel) {
        p.set("ViewProj", viewProj);
        p.set("InvViewProj", inverse);
        p.set("TargetSize", target.width, target.height);
        p.set("PixelAngle", pixel / target.height);
        p.set("Time", FRAME.time);
        sampler(p, "SceneDepth", 0, main.getDepthTextureId());
    }

    private static void sampler(FieldProgram p, String name, int unit, int texture) {
        GlStateManager._activeTexture(GL13.GL_TEXTURE0 + unit);
        GlStateManager._bindTexture(texture);
        p.sampler(name, unit);
    }

    private static boolean glow(int steps) {
        FieldProgram down = program("screen", "bloom_down"), up = program("screen", "bloom_up");
        if (down == null || up == null) return false;
        GlStateManager._disableBlend();
        down.use();
        for (int i = 0; i < steps; i++) {
            FieldTarget from = i == 0 ? light : GLOW[i - 1];
            GLOW[i].bind();
            sampler(down, "Source", 0, from.texture);
            down.set("Texel", 1F / from.width, 1F / from.height);
            down.set("First", i == 0 ? 1F : 0F);
            screen();
        }
        GlStateManager._enableBlend();
        GlStateManager._blendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE, GL11.GL_ONE, GL11.GL_ONE);
        up.use();
        up.set("Gain", 0.75F);
        for (int i = steps - 1; i > 0; i--) {
            FieldTarget from = GLOW[i];
            GLOW[i - 1].bind();
            sampler(up, "Source", 0, from.texture);
            up.set("Texel", 1F / from.width, 1F / from.height);
            screen();
        }
        return true;
    }

    private static void screen() {
        GlStateManager._glBindVertexArray(screenVao);
        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);
    }

    /** Hands a mesh to the graphics card; its vertex array stays bound. */
    static void fill(FieldMesh mesh) {
        int floats = mesh.vertices() * FieldMesh.STRIDE;
        if (upload == null || upload.capacity() < floats) {
            if (upload != null) MemoryUtil.memFree(upload);
            upload = MemoryUtil.memAllocFloat(Math.max(floats, 1 << 16));
        }
        upload.clear();
        upload.put(mesh.data(), 0, floats).flip();
        GlStateManager._glBindVertexArray(vao);
        GlStateManager._glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, upload, GL15.GL_STREAM_DRAW);
    }

    // ------------------------------------------------------------------ what it needs

    static @Nullable FieldProgram program(String vertex, String fragment) {
        if (!PROGRAMS.containsKey(fragment)) PROGRAMS.put(fragment, FieldProgram.load(vertex, fragment, new HashMap<>()));
        return PROGRAMS.get(fragment);
    }

    private static void targets(RenderTarget main, FieldQuality.Level level) {
        int wide = level == FieldQuality.Level.LOW ? Math.max(1, main.width / 2) : main.width;
        if (out == null || out.texture != main.getColorTextureId() || out.width != main.width || out.height != main.height) {
            if (out != null) out.delete();
            out = null;
            out = new FieldTarget(main.width, main.height, main.getColorTextureId());
        } else out.attachAgain();
        if (scene != null && width == main.width && height == main.height && lightWidth == wide) return;
        free();
        width = main.width;
        height = main.height;
        lightWidth = wide;
        int high = level == FieldQuality.Level.LOW ? Math.max(1, height / 2) : height;
        scene = new FieldTarget(width, height, false);
        light = new FieldTarget(wide, high, true);
        if (level == FieldQuality.Level.LOW) return;   // it bends nothing and has no glow
        warp = new FieldTarget(width / 2, height / 2, true);
        for (int i = 0, w = width / 2, h = height / 2; i < GLOW.length; i++, w /= 2, h /= 2) GLOW[i] = new FieldTarget(w, h, true);
    }

    /** The state of vanilla goes, and the clock starts. @param timed a frame that says something about the cost */
    private static void begin(boolean timed) {
        prepare();
        GL11.glCullFace(GL11.GL_BACK);
        timing = timed && clock != Clock.NONE;
        boolean elapsed = clock == Clock.ELAPSED;
        // only one of these can run at a time, and the game has one of its own while the debug screen is open
        if (!timing || elapsed && GL15.glGetQueryi(GL33.GL_TIME_ELAPSED, GL15.GL_CURRENT_QUERY) != 0) {
            timing = false;
            return;
        }
        int i = stamp % 4 * 2, last = elapsed ? i : i + 1;
        if (stamp >= 4 && GL15.glGetQueryObjecti(STAMPS[last], GL15.GL_QUERY_RESULT_AVAILABLE) == GL11.GL_TRUE)
            QUALITY.measured((GL33.glGetQueryObjecti64(STAMPS[last], GL15.GL_QUERY_RESULT) - (elapsed ? 0 : GL33.glGetQueryObjecti64(STAMPS[i], GL15.GL_QUERY_RESULT))) * 1.0E-6);
        if (elapsed) GL15.glBeginQuery(GL33.GL_TIME_ELAPSED, STAMPS[i]);
        else GL33.glQueryCounter(STAMPS[i], GL33.GL_TIMESTAMP);
    }

    /** Our vertex arrays are there, and nothing of vanilla is in the way; also for the visor. */
    static void prepare() {
        BufferUploader.reset();   // vanilla binds its vertex array again by itself
        if (vao == 0) {
            vao = GlStateManager._glGenVertexArrays();
            vbo = GlStateManager._glGenBuffers();
            GlStateManager._glBindVertexArray(vao);
            GlStateManager._glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
            int[] sizes = {3, 4, 4, 4, 4};
            for (int i = 0, at = 0; i < sizes.length; at += sizes[i++]) {
                GL20.glEnableVertexAttribArray(i);
                GL20.glVertexAttribPointer(i, sizes[i], GL11.GL_FLOAT, false, FieldMesh.STRIDE * Float.BYTES, (long) at * Float.BYTES);
            }
            screenVao = GlStateManager._glGenVertexArrays();
            screenVbo = GlStateManager._glGenBuffers();
            GlStateManager._glBindVertexArray(screenVao);
            GlStateManager._glBindBuffer(GL15.GL_ARRAY_BUFFER, screenVbo);
            GL15.glBufferData(GL15.GL_ARRAY_BUFFER, new float[]{-1, -1, 0, 3, -1, 0, -1, 3, 0}, GL15.GL_STATIC_DRAW);
            GL20.glEnableVertexAttribArray(0);
            GL20.glVertexAttribPointer(0, 3, GL11.GL_FLOAT, false, 0, 0L);
            if (GL.getCapabilities().OpenGL33 || GL.getCapabilities().GL_ARB_timer_query)
                clock = GL15.glGetQueryi(GL33.GL_TIMESTAMP, GL15.GL_QUERY_COUNTER_BITS) > 0 ? Clock.STAMPS
                    : GL15.glGetQueryi(GL33.GL_TIME_ELAPSED, GL15.GL_QUERY_COUNTER_BITS) > 0 ? Clock.ELAPSED : Clock.NONE;
            if (clock != Clock.NONE) GL15.glGenQueries(STAMPS);
        }
        GlStateManager._disableDepthTest();
        GlStateManager._depthMask(false);
        GlStateManager._disableScissorTest();
    }

    private static void stop() {
        if (!timing) return;
        timing = false;
        if (clock == Clock.ELAPSED) GL15.glEndQuery(GL33.GL_TIME_ELAPSED);
        else GL33.glQueryCounter(STAMPS[stamp % 4 * 2 + 1], GL33.GL_TIMESTAMP);
        stamp++;
    }

    private static void restore(RenderTarget main) {
        for (int unit = 4; unit >= 0; unit--) {
            GlStateManager._activeTexture(GL13.GL_TEXTURE0 + unit);
            GlStateManager._bindTexture(0);
        }
        giveBack();
        main.bindWrite(true);
    }

    /** What {@link #prepare} took away. The textures and the target were not touched. */
    static void giveBack() {
        GlStateManager._disableScissorTest();
        GlStateManager._glUseProgram(0);
        GlStateManager._glBindVertexArray(0);
        GlStateManager._glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        BufferUploader.invalidate();
        RenderSystem.colorMask(true, true, true, true);
        RenderSystem.disableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.enableDepthTest();
        RenderSystem.clearColor(0, 0, 0, 0);
    }

    private static void free() {
        for (FieldTarget t : new FieldTarget[]{scene, light, warp}) if (t != null) t.delete();
        for (int i = 0; i < GLOW.length; i++) {
            if (GLOW[i] != null) GLOW[i].delete();
            GLOW[i] = null;
        }
        scene = light = warp = null;
    }

    /** The packs loaded: files anew, and a second try for what failed. */
    private static void reset() {
        free();
        if (out != null) out.delete();
        out = null;
        broken = false;
    }

    /** Milliseconds the graphics card takes for the field, for the debug screen; 0 when unknown. */
    public static double milliseconds() { return QUALITY.mean(); }
    public static FieldQuality.Level level() { return QUALITY.level(FcsClientConfig.fieldQuality()); }
}
