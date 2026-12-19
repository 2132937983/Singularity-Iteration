package com.miophas.singularity_iteration.core.runtime.capability;

import com.miophas.singularity_iteration.core.api.kinetic.IKineticStorage;
import com.miophas.singularity_iteration.core.api.heat.IHeatStorage;
import com.miophas.singularity_iteration.core.api.util.BoundedUnits;
import com.miophas.singularity_iteration.core.api.capability.IMioIcifCapabilities;
import com.miophas.singularity_iteration.core.api.energy.ICableTier;
import com.miophas.singularity_iteration.core.api.energy.tile.IEnergyConductor;
import com.miophas.singularity_iteration.core.runtime.heat.HeatStorage;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Implementation of the mio_icif capability API: factories, so that add-ons can create capabilities of their own.
 *
 * <p>0.1.11.423: the EU, heat and kinetic storages share {@link Amount} (each had its own copy of it), and the capabilities
 * that only hold values are records.
 */
public class MioIcifCapabilitiesImpl implements IMioIcifCapabilities {

    @Override
    public IEUStorage createEUStorage(long capacity, long maxReceive, long maxExtract, ICableTier tier) {
        return new EUStorage(capacity, maxReceive, maxExtract, tier, null, null);
    }

    @Override
    public IEUStorage createEUStorage(long capacity, long maxReceive, long maxExtract, ICableTier tier, Direction[] inputSides, Direction[] outputSides) {
        return new EUStorage(capacity, maxReceive, maxExtract, tier, inputSides, outputSides);
    }

    @Override
    public IHeatStorage createHeatStorage(long capacity, long maxOutput) {
        return new Heat(capacity, maxOutput, maxOutput, 20, 1000, 0.01f);
    }

    @Override
    public IHeatStorage createHeatStorage(long capacity, long maxReceive, long maxExtract, int baseTemp, int maxTemp, float lossFactor) {
        return new Heat(capacity, maxReceive, maxExtract, baseTemp, maxTemp, lossFactor);
    }

    @Override
    public IKineticStorage createKineticStorage(long capacity, long maxOutput) {
        return new Kinetic(capacity, maxOutput, maxOutput, 10000, 0.005f);
    }

    @Override
    public IKineticStorage createKineticStorage(long capacity, long maxReceive, long maxExtract, int maxRPM, float frictionFactor) {
        return new Kinetic(capacity, maxReceive, maxExtract, maxRPM, frictionFactor);
    }

    @Override
    public ICapabilityElectricItem createElectricItem(long maxCharge, long transferLimit, int tier, boolean canProvide) {
        return new ElectricItem(maxCharge, transferLimit, tier, canProvide);
    }

    @Override
    public IUpgradeItem createUpgradeItem(String type, double speedMultiplier, double energyMultiplier,
                                          int extraStorage, boolean autoEject, boolean autoImport, int tierUpgrade) {
        return new Upgrade(type, speedMultiplier, energyMultiplier, extraStorage, autoEject, autoImport, tierUpgrade);
    }

    @Override public ITransformerCapability createTransformer(boolean isStepUp, ICableTier lowTier, ICableTier highTier) { return new Transformer(isStepUp, lowTier, highTier); }
    @Override public IPipeCapability createPipe(IPipeCapability.PipeType pipeType, int transferRate) { return new Pipe(pipeType, transferRate); }
    @Override public IWeaponCapability createWeapon(float damage, float range, long energyPerShot, boolean isRanged) { return new Weapon(damage, range, energyPerShot, isRanged); }
    @Override public ISolarHelmetCapability createSolarHelmet(long generationRate, boolean requiresSky, boolean isDayOnly) { return new SolarHelmet(generationRate, requiresSky, isDayOnly); }
    @Override public IJetpackCapability createJetpack(float thrust, long energyPerTickFlying) { return new Jetpack(thrust, energyPerTickFlying); }
    @Override public IFluidCellCapability createFluidCell(int capacity) { return new FluidCell(capacity); }

    @Override
    public IEnergyConverterCapability createEnergyConverter(IEnergyConverterCapability.EnergyType inputType, IEnergyConverterCapability.EnergyType outputType, double conversionRatio) {
        return new EnergyConverter(inputType, outputType, conversionRatio);
    }

    @Override public IHeatStorage adaptHeatStorage(Object blockEntity) { return HeatCapabilityAdapter.wrap(blockEntity); }
    @Override public IKineticStorage adaptKineticStorage(Object blockEntity) { return KineticCapabilityAdapter.wrap(blockEntity); }

    private static void check(boolean valid, String message) {
        if (!valid) throw new IllegalArgumentException(message);
    }

    // ==================== Storages ====================

    /**
     * An amount from 0 to its capacity, with a limit for each move. Safe from several threads: each change is one
     * compare-and-set. Before 0.1.11.423 it gave up after 16 tries and wrote the value over the others' changes.
     */
    private abstract static class Amount {
        private final AtomicLong stored = new AtomicLong();
        private volatile long capacity;
        private final long maxReceive, maxExtract;

        Amount(long capacity, long maxReceive, long maxExtract) {
            check(maxReceive >= 0, "maxReceive cannot be negative");
            check(maxExtract >= 0, "maxExtract cannot be negative");
            this.capacity = capacity;
            this.maxReceive = maxReceive;
            this.maxExtract = maxExtract;
        }

        final long stored() { return stored.get(); }
        final long capacity() { return capacity; }
        public long getMaxReceive() { return maxReceive; }
        public long getMaxExtract() { return maxExtract; }

        final long receive(long amount, boolean simulate) {
            while (true) {
                long now = stored.get(), moved = Math.min(capacity - now, Math.min(maxReceive, amount));
                if (moved <= 0) return 0;
                if (simulate || stored.compareAndSet(now, now + moved)) return moved;
            }
        }

        final long extract(long amount, boolean simulate) {
            while (true) {
                long now = stored.get(), moved = Math.min(now, Math.min(maxExtract, amount));
                if (moved <= 0) return 0;
                if (simulate || stored.compareAndSet(now, now - moved)) return moved;
            }
        }

        final void set(long amount) { stored.set(BoundedUnits.clamp(amount, capacity)); }

        final void resize(long newCapacity) {
            capacity = Math.max(0, newCapacity);
            stored.updateAndGet(now -> BoundedUnits.clamp(now, capacity));
        }
    }

    private static final class EUStorage extends Amount implements IEUStorage {
        private final ICableTier tier;
        private final Set<Direction> inputs, outputs;   // empty: every side

        EUStorage(long capacity, long maxReceive, long maxExtract, ICableTier tier, Direction[] inputSides, Direction[] outputSides) {
            super(capacity, maxReceive, maxExtract);
            check(capacity > 0, "capacity must be positive");
            check(tier != null, "tier cannot be null");
            this.tier = tier;
            inputs = sides(inputSides);
            outputs = sides(outputSides);
        }

        private static Set<Direction> sides(Direction[] sides) {
            return sides == null || sides.length == 0 ? EnumSet.noneOf(Direction.class) : EnumSet.copyOf(Arrays.asList(sides));
        }

        @Override public long getStored() { return stored(); }
        @Override public long getCapacity() { return capacity(); }
        @Override public long receiveEnergy(long amount, boolean simulate) { return receive(amount, simulate); }
        @Override public long extractEnergy(long amount, boolean simulate) { return extract(amount, simulate); }
        @Override public ICableTier getTier() { return tier; }
        @Override public boolean canReceiveFrom(Direction side) { return inputs.isEmpty() || inputs.contains(side); }
        @Override public boolean canExtractTo(Direction side) { return outputs.isEmpty() || outputs.contains(side); }
        @Override public void setStored(long amount) { set(amount); }
        @Override public void setCapacity(long capacity) { throw new UnsupportedOperationException("setCapacity not supported"); }
    }

    private static final class Heat extends Amount implements IHeatStorage {
        private final int baseTemp, maxTemp;
        private final float lossFactor;

        Heat(long capacity, long maxReceive, long maxExtract, int baseTemp, int maxTemp, float lossFactor) {
            super(capacity, maxReceive, maxExtract);
            check(capacity > 0, "capacity must be positive");
            this.baseTemp = baseTemp;
            this.maxTemp = maxTemp;
            this.lossFactor = lossFactor;
        }

        @Override public long getHeatStored() { return stored(); }
        @Override public long getMaxHeatStored() { return capacity(); }
        @Override public long receiveHeat(long amount, boolean simulate) { return receive(amount, simulate); }
        @Override public long extractHeat(long amount, boolean simulate) { return extract(amount, simulate); }
        @Override public boolean canExtractHeat() { return getMaxExtract() > 0 && stored() > 0; }
        @Override public boolean canReceiveHeat() { return getMaxReceive() > 0 && stored() < capacity(); }
        @Override public int getTemperature() { return BoundedUnits.gauge(stored(), capacity(), baseTemp, maxTemp); }
        @Override public boolean isOverheated() { return getTemperature() >= 800; }
        @Override public long getHeatLossPerTick() { return (long) (Math.max(0, getTemperature() - baseTemp) * lossFactor); }
        @Override public void setHeat(long heat) { set(heat); }
        @Override public void setCapacity(long capacity) { resize(capacity); }
    }

    private static final class Kinetic extends Amount implements IKineticStorage {
        private final int maxRPM;
        private final float frictionFactor;

        Kinetic(long capacity, long maxReceive, long maxExtract, int maxRPM, float frictionFactor) {
            super(capacity, maxReceive, maxExtract);
            check(capacity >= 0, "capacity cannot be negative");
            this.maxRPM = maxRPM;
            this.frictionFactor = frictionFactor;
        }

        @Override public long getKineticStored() { return stored(); }
        @Override public long getMaxKineticStored() { return capacity(); }
        @Override public long receiveKinetic(long amount, boolean simulate) { return receive(amount, simulate); }
        @Override public long extractKinetic(long amount, boolean simulate) { return extract(amount, simulate); }
        @Override public boolean canExtractKinetic() { return getMaxExtract() > 0 && stored() > 0; }
        @Override public boolean canReceiveKinetic() { return getMaxReceive() > 0 && stored() < capacity(); }
        @Override public int getRPM() { return BoundedUnits.gauge(stored(), capacity(), 0, maxRPM); }
        @Override public boolean isOverspeed() { return getRPM() >= maxRPM * 80 / 100; }
        @Override public long getKineticLossPerTick() { return stored() <= 0 ? 0 : Math.max(1, (long) (stored() * frictionFactor)); }
        @Override public void setKinetic(long kinetic) { set(kinetic); }
        @Override public void applyFrictionLoss() { extractKinetic(getKineticLossPerTick(), false); }
    }

    // ==================== Items ====================

    private record ElectricItem(long maxCharge, long transferLimit, int tier, boolean canProvide) implements ICapabilityElectricItem {
        ElectricItem {
            check(maxCharge > 0, "maxCharge must be positive");
            check(transferLimit > 0, "transferLimit must be positive");
            check(tier >= 0, "tier cannot be negative");
        }

        @Override public long getMaxCharge(ItemStack stack) { return maxCharge; }
        @Override public long getTransferLimit(ItemStack stack) { return transferLimit; }
        @Override public int getTier(ItemStack stack) { return tier; }
        @Override public boolean canProvideEnergy(ItemStack stack) { return canProvide; }

        @Override
        public long charge(ItemStack stack, long amount, int tier, boolean ignoreTransferLimit, boolean simulate) {
            // 0.1.11.194 (T1, I-06): one item at a time (a stack of N gained N times the charge), and no tier gate: it
            // was inverted (a stronger charger was refused), and tiers do not gate charging in SI
            if (amount <= 0 || stack.isEmpty() || stack.getCount() != 1) return 0;

            long currentCharge = BatteryBridge.getCharge(stack);
            long canCharge = Math.min(maxCharge - currentCharge, amount);
            if (!ignoreTransferLimit) {
                canCharge = Math.min(canCharge, transferLimit);
            }
            if (canCharge <= 0) return 0;

            if (!simulate) {
                BatteryBridge.setCharge(stack, currentCharge + canCharge, maxCharge);
            }
            return canCharge;
        }

        @Override
        public long discharge(ItemStack stack, long amount, int tier, boolean ignoreTransferLimit, boolean externally, boolean simulate) {
            if (amount <= 0 || stack.isEmpty() || stack.getCount() != 1) return 0;   // 0.1.11.194 (T1, I-06)
            if (!canProvide && externally) return 0;

            long currentCharge = BatteryBridge.getCharge(stack);
            long canDischarge = Math.min(currentCharge, amount);
            if (!ignoreTransferLimit) {
                canDischarge = Math.min(canDischarge, transferLimit);
            }
            if (canDischarge <= 0) return 0;

            if (!simulate) {
                BatteryBridge.setCharge(stack, currentCharge - canDischarge, maxCharge);
            }
            return canDischarge;
        }

        /**
         * Gets the current charge of the item.
         */
    }

    private record Upgrade(String getUpgradeType, double getSpeedMultiplier, double getEnergyMultiplier, int getExtraEnergyStorage,
                           boolean hasAutoEject, boolean hasAutoImport, int getTierUpgrade) implements IUpgradeItem {
        Upgrade {
            check(getUpgradeType != null && !getUpgradeType.isEmpty(), "type cannot be null or empty");
            check(getSpeedMultiplier >= 0, "speedMultiplier cannot be negative");
            check(getEnergyMultiplier >= 0, "energyMultiplier cannot be negative");
            check(getExtraEnergyStorage >= 0, "extraEnergyStorage cannot be negative");
            check(getTierUpgrade >= 0, "tierUpgrade cannot be negative");
        }
    }

    private record Weapon(float getDamage, float getRange, long getEnergyPerShot, boolean isRanged) implements IWeaponCapability {}
    private record SolarHelmet(long getGenerationRate, boolean requiresSky, boolean isDayOnly) implements ISolarHelmetCapability {}

    private record Jetpack(float getThrust, long getEnergyPerTickFlying) implements IJetpackCapability {
        @Override public JetpackMode getMode() { return JetpackMode.OFF; }
    }

    /** 0.1.11.423: a fluid is its kind and its data; a potion-like fluid lost its data here and mixed with others of its kind. */
    private static final class FluidCell implements IFluidCellCapability {
        private final int capacity;
        private FluidStack fluid = FluidStack.EMPTY;

        FluidCell(int capacity) { this.capacity = capacity; }

        @Override public int getCapacity() { return capacity; }
        @Override public FluidStack getFluid() { return fluid.copy(); }
        @Override public boolean canHoldFluid(Fluid f) { return true; }

        @Override
        public int fill(FluidStack added, boolean simulate) {
            if (added.isEmpty() || !fluid.isEmpty() && !FluidStack.isSameFluidSameComponents(fluid, added)) return 0;
            int accepted = Math.max(0, Math.min(capacity - fluid.getAmount(), added.getAmount()));
            if (!simulate && accepted > 0) fluid = added.copyWithAmount(fluid.getAmount() + accepted);
            return accepted;
        }

        @Override
        public FluidStack drain(int amount, boolean simulate) {
            int drained = Math.min(fluid.getAmount(), amount);
            if (drained <= 0) return FluidStack.EMPTY;
            FluidStack result = fluid.copyWithAmount(drained);
            if (!simulate) fluid = drained == fluid.getAmount() ? FluidStack.EMPTY : fluid.copyWithAmount(fluid.getAmount() - drained);
            return result;
        }
    }

    // ==================== Blocks ====================

    private record Transformer(boolean isStepUp, ICableTier getLowTier, ICableTier getHighTier) implements ITransformerCapability {
        @Override public ICableTier getInputTier() { return isStepUp ? getLowTier : getHighTier; }
        @Override public ICableTier getOutputTier() { return isStepUp ? getHighTier : getLowTier; }
        @Override public long getBufferAmount() { return 0; }
        @Override public long getBufferCapacity() { return getLowTier.getPowerRating() * 10; }
    }

    private record Pipe(PipeType getPipeType, int getTransferRate) implements IPipeCapability {
        @Override public Set<Direction> getConnections() { return Set.of(Direction.values()); }
        @Override public boolean isExtracting(Direction side) { return false; }
    }

    private record EnergyConverter(EnergyType getInputType, EnergyType getOutputType, double getConversionRatio) implements IEnergyConverterCapability {
        @Override public ICableTier getInputCableTier() { return IEnergyConductor.LV_TIER; }
        @Override public ICableTier getOutputCableTier() { return IEnergyConductor.LV_TIER; }
        @Override public long getBufferAmount() { return 0; }
        @Override public long getBufferCapacity() { return 0; }
    }

    // ========== Heat storage adapter ==========

    /** Typed bridge: the smaller heat API does not declare transfer-limit getters. */
    private static final class HeatCapabilityAdapter implements IHeatStorage {
        static IHeatStorage wrap(Object target) {
            if (target instanceof IHeatStorage capability) return capability;
            if (target instanceof com.miophas.singularity_iteration.core.api.heat.IHeatStorage storage)
                return new HeatCapabilityAdapter(storage);
            return null;
        }

        private final com.miophas.singularity_iteration.core.api.heat.IHeatStorage target;
        private HeatCapabilityAdapter(com.miophas.singularity_iteration.core.api.heat.IHeatStorage target) { this.target = target; }
        @Override public long getHeatStored() { return target.getHeatStored(); }
        @Override public long getMaxHeatStored() { return target.getMaxHeatStored(); }
        @Override public long receiveHeat(long amount, boolean simulate) { return target.receiveHeat(amount, simulate); }
        @Override public long extractHeat(long amount, boolean simulate) { return target.extractHeat(amount, simulate); }
        @Override public boolean canExtractHeat() { return target.canExtractHeat(); }
        @Override public boolean canReceiveHeat() { return target.canReceiveHeat(); }
        @Override public int getTemperature() { return target.getTemperature(); }
        @Override public boolean isOverheated() { return target.isOverheated(); }
        @Override public long getHeatLossPerTick() { return target.getHeatLossPerTick(); }
        // Numeric storage exposes nominal limits; otherwise use the current simulated allowance.
        @Override public long getMaxReceive() {
            return target instanceof HeatStorage storage
                ? storage.getMaxReceive() : target.receiveHeat(Long.MAX_VALUE, true);
        }
        @Override public long getMaxExtract() {
            return target instanceof HeatStorage storage
                ? storage.getMaxExtract() : target.extractHeat(Long.MAX_VALUE, true);
        }
    }
    // ========== Kinetic storage adapter ==========

    /** 0.1.11.386: direct calls; the reflection it used before turned every failure of the storage into 0. */
    private record KineticCapabilityAdapter(com.miophas.singularity_iteration.core.api.kinetic.IKineticStorage target) implements IKineticStorage {
        static IKineticStorage wrap(Object target) {
            if (target instanceof IKineticStorage capability) return capability;
            return target instanceof com.miophas.singularity_iteration.core.api.kinetic.IKineticStorage storage ? new KineticCapabilityAdapter(storage) : null;
        }

        @Override public long getKineticStored() { return target.getKineticStored(); }
        @Override public long getMaxKineticStored() { return target.getMaxKineticStored(); }
        @Override public long receiveKinetic(long maxReceive, boolean simulate) { return target.receiveKinetic(maxReceive, simulate); }
        @Override public long extractKinetic(long maxExtract, boolean simulate) { return target.extractKinetic(maxExtract, simulate); }
        @Override public boolean canExtractKinetic() { return target.canExtractKinetic(); }
        @Override public boolean canReceiveKinetic() { return target.canReceiveKinetic(); }
        @Override public int getRPM() { return target.getRPM(); }
        @Override public boolean isOverspeed() { return target.isOverspeed(); }
        @Override public long getKineticLossPerTick() { return target.getKineticLossPerTick(); }
        @Override public long getMaxReceive() { return target.getMaxReceive(); }
        @Override public long getMaxExtract() { return target.getMaxExtract(); }
    }
}
