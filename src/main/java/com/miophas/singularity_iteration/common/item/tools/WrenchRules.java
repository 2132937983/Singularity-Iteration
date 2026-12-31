package com.miophas.singularity_iteration.common.item.tools;

import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.util.WorldSounds;
import com.miophas.singularity_iteration.common.util.mio_icif_tags;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.core.api.tool.IWrenchable;
import java.util.Collection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;

/**
 * 0.1.11.171: the one place that says what a wrench does to a block. Every SI wrench (the manual wrench, the electric wrench),
 * the wrench mining rules ({@code WrenchHarvest}) and other mods' wrenches ({@code ForeignWrenchDismantling}) ask here.
 *
 * <p>Before, each wrench kept its own copy of these rules and they drifted apart: the electric wrench never dismantled a block
 * without a facing (multiblock casings and ports, the reactor vessel, machine hulls, the reactor chamber), and with its "front
 * dismantle" setting off it dismantled nothing at all, though the setting promised sneak-dismantling.
 */
public final class WrenchRules {
    private WrenchRules() {}

    /** What a right-click with a wrench does to a block it can take apart. */
    public enum Action { DISMANTLE, ROTATE, ROTATE_OPPOSITE, NONE }

    /**
     * A block a wrench takes apart: one of {@code mio_icif:wrenchable}, the only tag the wrenches read (0.1.11.172). It holds
     * the SI machines, cables and pipes, storage boxes, multiblock casings and ports and machine hulls. {@code c:machine} still
     * marks what is a machine (its salvage, the settings its item carries), but no longer what a wrench takes apart, and
     * {@code c:wrench_can_damaged} is gone. Cables and pipes keep their own handling of a plain click (their faces).
     */
    public static boolean dismantlable(BlockState state) {
        return state.is(mio_icif_tags.WRENCHABLE);
    }

    /** The facing a wrench turns ({@code facing} or {@code horizontal_facing}), or {@code null} for a block without one. */
    @Nullable
    public static Direction facing(BlockState state) {
        if (state.hasProperty(BlockStateProperties.FACING)) return state.getValue(BlockStateProperties.FACING);
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) return state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        return null;
    }

    /**
     * What a right-click does to a {@link #dismantlable} block (a storage box is always dismantled, before this is asked).
     *
     * <p>With front dismantle (always for the manual wrench, a setting of the electric wrench, on by default): a block without a
     * facing is dismantled; a click on its front dismantles it; a click on another face turns it to face that way; a sneaking
     * click turns it to face away from the clicked face (a sneaking click on its front turns the front to the back). 0.1.11.172
     * made a sneaking click dismantle, as other mods' wrenches do; the user wanted the turn back (0.1.11.173).
     *
     * <p>Without front dismantle (the electric wrench's safety against misclicks): only a sneaking click dismantles; a plain
     * click turns the block to face the clicked face, and does nothing on its front or on a block without a facing.
     *
     * <p>Other mods' wrenches (Create's, for one) are not asked here: a sneaking click with one dismantles
     * ({@code ForeignWrenchDismantling}), their own mods' way.
     */
    /**
     * 0.1.11.198 (T5, D8): the block's own say through {@link com.miophas.singularity_iteration.core.api.tool.IWrenchable}
     * (on the block or its block entity): a rotation it refuses ({@code canSetFacing}) and a removal it refuses
     * ({@code wrenchCanRemove}) do nothing. Before, no wrench asked the interface, so an addon block could not refuse.
     */
    public static Action consult(Level level, BlockPos pos, BlockState state,
                                 Player player, Action action, Direction clicked) {
        var wrenchable = wrenchable(level, pos, state);
        if (wrenchable == null) return action;
        return switch (action) {
            case ROTATE -> wrenchable.canSetFacing(level, pos, clicked) ? action : Action.NONE;
            case ROTATE_OPPOSITE -> wrenchable.canSetFacing(level, pos, clicked.getOpposite()) ? action : Action.NONE;
            case DISMANTLE -> wrenchable.wrenchCanRemove(level, pos, player) ? action : Action.NONE;
            case NONE -> action;
        };
    }

    /** The block's {@code IWrenchable}, on the block or on its block entity, or null. */
    @Nullable
    public static IWrenchable wrenchable(Level level,
            BlockPos pos, BlockState state) {
        if (state.getBlock() instanceof IWrenchable w) return w;
        return level.getBlockEntity(pos) instanceof IWrenchable w ? w : null;
    }

    /**
     * 0.1.11.198 (T5, D8): the drops of a block whose {@code IWrenchable} chooses them ({@code getWrenchDrops} overridden),
     * or null for the usual loot. The default (the bare block) is not used: it would drop SI machines without their data.
     */
    @Nullable
    public static Collection<ItemStack> customDrops(Level level,
            BlockPos pos, BlockState state) {
        var wrenchable = wrenchable(level, pos, state);
        if (wrenchable == null) return null;
        try {
            var m = wrenchable.getClass().getMethod("getWrenchDrops", Level.class, BlockPos.class, BlockState.class);
            if (m.getDeclaringClass() == IWrenchable.class) return null;
        } catch (NoSuchMethodException e) {
            return null;
        }
        return wrenchable.getWrenchDrops(level, pos, state);
    }

    /**
     * 0.1.11.451: takes a dismantled block out of the world, for the one who does it with the sound of dismantling alone (the game's
     * own removal played the break sound over it, for the others twice). A cable or a pipe comes off with its own sound.
     */
    public static boolean takeOut(ServerLevel level, BlockPos pos, BlockState state, Player player) {
        SoundType own = state.getSoundType(level, pos, player);
        if (own == mio_icif_sounds.getCableSoundType()) WorldSounds.at(level, pos, mio_icif_sounds.CABLE_DISCONNECT);
        else if (own == mio_icif_sounds.getPipeSoundType()) WorldSounds.at(level, pos, mio_icif_sounds.PIPE_DISCONNECT);
        else level.playSound(null, pos, mio_icif_sounds.MACHINE_DEMOLISH.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        state.getBlock().playerWillDestroy(level, pos, state, player);   // shows the particles to the others
        if (!level.setBlock(pos, level.getFluidState(pos).createLegacyBlock(), Block.UPDATE_ALL)) return false;
        if (player instanceof ServerPlayer self)
            level.sendParticles(self, new BlockParticleOption(ParticleTypes.BLOCK, state), false, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 40, 0.25, 0.25, 0.25, 0.05);
        return true;
    }

    /** 0.1.11.451: the wrench finds no hold: the block may not be changed, refuses, or has nothing to turn there. */
    public static void slip(Player player) {
        if (!player.isSpectator()) WorldSounds.spaced(player, mio_icif_sounds.TOOL_WRENCH_SLIP, 10);
    }

    public static Action action(BlockState state, Direction clicked, boolean sneaking, boolean frontDismantle) {
        Direction facing = facing(state);
        if (!frontDismantle) {
            if (sneaking) return Action.DISMANTLE;
            return facing == null || facing == clicked ? Action.NONE : Action.ROTATE;
        }
        if (facing == null) return Action.DISMANTLE;
        if (sneaking) return Action.ROTATE_OPPOSITE;
        return facing == clicked ? Action.DISMANTLE : Action.ROTATE;
    }
}
