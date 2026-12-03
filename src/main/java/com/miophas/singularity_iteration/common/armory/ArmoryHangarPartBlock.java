package com.miophas.singularity_iteration.common.armory;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 0.1.11.293: a hangar deck (a full block of the floor) or a hangar post (a slim white post on a corner). 0.1.11.306 (AR2 b):
 * the post is 5 px wide like its model; posts are {@link ArmoryHangarPostBlock}.
 */
public class ArmoryHangarPartBlock extends Block {
    private static final VoxelShape POST = Block.box(5.5, 0, 5.5, 10.5, 16, 10.5);
    private final boolean post;

    public ArmoryHangarPartBlock(Properties properties, boolean post) {
        super(properties);
        this.post = post;
    }

    public boolean post() { return post; }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return post ? POST : Shapes.block();
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return post;
    }
}
