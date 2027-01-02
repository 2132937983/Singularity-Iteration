// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.bastion;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.advent.Berth;
import com.miophas.singularity_iteration.common.advent.Curve;
import com.miophas.singularity_iteration.common.advent.Formation;
import com.miophas.singularity_iteration.common.armory.ArmorShowcaseBlockEntity;
import com.miophas.singularity_iteration.common.armory.ArmoryPiece;
import com.miophas.singularity_iteration.common.armory.ArmoryPieceEntity;
import com.miophas.singularity_iteration.common.armory.Bay;
import com.miophas.singularity_iteration.common.armory.CradleBlock;
import com.miophas.singularity_iteration.common.armory.mio_icif_armory;
import com.miophas.singularity_iteration.common.bastion.build.Kit;
import com.miophas.singularity_iteration.common.bastion.view.Drum;
import com.miophas.singularity_iteration.common.bastion.view.Ink;
import com.miophas.singularity_iteration.common.client.advent.Fitting;
import com.miophas.singularity_iteration.common.client.advent.FittingRenderer;
import com.miophas.singularity_iteration.common.client.advent.Fittings;
import com.miophas.singularity_iteration.common.client.armory.ArmoryRenderer;
import com.miophas.singularity_iteration.common.client.render.WorldFxEvent;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * 0.1.11.470 (BASTION): what the lattice shows at a bay. While a suit goes on: the places that are kept free for its parts, or the eight corners round who stands in the ring, and how many
 * parts are home. When one looks at a bay: the corners round what hangs there, whose name it has, and what a click does now.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
final class BerthMarks {
    private BerthMarks() { }

    private static final double FAR = 24;
    private static final float CLOSE_MS = 180;
    private static Vec3 looked = Vec3.ZERO;
    private static long since;

    @SubscribeEvent
    static void draw(WorldFxEvent event) {
        LatticeView view = FcsClientConfig.latticeView();
        Minecraft mc = Minecraft.getInstance();
        if (view == LatticeView.OFF || mc.level == null || mc.player == null || mc.options.hideGui) return;
        Camera camera = event.getCamera();
        Vec3 eye = camera.getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Ink ink = new Ink(Math.floor(eye.x), Math.floor(eye.y), Math.floor(eye.z));
        List<LatticePainter.Tag> tags = new ArrayList<>();
        Entity last = null;
        ArmoryPieceEntity busy = null;
        for (ArmoryPieceEntity e : ArmoryRenderer.pieces(mc.level)) {
            Entity who = e.target();
            if (e.bay() == null || e.isRemoved() || e.isReturn() || who == null || who.distanceToSqr(eye) > FAR * FAR) continue;
            if (who == mc.player && e.age(0) < e.duration()) busy = e;
            FittingRenderer.stations(e, partial, ink);
            if (who == last) continue;
            last = who;
            suit(e, who, partial, ink, tags, who == mc.player && mc.options.getCameraType().isFirstPerson());
        }
        if (view == LatticeView.ALL) look(mc, busy, ink, tags);
        LatticePainter.paint(ink, tags, event.getPoseStack(), mc.renderBuffers().bufferSource(), camera);
    }

    private static Vector3f at(Ink ink, Vec3 p, double up) { return new Vector3f((float) (p.x - ink.ox), (float) (p.y + up - ink.oy), (float) (p.z - ink.oz)); }

    /** For the whole suit, once. */
    private static void suit(ArmoryPieceEntity first, Entity who, float partial, Ink ink, List<LatticePainter.Tag> tags, boolean self) {
        Vec3 feet = who.getPosition(partial);
        float age = first.age(partial), pace = Berth.pace(first.plan().tempo());
        if (first.plan().formation() == Formation.RING) {      // it says where one should stand still
            float k = Math.min(Curve.span(age, 0, 3), 1 - Curve.span(age, 24 * pace, 30 * pace));
            Matrix4f m = new Matrix4f().translate(at(ink, feet, 0)).rotateY((float) Math.toRadians(45 * first.bay().turn()));
            ink.corners(m, new Vector3f(-.55F, .03F, -.55F), new Vector3f(.55F, 2.05F, .55F), k, age / 7, .28F, 2, Ink.WHITE);
        }
        if (self) return;      // one does not read beside one's own ear; the head-up display says it
        int home = 0, all = 0;
        boolean done = true;
        for (ArmoryPieceEntity e : ArmoryRenderer.pieces(who.level())) {
            if (e.bay() == null || e.isRemoved() || e.isReturn() || e.target() != who) continue;
            Fitting f = Fittings.of(e);
            if (f.way() == null) continue;
            int n = f.way().assembly.parts.size();
            all += n;
            home += Math.round(f.share(partial) * n);
            done &= f.left(partial) <= 0;
        }
        if (all > 0 && !done) tags.add(new LatticePainter.Tag(at(ink, feet, 1.5), first.item().getHoverName(), Component.translatable("lattice.mio_icif.parts", home, all), List.of(), Curve.span(age, 3, 8), 1, false));
    }

    private static void look(Minecraft mc, ArmoryPieceEntity busy, Ink ink, List<LatticePainter.Tag> tags) {
        ArmorShowcaseBlockEntity store = mc.hitResult instanceof BlockHitResult hit ? CradleBlock.store(mc.level, hit.getBlockPos()) : null;
        Bay bay = store == null ? null : store.bay();
        if (bay == null) { looked = Vec3.ZERO; return; }
        long now = Util.getMillis();
        if (!bay.feet().equals(looked)) { looked = bay.feet(); since = now; }
        float k = (now - since) / CLOSE_MS;
        if (store.isDrum() && drum(mc, store, bay, mc.hitResult.getLocation(), ink, tags, k)) return;
        ItemStack held = mc.player.getMainHandItem(), shown = ItemStack.EMPTY;
        for (ArmoryPiece p : new ArmoryPiece[]{ArmoryPiece.CHEST, ArmoryPiece.HEAD, ArmoryPiece.LEGS, ArmoryPiece.FEET, ArmoryPiece.MAINHAND, ArmoryPiece.OFFHAND}) if (shown.isEmpty()) shown = store.display().get(p.column());
        boolean out = busy != null && busy.bay().feet().distanceToSqr(bay.feet()) < .01;
        String does = held.isEmpty() || store.isDrum() && store.takes(held) ? out ? "stop" : !shown.isEmpty() ? "on" : mc.player.getInventory().armor.stream().allMatch(ItemStack::isEmpty) ? "empty" : "off" : store.takes(held) ? "put" : null;
        if (!shown.isEmpty()) corners(ink, bay.feet(), bay.yaw(), k);
        Component title = !store.label().isEmpty() ? Component.literal(store.label()) : shown.isEmpty() ? store.getBlockState().getBlock().getName() : shown.getHoverName();
        tag(mc, ink, tags, bay.feet(), title, does == null ? Component.empty() : Component.translatable("lattice.mio_icif.cradle." + does), k);
    }

    /** A magazine: what one points at is not the suit at the front. False: it is that one. */
    private static boolean drum(Minecraft mc, ArmorShowcaseBlockEntity store, Bay bay, Vec3 hit, Ink ink, List<LatticePainter.Tag> tags, float k) {
        long now = mc.level.getGameTime();
        if (store.drumTurns(now)) return true;      // one sees what it does
        if (store.link() == null) {
            tag(mc, ink, tags, bay.feet(), store.getBlockState().getBlock().getName(), Component.translatable("lattice.mio_icif.magazine.link"), k);
            return true;
        }
        int i = store.drumPick(mc.player.getEyePosition(), hit);
        if (i == store.linkedSuit() || !(mc.level.getBlockEntity(store.link().pos()) instanceof mio_icif_armory armory)) return false;
        float yaw = bay.yaw() - Drum.yaw(i, store.linkedSuit());
        double a = Math.toRadians(-yaw);
        Vec3 feet = bay.feet().add((Math.sin(a) - bay.x()) * Kit.DRUM, 0, (Math.cos(a) - bay.z()) * Kit.DRUM);
        corners(ink, feet, yaw, k);
        tag(mc, ink, tags, feet, Component.literal(armory.setName(i)), Component.translatable("lattice.mio_icif.magazine.turn"), k);
        return true;
    }

    private static void corners(Ink ink, Vec3 feet, float yaw, float k) {
        Matrix4f m = new Matrix4f().translate(at(ink, feet, 0)).rotateY((float) Math.toRadians(-yaw));
        ink.corners(m, new Vector3f(-.52F, 0, -.34F), new Vector3f(.52F, 1.95F, .34F), Math.min(1, k), k, .25F, 2, Ink.WHITE);
    }

    /** Words to the right of a suit, as somebody sees it who looks at it. */
    private static void tag(Minecraft mc, Ink ink, List<LatticePainter.Tag> tags, Vec3 feet, Component title, Component does, float k) {
        Vec3 side = mc.player.position().subtract(feet).multiply(1, 0, 1).normalize();
        tags.add(new LatticePainter.Tag(at(ink, feet.add(side.z * .52, 0, -side.x * .52), 1.5), title, does, List.of(), Math.min(1, k), 1, false));
    }
}
