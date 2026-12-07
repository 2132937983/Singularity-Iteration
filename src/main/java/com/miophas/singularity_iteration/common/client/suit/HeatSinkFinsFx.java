package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.render.SiFxBuffers;
import com.miophas.singularity_iteration.common.client.suit.nano.NanoClient;
import com.miophas.singularity_iteration.common.suit.nano.NanoPackets;
import com.miophas.singularity_iteration.common.suit.nano.NanoSuit;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.MultiBufferSource;
import com.miophas.singularity_iteration.common.client.render.MeshHumanoidLayer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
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
 * 0.1.11.345 (nano audit N4): the heat-sink fins can be seen.
 * <ul>
 *   <li>A fan of thin fins behind the shoulders (chestplate) and three ribs on the outside of each leg (leggings). They lie
 *   folded while the core is cool and open one by one above 40 % heat, with a light metal click each way.</li>
 *   <li>Their edges warm from dark through orange to red with the heat, and a faint haze rises off them while they work.</li>
 *   <li>Overheated, they open all the way, glow red and throw orange-red sparks behind the wearer (who keeps full speed),
 *   with a low hum; the plain back steam of an overheat without fins is not shown.</li>
 *   <li>Mk.II fins are longer, with a pale blue cold edge at the tips and a bluer haze.</li>
 * </ul>
 * Own heat comes from the core sync; other players' fins from {@link NanoPackets#FX_FINS} (heat in tenths of the cap).
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class HeatSinkFinsFx {
    private HeatSinkFinsFx() {}

    /** Heat share at which the fins open, and below which they fold again. */
    public static final float OPEN_AT = 0.40F, CLOSE_AT = 0.33F;
    private static final double RANGE = 64;
    private static final RandomSource RANDOM = RandomSource.create();
    private static final Vector3f SPARK = new Vector3f(1.0F, 0.38F, 0.12F), COLD = new Vector3f(0.62F, 0.85F, 1.0F);

    /** Per fin wearer: tiers, heat share, whether overheated, the fan opening (0 folded, 1 open, more when overheated). */
    private static final class Fins {
        int chest, legs;
        float heat, spread, prevSpread;
        boolean open, over;
    }

    private static final Int2ObjectOpenHashMap<Fins> FINS = new Int2ObjectOpenHashMap<>();
    /** Heat steps of other players from the server (see NanoSuit.finStep). */
    private static final Int2IntOpenHashMap STEPS = new Int2IntOpenHashMap();
    private static ClientLevel of;

    /** The fins of this entity are drawn (its overheat shows as fin sparks, not back steam). */
    public static boolean has(Entity e) {
        return e != null && FINS.containsKey(e.getId());
    }

    public static void state(NanoPackets.Fx fx) {
        if ((int) fx.a() < 0) STEPS.remove(fx.entityId());
        else STEPS.put(fx.entityId(), (int) fx.a());
    }

    /** The fan opening for a heat share: folded below {@link #OPEN_AT}, fully open 15 % later; past full when overheated. */
    public static float target(float heat, boolean over) {
        return over ? 1.15F : Mth.clamp((heat - OPEN_AT) / 0.15F, 0F, 1F);
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level != of) { FINS.clear(); STEPS.clear(); of = level; }
        if (level == null || mc.isPaused()) return;
        boolean fx = PassiveModuleFx.strength() > 0;
        FINS.int2ObjectEntrySet().removeIf(e -> !(level.getEntity(e.getIntKey()) instanceof Player));
        for (Player p : level.players()) {
            if (mc.player != null && p.distanceToSqr(mc.player) > RANGE * RANGE || p.isSpectator()) { FINS.remove(p.getId()); continue; }
            int chest = NanoSuit.finTier(p.getItemBySlot(EquipmentSlot.CHEST)), legs = NanoSuit.finTier(p.getItemBySlot(EquipmentSlot.LEGS));
            if (chest == 0 && legs == 0) { FINS.remove(p.getId()); continue; }
            Fins f = FINS.computeIfAbsent(p.getId(), k -> new Fins());
            f.chest = chest;
            f.legs = legs;
            boolean wasOver = f.over;
            if (p == mc.player) {
                var s = NanoClient.sync();
                f.heat = s == null ? 0F : Mth.clamp(s.heat() / Math.max(1F, s.heatCap()), 0F, 1F);
                f.over = s != null && s.overheated();
            } else {
                int step = STEPS.getOrDefault(p.getId(), 0);
                f.over = step >= 11;
                f.heat = f.over ? 1F : step / 10F;
            }
            f.prevSpread = f.spread;
            f.spread += Mth.clamp(target(f.heat, f.over) - f.spread, -0.08F, 0.10F);
            // the click: open past 40 %, folded again below 33 %
            if (!f.open && (f.heat > OPEN_AT || f.over)) {
                f.open = true;
                level.playLocalSound(p.getX(), p.getY() + 1.2, p.getZ(), SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.PLAYERS, 0.15F, 1.8F, false);
            } else if (f.open && f.heat < CLOSE_AT && !f.over) {
                f.open = false;
                level.playLocalSound(p.getX(), p.getY() + 1.2, p.getZ(), SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.PLAYERS, 0.15F, 1.9F, false);
            }
            if (f.over && !wasOver) level.playLocalSound(p.getX(), p.getY() + 1.2, p.getZ(), SoundEvents.BEACON_AMBIENT, SoundSource.PLAYERS, 0.5F, 0.6F, false);
            if (fx && !p.isInvisible()) particles(level, p, f, mc);
        }
    }

    private static void particles(ClientLevel level, Player p, Fins f, Minecraft mc) {
        boolean fp = p == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
        float yaw = p.yBodyRot * Mth.DEG_TO_RAD;
        double bx = Math.sin(yaw), bz = -Math.cos(yaw);                // behind the body
        double rx = -Math.cos(yaw), rz = -Math.sin(yaw);               // to its right
        if (f.over) {
            DustParticleOptions spark = new DustParticleOptions(com.miophas.singularity_iteration.common.client.render.FxDraw.packedColor(SPARK), 0.7F);
            for (int i = 0; i < 2; i++) {
                boolean leg = f.legs > 0 && (f.chest == 0 || RANDOM.nextFloat() < 0.3F);
                double side = (RANDOM.nextBoolean() ? 1 : -1) * (leg ? 0.32 : 0.18 + RANDOM.nextDouble() * 0.25);
                double y = leg ? 0.35 + RANDOM.nextDouble() * 0.3 : 1.4 + RANDOM.nextDouble() * 0.3;
                double x = p.getX() + bx * (leg ? 0.05 : 0.3) + rx * side, z = p.getZ() + bz * (leg ? 0.05 : 0.3) + rz * side;
                double v = 0.12 + RANDOM.nextDouble() * 0.12;
                level.addParticle(RANDOM.nextInt(3) == 0 ? ParticleTypes.SMALL_FLAME : spark, x, p.getY() + y, z,
                    bx * v + rx * side * 0.1, 0.03 + RANDOM.nextDouble() * 0.04, bz * v + rz * side * 0.1);
            }
            if (!fp && p.tickCount % 3 == 0) {
                level.addParticle(ParticleTypes.WHITE_SMOKE, p.getX() + bx * 0.35, p.getY() + 1.6, p.getZ() + bz * 0.35, bx * 0.04, 0.04, bz * 0.04);
            }
        } else if (!fp && f.spread > 0.3F && f.heat > 0.45F && p.tickCount % 7 == 0) {
            boolean mk2 = Math.max(f.chest, f.legs) >= 2;
            double side = (RANDOM.nextBoolean() ? 1 : -1) * (0.2 + RANDOM.nextDouble() * 0.2);
            double x = p.getX() + bx * 0.3 + rx * side, z = p.getZ() + bz * 0.3 + rz * side;
            level.addParticle(ParticleTypes.WHITE_SMOKE, x, p.getY() + 1.65, z, 0, 0.03, 0);
            if (mk2) level.addParticle(new DustParticleOptions(com.miophas.singularity_iteration.common.client.render.FxDraw.packedColor(COLD), 0.5F), x, p.getY() + 1.6, z, 0, 0.02, 0);
        }
    }

    // ---- the fins on the model

    public static final class Layer<S extends HumanoidRenderState, M extends HumanoidModel<S>> extends MeshHumanoidLayer<LivingEntity, S, M> {
        public Layer(RenderLayerParent<S, M> parent) {
            super(parent, LivingEntity.class);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, LivingEntity entity, float limbSwing, float limbSwingAmount,
                           float partial, float ageInTicks, float headYaw, float headPitch) {
            Fins f = FINS.get(entity.getId());
            if (f == null || entity.isInvisible() || entity.level() != of) return;
            float spread = Mth.lerp(partial, f.prevSpread, f.spread);
            float lit = (0.3F + 0.7F * Math.max(LightCoordsUtil.block(light), LightCoordsUtil.sky(light)) / 15F);
            float intensity = Math.max(0.35F, PassiveModuleFx.strength());
            float[] heat = heatColour(f.heat, f.over);
            // The inventory preview shares a buffer across render types. Finish the plates before switching to glow.
            drawFins(pose, SiFxBuffers.translucent(buffers), f, spread, lit, heat, intensity, false);
            if (heat[3] * intensity > 0.02F || spread > 0.2F && (f.chest >= 2 || f.legs >= 2)) {
                drawFins(pose, SiFxBuffers.glow(buffers), f, spread, lit, heat, intensity, true);
            }
        }

        private void drawFins(PoseStack pose, VertexConsumer consumer, Fins f, float spread, float lit, float[] heat,
                              float intensity, boolean glowing) {
            if (f.chest > 0 && getParentModel().body.visible) {
                pose.pushPose();
                getParentModel().body.translateAndRotate(pose);
                Matrix4f m = pose.last().pose();
                for (int side = -1; side <= 1; side += 2) {
                    Vec3 hub = new Vec3(side * 0.085, 0.15, 0.2);
                    if (!glowing) {
                        box(consumer, m, hub, new Vec3(0, -1, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1), 0.04, 0.05, 0.03,
                            0.16F * lit, 0.18F * lit, 0.21F * lit, 1F);
                    }
                    for (int i = 0; i < 4; i++) {
                        double ang = side * (0.35 + i * 0.32) * (0.35 + 0.65 * Math.min(1F, spread));
                        Vec3 d = new Vec3(Math.sin(ang), -Math.cos(ang), 0.28).normalize();
                        Vec3 w = new Vec3(0, 0, 1);
                        Vec3 t = d.cross(w).normalize();
                        w = t.cross(d).normalize();
                        double len = 0.05 + (f.chest >= 2 ? 0.32 : 0.24) * spread - i * 0.02 * spread;
                        fin(consumer, m, hub, d, w, t, len, 0.065, 0.016, lit, heat, intensity, glowing,
                            f.chest >= 2 && spread > 0.2F);
                    }
                }
                pose.popPose();
            }
            if (f.legs > 0) {
                for (ModelPart leg : new ModelPart[]{getParentModel().rightLeg, getParentModel().leftLeg}) {
                    if (!leg.visible) continue;
                    int out = leg == getParentModel().leftLeg ? 1 : -1;
                    pose.pushPose();
                    leg.translateAndRotate(pose);
                    Matrix4f m = pose.last().pose();
                    for (int i = 0; i < 3; i++) {
                        Vec3 base = new Vec3(out * 0.15, 0.22 + i * 0.14, 0);
                        double len = 0.03 + (f.legs >= 2 ? 0.13 : 0.09) * Math.min(1.1F, spread);
                        fin(consumer, m, base, new Vec3(out, 0, 0), new Vec3(0, 0, 1), new Vec3(0, 1, 0), len, 0.14, 0.02,
                            lit, heat, intensity, glowing, f.legs >= 2 && spread > 0.2F);
                    }
                    pose.popPose();
                }
            }
        }
    }

    /** Dark from cool, through a dull ember and orange to red past 70 %; alpha grows with the heat. */
    static float[] heatColour(float heat, boolean over) {
        if (over) return new float[]{1F, 0.28F, 0.2F, 1F};
        if (heat < 0.4F) return new float[]{0.48F, 0.29F, 0.17F, heat / 0.4F * 0.35F};
        if (heat < 0.7F) {
            float u = (heat - 0.4F) / 0.3F;
            return new float[]{Mth.lerp(u, 0.48F, 1F), Mth.lerp(u, 0.29F, 0.54F), Mth.lerp(u, 0.17F, 0.24F), 0.35F + 0.4F * u};
        }
        float u = Math.min(1F, (heat - 0.7F) / 0.3F);
        return new float[]{1F, Mth.lerp(u, 0.54F, 0.3F), Mth.lerp(u, 0.24F, 0.24F), 0.75F + 0.2F * u};
    }

    /** One fin: the dark plate, the hot tip and leading edge, and on Mk.II the cold blue tip line. */
    private static void fin(VertexConsumer consumer, Matrix4f m, Vec3 base, Vec3 d, Vec3 w, Vec3 t, double len,
                            double width, double thick, float lit, float[] heat, float intensity, boolean glowing, boolean cold) {
        if (!glowing) {
            box(consumer, m, base.add(d.scale(len / 2)), d, w, t, len / 2, width / 2, thick / 2,
                0.17F * lit, 0.19F * lit, 0.22F * lit, 1F);
            return;
        }
        float a = heat[3] * intensity;
        if (a > 0.02F) {
            double tip = Math.min(len, 0.035);
            box(consumer, m, base.add(d.scale(len - tip / 2)), d, w, t, tip / 2 + 0.002, width / 2 + 0.002, thick / 2 + 0.002, heat[0], heat[1], heat[2], a);
            box(consumer, m, base.add(d.scale(len / 2)).add(w.scale(width / 2)), d, w, t, len / 2, 0.006, thick / 2 + 0.002, heat[0], heat[1], heat[2], a * 0.6F);
        }
        if (cold) {
            box(consumer, m, base.add(d.scale(len + 0.006)), d, w, t, 0.008, width / 2 + 0.004, thick / 2 + 0.004, 0.62F, 0.85F, 1F, 0.8F * intensity);
        }
    }

    /** A box round {@code c} with half sizes along the unit axes {@code d}, {@code w}, {@code t} (six quads, no culling). */
    private static void box(VertexConsumer vc, Matrix4f m, Vec3 c, Vec3 d, Vec3 w, Vec3 t, double hd, double hw, double ht,
                            float r, float g, float b, float a) {
        Vec3[] p = new Vec3[8];
        for (int i = 0; i < 8; i++) {
            p[i] = c.add(d.scale((i & 1) == 0 ? -hd : hd)).add(w.scale((i & 2) == 0 ? -hw : hw)).add(t.scale((i & 4) == 0 ? -ht : ht));
        }
        int[][] faces = {{0, 1, 3, 2}, {4, 6, 7, 5}, {0, 4, 5, 1}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 5, 7, 3}};
        for (int[] q : faces) {
            for (int i : q) vc.addVertex(m, (float) p[i].x, (float) p[i].y, (float) p[i].z).setColor(r, g, b, Mth.clamp(a, 0F, 1F));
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
}
