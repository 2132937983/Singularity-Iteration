// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import net.minecraft.client.renderer.RenderPipelines;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.render.BakedArmorModel;
import com.miophas.singularity_iteration.common.client.render.FxBudget;
import com.miophas.singularity_iteration.common.client.render.FxDraw;
import com.miophas.singularity_iteration.common.client.render.SiFxBuffers;
import com.miophas.singularity_iteration.common.client.suit.nano.NanoRender;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.miophas.singularity_iteration.common.suit.nano.NanoPackets;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import com.miophas.singularity_iteration.common.client.render.MeshHumanoidLayer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import org.joml.Vector3f;

/**
 * 0.1.11.330 (quantum module look, the demo choice "nano weave"): how the self-repair coat of a nano or quantum suit looks and
 * sounds, from the {@code FX_REPAIR} events of the server.
 *
 * <ul>
 *   <li><b>Scan.</b> Each repair step a mint band sweeps the suit from the feet to the head in {@link #SCAN} ticks: the worn
 *   pieces are drawn once more in the hexagon mesh, lit around the band and glinting where it has passed, with a thin ring
 *   round the body at the band and a small flash over the head at the end. The Mk.II sends a second band down from the head
 *   to meet the first. In first person the band runs up the arm from the hand.</li>
 *   <li><b>Start.</b> The repair starting lights the unit lamp of a nano suit softly until the health is full or the repair
 *   stops, and shows a mint cross left of the hearts (own HUD); the healed heart flashes mint at each step.</li>
 *   <li><b>Sound</b> (existing sounds). A soft repair sound each step; an amethyst chime at the start and at full health.</li>
 * </ul>
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class SelfRepairClient {
    private SelfRepairClient() {}

    static final int MINT = SuitModuleType.SELF_REPAIR.color(), MINT_LIGHT = 0xC9FFE6, MINT_DEEP = 0x3FE0C0;
    /** Ticks a scan band takes from the feet to the head; ticks its glints linger after. */
    static final float SCAN = 9F, LINGER = 8F;
    /** Ticks the healed heart flashes. */
    static final int HEART_FLASH = 10;

    /** The repair state of a wearer: under way, Mk.II, game time of the last step (-1: none). */
    private record State(boolean on, boolean mk2, long step) { }

    private static final Int2ObjectOpenHashMap<State> STATES = new Int2ObjectOpenHashMap<>();
    private static ClientLevel of;
    /** Own HUD: the heart index to flash and when (game time). */
    private static int flashHeart = -1;
    private static long flashAt = Long.MIN_VALUE;

    private static void level(ClientLevel level) {
        if (level != of) { STATES.clear(); of = level; flashHeart = -1; }
    }

    /** An {@code FX_REPAIR} event of {@code fx.entityId()}; {@code self}: of this client's player. */
    public static void event(NanoPackets.Fx fx, boolean self) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;
        level(level);
        int phase = (int) fx.a();
        boolean mk2 = fx.b() >= 2;
        long now = level.getGameTime();
        State old = STATES.get(fx.entityId());
        boolean step = phase != NanoPackets.REPAIR_STOP;
        boolean on = phase == NanoPackets.REPAIR_START || phase == NanoPackets.REPAIR_STEP;
        STATES.put(fx.entityId(), new State(on, mk2, step ? now : old != null ? old.step : -1));
        if (!step) return;
        if (self) {
            flashHeart = Math.max(0, (int) Math.ceil(fx.c() / 2F) - 1);
            flashAt = now;
        }
        Entity e = level.getEntity(fx.entityId());
        if (e == null) return;
        // the repair sound right at the wearer (the nano lamp flashes on it, NanoModuleSignals)
        level.playLocalSound(e.getX(), e.getY(), e.getZ(), mio_icif_sounds.NANO_REPAIR.get(), SoundSource.PLAYERS, 0.25F, 1.2F, false);
        if (phase == NanoPackets.REPAIR_START)
            level.playLocalSound(e.getX(), e.getY() + 1, e.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8F, 1.5F, false);
        else if (phase == NanoPackets.REPAIR_FULL)
            level.playLocalSound(e.getX(), e.getY() + 1, e.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8F, 1.9F, false);
    }

    /** The repair of {@code e} is under way (the soft lamp, the HUD cross). */
    public static boolean repairing(LivingEntity e) {
        State s = STATES.get(e.getId());
        return s != null && s.on && e.level() == of;
    }

    /** Ticks since the last step of {@code e}, or a negative number when there is none. */
    static float scanAge(LivingEntity e, float partial) {
        State s = STATES.get(e.getId());
        if (s == null || s.step < 0 || e.level() != of) return -1;
        float age = e.level().getGameTime() - s.step + partial;
        return age <= SCAN + LINGER ? age : -1;
    }

    static boolean mk2(LivingEntity e) {
        State s = STATES.get(e.getId());
        return s != null && s.mk2;
    }

    // ---- the light of the scan

    /** The band 0..1 of the way along the body at {@code age} ticks. */
    static float band(float age) {
        float u = Mth.clamp(age / SCAN, 0, 1);
        return u * u * (3 - 2 * u);
    }

    /**
     * The light at {@code h} (0 the feet, 1 the head) of a band that runs up ({@code up}) or down, {@code age} ticks into the
     * step: bright at the band, a fading glint where it has passed.
     */
    static float light(float h, float age, boolean up) {
        if (age < 0) return 0;
        float b = up ? band(age) : 1 - band(age);
        float fade = age <= SCAN ? 1 : Math.max(0, 1 - (age - SCAN) / LINGER);
        float off = (h - b) / 0.07F;
        float core = age <= SCAN ? (float) Math.exp(-off * off) : 0;
        boolean passed = up ? h < b : h > b;
        float trail = passed ? 0.45F * (float) Math.exp(-Math.abs(h - b) / 0.25F) * fade : 0;
        return Math.min(1.5F, 1.3F * core + trail);
    }

    // ---- the hexagon mesh pass over the worn pieces

    private static final ScanVertex VERTEX = new ScanVertex();
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    /** The suit layer of the scan, on players. */
    public static final class Layer<S extends HumanoidRenderState, M extends HumanoidModel<S>> extends MeshHumanoidLayer<LivingEntity, S, M> {
        public Layer(RenderLayerParent<S, M> parent) {
            super(parent, LivingEntity.class);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, LivingEntity entity, float limbSwing, float limbSwingAmount,
                           float partial, float ageInTicks, float headYaw, float headPitch) {
            float age = scanAge(entity, partial);
            if (age < 0 || FcsClientConfig.quantumFx() <= 0 || !FxBudget.allow(entity)) return;
            Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().position();
            VERTEX.firstPerson = false;
            VERTEX.feet = entity.getPosition(partial).y - cam.y;
            VERTEX.height = entity.getBbHeight();
            VERTEX.age = age;
            VERTEX.two = mk2(entity);
            draw(getParentModel(), pose, buffers, entity, partial);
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

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void draw(HumanoidModel<?> parent, PoseStack pose, MultiBufferSource buffers, LivingEntity entity, float partial) {
        VERTEX.colour = scale(MINT, FcsClientConfig.quantumFx());
        for (EquipmentSlot slot : SLOTS) {
            ItemStack stack = entity.getItemBySlot(slot);
            String name = SuitGlowLayer.modelOf(stack);
            if (name == null) continue;
            BakedArmorModel model = SuitGlowLayer.model(name);
            var geometry = model.wornGeometry(entity, partial);
            if (geometry.isEmpty()) continue;
            net.neoforged.neoforge.client.ClientHooks.copyModelProperties(parent, model);
            VERTEX.delegate = buffers.getBuffer(NanoRender.HEXMESH);
            switch (slot) {
                case HEAD -> part(pose, model.head, geometry.get("head"));
                case CHEST -> {
                    part(pose, model.body, geometry.get("body"));
                    part(pose, model.rightArm, geometry.get("right_arm"));
                    part(pose, model.leftArm, geometry.get("left_arm"));
                    if (FcsClientConfig.handArmorThirdPerson()) {
                        part(pose, model.rightArm, geometry.get("right_hand"));
                        part(pose, model.leftArm, geometry.get("left_hand"));
                    }
                }
                case LEGS -> {
                    part(pose, model.body, geometry.get("body"));
                    part(pose, model.rightLeg, geometry.get("right_leg"));
                    part(pose, model.leftLeg, geometry.get("left_leg"));
                }
                default -> {
                    part(pose, model.rightLeg, geometry.get("right_leg"));
                    part(pose, model.leftLeg, geometry.get("left_leg"));
                }
            }
        }
        VERTEX.delegate = null;
    }

    /** First person: the band up the arm, from the hand to the shoulder ({@code SuitHandRenderer}). */
    public static void drawArm(PoseStack pose, MultiBufferSource buffers, LivingEntity player, ModelPart arm, boolean right, boolean hand) {
        float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float age = scanAge(player, partial);
        if (age < 0 || FcsClientConfig.quantumFx() <= 0) return;
        String name = SuitGlowLayer.modelOf(player.getItemBySlot(EquipmentSlot.CHEST));
        if (name == null) return;
        var geometry = SuitGlowLayer.model(name).wornGeometry(player, partial);
        if (geometry.isEmpty()) return;
        VERTEX.firstPerson = true;
        VERTEX.age = age;
        VERTEX.two = false;
        VERTEX.colour = scale(MINT, FcsClientConfig.quantumFx());
        VERTEX.delegate = buffers.getBuffer(NanoRender.HEXMESH);
        part(pose, arm, geometry.get(right ? "right_arm" : "left_arm"));
        if (hand) part(pose, arm, geometry.get(right ? "right_hand" : "left_hand"));
        VERTEX.delegate = null;
    }

    private static int scale(int rgb, float k) {
        return SuitGlowRules.scale(rgb, Math.min(1F, k));
    }

    private static void part(PoseStack pose, ModelPart part, float[][] quads) {
        if (quads == null || quads.length == 0 || !part.visible) return;
        BakedArmorModel.draw(pose, VERTEX, part, quads, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
    }

    /**
     * Vertex sink of the scan pass. Third person: the positions arrive camera-relative, so the height above the feet is
     * {@code y - feet}. First person: the arm is in view space, the hand far from the eye and the shoulder near, so the band
     * runs by the distance to the eye from 1.3 to 0.3 blocks.
     */
    static final class ScanVertex implements VertexConsumer {
        boolean firstPerson, two;
        double feet;
        float height = 1.8F, age;
        int colour;
        VertexConsumer delegate;
        private float x, y, z;

        float lightAt(float x, float y, float z) {
            float h;
            if (firstPerson) h = Mth.clamp((1.3F - Mth.sqrt(x * x + y * y + z * z)) / 1.0F, 0, 1);
            else h = (float) ((y - feet) / height);
            float l = light(h, age, true);
            if (two) l = Math.max(l, light(h, age, false));
            return l;
        }

        @Override public VertexConsumer addVertex(float x, float y, float z) {
            this.x = x;
            this.y = y;
            this.z = z;
            delegate.addVertex(x, y, z);
            return this;
        }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) {
            int rgb = SuitGlowRules.scale(colour, lightAt(x, y, z));
            delegate.setColor((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, 255);
            return this;
        }
        @Override public VertexConsumer setUv(float u, float v) { delegate.setUv(u, v); return this; }
        @Override public VertexConsumer setUv1(int u, int v) { delegate.setUv1(u, v); return this; }
        @Override public VertexConsumer setUv2(int u, int v) { delegate.setUv2(u, v); return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { delegate.setNormal(x, y, z); return this; }
        @Override public VertexConsumer setLineWidth(float width) { delegate.setLineWidth(width); return this; }
        @Override public VertexConsumer setColor(int argb) {
            return setColor(argb >> 16 & 255, argb >> 8 & 255, argb & 255, argb >>> 24);
        }
    }

    // ---- the ring round the body at the band, and the flash over the head

    @SubscribeEvent
    static void onRenderLevelAfterTranslucentParticles(RenderLevelStageEvent.AfterTranslucentParticles event) {
        onRenderLevel(event);
    }

    static void onRenderLevel(RenderLevelStageEvent event) {
        if (!(event instanceof RenderLevelStageEvent.AfterTranslucentParticles) || STATES.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || level != of || FcsClientConfig.quantumFx() <= 0) return;
        float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        var m = event.getPoseStack().last().pose();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer vc = null;
        float k = FcsClientConfig.quantumFx() * FcsClientConfig.flashScale();
        Vector3f left = new Vector3f(new org.joml.Vector3f(Minecraft.getInstance().gameRenderer.getMainCamera().leftVector())), up = new Vector3f(new org.joml.Vector3f(Minecraft.getInstance().gameRenderer.getMainCamera().upVector()));
        float[] mint = FxDraw.rgb(MINT_LIGHT), deep = FxDraw.rgb(MINT_DEEP);
        for (var en : STATES.int2ObjectEntrySet()) {
            if (!(level.getEntity(en.getIntKey()) instanceof Player p)) continue;
            if (p == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) continue;
            float age = scanAge(p, partial);
            if (age < 0 || age > SCAN + 4) continue;
            if (vc == null) vc = SiFxBuffers.glow(buffers);
            Vec3 feet = p.getPosition(partial).subtract(cam);
            float h = p.getBbHeight();
            if (age <= SCAN) {
                FxDraw.ring(vc, m, feet.add(0, band(age) * h, 0), new Vec3(0, 1, 0), 0.4F, 0.07F, mint[0], mint[1], mint[2], 0.7F * k, 24);
                if (en.getValue().mk2)
                    FxDraw.ring(vc, m, feet.add(0, (1 - band(age)) * h, 0), new Vec3(0, 1, 0), 0.4F, 0.07F, deep[0], deep[1], deep[2], 0.7F * k, 24);
            } else {
                float f = 1 - (age - SCAN) / 4F;
                FxDraw.star(vc, m, feet.add(0, en.getValue().mk2 ? h * 0.55 : h + 0.15, 0), left, up, 0.45F, mint[0], mint[1], mint[2], 0.6F * f * k);
            }
        }
        if (vc != null) SiFxBuffers.endGlow(buffers);
    }

    // ---- own HUD: the cross while repairing, the healed heart flashing

    @SubscribeEvent
    static void layers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.PLAYER_HEALTH, Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "self_repair"),
            SelfRepairClient::hud);
    }

    private static final Identifier HEART = Identifier.withDefaultNamespace("hud/heart/full");

    private static void hud(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        Player p = mc.player;
        if (p == null || mc.options.hideGui || mc.gameMode == null || !mc.gameMode.canHurtPlayer() || mc.level != of) return;
        int left = g.guiWidth() / 2 - 91, top = g.guiHeight() - 39;
        if (repairing(p)) {
            int cx = left - 7, cy = top + 4;
            g.fill(cx - 3, cy - 1, cx + 4, cy + 2, 0xFF000000 | MINT);
            g.fill(cx - 1, cy - 3, cx + 2, cy + 4, 0xFF000000 | MINT);
        }
        float age = mc.level.getGameTime() - flashAt + delta.getGameTimeDeltaPartialTick(false);
        if (flashHeart < 0 || age < 0 || age > HEART_FLASH) return;
        float a = 1 - age / HEART_FLASH;
        float total = p.getMaxHealth() + p.getAbsorptionAmount();
        int rows = Mth.ceil(total / 2.0F / 10.0F);
        int rowHeight = Math.max(10 - (rows - 2), 3);
        int i = Math.min(flashHeart, Mth.ceil(p.getMaxHealth() / 2F) - 1);
        int x = left + (i % 10) * 8, y = top - (i / 10) * rowHeight;
        
        g.blitSprite(RenderPipelines.GUI_TEXTURED, HEART, x, y, 9, 9, net.minecraft.util.ARGB.colorFromFloat(0.85F * a, 0.45F, 1.0F, 0.7F));
    }
}
