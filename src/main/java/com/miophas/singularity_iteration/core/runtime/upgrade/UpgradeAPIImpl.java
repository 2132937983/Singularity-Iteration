package com.miophas.singularity_iteration.core.runtime.upgrade;

import com.miophas.singularity_iteration.core.api.machine.IProducerBlock;
import com.miophas.singularity_iteration.core.api.upgrade.IUpgradeAPI;
import com.miophas.singularity_iteration.core.api.upgrade.tile.IUpgradeItem;
import com.miophas.singularity_iteration.core.runtime.machine.MachineSlots;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.List;

/**
 * Implementation of the upgrade API.
 */
public class UpgradeAPIImpl implements IUpgradeAPI {

    private static @Nullable IProducerBlock machine(Level world, BlockPos pos) {
        return !world.isClientSide && world.getBlockEntity(pos) instanceof IProducerBlock producer ? producer : null;
    }

    @Override
    public boolean supportsUpgrades(Level world, BlockPos pos) {
        return getMaxUpgradeSlots(world, pos) > 0;
    }

    @Override
    public int getMaxUpgradeSlots(Level world, BlockPos pos) {
        IProducerBlock machine = machine(world, pos);
        return machine == null ? 0 : machine.getUpgradeSlotCount();
    }

    @Override
    public Collection<ItemStack> getInstalledUpgrades(Level world, BlockPos pos) {
        IProducerBlock machine = machine(world, pos);
        return machine == null ? List.of() : MachineSlots.upgrades(machine);
    }

    @Override
    public UpgradeType getUpgradeType(ItemStack upgrade) {
        if (upgrade.getItem() instanceof IUpgradeItem upgradeItem) {
            return upgradeItem.getApiUpgradeType();
        }
        return UpgradeType.CUSTOM;
    }

    @Override
    public IUpgradeEffect getUpgradeEffect(ItemStack upgrade) {
        if (upgrade.getItem() instanceof IUpgradeItem upgradeItem) {
            return new Effect(
                upgradeItem.getSpeedBonus(),
                upgradeItem.getEnergyBonus(),
                upgradeItem.getExtraCapacity(),
                upgradeItem.getExtraOutputSlots(),
                upgradeItem.hasAutoEject(),
                upgradeItem.hasAutoImport(),
                upgradeItem.hasRedstoneControl(),
                upgradeItem.getTierUpgrade());
        }
        return new Effect(1.0, 1.0, 0, 0, false, false, false, 0);
    }

    @Override
    public IUpgradeEffect calculateCombinedEffect(Collection<ItemStack> upgrades) {
        double speedMultiplier = 1.0;
        double energyMultiplier = 1.0;
        long extraCapacity = 0;
        int extraOutputSlots = 0;
        boolean hasAutoEject = false;
        boolean hasAutoImport = false;
        boolean hasRedstoneControl = false;
        int tierUpgrade = 0;

        for (ItemStack upgrade : upgrades) {
            IUpgradeEffect effect = getUpgradeEffect(upgrade);
            speedMultiplier *= effect.getSpeedMultiplier();
            energyMultiplier *= effect.getEnergyMultiplier();
            extraCapacity += effect.getExtraCapacity();
            extraOutputSlots += effect.getExtraOutputSlots();
            hasAutoEject |= effect.hasAutoEject();
            hasAutoImport |= effect.hasAutoImport();
            hasRedstoneControl |= effect.hasRedstoneControl();
            tierUpgrade += effect.getTierUpgrade();
        }

        return new Effect(
            speedMultiplier,
            energyMultiplier,
            extraCapacity,
            extraOutputSlots,
            hasAutoEject,
            hasAutoImport,
            hasRedstoneControl,
            tierUpgrade
        );
    }

    @Override
    public boolean installUpgrade(Level world, BlockPos pos, ItemStack upgrade) {
        return canInstallUpgrade(world, pos, upgrade) && MachineSlots.install(machine(world, pos), upgrade);
    }

    @Override
    public ItemStack removeUpgrade(Level world, BlockPos pos, int slot) {
        IProducerBlock machine = machine(world, pos);
        return machine == null ? ItemStack.EMPTY : MachineSlots.remove(machine, slot);
    }

    /** 0.1.11.423: also false for an item that no upgrade slot takes, so this and {@link #installUpgrade} agree. */
    @Override
    public boolean canInstallUpgrade(Level world, BlockPos pos, ItemStack upgrade) {
        IProducerBlock machine = machine(world, pos);
        if (machine == null || MachineSlots.upgradeSlotFor(machine, upgrade) < 0) return false;
        UpgradeType type = getUpgradeType(upgrade);
        return MachineSlots.upgrades(machine).stream().filter(installed -> getUpgradeType(installed) == type).count() < getUpgradeLimit(type);
    }

    @Override
    public int getUpgradeLimit(UpgradeType type) {
        return switch (type) {
            case OVERCLOCKER -> 16;
            case TRANSFORMER -> 4;
            case ENERGY_STORAGE -> 16;
            case EJECTOR -> 1;
            case IMPORT -> 1;
            case FLUID_EJECTOR -> 1;
            case FLUID_IMPORT -> 1;
            case REDSTONE_SIGNAL -> 1;
            case ADVANCED_CIRCUIT -> 4;
            case MOLECULAR_TRANSFORM -> 1;
            case QUANTUM_CORE -> 1;
            // The CUSTOM type has no fixed limit. The number of upgrade slots of the machine sets the real limit.
            // Return 4 as a sensible default limit, so that callers do not think that they can install billions of upgrades.
            case CUSTOM -> 4;
        };
    }

    private record Effect(double getSpeedMultiplier, double getEnergyMultiplier, long getExtraCapacity, int getExtraOutputSlots,
                          boolean hasAutoEject, boolean hasAutoImport, boolean hasRedstoneControl, int getTierUpgrade)
            implements IUpgradeEffect {}
}
