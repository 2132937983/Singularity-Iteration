// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.bastion;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.armory.ArmoryBlock;
import com.miophas.singularity_iteration.common.armory.BayBlock;
import com.miophas.singularity_iteration.common.bastion.block.CubeBlock;
import com.miophas.singularity_iteration.common.bastion.block.Cubes;
import com.miophas.singularity_iteration.common.bastion.cube.Cell;
import com.miophas.singularity_iteration.common.bastion.cube.Finder;
import com.miophas.singularity_iteration.common.bastion.cube.Opening;
import com.miophas.singularity_iteration.common.bastion.cube.Rack;
import com.miophas.singularity_iteration.common.bastion.cube.Sketch;
import com.miophas.singularity_iteration.common.bastion.view.Ink;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.489 (BASTION IV): with a block of a base in the hand: what it will do where one looks ({@link Sketch}), before it is there. What opens has whole edges, where its plates go has dashed
 * ones, and what is missing stands there as small cubes. Red: it would be in the way, or something is. A block that would do nothing but stand there says nothing.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
final class DraftPreview {
    private DraftPreview() { }

    private static final float CLOSE_MS = 180;
    /** Ticks after which it looks again though nobody moved; missing blocks that are drawn, at most. */
    private static final int AGAIN = 5, MOST = 96;
    private static final Matrix4f HERE = new Matrix4f();

    /** room: what has to stay free, or null; free: it is. */
    private record Seen(BlockPos at, BlockState state, long tick, Sketch sketch, @Nullable AABB room, boolean free) { }
    @Nullable private static Seen seen;
    private static long since;

    @SubscribeEvent
    static void draw(RenderHighlightEvent.Block event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.level == null || player.isSpectator() || mc.options.hideGui || FcsClientConfig.latticeView() == LatticeView.OFF) return;
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.isEmpty()) continue;
            if (!(stack.getItem() instanceof BlockItem item) || !(item.getBlock() instanceof CubeBlock || item.getBlock() instanceof ArmoryBlock)) { if (hand == InteractionHand.MAIN_HAND) continue; return; }
            BlockPlaceContext context = new BlockPlaceContext(player, hand, stack, event.getTarget());
            BlockState state = context.canPlace() ? item.getBlock().getStateForPlacement(context) : null;
            if (state == null) { seen = null; return; }
            Seen now = look(mc.level, context.getClickedPos().immutable(), state);
            paint(now, stack, event, player);
            return;
        }
    }

    private static Seen look(ClientLevel level, BlockPos at, BlockState state) {
        Seen had = seen;
        long tick = level.getGameTime();
        boolean same = had != null && had.at.equals(at) && had.state == state;
        if (same && Math.abs(tick - had.tick) < AGAIN) return had;
        if (!same) since = Util.getMillis();
        Sketch s = Sketch.of(Cubes.field(level), DriveRenderer.near(level, at), at.getX(), at.getY(), at.getZ(), Cubes.cell(level, at, state));
        AABB room = state.getBlock() instanceof BayBlock ? BayBlock.room(state, at) : state.getBlock() instanceof ArmoryBlock ? new AABB(at.above()).deflate(.02) : null;
        return seen = new Seen(at, state, tick, s, room, room == null || level.noCollision(room));
    }

    private static void paint(Seen now, ItemStack stack, RenderHighlightEvent.Block event, Player player) {
        Sketch s = now.sketch;
        float k = Math.min(1, (Util.getMillis() - since) / CLOSE_MS);
        Ink ink = new Ink(now.at.getX(), now.at.getY(), now.at.getZ());
        Component does = null;
        boolean stop = false;
        Opening o = s.opening();
        if (now.room != null && (!now.free || s.says() == Sketch.Says.NONE)) {
            stop = !now.free;
            box(ink, now.room, now, .8F * k, stop ? Ink.STOP : Ink.WHITE, .12F);
            if (stop) does = Component.translatable("lattice.mio_icif.draft.tight");
        }
        if (does == null) switch (s.says()) {
            case OPENS -> does = Component.translatable("lattice.mio_icif.draft.opens", Component.translatable("lattice.mio_icif.drive." + (o.normal() == 1 ? "hatch" : "door")), across(o), up(o));
            case LIFT -> does = Component.translatable("lattice.mio_icif.draft.lift");
            case STOPS -> { does = Component.translatable("lattice.mio_icif.draft.stops"); stop = true; }
            case LACKS -> {
                String why = s.why().name().toLowerCase(Locale.ROOT);
                does = !s.lacks().isEmpty() ? Component.translatable("lattice.mio_icif.draft." + (s.lacks().getFirst()[3] == Cell.FRAME ? "frame" : "shell"), s.lacks().size()) : Component.translatable("lattice.mio_icif.drive." + why);
            }
            case ROW -> does = Component.translatable("lattice.mio_icif.draft.row", s.row()[0] + s.row()[1] + 1);
            case NONE -> { }
        }
        if (o != null) {
            AABB all = new AABB(o.x(), o.y(), o.z(), o.x() + Sketch.wide(o, 0), o.y() + Sketch.wide(o, 1), o.z() + Sketch.wide(o, 2));
            box(ink, all.inflate(.004), now, k, stop ? Ink.STOP : Ink.WHITE, 0);
            ink.corners(HERE, from(all, now, true), from(all, now, false), 1, k, .35F, 2.4F, stop ? Ink.STOP : Ink.WHITE);
            if (!stop) for (float[] b : Sketch.goes(o)) box(ink, new AABB(b[0], b[1], b[2], b[3], b[4], b[5]).deflate(.02), now, .6F * k, Ink.WHITE, .12F);
        }
        int n = 0;
        for (int[] q : s.lacks()) {
            if (n++ >= MOST) break;
            BlockPos p = new BlockPos(q[0], q[1], q[2]);
            boolean taken = !player.level().getBlockState(p).canBeReplaced();      // something else stands there
            box(ink, new AABB(p).deflate(.3), now, .9F * k, taken ? Ink.STOP : Ink.WHITE, 0);
        }
        if (s.says() == Sketch.Says.ROW) {
            int[] u = Rack.along(Cell.face(Cubes.cell(player.level(), now.at, now.state)));
            AABB row = new AABB(now.at.offset(-u[0] * s.row()[0], 0, -u[2] * s.row()[0])).minmax(new AABB(now.at.offset(u[0] * s.row()[1], 0, u[2] * s.row()[1])));
            box(ink, row.inflate(.004), now, .8F * k, Ink.WHITE, 0);
        }
        if (does == null && ink.empty()) return;
        List<LatticePainter.Tag> tags = new ArrayList<>();
        if (does != null) {
            Vec3 eye = event.getCamera().getPosition(), at = event.getTarget().getLocation();
            at = at.add(eye.subtract(at).normalize().scale(.3));
            tags.add(new LatticePainter.Tag(new Vector3f((float) (at.x - ink.ox), (float) (at.y - ink.oy), (float) (at.z - ink.oz)), stack.getHoverName(), does, List.of(), k, 1, stop));
        }
        LatticePainter.paint(ink, tags, event.getPoseStack(), event.getMultiBufferSource(), event.getCamera());
    }

    /** As one sees it: how wide it is, and how high or deep. */
    private static int across(Opening o) { return Sketch.wide(o, o.normal() == 0 ? 2 : 0); }
    private static int up(Opening o) { return Sketch.wide(o, o.normal() == 1 ? 2 : 1); }

    private static Vector3f from(AABB b, Seen now, boolean low) {
        return new Vector3f((float) ((low ? b.minX : b.maxX) - now.at.getX()), (float) ((low ? b.minY : b.maxY) - now.at.getY()), (float) ((low ? b.minZ : b.maxZ) - now.at.getZ()));
    }

    private static void box(Ink ink, AABB b, Seen now, float alpha, int colour, float dashes) { ink.box(HERE, from(b, now, true), from(b, now, false), alpha, 1.3F, colour, dashes); }
}
