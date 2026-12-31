package com.miophas.singularity_iteration.common.machine.mining;

import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_pump_elc;

import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.common.item.tools.*;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.runtime.processing.MiningLayer;
import com.miophas.singularity_iteration.core.runtime.processing.MiningLoot;
import com.miophas.singularity_iteration.core.runtime.processing.MiningRoute;
import com.miophas.singularity_iteration.core.runtime.processing.PipeAdvance;
import com.miophas.singularity_iteration.core.runtime.processing.MiningPlacement;
import com.miophas.singularity_iteration.core.runtime.processing.MachineActionOwner;
import com.miophas.singularity_iteration.core.runtime.processing.RecipeSlots;
import com.miophas.singularity_iteration.core.runtime.energy.ContainerToTank;
import com.miophas.singularity_iteration.common.machine.MinerMeter;
import com.miophas.singularity_iteration.common.machine.MinerRange;
import com.miophas.singularity_iteration.common.machine.MinerRig;
import com.miophas.singularity_iteration.common.machine.MinerState;
import com.miophas.singularity_iteration.common.tuning.SiTuningValues;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import com.miophas.singularity_iteration.common.area.WorkArea;
import com.miophas.singularity_iteration.common.block.producer.mio_icif_block_miner_elc;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_laser_miner;
import com.miophas.singularity_iteration.core.api.machine.MachineStatus;
import com.miophas.singularity_iteration.core.runtime.energy.ToolEnergy;
import java.util.HashSet;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import java.util.stream.IntStream;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.ItemHandlerHelper;

@SuppressWarnings("null")
public class MinerBlockEntity extends AbstractMinerBlockEntity {
    private final MiningRoute scexRoute = new MiningRoute(() -> ContainerToTank.markUnsaved(this));
    private final PipeAdvance scexPipeAdvance = new PipeAdvance(() -> ContainerToTank.markUnsaved(this));
    private boolean scexLayerReady;

    private static final SlotLayout LAYOUT = SlotLayout.builder()
        .battery()
        .upgrade(1)
        .output(15)
        .drill()
        .miningPipe()
        .scanner()
        .build();

    public static final int SLOT_BATTERY = 0;
    public static final int SLOT_UPGRADE = 1;
    public static final int SLOT_STORAGE_START = 2;
    public static final int SLOT_STORAGE_COUNT = 15;
    public static final int SLOT_STORAGE_END = SLOT_STORAGE_START + SLOT_STORAGE_COUNT; // 17
    public static final int SLOT_DRILL = 17;
    public static final int SLOT_PIPE = 18;
    public static final int SLOT_SCANNER = 19;
    public static final int TOTAL_SLOTS = 20;

    public static final long DEFAULT_CAPACITY = 10000L;    public static final long DEFAULT_MAX_RECEIVE = 128L;
    public static final long DEFAULT_MAX_EXTRACT = 1600L;     public static final int DEFAULT_WORK_TIME = 20;
    public static final long DEFAULT_ENERGY_PER_TICK = 0L;

    // Default energy costs. The live values come from SiTuningValues.MINER_* (datapack file
    // si_tuning/miner.json). These constants stay for addons and tests that read them.
    public static final int ENERGY_IRON_DRILL_MIN = 160;
    public static final int ENERGY_IRON_DRILL_MAX = 170;
    public static final int ENERGY_DIAMOND_DRILL_MIN = 190;
    public static final int ENERGY_DIAMOND_DRILL_MAX = 200;
    public static final int ENERGY_IRIDIUM_DRILL_MIN = 250;
    public static final int ENERGY_IRIDIUM_DRILL_MAX = 260;
    public static final int ENERGY_OD_SCANNER_MIN = 25;
    public static final int ENERGY_OD_SCANNER_MAX = 45;
    public static final int ENERGY_OV_SCANNER_MIN = 95;
    public static final int ENERGY_OV_SCANNER_MAX = 115;

    /** 0.1.11.255: the largest radius (3 and 6 before); the slider chooses up to it. */
    public static final int SCAN_RADIUS_OD = 5;
    public static final int SCAN_RADIUS_OV = 9;
    private static final int OLD_RADIUS_OD = 3, OLD_RADIUS_OV = 6;

    public static final int DURABILITY_COST_IRON = 1;
    public static final int DURABILITY_COST_DIAMOND = 1;
    public static final int DURABILITY_COST_IRIDIUM = 1;

    /**
     * 0.1.11.252: steps a second (an ore, or a pipe down) by what is in the drill slot, before overclockers (0.7^n of the
     * time). All drills made 1 step a second before and the laser 5, so a better drill only cost more.
     */
    public static final int SPEED_IRON = 2, SPEED_DIAMOND = 4, SPEED_IRIDIUM = 7, SPEED_LASER = 8;   // 0.1.11.455: 1, 2, 4 and 5 before
    /** Most steps in one tick. */
    private static final int MAX_STEPS = 8;
    /** 0.1.10.36 pipe retraction (IC2C): one pipe every {@link #RETRACT_INTERVAL} ticks for {@link #RETRACT_ENERGY} EU. */
    public static final int RETRACT_INTERVAL = 5;
    public static final long RETRACT_ENERGY = 5;
    /** Status shown on the Retract button: idle, retracting, output full, blocked (protection), no energy, laser mode unusable. */
    public static final int STATUS_IDLE = 0, STATUS_RETRACTING = 1, STATUS_FULL = 2, STATUS_BLOCKED = 3, STATUS_NO_ENERGY = 4,
        STATUS_LASER_MODE = 5;

    private int currentDepth = 0;
    private BlockPos tipPos = null;
    /** 0.1.10.36: the Retract button (saved under the former unused "IsPaused" key); retraction also runs with an empty drill slot. */
    private boolean retractMode = false;
    private int retractTimer;
    private int retractStatus = STATUS_IDLE;
    // 已同步到客户端的工作半径，用于在扫描器变化时触发一次方块实体同步
    private int scexSyncedRangeRadius = -1;
    private List<BlockPos> oresInCurrentLayer = new ArrayList<>();
    private int currentOreIndex = 0;

    // 0.1.11.251 (miner overhaul K1): why it waits, and what it left out
    /** The result of the last attempt; {@link #minerState()} puts what can be seen at once (redstone, slots) before it. */
    private MinerState reason = MinerState.WORKING;
    /** Game time of the next attempt after one that failed (not saved). */
    /** Set while a layer above the tip is mined again, after the last one. */
    private @Nullable Integer revisitY;
    private int lastRevisit = Integer.MAX_VALUE;
    /** Of the layer being mined: ores left out, and whether a part of it was not loaded. */
    private int layerSkipped;
    private boolean layerUnloaded;
    /** The same of the layers before: ores left out by layer, and the layers with a part that was not loaded. */
    private final TreeMap<Integer, Integer> skippedLayers = new TreeMap<>();
    private final TreeSet<Integer> unloadedLayers = new TreeSet<>();
    /** Attempts in a row in which a pump next to the miner took nothing; after PUMP_PATIENCE its fluids count as obstacles. */
    private int pumpIdle;
    private static final int PUMP_PATIENCE = 100;
    /** Most layers read from a save. */
    private static final int MAX_LAYERS = 4096;
    /** 0.1.11.252: the power it uses and its speed. */
    private final MinerMeter meter = new MinerMeter();
    /** 0.1.11.253: game time of the last pipe, and the average ticks of a layer (0: not known yet); not saved. */
    private long pipeAt = -1;
    private double layerTicks;
    /** 0.1.11.254 (K4): the derrick. Server: the view sent last and the ores mined so far; client: its motion. */
    private final MinerRig rig = new MinerRig();
    private MinerRig.View rigSent = MinerRig.View.EMPTY;
    private int rigOres, rigOre;
    /** Progress beyond one step, for the next steps (not saved). */
    private long backlog;
    /** Client: the radius the server sent ({@link #getUpdateTag}); the client does not know the scanner. */
    private int clientRange;

    public MinerBlockEntity(BlockPos pos, BlockState state) {
        this(pos, state, mio_icif_block_entities.MINER_ELC_ENTITY_TYPE.get());
    }

    public MinerBlockEntity(BlockPos pos, BlockState state, BlockEntityType<?> type) {
        super(pos, state, type,
            DEFAULT_CAPACITY,
            DEFAULT_MAX_RECEIVE,
            DEFAULT_MAX_EXTRACT,
            DEFAULT_WORK_TIME,
            LAYOUT,
            DEFAULT_ENERGY_PER_TICK,
            CableTier.LV);
    }

    @Override
    public boolean isItemValidForSlot(int slot, ItemStack stack) {
        return switch (slot) {
            case SLOT_BATTERY -> isBattery(stack);
            case SLOT_UPGRADE -> getItemAPI().isUpgrade(stack);
            case SLOT_DRILL -> isDrill(stack);
            case SLOT_PIPE -> isMiningPipe(stack);
            case SLOT_SCANNER -> isScanner(stack);
            default -> {
                if (slot >= SLOT_STORAGE_START && slot < SLOT_STORAGE_END) {
                    yield true;
                }
                yield false;
            }
        };
    }

    /** The drills, and since 0.1.10.36 the Mining Laser. */
    public static boolean isDrill(ItemStack stack) {
        return stack.getItem() instanceof mio_icif_iron_driller ||
               stack.getItem() instanceof mio_icif_diamond_driller ||
               stack.getItem() instanceof mio_icif_iridium_driller ||
               stack.getItem() instanceof mio_icif_laser_miner;
    }

    private boolean isMiningPipe(ItemStack stack) {
        return stack.is(mio_icif_blocks.BLOCK_MINING_PIPE.get().asItem());
    }

    private boolean isScanner(ItemStack stack) {
        return stack.getItem() instanceof mio_icif_od_scanner ||
               stack.getItem() instanceof mio_icif_ov_scanner;
    }

    private DrillType getDrillType() {
        ItemStack drillStack = itemHandler.getStackInSlot(SLOT_DRILL);
        if (drillStack.getItem() instanceof mio_icif_iron_driller) {
            return DrillType.IRON;
        } else if (drillStack.getItem() instanceof mio_icif_diamond_driller) {
            return DrillType.DIAMOND;
        } else if (drillStack.getItem() instanceof mio_icif_iridium_driller) {
            return DrillType.IRIDIUM;
        } else if (drillStack.getItem() instanceof mio_icif_laser_miner) {
            return DrillType.LASER;
        }
        return DrillType.NONE;
    }

    /** 0.1.10.36: a laser in a mode the miner cannot use (only Mining and Super Heat work). */
    private boolean laserModeUnusable() {
        return getDrillType() == DrillType.LASER
            && !mio_icif_laser_miner.minerMode(itemHandler.getStackInSlot(SLOT_DRILL));
    }

    /** The status of the Retract button: retraction first, then a laser in an unusable mode. */
    public int status() {
        if (retractStatus != STATUS_IDLE) return retractStatus;
        return laserModeUnusable() ? STATUS_LASER_MODE : STATUS_IDLE;
    }

    /** 0.1.11.251: what the miner does, or the first thing that keeps it from working. */
    @Override
    public MinerState minerState() {
        if (!actionOwner.canAct()) return MinerState.FAULT;
        switch (retractStatus) {
            case STATUS_RETRACTING -> { return MinerState.RETRACTING; }
            case STATUS_FULL -> { return MinerState.PIPES_FULL; }
            case STATUS_BLOCKED -> { return MinerState.PIPES_PROTECTED; }
            case STATUS_NO_ENERGY -> { return MinerState.NO_POWER; }
            default -> { }
        }
        if (retractMode) return MinerState.RETRACTED;
        if (!canWorkRedstone()) return MinerState.REDSTONE;
        if (getDrillType() == DrillType.NONE) return MinerState.NO_DRILL;
        if (laserModeUnusable()) return MinerState.LASER_MODE;
        if (getScannerType() == ScannerType.NONE) return MinerState.NO_SCANNER;
        if (scexRoute.invalid() || scexPipeAdvance.uncertain()) return MinerState.FAULT;
        if (!scexPendingDrops.isEmpty()) return MinerState.OUTPUT_FULL;
        return reason == MinerState.WORKING && level != null && meter.slowed(level.getGameTime()) ? MinerState.SLOWED : reason;
    }

    @Override
    public MachineStatus machineStatus() { return minerState().lamp; }

    @Override
    public int getCurrentDepth() { return currentDepth; }

    @Override
    public int skippedBlocks() {
        boolean live = scexLayerReady && tipPos != null;
        int sum = live ? layerSkipped : 0;
        for (var layer : skippedLayers.entrySet()) if (!live || layer.getKey() != layerY()) sum += layer.getValue();
        return sum;
    }

    @Override
    public boolean missedUnloaded() { return layerUnloaded || !unloadedLayers.isEmpty(); }

    public boolean retractMode() { return retractMode; }

    /** The Retract button: pulls the pipes up (mining stops) until pressed again. */
    public void toggleRetract() {
        retractMode = !retractMode;
        retractStatus = STATUS_IDLE;
        retractTimer = 0;
        ContainerToTank.markUnsaved(this);
    }

    @Override
    protected int getProgressPerTick() {
        return (int) Math.min(Integer.MAX_VALUE, Math.ceil(exactProgressPerTick() - 1e-9));
    }

    /** 0.1.11.252: the speed of the drill at the exact 0.7^n of the overclockers. */
    @Override
    protected double exactProgressPerTick() { return super.exactProgressPerTick() * stepsPerSecond(); }

    private int stepsPerSecond() {
        return switch (getDrillType()) {
            case DIAMOND -> SPEED_DIAMOND;
            case IRIDIUM -> SPEED_IRIDIUM;
            case LASER -> SPEED_LASER;
            default -> SPEED_IRON;
        };
    }

    @Override
    public long getDisplayedEnergyPerTick() { return meter.power(); }

    @Override
    public int statePercent() { return minerState() == MinerState.SLOWED ? meter.percent() : 100; }

    @Override
    public double perSecond() { return level == null || !isWorking ? 0 : meter.perSecond(level.getGameTime()); }

    @Override
    protected BlockPos drilled() { return scexRoute.active() ? scexRoute.target() : (tipPos == null ? worldPosition : tipPos).below(); }

    /** From the average time of the layers so far. */
    @Override
    public int secondsLeft() {
        return layerTicks <= 0 || tipPos == null || level == null || !isWorking || revisitY != null ? -1
            : (int) Math.ceil(layerTicks * Math.max(1, tipPos.getY() - level.getMinBuildHeight()) / 20);
    }

    @Override
    public int topLayer() { return worldPosition.getY() - 1; }

    @Override
    public int layers() { return level == null ? 0 : Math.max(0, worldPosition.getY() - level.getMinBuildHeight()); }

    @Override
    public boolean remainingOfLayer() { return true; }

    /** Ores of the layer that is being mined; -1 without a pipe. */
    @Override
    public int remainingBlocks() { return tipPos == null ? -1 : scexLayerReady ? Math.max(0, oresInCurrentLayer.size() - currentOreIndex) : 0; }

    /** Kinds of ore that the picture of the layer tells apart. */
    public static final int LAYER_KINDS = 15;
    private static final int LAYER_SIDE = 2 * MiningRoute.RADIUS + 1;
    /** Numbers of {@link #layerData}. */
    public static final int LAYER_DATA = LAYER_KINDS + (LAYER_SIDE * LAYER_SIDE + 7) / 8;

    /**
     * 0.1.11.253: the layer that is being mined, for the menu: the numbers of its ore blocks + 1, then 4 bits for each cell
     * from the north-west on: 0 or the place of its ore + 1.
     */
    public int[] layerData() {
        int[] data = new int[LAYER_DATA];
        if (!(level instanceof ServerLevel server) || !scexLayerReady) return data;
        for (int i = currentOreIndex; i < oresInCurrentLayer.size(); i++) {
            BlockPos pos = oresInCurrentLayer.get(i);
            int dx = pos.getX() - worldPosition.getX() + MiningRoute.RADIUS, dz = pos.getZ() - worldPosition.getZ() + MiningRoute.RADIUS;
            if (dx < 0 || dx >= LAYER_SIDE || dz < 0 || dz >= LAYER_SIDE || !available(server, pos)) continue;
            BlockState state = server.getBlockState(pos);
            if (!isOre(state)) continue;
            int id = BuiltInRegistries.BLOCK.getId(state.getBlock()) + 1, kind = 0;
            while (kind < LAYER_KINDS - 1 && data[kind] != 0 && data[kind] != id) kind++;
            if (data[kind] == 0) data[kind] = id;
            int cell = dz * LAYER_SIDE + dx;
            data[LAYER_KINDS + cell / 8] |= kind + 1 << 4 * (cell % 8);
        }
        return data;
    }

    /** EU/t at full speed. */
    @Override
    public int fullSpeedPower() {
        double steps = Math.min(MAX_STEPS, exactProgressPerTick() / Math.max(1, maxProgress));
        return (int) Math.min(Integer.MAX_VALUE, Math.ceil(steps * typicalCost()));
    }

    private ScannerType getScannerType() {
        ItemStack scannerStack = itemHandler.getStackInSlot(SLOT_SCANNER);
        if (scannerStack.getItem() instanceof mio_icif_od_scanner) {
            return ScannerType.OD;
        } else if (scannerStack.getItem() instanceof mio_icif_ov_scanner) {
            return ScannerType.OV;
        }
        return ScannerType.NONE;
    }

    private int getScanRadius() { return MinerRange.radius(rangeChoice, maxRadius(), getScannerType() == ScannerType.OV ? OLD_RADIUS_OV : OLD_RADIUS_OD); }

    @Override
    public int maxRadius() {
        return switch (getScannerType()) {
            case OD -> SCAN_RADIUS_OD;
            case OV -> SCAN_RADIUS_OV;
            default -> 0;
        };
    }

    @Override
    public int minedLayer() { return rig.view().pipes() ? rig.view().tip() : Integer.MIN_VALUE; }

    // ------------------------------------------------------------------ 0.1.11.255: the range (choice and preview in AbstractMinerBlockEntity)

    /** The radius the layers above the tip were mined with (0: not known yet), and those that a larger one still has to visit. */
    private int layerRadius;
    private final TreeSet<Integer> widerLayers = new TreeSet<>();
    /** Steps that a far ore still takes after it was mined. */
    private int owedSteps;

    /** 客户端渲染工作范围边界时使用的水平半径，与扫描器决定的实际工作范围一致。 */
    @Override
    public int getMiningRangeRadius() {
        return level != null && level.isClientSide ? clientRange : getScanRadius();
    }

    @Override
    protected int[] getSlotsForDirection(Direction side) {
        int[] slots = new int[TOTAL_SLOTS - 1];
        for (int i = 0; i < SLOT_UPGRADE; i++) {
            slots[i] = i;
        }
        for (int i = SLOT_UPGRADE + 1; i < TOTAL_SLOTS; i++) {
            slots[i - 1] = i;
        }
        return slots;
    }

    @Override
    protected boolean canWork() {
        if (!(level instanceof ServerLevel server) || !server.getServer().isSameThread()
                || !actionOwner.canAct()
                || scexPendingDrops.isBusy() || !scexPendingDrops.isEmpty() || scexMiningPayment.isBusy()
                || scexPipeAdvance.isBusy() || scexRoute.invalid() || scexPipeAdvance.uncertain()) return false;
        if (!scexRoute.belongsTo(worldPosition, level.getMinBuildHeight(), level.getMaxBuildHeight())
                || !scexPipeAdvance.belongsTo(worldPosition, level.getMinBuildHeight(), level.getMaxBuildHeight())) return false;
        if (scexPipeAdvance.active()) return true;
        if (retractMode || laserModeUnusable()) return false;
        if (getDrillType() == DrillType.NONE || getScannerType() == ScannerType.NONE) return false;
        return true;   // what else is missing shows in minerState()
    }

    private long currentEnergyCost = 0;

    private long calculateEnergyCost() {
        if (currentEnergyCost > 0) {
            return currentEnergyCost;
        }

        int[] drill = drillCost(), scanner = scannerCost();
        currentEnergyCost = (long) randInclusive(drill[0], drill[1]) + randInclusive(scanner[0], scanner[1]);
        ContainerToTank.markUnsaved(this);
        return currentEnergyCost;
    }

    /** The least and the most the drill costs for a step. */
    private int[] drillCost() {
        return switch (getDrillType()) {
            case IRON -> new int[]{SiTuningValues.MINER_IRON_DRILL_MIN.get(), SiTuningValues.MINER_IRON_DRILL_MAX.get()};
            // 0.1.10.36: the laser costs the machine what a diamond drill does; the laser pays its own charge per route as well
            case DIAMOND, LASER -> new int[]{SiTuningValues.MINER_DIAMOND_DRILL_MIN.get(), SiTuningValues.MINER_DIAMOND_DRILL_MAX.get()};
            case IRIDIUM -> new int[]{SiTuningValues.MINER_IRIDIUM_DRILL_MIN.get(), SiTuningValues.MINER_IRIDIUM_DRILL_MAX.get()};
            case NONE -> new int[2];
        };
    }

    private int[] scannerCost() {
        return switch (getScannerType()) {
            case OD -> new int[]{SiTuningValues.MINER_OD_SCANNER_MIN.get(), SiTuningValues.MINER_OD_SCANNER_MAX.get()};
            case OV -> new int[]{SiTuningValues.MINER_OV_SCANNER_MIN.get(), SiTuningValues.MINER_OV_SCANNER_MAX.get()};
            case NONE -> new int[2];
        };
    }

    /** What a step costs with this drill and scanner on average (the next step has its own, drawn when it begins). */
    private long typicalCost() {
        int[] drill = drillCost(), scanner = scannerCost();
        return ((long) drill[0] + drill[1] + scanner[0] + scanner[1] + 1) / 2;
    }

    private static int randInclusive(int min, int max) {
        if (max <= min) return min;
        return ThreadLocalRandom.current().nextInt(min, max + 1);
    }

    private boolean tryConnectPumpForFluidExtraction(Fluid fluid, BlockPos fluidPos) {
        if (level == null || worldPosition == null) {
            return false;
        }

        BlockPos[] checkPositions = {
            worldPosition.above(),
            worldPosition.north(),
            worldPosition.south(),
            worldPosition.east(),
            worldPosition.west()
        };

        if (!(level instanceof ServerLevel server) || !available(server, fluidPos)) return false;
        for (BlockPos pumpPos : checkPositions) {
            if (!available(server, pumpPos)) continue;
            BlockEntity blockEntity = level.getBlockEntity(pumpPos);

            if (blockEntity instanceof mio_icif_pump_elc pump && pump.tryCollectForMiner(this, fluidPos)) {
                return true;
            }
        }

        return false;
    }

    private void resetEnergyCost() {
        currentEnergyCost = 0;
    }

    /** 0.1.11.251: a pump stands next to the miner (above it or on a side, as in {@link #tryConnectPumpForFluidExtraction}). */
    private boolean pumpNextToIt(ServerLevel server) {
        for (Direction side : Direction.values()) {
            BlockPos pos = worldPosition.relative(side);
            if (side != Direction.DOWN && available(server, pos) && server.getBlockEntity(pos) instanceof mio_icif_pump_elc) return true;
        }
        return false;
    }

    /**
     * 0.1.11.251: gives the sources of the layer to the pumps; true while that goes on. Without a pump, or when the pumps
     * take nothing for a while (full, no power), the fluids stay and the miner goes round them.
     */
    private boolean pumpLayer(ServerLevel server, int y) {
        if (!pumpNextToIt(server)) return false;
        int radius = getScanRadius();
        boolean took = false, left = false;
        for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++) {
            BlockPos at = new BlockPos(worldPosition.getX() + x, y, worldPosition.getZ() + z);
            if (!available(server, at)) continue;
            FluidState fluid = server.getFluidState(at);
            if (!fluid.isSource()) continue;
            if (tryConnectPumpForFluidExtraction(fluid.getType(), at)) took = true; else left = true;
        }
        if (took) pumpIdle = 0; else if (left) pumpIdle = Math.min(PUMP_PATIENCE, pumpIdle + 1);
        return took || left && pumpIdle < PUMP_PATIENCE;
    }

    @Override
    protected void onTick() {
        if (level != null) meter.tick(level.getGameTime());
        if (actionOwner.canAct()) {
            flushPendingLoot();
            tickRetraction();
        }
        syncRangeRadiusToClient();
        syncRig();
    }

    /** 0.1.11.254: the client's view of the machine, at most twice a second and only when it changed. */
    private void syncRig() {
        if (!(level instanceof ServerLevel server) || server.getGameTime() % 10 != 0) return;
        var view = rigView();
        if (!view.differs(rigSent)) return;
        rigSent = view;
        server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }

    private MinerRig.View rigView() {
        MinerState state = minerState();
        return new MinerRig.View(getDrillType().ordinal(),
            state == MinerState.WORKING || state == MinerState.SLOWED, state == MinerState.RETRACTING, tipPos != null,
            tipPos == null ? 0 : tipPos.getY(), (int) Math.min(72_000, Math.round(layerTicks)), (int) Math.min(10_000, Math.round(10 * perSecond())),
            rigOres, rigOre);
    }

    /** Client: the motion of the derrick. */
    public MinerRig rig() { return rig; }

    // ------------------------------------------------------------------ 0.1.10.36: pipe retraction (IC2C)

    /**
     * Pulls the pipe column up, one pipe every {@link #RETRACT_INTERVAL} ticks, while the Retract button is on or the drill slot
     * is empty (as IC2C; a redstone signal does not stop it). Runs only while no route, pipe placement or drop is in progress;
     * an unfinished route without a drill is dropped first.
     */
    private void tickRetraction() {
        if (!(level instanceof ServerLevel server)) return;
        boolean wanted = retractMode || itemHandler.getStackInSlot(SLOT_DRILL).isEmpty();
        if (!wanted) { if (retractStatus != STATUS_IDLE) { retractStatus = STATUS_IDLE; ContainerToTank.markUnsaved(this); } return; }
        if (scexPipeAdvance.active() || scexPipeAdvance.isBusy() || scexPipeAdvance.uncertain() || scexPendingDrops.isBusy()
                || !scexPendingDrops.isEmpty() || scexMiningPayment.isBusy() || scexRoute.invalid()) return;
        if (++retractTimer < RETRACT_INTERVAL) return;
        retractTimer = 0;
        if (scexRoute.active()) { scexRoute.abandon(); resetEnergyCost(); }
        int status = retractOne(server);
        if (status != retractStatus) { retractStatus = status; ContainerToTank.markUnsaved(this); }
    }

    /** Takes the lowest pipe of the column (found from the miner down, not from the saved tip); returns the new status. */
    private int retractOne(ServerLevel server) {
        BlockPos lowest = lowestPipe(server);
        if (lowest == null) {
            if (tipPos != null) clearColumnState();
            return STATUS_IDLE;
        }
        ItemStack pipe = new ItemStack(mio_icif_blocks.BLOCK_MINING_PIPE.get().asItem());
        int[] slots = retractSlots();
        boolean inside = RecipeSlots.outputs(itemHandler, slots, List.of(pipe)).isPresent();
        IItemHandler outside = inside ? null : neighbourWithRoom(server, pipe);
        if (!inside && outside == null) return STATUS_FULL;
        if (energyStorage.consumeEnergyInternal(RETRACT_ENERGY, true) < RETRACT_ENERGY) return STATUS_NO_ENERGY;
        var target = outside;
        Predicate<List<ItemStack>> fits = drops -> target == null
            ? RecipeSlots.outputs(itemHandler, slots, drops).isPresent() : fitsInto(target, drops);
        // the owner's break event first (claims); the pipe and the tip both drop one pipe item
        if (!MiningLoot.capture(server, lowest, new ItemStack(Items.DIAMOND_PICKAXE), actionOwner,
                scexPendingDrops, fits)) return STATUS_BLOCKED;
        energyStorage.consumeEnergyInternal(RETRACT_ENERGY, false);
        if (target == null) scexPendingDrops.commitOwned(itemHandler, slots);
        else scexPendingDrops.deliver(target, target.getSlots());
        // the new lowest pipe becomes the tip; an empty column starts over from the miner
        BlockPos above = lowest.above();
        if (above.equals(worldPosition)) {
            clearColumnState();
        } else {
            var state = server.getBlockState(above);
            if (state.is(mio_icif_blocks.BLOCK_MINING_PIPE.get()))
                MiningPlacement.replace(server, above, state, mio_icif_blocks.BLOCK_MINING_TIP.get().defaultBlockState(), ItemStack.EMPTY, actionOwner);
            tipPos = above;
            forgetSkipped();
            currentDepth = Math.max(0, worldPosition.getY() - tipPos.getY() - 1);
            resetLayer(); resetEnergyCost();
            ContainerToTank.markUnsaved(this);
        }
        return STATUS_RETRACTING;
    }

    private void clearColumnState() {
        tipPos = null; currentDepth = 0;
        forgetSkipped(); resetLayer(); resetEnergyCost();
        ContainerToTank.markUnsaved(this);
    }

    private void resetLayer() {
        oresInCurrentLayer.clear(); currentOreIndex = 0; scexLayerReady = false;
        layerSkipped = 0; layerUnloaded = false;
    }

    private void forgetSkipped() {
        skippedLayers.clear(); unloadedLayers.clear(); widerLayers.clear();
        layerRadius = 0;
        revisitY = null; lastRevisit = Integer.MAX_VALUE;
    }

    /** Retracted pipes go to the pipe slot first, then to the storage. */
    private int[] retractSlots() {
        int[] slots = new int[1 + SLOT_STORAGE_COUNT];
        slots[0] = SLOT_PIPE;
        for (int i = 0; i < SLOT_STORAGE_COUNT; i++) slots[i + 1] = SLOT_STORAGE_START + i;
        return slots;
    }

    /** An adjacent inventory (not below: that is the pipe column) that takes {@code stack}. */
    private @Nullable IItemHandler neighbourWithRoom(ServerLevel server, ItemStack stack) {
        for (Direction side : Direction.values()) {
            if (side == Direction.DOWN) continue;
            BlockPos pos = worldPosition.relative(side);
            if (!available(server, pos)) continue;
            var handler = server.getCapability(Capabilities.ItemHandler.BLOCK, pos, side.getOpposite());
            if (handler != null && fitsInto(handler, List.of(stack))) return handler;
        }
        return null;
    }

    private static boolean fitsInto(IItemHandler handler, List<ItemStack> drops) {
        for (ItemStack drop : drops)
            if (!ItemHandlerHelper.insertItemStacked(handler, drop.copy(), true).isEmpty()) return false;
        return true;
    }

    /**
     * 扫描器决定的工作半径发生变化时，向客户端同步一次方块实体数据，
     * 以便客户端工作范围渲染能即时更新（客户端物品栏不随 GUI 槽位同步）。
     */
    private void syncRangeRadiusToClient() {
        int radius = getScanRadius();
        if (radius == scexSyncedRangeRadius) return;
        if (scexSyncedRangeRadius >= 0 && level != null) rangeShownAt = level.getGameTime();   // not when it is loaded
        scexSyncedRangeRadius = radius;
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    /**
     * 默认实现返回 null，会导致 {@link #syncRangeRadiusToClient()} 触发的方块更新
     * 无法携带方块实体数据发往客户端（表现为只有重新进入存档才刷新）。
     */
    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** 0.1.11.251: the range for its outline; the client never saw the scanner, so the outline was never drawn. */
    @Override
    protected void doWork() {
        if (!canWork()) { stopWork(); return; }
        if (progress < maxProgress) { isWorking = true; reason = MinerState.WORKING; return; }
        long now = level.getGameTime();
        if (now < retryAt) return;
        // 0.1.11.252: as many steps as the speed gives; what is left of the progress counts for the next tick
        for (int step = 1; ; step++) {
            reason = MinerState.WORKING;
            long before = energyStorage.getAmount();
            boolean owed = owedSteps > 0;
            if (owed) owedSteps--;
            boolean finished = owed || performMining();
            meter.spend(before - energyStorage.getAmount());
            if (!finished) {
                if (step > 1) backlog += maxProgress;   // this step is still owed
                if (reason != MinerState.WORKING) backlog = 0;
                if (reason.lamp != MachineStatus.RUNNING) pipeAt = -1;   // a wait is no measure
                retryAt = now + reason.retryTicks();
                if (reason.lamp == MachineStatus.RUNNING) isWorking = true; else stopWork();
                break;
            }
            progress = 0;
            isWorking = true;
            meter.done(now, energyStorage.getAmount());
            countFinishedOperation();   // 0.1.11.3: closes the work cycle
            if (step >= MAX_STEPS || backlog < maxProgress || !canWork()) break;
            backlog -= maxProgress;
        }
        ContainerToTank.markUnsaved(this);
    }

    @Override
    protected void updateProgress() {
        if (!isWorking) return;
        int step = takeProgressStep(), full = Math.max(1, maxProgress);
        if (reason == MinerState.WORKING || reason == MinerState.SLOWED) meter.want(Math.min(MAX_STEPS, (double) step / full));
        long total = Math.max(0, progress) + (long) step + backlog;
        progress = (int) Math.min(full, total);
        backlog = Math.min(total - progress, (long) MAX_STEPS * full);
    }

    /** 0.1.11.251: false leaves the cause in {@link #reason}; WORKING there means: go on in the next tick. */
    private boolean performMining() {
        if (!(level instanceof ServerLevel server)) return false;
        if (scexPipeAdvance.active()) return resumePipeAdvance(server);
        int radius = getScanRadius();
        if (scexRoute.active() && !inRange(scexRoute.target(), radius)) return leaveOre();   // the range became smaller
        if (scexRoute.active()) return advanceRoute(server);
        if (tipPos == null) { layerRadius = radius; return descend(server, worldPosition); }
        if (!available(server, tipPos)) return stall(MinerState.UNLOADED);
        if (!server.getBlockState(tipPos).is(mio_icif_blocks.BLOCK_MINING_TIP.get())) return findTip(server);
        if (radius != layerRadius) {
            // a larger range: what it adds to the layers above comes after the last layer
            if (layerRadius > 0 && radius > layerRadius)
                for (int y = tipPos.getY() + 1; y < worldPosition.getY() && widerLayers.size() < MAX_LAYERS; y++) widerLayers.add(y);
            layerRadius = radius;
            revisitY = null;
            resetLayer();
        }
        // the layer of the tip; after the last one, one of the layers with something left out
        while (true) {
            int y = layerY();
            if (!scexLayerReady) scanLayer(server, y);
            if (pumpLayer(server, y)) return stall(MinerState.PUMPING);
            BlockPos start = new BlockPos(worldPosition.getX(), y, worldPosition.getZ());
            while (currentOreIndex < oresInCurrentLayer.size()) {
                BlockPos ore = oresInCurrentLayer.get(currentOreIndex);
                if (!inRange(ore, radius)) { currentOreIndex++; continue; }
                if (!available(server, ore)) layerUnloaded = true;
                else if (isOre(server.getBlockState(ore))) {
                    boolean xFirst = clear(server, start, ore, false);
                    if (xFirst || clear(server, start, ore, true))
                        return scexRoute.begin(start, ore, calculateEnergyCost() * (1 + MinerRange.extraSteps(tunnel(ore))), !xFirst) ? advanceRoute(server) : stall(MinerState.FAULT);
                    layerSkipped++;
                }
                currentOreIndex++;
            }
            noteLayer(y);
            if (revisitY != null) {
                revisitY = null; resetLayer();
                if (!widerLayers.isEmpty()) return stall(MinerState.WORKING);
                return waitDone();
            }
            if (descend(server, tipPos)) return true;
            if (reason != MinerState.DONE) return false;
            if (!nextRevisit()) {
                if (layerSkipped > 0 || layerUnloaded) resetLayer();   // nothing above: the last layer is looked at again
                return waitDone();
            }
        }
    }

    private boolean inRange(BlockPos pos, int radius) {
        return Math.abs(pos.getX() - worldPosition.getX()) <= radius && Math.abs(pos.getZ() - worldPosition.getZ()) <= radius;
    }

    /** The length of the tunnel to an ore. */
    private int tunnel(BlockPos ore) { return Math.abs(ore.getX() - worldPosition.getX()) + Math.abs(ore.getZ() - worldPosition.getZ()); }

    private boolean stall(MinerState why) {
        reason = why;
        return false;
    }

    private boolean waitDone() { return stall(unloadedLayers.isEmpty() ? MinerState.DONE : MinerState.DONE_UNLOADED); }

    private int layerY() { return revisitY != null ? revisitY : tipPos.getY(); }

    private void noteLayer(int y) {
        if (layerSkipped > 0) skippedLayers.put(y, layerSkipped); else skippedLayers.remove(y);
        if (layerUnloaded) unloadedLayers.add(y); else unloadedLayers.remove(y);
        widerLayers.remove(y);
    }

    /** Takes the next layer above the tip with something left out, from the top down and round again. */
    private boolean nextRevisit() {
        var layers = new TreeSet<>(skippedLayers.keySet());
        layers.addAll(unloadedLayers);
        layers.addAll(widerLayers);
        layers.removeIf(y -> y <= tipPos.getY() || y >= worldPosition.getY());
        if (layers.isEmpty()) return false;
        Integer next = layers.lower(lastRevisit);
        revisitY = lastRevisit = next != null ? next : layers.last();
        resetLayer();
        return true;
    }

    /** The miner may dig along these cells: each can be mined, and none is or touches a fluid (it would run into the tunnel). */
    private boolean clear(ServerLevel server, BlockPos start, BlockPos ore, boolean zFirst) {
        for (BlockPos cell : MiningRoute.cells(start, ore, zFirst)) {
            if (!available(server, cell)) return false;
            BlockState state = server.getBlockState(cell);
            if (!state.getFluidState().isEmpty()) return false;
            if (state.isAir()) continue;
            if (!canMineBlock(state, cell) || MiningLayer.touchesFluid(server, cell)) return false;
        }
        return true;
    }

    /** Digs one block down and puts a pipe there. The shaft cannot go round anything: what is in the way stops it. */
    private boolean descend(ServerLevel server, BlockPos from) {
        BlockPos next = from.below();
        if (next.getY() < server.getMinBuildHeight()) return stall(MinerState.DONE);
        if (!available(server, next)) return stall(MinerState.UNLOADED);
        MinerState blocked = inShaft(server, next);
        if (blocked != null) return stall(blocked);
        if (!isMiningPipe(itemHandler.getStackInSlot(SLOT_PIPE))) return stall(MinerState.NO_PIPE);
        return scexRoute.begin(from, next, calculateEnergyCost()) ? advanceRoute(server) : stall(MinerState.FAULT);
    }

    /** What stops the shaft at this block, or null. A source is offered to the pumps. */
    private @Nullable MinerState inShaft(ServerLevel server, BlockPos pos) {
        BlockState state = server.getBlockState(pos);
        FluidState fluid = state.getFluidState();
        if (!fluid.isEmpty())
            return fluid.isSource() && tryConnectPumpForFluidExtraction(fluid.getType(), pos) ? MinerState.PUMPING : MinerState.SHAFT_FLUID;
        if (state.isAir()) return null;
        if (state.getDestroySpeed(server, pos) < 0) return MinerState.DONE;
        return canMineBlock(state, pos) ? null : MinerState.SHAFT_TOO_HARD;
    }

    /** The lowest block of the pipe column, or null; found from the miner down. */
    private @Nullable BlockPos lowestPipe(ServerLevel server) {
        BlockPos lowest = null;
        for (BlockPos pos = worldPosition.below(); available(server, pos); pos = pos.below()) {
            var state = server.getBlockState(pos);
            if (!state.is(mio_icif_blocks.BLOCK_MINING_PIPE.get()) && !state.is(mio_icif_blocks.BLOCK_MINING_TIP.get())) break;
            lowest = pos;
        }
        return lowest;
    }

    /** 0.1.11.251: the tip was broken: the lowest pipe left becomes the tip, without one the miner starts from the top. */
    private boolean findTip(ServerLevel server) {
        BlockPos lowest = lowestPipe(server);
        if (lowest == null) { clearColumnState(); return stall(MinerState.WORKING); }
        var state = server.getBlockState(lowest);
        if (!state.is(mio_icif_blocks.BLOCK_MINING_TIP.get()) && MiningPlacement.replace(server, lowest, state,
                mio_icif_blocks.BLOCK_MINING_TIP.get().defaultBlockState(), ItemStack.EMPTY, actionOwner) != PipeAdvance.Outcome.APPLIED)
            return stall(MinerState.SHAFT_PROTECTED);
        tipPos = lowest;
        currentDepth = Math.max(0, worldPosition.getY() - tipPos.getY() - 1);
        forgetSkipped(); resetLayer(); resetEnergyCost();
        return stall(MinerState.WORKING);
    }

    private boolean available(ServerLevel server, BlockPos pos) {
        return !server.isOutsideBuildHeight(pos) && server.getWorldBorder().isWithinBounds(pos)
            && server.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4);
    }

    private boolean advanceRoute(ServerLevel server) {
        if (!scexRoute.active() || scexRoute.invalid()) return stall(MinerState.FAULT);
        int examined = 0;
        while (!scexRoute.complete() && examined++ < 2 * MiningRoute.RADIUS && scexPendingDrops.isEmpty()) {
            var next = scexRoute.next();
            boolean descending = next.getX() == worldPosition.getX() && next.getZ() == worldPosition.getZ()
                && (tipPos == null || next.getY() < tipPos.getY());
            if (!available(server, next)) {
                if (descending) return stall(MinerState.UNLOADED);
                layerUnloaded = true;
                return leaveOre();
            }
            var state = server.getBlockState(next);
            if (state.isAir()) { scexRoute.advance(next); continue; }
            if (descending) {
                // Pump owns protection checks, successful source pickup and storage; never delete the source here.
                MinerState blocked = inShaft(server, next);
                if (blocked != null) return leaveShaft(blocked);
            } else if (!state.getFluidState().isEmpty() || !canMineBlock(state, next)) {
                layerSkipped++;
                return leaveOre();
            }
            var lootTool = getLootToolStack(server).copy();
            Runnable account = () -> { scexRoute.markPaid(); scexRoute.advance(next); };
            boolean laser = getDrillType() == DrillType.LASER;
            // 0.1.10.36: a laser in Super Heat mode smelts what it mines
            UnaryOperator<List<ItemStack>> heat = laser
                && mio_icif_laser_miner.superHeating(itemHandler.getStackInSlot(SLOT_DRILL))
                ? drops -> mio_icif_laser_miner.superHeat(server, drops) : null;
            var outcome = new MiningLoot.Outcome[]{MiningLoot.Outcome.RETRY};
            if (scexRoute.paid()) {
                outcome[0] = MiningLoot.take(server, next, lootTool, actionOwner, scexPendingDrops, this::canStoreDrops, null, account, heat);
            } else {
                // 0.1.11.252: no break event while there is too little power
                if (lacksPower(scexRoute.cost())) return stall(unpaid(scexRoute.cost()));
                long toolCost = toolCost();
                scexMiningPayment.attempt(energyStorage, itemHandler, SLOT_DRILL, getItemAPI(), scexRoute.cost(), toolCost,
                    payment -> (outcome[0] = MiningLoot.take(server, next, lootTool, actionOwner, scexPendingDrops, this::canStoreDrops,
                        payment, account, heat)) == MiningLoot.Outcome.REMOVED);
            }
            switch (outcome[0]) {
                case REMOVED -> {
                    flushPendingLoot();
                    if (!descending && isOre(state)) { rigOres++; rigOre = Block.getId(state); }
                }
                case REFUSED -> {
                    if (descending) return leaveShaft(MinerState.SHAFT_PROTECTED);
                    layerSkipped++;
                    return leaveOre();
                }
                case NO_ROOM -> { return stall(MinerState.OUTPUT_FULL); }
                case UNPAID -> { return stall(unpaid(scexRoute.cost())); }
                case RETRY -> { return stall(MinerState.WORKING); }
            }
        }
        if (!scexPendingDrops.isEmpty()) return stall(MinerState.OUTPUT_FULL);
        if (!scexRoute.complete()) return stall(MinerState.WORKING);
        var target = scexRoute.target();
        boolean descending = target.getX() == worldPosition.getX() && target.getZ() == worldPosition.getZ()
            && (tipPos == null || target.getY() < tipPos.getY());
        if (descending) {
            var pipe = itemHandler.getStackInSlot(SLOT_PIPE);
            if (!isMiningPipe(pipe)) return stall(MinerState.NO_PIPE);
            if (!scexPipeAdvance.begin(itemHandler, SLOT_PIPE, pipe.copyWithCount(1), tipPos, target)) return stall(MinerState.WORKING);
            return resumePipeAdvance(server);
        }
        owedSteps += MinerRange.extraSteps(tunnel(target));   // 0.1.11.255: a far ore takes longer, and costs as much more
        scexRoute.finish(); currentOreIndex++; resetEnergyCost(); ContainerToTank.markUnsaved(this);
        return true;
    }

    /** 0.1.11.251: gives up the way to this ore and goes on with the next one; what the route has paid is gone. */
    private boolean leaveOre() {
        scexRoute.abandon(); currentOreIndex++; resetEnergyCost();
        return stall(MinerState.WORKING);
    }

    /** The shaft waits. An unpaid route down is dropped, so that the next attempt looks at the block again. */
    private boolean leaveShaft(MinerState why) {
        if (!scexRoute.paid()) { scexRoute.abandon(); resetEnergyCost(); }
        return stall(why);
    }

    /** Which of the two could not pay: the machine, or the charge of its drill. */
    private MinerState unpaid(long cost) {
        if (!lacksPower(cost)) return MinerState.TOOL_EMPTY;
        return meter.shortOfPower(level.getGameTime(), energyStorage.getAmount()) ? MinerState.SLOWED : MinerState.NO_POWER;
    }

    private boolean lacksPower(long cost) {
        long need = Math.max(0, cost - scexMiningPayment.machineCredit());
        return energyStorage.consumeEnergyInternal(need, true) < need;
    }

    /** A drill pays 1 EU of its charge per route; the laser pays MINER_LASER_COST. */
    private long toolCost() {
        if (getDrillType() == DrillType.LASER) return mio_icif_laser_miner.MINER_LASER_COST;
        return getItemAPI().isElectricTool(itemHandler.getStackInSlot(SLOT_DRILL)) ? 1 : 0;
    }

    private boolean resumePipeAdvance(ServerLevel server) {
        if (!scexPipeAdvance.belongsTo(worldPosition, server.getMinBuildHeight(), server.getMaxBuildHeight())) return stall(MinerState.FAULT);
        if (!scexPipeAdvance.advance(new PipeAdvance.WorldAccess() {
            public PipeAdvance.Outcome placeTip(BlockPos target) {
                if (!available(server, target)) return PipeAdvance.Outcome.RETRY;
                var before = server.getBlockState(target);
                if (!before.isAir()) return PipeAdvance.Outcome.RETRY;
                return MiningPlacement.replace(server, target, before, mio_icif_blocks.BLOCK_MINING_TIP.get().defaultBlockState(),
                    scexPipeAdvance.reserved(), actionOwner);
            }
            public PipeAdvance.Outcome replaceOldTip(BlockPos previous) {
                if (!available(server, previous)) return PipeAdvance.Outcome.RETRY;
                var before = server.getBlockState(previous);
                if (!before.is(mio_icif_blocks.BLOCK_MINING_TIP.get())) return PipeAdvance.Outcome.RETRY;
                return MiningPlacement.replace(server, previous, before, mio_icif_blocks.BLOCK_MINING_PIPE.get().defaultBlockState(),
                    ItemStack.EMPTY, actionOwner);
            }
        })) {
            BlockPos at = scexPipeAdvance.target();
            return stall(scexPipeAdvance.uncertain() ? MinerState.FAULT : !available(server, at) ? MinerState.UNLOADED
                : !server.getFluidState(at).isEmpty() ? MinerState.SHAFT_FLUID : MinerState.SHAFT_PROTECTED);
        }
        tipPos = scexPipeAdvance.target();
        long now = server.getGameTime();
        if (pipeAt >= 0) layerTicks = layerTicks <= 0 ? now - pipeAt : 0.8 * layerTicks + 0.2 * (now - pipeAt);
        pipeAt = now;
        currentDepth = Math.max(0, worldPosition.getY() - tipPos.getY() - 1);
        if (scexRoute.active() && scexRoute.complete()) scexRoute.finish();
        scexPipeAdvance.finish(); resetEnergyCost();
        resetLayer();
        ContainerToTank.markUnsaved(this); return true;
    }

    private void scanLayer(ServerLevel server, int y) {
        int radius = getScanRadius();
        resetLayer();
        var center = new BlockPos(worldPosition.getX(), y, worldPosition.getZ());
        for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++) {
            var candidate = center.offset(x, 0, z);
            if (candidate.equals(center) || !server.getWorldBorder().isWithinBounds(candidate)) continue;
            if (!available(server, candidate)) layerUnloaded = true;
            else if (isOre(server.getBlockState(candidate))) oresInCurrentLayer.add(candidate);
        }
        scexLayerReady = true;
        ContainerToTank.markUnsaved(this);
    }

    /**
     * Checks if the miner can mine this block.
     * The miner cannot mine air, bedrock, liquids or unbreakable blocks. The drill type sets further limits.
     */
    private boolean canMineBlock(BlockState state, BlockPos pos) {
        // 0.1.11.374: air, bedrock, fluids (waterlogged blocks too) and unbreakable blocks: the rules of both miners
        if (!MiningRules.canMine(level, state, pos)) return false;

        // The drill type sets which blocks the miner can mine.
        return switch (getDrillType()) {
            case IRON -> canIronDrillMine(state);
            case DIAMOND, IRIDIUM, LASER -> canDiamondDrillMine(state);
            default -> false;
        };
    }

    /**
     * Checks if the iron drill can mine this block.
     */
    private boolean canIronDrillMine(BlockState state) {
        // The iron drill cannot mine blocks that need a diamond tool.
        if (state.is(BlockTags.NEEDS_DIAMOND_TOOL)) {
            return false;
        }
        // The iron drill can mine all other blocks, regardless of hardness.
        return true;
    }

    /**
     * Checks if the diamond drill or the iridium drill can mine this block.
     */
    private boolean canDiamondDrillMine(BlockState state) {
        // These drills can mine all blocks, regardless of hardness.
        return true;
    }

    private int[] lootOutputSlots() {
        return IntStream.range(SLOT_STORAGE_START, SLOT_STORAGE_END).toArray();
    }

    private void flushPendingLoot() {
        if (!scexPendingDrops.isEmpty()) scexPendingDrops.commitOwned(itemHandler, lootOutputSlots());
    }

    /**
     * Checks if the storage slots have space for all the drops.
     */
    private boolean canStoreDrops(List<ItemStack> drops) {
        return drops.isEmpty() || RecipeSlots.outputs(itemHandler, lootOutputSlots(), drops).isPresent();
    }

    /**
     * Returns the tool stack that the loot calculation uses.
     * For the iridium drill, the copy gets Fortune III in mode 0 or Silk Touch in mode 1.
     */
    private ItemStack getLootToolStack(ServerLevel serverLevel) {
        ItemStack drill = itemHandler.getStackInSlot(SLOT_DRILL);
        // 0.1.10.36: the Mining Laser's drops are those of a plain diamond pickaxe, as when it is fired (Super Heat smelts them)
        if (getDrillType() == DrillType.LASER) return new ItemStack(Items.DIAMOND_PICKAXE);
        if (!(drill.getItem() instanceof mio_icif_iridium_driller)) {
            return drill;
        }

        // The loot calculation does not fire the iridium drill mode event. Add the mode enchantment to a copy of the drill explicitly.
        ItemStack tool = drill.copy();
        var enchantmentLookup = serverLevel.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);

        // Read the iridium drill mode: 0 = Fortune, 1 = Silk Touch.
        int mode = 0;
        var customData = tool.get(DataComponents.CUSTOM_DATA);
        if (customData != null) {
            var tag = customData.copyTag();
            if (tag.contains("iridium_driller_mode")) {
                mode = tag.getInt("iridium_driller_mode");
            }
        }

        ItemEnchantments.Mutable ench =
            new ItemEnchantments.Mutable(
                tool.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY));

        if (mode == 0) {
            enchantmentLookup.get(Enchantments.FORTUNE).ifPresent(holder -> ench.set(holder, 3));
        } else {
            enchantmentLookup.get(Enchantments.SILK_TOUCH).ifPresent(holder -> ench.set(holder, 1));
        }
        tool.set(DataComponents.ENCHANTMENTS, ench.toImmutable());
        return tool;
    }

    @Override
    protected void stopWork() {
        super.stopWork();
    }

    /**
     * Runs the miner logic on each tick.
     */
        public static void tick(Level level, BlockPos pos, BlockState state, MinerBlockEntity blockEntity) {
        if (!blockEntity.actionOwner.canAct()) { blockEntity.stopWork(); return; }
        AbstractProcessingMachineBlockEntity.tick(level, pos, state, blockEntity);

        if (!level.isClientSide()) {
            blockEntity.chargeTools();

            // 0.1.11.299: off after LIT_OFF_DELAY ticks without work, as the processing machines (each switch is a block update)
            blockEntity.syncLit(level, pos, state, mio_icif_block_miner_elc.LIT);
        }
    }

    private void chargeTools() {
        if (scexPendingDrops.isBusy() || scexMiningPayment.isBusy() || scexPipeAdvance.isBusy()) return;
        // 0.1.11.252: mining first; an empty iridium drill took all the power for minutes
        boolean mining = getDrillType() != DrillType.NONE && minerState().mining();
        long reserve = mining ? Math.min(energyStorage.getCapacity() / 2, Math.max(typicalCost(), 20L * fullSpeedPower())) : 0;
        long second = (long) Math.ceil(20 * Math.min(MAX_STEPS, exactProgressPerTick() / Math.max(1, maxProgress))) * toolCost();
        ToolEnergy.chargeAfterWork(itemHandler, SLOT_DRILL, energyStorage, getItemAPI(), second, reserve);
        ToolEnergy.chargeAfterWork(itemHandler, SLOT_SCANNER, energyStorage, getItemAPI(), 0, reserve);
    }

    /** The drill and the scanner set the cost of a step, the speed and the range. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.words("spec.mio_icif.per_operation", Component.translatable("spec.mio_icif.per_operation.miner",
            Quantity.exact(SiTuningValues.MINER_IRON_DRILL_MIN.get() + SiTuningValues.MINER_OD_SCANNER_MIN.get()),
            Quantity.exact(SiTuningValues.MINER_IRIDIUM_DRILL_MAX.get() + SiTuningValues.MINER_OV_SCANNER_MAX.get())), true);
        out.words("spec.mio_icif.mining_speed", Component.translatable("spec.mio_icif.mining_speed.drill",
            SPEED_IRON * 20 / DEFAULT_WORK_TIME, SPEED_LASER * 20 / DEFAULT_WORK_TIME), true);
        out.words("spec.mio_icif.range", Component.translatable("spec.mio_icif.range.scanner", SCAN_RADIUS_OD, SCAN_RADIUS_OV), true);
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        CompoundTag tag = s.tag();
        currentEnergyCost = Math.max(0, s.io("scex_mining_cost", currentEnergyCost, StateIO.PLACE));
        scexLayerReady = s.io("scex_layer_ready", scexLayerReady, StateIO.PLACE);
        currentDepth = Math.max(0, s.io("CurrentDepth", currentDepth, StateIO.PLACE));
        currentOreIndex = Math.max(0, s.io("CurrentOreIndex", currentOreIndex, StateIO.PLACE));
        retractMode = s.io("IsPaused", retractMode, StateIO.PLACE);   // 0.1.10.36: the former unused pause flag holds the Retract button
        retractStatus = Math.clamp(s.io("scex_retract_status", retractStatus), STATUS_IDLE, STATUS_NO_ENERGY);
        layerSkipped = Math.max(0, s.io("scex_layer_skipped", layerSkipped, StateIO.PLACE));
        layerUnloaded = s.io("scex_layer_unloaded", layerUnloaded, StateIO.PLACE);
        layerRadius = Math.clamp(s.io("scex_layer_radius", layerRadius, StateIO.PLACE), 0, MiningRoute.RADIUS);
        owedSteps = Math.clamp(s.io("scex_owed_steps", owedSteps, StateIO.PLACE), 0, 16);
        tipPos = s.pos("TipPos", s.loading() && !s.receiving() ? null : tipPos, StateIO.PLACE);
        if (s.loading()) rangeChoice = MinerRange.load(tag);
        else s.io("scex_range_choice", rangeChoice, StateIO.SYNC);
        rangeShownAt = s.io("scex_range_at", rangeShownAt, StateIO.SYNC_ONLY);
        if (s.sending()) {
            tag.putInt("scex_range", getScanRadius());
            tag.put("scex_rig", rigView().save());   // 0.1.11.254
        }
        if (s.receiving()) {
            clientRange = Math.clamp(tag.getInt("scex_range"), 0, MiningRoute.RADIUS);
            rig.see(MinerRig.View.load(tag.getCompound("scex_rig")));
        }
        s.off(StateIO.PLACE, ACTION_OWNER_KEY, "OreCount", "scex_mining_route", "scex_pipe_advance", "scex_mining_payment", "scex_pending_mining_drops",
            "scex_skipped_layers", "scex_unloaded_layers", "scex_revisit_y", "scex_wider_layers");
        for (int i = 0; i < oresInCurrentLayer.size(); i++) s.off(StateIO.PLACE, "Ore" + i + "X", "Ore" + i + "Y", "Ore" + i + "Z");
        if (s.saving()) {
            tag.put(ACTION_OWNER_KEY, actionOwner.save());
            tag.put("scex_pending_mining_drops", scexPendingDrops.save(s.registries()));
            tag.put("scex_mining_route", scexRoute.save());
            tag.put("scex_mining_payment", scexMiningPayment.save());
            tag.put("scex_pipe_advance", scexPipeAdvance.save(s.registries()));
            if (!skippedLayers.isEmpty())
                tag.putIntArray("scex_skipped_layers", skippedLayers.entrySet().stream().flatMapToInt(e -> IntStream.of(e.getKey(), e.getValue())).toArray());
            if (!unloadedLayers.isEmpty()) tag.putIntArray("scex_unloaded_layers", unloadedLayers.stream().mapToInt(Integer::intValue).toArray());
            if (revisitY != null) tag.putInt("scex_revisit_y", revisitY);
            if (!widerLayers.isEmpty()) tag.putIntArray("scex_wider_layers", widerLayers.stream().mapToInt(Integer::intValue).toArray());
            // Save the ore list of the current layer.
            tag.putInt("OreCount", oresInCurrentLayer.size());
            for (int i = 0; i < oresInCurrentLayer.size(); i++) {
                BlockPos pos = oresInCurrentLayer.get(i);
                tag.putInt("Ore" + i + "X", pos.getX());
                tag.putInt("Ore" + i + "Y", pos.getY());
                tag.putInt("Ore" + i + "Z", pos.getZ());
            }
        }
        if (s.loading() && !s.receiving()) {
            actionOwner = MachineActionOwner.load(tag, ACTION_OWNER_KEY, LEGACY_ACTOR);
            scexPendingDrops.load(s.registries(), tag.getList("scex_pending_mining_drops", Tag.TAG_COMPOUND));
            scexRoute.load(tag.getCompound("scex_mining_route"));
            scexMiningPayment.load(tag.getCompound("scex_mining_payment"));
            scexPipeAdvance.load(tag.getCompound("scex_pipe_advance"), s.registries());
            skippedLayers.clear(); unloadedLayers.clear(); widerLayers.clear(); revisitY = null; lastRevisit = Integer.MAX_VALUE;
            int[] skipped = tag.getIntArray("scex_skipped_layers");
            for (int i = 0; i + 1 < skipped.length && i < 2 * MAX_LAYERS; i += 2) if (skipped[i + 1] > 0) skippedLayers.put(skipped[i], skipped[i + 1]);
            for (int y : tag.getIntArray("scex_unloaded_layers")) if (unloadedLayers.size() < MAX_LAYERS) unloadedLayers.add(y);
            for (int y : tag.getIntArray("scex_wider_layers")) if (widerLayers.size() < MAX_LAYERS) widerLayers.add(y);
            if (tag.contains("scex_revisit_y")) revisitY = tag.getInt("scex_revisit_y");
            if (revisitY != null && (tipPos == null || revisitY <= tipPos.getY() || revisitY >= worldPosition.getY())) {
                revisitY = null; scexLayerReady = false;
            }
            // Load the ore list of the current layer.
            oresInCurrentLayer.clear();
            int oreCount = Math.clamp(tag.getInt("OreCount"), 0, (2 * MiningRoute.RADIUS + 1) * (2 * MiningRoute.RADIUS + 1));
            var unique = new HashSet<BlockPos>();
            for (int i = 0; i < oreCount; i++) {
                int x = tag.getInt("Ore" + i + "X");
                int y = tag.getInt("Ore" + i + "Y");
                int z = tag.getInt("Ore" + i + "Z");
                var candidate = new BlockPos(x, y, z);
                if (tipPos == null || y != layerY() || Math.abs((long) x - worldPosition.getX()) > MiningRoute.RADIUS
                        || Math.abs((long) z - worldPosition.getZ()) > MiningRoute.RADIUS || !unique.add(candidate)) {
                    oresInCurrentLayer.clear(); scexLayerReady = false; break;
                }
                oresInCurrentLayer.add(candidate);
            }
            currentOreIndex = Math.min(currentOreIndex, oresInCurrentLayer.size());
            if (tipPos != null && (tipPos.getX() != worldPosition.getX() || tipPos.getZ() != worldPosition.getZ())) {
                tipPos = null;
            }
            if (tipPos == null) { forgetSkipped(); resetLayer(); }   // 0.1.11.252: what was left out belongs to another place
        }
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.mio_icif.miner_elc");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new MinerMenu(containerId, playerInventory, this);
    }

    // Drill types.
    private enum DrillType {
        NONE, IRON, DIAMOND, IRIDIUM, LASER
    }

    // Scanner types (OD scanner and OV scanner).
    private enum ScannerType {
        NONE, OD, OV
    }

    @Override
    public List<WorkArea> workAreas() {
        int r = getScanRadius();
        int bottom = level != null ? level.getMinBuildHeight() : worldPosition.getY() - 64;
        List<WorkArea> out = new ArrayList<>();
        out.add(new WorkArea(new AABB(worldPosition.getX() - r, bottom, worldPosition.getZ() - r,
            worldPosition.getX() + r + 1, worldPosition.getY(), worldPosition.getZ() + r + 1), WorkArea.MINING, WorkArea.PRIMARY));
        if (tipPos != null) out.add(WorkArea.box(new BlockPos(worldPosition.getX(), tipPos.getY(), worldPosition.getZ()), r, 0, 0, r, WorkArea.MINING).asEnvelope());
        return out;
    }

}
