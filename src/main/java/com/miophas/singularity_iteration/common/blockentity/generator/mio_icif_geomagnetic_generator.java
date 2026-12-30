package com.miophas.singularity_iteration.common.blockentity.generator;

import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.api.energy.IEnergyStorageAccess;
import com.miophas.singularity_iteration.core.prefab.blockentity.GenericGeneratorBlockEntity;
import com.miophas.singularity_iteration.core.api.item.IItemAPI;
import com.miophas.singularity_iteration.core.api.registry.IMioIcifRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.core.registries.Registries;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.energy.GeneratorOutput;
import com.miophas.singularity_iteration.common.energy.GeomagPhysics;
import com.miophas.singularity_iteration.common.machine.StandardMachineBlock;
import com.miophas.singularity_iteration.core.runtime.ComparatorSignals;
import com.miophas.singularity_iteration.core.runtime.energy.ContainerToTank;
import net.minecraft.world.level.block.Block;
import java.util.List;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Unit;

@SuppressWarnings("null")
public class mio_icif_geomagnetic_generator extends GenericGeneratorBlockEntity {

    public static final int SLOT_COUNT = 1;
    public static final int BATTERY_SLOT = 0;

    public static final long ENERGY_GENERATION_RATE = 30720L;
    public static final long ENERGY_CAPACITY = 400000000L;
    public static final long MAX_RECEIVE = 0L;
    public static final long MAX_EXTRACT = 400000000L;

    private static final ResourceLocation ANTENNA_ID = ResourceLocation.fromNamespaceAndPath("mio_icif", "generator/block_geomagnetic_antenna");
    private static final ResourceLocation PEDESTAL_ID = ResourceLocation.fromNamespaceAndPath("mio_icif", "generator/block_geomagnetic_pedestal");
    private static final ResourceLocation ENTITY_TYPE_ID = ResourceLocation.fromNamespaceAndPath("mio_icif", "geomagnetic_generator");

    private int currentTick = 0;
    private float lastSourceValue = 0.0f;
    private boolean shouldMachineWork = false;

    // ------------------------------------------------------------------ 0.1.10.7: cached world checks
    /** Ticks between structure checks when no antenna or pedestal reported a change. */
    public static final int STRUCTURE_RECHECK = 40;
    /** Ticks between biome checks (the biome of a position changes only by commands). */
    public static final int BIOME_RECHECK = 600;
    /** Ticks between field (blocks below) checks, as before (it was also checked every tick while the value was 0). */
    public static final int SOURCE_RECHECK = 15;
    private static volatile Block antennaBlock, pedestalBlock;
    /** True when the structure must be checked at the next tick (placement, load, a structure block changed). */
    private boolean structureDirty = true;
    private boolean sourceValid = false;
    private float biomeMultiplier = 1.0f;
    private long biomeCheckedAt = Long.MIN_VALUE;
    /** Phase of the periodic checks, so that many generators do not check in the same tick. */
    private int phase = -1;

    public mio_icif_geomagnetic_generator(BlockPos pos, BlockState state) {
        super(pos, state, resolveEntityType(),
            SlotLayout.builder().battery().build(), ENERGY_GENERATION_RATE, ENERGY_CAPACITY, MAX_RECEIVE, MAX_EXTRACT,
            MioIcifAPI.instance().getEnergyNetAPI().getCableTier("zpmv"));
    }

    private static BlockEntityType<?> resolveEntityType() {
        BlockEntityType<?> type = MioIcifAPI.instance().getRegistries().getBlockEntityType(ENTITY_TYPE_ID);
        return type != null ? type : BlockEntityType.Builder.of(mio_icif_geomagnetic_generator::new, Blocks.AIR).build(null);
    }

    @Override
    public int getFuelBurnTime(ItemStack fuel) {
        return 0;
    }

    private boolean checkStructureCompleted() {
        if (level == null) return false;

        // 0.1.10.7: the two blocks are looked up once (was: two registry lookups every tick)
        var antennaBlock = mio_icif_geomagnetic_generator.antennaBlock;
        var pedestalBlock = mio_icif_geomagnetic_generator.pedestalBlock;
        if (antennaBlock == null || pedestalBlock == null) {
            IMioIcifRegistries registries = MioIcifAPI.instance().getRegistries();
            mio_icif_geomagnetic_generator.antennaBlock = antennaBlock = registries.getBlock(ANTENNA_ID);
            mio_icif_geomagnetic_generator.pedestalBlock = pedestalBlock = registries.getBlock(PEDESTAL_ID);
        }

        if (antennaBlock == null || pedestalBlock == null) return false;

        return firstWrongPart(antennaBlock, pedestalBlock) == null;
    }

    /** The first place of the structure with a wrong block (two antennas above, four pedestals around its foot), or null. */
    @Nullable
    private BlockPos firstWrongPart(Block antenna, Block pedestal) {
        BlockPos at = getBlockPos();
        for (BlockPos antennaAt : new BlockPos[]{at.above(1), at.above(2)})
            if (level.getBlockState(antennaAt).getBlock() != antenna) return antennaAt;
        for (BlockPos pedestalAt : new BlockPos[]{at.offset(1, -1, 0), at.offset(-1, -1, 0), at.offset(0, -1, 1), at.offset(0, -1, -1)})
            if (level.getBlockState(pedestalAt).getBlock() != pedestal) return pedestalAt;
        return null;
    }

    /** 0.1.11.11: EU made on the last tick (the screen and the energy terminal showed the 30720 rating). */
    private long lastGenerated;

    @Override
    public long getPowerOutput() {
        return lastGenerated;
    }

    /** 0.1.11.20: the field's disturbance and Kp of the last tick (GeomagPhysics). */
    private double disturbance, kp;
    public double getDisturbance() { return disturbance; }
    public double getKp() { return kp; }
    public float getSiteRatio() { return level == null ? 0 : getMagneticSource() * cachedBiomeMultiplier(); }

    private float getMagneticSource() {
        // 0.1.10.7: a field of 0 is cached as well (before, a generator with no field read up to
        // 20 blocks below it every tick)
        if (sourceValid && currentTick % SOURCE_RECHECK != 0) {
            return lastSourceValue;
        }
        // 0.1.11.11: measured from the bottom of the world; 0.1.11.20: shared with the detector (GeomagPhysics)
        float source = GeomagPhysics.source(level, getBlockPos());
        lastSourceValue = source;
        sourceValid = true;
        return source;
    }

    /** 0.1.10.7: the biome multiplier, worked out on the first tick and every {@link #BIOME_RECHECK} ticks (was: every tick, with a new string). */
    private float cachedBiomeMultiplier() {
        long now = level.getGameTime();
        if (biomeCheckedAt == Long.MIN_VALUE || now - biomeCheckedAt >= BIOME_RECHECK) {
            biomeMultiplier = getBiomeMultiplier();
            biomeCheckedAt = now;
        }
        return biomeMultiplier;
    }

    private float getBiomeMultiplier() {
        if (level == null) return 1.0f;
        Biome biome = level.getBiome(getBlockPos()).value();
        var biomeKey = level.registryAccess().registryOrThrow(Registries.BIOME).getKey(biome);
        if (biomeKey == null) return 1.0f;
        String keyStr = biomeKey.toString();
        if (keyStr.contains("nether") || keyStr.contains("hell")) {
            return 1.2f;
        } else if (keyStr.contains("mountain") || keyStr.contains("hill") || keyStr.contains("peaks")) {
            return 1.1f;
        }
        return 1.0f;
    }

    @Override
    protected void consumeFuel() {
    }

    @Override
    protected void generateEnergy() {
    }

    @Override
    protected void chargeItems() {
        ItemStack chargeStack = itemHandler.getStackInSlot(BATTERY_SLOT);
        if (chargeStack.isEmpty()) return;

        IItemAPI itemAPI = MioIcifAPI.instance().getItemAPI();
        if (itemAPI.isBattery(chargeStack)) {
            long currentEnergy = itemAPI.getBatteryStored(chargeStack);
            long batteryMaxEnergy = itemAPI.getBatteryCapacity(chargeStack);
            long batteryChargeRate = itemAPI.getChargeRate(chargeStack);

            if (currentEnergy >= batteryMaxEnergy) return;

            IEnergyStorageAccess storage = getEnergyStorage();
            long availableEnergy = storage.getAmount();
            if (availableEnergy <= 0) return;

            long energyToCharge = Math.min(batteryChargeRate, batteryMaxEnergy - currentEnergy);
            energyToCharge = Math.min(energyToCharge, availableEnergy);

            long energyExtracted = storage.useEnergy(energyToCharge, false);
            itemAPI.chargeBattery(chargeStack, energyExtracted, false);
            setChanged();
        }
    }

    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_geomagnetic_generator blockEntity) {
        ComparatorSignals.refresh(blockEntity);   // 0.1.11.13
        if (level.isClientSide()) return;

        boolean wasWorking = blockEntity.shouldMachineWork;
        if (blockEntity.phase < 0) blockEntity.phase = Math.floorMod(pos.hashCode(), STRUCTURE_RECHECK);
        long energyBefore = blockEntity.getEnergyStorage().getAmount();

        // 0.1.10.7: the structure is checked when an antenna or pedestal changed next to it, after
        // loading, and every STRUCTURE_RECHECK ticks (was: every tick)
        if (blockEntity.structureDirty || (level.getGameTime() + blockEntity.phase) % STRUCTURE_RECHECK == 0) {
            blockEntity.structureDirty = false;
            blockEntity.shouldMachineWork = blockEntity.checkStructureCompleted();
        }

        blockEntity.chargeItems();

        IEnergyStorageAccess storage = blockEntity.getEnergyStorage();
        boolean isEnergyFull = storage.getAmount() >= storage.getCapacity();

        // 0.1.11.11: "running" only on a tick that made energy (burnTime stayed 1 for good after the first one)
        blockEntity.burnTime = 0;
        blockEntity.lastGenerated = 0;
        long seed = GeomagPhysics.seed(level);
        long dayTime = level.getDayTime();
        double sq = GeomagPhysics.sq(dayTime);
        double stormKp = GeomagPhysics.stormKp(seed, dayTime);
        blockEntity.disturbance = GeomagPhysics.disturbanceOf(sq, stormKp);
        blockEntity.kp = GeomagPhysics.kpOf(sq, stormKp);
        if (blockEntity.shouldMachineWork && !isEnergyFull) {
            float ratio = blockEntity.getMagneticSource();
            ratio *= blockEntity.cachedBiomeMultiplier();

            if ((int)(ratio * 6) > 0) {
                // 0.1.11.20: times the field's disturbance (the daily variation and storms; it was a constant 1)
                long scaledGeneration = (long)(ENERGY_GENERATION_RATE * ratio * blockEntity.disturbance);
                scaledGeneration = GeneratorOutput.eu(blockEntity, Math.max(1, scaledGeneration));   // 0.1.8.4 output multiplier
                long energyToGenerate = Math.min(scaledGeneration, storage.getCapacity() - storage.getAmount());
                if (energyToGenerate > 0) {
                    storage.generateEnergy(energyToGenerate, false);
                    blockEntity.lastGenerated = energyToGenerate;
                }
                blockEntity.burnTime = 1;
                blockEntity.burnDuration = 1;
            }
        }

        if (blockEntity.currentTick + 1 < Integer.MAX_VALUE) {
            blockEntity.currentTick++;
        } else {
            blockEntity.currentTick = 0;
        }

        boolean isWorking = blockEntity.shouldMachineWork;
        if (wasWorking != isWorking) {
            BlockState newState = level.getBlockState(pos);
            if (newState.hasProperty(StandardMachineBlock.ACTIVE)) {
                newState = newState.setValue(StandardMachineBlock.ACTIVE, isWorking);
                level.setBlock(pos, newState, 3);
            }
            blockEntity.setChanged();
        } else if (blockEntity.getEnergyStorage().getAmount() != energyBefore) {
            // 0.1.10.7: only the stored energy changed: the chunk must be saved, but no neighbour or
            // comparator update is needed (was: setChanged() every tick, also when nothing changed)
            ContainerToTank.markUnsaved(blockEntity);
        }
    }

    /**
     * 0.1.10.7: an antenna or pedestal at {@code changed} was placed or removed: the generators
     * whose structure can include it check their structure at their next tick.
     */
    public static void structureChanged(Level level, BlockPos changed) {
        if (level.isClientSide()) return;
        BlockPos[] owners = {changed.below(1), changed.below(2),   // antennas: one and two blocks above the generator
            changed.offset(-1, 1, 0), changed.offset(1, 1, 0), changed.offset(0, 1, -1), changed.offset(0, 1, 1)};   // pedestals
        for (BlockPos owner : owners) {
            if (level.isLoaded(owner) && level.getBlockEntity(owner) instanceof mio_icif_geomagnetic_generator generator) {
                generator.structureDirty = true;
            }
        }
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        s.items("Items", itemHandler);
        currentTick = s.io("CurrentTick", currentTick, StateIO.READING);
        lastSourceValue = s.io("LastSourceValue", lastSourceValue, StateIO.READING);
        shouldMachineWork = s.io("ShouldMachineWork", shouldMachineWork, StateIO.SYNC, StateIO.READING);
        s.off(StateIO.READING, "BurnTime", "BurnDuration");   // it has no fire
        if (s.loading()) {
            structureDirty = true;
            sourceValid = false;
            biomeCheckedAt = Long.MIN_VALUE;
        }
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return new int[]{BATTERY_SLOT};
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction direction) {
        return slot == BATTERY_SLOT && MioIcifAPI.instance().getItemAPI().isBattery(stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction direction) {
        return slot == BATTERY_SLOT;
    }

    public boolean isStructureComplete() {
        return shouldMachineWork;
    }

    /** 0.1.11.13: rated output only with the structure complete (an incomplete one counted 30720 EU/t of capacity). */
    @Override
    public long ratedOutput() {
        return shouldMachineWork ? super.ratedOutput() : 0;
    }

    /** The disturbance of the field sets the output, thus there is no one figure. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.words("spec.mio_icif.output", Component.translatable("spec.mio_icif.output.geomagnetic", Quantity.exact(Math.round(ENERGY_GENERATION_RATE * outputScale())),
            Quantity.exact(GeomagPhysics.MAX, 1)), true);
    }

    /** 0.1.11.446: the block that is missing, or what the site gives (the last reading; the field's own ups and downs are not a fault). */
    @Override
    protected void explainSource(List<MachineProblem> out) {
        if (!shouldMachineWork) {
            Block antenna = antennaBlock, pedestal = pedestalBlock;
            BlockPos at = getBlockPos();
            BlockPos wrong = antenna == null || pedestal == null || !level.hasChunksAt(at.offset(-1, -1, -1), at.offset(1, 2, 1))
                ? null : firstWrongPart(antenna, pedestal);
            MachineProblem problem = MachineProblem.of(Cause.STRUCTURE);
            out.add(wrong == null ? problem : problem.about(Explain.about("missing_at",
                (wrong.getY() > at.getY() ? antenna : pedestal).getName(), wrong.getX() + ", " + wrong.getY() + ", " + wrong.getZ())));
        } else if (sourceValid) {
            float ratio = lastSourceValue * biomeMultiplier;
            if ((int) (ratio * 6) <= 0) out.add(MachineProblem.of(Cause.PLACE).about(Explain.about("weak_field")).amount(ratio, 1, Unit.PERCENT));
            else if (ratio < 0.95F && lastGenerated > 0) out.add(MachineProblem.of(Cause.DERATED).about(Explain.about("field_site")).amount(ratio, 1, Unit.PERCENT));
        }
    }

    /** 0.1.11.448: what the machine does now, for its sound. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        if (ratedOutput() > 0) out.load((double) getPowerOutput() / ratedOutput());
    }
}
