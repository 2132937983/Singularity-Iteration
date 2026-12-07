package com.miophas.singularity_iteration.common.blockentity.generator;

import com.miophas.singularity_iteration.core.platform.neoforge.LegacyNbt;
import com.miophas.singularity_iteration.common.block.BlockStorageData;
import com.miophas.singularity_iteration.common.registry.TransferCapabilities;

import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractGeneratorBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.common.block.generator.mio_icif_Block_Advanced_Semifluid_Generator;
import com.miophas.singularity_iteration.common.item.cell.mio_icif_cells;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

@SuppressWarnings("null")
public class mio_icif_advanced_semifluid_generator extends AbstractGeneratorBlockEntity {

    public static final int SLOT_COUNT = 3;
    public static final int FUEL_BUCKET_SLOT = 0;
    public static final int EMPTY_BUCKET_SLOT = 1;
    public static final int BATTERY_SLOT = 2;

    public static final int FUEL_CAPACITY = 30000;
    public static final int FUEL_PER_BUCKET = 1000;
    public static final long ENERGY_PER_BUCKET = 24000L;

    public static final long ENERGY_GENERATION_RATE = 36L;

    public static final long ENERGY_CAPACITY = 100000L;
    public static final long MAX_RECEIVE = 0L;
    public static final long MAX_EXTRACT = 128L;

    protected final FluidTank fuelTank;
    private long scexFuelCredit;

    private int currentFuelBurning = 0;
    private int currentFuelEnergyGenerated = 0;

    public mio_icif_advanced_semifluid_generator(BlockPos pos, BlockState state) {
        this(pos, state, null);
    }

    public mio_icif_advanced_semifluid_generator(BlockPos pos, BlockState state, BlockEntityType<?> type) {
        super(pos, state, type != null ? type : mio_icif_block_entities.ADVANCED_SEMIFLUID_GENERATOR_ENTITY_TYPE.get(),
            SlotLayout.builder().extra(2).battery().build(), ENERGY_GENERATION_RATE, ENERGY_CAPACITY, MAX_RECEIVE, MAX_EXTRACT, CableTier.MV);

        // 0.1.11.12: every semifluid fuel (it took only biogas)
        this.fuelTank = new FluidTank(FUEL_CAPACITY, fluidStack -> SemifluidFuels.accepts(fluidStack.getFluid())) {
            @Override protected void onContentsChanged() {
                com.miophas.singularity_iteration.core.runtime.energy.ContainerToTank.markUnsaved(mio_icif_advanced_semifluid_generator.this);
            }
        };
    }

    private boolean isFuelBucket(ItemStack stack) {
        // 0.1.10.6: also partly filled cells and containers of other mods (through the fluid capability)
        if (isKnownFuelBucket(stack)) return true;
        for (var fluid : SemifluidFuels.acceptedFluids())
            if (com.miophas.singularity_iteration.common.util.FluidContainerSlots.holds(stack, fluid)) return true;
        return false;
    }

    private boolean isKnownFuelBucket(ItemStack stack) {
        return knownFuelFluid(stack) != null;
    }

    /** 0.1.11.12: the fuel in one of this mod's buckets or cells (null for anything else). */
    private static net.minecraft.world.level.material.Fluid knownFuelFluid(ItemStack stack) {
        if (stack.getItem() instanceof net.minecraft.world.item.BucketItem bucket && SemifluidFuels.accepts(bucket.content)) return bucket.content;
        var cell = mio_icif_cells.getCellFluid(stack);
        return !cell.isEmpty() && SemifluidFuels.accepts(cell.getFluid()) ? cell.getFluid() : null;
    }

    /**
     * 0.1.11.12: EU per mB of a fuel: the basic semifluid generator's value x 1.25 (biogas 40, diesel 160, crude oil 20,
     * biomass 10). It burnt biogas only, at 24 EU/mB, less than the basic generator's 32.
     */
    public static long euPerMb(net.minecraft.world.level.material.Fluid fluid) {
        var value = SemifluidFuels.generatorValue(fluid);
        return value == null ? 0 : value.energyPerMb() * 5 / 4;
    }

    @Override
    public int getFuelBurnTime(ItemStack fuel) {
        if (isFuelBucket(fuel)) {
            return Integer.MAX_VALUE;
        }
        return 0;
    }

    private void handleFuelBucketSlot() {
        ItemStack held = itemHandler.getStackInSlot(FUEL_BUCKET_SLOT);
        if (!held.isEmpty() && !isKnownFuelBucket(held)) {
            if (com.miophas.singularity_iteration.common.util.FluidContainerSlots.emptyInto(itemHandler, FUEL_BUCKET_SLOT, EMPTY_BUCKET_SLOT, fuelTank, SemifluidFuels::accepts)) setChanged();
            return;
        }
        scexFillFuelContainer();
    }

    @Override
    protected void consumeFuel() {
        boolean isEnergyFull = getEnergyStorage().getAmount() >=
                              getEnergyStorage().getCapacity();

        if (isEnergyFull) {
            return;
        }

        if (fuelTank.getFluidAmount() >= FUEL_PER_BUCKET) {
            FluidStack drained = fuelTank.drain(FUEL_PER_BUCKET, IFluidHandler.FluidAction.EXECUTE);
            if (drained.getAmount() >= FUEL_PER_BUCKET) {
                this.currentFuelBurning = FUEL_PER_BUCKET;
                this.currentFuelEnergyGenerated = 0;
                this.burnDuration = (int) (ENERGY_PER_BUCKET / ENERGY_GENERATION_RATE);
                this.burnTime = this.burnDuration;
                setChanged();
            }
        }
    }

    @Override
    protected void generateEnergy() {
        long totalEnergyGenerated = 0;
        
        if (currentFuelBurning > 0) {
            long fuelBucketEnergy = Math.min(energyGenerationRate,
                getEnergyStorage().getCapacity() - getEnergyStorage().getAmount());
            
            if (fuelBucketEnergy > 0) {
                totalEnergyGenerated += fuelBucketEnergy;
                currentFuelEnergyGenerated += (int) fuelBucketEnergy;
                
                int mbToRemove = currentFuelEnergyGenerated / (int)(ENERGY_PER_BUCKET / FUEL_PER_BUCKET);
                if (mbToRemove > 0) {
                    currentFuelBurning -= mbToRemove;
                    currentFuelEnergyGenerated = currentFuelEnergyGenerated % (int)(ENERGY_PER_BUCKET / FUEL_PER_BUCKET);
                    
                    if (currentFuelBurning < 0) {
                        currentFuelBurning = 0;
                    }
                }
            }
        }
        
        if (totalEnergyGenerated > 0) {
            apiGenerateEnergy(scaleOutput(totalEnergyGenerated), false);   // 0.1.8.4 output multiplier
        }
    }

    @Override
    protected void chargeItems() {
        if (com.miophas.singularity_iteration.core.runtime.energy.SolarItemCharging.chargeRange(itemHandler, BATTERY_SLOT, 1, energyStorage, getItemAPI())) setChanged();
    }

    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_advanced_semifluid_generator blockEntity) {
        if (level.isClientSide()) return;
        blockEntity.engineTick(level, pos);   // 0.1.11.15: the engine model, in both energy modes
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return new int[]{FUEL_BUCKET_SLOT, EMPTY_BUCKET_SLOT, BATTERY_SLOT};
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        if (slot == FUEL_BUCKET_SLOT) {
            return isFuelBucket(stack);
        }
        if (slot == EMPTY_BUCKET_SLOT) {
            return false;
        }
        if (slot == BATTERY_SLOT) {
            return isBattery(stack);
        }
        return false;
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        if (slot == EMPTY_BUCKET_SLOT) {
            return true;
        }
        if (slot == BATTERY_SLOT) {
            return true;
        }
        if (slot == FUEL_BUCKET_SLOT) {
            return true;
        }
        return false;
    }

    public IFluidHandler getFuelHandler() {
        return fuelTank;
    }

    @Nullable
    public IFluidHandler getFuelHandlerCapability(@Nullable Direction side) {
        return fuelTank;
    }

    public int getFuelAmount() {
        return fuelTank.getFluidAmount();
    }

    public int getFuelCapacity() {
        return fuelTank.getCapacity();
    }

    public FluidStack getFuel() {
        return fuelTank.getFluid();
    }

    public int getFuelProgress() {
        if (fuelTank.getCapacity() <= 0) {
            return 0;
        }
        return (fuelTank.getFluidAmount() * 100) / fuelTank.getCapacity();
    }

    public int getFuelBuckets() {
        return fuelTank.getFluidAmount() / FUEL_PER_BUCKET;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        engine.save(tag);   // 0.1.11.15
        tag.putLong("scex_fuel_credit_eu", scexFuelCredit);
        tag.put("FuelTank", BlockStorageData.saveInventory(fuelTank, registries));
        tag.putInt("CurrentFuelBurning", currentFuelBurning);
        tag.putInt("CurrentFuelEnergyGenerated", currentFuelEnergyGenerated);
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("FuelTank")) {
            LegacyNbt.readTank(fuelTank, registries, tag.getCompoundOrEmpty("FuelTank"));
        }
        currentFuelBurning = tag.getIntOr("CurrentFuelBurning", 0);
        currentFuelEnergyGenerated = tag.getIntOr("CurrentFuelEnergyGenerated", 0);
        scexReadFuelCredit(tag);
        // 0.1.11.15: older saves start cold with their fuel credit (a bucket burning on the old grid becomes credit too)
        engine.load(tag, scexFuelCredit + (double) currentFuelBurning * euPerMb(mio_icif_fluids.BIOGAS.get()));
        if (!tag.contains("Engine")) { currentFuelBurning = 0; currentFuelEnergyGenerated = 0; }
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putLong("scex_fuel_credit_eu", scexFuelCredit);
        tag.put("FuelTank", BlockStorageData.saveInventory(fuelTank, registries));
        tag.putInt("CurrentFuelBurning", currentFuelBurning);
        tag.putInt("CurrentFuelEnergyGenerated", currentFuelEnergyGenerated);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.handleUpdateTag(tag, registries);
        if (tag.contains("FuelTank")) {
            LegacyNbt.readTank(fuelTank, registries, tag.getCompoundOrEmpty("FuelTank"));
        }
        currentFuelBurning = tag.getIntOr("CurrentFuelBurning", 0);
        currentFuelEnergyGenerated = tag.getIntOr("CurrentFuelEnergyGenerated", 0);
        scexReadFuelCredit(tag);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.siteration.advanced_semifluid_generator");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new com.miophas.singularity_iteration.common.menu.generator.AdvancedSemifluidGeneratorMenu(containerId, playerInventory, this);   // 0.1.11.15
    }

    public static void registerCapabilities(net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent event) {
        TransferCapabilities.registerFluidBlockEntity(event,
            mio_icif_block_entities.ADVANCED_SEMIFLUID_GENERATOR_ENTITY_TYPE.get(),
            (be, side) -> be.getFuelHandlerCapability(side)
        );
    }

    private void scexFillFuelContainer() {
        var input = itemHandler.getStackInSlot(FUEL_BUCKET_SLOT);
        if (input.isEmpty() || !isFuelBucket(input)) return;
        var api = getItemAPI();
        boolean cell = api.isFluidCell(input);
        var fluid = knownFuelFluid(input);
        if (fluid == null) return;
        var contents = cell ? api.getFluidCellContent(input.copyWithCount(1)).copy()
            : new FluidStack(fluid, FUEL_PER_BUCKET);
        var empty = cell ? api.getFluidCellEmptyContainer(input.copyWithCount(1)) : new ItemStack(Items.BUCKET);
        if (contents.isEmpty() || contents.getFluid() != fluid || empty.isEmpty()) return;
        if (com.miophas.singularity_iteration.core.runtime.energy.ContainerToTank.transfer(itemHandler, FUEL_BUCKET_SLOT, EMPTY_BUCKET_SLOT, fuelTank, contents, empty)) setChanged();
    }

    private void scexTickFuel(Level level, BlockPos pos) {
        boolean wasBurning = burnTime > 0;
        handleFuelBucketSlot();
        chargeItems();
        if (outputScale() == 0) { burnTime = 0; setChanged(); return; }   // 0.1.8.4: switched off in the config
        var step = com.miophas.singularity_iteration.core.runtime.energy.FluidFuelGeneration.tick(fuelTank, energyStorage,
            scexFuelCredit, 1, com.miophas.singularity_iteration.common.energy.GeneratorOutput.rate(this, fuelTank.isEmpty() ? 1 : Math.max(1, euPerMb(fuelTank.getFluid().getFluid()))),
            com.miophas.singularity_iteration.common.energy.GeneratorOutput.rate(this, ENERGY_GENERATION_RATE));   // 0.1.8.4, 0.1.11.12
        scexFuelCredit = step.bufferedEnergy();
        burnTime = step.generated() > 0 ? 1 : 0;
        burnDuration = 1;
        if (wasBurning != (burnTime > 0)) {
            var state = level.getBlockState(pos);
            if (state.hasProperty(mio_icif_Block_Advanced_Semifluid_Generator.ACTIVE)) level.setBlock(pos, state.setValue(mio_icif_Block_Advanced_Semifluid_Generator.ACTIVE, burnTime > 0), 3);
        }
        setChanged();
    }

    private void scexReadFuelCredit(CompoundTag tag) {
        if (com.miophas.singularity_iteration.common.util.SavedTagAccess.contains(tag, "scex_fuel_credit_eu", net.minecraft.nbt.Tag.TAG_LONG)) {
            scexFuelCredit = Math.clamp(tag.getLongOr("scex_fuel_credit_eu", 0L), 0L, ENERGY_PER_BUCKET);
        } else {
            scexFuelCredit = com.miophas.singularity_iteration.core.runtime.energy.engine.ConsumableGeneration.legacyCredit(currentFuelBurning,
                currentFuelEnergyGenerated, ENERGY_PER_BUCKET / FUEL_PER_BUCKET, FUEL_PER_BUCKET);
            currentFuelBurning = 0;
            currentFuelEnergyGenerated = 0;
        }
    }

    /** 0.1.11.13: comparator by the fuel in the tank. */
    @Override
    public int comparatorSignal() {
        return com.miophas.singularity_iteration.core.api.machine.IComparatorSource.fill(fuelTank.getFluidAmount(), fuelTank.getCapacity());
    }

    // ---- 0.1.11.15: the engine -----------------------------------------------------------------------------------------

    protected final com.miophas.singularity_iteration.common.energy.EngineGovernor engine = new com.miophas.singularity_iteration.common.energy.EngineGovernor(6);

    /** Full output in EU/t of the fuel in the tank (multiplier included); 0 without fuel. */
    public double engineRated() {
        return fuelTank.isEmpty() || euPerMb(fuelTank.getFluid().getFluid()) <= 0 ? 0 : ENERGY_GENERATION_RATE * outputScale();
    }

    /** EU per mB of the fuel in the tank at full load (multiplier included). */
    public double engineEuPerMb() {
        return fuelTank.isEmpty() ? 0 : euPerMb(fuelTank.getFluid().getFluid()) * outputScale();
    }

    public com.miophas.singularity_iteration.common.energy.EngineGovernor getEngine() { return engine; }

    private void engineTick(Level level, BlockPos pos) {
        boolean wasBurning = burnTime > 0;
        handleFuelBucketSlot();
        chargeItems();
        double made = engine.tick(energyStorage.getAmount(), energyStorage.getCapacity(), engineRated(), engineEuPerMb(),
            n -> fuelTank.drain(n, IFluidHandler.FluidAction.EXECUTE).getAmount(), this::produce);
        burnTime = made > 0 ? 1 : 0;
        burnDuration = 1;
        if (wasBurning != burnTime > 0) {
            BlockState now = level.getBlockState(pos);
            if (now.getBlock().getStateDefinition().getProperty("active") instanceof net.minecraft.world.level.block.state.properties.BooleanProperty active
                    && now.getValue(active) != burnTime > 0)
                level.setBlock(pos, now.setValue(active, burnTime > 0), 3);
        }
        com.miophas.singularity_iteration.core.runtime.TickMarks.saved(this);
    }

    /** Menu data of the engine screen (see {@link com.miophas.singularity_iteration.common.energy.EngineGovernor#data}). */
    public net.minecraft.world.inventory.ContainerData getEngineData() {
        return new net.minecraft.world.inventory.ContainerData() {
            @Override public int getCount() { return com.miophas.singularity_iteration.common.energy.EngineGovernor.DATA_COUNT; }
            @Override public void set(int i, int v) { }
            @Override public int get(int i) {
                return switch (i) {
                    case 9 -> fuelTank.getFluidAmount();
                    case 10 -> fuelTank.getCapacity();
                    case 11 -> fuelTank.isEmpty() ? -1 : net.minecraft.core.registries.BuiltInRegistries.FLUID.getId(fuelTank.getFluid().getFluid());
                    default -> engine.data(i, engineRated(), engineEuPerMb(), energyStorage.getAmount(), energyStorage.getCapacity());
                };
            }
        };
    }
}
