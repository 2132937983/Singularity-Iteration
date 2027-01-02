// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.block;

import com.miophas.singularity_iteration.common.bastion.build.Kit;
import com.miophas.singularity_iteration.common.bastion.build.Stand;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * 0.1.11.470 (BASTION): a module in the hand: one item, one click, all its cells. Where it will stand is worked out by {@link Stand}; the client draws that place before the
 * click. An item may hold several pictures of one thing (the rifling of the shaft climbs from wall to wall): which one it is follows from the wall it goes on from.
 */
public class BastionModuleItem extends BlockItem {
    private final List<BastionModuleBlock> faces;

    public BastionModuleItem(List<BastionModuleBlock> faces, Properties properties) {
        super(faces.getFirst(), properties);
        this.faces = faces;
    }

    @Override
    public void registerBlocks(Map<Block, Item> map, Item item) {
        super.registerBlocks(map, item);
        for (Block b : faces) map.put(b, item);
    }

    /** What is put down, and where. */
    public record Place(BastionModuleBlock block, Stand stand) {
        /** True when all its cells are free, nobody stands in them and the player may build there. */
        public boolean fits(Level level, @Nullable Player player, BlockPlaceContext context) {
            CollisionContext who = player == null ? CollisionContext.empty() : CollisionContext.of(player);
            for (int p = 0; p < stand.layout().cells().length; p++) {
                BlockPos at = BastionModuleBlock.cell(stand, p);
                if (!level.isInWorldBounds(at) || !level.isLoaded(at) || !level.getWorldBorder().isWithinBounds(at)) return false;
                if (!level.getBlockState(at).canBeReplaced(context) || player != null && !level.mayInteract(player, at)) return false;
                if (!level.isUnobstructed(block.state(stand.turn(), p), at, who)) return false;
            }
            return true;
        }
    }

    public Place find(BlockPlaceContext c) {
        Level level = c.getLevel();
        Player player = c.getPlayer();
        BlockPos put = c.getClickedPos(), on = c.replacingClickedOnBlock() ? put : put.relative(c.getClickedFace().getOpposite());
        Vec3 hit = c.getClickLocation();
        Kit.Kind kind = faces.getFirst().kind();
        if (level.getBlockState(on).getBlock() instanceof BastionModuleBlock b) {
            Stand from = b.stand(level.getBlockState(on), on);
            if (c.getClickedFace().getAxis() != Direction.Axis.Y && from.kind().family() == Kit.Family.COLUMN && kind.family() == Kit.Family.WALL) from = foot(level, from, on.getY(), kind.h());
            Optional<Stand> next = Stand.next(kind, from, c.getClickedFace().get3DDataValue(), hit.x, hit.z, on.getY(), player != null && player.isSecondaryUseActive());
            if (next.isPresent()) return face(level, from, next.get());
        }
        return new Place(faces.getFirst(), Stand.free(kind, put.getX(), put.getY(), put.getZ(), c.getClickedFace().get3DDataValue(), c.getRotation(), hit.x, hit.z));
    }

    /** Walls beside a column start where the column does, and then every so many blocks: their rows stay level however high one points. */
    private static Stand foot(Level level, Stand column, int y, int high) {
        int low = column.y();
        for (int i = 0; i < 64; i++) {
            BlockPos below = new BlockPos(column.x() + 1, low - 1, column.z() + 1);
            if (!level.isLoaded(below) || !(level.getBlockState(below).getBlock() instanceof BastionModuleBlock b) || b.kind().family() != Kit.Family.COLUMN) break;
            low = b.stand(level.getBlockState(below), below).y();
        }
        return new Stand(column.kind(), column.turn(), column.x(), low + Math.floorDiv(y - low, high) * high, column.z());
    }

    /** The picture that goes on from its neighbour, round a column too. */
    private Place face(Level level, Stand from, Stand to) {
        if (faces.size() == 1) return new Place(faces.getFirst(), to);
        for (int side : new int[]{1, -1}) for (int over = 0; over < 2; over++) {
            Stand s = to;
            for (int i = 0; i <= over && s != null; i++) {
                double a = Math.toRadians(s.kind().yaw(s.turn())), half = s.kind().w() / 2. * s.layout().stretch();
                s = Stand.next(over == 1 && i == 0 ? Kit.of("corner_mid") : to.kind(), s, 5, s.x() + s.layout().cx() + Math.cos(a) * half * side, s.z() + s.layout().cz() - Math.sin(a) * half * side, s.y(), false).orElse(null);
            }
            int i = s == null ? -1 : number(level, s);
            if (i >= 0) return new Place(faces.get(Math.floorMod(i - side, faces.size())), to);
        }
        int i = from.turn() == to.turn() ? number(level, from) : -1;      // it stands on one, or hangs under one
        return new Place(faces.get(Math.max(0, i)), to);
    }

    private int number(Level level, Stand s) {
        BlockPos at = BastionModuleBlock.cell(s, 0);
        return level.isLoaded(at) && level.getBlockState(at).getBlock() instanceof BastionModuleBlock b && b.stand(level.getBlockState(at), at).turn() == s.turn() ? faces.indexOf(b) : -1;
    }

    // ------------------------------------------------------------------ the click
    private static final class Context extends BlockPlaceContext {
        private final Place place;

        Context(BlockPlaceContext from, Place place, BlockPos first) {
            super(from.getLevel(), from.getPlayer(), from.getHand(), from.getItemInHand(), new BlockHitResult(Vec3.atCenterOf(first), from.getClickedFace(), first, false));
            this.place = place;
        }

        /** The block that was pointed at may be surrounded: what counts are the cells of the module. */
        @Override
        public boolean canPlace() { return true; }

        @Override
        public BlockPos getClickedPos() { return place == null ? super.getClickedPos() : BastionModuleBlock.cell(place.stand, 0); }
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        BlockPlaceContext c = updatePlacementContext(context);
        return c == null ? InteractionResult.FAIL : super.place(c);
    }

    @Override
    @Nullable
    public BlockPlaceContext updatePlacementContext(BlockPlaceContext context) {
        if (context instanceof Context) return context;
        Place place = find(context);
        return place.fits(context.getLevel(), context.getPlayer(), context) ? new Context(context, place, BastionModuleBlock.cell(place.stand, 0)) : null;
    }

    @Override
    @Nullable
    protected BlockState getPlacementState(BlockPlaceContext context) {
        return context instanceof Context c ? c.place.block.state(c.place.stand.turn(), 0) : null;      // whether there is room was asked before
    }

    @Override
    protected boolean placeBlock(BlockPlaceContext context, BlockState state) {
        if (!(context instanceof Context c)) return false;
        for (int p = 0; p < c.place.stand.layout().cells().length; p++)
            if (!c.getLevel().setBlock(BastionModuleBlock.cell(c.place.stand, p), c.place.block.state(c.place.stand.turn(), p), Block.UPDATE_ALL_IMMEDIATE)) return p > 0;
        return true;
    }
}
