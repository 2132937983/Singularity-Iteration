package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.render.FxDraw;
import com.miophas.singularity_iteration.common.client.render.SiFxBuffers;
import com.miophas.singularity_iteration.common.client.suit.nano.NanoClient;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.nano.NanoPackets;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import com.miophas.singularity_iteration.common.client.render.MeshHumanoidLayer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.350 (nano audit N4): the shock gel can be seen.
 * <ul>
 *   <li>Landing from 2 blocks or more: the soles flash blue, a pale blue gel ripple runs out over the ground (larger the
 *   higher the fall), a few blue drops splash and a soft squelch plays.</li>
 *   <li>The rebound window (own view only): a blue ring at the feet shrinks inward over the 8 ticks and the soles pulse;
 *   jump before it closes to rebound.</li>
 *   <li>The rebound: on top of the old ring, particles and sound, a short pale blue trail follows the feet upward.</li>
 *   <li>The HUD: under the reserve wing a short bar the length of the fall protection cost; the part the gel saved
 *   lights blue and the part paid fades out.</li>
 *   <li>Mk.II: a deeper blue, two ripples, a higher rebound sound and a longer trail.</li>
 * </ul>
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class ShockGelFx {
    private ShockGelFx() {}

    public static final float[] GEL = {0.31F, 0.76F, 0.97F}, DEEP = {0.12F, 0.61F, 1.0F};
    private static final int GEL_RGB = 0x4FC3F7, DEEP_RGB = 0x1E9BFF;
    private static final RandomSource RANDOM = RandomSource.create();
    /** Ticks a ripple runs, a trail lasts (Mk.II longer), a sole flash lasts. */
    static final int RIPPLE = 14, TRAIL = 10, TRAIL_MK2 = 14, FLASH = 4;

    private record Ripple(Vec3 at, long born, int tier, float size) { }

    private record Trail(int entity, Vec3 from, long born, int tier) { }

    private static final List<Ripple> RIPPLES = new ArrayList<>();
    private static final List<Trail> TRAILS = new ArrayList<>();
    private static final Int2LongOpenHashMap FLASHES = new Int2LongOpenHashMap();
    private static ClientLevel of;
    /** The last saving the server reported: game time, EU paid, EU without the gel, tier. */
    private static long savedAt = Long.MIN_VALUE;
    private static float paid, full;
    private static int savedTier;

    private static long now(ClientLevel level) {
        if (level != of) {
            RIPPLES.clear();
            TRAILS.clear();
            FLASHES.clear();
            savedAt = Long.MIN_VALUE;
            of = level;
        }
        return level.getGameTime();
    }

    /** Ripple size for a fall: 0.7 blocks for 2 blocks, up to 1.4 for 12 or more. */
    static float rippleSize(float fall) {
        return 0.56F + Mth.clamp(fall, 2F, 12F) * 0.07F;
    }

    /** A landing (to everyone near). */
    public static void land(NanoPackets.Fx fx) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        long now = now(level);
        int tier = Math.max(1, (int) fx.a());
        Vec3 at = new Vec3(fx.x(), fx.y() + 0.03, fx.z());
        FLASHES.put(fx.entityId(), now);
        level.playLocalSound(at.x, at.y, at.z, SoundEvents.SLIME_BLOCK_FALL, SoundSource.PLAYERS, 0.35F, tier >= 2 ? 0.95F : 0.8F, false);
        float k = PassiveModuleFx.strength();
        if (k <= 0) return;
        RIPPLES.add(new Ripple(at, now, tier, rippleSize(fx.b())));
        float[] c = tier >= 2 ? DEEP : GEL;
        var drop = new DustParticleOptions(com.miophas.singularity_iteration.common.client.render.FxDraw.packedColor(new Vector3f(c[0], c[1], c[2])), 0.7F);
        for (int i = 0, n = tier >= 2 ? 8 : 6; i < n * k; i++) {
            double a = RANDOM.nextDouble() * Math.PI * 2;
            level.addParticle(drop, at.x + Math.cos(a) * 0.2, at.y + 0.05, at.z + Math.sin(a) * 0.2, Math.cos(a) * 0.12, 0.12 + RANDOM.nextDouble() * 0.1,
                Math.sin(a) * 0.12);
        }
    }

    /** A rebound (to everyone near): the trail. */
    public static void rebound(NanoPackets.Fx fx) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || PassiveModuleFx.strength() <= 0) return;
        TRAILS.add(new Trail(fx.entityId(), new Vec3(fx.x(), fx.y(), fx.z()), now(level), Math.max(1, (int) fx.a())));
    }

    /** The fall protection the gel saved (to the wearer). */
    public static void saved(NanoPackets.Fx fx) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || fx.b() <= 0) return;
        savedAt = now(mc.level);
        paid = fx.a();
        full = fx.b();
        savedTier = SuitModules.tier(mc.player, SuitModuleType.SHOCK_GEL);
    }

    // ---- the world pass

    @SubscribeEvent
    static void onRenderLevelAfterTranslucentParticles(RenderLevelStageEvent.AfterTranslucentParticles event) {
        onRenderLevel(event);
    }

    static void onRenderLevel(RenderLevelStageEvent event) {
        if (!(event instanceof RenderLevelStageEvent.AfterTranslucentParticles)) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;
        float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        long now = now(level);
        RIPPLES.removeIf(r -> now - r.born() > RIPPLE + 3);
        TRAILS.removeIf(t -> now - t.born() > (t.tier() >= 2 ? TRAIL_MK2 : TRAIL));
        float window = NanoClient.gelWindowLeft(partial);
        float k = PassiveModuleFx.strength();
        if (k <= 0 || RIPPLES.isEmpty() && TRAILS.isEmpty() && window < 0) return;
        double time = now + partial;
        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        Matrix4f m = event.getPoseStack().last().pose();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer glow = SiFxBuffers.glow(buffers);
        Vec3 up = new Vec3(0, 1, 0);
        for (Ripple r : RIPPLES) {
            float[] c = r.tier() >= 2 ? DEEP : GEL;
            for (int i = 0; i < (r.tier() >= 2 ? 2 : 1); i++) {
                float u = (float) (time - r.born() - i * 2.4) / RIPPLE;
                if (u < 0 || u > 1) continue;
                float ease = 1 - (1 - u) * (1 - u);
                FxDraw.ring(glow, m, r.at().subtract(cam), up, 0.15F + r.size() * ease, 0.06F, c[0], c[1], c[2], (1 - u) * 0.75F * k, 36);
            }
        }
        for (Trail t : TRAILS) {
            Entity e = level.getEntity(t.entity());
            if (e == null) continue;
            int life = t.tier() >= 2 ? TRAIL_MK2 : TRAIL;
            float a = (1 - (float) (time - t.born()) / life) * 0.6F * k;
            if (a <= 0) continue;
            float[] c = t.tier() >= 2 ? DEEP : GEL;
            Vec3 top = e.getPosition(partial).add(0, 0.1, 0).subtract(cam), bottom = new Vec3(top.x, t.from().y - cam.y, top.z);
            if (top.y - bottom.y < 0.05) continue;
            double len = Math.sqrt(top.x * top.x + top.z * top.z);
            float w = t.tier() >= 2 ? 0.2F : 0.14F;
            Vec3 side = len < 1.0E-4 ? new Vec3(w, 0, 0) : new Vec3(top.z / len * w, 0, -top.x / len * w);
            FxDraw.vertex(glow, m, bottom.subtract(side), c[0], c[1], c[2], 0);
            FxDraw.vertex(glow, m, bottom.add(side), c[0], c[1], c[2], 0);
            FxDraw.vertex(glow, m, top.add(side), c[0], c[1], c[2], a);
            FxDraw.vertex(glow, m, top.subtract(side), c[0], c[1], c[2], a);
        }
        // the own rebound window: a ring at the feet that shrinks to nothing as the window closes
        if (window > 0 && mc.player != null) {
            boolean mk2 = SuitModules.tier(mc.player, SuitModuleType.SHOCK_GEL) >= 2;
            float[] c = mk2 ? DEEP : GEL;
            float u = Mth.clamp(window / (com.miophas.singularity_iteration.common.suit.nano.NanoEvents.REBOUND_WINDOW + 1F), 0F, 1F);
            Vec3 at = mc.player.getPosition(partial).add(0, 0.03, 0).subtract(cam);
            FxDraw.ring(glow, m, at, up, 0.08F + 0.8F * u, 0.05F, c[0], c[1], c[2], 0.85F * k, 32);
        }
        SiFxBuffers.endGlow(buffers);
    }

    // ---- the soles: a flash on landing, a pulse while the window is open

    /** Sole glow of this entity now (0 = none). */
    static float sole(LivingEntity e, float partial) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || level != of) return 0;
        float glow = 0;
        long at = FLASHES.getOrDefault(e.getId(), Long.MIN_VALUE);
        if (at != Long.MIN_VALUE) {
            float age = (float) (level.getGameTime() - at) + partial;
            if (age > FLASH) FLASHES.remove(e.getId());
            else glow = 1 - age / FLASH;
        }
        if (e == Minecraft.getInstance().player && NanoClient.gelWindowLeft(partial) > 0) {
            glow = Math.max(glow, 0.45F + 0.4F * Math.abs(Mth.sin((e.tickCount + partial) * 1.2F)));
        }
        return glow;
    }

    public static final class Layer<S extends HumanoidRenderState, M extends HumanoidModel<S>> extends MeshHumanoidLayer<LivingEntity, S, M> {
        public Layer(RenderLayerParent<S, M> parent) {
            super(parent, LivingEntity.class);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, LivingEntity entity, float limbSwing, float limbSwingAmount,
                           float partial, float ageInTicks, float headYaw, float headPitch) {
            float k = PassiveModuleFx.strength();
            if (k <= 0 || entity.isInvisible() || !(entity instanceof Player p)) return;
            float glow = sole(entity, partial) * k;
            if (glow <= 0.01F) return;
            float[] c = SuitModules.tier(p, SuitModuleType.SHOCK_GEL) >= 2 ? DEEP : GEL;
            VertexConsumer vc = SiFxBuffers.glow(buffers);
            for (ModelPart leg : new ModelPart[]{getParentModel().rightLeg, getParentModel().leftLeg}) {
                if (!leg.visible) continue;
                pose.pushPose();
                leg.translateAndRotate(pose);
                Matrix4f m = pose.last().pose();
                // the sole underside, just below the boot bottom (12 px down the leg, armour inflated by 1 px)
                float y = 0.77F, h = 0.0625F + 0.125F + 0.006F;
                vc.addVertex(m, -h, y, -h).setColor(c[0], c[1], c[2], glow);
                vc.addVertex(m, h, y, -h).setColor(c[0], c[1], c[2], glow);
                vc.addVertex(m, h, y, h).setColor(c[0], c[1], c[2], glow);
                vc.addVertex(m, -h, y, h).setColor(c[0], c[1], c[2], glow);
                pose.popPose();
            }
        }
    }

    @SubscribeEvent
    static void addLayers(EntityRenderersEvent.AddLayers event) {
        for (var skin : event.getSkins()) {
            var renderer = event.getPlayerRenderer(skin);
            if (renderer != null) renderer.addLayer(new Layer<>(renderer));
        }
    }

    // ---- the HUD

    /** Seconds of the HUD bar: the ghost of the whole cost, the saved part filling blue, the fade. */
    static final float GHOST = 0.4F, FILL = 1.1F, GONE = 1.7F;

    /**
     * Under the reserve wing: a short bar standing for the whole fall protection cost. First all of it shows as a faint
     * blue ghost, then the part the gel saved lights blue from the left while the part paid fades, then all fades out.
     */
    public static void hud(GuiGraphicsExtractor g, float cx, float y, float alpha, float partial) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || level != of || savedAt == Long.MIN_VALUE) return;
        float s = (level.getGameTime() - savedAt + partial) / 20F;
        if (s < 0 || s > GONE || full <= 0) return;
        float share = Mth.clamp(1 - paid / full, 0F, 1F);
        int col = savedTier >= 2 ? DEEP_RGB : GEL_RGB;
        float w = 56F, x0 = cx - w / 2, x1 = cx + w / 2, xs = x0 + w * share;
        float fade = s < FILL ? 1F : 1 - (s - FILL) / (GONE - FILL);
        float a = alpha * fade;
        // the outline of the whole cost
        FcsDraw.line(g, x0, y - 2.5F, x1, y - 2.5F, 0.8F, FcsDraw.argb(col, 0.5F * a));
        FcsDraw.line(g, x0, y + 2.5F, x1, y + 2.5F, 0.8F, FcsDraw.argb(col, 0.5F * a));
        if (s < GHOST) {
            FcsDraw.fill(g, x0, y - 2F, x1, y + 2F, FcsDraw.argb(col, 0.3F * a));
            return;
        }
        float k = Math.min(1F, (s - GHOST) / (FILL - GHOST) * 1.4F);
        // the saved part lights blue from the left
        FcsDraw.fill(g, x0, y - 2F, Mth.lerp(k, x0, xs), y + 2F, FcsDraw.argb(col, 0.95F * a));
        FcsDraw.fill(g, Mth.lerp(k, x0, xs), y - 2F, xs, y + 2F, FcsDraw.argb(col, 0.3F * a));
        // the part paid turns white and fades
        FcsDraw.fill(g, xs, y - 2F, x1, y + 2F, FcsDraw.argb(0xFFFFFF, 0.6F * (1 - k) * a));
    }
}
