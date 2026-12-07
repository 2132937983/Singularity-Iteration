package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.render.FxDraw;
import com.miophas.singularity_iteration.common.client.render.SiFxBuffers;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.nano.NanoPackets;
import com.miophas.singularity_iteration.common.suit.nano.NanoSuit;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import com.miophas.singularity_iteration.common.client.render.MeshHumanoidLayer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * 0.1.11.348 (nano audit N4): the jammer can be seen.
 * <ul>
 *   <li>A few tiny magenta static specks flicker on both top corners of the helmet (Mk.II brighter and more often).</li>
 *   <li>Own view only, with hostile creatures near: a faint broken magenta ring on the ground at the jam range, its gaps
 *   and jitter changing like a bad signal (Mk.II at its shorter range, fewer gaps).</li>
 *   <li>A creature losing track: everyone near sees a cloud of static and a "?" over it with a short electronic crackle;
 *   the wearer also sees the red tracking line to it snap in the middle into static.</li>
 *   <li>The smart-guidance frame of another player shows static over a jammer wearer instead of a lock.</li>
 * </ul>
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class JammerFx {
    private JammerFx() {}

    static final float[] MAGENTA = {0.96F, 0.61F, 1F}, HOT = {0.88F, 0.25F, 0.98F}, LINE = {1F, 0.3F, 0.24F};
    /** Ticks a lost track shows. */
    static final int LOST_TICKS = 28;
    private static final RandomSource RANDOM = RandomSource.create();

    private record Lost(int mob, int wearer, int tier, long born) { }

    private static final List<Lost> LOST = new ArrayList<>();
    private static float range, ringAlpha;
    private static int tier;
    private static boolean hostilesNear;
    private static ClientLevel of;

    public static void range(NanoPackets.Fx fx) {
        range = fx.a();
        tier = (int) fx.b();
    }

    public static void lost(NanoPackets.Fx fx) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        LOST.add(new Lost(fx.entityId(), (int) fx.b(), (int) fx.a(), mc.level.getGameTime()));
        float pitch = fx.a() >= 2 ? 0.8F : 0.6F;
        mc.level.playLocalSound(fx.x(), fx.y() + 1, fx.z(), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.HOSTILE, 0.3F, pitch, false);
        mc.level.playLocalSound(fx.x(), fx.y() + 1, fx.z(), SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, 0.08F, 2.0F, false);
    }

    /** The jam ring has a gap at this share of its dashes (a bad signal); Mk.II holds steadier. */
    public static float gapShare(int tier) {
        return tier >= 2 ? 0.08F : 0.28F;
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level != of) { LOST.clear(); range = 0; ringAlpha = 0; of = level; }
        if (level == null || mc.isPaused()) return;
        long now = level.getGameTime();
        LOST.removeIf(l -> now - l.born() > LOST_TICKS);
        LocalPlayer self = mc.player;
        boolean on = self != null && range > 0 && NanoSuit.level(self, SuitModuleType.JAMMER) > 0;
        if (on && now % 10 == 0) {
            AABB box = self.getBoundingBox().inflate(range + 16);
            hostilesNear = !level.getEntitiesOfClass(LivingEntity.class, box, e -> e instanceof Enemy && e.isAlive()).isEmpty();
        }
        boolean show = on && hostilesNear;
        ringAlpha = show ? Math.min(1F, ringAlpha + 0.1F) : Math.max(0F, ringAlpha - 0.1F);
    }

    // ---- the world pass: the ring, the static over lost creatures, the snapping line

    @SubscribeEvent
    static void onRenderLevelAfterTranslucentParticles(RenderLevelStageEvent.AfterTranslucentParticles event) {
        onRenderLevel(event);
    }

    static void onRenderLevel(RenderLevelStageEvent event) {
        if (!(event instanceof RenderLevelStageEvent.AfterTranslucentParticles)) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        LocalPlayer self = mc.player;
        float k = PassiveModuleFx.strength();
        if (level == null || level != of || self == null || k <= 0) return;
        if (ringAlpha <= 0 && LOST.isEmpty()) return;
        float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        long now = level.getGameTime();
        double time = now + partial;
        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        Matrix4f m = event.getPoseStack().last().pose();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer vc = SiFxBuffers.glow(buffers);
        Vec3 left = new Vec3(new org.joml.Vector3f(Minecraft.getInstance().gameRenderer.getMainCamera().leftVector())), up = new Vec3(new org.joml.Vector3f(Minecraft.getInstance().gameRenderer.getMainCamera().upVector()));
        if (ringAlpha > 0 && range > 0.5F) {
            // the static changes every other tick
            RandomSource r = RandomSource.create(now / 2 * 7919L);
            Vec3 c = self.getPosition(partial).add(0, 0.06, 0).subtract(cam);
            int seg = Mth.clamp((int) (range * 6), 36, 120);
            float gaps = gapShare(tier), a = 0.32F * ringAlpha * k;
            for (int i = 0; i < seg; i++) {
                if (r.nextFloat() < gaps) continue;
                double a0 = i * Math.PI * 2 / seg, a1 = (i + 0.7) * Math.PI * 2 / seg, rr = range + (r.nextFloat() - 0.5F) * 0.16F;
                float al = a * (0.5F + 0.5F * r.nextFloat());
                Vec3 d0 = new Vec3(Math.cos(a0), 0, Math.sin(a0)), d1 = new Vec3(Math.cos(a1), 0, Math.sin(a1));
                FxDraw.vertex(vc, m, c.add(d0.scale(rr - 0.035)), MAGENTA[0], MAGENTA[1], MAGENTA[2], al);
                FxDraw.vertex(vc, m, c.add(d1.scale(rr - 0.035)), MAGENTA[0], MAGENTA[1], MAGENTA[2], al);
                FxDraw.vertex(vc, m, c.add(d1.scale(rr + 0.035)), MAGENTA[0], MAGENTA[1], MAGENTA[2], al);
                FxDraw.vertex(vc, m, c.add(d0.scale(rr + 0.035)), MAGENTA[0], MAGENTA[1], MAGENTA[2], al);
            }
        }
        for (Lost l : LOST) {
            Entity mob = level.getEntity(l.mob());
            if (mob == null) continue;
            float age = (float) (time - l.born());
            if (age < 0) continue;
            float fade = 1F - age / LOST_TICKS;
            Vec3 head = mob.getPosition(partial).add(0, mob.getBbHeight() + 0.35, 0).subtract(cam);
            RandomSource r = RandomSource.create(l.born() * 31 + l.mob() + now / 2 * 131L);
            // a cloud of static specks over the head
            float[] col = l.tier() >= 2 ? HOT : MAGENTA;
            for (int i = 0; i < 14; i++) {
                Vec3 at = head.add(left.scale((r.nextFloat() - 0.5) * 0.6)).add(up.scale((r.nextFloat() - 0.5) * 0.35));
                speck(vc, m, at, left, up, 0.025F + r.nextFloat() * 0.02F, col, fade * k * (0.5F + 0.5F * r.nextFloat()));
            }
            // a "?" beside it: a hook and a dot
            Vec3 q = head.add(left.scale(-0.38));
            float qa = fade * k * 0.9F;
            FxDraw.line(vc, m, q.add(left.scale(0.06)).add(up.scale(0.12)), q.add(left.scale(-0.06)).add(up.scale(0.14)), Vec3.ZERO, 0.03F, col[0], col[1], col[2], qa);
            FxDraw.line(vc, m, q.add(left.scale(-0.06)).add(up.scale(0.14)), q.add(left.scale(-0.07)).add(up.scale(0.04)), Vec3.ZERO, 0.03F, col[0], col[1], col[2], qa);
            FxDraw.line(vc, m, q.add(left.scale(-0.07)).add(up.scale(0.04)), q.add(up.scale(-0.02)), Vec3.ZERO, 0.03F, col[0], col[1], col[2], qa);
            FxDraw.line(vc, m, q.add(up.scale(-0.02)), q.add(up.scale(-0.07)), Vec3.ZERO, 0.03F, col[0], col[1], col[2], qa);
            speck(vc, m, q.add(up.scale(-0.13)), left, up, 0.025F, col, qa);
            // the wearer: the red tracking line flashes and snaps in the middle into static
            if (l.wearer() == self.getId() && age < 10) {
                Vec3 from = mob.getPosition(partial).add(0, mob.getBbHeight() * 0.5, 0).subtract(cam);
                Vec3 to = self.getPosition(partial).add(0, self.getBbHeight() * 0.5, 0).subtract(cam);
                Vec3 mid = from.add(to).scale(0.5);
                float open = Math.min(1F, age / 4F) * 0.12F, la = (1F - age / 10F) * 0.6F * k;
                FxDraw.line(vc, m, from, mid.add(from.subtract(mid).scale(open)), Vec3.ZERO, 0.03F, LINE[0], LINE[1], LINE[2], la);
                FxDraw.line(vc, m, to, mid.add(to.subtract(mid).scale(open)), Vec3.ZERO, 0.03F, LINE[0], LINE[1], LINE[2], la);
                for (int i = 0; i < 10; i++) {
                    Vec3 at = mid.add(left.scale((r.nextFloat() - 0.5) * 0.7)).add(up.scale((r.nextFloat() - 0.5) * 0.5));
                    speck(vc, m, at, left, up, 0.03F, MAGENTA, la * 1.4F);
                }
            }
        }
        SiFxBuffers.endGlow(buffers);
    }

    /** A small square speck facing the camera. */
    private static void speck(VertexConsumer vc, Matrix4f m, Vec3 c, Vec3 left, Vec3 up, float s, float[] col, float a) {
        Vec3 l = left.scale(s), u = up.scale(s);
        FxDraw.vertex(vc, m, c.subtract(l).subtract(u), col[0], col[1], col[2], a);
        FxDraw.vertex(vc, m, c.add(l).subtract(u), col[0], col[1], col[2], a);
        FxDraw.vertex(vc, m, c.add(l).add(u), col[0], col[1], col[2], a);
        FxDraw.vertex(vc, m, c.subtract(l).add(u), col[0], col[1], col[2], a);
    }

    // ---- the helmet static

    public static final class Layer<S extends HumanoidRenderState, M extends HumanoidModel<S>> extends MeshHumanoidLayer<LivingEntity, S, M> {
        public Layer(RenderLayerParent<S, M> parent) {
            super(parent, LivingEntity.class);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, LivingEntity entity, float limbSwing, float limbSwingAmount,
                           float partial, float ageInTicks, float headYaw, float headPitch) {
            float k = PassiveModuleFx.strength();
            if (!(entity instanceof Player p) || k <= 0 || p.isInvisible() || !getParentModel().head.visible) return;
            if (NanoSuit.level(p, SuitModuleType.JAMMER) <= 0) return;
            boolean mk2 = SuitModules.tier(p, SuitModuleType.JAMMER) >= 2;
            // a burst of static now and then: about 40 % of the ticks (Mk.II 60 %), new specks every tick
            RandomSource r = RandomSource.create(p.tickCount * 4099L + p.getId());
            if (r.nextFloat() > (mk2 ? 0.6F : 0.4F)) return;
            pose.pushPose();
            getParentModel().head.translateAndRotate(pose);
            Matrix4f m = pose.last().pose();
            VertexConsumer vc = SiFxBuffers.glow(buffers);
            float[] col = mk2 ? HOT : MAGENTA;
            float a = (mk2 ? 0.75F : 0.5F) * k;
            for (int side = -1; side <= 1; side += 2) {
                int n = 2 + r.nextInt(mk2 ? 4 : 3);
                for (int i = 0; i < n; i++) {
                    float x = side * (0.2F + r.nextFloat() * 0.14F), y = -0.56F - r.nextFloat() * 0.1F, z = (r.nextFloat() - 0.5F) * 0.5F;
                    float s = 0.012F + r.nextFloat() * 0.012F, al = a * (0.5F + 0.5F * r.nextFloat());
                    // a tiny cross of two quads so it shows from any side
                    vc.addVertex(m, x - s, y - s, z).setColor(col[0], col[1], col[2], al);
                    vc.addVertex(m, x + s, y - s, z).setColor(col[0], col[1], col[2], al);
                    vc.addVertex(m, x + s, y + s, z).setColor(col[0], col[1], col[2], al);
                    vc.addVertex(m, x - s, y + s, z).setColor(col[0], col[1], col[2], al);
                    vc.addVertex(m, x, y - s, z - s).setColor(col[0], col[1], col[2], al);
                    vc.addVertex(m, x, y - s, z + s).setColor(col[0], col[1], col[2], al);
                    vc.addVertex(m, x, y + s, z + s).setColor(col[0], col[1], col[2], al);
                    vc.addVertex(m, x, y + s, z - s).setColor(col[0], col[1], col[2], al);
                }
            }
            pose.popPose();
        }
    }

    @SubscribeEvent
    @SuppressWarnings({"unchecked", "rawtypes"})
    static void addLayers(EntityRenderersEvent.AddLayers event) {
        for (var skin : event.getSkins()) {
            var renderer = event.getPlayerRenderer(skin);
            if (renderer != null) renderer.addLayer(new Layer<>(renderer));
        }
    }

    // ---- another player's smart-guidance frame: static over a jammer wearer

    /** Draws static over each jammer wearer inside the frame (x0, y0)-(x1, y1); called by the smart-guidance HUD. */
    public static void frameStatic(GuiGraphicsExtractor g, float x0, float y0, float x1, float y1, float partial) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer self = mc.player;
        if (mc.level == null || self == null) return;
        long now = mc.level.getGameTime();
        for (Player p : mc.level.players()) {
            if (p == self || p.isSpectator() || p.isInvisible() || self.isAlliedTo(p) || p.distanceToSqr(self) > 64 * 64) continue;
            if (NanoSuit.level(p, SuitModuleType.JAMMER) <= 0) continue;
            float[] at = FcsProjection.project(p.getPosition(partial).add(0, p.getBbHeight() * 0.55, 0));
            if (at == null || at[0] < x0 || at[0] > x1 || at[1] < y0 || at[1] > y1) continue;
            RandomSource r = RandomSource.create(now / 2 * 613L + p.getId());
            for (int i = 0; i < 26; i++) {
                float x = at[0] + (r.nextFloat() - 0.5F) * 26, y = at[1] + (r.nextFloat() - 0.5F) * 26;
                int a = 90 + r.nextInt(130);
                g.fill((int) x, (int) y, (int) x + 1 + r.nextInt(2), (int) y + 1, (a << 24) | 0xF59BFF);
            }
        }
    }
}
