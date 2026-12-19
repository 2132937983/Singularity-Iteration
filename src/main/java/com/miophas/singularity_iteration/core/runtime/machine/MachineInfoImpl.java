package com.miophas.singularity_iteration.core.runtime.machine;

import com.miophas.singularity_iteration.core.api.energy.ICableTier;
import com.miophas.singularity_iteration.core.api.energy.tile.IEnergyConductor;
import com.miophas.singularity_iteration.core.api.energy.IEnergyStorageAccess;
import com.miophas.singularity_iteration.core.api.machine.*;
import com.miophas.singularity_iteration.core.api.machine.IMachineAPI.IMachineConfiguration;
import com.miophas.singularity_iteration.core.api.machine.IMachineAPI.MachineType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * What {@code IMachineAPI} tells about one machine. It reads the block entity each time, so it stays current.
 *
 * <p>0.1.11.423: one class for every kind (there were five). A block entity can be several kinds at once: nearly every
 * generator is an energy block too, and the old class for energy blocks knew nothing of generators, so it gave 0 EU/t,
 * no fuel and nothing generated.
 */
final class MachineInfoImpl implements IMachineInfo, IMachineConfiguration {
    private final Level world;
    private final BlockPos pos;
    private final BlockEntity be;
    private final @Nullable IEnergyBlock energy;
    private final @Nullable IProducerBlock producer;
    private final @Nullable IGeneratorBlock generator;

    private MachineInfoImpl(Level world, BlockPos pos, BlockEntity be) {
        this.world = world;
        this.pos = pos;
        this.be = be;
        energy = be instanceof IEnergyBlock e ? e : null;
        producer = be instanceof IProducerBlock p ? p : null;
        generator = be instanceof IGeneratorBlock g ? g : null;
    }

    static boolean isMachine(@Nullable BlockEntity be) {
        return be instanceof IEnergyBlock || be instanceof IGeneratorBlock || be instanceof IProducerBlock || be instanceof IPipeBlock
            || be instanceof IHeatGeneratorBlock || be instanceof IKineticGeneratorBlock;
    }

    /** The machine at {@code pos} on the server, or null. */
    static @Nullable MachineInfoImpl at(Level world, BlockPos pos) {
        BlockEntity be = world.isClientSide ? null : world.getBlockEntity(pos);
        return isMachine(be) ? new MachineInfoImpl(world, pos, be) : null;
    }

    @Override public Level getWorld() { return world; }
    @Override public BlockPos getPos() { return pos; }

    @Override public MachineType getMachineType() { return typeOf(be); }

    /** The type the block entity names itself, else what {@link MachineTypes} knows. */
    static MachineType typeOf(BlockEntity be) {
        MachineType own = be instanceof IEnergyBlock block ? block.getMachineType() : null;
        return own == null || own == MachineType.CUSTOM ? MachineTypes.of(be) : own;
    }

    // ==================== Energy ====================

    private @Nullable IEnergyStorageAccess storage() {
        return energy != null ? energy.getEnergyStorage() : producer != null ? producer.getEnergyStorage() : null;
    }

    @Override public long getStoredEnergy() { var s = storage(); return s == null ? 0 : s.getAmount(); }
    @Override public long getMaxEnergy() { var s = storage(); return s == null ? 0 : s.getCapacity(); }
    @Override public long getEnergyCapacity() { return getMaxEnergy(); }
    @Override public long getMaxReceive() { var s = storage(); return s == null ? 0 : s.getMaxReceive(); }
    @Override public long getMaxExtract() { var s = storage(); return s == null ? 0 : s.getMaxExtract(); }

    @Override
    public ICableTier getCableTier() {
        var s = storage();
        ICableTier tier = s != null ? s.getCableTier() : generator != null ? generator.getCableTier() : null;
        return tier == null ? IEnergyConductor.LV_TIER : tier;
    }

    /** 0.1.11.35: what Jade and the overclocker panel show; of a generator, what it makes. */
    @Override
    public long getEnergyPerTick() {
        return producer != null ? producer.getDisplayedEnergyPerTick() : generator != null ? generator.getPowerOutput() : 0;
    }

    @Override
    public long getBaseEnergyPerTick() {
        return producer != null ? producer.getEnergyPerTick() : generator != null ? generator.getPowerOutput() : 0;
    }

    // ==================== Work ====================

    /** 0.1.11.412: a generator that makes energy is working too. */
    @Override
    public boolean isWorking() {
        return switch (be) {
            case ITransformerBlock transformer -> true;
            case IEnergyConverter converter -> true;
            case IProducerBlock machine -> machine.isWorking();
            case IGeneratorBlock machine -> machine.isGenerating();
            case IHeatGeneratorBlock machine -> machine.isGenerating();
            case IKineticGeneratorBlock machine -> machine.isGenerating();
            case IPipeBlock pipe -> !pipe.isBlocked();
            default -> false;
        };
    }

    @Override public int getProgress() { return producer == null ? 0 : producer.getProgress(); }
    @Override public int getMaxProgress() { return producer == null ? 0 : producer.getMaxProgress(); }
    @Override public int getBaseProgress() { return producer == null ? 0 : producer.getBaseMaxProgress(); }

    @Override
    public long getRuntimeTicks() {
        return producer != null ? producer.getProgress() : generator != null ? Math.max(0, generator.getMaxBurnTime() - generator.getBurnTime()) : 0;
    }

    @Override
    public long getTotalProcessed() {
        return producer != null ? producer.getTotalProcessed() : generator != null ? generator.getTotalGenerated() : 0;
    }

    // ==================== Items ====================

    private List<ItemStack> items(int[] slots) {
        List<ItemStack> found = new ArrayList<>();
        IItemHandler items = producer.getItemHandler();
        if (items != null) for (int slot : slots) if (!items.getStackInSlot(slot).isEmpty()) found.add(items.getStackInSlot(slot));
        return found;
    }

    private ItemStack first(int[] slots) {
        IItemHandler items = producer.getItemHandler();
        return items == null || slots.length == 0 ? ItemStack.EMPTY : items.getStackInSlot(slots[0]);
    }

    @Override
    public ItemStack getInputItem() {
        if (producer != null) return first(producer.getSlotLayout().getInputSlots());
        return generator == null ? ItemStack.EMPTY : generator.getFuelSlotItem();
    }

    @Override
    public ItemStack getOutputItem() {
        return producer == null ? ItemStack.EMPTY : first(producer.getSlotLayout().getOutputSlots());
    }

    @Override
    public Collection<ItemStack> getInputItems() {
        if (producer != null) return items(producer.getSlotLayout().getInputSlots());
        return getInputItem().isEmpty() ? List.of() : List.of(getInputItem());
    }

    @Override
    public Collection<ItemStack> getOutputItems() {
        return producer == null ? List.of() : items(producer.getSlotLayout().getOutputSlots());
    }

    @Override
    public int getSlotCount() {
        if (producer != null) return producer.getContainerSize();
        IItemHandler items = generator == null ? null : generator.getItemHandler();
        return items == null ? 0 : items.getSlots();
    }

    // ==================== Upgrades ====================

    private @Nullable IMachineUpgradeStats stats() { return producer == null ? null : producer.getUpgradeStats(); }

    @Override public double getSpeedMultiplier() { var s = stats(); return s == null ? 1 : 1 / s.getProcessTimeMultiplier(); }
    @Override public double getEnergyMultiplier() { var s = stats(); return s == null ? 1 : s.getEnergyUsageMultiplier(); }
    @Override public boolean supportsUpgrades() { return producer != null && producer.getUpgradeSlotCount() > 0; }
    @Override public Collection<ItemStack> getInstalledUpgrades() { return producer == null ? List.of() : MachineSlots.upgrades(producer); }
}
