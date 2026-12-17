package com.miophas.singularity_iteration.common.machine.mining;

import com.miophas.singularity_iteration.common.area.WorkAreaProvider;
import com.miophas.singularity_iteration.common.blockentity.producer.MinerStateProvider;
import com.miophas.singularity_iteration.common.blockentity.producer.MiningRangeProvider;
import com.miophas.singularity_iteration.common.machine.MinerRange;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.core.runtime.energy.ContainerToTank;
import com.miophas.singularity_iteration.core.runtime.processing.MachineActionOwner;
import com.miophas.singularity_iteration.core.runtime.processing.MiningPayment;
import com.miophas.singularity_iteration.core.runtime.processing.PendingDrops;
import com.mojang.authlib.GameProfile;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.374 (architecture audit P3): what the basic and the advanced miner had as two identical copies: who mines (the
 * placer, for claims), the payment and the loot that waits for room, the chosen range and its preview, and the shared
 * {@link MiningRules}. How they mine stays in each machine; they are two different designs.
 */
public abstract class AbstractMinerBlockEntity extends AbstractProcessingMachineBlockEntity
        implements WorkAreaProvider, MiningRangeProvider, MinerStateProvider {
    protected static final String ACTION_OWNER_KEY = "scex_machine_action_owner";
    protected static final GameProfile LEGACY_ACTOR = new GameProfile(
        UUID.nameUUIDFromBytes("mio_icif:automated_miner".getBytes(StandardCharsets.UTF_8)), "[SI Miner]");

    protected final MiningPayment scexMiningPayment = new MiningPayment(() -> ContainerToTank.markUnsaved(this));
    protected final PendingDrops scexPendingDrops = new PendingDrops(() -> ContainerToTank.markUnsaved(this));
    protected MachineActionOwner actionOwner = MachineActionOwner.legacy(LEGACY_ACTOR);
    /** Game time before which a stalled miner does not try again. */
    protected long retryAt;

    // ------------------------------------------------------------------ 0.1.11.255: the range
    /** {@link MinerRange#FULL} in a new machine; {@link MinerRange#OLD} in one saved before 0.1.11.255. */
    protected int rangeChoice = MinerRange.FULL;
    /** Game time at which the range was placed or changed last (server, then client; not saved). */
    protected long rangeShownAt = Long.MIN_VALUE / 2;

    protected AbstractMinerBlockEntity(BlockPos pos, BlockState state, BlockEntityType<?> type, long capacity, long maxReceive,
            long maxExtract, int workTime, SlotLayout layout, long energyPerTick, CableTier tier) {
        super(pos, state, type, capacity, maxReceive, maxExtract, workTime, layout, energyPerTick, tier);
    }

    @Override
    public void chooseRadius(int radius) {
        int max = maxRadius();
        if (max <= 0) return;
        rangeChoice = MinerRange.choice(Math.clamp(radius, 1, max), max);
        retryAt = 0;
        showRange();
    }

    @Override
    public void showRange() {
        if (level == null || level.isClientSide) return;
        rangeShownAt = level.getGameTime();
        ContainerToTank.markUnsaved(this);
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override
    public long rangeShownAt() { return rangeShownAt; }

    public MachineActionOwner getActionOwner() { return actionOwner; }

    public void setActionOwnerFromPlacer(@Nullable LivingEntity placer) {
        actionOwner = MachineActionOwner.fromPlacer(placer);
        ContainerToTank.markUnsaved(this);
    }

    /** Mined loot still waiting for an output is dropped with the machine instead of vanishing. */
    @Override
    protected void dropMachineSpecificPending(Consumer<ItemStack> drop) {
        if (scexPendingDrops.isBusy()) return;
        scexPendingDrops.items().forEach(drop);
        scexPendingDrops.cancel();
    }

    protected static boolean isOre(BlockState state) {
        return MiningRules.isOre(state);
    }
}
