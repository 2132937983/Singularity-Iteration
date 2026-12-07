package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.render.FxDraw;
import com.miophas.singularity_iteration.common.client.render.SiFxBuffers;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.nano.NanoEvents;
import com.miophas.singularity_iteration.common.suit.nano.NanoPackets;
import com.miophas.singularity_iteration.common.suit.nano.NanoSuit;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.ints.Int2FloatOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import com.miophas.singularity_iteration.common.client.render.MeshHumanoidLayer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.Identifier;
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
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.347 (nano audit N4): thermal camouflage can be seen, faintly (it is for hiding, so nothing here makes the wearer
 * easier for other players to see).
 * <ul>
 *   <li>Its suit seams cool from cyan to a dim violet (Mk.II a deeper blue violet) and dim further while sneaking; now and
 *   then a faint cold ripple runs up the body; sneaking, a thin cold mist creeps along the ground at the feet (Mk.II
 *   thinner).</li>
 *   <li>Own view only, with hostile creatures near: a faint violet dashed ring on the ground at the distance they would now
 *   notice the wearer (the longest follow range near times the camouflage share), shrinking when sneaking.</li>
 *   <li>Own view only: a faint violet crossed-out eye over each hostile that is in its normal range but has not noticed the
 *   wearer; the moment one does, a red "!" flashes over it, the screen edge and seams flash dark red and a low bass note
 *   sounds.</li>
 * </ul>
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class ThermalCamoFx {
    private ThermalCamoFx() {}

    static final int VIOLET = 0x6E58B8, DEEP = 0x4F4FD8, ALARM = 0xE03A2E;
    private static final float[] RING = {0.73F, 0.64F, 1F}, RING_MK2 = {0.5F, 0.6F, 1F}, EYE = {0.73F, 0.64F, 1F}, BANG = {1F, 0.3F, 0.24F};
    private static final double RANGE = 48;
    private static final RandomSource RANDOM = RandomSource.create();
    /** Ticks of the spotted flash. */
    static final int SPOTTED_TICKS = 12;

    /** Per wearer: how far the seams have cooled (0..1) and the tier. */
    private static final Int2FloatOpenHashMap COOL = new Int2FloatOpenHashMap();
    private static final Int2IntOpenHashMap TIER = new Int2IntOpenHashMap();
    /** Own view: hostiles that have not noticed the wearer (id -> game time of the last scan naming them), spotted ones. */
    private static final Int2LongOpenHashMap UNAWARE = new Int2LongOpenHashMap(), SPOTTED = new Int2LongOpenHashMap();
    private static float longest, ringRadius, prevRadius, ringAlpha;
    private static int scanTier;
    private static long scanAt = Long.MIN_VALUE, spottedAt = Long.MIN_VALUE;
    private static ClientLevel of;

    public static void scan(NanoPackets.Fx fx) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        long now = mc.level.getGameTime();
        longest = fx.a();
        scanTier = (int) fx.b();
        scanAt = now;
        UNAWARE.clear();
        for (int id : fx.targets()) if (!SPOTTED.containsKey(id)) UNAWARE.put(id, now);
    }

    public static void spotted(NanoPackets.Fx fx) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        long now = mc.level.getGameTime();
        spottedAt = now;
        UNAWARE.remove(fx.entityId());
        SPOTTED.put(fx.entityId(), now);
        mc.level.playLocalSound(mc.player.getX(), mc.player.getY() + 1, mc.player.getZ(), SoundEvents.NOTE_BLOCK_BASS.value(),
            SoundSource.PLAYERS, 0.6F, 0.5F, false);
    }

    /** The share of the normal notice distance shown by the ring (the server rule). */
    public static float ringShare(int tier, boolean sneaking) {
        return (float) NanoEvents.thermalVisibility(Math.max(1, tier), sneaking);
    }

    // ---- the seam light (SuitGlowLayer)

    /** The seam colour of a wearer: cooled toward violet; own seams flash red for a moment when spotted. */
    static int tint(LivingEntity e, int colour) {
        float k = COOL.get(e.getId());
        if (k > 0) {
            boolean sneak = e.isShiftKeyDown();
            int cold = TIER.get(e.getId()) >= 2 ? DEEP : VIOLET;
            colour = SuitGlowRules.mix(colour, cold, k * (sneak ? 0.95F : 0.85F));
        }
        Minecraft mc = Minecraft.getInstance();
        if (e == mc.player && mc.level != null) {
            float f = flash(mc.level.getGameTime());
            if (f > 0) colour = SuitGlowRules.mix(colour, ALARM, f);
        }
        return colour;
    }

    /** The seam strength factor: a camouflaged wearer's seams dim while sneaking. */
    static float dim(LivingEntity e) {
        float k = COOL.get(e.getId());
        return k > 0 && e.isShiftKeyDown() ? 1F - 0.35F * k : 1F;
    }

    private static float flash(long now) {
        long age = now - spottedAt;
        return age >= 0 && age < SPOTTED_TICKS ? 1F - age / (float) SPOTTED_TICKS : 0F;
    }

    // ---- per tick: cooling, mist, the ring radius

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level != of) { COOL.clear(); TIER.clear(); UNAWARE.clear(); SPOTTED.clear(); of = level; scanAt = Long.MIN_VALUE; }
        if (level == null || mc.isPaused()) return;
        long now = level.getGameTime();
        boolean fx = PassiveModuleFx.strength() > 0;
        for (Player p : level.players()) {
            if (mc.player != null && p.distanceToSqr(mc.player) > RANGE * RANGE) continue;
            boolean on = NanoSuit.level(p, SuitModuleType.THERMAL_CAMO) > 0 && !p.isSpectator();
            float k = COOL.get(p.getId());
            k = on ? Math.min(1F, k + 1F / 30F) : Math.max(0F, k - 0.1F);
            if (k <= 0) { COOL.remove(p.getId()); TIER.remove(p.getId()); continue; }
            COOL.put(p.getId(), k);
            int tier = Math.max(1, SuitModules.tier(p, SuitModuleType.THERMAL_CAMO));
            TIER.put(p.getId(), tier);
            // sneaking: a thin cold mist along the ground at the feet
            if (fx && on && p.isShiftKeyDown() && p.onGround() && !p.isInvisible() && p.tickCount % (tier >= 2 ? 5 : 3) == 0) {
                var mist = new DustParticleOptions(com.miophas.singularity_iteration.common.client.render.FxDraw.packedColor(new Vector3f(0.72F, 0.75F, 1F)), tier >= 2 ? 0.45F : 0.6F);
                double a = RANDOM.nextDouble() * Math.PI * 2, r = 0.25 + RANDOM.nextDouble() * 0.3;
                level.addParticle(mist, p.getX() + Math.cos(a) * r, p.getY() + 0.05, p.getZ() + Math.sin(a) * r,
                    Math.cos(a) * 0.02, 0.002, Math.sin(a) * 0.02);
            }
        }
        COOL.keySet().removeIf(id -> !(level.getEntity(id) instanceof Player));
        UNAWARE.int2LongEntrySet().removeIf(e -> now - e.getLongValue() > 25 || level.getEntity(e.getIntKey()) == null);
        SPOTTED.int2LongEntrySet().removeIf(e -> now - e.getLongValue() > SPOTTED_TICKS);
        // the own ring: shown while a scan with hostiles in it is fresh and the camouflage is on
        LocalPlayer self = mc.player;
        boolean show = self != null && COOL.get(self.getId()) > 0.5F && longest > 0 && now - scanAt <= 25;
        prevRadius = ringRadius;
        if (show) {
            float target = longest * ringShare(scanTier, self.isShiftKeyDown());
            ringRadius = ringRadius <= 0 ? target : ringRadius + (target - ringRadius) * 0.25F;
        }
        ringAlpha = show ? Math.min(1F, ringAlpha + 0.1F) : Math.max(0F, ringAlpha - 0.1F);
        if (ringAlpha <= 0) ringRadius = prevRadius = 0;
    }

    // ---- the world pass: the ring, the eyes, the "!"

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
        if (ringAlpha <= 0 && UNAWARE.isEmpty() && SPOTTED.isEmpty()) return;
        float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        double time = level.getGameTime() + partial;
        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        Matrix4f m = event.getPoseStack().last().pose();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer vc = SiFxBuffers.glow(buffers);
        if (ringAlpha > 0 && ringRadius > 0.5F) {
            float r = Mth.lerp(partial, prevRadius, ringRadius);
            Vec3 c = self.getPosition(partial).add(0, 0.06, 0).subtract(cam);
            float[] col = scanTier >= 2 ? RING_MK2 : RING;
            int seg = Mth.clamp((int) (r * 6), 24, 96);
            float a = 0.35F * ringAlpha * k;
            for (int i = 0; i < seg; i += 2) {                       // dashes: every other segment
                double a0 = i * Math.PI * 2 / seg + time * 0.004, a1 = (i + 1) * Math.PI * 2 / seg + time * 0.004;
                Vec3 p0 = c.add(Math.cos(a0) * r, 0, Math.sin(a0) * r), p1 = c.add(Math.cos(a1) * r, 0, Math.sin(a1) * r);
                Vec3 out0 = new Vec3(Math.cos(a0), 0, Math.sin(a0)).scale(0.04), out1 = new Vec3(Math.cos(a1), 0, Math.sin(a1)).scale(0.04);
                FxDraw.vertex(vc, m, p0.subtract(out0), col[0], col[1], col[2], a);
                FxDraw.vertex(vc, m, p1.subtract(out1), col[0], col[1], col[2], a);
                FxDraw.vertex(vc, m, p1.add(out1), col[0], col[1], col[2], a);
                FxDraw.vertex(vc, m, p0.add(out0), col[0], col[1], col[2], a);
            }
        }
        Vec3 left = new Vec3(new org.joml.Vector3f(Minecraft.getInstance().gameRenderer.getMainCamera().leftVector())), up = new Vec3(new org.joml.Vector3f(Minecraft.getInstance().gameRenderer.getMainCamera().upVector()));
        for (var e : UNAWARE.int2LongEntrySet()) {
            Entity mob = level.getEntity(e.getIntKey());
            if (mob == null) continue;
            Vec3 at = mob.getPosition(partial).add(0, mob.getBbHeight() + 0.45, 0).subtract(cam);
            Vec3 n = at.scale(-1);
            float a = 0.5F * k;
            FxDraw.ring(vc, m, at, n, 0.11F, 0.025F, EYE[0], EYE[1], EYE[2], a, 16);
            FxDraw.disc(vc, m, at, n, 0.04F, EYE[0], EYE[1], EYE[2], a, 8);
            Vec3 s0 = at.add(left.scale(0.16)).add(up.scale(-0.12)), s1 = at.add(left.scale(-0.16)).add(up.scale(0.12));
            FxDraw.line(vc, m, s0, s1, Vec3.ZERO, 0.025F, EYE[0], EYE[1], EYE[2], a);
        }
        for (var e : SPOTTED.int2LongEntrySet()) {
            Entity mob = level.getEntity(e.getIntKey());
            if (mob == null) continue;
            float age = (float) (time - e.getLongValue());
            if (age < 0 || age > SPOTTED_TICKS) continue;
            float a = (1F - age / SPOTTED_TICKS) * k;
            Vec3 at = mob.getPosition(partial).add(0, mob.getBbHeight() + 0.45, 0).subtract(cam);
            FxDraw.line(vc, m, at.add(up.scale(-0.02)), at.add(up.scale(0.28)), Vec3.ZERO, 0.07F, BANG[0], BANG[1], BANG[2], a);
            FxDraw.disc(vc, m, at.add(up.scale(-0.12)), at.scale(-1), 0.045F, BANG[0], BANG[1], BANG[2], a, 8);
        }
        SiFxBuffers.endGlow(buffers);
    }

    // ---- the cold ripple on the body

    public static final class Layer<S extends HumanoidRenderState, M extends HumanoidModel<S>> extends MeshHumanoidLayer<LivingEntity, S, M> {
        public Layer(RenderLayerParent<S, M> parent) {
            super(parent, LivingEntity.class);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, LivingEntity entity, float limbSwing, float limbSwingAmount,
                           float partial, float ageInTicks, float headYaw, float headPitch) {
            float cool = COOL.get(entity.getId()), k = PassiveModuleFx.strength();
            if (cool <= 0 || k <= 0 || entity.isInvisible()) return;
            // once every 50 ticks a band runs from the feet (y 1.5 in model space) to the top of the head (y -0.5) in 20 ticks
            float phase = ((entity.tickCount + partial) + (entity.getId() & 31)) % 50F;
            if (phase > 20F) return;
            float u = phase / 20F, y = Mth.lerp(u, 1.5F, -0.5F);
            float a = 0.14F * cool * k * Mth.sin(u * Mth.PI);
            float hx = y < 0 ? 0.3F : 0.32F, hz = y < 0 ? 0.3F : 0.2F, hh = 0.015F;
            boolean mk2 = TIER.get(entity.getId()) >= 2;
            float r = mk2 ? 0.45F : 0.55F, g = mk2 ? 0.55F : 0.6F, b = 1F;
            VertexConsumer vc = SiFxBuffers.glow(buffers);
            Matrix4f m = pose.last().pose();
            float[][] corners = {{-hx, -hz}, {hx, -hz}, {hx, hz}, {-hx, hz}};
            for (int i = 0; i < 4; i++) {
                float[] p0 = corners[i], p1 = corners[(i + 1) % 4];
                vc.addVertex(m, p0[0], y - hh, p0[1]).setColor(r, g, b, a);
                vc.addVertex(m, p1[0], y - hh, p1[1]).setColor(r, g, b, a);
                vc.addVertex(m, p1[0], y + hh, p1[1]).setColor(r, g, b, a);
                vc.addVertex(m, p0[0], y + hh, p0[1]).setColor(r, g, b, a);
            }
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

    // ---- own screen: the dark red edge when spotted

    @SubscribeEvent
    static void layers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CAMERA_OVERLAYS, Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "thermal_spotted"),
            ThermalCamoFx::edge);
    }

    private static void edge(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.options.hideGui) return;
        float f = flash(mc.level.getGameTime());
        if (f <= 0) return;
        int w = g.guiWidth(), h = g.guiHeight(), d = Math.max(24, Math.min(w, h) / 6);
        int c = (Math.round(0x70 * f * FcsClientConfig.flashScale()) << 24) | 0x8A1410;
        g.fillGradient(0, 0, w, d, c, 0);
        g.fillGradient(0, h - d, w, h, 0, c);
        for (int x = 0; x < d; x += 2) {
            int a = Math.round((0x70 * f * FcsClientConfig.flashScale()) * (1F - x / (float) d));
            g.fill(x, 0, x + 2, h, (a << 24) | 0x8A1410);
            g.fill(w - x - 2, 0, w - x, h, (a << 24) | 0x8A1410);
        }
    }
}
