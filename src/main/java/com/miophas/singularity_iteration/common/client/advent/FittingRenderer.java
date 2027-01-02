// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.advent;

import javax.annotation.Nullable;
import com.miophas.singularity_iteration.common.suit.SuitPalette;
import com.miophas.singularity_iteration.common.client.armament.Shells;
import com.miophas.singularity_iteration.common.client.armament.Arms;
import com.miophas.singularity_iteration.common.advent.Assembly;
import com.miophas.singularity_iteration.common.advent.Body;
import com.miophas.singularity_iteration.common.advent.Choreography;
import com.miophas.singularity_iteration.common.advent.Course;
import com.miophas.singularity_iteration.common.advent.Curve;
import com.miophas.singularity_iteration.common.advent.Route;
import com.miophas.singularity_iteration.common.armory.ArmoryFlight;
import com.miophas.singularity_iteration.common.armory.ArmoryPieceEntity;
import com.miophas.singularity_iteration.common.armory.Bay;
import com.miophas.singularity_iteration.common.bastion.view.Ink;
import com.miophas.singularity_iteration.common.client.bastion.RoomLight;
import com.miophas.singularity_iteration.common.client.armory.PieceFx;
import com.miophas.singularity_iteration.common.client.field.FieldGlow;
import com.miophas.singularity_iteration.common.client.render.FxBudget;
import com.miophas.singularity_iteration.common.client.render.FxLodRules;
import com.miophas.singularity_iteration.common.client.render.IrisCompat;
import com.miophas.singularity_iteration.common.client.render.SiRenderTypes;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.client.suit.SuitGlowLayer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.armortrim.ArmorTrim;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 0.1.11.463: draws a piece of armour that comes or goes, part by part, with the meshes and textures of the worn suit. Where a part is
 * comes from {@link Choreography}; this class only puts it there and shows what moves it: the jet of a part with an engine, the line
 * a field draws along, the edge at which material grows.
 */
public final class FittingRenderer {
    private FittingRenderer() {}

    private static final Matrix4f M = new Matrix4f();
    private static final Vector3f A = new Vector3f(), V = new Vector3f(), W = new Vector3f(), DOCK = new Vector3f();
    private static final Quaternionf Q = new Quaternionf();
    private static final Choreography.Place BEFORE = new Choreography.Place(), AFTER = new Choreography.Place();
    /** Ticks before the contact from which the level of detail stays what it is: nothing changes its parts in sight. */
    private static final float SETTLED = 17;

    private static final float[][] TONE = {{0.72F, 0.88F, 1F}, {0.32F, 1F, 0.48F}, {0.56F, 0.84F, 1F}, {1F, 0.74F, 0.34F}};

    /** The colour of the light of a piece, each 0..1. */
    public static float[] tone(Route route, ItemStack stack) {
        int rgb = SuitGlowLayer.accent(stack);
        if (rgb < 0 || route == Route.ECLIPSE) return TONE[route.ordinal()];
        return new float[]{(rgb >> 16 & 255) / 255F, (rgb >> 8 & 255) / 255F, (rgb & 255) / 255F};
    }

    /** False: this item has no parts, or nobody is there to wear it. */
    public static boolean draw(ArmoryPieceEntity e, float partial, PoseStack pose, MultiBufferSource buffers, int light, Vec3 origin) {
        ItemStack stack = e.item();
        if (!(stack.getItem() instanceof ArmorItem armor) || armor.getEquipmentSlot() != e.piece().slot) return false;
        Minecraft mc = Minecraft.getInstance();
        Entity target = e.target();
        LivingEntity wearer = target instanceof LivingEntity l ? l : mc.player;
        if (wearer == null) return false;
        Fitting f = Fittings.of(e);
        float since = e.since(partial);
        if (!f.ready(wearer, detail(e, f, partial))) return false;
        boolean back = e.isReturn();
        boolean worn = !back && f.closing(wearer);
        if (e.isSeated() && !worn && since > 4) return true;      // taken off again before it was whole
        if (!back && since >= f.way.schedule.last && worn) return true;
        Vec3 feet = target != null ? target.getPosition(partial) : e.start();
        Body b = stand(e, f, target, feet, partial);
        Bay bay = e.bay();
        if (target != null && (bay != null || since > -Choreography.PARTING)) light = mc.getEntityRenderDispatcher().getPackedLightCoords(target, partial);

        int n = f.places.length;
        float ticks = bay != null ? e.duration() : 13 * Math.max(0.5F, f.way.schedule.scale) + 5, age = e.age(partial);
        for (int i = 0; i < n; i++) {
            if (back) f.way.leaving(i, age, ticks, b, f.places[i]);
            else f.way.at(i, since, b, f.places[i]);
            if (worn && f.places[i].home && (f.baked != null || f.worn != null)) f.places[i].there = false;      // the armour layer has it
        }
        boolean own = f.hidden = wearer == mc.player && mc.options.getCameraType().isFirstPerson() && mc.getCameraEntity() == wearer;
        if (own) {      // what passes right before the eye would only be a wall
            Vec3 eye = mc.gameRenderer.getMainCamera().getPosition().subtract(feet);
            for (Choreography.Place p : f.places) {
                float d = p.pos.distanceSquared((float) eye.x, (float) eye.y, (float) eye.z);
                if (d < 0.09F || p.home || d < 0.4F && !back && since > -2) p.there = false;
            }
        }

        MultiBufferSource fx = buffers;      // what shines goes past the lamps of the room
        if (bay != null && mc.level != null) buffers = RoomLight.in(mc.level, bay.feet(), RoomLight.share(e, partial), buffers);
        pose.pushPose();
        pose.translate(feet.x - origin.x, feet.y - origin.y, feet.z - origin.z);
        Map<String, float[][]> faces = f.faces();
        boolean innerLayer = e.piece().slot == EquipmentSlot.LEGS;
        ArmorMaterial material = armor.getMaterial().value();
        IClientItemExtensions ext = IClientItemExtensions.of(stack);
        int fallback = ext.getDefaultDyeColor(stack);
        Arms.Suit suit = suit(f);
        if (suit != null) {      // 0.1.11.469
            SuitPalette dye = SuitPalette.of(stack);
            bodies(f, faces, pose, buffers.getBuffer(RenderType.armorCutoutNoCull(Shells.skin(suit))), light, dye == null ? -1 : 0xFF000000 | dye.primary());
        } else if (f.worn != null) bodies(f, faces, pose, buffers.getBuffer(RenderType.armorCutoutNoCull(Shells.skin(f.worn.file))), light, -1);
        else for (int i = 0; i < material.layers().size(); i++) {
            ArmorMaterial.Layer layer = material.layers().get(i);
            int color = ext.getArmorLayerTintColor(stack, wearer, layer, i, fallback);
            if (color == 0) continue;
            ResourceLocation texture = ClientHooks.getArmorTexture(wearer, stack, layer, innerLayer, e.piece().slot);
            bodies(f, faces, pose, buffers.getBuffer(RenderType.armorCutoutNoCull(texture)), light, color);
        }
        ArmorTrim trim = f.baked == null && f.worn == null ? stack.get(DataComponents.TRIM) : null;      // 0.1.11.467: it was not there before the armour was whole
        if (trim != null) {
            var sprite = mc.getModelManager().getAtlas(Sheets.ARMOR_TRIMS_SHEET).getSprite(innerLayer ? trim.innerTexture(armor.getMaterial()) : trim.outerTexture(armor.getMaterial()));
            bodies(f, faces, pose, sprite.wrap(buffers.getBuffer(Sheets.armorTrimsSheet(trim.pattern().value().decal()))), light, -1);
        }
        if (stack.hasFoil()) bodies(f, faces, pose, buffers.getBuffer(f.baked != null || f.worn != null ? SiRenderTypes.SUIT_ARMOR_GLINT : RenderType.armorEntityGlint()), light, -1);
        if (!IrisCompat.isShadowPass()) {
            float[] tone = tone(f.way.plan.route(), stack);
            lamps(f, stack, pose, fx, tone, back, since);
            if (FcsClientConfig.motionFx()) {
                edges(f, faces, pose, fx, tone);
                if (!back && FxBudget.tier(feet) == FxLodRules.NEAR) forces(f, b, since, pose, fx, tone, feet);
            }
        }
        pose.popPose();
        return true;
    }

    /** 0.1.11.470 (BASTION): the places round the wearer that are kept free for the parts that come, as crosses in the colour of the suit. {@code ink}: from any origin near by. */
    public static void stations(ArmoryPieceEntity e, float partial, Ink ink) {
        Fitting f = Fittings.of(e);
        Entity target = e.target();
        if (f.way == null || target == null || e.isReturn()) return;
        Vec3 feet = target.getPosition(partial), eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        Body b = stand(e, f, target, feet, partial);
        float[] tone = tone(f.way.plan.route(), e.item());
        int colour = (int) (tone[0] * 255) << 16 | (int) (tone[1] * 255) << 8 | (int) (tone[2] * 255);
        float since = e.since(partial);
        for (Assembly.Part p : f.way.assembly.parts) {
            float k = f.way.station(p.index, since, b, A);
            if (k <= 0) continue;
            A.add((float) (feet.x - ink.ox), (float) (feet.y - ink.oy), (float) (feet.z - ink.oz));
            if (A.distanceSquared((float) (eye.x - ink.ox), (float) (eye.y - ink.oy), (float) (eye.z - ink.oz)) > .2F) ink.cross(A, .035F + .012F * p.weight, .85F * k, 1.4F, colour);
        }
    }

    private static int detail(ArmoryPieceEntity e, Fitting f, float partial) {
        if (f.way != null && (e.isReturn() || e.bay() != null || e.since(partial) > -SETTLED)) return f.detail();
        return 2 - FxBudget.tier(e.target() == null ? e.position() : e.target().position());
    }

    /** The body of the wearer, with the piece as a whole beside it. */
    private static Body stand(ArmoryPieceEntity e, Fitting f, Entity target, Vec3 feet, float partial) {
        Bay bay = e.bay();
        if (bay != null) {      // 0.1.11.470: the piece as a whole stays where it hangs, and its parts come from there
            Body b = target != null ? Bodies.of(target, partial) : f.alone.standing(0);
            b.bundle.set((float) (bay.feet().x - feet.x), (float) (bay.feet().y - feet.y), (float) (bay.feet().z - feet.z));
            b.bundleTurn.rotationY(e.plan().bay());
            return b;
        }
        float age = e.age(partial), since = e.since(partial);
        boolean back = e.isReturn();
        int piece = e.piece().ordinal(), flight = e.duration();
        ArmoryFlight.Way way = e.way();
        // flightPosition asks for the body too, and there is only one of it: first the places, then the body
        boolean plain = !back && way == null && age > 0;
        Vec3 at = plain ? null : e.flightPosition(since > 0 && !back ? partial - since - 0.01F : partial);
        Vec3 speed = plain ? null : e.flightPosition(partial + 0.5F).subtract(e.flightPosition(partial - 0.5F));
        Body b = target != null ? Bodies.of(target, partial) : f.alone.standing(0);
        if (plain) {
            float fly = Course.fly(flight, e.plan().settle());
            Course.bundle(e.plan(), piece, b, A.set((float) (e.start().x - feet.x), (float) (e.start().y - feet.y), (float) (e.start().z - feet.z)), fly, age / fly, b.bundle, b.bundleTurn);
            return b;
        }
        b.bundle.set((float) (at.x - feet.x), (float) (at.y - feet.y), (float) (at.z - feet.z));
        V.set((float) speed.x, (float) speed.y, (float) speed.z);
        if (back) {
            Course.turn(e.plan(), piece, b, V, 0.3F, b.bundleTurn);
            Q.set(b.stage);
            b.bundleTurn.set(Q.slerp(b.bundleTurn, Curve.glide(age, 4, ArmoryFlight.PURGE_TICKS + 6)));
            if (way != null) b.bundleTurn.slerp(bay(way), (float) ArmoryFlight.ease((20 - flight + age) / 12));
        } else if (age <= 0) b.bundleTurn.set(way != null ? bay(way) : b.stage);
        else {
            Course.turn(e.plan(), piece, b, V, Math.min(1, age / Course.fly(flight, e.plan().settle())), b.bundleTurn);
            Q.set(bay(way));
            b.bundleTurn.set(Q.slerp(b.bundleTurn, Curve.glide(age, 1, 9)));
        }
        return b;
    }

    private static final Quaternionf BAY = new Quaternionf();

    /** The way the suit in the bay looks. */
    private static Quaternionf bay(ArmoryFlight.Way way) { return BAY.rotationY((float) Math.atan2(way.ahead().x, way.ahead().z)); }

    /** The parts that are on their way, solid. */
    private static void bodies(Fitting f, Map<String, float[][]> faces, PoseStack pose, VertexConsumer vc, int light, int color) {
        for (Assembly.Part p : f.way.assembly.parts) {
            Choreography.Place at = f.places[p.index];
            if (!at.there || at.spread > 0.001F && !at.home) continue;
            float[][] mine = own(f, faces, p);
            if (mine.length == 0) continue;
            if (at.open > 0.002F) {
                float[][][] half = PartMesh.halves(mine, p.middle[2]);
                for (int s = 0; s < 2; s++) {
                    pose.pushPose();
                    opened(pose, at, p, s == 0 ? at.open : -at.open);
                    for (float[] q : half[s]) PartMesh.face(pose.last(), vc, q, light, OverlayTexture.NO_OVERLAY, color);
                    pose.popPose();
                }
                continue;
            }
            pose.pushPose();
            pose.mulPose(at.matrix(p, M));
            if (at.front == Float.POSITIVE_INFINITY) for (float[] q : mine) PartMesh.face(pose.last(), vc, q, light, OverlayTexture.NO_OVERLAY, color);
            else for (float[] q : mine) PartMesh.grown(pose.last(), vc, q, at.source, at.front, light, OverlayTexture.NO_OVERLAY, color, null, null);
            pose.popPose();
        }
        // units and cores that belong to no part ride on the heaviest one; the worn layer has them only when the whole piece is shut
        for (var mesh : faces.entrySet()) {
            float[][] spare = mesh.getValue().length == 0 ? PartMesh.NONE : PartMesh.split(mesh.getValue(), f.way.assembly)[f.places.length];
            Assembly.Part p = spare.length == 0 ? null : PartMesh.heaviest(f.way.assembly, mesh.getKey());
            if (p == null || f.hidden || !f.places[p.index].there && !f.places[p.index].home) continue;
            pose.pushPose();
            opened(pose, f.places[p.index], p, 0);
            for (float[] q : spare) PartMesh.face(pose.last(), vc, q, light, OverlayTexture.NO_OVERLAY, color);
            pose.popPose();
        }
    }

    private static void opened(PoseStack pose, Choreography.Place at, Assembly.Part p, float by) {
        W.set(0, 0, by);
        at.turn.transform(W);
        pose.translate(W.x, W.y, W.z);
        pose.mulPose(at.matrix(p, M));
    }

    private static float[][] own(Fitting f, Map<String, float[][]> faces, Assembly.Part p) {
        float[][] all = faces.get(p.mesh);
        return all == null || all.length == 0 ? PartMesh.NONE : PartMesh.split(all, f.way.assembly)[p.index];
    }

    /** The lamps of a part: asleep on the way, waking as it goes home. */
    private static void lamps(Fitting f, ItemStack stack, PoseStack pose, MultiBufferSource buffers, float[] tone, boolean back, float since) {
        Arms.Suit suit = suit(f);
        if (suit == null || !FcsClientConfig.suitGlow() || SuitGlowLayer.charge(stack) <= 0) return;
        Map<String, float[][]> lit = Shells.lamps(suit, f.piece.piece().slot);
        VertexConsumer vc = buffers.getBuffer(Shells.light(suit));
        float strength = FcsClientConfig.suitGlowStrength();
        for (Assembly.Part p : f.way.assembly.parts) {
            Choreography.Place at = f.places[p.index];
            if (!at.there || at.front != Float.POSITIVE_INFINITY || at.spread > 0.001F && !at.home) continue;
            float k = strength * Mth.clamp((back ? 0.45F : 0.28F + 0.3F * Curve.glide(since, f.way.schedule.stand[p.index], f.way.schedule.lock[p.index])) + 0.9F * Math.max(0, at.blow), 0, 1);
            int color = 0xFF000000 | (int) (tone[0] * k * 255) << 16 | (int) (tone[1] * k * 255) << 8 | (int) (tone[2] * k * 255);
            float[][] all = lit.get(p.mesh);
            if (all == null) continue;
            float[][] mine = PartMesh.split(all, f.way.assembly)[p.index];
            if (mine.length == 0) continue;
            float[][][] half = at.open > 0.002F ? PartMesh.halves(mine, p.middle[2]) : null;
            for (int s = 0; s < (half == null ? 1 : 2); s++) {
                pose.pushPose();
                opened(pose, at, p, half == null ? 0 : s == 0 ? at.open : -at.open);
                for (float[] q : half == null ? mine : half[s]) PartMesh.face(pose.last(), vc, q, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, color);
                pose.popPose();
            }
        }
    }

    /** Which of the three suits this piece belongs to; null: none. */
    @Nullable
    private static Arms.Suit suit(Fitting f) { return f.baked == null ? null : f.baked.suit(f.eclipse()); }

    private static final float[] SIDES = {1, -0.55F, 0.3F, -1};

    /** The edge at which material grows, and the phases of a part that is not one body yet. */
    private static void edges(Fitting f, Map<String, float[][]> faces, PoseStack pose, MultiBufferSource buffers, float[] tone) {
        VertexConsumer vc = FieldGlow.of(buffers);
        float quiet = f.way.plan.route() == Route.NANO ? 1 : 0.3F;
        for (Assembly.Part p : f.way.assembly.parts) {
            Choreography.Place at = f.places[p.index];
            if (!at.there) continue;
            boolean grows = at.front != Float.POSITIVE_INFINITY, phases = at.spread > 0.001F && !at.home;
            if (!grows && !phases) continue;
            float[][] mine = own(f, faces, p);
            if (grows) {
                pose.pushPose();
                pose.mulPose(at.matrix(p, M));
                float[] edge = {tone[0] * quiet, tone[1] * quiet, tone[2] * quiet};
                for (float[] q : mine) PartMesh.grown(pose.last(), null, q, at.source, at.front, 0, 0, 0, vc, edge);
                pose.popPose();
                continue;
            }
            float k = (0.05F + 0.1F * (1 - Curve.span(at.spread, 0, 0.6F))) * Curve.span(0.86F - at.spread, 0, 0.2F);
            for (float side : SIDES) {
                pose.pushPose();
                pose.translate(at.axis.x * side * at.spread, at.axis.y * side * at.spread, at.axis.z * side * at.spread);
                pose.mulPose(at.matrix(p, M));
                for (float[] q : mine) for (int c = 0; c < 20; c += 5) vc.addVertex(pose.last(), q[c] / 16, q[c + 1] / 16, q[c + 2] / 16).setColor(tone[0], tone[1], tone[2], k);
                pose.popPose();
            }
        }
    }

    /** What moves the parts, and what is left of the blow when one is home. Blocks round the feet. */
    private static void forces(Fitting f, Body b, float t, PoseStack pose, MultiBufferSource buffers, float[] tone, Vec3 feet) {
        Route route = f.way.plan.route();
        if (route == Route.ECLIPSE) return;      // it is let go of, and falls where it belongs: nothing pushes
        VertexConsumer vc = FieldGlow.of(buffers);
        Matrix4f m = pose.last().pose();
        Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(feet);
        var s = f.way.schedule;
        for (Assembly.Part p : f.way.assembly.parts) {
            int i = p.index;
            Choreography.Place at = f.places[i];
            if (f.way.grows(p) || p.kind == Assembly.Kind.LINING) continue;
            if (at.home || t >= s.lock[i]) {
                float after = t - s.lock[i];
                if (after < 7 && p.kind != Assembly.Kind.LINING) strike(f, p, b, after, vc, m, cam, tone, route);
                continue;
            }
            if (!at.there || at.spread > 0.001F) continue;
            if (!f.way.plan.formation().docked() && (route == Route.NANO || route == Route.CARRIER) && (p.weight >= 2 || p.kind == Assembly.Kind.FRAME) && t > s.leave[i]) {
                float dt = 0.6F;
                f.way.at(i, t - dt, b, BEFORE);
                f.way.at(i, t + dt, b, AFTER);
                // what it is pushed with: the change of its speed, and a little for the air and its weight
                V.set(BEFORE.pos).add(AFTER.pos).sub(at.pos).sub(at.pos).mul(1.6F / (dt * dt)).add(0, 0.05F, 0);
                W.set(AFTER.pos).sub(BEFORE.pos).mul(0.5F / dt);
                V.fma(0.03F, W);
                float force = V.length();
                if (force < 0.03F) continue;
                V.mul(-1 / force);
                float len = Math.min(0.9F, 0.12F + force * 1.5F), wide = 0.05F + 0.02F * p.weight, flicker = 0.8F + 0.2F * Mth.sin(t * 9 + i * 2.1F);
                beam(vc, m, cam, at.pos, V, 0.05F, len, wide, wide * 0.3F, tone[0], tone[1], tone[2], 0.45F * flicker, 0);
                beam(vc, m, cam, at.pos, V, 0.04F, len * 0.5F, wide * 0.25F, 0.004F, 1, 1, 1, 0.65F, 0);
            } else if (route == Route.QUANTUM && t > s.swing[i]) {      // the constraint: a hairline to where it belongs, tighter as it closes
                float q = Curve.span(t, s.swing[i], s.lock[i]);
                b.of(p).transformPosition(p.middle[0] / 16, p.middle[1] / 16, p.middle[2] / 16, DOCK);
                float d = DOCK.distance(at.pos);
                if (d < 0.12F) continue;
                V.set(DOCK).sub(at.pos).div(d);
                beam(vc, m, cam, at.pos, V, 0, d, 0.0045F + 0.004F * q, 0.0045F + 0.004F * q, tone[0], tone[1], tone[2], 0.45F * q * q, 0.6F * q * q);
            }
        }
    }

    private static void beam(VertexConsumer vc, Matrix4f m, Vec3 cam, Vector3f at, Vector3f dir, float from, float to, float wide0, float wide1, float r, float g, float b, float a0, float a1) {
        PieceFx.ribbon(vc, m, at.x + dir.x * from, at.y + dir.y * from, at.z + dir.z * from, at.x + dir.x * to, at.y + dir.y * to, at.z + dir.z * to, cam, wide0, wide1, r, g, b, a0, a1);
    }

    /** Home: light runs round the joint it was driven into, and metal that met metal throws a few sparks. */
    private static void strike(Fitting f, Assembly.Part p, Body b, float after, VertexConsumer vc, Matrix4f m, Vec3 cam, float[] tone, Route route) {
        float k = (float) Math.exp(-after * 0.75F);
        if (k < 0.03F) return;
        int n = p.axis[0] != 0 ? 0 : p.axis[2] != 0 ? 2 : 1, u = n == 0 ? 1 : 0, v = n == 2 ? 1 : 2;
        float face = p.ring ? 0 : -p.axis[n] * p.reach[n] * 0.6F, r = Curve.mix(tone[0], 1, k), g = Curve.mix(tone[1], 1, k), c = Curve.mix(tone[2], 1, k), wide = 0.006F + 0.003F * p.weight * k;
        Vector3f[] ring = new Vector3f[4];
        for (int i = 0; i < 4; i++) {
            float[] at = p.middle.clone();
            at[u] += (i == 0 || i == 3 ? -1 : 1) * (p.reach[u] + 0.1F);
            at[v] += (i < 2 ? -1 : 1) * (p.reach[v] + 0.1F);
            at[n] += face;
            ring[i] = b.of(p).transformPosition(at[0] / 16, at[1] / 16, at[2] / 16, new Vector3f());
        }
        for (int i = 0; i < 4; i++) {
            Vector3f x = ring[i], y = ring[(i + 1) & 3];
            PieceFx.ribbon(vc, m, x.x, x.y, x.z, y.x, y.y, y.z, cam, wide, wide, r, g, c, 0.8F * k, 0.8F * k);
        }
        if (route != Route.CARRIER || p.weight < 2) return;
        b.of(p).transformPosition(p.middle[0] / 16, p.middle[1] / 16, p.middle[2] / 16, DOCK);
        for (int i = 0; i < 2 * p.weight; i++) {
            V.set(f.way.plan.pick(900 + p.index * 16 + i * 3) - 0.5F, f.way.plan.pick(901 + p.index * 16 + i * 3) - 0.35F, f.way.plan.pick(902 + p.index * 16 + i * 3) - 0.5F).normalize(0.07F + 0.03F * (i & 1));
            float x = DOCK.x + V.x * (after * 1.6F + 2), y = DOCK.y + V.y * (after * 1.6F + 2) - 0.012F * after * after, z = DOCK.z + V.z * (after * 1.6F + 2);
            PieceFx.ribbon(vc, m, x, y, z, x - V.x * 0.7F, y - V.y * 0.7F + 0.014F * after, z - V.z * 0.7F, cam, 0.006F, 0.002F, 1, 0.8F, 0.5F, 0.85F * (1 - after / 7), 0);
        }
    }
}
