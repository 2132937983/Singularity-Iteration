package com.miophas.singularity_iteration.common.blockentity.generator;

import com.miophas.singularity_iteration.core.platform.neoforge.LegacyNbt;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.api.energy.grid.*;
import com.miophas.singularity_iteration.core.runtime.energy.grid.*;
import com.miophas.singularity_iteration.core.api.energy.ICableTier;
import com.miophas.singularity_iteration.core.api.machine.IGeneratorBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.List;

@SuppressWarnings("null")
public class mio_icif_experience_generator extends AbstractEnergyBlockEntity implements com.miophas.singularity_iteration.core.api.machine.IComparatorSource, com.miophas.singularity_iteration.core.api.energy.grid.IGridDispatch, com.miophas.singularity_iteration.common.area.WorkAreaProvider, IGeneratorBlock {

    /**
     * 0.1.11.13: the numbers of a model. The basic and the advanced generator were two copies of the same class; the
     * advanced one now extends this one with its own profile.
     */
    protected record Profile(long capacity, long maxExtract, CableTier tier, long production, int scanRange, int valueScale) {}
    protected static final Profile BASIC = new Profile(1000000L, 512L, CableTier.HV, 160L, 5, 1);
    protected static final long MAX_ENERGY_RECEIVE = 0L;
    protected final Profile profile;
    private static final double CONSUME_DISTANCE_SQ = 1.0D;

    protected int fuel = 0;
    private long scexFuelCredit;
    private final com.miophas.singularity_iteration.core.runtime.energy.WorldFuelCollection scexCollector = new com.miophas.singularity_iteration.core.runtime.energy.WorldFuelCollection();
    private boolean isWorking = false;

    public mio_icif_experience_generator(BlockPos pos, BlockState state) {
        this(pos, state, mio_icif_block_entities.EXPERIENCE_GENERATOR_ENTITY_TYPE.get(), BASIC);
    }

    protected mio_icif_experience_generator(BlockPos pos, BlockState state, net.minecraft.world.level.block.entity.BlockEntityType<?> type, Profile profile) {
        super(pos, state, type, profile.capacity(), MAX_ENERGY_RECEIVE, profile.maxExtract(), profile.tier());
        this.profile = profile;
        setAsPowerSource(profile.production());
    }

    /** 0.1.11.19: the chart of the output for the screen (EU/t, marked when orbs were taken) and the last tick's EU. */
    private final com.miophas.singularity_iteration.common.energy.Recorder chart = new com.miophas.singularity_iteration.common.energy.Recorder();
    private long lastEu;
    public com.miophas.singularity_iteration.common.energy.Recorder getChart() { return chart; }
    public long getLastEu() { return lastEu; }
    public int getScanRange() { return profile.scanRange(); }
    public long getProduction() { return profile.production(); }

    private void record(Level level, int fuelBefore, int fuelAfterCollect, long eu) {
        lastEu = eu;
        if (fuelAfterCollect > fuelBefore) chart.mark(1);
        chart.tick(level.getGameTime(), eu);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_experience_generator blockEntity) {
        if (level.isClientSide()) {
            return;
        }

        blockEntity.scexTickStoredFuel(level, pos);
    }

    /** 0.1.11.11: take no more fuel while the storage is full or {@value #FUEL_STOCK} is already stocked. */
    private static final int FUEL_STOCK = 1000;
    private int fuelLimit() {
        return energyStorage.getAmount() >= energyStorage.getCapacity() ? 0 : FUEL_STOCK;
    }

    private void scexTickStoredFuel(Level level, BlockPos pos) {
        if (!(level instanceof net.minecraft.server.level.ServerLevel server) || !server.getServer().isSameThread()) return;
        int previousFuel = fuel;
        long previousCredit = scexFuelCredit;
        if (com.miophas.singularity_iteration.common.energy.GeneratorOutput.multiplier(this) == 0) return;                      // 0.1.8.4: switched off in the config
        fuel = scexCollector.experience(server, pos, profile.scanRange(), fuel, fuelLimit());
        int collected = fuel;
        var step = com.miophas.singularity_iteration.core.runtime.energy.StoredFuelGeneration.tick(energyStorage, fuel, scexFuelCredit,
            com.miophas.singularity_iteration.common.energy.GeneratorOutput.rate(this, profile.production()));   // 0.1.8.4 output multiplier
        fuel = Math.toIntExact(step.fuelRemaining());
        scexFuelCredit = step.bufferedEnergy();
        boolean wasWorking = isWorking;
        isWorking = step.generated() > 0;
        record(level, previousFuel, collected, step.generated());
        if (wasWorking != isWorking) updateBlockState(isWorking);
        if (previousFuel != fuel || previousCredit != scexFuelCredit || wasWorking != isWorking || step.generated() > 0) setChanged();
    }


    private void updateBlockState(boolean working) {
        if (level == null || level.isClientSide()) {
            return;
        }
        BlockState currentState = level.getBlockState(worldPosition);
        if (currentState.getBlock().getStateDefinition().getProperty("active") instanceof net.minecraft.world.level.block.state.properties.BooleanProperty active
                && currentState.getValue(active) != working) {
            level.setBlock(worldPosition, currentState.setValue(active, working), 3);
        }
    }

    @Override
    public double getOfferedEnergy() {
        return 0;   // 0.1.11.271: the independent network takes the energy, not the old IEnergySource calls
    }

    @Override
    public int getSourceTier() {
        return 0;
    }

    public long getEnergyStored() {
        return energyStorage.getAmount();
    }

    public long getEnergyCapacity() {
        return energyStorage.getCapacity();
    }

    public int getFuel() {
        return fuel;
    }

    public boolean isWorking() {
        return isWorking;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Fuel", fuel);
        tag.putLong("Energy", energyStorage.getAmount());
        tag.putBoolean("IsWorking", isWorking);
        tag.putLong("scex_fuel_credit_eu", scexFuelCredit);
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        fuel = Math.max(0, tag.getIntOr("Fuel", 0));
        scexFuelCredit = com.miophas.singularity_iteration.core.api.util.BoundedUnits.clamp(tag.getLongOr("scex_fuel_credit_eu", 0L), profile.production() - 1);
        // The parent's lowercase energy + fraction is authoritative in the controlled format.
        if (com.miophas.singularity_iteration.common.util.SavedTagAccess.contains(tag, "Energy", net.minecraft.nbt.Tag.TAG_LONG)
                && !LegacyNbt.hasAnyNumeric(tag, "energy")) {
            energyStorage.setEnergy(tag.getLongOr("Energy", 0L));
            energyStorage.scexLoadFraction(tag.getLongOr("scex_energy_fraction", 0L));
        }
        if (com.miophas.singularity_iteration.common.util.SavedTagAccess.contains(tag, "IsWorking", net.minecraft.nbt.Tag.TAG_BYTE)) {
            isWorking = tag.getBooleanOr("IsWorking", false);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var tag = super.getUpdateTag(registries);
        tag.putInt("Fuel", fuel);
        tag.putLong("scex_fuel_credit_eu", scexFuelCredit);
        tag.putBoolean("IsWorking", isWorking);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.handleUpdateTag(tag, registries);
        fuel = Math.max(0, tag.getIntOr("Fuel", 0));
        scexFuelCredit = com.miophas.singularity_iteration.core.api.util.BoundedUnits.clamp(tag.getLongOr("scex_fuel_credit_eu", 0L), profile.production() - 1);
        isWorking = tag.getBooleanOr("IsWorking", false);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.siteration.experience_generator");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new com.miophas.singularity_iteration.common.menu.generator.ExperienceGeneratorMenu(containerId, playerInventory, this);
    }

    @Override
    public ICableTier getCableTier() {
        return profile.tier();
    }

    @Override
    public boolean isBurning() {
        return isWorking;
    }

    @Override
    public int getBurnTime() {
        return fuel;
    }

    @Override
    public int getMaxBurnTime() {
        return fuel;
    }

    @Override
    public long getPowerOutput() {
        return profile.production();
    }

    @Override
    public ItemStack getFuelSlotItem() {
        return ItemStack.EMPTY;
    }

    @Override
    public ItemStack getChargeSlotItem() {
        return ItemStack.EMPTY;
    }

    @Override
    public IItemHandler getItemHandler() {
        return null;
    }

    @Override
    public int getDefaultBurnTime() {
        return fuel;
    }

    @Override
    public void setBurnTime(int ticks) {
        this.fuel = Math.max(0, ticks);
        this.setChanged();
    }

    @Override
    public java.util.List<com.miophas.singularity_iteration.common.area.WorkArea> workAreas() {
        return java.util.List.of(com.miophas.singularity_iteration.common.area.WorkArea.cube(worldPosition, profile.scanRange(), com.miophas.singularity_iteration.common.area.WorkArea.COLLECT));
    }

    /** 0.1.10.22 (G3): burns fuel only while the grid takes its energy, so the merit order uses it after the must-run sources. */
    @Override
    public com.miophas.singularity_iteration.core.api.energy.grid.DispatchClass dispatchClass() { return com.miophas.singularity_iteration.core.api.energy.grid.DispatchClass.DISPATCHABLE; }

    /** 0.1.11.13: comparator by the share of the energy storage filled. */
    @Override
    public int comparatorSignal() {
        return com.miophas.singularity_iteration.core.api.machine.IComparatorSource.fill(energyStorage.getAmount(), energyStorage.getCapacity());
    }
}
