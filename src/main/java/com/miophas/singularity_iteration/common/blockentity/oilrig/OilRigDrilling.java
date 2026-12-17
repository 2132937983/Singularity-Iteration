package com.miophas.singularity_iteration.common.blockentity.oilrig;

import com.miophas.singularity_iteration.core.runtime.processing.MachineActionOwner;
import com.mojang.authlib.GameProfile;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * 0.1.11.383: how both oil rigs take a block away. They set it to air without asking, so a rig at the edge of a claim
 * drilled through the claim, and through blocks nobody can break (end portal frames, barriers). Now the block goes only
 * when a break by the rig's placer is allowed, as for the miners; otherwise the drill passes it.
 */
public final class OilRigDrilling {
    private OilRigDrilling() {}

    /** The miners' key: a rig picked up with a wrench forgets its placer (MachineItemData). */
    public static final String OWNER_KEY = "scex_machine_action_owner";
    /** Who a rig placed before 0.1.11.383 acts as (claims treat it as a stranger). */
    public static final GameProfile LEGACY_ACTOR = new GameProfile(
        UUID.nameUUIDFromBytes("mio_icif:oil_rig".getBytes(StandardCharsets.UTF_8)), "[SI Oil Rig]");

    /** Removes the block at {@code pos} for {@code owner}; false when it may not be broken. */
    public static boolean drill(Level level, BlockPos pos, BlockState state, MachineActionOwner owner) {
        if (!(level instanceof ServerLevel server) || !owner.canAct() || state.getDestroySpeed(level, pos) < 0) return false;
        var event = new BlockEvent.BreakEvent(level, pos, state, FakePlayerFactory.get(server, owner.actorProfile()));
        if (NeoForge.EVENT_BUS.post(event).isCanceled() || level.getBlockState(pos) != state) return false;
        return level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
    }
}
