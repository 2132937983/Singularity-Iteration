package com.miophas.singularity_iteration.core.runtime.machine;

import com.miophas.singularity_iteration.core.api.energy.ICableTier;
import com.miophas.singularity_iteration.core.api.energy.tile.IEnergyConductor;
import com.miophas.singularity_iteration.core.api.machine.*;
import com.miophas.singularity_iteration.core.api.reactor.IReactorController;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Machine API implementation. Every question is answered on the server only; on a client, and for a block that is not of
 * the kind asked about, the answer is the neutral one (false, 0, empty).
 *
 * <p>0.1.11.423: rewritten around {@link #ask}; what a machine is stands in {@link MachineInfoImpl}, the item moves in
 * {@link MachineSlots}.
 */
public class MachineAPIImpl implements IMachineAPI {

    /**
     * The machines in the loaded chunks of {@code world} that {@code which} accepts (0.1.11.386). Read from the chunks when
     * asked: the position registry that stood here had nobody to fill it, so every list was empty.
     */
    public static List<BlockPos> find(Level world, Predicate<BlockEntity> which) {
        List<BlockPos> result = new ArrayList<>();
        if (!(world instanceof ServerLevel server)) return result;
        for (var holder : server.getChunkSource().chunkMap.getChunks()) {
            if (!(holder.getChunkIfPresentUnchecked(ChunkStatus.FULL) instanceof LevelChunk chunk)) continue;
            for (BlockEntity be : chunk.getBlockEntities().values())
                if (!be.isRemoved() && MachineInfoImpl.isMachine(be) && which.test(be)) result.add(be.getBlockPos());
        }
        return result;
    }

    /** The block entity at {@code pos} on the server when it is a {@code kind}, else null. */
    private static <T> @Nullable T at(Level world, BlockPos pos, Class<T> kind) {
        BlockEntity be = world.isClientSide ? null : world.getBlockEntity(pos);
        return kind.isInstance(be) ? kind.cast(be) : null;
    }

    /** What the {@code kind} at {@code pos} answers, or {@code otherwise} when there is none. */
    private static <T, A> A ask(Level world, BlockPos pos, Class<T> kind, A otherwise, Function<T, A> question) {
        T block = at(world, pos, kind);
        return block == null ? otherwise : question.apply(block);
    }

    private static <A> A producer(Level world, BlockPos pos, A otherwise, Function<IProducerBlock, A> question) {
        return ask(world, pos, IProducerBlock.class, otherwise, question);
    }

    private static <A> A generator(Level world, BlockPos pos, A otherwise, Function<IGeneratorBlock, A> question) {
        return ask(world, pos, IGeneratorBlock.class, otherwise, question);
    }

    private static <A> A container(Level world, BlockPos pos, A otherwise, Function<IEnergyContainerBlock, A> question) {
        return ask(world, pos, IEnergyContainerBlock.class, otherwise, question);
    }

    /** What the upgrades of the machine at {@code pos} answer, or {@code otherwise} when it has none to ask. */
    private static <A> A stats(Level world, BlockPos pos, A otherwise, Function<IMachineUpgradeStats, A> question) {
        return producer(world, pos, otherwise, p -> p.getUpgradeStats() == null ? otherwise : question.apply(p.getUpgradeStats()));
    }

    // ==================== Queries ====================

    @Override
    public boolean isMachine(Level world, BlockPos pos) {
        return MachineInfoImpl.at(world, pos) != null;
    }

    @Override
    public Optional<IMachineInfo> getMachineInfo(Level world, BlockPos pos) {
        return Optional.ofNullable(MachineInfoImpl.at(world, pos));
    }

    @Override
    public Optional<IMachineConfiguration> getMachineConfiguration(Level world, BlockPos pos) {
        return Optional.ofNullable(MachineInfoImpl.at(world, pos));
    }

    @Override
    public Optional<MachineType> getMachineType(Level world, BlockPos pos) {
        return getMachineInfo(world, pos).map(IMachineInfo::getMachineType);
    }

    @Override
    public Collection<BlockPos> getMachinesByType(Level world, MachineType type) {
        return find(world, be -> MachineInfoImpl.typeOf(be) == type);
    }

    @Override
    public Collection<BlockPos> getAllMachines(Level world) {
        return find(world, be -> true);
    }

    @Override
    public boolean isWorking(Level world, BlockPos pos) {
        return getMachineInfo(world, pos).filter(IMachineInfo::isWorking).isPresent();
    }

    @Override public int getProgress(Level world, BlockPos pos) { return producer(world, pos, 0, IProducerBlock::getProgress); }
    @Override public int getMaxProgress(Level world, BlockPos pos) { return producer(world, pos, 0, IProducerBlock::getMaxProgress); }
    @Override public int getMachineProgress(Level world, BlockPos pos) { return getProgress(world, pos); }
    @Override public int getMachineMaxProgress(Level world, BlockPos pos) { return getMaxProgress(world, pos); }
    @Override public long getMachineEnergyPerTick(Level world, BlockPos pos) { return producer(world, pos, 0L, IProducerBlock::getEnergyPerTick); }

    @Override
    public ICableTier getCableTier(Level world, BlockPos pos) {
        return getMachineInfo(world, pos).map(IMachineInfo::getCableTier).orElse(IEnergyConductor.LV_TIER);
    }

    // ==================== Control ====================

    @Override
    public boolean forceStart(Level world, BlockPos pos) {
        IProducerBlock producer = at(world, pos, IProducerBlock.class);
        if (producer != null) {
            producer.forceStartWork();
            return true;
        }
        return burn(world, pos, true);
    }

    @Override
    public boolean forceStop(Level world, BlockPos pos) {
        IProducerBlock producer = at(world, pos, IProducerBlock.class);
        if (producer != null) {
            producer.forceStopWork();
            return true;
        }
        return burn(world, pos, false);
    }

    private static boolean burn(Level world, BlockPos pos, boolean on) {
        IBurnControl burner = at(world, pos, IBurnControl.class);
        if (burner == null) return false;
        int full = burner.getDefaultBurnTime();
        burner.setBurnTime(!on ? 0 : full > 0 ? full : 200);
        return true;
    }

    @Override public boolean startMachine(Level world, BlockPos pos) { return forceStart(world, pos); }
    @Override public boolean stopMachine(Level world, BlockPos pos) { return forceStop(world, pos); }

    // ==================== Slots ====================

    @Override
    public Optional<ISlotLayout> getMachineSlotLayout(Level world, BlockPos pos) {
        return producer(world, pos, Optional.empty(), p -> Optional.ofNullable(p.getSlotLayout()));
    }

    @Override
    public ItemStack getMachineSlotItem(Level world, BlockPos pos, int slot) {
        return producer(world, pos, ItemStack.EMPTY, p -> {
            IItemHandler items = p.getItemHandler();
            return slot >= 0 && slot < items.getSlots() ? items.getStackInSlot(slot) : ItemStack.EMPTY;
        });
    }

    @Override
    public boolean setMachineSlotItem(Level world, BlockPos pos, int slot, ItemStack stack) {
        return producer(world, pos, false, p -> MachineSlots.replace(p.getItemHandler(), slot, stack));
    }

    @Override public int getMachineSlotCount(Level world, BlockPos pos) { return producer(world, pos, 0, IProducerBlock::getContainerSize); }

    // ==================== Upgrades ====================

    @Override public boolean supportsUpgrades(Level world, BlockPos pos) { return producer(world, pos, false, p -> p.getUpgradeSlotCount() > 0); }
    @Override public Collection<ItemStack> getInstalledUpgrades(Level world, BlockPos pos) { return producer(world, pos, List.of(), MachineSlots::upgrades); }
    @Override public boolean installUpgrade(Level world, BlockPos pos, ItemStack upgrade) { return producer(world, pos, false, p -> MachineSlots.install(p, upgrade)); }
    @Override public ItemStack removeUpgrade(Level world, BlockPos pos, int slot) { return producer(world, pos, ItemStack.EMPTY, p -> MachineSlots.remove(p, slot)); }

    @Override
    public Optional<IMachineUpgradeStats> getUpgradeStats(Level world, BlockPos pos) {
        return stats(world, pos, Optional.empty(), Optional::of);
    }

    @Override
    public double getEffectiveProcessTimeMultiplier(Level world, BlockPos pos) {
        return stats(world, pos, 1.0, IMachineUpgradeStats::getProcessTimeMultiplier);
    }

    @Override
    public double getEffectiveEnergyMultiplier(Level world, BlockPos pos) {
        return stats(world, pos, 1.0, IMachineUpgradeStats::getEnergyUsageMultiplier);
    }

    @Override public double getSpeedMultiplier(Level world, BlockPos pos) { return 1.0 / getEffectiveProcessTimeMultiplier(world, pos); }
    @Override public double getEnergyMultiplier(Level world, BlockPos pos) { return getEffectiveEnergyMultiplier(world, pos); }

    /** @deprecated use {@link #getEffectiveProcessTimeMultiplier}: this is a time, not a speed. */
    @Override
    @Deprecated(since = "0.1.7.14")
    public double getEffectiveSpeedMultiplier(Level world, BlockPos pos) {
        return getEffectiveProcessTimeMultiplier(world, pos);
    }

    @Override
    public Optional<ICableTier> getEffectiveCableTier(Level world, BlockPos pos) {
        return producer(world, pos, Optional.empty(), p -> p.getUpgradeStats() == null || p.getEnergyStorage() == null ? Optional.empty()
            : Optional.of(p.getUpgradeStats().getEffectiveCableTier(p.getEnergyStorage().getCableTier())));
    }

    @Override
    public long getEnergyCapacityBonus(Level world, BlockPos pos) {
        return stats(world, pos, 0L, IMachineUpgradeStats::getEnergyCapacityBonus);
    }

    @Override
    public int getEffectiveProcessTicks(Level world, BlockPos pos) {
        return producer(world, pos, 0, p -> p.getUpgradeStats() == null ? p.getBaseMaxProgress() : p.getUpgradeStats().getProcessTicks(p.getBaseMaxProgress()));
    }

    /** 0.1.11.423: the machine's own answer; several machines price their work themselves, and the sum made here missed that. */
    @Override
    public long getEffectiveEnergyPerTick(Level world, BlockPos pos) {
        return producer(world, pos, 0L, IProducerBlock::getEffectiveEnergyPerTick);
    }

    // ==================== Generators ====================

    @Override public boolean isGeneratorBurning(Level world, BlockPos pos) { return generator(world, pos, false, IGeneratorBlock::isBurning); }
    @Override public int getGeneratorBurnTime(Level world, BlockPos pos) { return generator(world, pos, 0, IGeneratorBlock::getBurnTime); }
    @Override public int getGeneratorBurnDuration(Level world, BlockPos pos) { return generator(world, pos, 0, IGeneratorBlock::getMaxBurnTime); }
    @Override public long getGeneratorEnergyRate(Level world, BlockPos pos) { return generator(world, pos, 0L, IGeneratorBlock::getPowerOutput); }
    @Override public ItemStack getGeneratorFuelSlot(Level world, BlockPos pos) { return generator(world, pos, ItemStack.EMPTY, IGeneratorBlock::getFuelSlotItem); }

    @Override
    public boolean setGeneratorFuelSlot(Level world, BlockPos pos, ItemStack stack) {
        return generator(world, pos, false, g -> g.getItemHandler() != null && MachineSlots.insert(g.getItemHandler(), 0, stack));
    }

    // ==================== Redstone ====================

    @Override
    public int getRedstoneMode(Level world, BlockPos pos) {
        IProducerBlock producer = at(world, pos, IProducerBlock.class);
        if (producer != null) return producer.getRedstoneMode().getId();
        return container(world, pos, -1, c -> (int) c.getRedstoneMode());
    }

    @Override
    public boolean setRedstoneMode(Level world, BlockPos pos, int mode) {
        if (mode < 0 || mode >= RedstoneMode.values().length) return false;
        IProducerBlock producer = at(world, pos, IProducerBlock.class);
        if (producer != null) {
            // 0.1.11.412: the machines of the mod have no such setting (an upgrade inverts their signal); it returned true
            producer.setRedstoneMode(RedstoneMode.fromId(mode));
            return producer.getRedstoneMode().getId() == mode;
        }
        return container(world, pos, false, c -> {
            c.setRedstoneMode((byte) mode);
            return true;
        });
    }

    @Override
    public RedstoneMode getRedstoneModeEnum(Level world, BlockPos pos) {
        return RedstoneMode.fromId(getRedstoneMode(world, pos));   // NONE for -1
    }

    @Override
    public void setRedstoneModeEnum(Level world, BlockPos pos, RedstoneMode mode) {
        setRedstoneMode(world, pos, mode.getId());
    }

    /** English text of the API (0.1.7.36); screens use translation keys. */
    @Override
    public String getRedstoneModeName(int mode) {
        return switch (mode) {
            case 0 -> "No redstone control";
            case 1 -> "Signal when full";
            case 2 -> "Signal when partly charged";
            case 3 -> "Signal when not full";
            case 4 -> "Signal when empty";
            case 5 -> "Redstone stops output";
            case 6 -> "Conditional output";
            case 7 -> "Redstone signal output";
            default -> "Unknown mode";
        };
    }

    @Override public boolean isEmittingRedstone(Level world, BlockPos pos) { return container(world, pos, false, IEnergyContainerBlock::shouldEmitRedstone); }
    @Override public int getRedstoneSignalStrength(Level world, BlockPos pos) { return container(world, pos, 0, IEnergyContainerBlock::getRedstoneSignalStrength); }
    @Override public boolean hasRedstoneInput(Level world, BlockPos pos) { return container(world, pos, false, IEnergyContainerBlock::hasRedstoneInput); }
    @Override public boolean isEnergyOutputEnabled(Level world, BlockPos pos) { return container(world, pos, false, IEnergyContainerBlock::shouldEmitEnergy); }

    @Override
    public boolean isRedstoneAllowed(Level world, BlockPos pos) {
        if (world.isClientSide) return true;
        BlockEntity be = world.getBlockEntity(pos);
        if (be instanceof AbstractProcessingMachineBlockEntity machine) return machine.redstoneAllowsWork();   // 0.1.11.412: always true before
        boolean signal = world.hasNeighborSignal(pos);
        if (!(be instanceof IProducerBlock producer)) return !signal;
        return switch (producer.getRedstoneMode()) {
            case FULL -> signal;
            case NOT_FULL -> !signal;
            default -> true;
        };
    }

    // ==================== Reactors ====================
    // Add-on mods use MioIcifAPI.instance().getReactorAPI() first.

    @Override
    public Optional<IMultiblockInfo> getReactorInfo(Level world, BlockPos pos) {
        IMultiblockStructure structure = world.isClientSide ? null : IMultiblockStructure.find(world, pos);
        return structure == null ? Optional.empty() : Optional.of(new StructureInfo(structure));
    }

    @Override
    public boolean isReactorController(Level world, BlockPos pos) {
        return at(world, pos, IReactorController.class) != null;
    }

    @Override
    public double getReactorTemperature(Level world, BlockPos pos) {
        return ask(world, pos, IReactorController.class, 0.0, r -> (double) r.getCurrentTemperature());
    }

    /** How full the coolant tank is, 0.0 to 1.0. */
    @Override
    public double getReactorCoolantLevel(Level world, BlockPos pos) {
        return ask(world, pos, IReactorController.class, 0.0, r -> {
            var tanks = r.getFluidHandler();
            return tanks == null || tanks.getTankCapacity(0) <= 0 ? 0.0 : (double) tanks.getFluidInTank(0).getAmount() / tanks.getTankCapacity(0);
        });
    }

    private record StructureInfo(IMultiblockStructure structure) implements IMultiblockInfo {
        @Override public boolean isStructureValid() { return structure.isValid(); }
        @Override public int getStructureBlockCount() { return structure.getStructureBlocks().size(); }
        @Override public Set<BlockPos> getStructureBlocks() { return structure.getStructureBlocks(); }
        @Override public long getFormationTime() { return structure.getFormationTime(); }
        @Override public Map<String, Object> getStructureData() { return structure.getStructureData(); }
        @Override public Set<BlockPos> getRedstonePorts() { return structure.getRedstonePorts(); }
    }
}
