package com.miophas.singularity_iteration.common.machine.mining;

import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import net.minecraft.network.chat.Component;
import com.miophas.singularity_iteration.core.runtime.processing.MiningLayer;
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

    /**
     * 0 for as far as the scanner reaches, or a radius. A radius that this scanner does not reach is kept, as when a player takes
     * a better scanner out: it works again with one that does.
     */
    public void setRangeChoice(int radius) {
        int next = radius <= 0 ? MinerRange.FULL : Math.min(radius, MiningLayer.MAX_RADIUS);
        if (next == rangeChoice) return;
        rangeChoice = next;
        retryAt = 0;
        showRange();
    }

    @Override
    protected void settings(SettingSheet out) {
        super.settings(out);
        int radius = switch (rangeChoice) {
            case MinerRange.FULL -> 0;
            case MinerRange.OLD -> getMiningRangeRadius();
            default -> Math.min(rangeChoice, MiningLayer.MAX_RADIUS);
        };
        out.number("setting.mio_icif.miner_range", radius, 0, 0, MiningLayer.MAX_RADIUS, v -> setRangeChoice((int) v),
            v -> v == 0 ? Component.translatable("setting.mio_icif.miner_range.full") : Component.literal(2 * v + 1 + "×" + (2 * v + 1)));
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

    /** The block in front of the drill, null while there is none. */
    @Nullable
    protected abstract BlockPos drilled();

    /** 0.1.11.448: which rock the drill is in, too. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        BlockPos at = drilled();
        if (at != null && level != null && level.isLoaded(at)) out.variant(DrilledRock.of(level.getBlockState(at)).ordinal());
    }

    protected static boolean isOre(BlockState state) {
        return MiningRules.isOre(state);
    }
}
