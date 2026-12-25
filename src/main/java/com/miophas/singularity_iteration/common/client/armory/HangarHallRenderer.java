// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.armory.ArmoryFlight;
import com.miophas.singularity_iteration.common.armory.ArmoryHangarBayBlock;
import com.miophas.singularity_iteration.common.armory.ArmoryHangarBlockEntity;
import com.miophas.singularity_iteration.common.armory.ArmoryMaintenance;
import com.miophas.singularity_iteration.common.armory.ArmoryPiece;
import com.miophas.singularity_iteration.common.armory.ArmoryPieceEntity;
import com.miophas.singularity_iteration.common.armory.HangarHall;
import com.miophas.singularity_iteration.common.armory.HangarMotion;
import com.miophas.singularity_iteration.common.armory.HangarMotion.Work;
import com.miophas.singularity_iteration.common.armory.HangarRules;
import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.armory.WingmanService;
import com.miophas.singularity_iteration.common.armory.mio_icif_armory;
import com.miophas.singularity_iteration.common.client.render.FxBudget;
import com.miophas.singularity_iteration.common.client.render.FxLodRules;
import com.miophas.singularity_iteration.common.client.render.IrisCompat;
import com.miophas.singularity_iteration.common.client.render.MinerRigRenderer;
import com.miophas.singularity_iteration.common.client.render.SiFxBuffers;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.client.suit.SuitShell;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.Arrays;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Rotations;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

/**
 * 0.1.11.445: what moves in the full-size hall: the suits in their bays, the two phase heads beside each, the light in the grooves,
 * between the heads and in the ring, and one line of text under the crown of the bay the player looks at. The frame itself is
 * plain blocks. What is shown comes from the blocks, the Armory and the entities on their way ({@link HangarMotion.Cue}), read once
 * a tick; the server sends nothing for it. A hall nobody looks at costs nothing, and one in which nothing happens draws only its
 * suits and heads.
 */
final class HangarHallRenderer {
    static final ModelResourceLocation HEAD = part("phase_head"), GLOW = part("phase_glow");
    /** How far off suits, light and text are drawn (blocks). */
    static final double SUITS = 48, LIGHT = 40, TEXT = 8;
    /** The players' own size. */
    private static final float SUIT = 0.9375F;
    /** The inner face of a head from the middle of the suit; the middle of the suit from the middle of the cell (tools/hangar/hall.py HEAD_X, SUIT_Z). */
    private static final float HEAD_X = 10F / 16F, SUIT_Z = -5F / 16F;

    private static ModelResourceLocation part(String name) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath("mio_icif", "block/producer/armory/hall/" + name));
    }

    /** One hall as it is drawn. A turned hall is another one. */
    private static final class Hall {
        final Direction facing;
        final long base;
        final HangarMotion.Bay[] bay = new HangarMotion.Bay[HangarHall.BAYS];
        final HangarMotion.Cue[] cue = new HangarMotion.Cue[HangarHall.BAYS];
        final HangarMotion.Ring ring = new HangarMotion.Ring();
        final ArmorStand[] suit = new ArmorStand[HangarHall.BAYS];
        final Vec3[] stand = new Vec3[HangarHall.BAYS];
        final BlockPos[] lamp = new BlockPos[HangarHall.BAYS], front = new BlockPos[HangarHall.BAYS];
        final int[] light = new int[HangarHall.BAYS];
        /** By bay and ordinal of the piece: what hangs there, what the stand wears; and which pieces are on their way home. */
        final ItemStack[][] hung = new ItemStack[HangarHall.BAYS][ArmoryPiece.VALUES.length], worn = new ItemStack[HangarHall.BAYS][ArmoryPiece.VALUES.length];
        final int[] away = new int[HangarHall.BAYS];
        /** How far the text of a bay has come up. */
        final float[] text = new float[HangarHall.BAYS];
        long tick = Long.MIN_VALUE;
        float last;
        int lamps = -1;
        boolean hold;
        float from, shift, wake = Float.NEGATIVE_INFINITY;

        Hall(ArmoryHangarBlockEntity hangar, long now) {
            facing = hangar.facing();
            base = now;
            BlockPos pad = hangar.getBlockPos();
            for (int i = 0; i < HangarHall.BAYS; i++) {
                bay[i] = new HangarMotion.Bay();
                cue[i] = new HangarMotion.Cue();
                stand[i] = hangar.standPoint(i);
                lamp[i] = HangarRules.cellPos(pad, HangarHall.BAY_CELLS.get(i * 3 + 2), facing);
                double yaw = Math.toRadians(hangar.standYaw(i));
                front[i] = BlockPos.containing(stand[i].x - Math.sin(yaw) * 0.8, stand[i].y + 1.2, stand[i].z + Math.cos(yaw) * 0.8);
                Arrays.fill(hung[i], ItemStack.EMPTY);
                Arrays.fill(worn[i], ItemStack.EMPTY);
            }
        }
    }

    /** Writes the light into the buffer of the frame. */
    private static final class Pen implements HangarLight.Sink {
        Matrix4f m;
        VertexConsumer vc;

        @Override
        public void at(double x, double y, double z, float r, float g, float b, float a) { vc.addVertex(m, (float) x, (float) y, (float) z).setColor(r, g, b, Math.min(1F, a)); }
    }

    /** Not for longer than the world on the screen: the suits in a hall hold on to it. */
    private static final Map<ArmoryHangarBlockEntity, Hall> HALLS = ClientState.perReload(ClientState.perLevel(new WeakHashMap<>()));
    private final Supplier<ArmorShowcaseRenderer.MannequinRenderer> suits;
    private final Pen pen = new Pen();
    private final HangarLight lights = new HangarLight(pen);
    private final float[] rgb = new float[3], line = new float[3];

    HangarHallRenderer(Supplier<ArmorShowcaseRenderer.MannequinRenderer> suits) { this.suits = suits; }

    static AABB bounds(BlockPos p) { return new AABB(p.getX() - 4.2, p.getY(), p.getZ() - 4.2, p.getX() + 5.2, p.getY() + 6.2, p.getZ() + 5.2); }

    void render(ArmoryHangarBlockEntity hangar, float partial, PoseStack pose, MultiBufferSource buffers) {
        Level level = hangar.getLevel();
        if (level == null || IrisCompat.isShadowPass()) return;      // the frame casts the shadows
        Minecraft mc = Minecraft.getInstance();
        long now = level.getGameTime();
        Hall h = HALLS.get(hangar);
        if (h == null || h.facing != hangar.facing()) HALLS.put(hangar, h = new Hall(hangar, now));
        mio_icif_armory armory = hangar.armoryPos() != null && level.getBlockEntity(hangar.armoryPos()) instanceof mio_icif_armory a ? a : null;
        float time = now - h.base + partial;      // counted from the first look: a float cannot carry the ticks of an old world
        if (h.tick != now) {
            h.tick = now;
            read(hangar, armory, level, mc, h, now - h.base);
        }
        float dt = Math.max(0F, Math.min(4F, time - h.last));
        h.last = time;

        BlockPos pos = hangar.getBlockPos();
        Vec3 camera = mc.gameRenderer.getMainCamera().getPosition(), middle = Vec3.atCenterOf(pos).add(0, 2, 0);
        double far = camera.distanceToSqr(middle);
        Frustum frustum = mc.levelRenderer.getFrustum();
        boolean near = far < LIGHT * LIGHT && FcsClientConfig.armoryFx();
        int looked = far < 12 * 12 ? looked(h, hangar.bays(), mc, camera) : -1;

        for (int i = 0; i < HangarHall.BAYS; i++) {
            if ((hangar.bays() >> i & 1) == 0) continue;
            h.bay[i].step(h.cue[i], time);
            h.text[i] = Math.max(0F, Math.min(1F, h.text[i] + (i == looked ? dt : -dt) / 5F));
            Vec3 at = h.stand[i];
            if (far > SUITS * SUITS || !frustum.isVisible(new AABB(at.x - 1, at.y - 0.3, at.z - 1, at.x + 1, at.y + 2.6, at.z + 1))) continue;
            suit(h, i, hangar, partial, pose, buffers, camera);
        }
        h.ring.step(h.hold || time - h.wake < 18F, h.from, h.shift, time);

        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-(h.facing.toYRot() + 180F)));
        for (int i = 0; i < HangarHall.BAYS; i++) if ((hangar.bays() >> i & 1) != 0) heads(h.bay[i], HangarHall.bay(i), h.light[i], pose, buffers);
        if (near) light(h, hangar.bays(), time, FxBudget.tier(middle), pose, buffers);
        for (int i = 0; i < HangarHall.BAYS; i++) if (h.text[i] > 0.1F) text(h, i, hangar, armory, pose, buffers);
        pose.popPose();
    }

    // ------------------------------------------------------------------ what goes on

    /** Once a tick: reads the lamps, the Armory and everything that is on its way out of a bay or into one. */
    private static void read(ArmoryHangarBlockEntity hangar, @Nullable mio_icif_armory armory, Level level, Minecraft mc, Hall h, float time) {
        int lamps = 0;
        int[] back = new int[HangarHall.BAYS];
        for (int i = 0; i < HangarHall.BAYS; i++) {
            HangarMotion.Cue cue = h.cue[i];
            BlockState state = level.getBlockState(h.lamp[i]);
            cue.power = state.getBlock() instanceof ArmoryHangarBayBlock && state.getValue(ArmoryHangarBayBlock.LIT);
            if (cue.power) lamps |= 1 << i;
            cue.launching = cue.returning = false;
            h.light[i] = LevelRenderer.getLightColor(level, h.front[i]);
            boolean shown = armory != null && (hangar.rackMask() >> i & 1) != 0;
            for (ArmoryPiece p : ArmoryPiece.VALUES) h.hung[i][p.ordinal()] = shown ? armory.shownPiece(i, p.column()) : ItemStack.EMPTY;
            cue.out = shown && (armory.shownDeployed() >> i & 1) != 0;
        }
        h.hold = false;
        for (ArmoryPieceEntity piece : ArmoryRenderer.pieces(level)) {
            ArmoryFlight.Way way = piece.way();
            if (way == null) continue;
            int i = bayAt(h, way.seat());
            if (i < 0) continue;
            int k = piece.piece().ordinal();
            float age = piece.age(0);
            if (piece.isReturn()) {
                float left = piece.duration() - age;
                if (left <= 0) continue;
                h.hung[i][k] = ItemStack.EMPTY;
                back[i] |= 1 << k;
                h.cue[i].returning |= left < 44F;
                if (way.through().y > 0.5 && left > ArmoryFlight.SEAT_TICKS && left < 34F) hold(h, i, 0.5F);
            } else {
                if (age < -ArmoryFlight.HATCH_TICKS) h.hung[i][k] = piece.item();      // it left the Armory, but it still hangs here
                else if (age < 1 - ArmoryFlight.HATCH_TICKS) h.bay[i].release(k, false, time);
                h.cue[i].launching |= age < 2F;
                if (way.through().y > 0.5 && age < 12F) hold(h, i, -0.6F);
            }
        }
        if (mc.player != null) for (WingmanEntity w : WingmanFx.near(mc)) {
            int i = w.passageBay();
            double dx = w.getX() - hangar.getBlockPos().getX() - 0.5, dy = w.getY() - hangar.getBlockPos().getY(), dz = w.getZ() - hangar.getBlockPos().getZ() - 0.5;
            if (i < 0 || dx * dx + dz * dz > 20 || dy < 0 || dy > 10) continue;
            if (w.passageHome()) h.cue[i].returning = true;
            else h.cue[i].launching = true;
            if (w.passageUp()) hold(h, i, w.passageHome() ? 0.5F : -0.6F);
        }
        for (int i = 0; i < HangarHall.BAYS; i++) {
            for (int k = 0; k < ArmoryPiece.VALUES.length; k++) if ((h.away[i] & ~back[i] & 1 << k) != 0 && !h.hung[i][k].isEmpty()) h.bay[i].release(k, true, time);
            h.away[i] = back[i];
            condition(h, i, armory, level.getGameTime());
        }
        // the hall is awake: once, when the last lamp has come on, the ring answers
        if (h.lamps >= 0 && lamps == hangar.bays() && h.lamps != lamps && lamps != 0) {
            h.wake = time;
            h.from = 0F;
            h.shift = 0F;
        }
        h.lamps = lamps;
    }

    private static void hold(Hall h, int bay, float shift) {
        if (!h.hold) {
            HangarHall.Bay b = HangarHall.bay(bay);
            h.from = (float) Math.toDegrees(Math.atan2(b.x(), -b.z()));
            h.shift = shift;
        }
        h.hold = true;
    }

    /** The bay in which a piece with its place at {@code seat} hangs, or -1: it belongs to another hall. */
    private static int bayAt(Hall h, Vec3 seat) {
        for (int i = 0; i < HangarHall.BAYS; i++) {
            double dx = seat.x - h.stand[i].x, dy = seat.y - h.stand[i].y, dz = seat.z - h.stand[i].z;
            if (dx * dx + dz * dz < 0.8 && dy > -0.5 && dy < 3) return i;
        }
        return -1;
    }

    private static void condition(Hall h, int i, @Nullable mio_icif_armory armory, long now) {
        HangarMotion.Cue cue = h.cue[i];
        cue.any = cue.charging = cue.starved = cue.installing = false;
        cue.worn = 0;
        cue.energy = 1F;
        if (armory == null) return;
        float energy = 0F;
        int cells = 0;
        ItemStack first = ItemStack.EMPTY;
        for (ArmoryPiece p : ArmoryPiece.VALUES) {
            ItemStack stack = h.hung[i][p.ordinal()];
            if (stack.isEmpty()) continue;
            cue.any = true;
            if (first.isEmpty() || p == ArmoryPiece.CHEST) first = stack;
            byte c = armory.shownCondition(i, p.column());
            if (HangarMotion.damage(c) > 0 || armory.repairLeft(i) > 0) cue.worn |= 1 << p.ordinal();
            float e = HangarMotion.energy(c);
            if (e < 0F) continue;
            energy += e;
            cells++;
            cue.charging |= e < 1F;
        }
        if (cells > 0) cue.energy = energy / cells;
        cue.starved = armory.shownMaintenance() >= ArmoryMaintenance.NEED_POWER;
        cue.installing = armory.installSet() == i && now >= armory.installTime() && now - armory.installTime() < HangarMotion.INSTALL_TICKS;
        if (cue.any) cue.tech = HangarMotion.Tech.of(BuiltInRegistries.ITEM.getKey(first.getItem()).getPath(), SuitShell.apexChest(h.hung[i][ArmoryPiece.CHEST.ordinal()]));
    }

    /** The bay whose suit the player looks at from near by, or -1. */
    private static int looked(Hall h, int bays, Minecraft mc, Vec3 camera) {
        Vec3 look = new Vec3(mc.gameRenderer.getMainCamera().getLookVector());
        int best = -1;
        double most = 0.90;
        for (int i = 0; i < HangarHall.BAYS; i++) {
            if ((bays >> i & 1) == 0) continue;
            Vec3 to = h.stand[i].add(0, 1.5, 0).subtract(camera);
            double d = to.length(), k = d > TEXT || d < 0.01 ? 0 : to.dot(look) / d;
            if (k > most) {
                most = k;
                best = i;
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ drawing

    private void suit(Hall h, int i, ArmoryHangarBlockEntity hangar, float partial, PoseStack pose, MultiBufferSource buffers, Vec3 camera) {
        boolean any = false;
        for (ItemStack s : h.hung[i]) any |= !s.isEmpty();
        if (!any || !FxBudget.allowStand(hangar.getBlockPos().hashCode() * 31 + i, h.stand[i])) return;
        ArmorStand stand = h.suit[i];
        float yaw = hangar.standYaw(i);
        if (stand == null) h.suit[i] = stand = stand(hangar.getLevel(), h.stand[i], yaw);
        for (ArmoryPiece p : ArmoryPiece.VALUES) {
            ItemStack want = h.hung[i][p.ordinal()];
            if (want == h.worn[i][p.ordinal()]) continue;      // the same stack until the Armory sends another
            h.worn[i][p.ordinal()] = want;
            stand.setItemSlot(p.slot, want.copy());
        }
        stand.tickCount = (int) (hangar.getLevel().getGameTime() & 0x3FFFFFFF);
        BlockPos pos = hangar.getBlockPos();
        pose.pushPose();
        pose.translate(h.stand[i].x - pos.getX(), h.stand[i].y - pos.getY() + h.bay[i].lift() / 16F, h.stand[i].z - pos.getZ());
        pose.scale(SUIT, SUIT, SUIT);
        suits.get().render(stand, yaw, partial, pose, buffers, h.light[i]);
        pose.popPose();
    }

    /** The gear alone: nothing stands in it, the heads hold it. The arms hang straight, so that it passes between the heads. */
    private static ArmorStand stand(Level level, Vec3 at, float yaw) {
        ArmorStand s = new ArmorStand(EntityType.ARMOR_STAND, level);
        s.setNoBasePlate(true);
        s.setShowArms(true);
        s.setInvisible(true);
        Rotations none = new Rotations(0, 0, 0);
        s.setLeftArmPose(none);
        s.setRightArmPose(none);
        s.setLeftLegPose(none);
        s.setRightLegPose(none);
        s.setPos(at.x, at.y, at.z);
        s.setYRot(yaw);
        s.yRotO = s.yBodyRot = s.yBodyRotO = s.yHeadRot = s.yHeadRotO = yaw;
        return s;
    }

    private void heads(HangarMotion.Bay bay, HangarHall.Bay at, int light, PoseStack pose, MultiBufferSource buffers) {
        VertexConsumer solid = buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));
        pose.pushPose();
        pose.translate(at.x(), 1F, at.z());
        pose.mulPose(Axis.YP.rotationDegrees(-at.degrees()));
        for (int side = 0; side < 2; side++) {
            pose.pushPose();
            if (side == 1) pose.scale(-1F, 1F, 1F);      // the carriage stays behind: a mirror image, not a turn
            pose.translate(-HEAD_X - 0.5F, ((side == 0 ? bay.left() : bay.right()) - 8F) / 16F, SUIT_Z - 0.5F);
            MinerRigRenderer.draw(HEAD, pose, solid, 1F, 1F, 1F, light);
            float glow = bay.glow();
            if (glow > 0.03F) {
                HangarMotion.colour(side == 0 ? bay.shiftLeft() : bay.shiftRight(), rgb);
                MinerRigRenderer.draw(GLOW, pose, solid, rgb[0] * glow, rgb[1] * glow, rgb[2] * glow, LightTexture.FULL_BRIGHT);
            }
            pose.popPose();
        }
        pose.popPose();
    }

    private void light(Hall h, int bays, float time, int tier, PoseStack pose, MultiBufferSource buffers) {
        pen.vc = null;
        pen.m = pose.last().pose();
        for (int i = 0; i < HangarHall.BAYS; i++) {
            if ((bays >> i & 1) == 0) continue;
            if (HangarLight.dark(h.bay[i], time, line)) continue;
            open(buffers);
            lights.bay(i, h.bay[i], time, FxLodRules.segments(16, tier));
        }
        float glow = h.ring.glow(time);
        if (glow > 0.01F) {
            open(buffers);
            lights.ring(h.ring.angle(), h.ring.closed(time), h.ring.shift(), 0.9F * glow, FxLodRules.segments(48, tier));
        }
    }

    /** The additive buffer, asked for only when there is light. */
    private void open(MultiBufferSource buffers) { if (pen.vc == null) pen.vc = SiFxBuffers.glow(buffers); }

    // ------------------------------------------------------------------ the line under the crown

    /** The name of the suit and what goes on, in the light of the crown lamp, for the bay the player looks at. */
    private static void text(Hall h, int i, ArmoryHangarBlockEntity hangar, @Nullable mio_icif_armory armory, PoseStack pose, MultiBufferSource buffers) {
        HangarHall.Bay at = HangarHall.bay(i);
        Font font = Minecraft.getInstance().font;
        Work work = h.bay[i].work();
        pose.pushPose();
        pose.translate(at.x(), 1F, at.z());
        pose.mulPose(Axis.YP.rotationDegrees(-at.degrees()));
        pose.translate(0F, 42.6F / 16F, (1.5F - 8F) / 16F);
        pose.mulPose(Axis.YP.rotationDegrees(180F));      // it reads from the hall
        int alpha = (int) (h.text[i] * 255F) << 24;
        if (armory != null) row(font, Component.literal(armory.setName(i)), 0F, 0.0105F, alpha | 0xDCEFFF, pose, buffers);
        row(font, state(work, h.cue[i], i, hangar, armory), 1.75F / 16F, 0.0085F, alpha | (work == Work.FAULT ? 0xFF8A66 : work == Work.DARK || work == Work.EMPTY ? 0x7E8C99 : 0x9FD6F5), pose, buffers);
        pose.popPose();
    }

    private static void row(Font font, Component text, float down, float size, int colour, PoseStack pose, MultiBufferSource buffers) {
        int width = font.width(text);
        float s = Math.min(size, 1.05F / Math.max(1, width));
        pose.pushPose();
        pose.translate(0F, -down, 0F);
        pose.scale(s, -s, s);
        font.drawInBatch(text, -width / 2F, 0F, colour, false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    private static Component state(Work work, HangarMotion.Cue cue, int i, ArmoryHangarBlockEntity hangar, @Nullable mio_icif_armory armory) {
        String key = "hud.mio_icif.hangar.";
        if (armory == null) return Component.translatable(key + "no_link");
        return switch (work) {
            case DARK -> Component.translatable(key + "dark");
            case LAUNCH -> Component.translatable(key + "launch");
            case RETURN -> Component.translatable(key + "return");
            case OUT -> Component.translatable(key + "out");
            case EMPTY -> Component.translatable(key + ((hangar.rackMask() >> i & 1) == 0 ? "in_pod" : "empty"));
            case FAULT -> Component.translatable(key + (armory.shownMaintenance() == ArmoryMaintenance.NEED_MANA ? "need_mana" : "need_power"));
            case INSTALL -> Component.translatable(key + "install");
            case SCAN -> Component.translatable(key + "scan");
            case REPAIR -> armory.repairLeft(i) > 0 ? Component.translatable(key + "repair_time", Quantity.duration((armory.repairLeft(i) + 19) / 20))
                : Component.translatable(key + "repair", Integer.bitCount(cue.worn));
            case CHARGE -> Component.translatable(key + "charge", Math.round(cue.energy * 100F));
            case READY -> Component.translatable(key + "ready");
        };
    }
}
