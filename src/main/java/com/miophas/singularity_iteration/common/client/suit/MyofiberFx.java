package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.client.armament.Mounts;
import com.miophas.singularity_iteration.common.client.render.WorldFxEvent;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.render.FxDraw;
import com.miophas.singularity_iteration.common.client.field.FieldGlow;
import com.miophas.singularity_iteration.common.client.render.SiFxBuffers;
import com.miophas.singularity_iteration.common.client.suit.nano.NanoClient;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.nano.NanoConfig;
import com.miophas.singularity_iteration.common.suit.nano.NanoSuit;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.351 (nano audit N4): the nano myofiber can be seen. Thin mint fibers run down the front and back of the
 * leggings (the kinetic generator strip keeps the outer side).
 * <ul>
 *   <li>Sprinting: each stride sends a light wave down the fibers from thigh to calf, and two or three short mint speed
 *   lines trail behind the calves. Walking leaves them dark.</li>
 *   <li>Stepping up a block: the fibers flash from foot to hip, a short mint arc opens at the step and a light "thunk"
 *   plays.</li>
 *   <li>HF sync: while synced the fibers shimmer fast (brighter per level); when the sync starts or rises a level a
 *   light runs from the legs through the body and the sword arm and bursts at the hand. Everyone sees it.</li>
 *   <li>Dash ready (own suit): the fibers breathe faintly while the reserve covers a dash; below that they refill from
 *   the bottom as the reserve comes back.</li>
 *   <li>Mk.II: one more fiber each side with a white core when lit, a faster wave, longer speed lines, a higher thunk.</li>
 * </ul>
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class MyofiberFx {
    private MyofiberFx() {}

    static final float[] MINT = {0.24F, 1F, 0.71F};
    private static final double RANGE = 48;
    private static final RandomSource RANDOM = RandomSource.create();
    /** Ticks of a step flash and of the HF flow (legs, body, arm). */
    static final int STEP = 8, FLOW = 12;

    private static final class Track {
        double groundY = Double.NaN, lastY;
        boolean air;
        long stepAt = Long.MIN_VALUE, flowAt = Long.MIN_VALUE;
        Vec3 stepPos = Vec3.ZERO;
        int hf;
        boolean burst;
    }

    private static final Int2ObjectOpenHashMap<Track> TRACKS = ClientState.perLevel(new Int2ObjectOpenHashMap<>());

    /** True when a rise of {@code dy} on the ground (no air time between) is a step up. */
    public static boolean stepUp(double dy, boolean air) {
        return !air && dy > 0.4 && dy < 1.1;
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.isPaused()) return;
        long now = level.getGameTime();
        TRACKS.int2ObjectEntrySet().removeIf(e -> !(level.getEntity(e.getIntKey()) instanceof Player));
        for (Player p : level.players()) {
            if (mc.player != null && p.distanceToSqr(mc.player) > RANGE * RANGE || p.isSpectator()) continue;
            int tier = NanoSuit.level(p, SuitModuleType.MYOFIBER);
            if (tier <= 0) { TRACKS.remove(p.getId()); continue; }
            Track tr = TRACKS.computeIfAbsent(p.getId(), k -> new Track());
            boolean mk2 = SuitModules.tier(p, SuitModuleType.MYOFIBER) >= 2;
            // step up: the feet rose on the ground with no air time (the step height the fibers give)
            // (others move smoothly over a few ticks, so the rise is measured from the last height the feet settled at)
            double y = p.getY();
            if (!p.onGround() || p.isPassenger()) tr.air = true;
            else if (tr.air || Double.isNaN(tr.groundY)) {
                tr.groundY = y;
                tr.air = false;
            } else {
                if (stepUp(y - tr.groundY, false) && now - tr.stepAt > 4 && !p.isShiftKeyDown()) {
                    tr.stepAt = now;
                    tr.stepPos = p.position();
                    tr.groundY = y;
                    level.playLocalSound(p.getX(), p.getY(), p.getZ(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.PLAYERS, 0.25F,
                        mk2 ? 1.9F : 1.6F, false);
                }
                if (Math.abs(y - tr.lastY) < 0.01 || y < tr.groundY) tr.groundY = y;
            }
            tr.lastY = y;
            // HF sync: a rise of the level sends the flow
            int hf = NanoSuit.hfLevel(p);
            if (hf > tr.hf) {
                tr.flowAt = now;
                tr.burst = false;
            }
            tr.hf = hf;
            if (!tr.burst && tr.flowAt != Long.MIN_VALUE && now - tr.flowAt >= FLOW) {
                tr.burst = true;
                if (PassiveModuleFx.strength() > 0) hand(level, p);
            }
        }
    }

    /** A few mint specks at the sword hand. */
    private static void hand(ClientLevel level, Player p) {
        boolean right = p.getMainArm() == HumanoidArm.RIGHT;
        Vec3 look = p.getLookAngle(), side = new Vec3(-look.z, 0, look.x).normalize().scale(right ? 0.35 : -0.35);
        Vec3 at = p.position().add(0, 0.85, 0).add(side).add(look.scale(0.35));
        var dust = new DustParticleOptions(new Vector3f(MINT[0], MINT[1], MINT[2]), 0.5F);
        for (int i = 0; i < 5; i++) {
            level.addParticle(dust, at.x + (RANDOM.nextDouble() - 0.5) * 0.15, at.y + (RANDOM.nextDouble() - 0.5) * 0.15,
                at.z + (RANDOM.nextDouble() - 0.5) * 0.15, look.x * 0.05, 0.02, look.z * 0.05);
        }
    }

    // ---- the world pass: speed lines and the step arc

    @SubscribeEvent
    static void onRenderLevel(WorldFxEvent event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        float k = PassiveModuleFx.strength();
        if (level == null || k <= 0 || TRACKS.isEmpty()) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double time = level.getGameTime() + partial;
        Vec3 cam = event.getCamera().getPosition();
        Matrix4f m = event.getPoseStack().last().pose();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer glow = FieldGlow.of(buffers);
        boolean drew = false;
        for (var e : TRACKS.int2ObjectEntrySet()) {
            if (!(level.getEntity(e.getIntKey()) instanceof Player p) || p.isInvisible()) continue;
            if (p == mc.player && mc.options.getCameraType().isFirstPerson()) continue;
            Track tr = e.getValue();
            boolean mk2 = SuitModules.tier(p, SuitModuleType.MYOFIBER) >= 2;
            Vec3 feet = p.getPosition(partial);
            double dx = p.getX() - p.xo, dz = p.getZ() - p.zo, sp = Math.sqrt(dx * dx + dz * dz);
            if (p.isSprinting() && p.onGround() && sp > 0.05) {
                Vec3 back = new Vec3(-dx / sp, 0, -dz / sp), across = new Vec3(-back.z, 0, back.x);
                int n = mk2 ? 3 : 2;
                for (int i = 0; i < n; i++) {
                    double flick = 0.6 + 0.4 * Math.sin(time * 2.1 + i * 1.7);
                    double len = (mk2 ? 0.8 : 0.5) * flick;
                    Vec3 a = feet.add(back.scale(0.22)).add(across.scale(i % 2 == 0 ? 0.1 : -0.1)).add(0, 0.2 + i * 0.16, 0).subtract(cam);
                    FxDraw.line(glow, m, a, a.add(back.scale(len)), Vec3.ZERO, 0.025F, MINT[0], MINT[1], MINT[2], (0.45F - i * 0.1F) * k);
                }
                drew = true;
            }
            float age = (float) (time - tr.stepAt);
            if (age >= 0 && age < STEP) {
                float u = age / STEP;
                FxDraw.ring(glow, m, tr.stepPos.add(0, 0.03, 0).subtract(cam), new Vec3(0, 1, 0), 0.15F + 0.45F * u, 0.05F,
                    MINT[0], MINT[1], MINT[2], (1 - u) * 0.8F * k, 24);
                drew = true;
            }
        }
        if (drew) FieldGlow.end(buffers);
    }

    // ---- the fibers

    /** Brightness of the fiber at {@code s} (0 hip .. 1 knee-to-boot) of the leg of {@code p}; {@code phase} the stride phase of that leg. */
    static float fiber(Player p, Track tr, float s, double time, double phase, boolean mk2, boolean self) {
        float b = 0;
        if (p.isSprinting() && p.onGround()) {
            double w = phase / (Math.PI * 2) * (mk2 ? 1.4 : 1.0);
            w -= Math.floor(w);
            b = Math.max(b, (float) Math.max(0, 1 - Math.abs(s - w) * 5) * 0.9F);
        }
        float age = (float) (time - tr.stepAt);
        if (age >= 0 && age < STEP) b = Math.max(b, Math.max(0, 1 - Math.abs((1 - s) - age / STEP) * 4));
        if (tr.hf > 0) b = Math.max(b, (0.12F + 0.1F * tr.hf) * (0.5F + 0.5F * Math.abs(Mth.sin((float) time * 2.7F + s * 9F))));
        float flow = (float) (time - tr.flowAt);
        if (flow >= 0 && flow < 5) b = Math.max(b, Math.max(0, 1 - Math.abs((1 - s) - flow / 5) * 4));
        if (self && !p.isSprinting()) b = Math.max(b, ready(s, time));
        return Math.min(1, b);
    }

    /** Own suit: a faint breath while there is room for the heat of a dash; below that the light sinks with the room. */
    static float ready(float s, double time) {
        var sync = NanoClient.sync();
        var spec = NanoConfig.burst(SuitModuleType.MYOFIBER);
        if (sync == null || spec == null || spec.heat() <= 0) return 0;
        float room = sync.overheated() ? 0 : (sync.heatCap() - sync.heat()) / spec.heat();
        if (room >= 1) return 0.12F + 0.08F * Mth.sin((float) time * 0.12F);
        return 1 - s <= room ? 0.08F : 0;
    }

    public static final class Layer<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
        public Layer(RenderLayerParent<T, M> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, T entity, float limbSwing, float limbSwingAmount,
                           float partial, float ageInTicks, float headYaw, float headPitch) {
            float k = PassiveModuleFx.strength();
            if (k <= 0 || entity.isInvisible() || !(entity instanceof Player p)) return;
            Track tr = TRACKS.get(entity.getId());
            ClientLevel level = Minecraft.getInstance().level;
            if (tr == null || level == null) return;
            boolean mk2 = SuitModules.tier(p, SuitModuleType.MYOFIBER) >= 2, self = p == Minecraft.getInstance().player;
            double time = level.getGameTime() + partial;
            VertexConsumer vc = SiFxBuffers.glow(buffers);
            float[] xs = mk2 ? new float[]{-0.094F, -0.0625F, 0.0625F, 0.094F} : new float[]{-0.0875F, 0.0875F};
            ModelPart[] legs = {getParentModel().rightLeg, getParentModel().leftLeg};
            for (int l = 0; l < 2; l++) {
                ModelPart leg = legs[l];
                if (!leg.visible) continue;
                double phase = limbSwing * 0.6662 + (l == 0 ? 0 : Math.PI);
                Mounts.Plates on = Mounts.plates(entity, getParentModel(), leg);
                for (int seg = 0; seg < 10; seg++) {
                    float s = (seg + 0.5F) / 10;
                    float b = fiber(p, tr, s, time, phase, mk2, self) * k;
                    if (b <= 0.02F) continue;
                    float y0 = seg * 0.07F, y1 = y0 + 0.062F;
                    Matrix4f m = on.at(pose, y0 + 0.031F);
                    for (int side = -1; side <= 1; side += 2) {
                        for (float x : xs) {
                            float z = on.out(2, side, x, y0 + 0.031F, side * 0.165F);
                            strip(vc, m, x, y0, y1, z, 0.012F, MINT, b);
                            if (mk2 && b > 0.5F) strip(vc, m, x, y0, y1, z * 1.01F, 0.004F, new float[]{1, 1, 1}, (b - 0.5F) * 1.4F);
                        }
                    }
                }
            }
            // the HF flow: up the body front, then down the sword arm
            float flow = (float) (time - tr.flowAt);
            if (flow >= 5 && flow < FLOW) {
                float a = 0.9F * k;
                if (flow < 8) {
                    float u = (flow - 5) / 3;
                    ModelPart body = getParentModel().body;
                    pose.pushPose();
                    Mounts.into(pose, getParentModel(), body, 0);
                    float y = 0.75F - u * 0.75F;
                    strip(vc, pose.last().pose(), 0, Math.max(0, y - 0.1F), y + 0.1F, Mounts.plates(entity, getParentModel(), body).out(2, -1, 0, y, -0.16F), 0.016F, MINT, a);
                    pose.popPose();
                } else {
                    float u = (flow - 8) / (FLOW - 8);
                    ModelPart arm = p.getMainArm() == HumanoidArm.RIGHT ? getParentModel().rightArm : getParentModel().leftArm;
                    pose.pushPose();
                    float y = -0.1F + u * 0.75F;
                    Mounts.into(pose, getParentModel(), arm, y);
                    strip(vc, pose.last().pose(), 0.0F, y - 0.1F, y + 0.1F, Mounts.plates(entity, getParentModel(), arm).out(2, -1, 0, y, -0.16F), 0.016F, MINT, a);
                    pose.popPose();
                }
            }
        }

        /** A thin vertical strip on a face at depth {@code z}. */
        private static void strip(VertexConsumer vc, Matrix4f m, float x, float y0, float y1, float z, float w, float[] c, float a) {
            vc.addVertex(m, x - w, y0, z).setColor(c[0], c[1], c[2], a);
            vc.addVertex(m, x + w, y0, z).setColor(c[0], c[1], c[2], a);
            vc.addVertex(m, x + w, y1, z).setColor(c[0], c[1], c[2], a);
            vc.addVertex(m, x - w, y1, z).setColor(c[0], c[1], c[2], a);
        }
    }

    @SubscribeEvent
    static void addLayers(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) renderer.addLayer(new Layer<>(renderer));
        }
    }
}
