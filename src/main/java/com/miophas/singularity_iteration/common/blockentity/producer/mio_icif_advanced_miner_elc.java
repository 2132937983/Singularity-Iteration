package com.miophas.singularity_iteration.common.blockentity.producer;

import com.miophas.singularity_iteration.common.util.StackNbt;

import com.mojang.authlib.GameProfile;
import com.miophas.singularity_iteration.core.runtime.upgrade.MachineUpgradeStats;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_od_scanner;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_ov_scanner;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.runtime.processing.PendingDrops;
import com.miophas.singularity_iteration.core.runtime.processing.MiningLoot;
import com.miophas.singularity_iteration.core.runtime.processing.MiningPayment;
import com.miophas.singularity_iteration.core.runtime.processing.MiningLayer;
import com.miophas.singularity_iteration.core.runtime.processing.MachineActionOwner;
import com.miophas.singularity_iteration.core.runtime.energy.ToolEnergy;
import com.miophas.singularity_iteration.core.runtime.energy.ContainerToTank;
import com.miophas.singularity_iteration.common.machine.MinerCore;
import com.miophas.singularity_iteration.common.machine.MinerMeter;
import com.miophas.singularity_iteration.common.machine.MinerRange;
import com.miophas.singularity_iteration.common.machine.MinerState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import com.mojang.logging.LogUtils;

/**
 * 高级采矿机方块实体类
 * 继承自普通采矿机，但具有以下特点 * - 不需要采矿管道和钻头
 * - 内置超大存储7格）
 * - 支持升级插槽（超频、能量存储、牵引光束）
 * - 支持精确采集模式
 * - 自动处理液体（不需要泵 * - 更大的扫描范围（9x9 * - HV电压等级
 */
public class mio_icif_advanced_miner_elc extends AbstractProcessingMachineBlockEntity implements com.miophas.singularity_iteration.common.area.WorkAreaProvider, MiningRangeProvider, MinerStateProvider {
    private static final String ACTION_OWNER_KEY = "scex_machine_action_owner";
    private static final GameProfile LEGACY_ACTOR = new GameProfile(
        UUID.nameUUIDFromBytes("siteration:automated_miner".getBytes(StandardCharsets.UTF_8)), "[SI Miner]");
    private final MiningPayment scexMiningPayment = new MiningPayment(() -> ContainerToTank.markUnsaved(this));
    private boolean scexScanConfigurationDirty = true;
    private final int[] scexOutputCursors = new int[6];
    private final boolean[] scexOutputScanned = new boolean[6];
    private ItemStack scexOutputHead = ItemStack.EMPTY;
    private final PendingDrops scexPendingDrops = new PendingDrops(() -> ContainerToTank.markUnsaved(this));
    private MachineActionOwner actionOwner = MachineActionOwner.legacy(LEGACY_ACTOR);


    private static final SlotLayout LAYOUT = SlotLayout.builder()
        .battery()  // 电池
       .extra(1)   // 扫描仪槽
        .upgrade(4) // 升级
   .build();

    // 槽位定义 - 匹配原版IC2高级采矿机GUI布局
    public static final int SLOT_BATTERY = 0; // Battery slot (8,80)
    public static final int SLOT_SCANNER = 1;        // 扫描仪槽 (8,26)
    public static final int SLOT_UPGRADE_START = 2; // First upgrade slot (152,26). 4 slots in a vertical column.
    public static final int SLOT_UPGRADE_COUNT = 4;
    public static final int SLOT_UPGRADE_END = SLOT_UPGRADE_START + SLOT_UPGRADE_COUNT; // 6
    public static final int TOTAL_SLOTS = 6;         // itemHandler实际槽位数（电池、扫描仪、升级）
    // Filter slots. These are ghost slots and are not part of itemHandler.
    public static final int FILTER_COUNT = 15;       // 15(3 - 用于黑白名单
    public static final int FILTER_ROWS = 3;
    public static final int FILTER_COLS = 5;
    public static final int FILTER_START_X = 36;
    public static final int FILTER_START_Y = 44;

    // Default settings: HV tier, the same as the original IC2 advanced miner.
    public static final long DEFAULT_CAPACITY = 4000000L;  // 4M EU
    public static final long DEFAULT_MAX_RECEIVE = 512L;   // HV 512 EU/t
    public static final long DEFAULT_MAX_EXTRACT = 512L;   // 最大提取速率
    public static final int DEFAULT_WORK_TIME = 1;         // 0.1.11.252: a block a tick
    public static final long DEFAULT_ENERGY_PER_TICK = 0L; // 动态计
    /**
     * 0.1.11.252 (miner overhaul K2): 256 EU from the machine for each block and nothing from the scanner (it was 512 and
     * 64). Without overclockers 1 block a tick; each overclocker adds another, up to {@link #MAX_BLOCKS_PER_TICK}.
     */
    public static final int BASE_ENERGY_COST = 256;
    public static final int MAX_BLOCKS_PER_TICK = 32;
    /** 0.1.11.252: the scanner pays this for each layer it looks through before the mining. */
    public static final int SCAN_LAYER_COST = 64;
    /** Positions scanned in a tick, at most one layer: about 12 s for 97 x 97 x 124 (0.1.11.255, was 2700). */
    private static final int SCANNED_PER_TICK = 5000;
    /** While mining: layers listed and positions looked at in a tick. */
    private static final int LAYERS_PER_TICK = 4, LOOKS_PER_TICK = 256;
    /** Slots of the containers next to it that are tried in a tick. */
    private static final int OUTPUT_SLOTS_PER_TICK = 2048;
    // Scan area: 9x9 blocks.
    public static final int SCAN_RADIUS = 4; // 9x9范围，向四个方向延伸4
    // 升级类型
    public enum UpgradeType {
        NONE,
        OVERCLOCKER,      // 超频升级：加速但增加耗电
        ENERGY_STORAGE,   // 能量存储升级：增加能量容
        TRACTOR_BEAM      // 牵引光束升级：增加采集范围
        }

    // 机器状态
private int currentDepth = 0;           // 当前挖掘深度
    // 已同步到客户端的工作半径，用于在扫描器变化时触发一次方块实体同步
    private int scexSyncedRangeRadius = -1;
    private BlockPos tipPos = null;         // 采矿尖端位置
    /** What to mine in the layer of {@link #tipPos}, from the middle out, and the next of it (not saved: listed again). */
    private final List<BlockPos> targets = new ArrayList<>();
    private int nextTarget;
    private boolean layerListed;
    private boolean silkTouchMode = false;  // 精确采集模式
    private boolean autoEjectMode = false;  // 自动弹出模式（将物品输出到相邻容器）
    private boolean whitelistMode = false;  // 白名单模式（true=白名单，false=黑名单）

    // 过滤槽（幽灵槽，用于黑白名单过滤配置）
    private final ItemStack[] filterStacks = new ItemStack[FILTER_COUNT];

    // 升级缓存
    private int overclockerCount = 0;
    private int energyStorageCount = 0;
    private int tractorBeamCount = 0;
    private int effectiveScanRadius = SCAN_RADIUS;

    // 0.1.11.252 (miner overhaul K2): the scan before the mining
    /**
     * How much there is to mine in each layer of this pass, from {@link #passTop} down to the bottom of the world; null
     * before the scan. Layers without anything are passed over. Only a hint: each layer is looked at again when its turn comes.
     */
    private int @Nullable [] layerLeft;
    private int passTop;
    /** The next layer to scan; below the world when the scan is over. */
    private int scanY;
    private int scanCredit;
    /** The radius the pass began with; -1 in a machine saved before 0.1.11.252. */
    private int passRadius = -1;
    /**
     * Mines ores only (a whitelist decides alone). On in a new machine; off in one that was saved before 0.1.11.252, which
     * goes on mining everything.
     */
    private boolean oresOnly = true;
    /** {@link #wanted} for each block state, until the settings change. */
    private final it.unimi.dsi.fastutil.objects.Reference2BooleanOpenHashMap<BlockState> wantedStates = new it.unimi.dsi.fastutil.objects.Reference2BooleanOpenHashMap<>();
    private final MinerMeter meter = new MinerMeter();

    // 0.1.11.253 (miner overhaul K3): what the scan found, for the screen
    /** Most kinds of ore in the list, and the size of the picture of the ground. */
    public static final int MAX_ORES = 36, MAP_W = 28, MAP_H = 23;
    /** One kind of ore: what the same c:ores/ tag names counts as one (stone and deepslate), without such a tag each block. */
    private static final class Ore {
        final String key;
        final net.minecraft.world.level.block.Block icon;
        int count;
        Ore(String key, net.minecraft.world.level.block.Block icon) { this.key = key; this.icon = icon; }
    }
    /** What the scan found, in the order it was found; the count goes down with the mining. */
    private final List<Ore> ores = new ArrayList<>();
    /** The kinds that are left in the ground (by key; not in the whitelist mode). */
    private final java.util.TreeSet<String> oresOff = new java.util.TreeSet<>();
    private final it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap<net.minecraft.world.level.block.Block, String> oreKeys = new it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap<>();
    /** A cut through the ground three blocks thick, east to west through the machine: 0 or the place in {@link #ores} + 1. */
    private final byte[] map = new byte[MAP_W * MAP_H];
    private final byte[] mapVotes = new byte[MAP_W * MAP_H];
    /** Puts a cobblestone from a container next to it into each hole. */
    private boolean fillHoles;
    private long fillAt;
    private long outputTick = Long.MIN_VALUE;
    private int outputBudget;

    // 0.1.11.251 (miner overhaul K1): why it waits, and what it left out
    private MinerState reason = MinerState.WORKING;
    /** Game times of the next attempt after one that failed, and of the next delivery into full containers (not saved). */
    private long retryAt, deliverAt;
    /** A container next to the machine takes such items, though it has no room now (of the current output scan). */
    private boolean scexOutputTakes;
    /** Blocks left out (a claim, a fluid beside them), the longest waiting first; tried again after the last layer. */
    private final it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet skipped = new it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet();
    /** More blocks left out than {@link #MAX_SKIPPED}: only counted. */
    private int skippedMore;
    /** Chunks that were not loaded when their blocks' turn came; a pass of their own mines them later. */
    private final it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet unloadedChunks = new it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet();
    /** The chunks of such a pass; empty in the first pass, which goes through the whole range. */
    private final it.unimi.dsi.fastutil.longs.LongOpenHashSet passChunks = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
    private static final int MAX_SKIPPED = 2048, MAX_CHUNKS = 64, RETRIED_AT_ONCE = 16;
    /** Client: the radius the server sent ({@link #getUpdateTag}); the client does not know the scanner. */
    private int clientRange;

    /**
     * 用于 BlockEntityType.Builder 的构造函
*/
    public mio_icif_advanced_miner_elc(BlockPos pos, BlockState state) {
        this(pos, state, mio_icif_block_entities.ADVANCED_MINER_ELC_ENTITY_TYPE.get());
    }

    public mio_icif_advanced_miner_elc(BlockPos pos, BlockState state, BlockEntityType<?> type) {
        super(pos, state, type,
            DEFAULT_CAPACITY,
            DEFAULT_MAX_RECEIVE,
            DEFAULT_MAX_EXTRACT,
            DEFAULT_WORK_TIME,
            LAYOUT,
            DEFAULT_ENERGY_PER_TICK,
            CableTier.HV); // HV电压等级

        // 初始化过滤槽
        for (int i = 0; i < FILTER_COUNT; i++) {
            filterStacks[i] = ItemStack.EMPTY;
        }
    }

    /**
     * 覆写物品栏创建逻辑，使升级槽内容变化时立即标记扫描配置失效。
     *
     * <p>基类 {@code onInventoryChanged} 是 final 的，无法感知本机自己的
     * {@code scexScanConfigurationDirty}；若不在这里标记，超频/储能升级需要等到
     * {@code onTick} 中每 100 tick 一次的周期性重扫才会生效（最长 5 秒延迟），
     * 表现为"装了超频但每周期挖掘数量没涨"。
     */
    @Override
    protected com.miophas.singularity_iteration.core.prefab.inventory.MachineItemHandler createItemHandler(SlotLayout layout) {
        com.miophas.singularity_iteration.core.prefab.inventory.MachineItemHandler handler =
            new com.miophas.singularity_iteration.core.prefab.inventory.MachineItemHandler(layout) {
                @Override
                protected void onContentsChanged(int slot) {
                    onInventoryChanged(slot);
                    if (layout.isType(slot, com.miophas.singularity_iteration.core.prefab.inventory.SlotType.UPGRADE)) {
                        scexScanConfigurationDirty = true;
                    }
                }
            };
        handler.setValidator(this);
        return handler;
    }

    /**
     * 获取过滤槽物
*/
    public ItemStack getFilterStack(int index) {
        if (index >= 0 && index < FILTER_COUNT) {
            return filterStacks[index].copy();
        }
        return ItemStack.EMPTY;
    }

    /**
     * 设置过滤槽物
*/
    public void setFilterStack(int index, ItemStack stack) {
        if (index >= 0 && index < FILTER_COUNT) {
            boolean other = !ItemStack.isSameItem(filterStacks[index], stack);
            filterStacks[index] = stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1);
            if (other) restart();
            setChanged();
            if (level != null && !level.isClientSide()) {
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            }
        }
    }

    @Override
    public boolean isItemValidForSlot(int slot, ItemStack stack) {
        return switch (slot) {
            case SLOT_SCANNER -> isScanner(stack);
            default -> {
                // 升级
           if (slot >= SLOT_UPGRADE_START && slot < SLOT_UPGRADE_END) {
                    yield isUpgrade(stack);
                }
                yield false;
            }
        };
    }

    /**
     * 检查物品是否是扫描
*/
    private boolean isScanner(ItemStack stack) {
        return stack.getItem() instanceof mio_icif_od_scanner || stack.getItem() instanceof mio_icif_ov_scanner;
    }

    /**
     * 获取扫描器类
*/
    private ScannerType getScannerType() {
        var scanner = itemHandler.getStackInSlot(SLOT_SCANNER);
        if (scanner.getItem() instanceof mio_icif_ov_scanner) return ScannerType.OV;
        if (scanner.getItem() instanceof mio_icif_od_scanner) return ScannerType.OD;
        return ScannerType.NONE;
    }

    /**
     * 扫描器类
*/
    private enum ScannerType {
        NONE,   // 无扫描器
        OD,     // OD扫描- 7x7范围
        OV      // OV扫描- 13x13范围
    }

    /**
     * 根据扫描器类型获取扫描半
*/
        private int getScanRadiusByScanner() {
        return MinerRange.radius(rangeChoice, maxRadius(), getScannerType() == ScannerType.OV ? 32 : 16);
    }

    /** 0.1.11.255: 48 and 24 (32 and 16 before). */
    @Override
    public int maxRadius() {
        return switch (getScannerType()) {
            case OV -> 48;
            case OD -> 24;
            default -> 0;
        };
    }

    @Override
    public int minedLayer() { return clientRange > 0 ? worldPosition.getY() - 1 - currentDepth : Integer.MIN_VALUE; }

    // ------------------------------------------------------------------ 0.1.11.255: the range

    /** {@link MinerRange#FULL} in a new machine; {@link MinerRange#OLD} in one saved before 0.1.11.255. */
    private int rangeChoice = MinerRange.FULL;
    /** Game time at which the range was placed or changed last (server, then client; not saved). */
    private long rangeShownAt = Long.MIN_VALUE / 2;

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
        if (level == null || level.isClientSide()) return;
        rangeShownAt = level.getGameTime();
        ContainerToTank.markUnsaved(this);
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override
    public long rangeShownAt() { return rangeShownAt; }

    // ------------------------------------------------------------------ 0.1.11.256 (miner overhaul K5): the effects

    private final com.miophas.singularity_iteration.common.machine.MinerFxPacket.Log effects =
        new com.miophas.singularity_iteration.common.machine.MinerFxPacket.Log(worldPosition);
    private final MinerCore core = new MinerCore();
    private int sentMode = -1;
    private long sentModeAt;

    /** Client: the core and what flies round it. */
    public MinerCore core() { return core; }

    private int coreMode() {
        MinerState state = minerState();
        if (state == MinerState.SCANNING) return MinerCore.SCANNING;
        return switch (state.lamp) {
            case RUNNING -> MinerCore.MINING;
            case OFF -> MinerCore.REST;
            default -> MinerCore.STOPPED;
        };
    }

    /** At most every 10 ticks, when it changed. */
    private void syncMode() {
        long now = level.getGameTime();
        int mode = coreMode();
        if (mode == sentMode || now >= sentModeAt && now - sentModeAt < 10) return;
        sentMode = mode;
        sentModeAt = now;
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }

    private int sentDepth;

    /** The client draws a frame at the layer that is mined: at most once a second, when it changed. */
    private void syncDepth() {
        if (level == null || level.getGameTime() % 20 != 0 || currentDepth == sentDepth) return;
        sentDepth = currentDepth;
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }

    /** 客户端渲染工作范围边界时使用的水平半径，与实际开挖范围保持一致。 */
    @Override
    public int getMiningRangeRadius() {
        return level != null && level.isClientSide() ? clientRange : Math.clamp(getScanRadiusByScanner(), 0, MiningLayer.MAX_RADIUS);
    }

    /**
     * 检查物品是否是升级
     */
    private boolean isUpgrade(ItemStack stack) {
        return stack.getItem() instanceof com.miophas.singularity_iteration.common.item.upgrade.mio_icif_upgrade;
    }

    /**
     * 获取指定方向可访问的槽位
     * 高级采矿机：没有可外部访问的槽位（过滤槽是幽灵槽，不占用itemHandler
*/
    @Override
    protected int[] getSlotsForDirection(Direction side) {
        // 没有可外部访问的槽位
        return new int[0];
    }

    /**
     * 检查指定槽位是否可以从指定方向提取物品
     */
    @Override
    protected int getBatterySlot() {
        // 高级采矿机有电池
       return SLOT_BATTERY;
    }

    @Override
    protected boolean canExtractItem(int slot, @Nullable Direction side) {
        // 没有可提取的槽位（过滤槽是幽灵槽
   return false;
    }

    @Override
    protected boolean canWork() {
        if (!actionOwner.canAct() || scexMiningPayment.isBusy() || scexPendingDrops.isBusy() || !scexPendingDrops.isEmpty()) return false;
        // 检查基本条
   if (level == null || level.isClientSide()) {
            return false;
        }

        // 检查是否有扫描
   if (getScannerType() == ScannerType.NONE) {
            return false;
        }

        // 检查存储槽是否已满
        if (isStorageFull()) {
            return false;
        }

        // 能量检查延迟到 consumeEnergyForMining() 实际执行挖掘时才
   // 这样即使电网注入能量有延迟，采矿机也能正常启
        return true;
    }

    /**
     * 检查过滤槽是否已满（高级采矿机没有存储槽，挖掘的方块直接掉落或输出到相邻容器）
     * 这个方法现在始终返回 false，因为过滤槽满了不影响工
*/
    private boolean isStorageFull() {
        return false;
    }

        /**
     * 扫描并更新升级状态（使用 MachineUpgradeStats 统一读取逻辑
    */
        private void scanUpgrades() {
        MachineUpgradeStats stats = MachineUpgradeStats.fromInventory(itemHandler, SLOT_UPGRADE_START, SLOT_UPGRADE_COUNT);

        int newOverclockerCount = getActiveOverclockers();   // 0.1.11.252: with the slider, which did nothing here
        int newEnergyStorageCount = stats.energyStorageCount;

        overclockerCount = newOverclockerCount;
        energyStorageCount = newEnergyStorageCount;
        // 超频升级不影响扫描范围，只影响每周期挖掘方块
       tractorBeamCount = 0;

        // 扫描范围只由扫描器类型决
       effectiveScanRadius = getScanRadiusByScanner();

        long newCapacity = DEFAULT_CAPACITY + (Math.max(0, energyStorageCount) * 100000L);
        if (energyStorage.getCapacity() != newCapacity) {
            energyStorage.setCapacity(newCapacity);
        }
    }

    /** 0.1.11.35: what the miner really used (it pays per block), averaged over the last second, for Jade and the overclocker panel. */
    @Override
    public long getDisplayedEnergyPerTick() { return meter.power(); }

    /** 0.1.11.252: blocks in a tick; the overclocker panel showed the 0.7^n of the other machines. */
    private int blocksPerTick() { return (int) Math.min(MAX_BLOCKS_PER_TICK, 1L + getActiveOverclockers()); }

    @Override
    protected int getProgressPerTick() { return blocksPerTick(); }

    @Override
    protected double exactProgressPerTick() { return blocksPerTick(); }

    @Override
    public int fullSpeedPower() { return blocksPerTick() * BASE_ENERGY_COST; }

    @Override
    public int statePercent() {
        return switch (minerState()) {
            case SLOWED -> meter.percent();
            case SCANNING -> layerLeft == null || layerLeft.length == 0 ? 0 : Math.clamp(100L * (passTop - scanY) / layerLeft.length, 0, 99);
            default -> 100;
        };
    }

    @Override
    public double perSecond() { return level == null || !isWorking || reason == MinerState.SCANNING ? 0 : meter.perSecond(level.getGameTime()); }

    @Override
    public int secondsLeft() {
        double speed = perSecond();
        int left = remainingBlocks();
        return speed < 0.05 || left < 0 ? -1 : (int) Math.min(Integer.MAX_VALUE, Math.ceil(left / speed));
    }

    @Override
    public int topLayer() { return worldPosition.getY() - 1; }

    @Override
    public int layers() { return level == null ? 0 : Math.max(0, worldPosition.getY() - level.getMinY()); }

    @Override
    public int remainingBlocks() {
        if (layerLeft == null || tipPos == null) return -1;
        long sum = layerListed ? targets.size() - nextTarget : 0;
        for (int i = Math.max(0, passTop - tipPos.getY() + (layerListed ? 1 : 0)); i < layerLeft.length; i++) sum += layerLeft[i];
        return (int) Math.min(Integer.MAX_VALUE, sum);
    }

    @Override
    protected void onTick() {
        if (level != null) meter.tick(level.getGameTime());
        if (!actionOwner.canAct()) return;
        if (level instanceof ServerLevel && (scexScanConfigurationDirty || level.getGameTime() % 100 == 0)) {
            scanUpgrades(); scexScanConfigurationDirty = false;
            wantedStates.clear();   // tags may have been reloaded
            oreKeys.clear();
        }
        flushPendingLoot();
        syncRangeRadiusToClient();
        syncDepth();
    }

    /**
     * 扫描器决定的工作半径发生变化时，向客户端同步一次方块实体数据，
     * 以便客户端工作范围渲染能即时更新。
     */
    private void syncRangeRadiusToClient() {
        int radius = getMiningRangeRadius();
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
    public net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void doWork() {
        if (!(level instanceof ServerLevel server) || !server.getServer().isSameThread()) return;
        if (scexMiningPayment.isBusy() || scexPendingDrops.isBusy() || !scexPendingDrops.isEmpty()) { stopWork(); return; }
        long now = server.getGameTime();
        if (now < retryAt) return;
        int radius = getMiningRangeRadius();
        if (passRadius != radius) {
            if (passRadius >= 0) restart();   // another scanner
            passRadius = radius;
        }
        if (tipPos == null || tipPos.getY() >= worldPosition.getY() || tipPos.getX() != worldPosition.getX()
                || tipPos.getZ() != worldPosition.getZ()) {
            scanUpgrades();
            startPass(worldPosition.getY() - 1);
        }
        if (tipPos.getY() >= server.getMaxY() + 1) { stall(MinerState.FAULT, now); return; }
        int bottom = server.getMinY();
        if (tipPos.getY() < bottom) { afterLastLayer(server, now); return; }
        if (layerLeft == null || layerLeft.length != passTop - bottom + 1) startPass(tipPos.getY());   // saved before 0.1.11.252
        isWorking = true;
        if (scanY >= bottom) scan(server, now); else mine(server, now, bottom);
    }

    /** 0.1.11.252: one layer of the scan, when enough ticks have passed for its size. */
    private void scan(ServerLevel server, long now) {
        reason = MinerState.SCANNING;
        int size = (2 * passRadius + 1) * (2 * passRadius + 1);
        scanCredit += SCANNED_PER_TICK;
        if (scanCredit < size) return;
        if (!payScan()) { scanCredit = size; stall(MinerState.TOOL_EMPTY, now); return; }
        scanCredit = Math.min(scanCredit - size, size);
        layerLeft[passTop - scanY] = listLayer(server, scanY, null);
        effects.scanned(worldPosition.getY() - scanY, scanY == passTop && passChunks.isEmpty());
        scanY--;
        if (scanY < server.getMinY()) trimOres();
        ContainerToTank.markUnsaved(this);
    }

    private boolean payScan() {
        ItemStack before = itemHandler.getStackInSlot(SLOT_SCANNER).copy(), after = before.copy();
        return getItemAPI().getElectricToolStored(after) >= SCAN_LAYER_COST
            && getItemAPI().dischargeElectricTool(after, SCAN_LAYER_COST, false) == SCAN_LAYER_COST
            && itemHandler.scexCommitSlots(new int[]{SLOT_SCANNER}, new ItemStack[]{before}, new ItemStack[]{after});
    }

    /** 0.1.11.252: the blocks of this tick (they came in bursts, once a second). */
    private void mine(ServerLevel server, long now, int bottom) {
        reason = MinerState.WORKING;
        int blocks = blocksPerTick(), looks = LOOKS_PER_TICK, layers = LAYERS_PER_TICK;
        meter.want(blocks);
        while (blocks > 0 && scexPendingDrops.isEmpty()) {
            if (nextTarget >= targets.size()) {
                int y = tipPos.getY();
                if (layerListed) { layerLeft[passTop - y] = 0; y--; }
                while (y >= bottom && layerLeft[passTop - y] == 0) y--;
                moveTo(y);
                if (y < bottom || layers-- == 0) return;
                layerLeft[passTop - y] = listLayer(server, y, targets);
                layerListed = true;
                continue;
            }
            if (looks-- == 0) return;
            BlockPos target = targets.get(nextTarget);
            if (!server.getChunkSource().hasChunk(target.getX() >> 4, target.getZ() >> 4)) {
                noteUnloaded(net.minecraft.world.level.ChunkPos.pack(target));
                nextTarget++;
                continue;
            }
            if (!canMineBlock(server.getBlockState(target), target)) { nextTarget++; continue; }
            if (MiningLayer.touchesFluid(server, target)) { skip(target.asLong()); nextTarget++; continue; }
            if (lacksPower()) { stall(outOfPower(now), now); return; }   // before the break event
            blocks--;
            MiningLoot.Outcome outcome = mineBlock(server, target);
            if (outcome == MiningLoot.Outcome.UNPAID) { stall(outOfPower(now), now); return; }
            if (outcome == MiningLoot.Outcome.RETRY) return;
            if (outcome == MiningLoot.Outcome.REFUSED) skip(target.asLong());
            nextTarget++;
        }
    }

    /** 0.1.11.253: the kind of ore, or null for a block that is none. */
    private @Nullable String oreKey(BlockState state) {
        var block = state.getBlock();
        String key = oreKeys.get(block);
        if (key == null) {
            key = !isOre(state) ? "" : state.getBlock().builtInRegistryHolder().tags().map(net.minecraft.tags.TagKey::location)
                .filter(tag -> tag.getNamespace().equals("c") && tag.getPath().startsWith("ores/")).map(net.minecraft.resources.Identifier::toString)
                .min(java.util.Comparator.naturalOrder()).orElseGet(() -> net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).toString());
            oreKeys.put(block, key);
        }
        return key.isEmpty() ? null : key;
    }

    private int oreIndex(String key) {
        for (int i = 0; i < ores.size(); i++) if (ores.get(i).key.equals(key)) return i;
        return -1;
    }

    private void foundOre(String key, BlockState state, int x, int y, int z) {
        int index = oreIndex(key);
        if (index < 0) {
            if (ores.size() >= MAX_ORES) return;
            index = ores.size();
            ores.add(new Ore(key, state.getBlock()));
        }
        ores.get(index).count++;
        if (Math.abs(z - worldPosition.getZ()) > 1) return;
        int column = (x - worldPosition.getX() + passRadius) * MAP_W / (2 * passRadius + 1);
        int row = (topLayer() - y) * MAP_H / Math.max(1, layers());
        if (column < 0 || column >= MAP_W || row < 0 || row >= MAP_H) return;
        // the kind most blocks of the cell are of
        int cell = row * MAP_W + column;
        if (map[cell] == index + 1) mapVotes[cell] = (byte) Math.min(100, mapVotes[cell] + 1);
        else if (mapVotes[cell] <= 0) { map[cell] = (byte) (index + 1); mapVotes[cell] = 1; }
        else mapVotes[cell]--;
    }

    /** After a scan: the kinds that are no longer there leave the list. */
    private void trimOres() {
        byte[] places = new byte[ores.size() + 1];
        List<Ore> found = new ArrayList<>();
        for (int i = 0; i < ores.size(); i++) if (ores.get(i).count > 0) { found.add(ores.get(i)); places[i + 1] = (byte) found.size(); }
        ores.clear();
        ores.addAll(found);
        for (int i = 0; i < map.length; i++) map[i] = places[map[i]];
    }

    /** Mines or leaves a kind of ore of the list; the ground is scanned again. */
    private void toggleOre(int index) {
        if (index < 0 || index >= ores.size() || whitelistMode && hasFilters()) return;
        String key = ores.get(index).key;
        if (!oresOff.remove(key)) oresOff.add(key);
        restart();
    }

    /** For the menu, two for each kind: the block's number + 1 (its top bit set when the kind is left), and how many there are. */
    public int[] oreData() {
        int[] data = new int[2 * MAX_ORES];
        for (int i = 0; i < ores.size(); i++) {
            Ore ore = ores.get(i);
            data[2 * i] = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getId(ore.icon) + 1 | (oresOff.contains(ore.key) ? 1 << 30 : 0);
            data[2 * i + 1] = ore.count;
        }
        return data;
    }

    /** For the menu: the picture, four cells in each number. */
    public int[] mapData() {
        int[] data = new int[(map.length + 3) / 4];
        for (int i = 0; i < map.length; i++) data[i / 4] |= (map[i] & 0xFF) << 8 * (i % 4);
        return data;
    }

    /** The layer to mine next; below the world after the last one. */
    private void moveTo(int y) {
        tipPos = new BlockPos(worldPosition.getX(), y, worldPosition.getZ());
        currentDepth = Math.max(0, worldPosition.getY() - 1 - Math.max(y, level == null ? y : level.getMinY()));
        targets.clear();
        nextTarget = 0;
        layerListed = false;
        ContainerToTank.markUnsaved(this);
    }

    private void noteUnloaded(long chunk) {
        if (unloadedChunks.size() < MAX_CHUNKS) unloadedChunks.add(chunk);
    }

    /**
     * 0.1.11.252: how many blocks of a layer are to be mined, and which ones, from the middle out, when there is a list for
     * them. Chunk sections without any such block are passed over as a whole.
     */
    private int listLayer(ServerLevel server, int y, @Nullable List<BlockPos> out) {
        int r = Math.clamp(passRadius, 0, MiningLayer.MAX_RADIUS), cx = worldPosition.getX(), cz = worldPosition.getZ(), count = 0;
        for (int chunkX = (cx - r) >> 4; chunkX <= (cx + r) >> 4; chunkX++) for (int chunkZ = (cz - r) >> 4; chunkZ <= (cz + r) >> 4; chunkZ++) {
            long key = net.minecraft.world.level.ChunkPos.pack(chunkX, chunkZ);
            if (!passChunks.isEmpty() && !passChunks.contains(key)) continue;
            var chunk = server.getChunkSource().getChunkNow(chunkX, chunkZ);
            if (chunk == null) { noteUnloaded(key); continue; }
            var section = chunk.getSection(chunk.getSectionIndex(y));
            if (section.hasOnlyAir() || !section.maybeHas(out == null ? state -> wanted(state) || oreKey(state) != null : this::wanted)) continue;
            int x1 = Math.min(cx + r, (chunkX << 4) + 15), z1 = Math.min(cz + r, (chunkZ << 4) + 15);
            for (int x = Math.max(cx - r, chunkX << 4); x <= x1; x++) for (int z = Math.max(cz - r, chunkZ << 4); z <= z1; z++) {
                BlockState state = section.getBlockState(x & 15, y & 15, z & 15);
                String ore = out == null ? oreKey(state) : null;
                if (ore == null && !wanted(state)) continue;
                BlockPos pos = new BlockPos(x, y, z);
                if (!server.getWorldBorder().isWithinBounds(pos) || skipped.contains(pos.asLong())) continue;
                if (ore != null) {
                    foundOre(ore, state, x, y, z);
                    boolean wanted = wanted(state);
                    effects.found(x, y, z, state, wanted ? 0 : com.miophas.singularity_iteration.common.machine.MinerFxPacket.LEFT);
                    if (!wanted) continue;
                }
                count++;
                if (out != null) {
                    out.add(pos);
                    // for players who came after the scan
                    if (effects.watched() && oreKey(state) != null) effects.found(x, y, z, state, 0);
                }
            }
        }
        if (out != null) out.sort(java.util.Comparator.<BlockPos>comparingInt(p -> Math.max(Math.abs(p.getX() - cx), Math.abs(p.getZ() - cz)))
            .thenComparingInt(BlockPos::getX).thenComparingInt(BlockPos::getZ));
        return count;
    }

    private void stall(MinerState why, long now) {
        reason = why;
        retryAt = now + why.retryTicks();
        if (why.lamp != com.miophas.singularity_iteration.core.api.machine.MachineStatus.RUNNING) stopWork();
        ContainerToTank.markUnsaved(this);
    }

    /** Scans from this layer down, then mines what it found. */
    private void startPass(int top) {
        int bottom = level == null ? top : level.getMinY();
        passTop = scanY = top;
        layerLeft = new int[Math.max(0, top - bottom + 1)];
        scanCredit = 0;
        wantedStates.clear();
        oreKeys.clear();
        if (passChunks.isEmpty()) {   // else the new chunks add to what was found before
            for (Ore ore : ores) ore.count = 0;
            java.util.Arrays.fill(map, (byte) 0);
            java.util.Arrays.fill(mapVotes, (byte) 0);
        }
        moveTo(top);
    }

    /** Forgets this pass: everything is scanned again. After other settings, another scanner, or by the button. */
    private void restart() {
        tipPos = null;
        layerLeft = null;
        currentDepth = 0;
        targets.clear();
        nextTarget = 0;
        layerListed = false;
        wantedStates.clear();
        forgetSkipped();
        retryAt = 0;
        setChanged();
    }

    private void skip(long pos) {
        if (effects.watched() && level != null) {
            BlockPos at = BlockPos.of(pos);
            BlockState state = level.getBlockState(at);
            if (oreKey(state) != null) effects.found(at.getX(), at.getY(), at.getZ(), state, com.miophas.singularity_iteration.common.machine.MinerFxPacket.BLOCKED);
        }
        if (skipped.size() < MAX_SKIPPED) skipped.addAndMoveToLast(pos); else if (!skipped.contains(pos)) skippedMore++;
    }

    private void forgetSkipped() { skipped.clear(); skippedMore = 0; unloadedChunks.clear(); passChunks.clear(); }

    /**
     * 0.1.11.251: after the last layer: a pass through the chunks that were not loaded before and are now, then some of the
     * blocks left out. What still cannot be mined goes to the end of the line.
     */
    private void afterLastLayer(ServerLevel server, long now) {
        passChunks.clear();
        for (var it = unloadedChunks.iterator(); it.hasNext(); ) {
            long chunk = it.nextLong();
            if (!server.getChunkSource().hasChunk(net.minecraft.world.level.ChunkPos.getX(chunk), net.minecraft.world.level.ChunkPos.getZ(chunk))) continue;
            passChunks.add(chunk);
            it.remove();
        }
        if (!passChunks.isEmpty()) {
            startPass(worldPosition.getY() - 1);
            ContainerToTank.markUnsaved(this);
            return;
        }
        for (int i = Math.min(RETRIED_AT_ONCE, skipped.size()); i > 0 && scexPendingDrops.isEmpty(); i--) {
            long packed = skipped.removeFirstLong();
            BlockPos pos = BlockPos.of(packed);
            if (!server.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) { skipped.add(packed); continue; }
            if (!inRange(pos) || !canMineBlock(server.getBlockState(pos), pos)) continue;
            if (lacksPower()) { skipped.addAndMoveToFirst(packed); stall(outOfPower(now), now); return; }
            MiningLoot.Outcome outcome = mineBlock(server, pos);
            if (outcome != MiningLoot.Outcome.REMOVED) skipped.add(packed);
            if (outcome == MiningLoot.Outcome.UNPAID) { stall(outOfPower(now), now); return; }
        }
        stall(unloadedChunks.isEmpty() ? MinerState.DONE : MinerState.DONE_UNLOADED, now);
    }

    /** Still below the machine and within the range of its scanner. */
    private boolean inRange(BlockPos pos) {
        int r = Math.clamp(getScanRadiusByScanner(), 0, MiningLayer.MAX_RADIUS);
        return pos.getY() < worldPosition.getY() && Math.abs(pos.getX() - worldPosition.getX()) <= r && Math.abs(pos.getZ() - worldPosition.getZ()) <= r;
    }

    private boolean lacksPower() {
        long need = Math.max(0, BASE_ENERGY_COST - scexMiningPayment.machineCredit());
        return energyStorage.consumeEnergyInternal(need, true) < need;
    }

    /** Slower while some power still comes in. */
    private MinerState outOfPower(long now) {
        return meter.shortOfPower(now, energyStorage.getAmount()) ? MinerState.SLOWED : MinerState.NO_POWER;
    }

    /** 0.1.11.251: what the miner does, or the first thing that keeps it from working. */
    @Override
    public MinerState minerState() {
        if (!actionOwner.canAct()) return MinerState.FAULT;
        if (!canWorkRedstone()) return MinerState.REDSTONE;
        if (getScannerType() == ScannerType.NONE) return MinerState.NO_SCANNER;
        if (!scexPendingDrops.isEmpty()) return MinerState.OUTPUT_FULL;
        return reason == MinerState.WORKING && level != null && meter.slowed(level.getGameTime()) ? MinerState.SLOWED : reason;
    }

    @Override
    public com.miophas.singularity_iteration.core.api.machine.MachineStatus machineStatus() { return minerState().lamp; }

    @Override
    public int skippedBlocks() { return skipped.size() + skippedMore; }

    @Override
    public boolean missedUnloaded() { return !unloadedChunks.isEmpty(); }

    @Override
    protected void updateProgress() {
        // Works a number of blocks a tick, not with the generic recipe counter.
    }
    /**
     * 检查方块是否是矿物
     */
    private boolean isOre(BlockState state) {
        // 原版矿石标签
        if (state.is(BlockTags.COAL_ORES) ||
            state.is(BlockTags.IRON_ORES) ||
            state.is(BlockTags.COPPER_ORES) ||
            state.is(BlockTags.GOLD_ORES) ||
            state.is(BlockTags.REDSTONE_ORES) ||
            state.is(BlockTags.LAPIS_ORES) ||
            state.is(BlockTags.DIAMOND_ORES) ||
            state.is(BlockTags.EMERALD_ORES)) {
            return true;
        }

        // NeoForge 通用矿石标签
        if (state.is(Tags.Blocks.ORES)) {
            return true;
        }

        // 本模组矿
   if (state.is(mio_icif_blocks.BLOCK_ORE_TIN.get()) ||
            state.is(mio_icif_blocks.BLOCK_ORE_URAN.get()) ||
            state.is(mio_icif_blocks.BLOCK_ORE_LEAD.get())) {
            return true;
        }

        return false;
    }

    /**
     * 检查是否可以挖掘方
* 高级采矿机可以挖掘几乎所有方块（除了基岩和液体）
     * 同时考虑黑白名单过滤
     */
    private boolean canMineBlock(BlockState state, BlockPos pos) {
        // 不能挖掘空气、基
   if (state.isAir() || state.is(Blocks.BEDROCK) || state.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock) {
            return false;
        }

        // 检查方块硬度，-1.0F 表示不可破坏（如基岩
   if (state.getDestroySpeed(level, pos) < 0) {
            return false;
        }

        return wanted(state);
    }

    /** 0.1.11.252: the settings ask for such a block: an ore, or anything, or what the whitelist names. */
    private boolean wanted(BlockState state) {
        if (wantedStates.containsKey(state)) return wantedStates.getBoolean(state);
        boolean wanted = !state.isAir() && !state.is(Blocks.BEDROCK) && !(state.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock)
            && state.getBlock().defaultDestroyTime() >= 0
            && (whitelistMode && hasFilters() || (oreKey(state) == null ? !oresOnly : !oresOff.contains(oreKey(state)))) && checkFilter(state);
        wantedStates.put(state, wanted);
        return wanted;
    }

    private boolean hasFilters() {
        for (ItemStack filter : filterStacks) if (!filter.isEmpty()) return true;
        return false;
    }

    /**
     * 检查方块是否通过黑白名单过滤
     * @return true 表示可以挖掘
     */
    private boolean checkFilter(BlockState state) {
        // 获取方块的掉落物（用于匹配过滤器
   ItemStack blockItem = new ItemStack(state.getBlock().asItem());
        if (blockItem.isEmpty()) {
            // 如果没有对应的物品形式，默认允许挖掘
            return true;
        }

        // 检查过滤槽（使用幽灵槽的filterStacks
   boolean hasFilters = false;
        boolean matchesFilter = false;

        for (int i = 0; i < FILTER_COUNT; i++) {
            ItemStack filterStack = filterStacks[i];
            if (!filterStack.isEmpty()) {
                hasFilters = true;
                // 检查物品是否匹配（包括物品类型和标签）
                if (ItemStack.isSameItem(blockItem, filterStack)) {
                    matchesFilter = true;
                    break;
                }
            }
        }

        // 如果没有设置过滤器，允许挖掘所有方
   if (!hasFilters) {
            return true;
        }

        // 黑名单模式（默认）：匹配的方块不挖掘
        // 白名单模式：只有匹配的方块才挖掘
        return whitelistMode == matchesFilter;
    }

    /**
     * 挖掘方块并收集掉落物
     */
    private MiningLoot.Outcome mineBlock(ServerLevel serverLevel, BlockPos pos) {
        if (!serverLevel.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4)
                || !canMineBlock(serverLevel.getBlockState(pos), pos)) return MiningLoot.Outcome.RETRY;
        // 0.1.11.251: a fluid beside it would run into the hole
        if (MiningLayer.touchesFluid(serverLevel, pos)) return MiningLoot.Outcome.REFUSED;
        BlockState mined = serverLevel.getBlockState(pos);
        String ore = oreKey(mined);
        ItemStack tool = ItemStack.EMPTY;
        if (silkTouchMode) {
            tool = new ItemStack(net.minecraft.world.item.Items.DIAMOND_PICKAXE);
            var silk = serverLevel.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .get(net.minecraft.world.item.enchantment.Enchantments.SILK_TOUCH);
            if (silk.isPresent()) tool.enchant(silk.get(), 1);
        }
        final ItemStack lootTool = tool;
        long before = energyStorage.getAmount();
        var outcome = new MiningLoot.Outcome[]{MiningLoot.Outcome.RETRY};
        boolean removed = scexMiningPayment.attempt(energyStorage, itemHandler, SLOT_SCANNER, getItemAPI(),
            BASE_ENERGY_COST, 0,
            payment -> (outcome[0] = MiningLoot.take(serverLevel, pos, lootTool, actionOwner, scexPendingDrops, drops -> true, payment,
                () -> { }, null, true)) == MiningLoot.Outcome.REMOVED);
        meter.spend(before - energyStorage.getAmount());
        if (removed) {
            meter.done(serverLevel.getGameTime(), energyStorage.getAmount());
            effects.mined(pos, mined, ore != null);
            flushPendingLoot();
            int index = ore == null ? -1 : oreIndex(ore);
            if (index >= 0 && ores.get(index).count > 0) ores.get(index).count--;
            if (fillHoles) fillHole(serverLevel, pos);
        }
        return outcome[0];
    }

    /**
     * 0.1.11.253: puts a cobblestone (any of c:cobblestones) from a container next to the machine into the hole. Without
     * any the hole stays. Nothing the machine would mine again itself is put there, so not when it mines everything.
     */
    private void fillHole(ServerLevel server, BlockPos pos) {
        BlockState hole = server.getBlockState(pos);
        if (!hole.isAir() || server.getGameTime() < fillAt) return;
        int looks = 512;
        for (Direction direction : Direction.values()) {
            BlockPos at = worldPosition.relative(direction);
            var source = getAdjacentItemHandler(at, direction.getOpposite());
            if (source == null) continue;
            for (int slot = 0; slot < source.getSlots() && looks-- > 0; slot++) {
                ItemStack stack = source.getStackInSlot(slot);
                if (!stack.is(Tags.Items.COBBLESTONES) || !(stack.getItem() instanceof net.minecraft.world.item.BlockItem item)) continue;
                BlockState filling = item.getBlock().defaultBlockState();
                if (filling.hasBlockEntity() || wanted(filling)) continue;
                ItemStack taken = source.extractItem(slot, 1, false);
                if (taken.isEmpty()) continue;
                var neighbor = server.getBlockEntity(at);
                if (neighbor != null) ContainerToTank.markUnsaved(neighbor);
                if (taken.getCount() == 1 && taken.is(item) && com.miophas.singularity_iteration.core.runtime.processing.MiningPlacement.replace(
                        server, pos, hole, filling, taken.copy(), actionOwner) != com.miophas.singularity_iteration.core.runtime.processing.PipeAdvance.Outcome.RETRY) return;
                // not placed (a claim, for example): back where it was, else on the ground
                ItemStack rest = net.neoforged.neoforge.items.ItemHandlerHelper.insertItemStacked(source, taken, false);
                if (!rest.isEmpty()) net.minecraft.world.level.block.Block.popResource(server, worldPosition.above(), rest);
                return;
            }
        }
        fillAt = server.getGameTime() + 20;   // none: looks again in a second
    }

    /**
     * 将物品插入相邻容器或掉落在地
* 高级采矿机没有内部存储槽，挖掘的方块需要输出到相邻容器或掉
*/
    private void resetLootOutputScan() {
        java.util.Arrays.fill(scexOutputCursors, 0);
        java.util.Arrays.fill(scexOutputScanned, false);
        scexOutputTakes = false;
        scexOutputHead = scexPendingDrops.first();
    }

    /** 0.1.11.251: as many stacks as go at once; a block with several drops ended the work of its second after the first. */
    private void flushPendingLoot() {
        if (level == null) return;
        if (outputTick != level.getGameTime()) { outputTick = level.getGameTime(); outputBudget = OUTPUT_SLOTS_PER_TICK; }
        for (int i = 0; i < 64 && outputBudget > 0 && deliverOne(); i++) { }
    }

    /**
     * Delivers the first stack, or a part of it; false when there is nothing more to do in this tick. 0.1.11.252: goes on
     * to the next 64 slots at once (a large container took several ticks for each stack, too slow for the new speed).
     */
    private boolean deliverOne() {
        if (!(level instanceof ServerLevel server) || !server.getServer().isSameThread() || scexPendingDrops.isEmpty()
                || server.getGameTime() < deliverAt) return false;
        if (!ItemStack.matches(scexOutputHead, scexPendingDrops.first())) resetLootOutputScan();
        boolean allScanned = true;
        for (Direction direction : Direction.values()) {
            int face = direction.ordinal();
            BlockPos neighborPos = worldPosition.relative(direction);
            var target = getAdjacentItemHandler(neighborPos, direction.getOpposite());
            if (target == null) { scexOutputScanned[face] = true; continue; }
            int size = target.getSlots();
            int start = Math.min(Math.max(0, scexOutputCursors[face]), size);
            int end = (int) Math.min(size, (long) start + 64);
            outputBudget -= end - start;
            int moved = scexPendingDrops.deliverRange(target, start, end - start);
            if (moved > 0) {
                var neighbor = level.getBlockEntity(neighborPos);
                if (neighbor != null) ContainerToTank.markUnsaved(neighbor);
                resetLootOutputScan();
                return true;
            }
            for (int slot = start; slot < end && !scexOutputTakes; slot++) scexOutputTakes = target.isItemValid(slot, scexOutputHead);
            scexOutputCursors[face] = end;
            if (end >= size) scexOutputScanned[face] = true;
            allScanned &= scexOutputScanned[face];
        }
        if (!allScanned) return true;
        // Scan every slot, across ticks for large handlers, before deciding. 0.1.11.251: with a container that takes such
        // items the miner waits for room in it; only without one (a machine that has no slot for them is none) the loot
        // falls on the ground, as before.
        boolean full = scexOutputTakes;
        if (full) deliverAt = server.getGameTime() + MinerState.OUTPUT_FULL.retryTicks();
        boolean dropped = !full && scexPendingDrops.spawn(server, worldPosition.above());
        resetLootOutputScan();
        return dropped;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put(ACTION_OWNER_KEY, actionOwner.save());
        tag.put("scex_pending_mining_drops", scexPendingDrops.save(registries));
        tag.put("scex_mining_payment", scexMiningPayment.save());
        tag.putInt("currentDepth", currentDepth);
        tag.putBoolean("scex_ores_only", oresOnly);
        if (layerLeft != null) {
            tag.putIntArray("scex_layer_left", layerLeft.clone());   // the tag keeps the array, and may be written later
            tag.putInt("scex_pass_top", passTop);
            tag.putInt("scex_scan_y", scanY);
        }
        tag.putInt("scex_pass_radius", passRadius);
        tag.putBoolean("scex_fill_holes", fillHoles);
        tag.putInt("scex_range_choice", rangeChoice);
        if (!oresOff.isEmpty()) {
            var off = new net.minecraft.nbt.ListTag();
            for (String key : oresOff) off.add(net.minecraft.nbt.StringTag.valueOf(key));
            tag.put("scex_ores_off", off);
        }
        if (!ores.isEmpty()) {
            var list = new net.minecraft.nbt.ListTag();
            for (Ore ore : ores) {
                var entry = new CompoundTag();
                entry.putString("key", ore.key);
                entry.putString("block", net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(ore.icon).toString());
                entry.putInt("count", ore.count);
                list.add(entry);
            }
            tag.put("scex_ores_found", list);
            tag.putByteArray("scex_map", map.clone());
        }
        tag.putBoolean("silkTouchMode", silkTouchMode);
        tag.putBoolean("autoEjectMode", autoEjectMode);
        tag.putBoolean("whitelistMode", whitelistMode);
        if (!skipped.isEmpty()) tag.putLongArray("scex_skipped", skipped.toLongArray());
        tag.putInt("scex_skipped_more", skippedMore);
        if (!unloadedChunks.isEmpty()) tag.putLongArray("scex_unloaded_chunks", unloadedChunks.toLongArray());
        if (!passChunks.isEmpty()) tag.putLongArray("scex_pass_chunks", passChunks.toLongArray());
        if (tipPos != null) {
            tag.putLong("tipPos", tipPos.asLong());
        }
        saveFilterStacks(tag, registries);
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        actionOwner = MachineActionOwner.load(tag, ACTION_OWNER_KEY, LEGACY_ACTOR);
        scexPendingDrops.load(registries, tag.getListOrEmpty("scex_pending_mining_drops"));
        scexMiningPayment.load(tag.getCompoundOrEmpty("scex_mining_payment"));
        scexScanConfigurationDirty = true;
        currentDepth = Math.max(0, tag.getIntOr("currentDepth", 0));
        oresOnly = tag.getBooleanOr("scex_ores_only", false);   // not there before 0.1.11.252: everything, as that machine did
        silkTouchMode = tag.getBooleanOr("silkTouchMode", false);
        autoEjectMode = tag.getBooleanOr("autoEjectMode", false);
        whitelistMode = tag.getBooleanOr("whitelistMode", false);
        if (tag.contains("scex_range")) clientRange = Math.clamp(tag.getIntOr("scex_range", 0), 0, MiningLayer.MAX_RADIUS);
        forgetSkipped();
        for (long pos : tag.getLongArray("scex_skipped").orElseGet(() -> new long[0])) if (skipped.size() < MAX_SKIPPED) skipped.add(pos);
        skippedMore = Math.max(0, tag.getIntOr("scex_skipped_more", 0));
        for (long chunk : tag.getLongArray("scex_unloaded_chunks").orElseGet(() -> new long[0])) if (unloadedChunks.size() < MAX_CHUNKS) unloadedChunks.add(chunk);
        for (long chunk : tag.getLongArray("scex_pass_chunks").orElseGet(() -> new long[0])) if (passChunks.size() < MAX_CHUNKS) passChunks.add(chunk);
        fillHoles = tag.getBooleanOr("scex_fill_holes", false);
        rangeChoice = MinerRange.load(tag);
        if (tag.contains("scex_core")) core.mode(tag.getIntOr("scex_core", 0), currentDepth + 1);
        if (tag.contains("scex_range_at")) rangeShownAt = tag.getLongOr("scex_range_at", 0L);
        oresOff.clear();
        for (var key : tag.getListOrEmpty("scex_ores_off")) if (oresOff.size() < 256) key.asString().ifPresent(oresOff::add);
        ores.clear();
        for (var found : tag.getListOrEmpty("scex_ores_found")) {
            CompoundTag entry = (CompoundTag) found;
            var id = net.minecraft.resources.Identifier.tryParse(entry.getStringOr("block", ""));
            if (ores.size() >= MAX_ORES || id == null) break;   // the places below must not move
            Ore ore = new Ore(entry.getStringOr("key", ""), net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(id));
            ore.count = Math.max(0, entry.getIntOr("count", 0));
            ores.add(ore);
        }
        java.util.Arrays.fill(map, (byte) 0);
        java.util.Arrays.fill(mapVotes, (byte) 1);
        byte[] cells = tag.getByteArray("scex_map").orElseGet(() -> new byte[0]);
        if (cells.length == map.length) for (int i = 0; i < map.length; i++) map[i] = cells[i] >= 0 && cells[i] <= ores.size() ? cells[i] : 0;
        oreKeys.clear();
        tipPos = null;
        if (tag.contains("tipPos")) {
            var savedTip = BlockPos.of(tag.getLongOr("tipPos", 0L));
            // 高级采矿机只会向下开采：开采层必须严格位于机器下方。
            // 结构方块 /clone、蓝图搬运模组复制方块实体 NBT，或旧存档可能写入更高的 Y，
            // 若不校验，机器会回头开挖自己上方（含风电等玩家建筑）的整层方块。
            if (savedTip.getY() < worldPosition.getY()) tipPos = savedTip;
        }
        targets.clear();   // the layer of the tip is listed again
        nextTarget = 0;
        layerListed = false;
        wantedStates.clear();
        if (tipPos != null && (tipPos.getX() != worldPosition.getX() || tipPos.getZ() != worldPosition.getZ())) tipPos = null;
        passRadius = tag.contains("scex_pass_radius") ? Math.clamp(tag.getIntOr("scex_pass_radius", 0), -1, MiningLayer.MAX_RADIUS) : -1;
        layerLeft = null;
        scanCredit = 0;
        if (tipPos == null) { forgetSkipped(); passRadius = -1; ores.clear(); java.util.Arrays.fill(map, (byte) 0); }   // moved or new: what was left out belongs to another place
        else if (tag.contains("scex_layer_left")) {
            int[] left = tag.getIntArray("scex_layer_left").orElseGet(() -> new int[0]).clone();
            passTop = tag.getIntOr("scex_pass_top", 0);
            scanY = Math.min(passTop, tag.getIntOr("scex_scan_y", 0));
            boolean valid = left.length > 0 && left.length <= 4096 && passTop < worldPosition.getY() && tipPos.getY() <= passTop
                && tipPos.getY() >= passTop - left.length && scanY >= passTop - left.length;
            for (int n : left) valid &= n >= 0 && n <= MiningLayer.MAX_POSITIONS;
            if (valid && tag.contains("scex_fill_holes")) layerLeft = left;   // 0.1.11.252 did not count the ores: scans again from here
        }
        resetLootOutputScan();
        loadFilterStacks(tag, registries);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putBoolean("silkTouchMode", silkTouchMode);
        tag.putBoolean("whitelistMode", whitelistMode);
        tag.putBoolean("autoEjectMode", autoEjectMode);
        tag.putBoolean("scex_ores_only", oresOnly);
        tag.putInt("currentDepth", currentDepth);
        tag.putLong("scex_range_at", rangeShownAt);
        tag.putInt("scex_range_choice", rangeChoice);
        tag.putInt("scex_core", level == null ? MinerCore.REST : coreMode());
        tag.putInt("scex_range", getMiningRangeRadius());   // 0.1.11.251: the outline of the range was never drawn
        saveFilterStacks(tag, registries);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.handleUpdateTag(tag, registries);
        if (tag.contains("silkTouchMode")) {
            silkTouchMode = tag.getBooleanOr("silkTouchMode", false);
        }
        if (tag.contains("whitelistMode")) {
            whitelistMode = tag.getBooleanOr("whitelistMode", false);
        }
        loadFilterStacks(tag, registries);
    }

    private void saveFilterStacks(CompoundTag tag, HolderLookup.Provider registries) {
        net.minecraft.nbt.ListTag filterList = new net.minecraft.nbt.ListTag();
        for (int i = 0; i < FILTER_COUNT; i++) {
            if (!filterStacks[i].isEmpty()) {
                net.minecraft.nbt.CompoundTag filterTag = new net.minecraft.nbt.CompoundTag();
                filterTag.putInt("Slot", i);
                // ItemStack#save(provider, tag) RETURNS the merged tag - the argument is left untouched.
                // Adding filterTag itself stored bare {Slot:i}: every filter was wiped on reload and on
                // each client update packet (LIT toggle, filter edit, scanner change).
                filterTag.merge((CompoundTag) StackNbt.save(filterStacks[i], registries));
                filterList.add(filterTag);
            }
        }
        tag.put("FilterStacks", filterList);
    }

    private void loadFilterStacks(CompoundTag tag, HolderLookup.Provider registries) {
        for (int i = 0; i < FILTER_COUNT; i++) {
            filterStacks[i] = ItemStack.EMPTY;
        }
        if (com.miophas.singularity_iteration.common.util.SavedTagAccess.contains(tag, "FilterStacks", net.minecraft.nbt.Tag.TAG_LIST)) {
            net.minecraft.nbt.ListTag filterList = tag.getListOrEmpty("FilterStacks");
            for (int i = 0; i < filterList.size(); i++) {
                net.minecraft.nbt.CompoundTag filterTag = filterList.getCompoundOrEmpty(i);
                int slot = filterTag.getIntOr("Slot", 0);
                if (slot >= 0 && slot < FILTER_COUNT) {
                    filterStacks[slot] = StackNbt.parse(registries, filterTag).orElse(ItemStack.EMPTY);
                }
            }
        }
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.siteration.advanced_miner_elc");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new com.miophas.singularity_iteration.common.menu.producer.AdvancedMinerElcMenu(containerId, playerInventory, this);
    }

    /**
     * 每tick更新逻辑
     */
        public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_advanced_miner_elc blockEntity) {
        if (!blockEntity.actionOwner.canAct()) { blockEntity.stopWork(); return; }
        if (level instanceof ServerLevel server) blockEntity.effects.begin(server);
        AbstractProcessingMachineBlockEntity.tick(level, pos, state, blockEntity);

        if (!level.isClientSide()) {
            blockEntity.chargeTool();
            blockEntity.syncMode();
            if (level instanceof ServerLevel server) blockEntity.effects.send(server, blockEntity.currentDepth + 1, at -> MiningLayer.touchesFluid(server, at));

            // 0.1.11.299: off after LIT_OFF_DELAY ticks without work, as the processing machines (each switch is a block update)
            blockEntity.syncLit(level, pos, state, com.miophas.singularity_iteration.common.block.producer.mio_icif_block_advanced_miner_elc.LIT);
        }
    }

    private void chargeTool() {
        if (scexMiningPayment.isBusy() || scexPendingDrops.isBusy()) return;
        // 0.1.11.252: the scanner needs charge for the scan only; while there is work to do, the blocks come first
        long reserve = minerState().mining() ? Math.min(energyStorage.getCapacity() / 2, 20L * fullSpeedPower()) : 0;
        ToolEnergy.chargeAfterWork(itemHandler, SLOT_SCANNER, energyStorage, getItemAPI(), 20L * SCAN_LAYER_COST, reserve);
    }

    /**
     * 处理GUI按钮点击事件（对齐原版IC2
* id=0: 重置采矿位置
     * id=1: 切换只挖矿石、全部挖、白名单（0.1.11.252）
* id=2: 切换精准采集模式
     */
    public void handleButtonClick(int id) {
        if (level == null || level.isClientSide()) return;

        switch (id) {
            case 0 -> restart();
            case 1 -> {   // 0.1.11.252: ores, everything, whitelist
                if (whitelistMode) { whitelistMode = false; oresOnly = true; }
                else if (oresOnly) oresOnly = false;
                else whitelistMode = true;
                restart();
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            }
            case 2 -> {
                silkTouchMode = !silkTouchMode;
                setChanged();
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            }
            case 3 -> setFillHoles(!fillHoles);
            default -> {
                if (id > RANGE_BUTTON) chooseRadius(id - RANGE_BUTTON);
                else if (id >= ORE_BUTTON) toggleOre(id - ORE_BUTTON);
            }
        }
    }

    /** Buttons from this one on mine or leave the kinds of ore. */
    public static final int ORE_BUTTON = 10;

    // Getters
    /** 0.1.11.253: fills the holes with cobblestone from the containers next to it. */
    public boolean isFillHoles() { return fillHoles; }
    public void setFillHoles(boolean fill) { fillHoles = fill; fillAt = 0; setChanged(); }
    public boolean isSilkTouchMode() { return silkTouchMode; }
    public void setSilkTouchMode(boolean mode) { this.silkTouchMode = mode; setChanged(); }
    public boolean isAutoEjectMode() { return autoEjectMode; }
    public void setAutoEjectMode(boolean mode) { this.autoEjectMode = mode; setChanged(); }
    public boolean isWhitelistMode() { return whitelistMode; }
    public void setWhitelistMode(boolean mode) { if (whitelistMode != mode) { whitelistMode = mode; restart(); } }
    /** 0.1.11.252: ores only (outside the whitelist mode), or everything. */
    public boolean isOresOnly() { return oresOnly; }
    public void setOresOnly(boolean only) { if (oresOnly != only) { oresOnly = only; restart(); } }
    public int getOverclockerCount() { return overclockerCount; }
    public int getEnergyStorageCount() { return energyStorageCount; }
    public int getTractorBeamCount() { return tractorBeamCount; }
    public int getEffectiveScanRadius() { return effectiveScanRadius; }
    public int getCurrentDepth() { return currentDepth; }
    public MachineActionOwner getActionOwner() { return actionOwner; }
    public void setActionOwnerFromPlacer(@Nullable LivingEntity placer) {
        actionOwner = MachineActionOwner.fromPlacer(placer);
        ContainerToTank.markUnsaved(this);
    }

    @Override
    public java.util.List<com.miophas.singularity_iteration.common.area.WorkArea> workAreas() {
        int r = getMiningRangeRadius();
        int bottom = level != null ? level.getMinY() : worldPosition.getY() - 64;
        java.util.List<com.miophas.singularity_iteration.common.area.WorkArea> out = new java.util.ArrayList<>();
        out.add(new com.miophas.singularity_iteration.common.area.WorkArea(new net.minecraft.world.phys.AABB(worldPosition.getX() - r, bottom, worldPosition.getZ() - r,
            worldPosition.getX() + r + 1, worldPosition.getY(), worldPosition.getZ() + r + 1), com.miophas.singularity_iteration.common.area.WorkArea.MINING, com.miophas.singularity_iteration.common.area.WorkArea.PRIMARY));
        if (tipPos != null && tipPos.getY() >= bottom) out.add(com.miophas.singularity_iteration.common.area.WorkArea.box(new BlockPos(worldPosition.getX(), tipPos.getY(), worldPosition.getZ()), r, 0, 0, r, com.miophas.singularity_iteration.common.area.WorkArea.MINING).asEnvelope());
        return out;
    }

    /** Mined loot still waiting for an output is dropped with the machine instead of vanishing. */
    @Override
    protected void dropMachineSpecificPending(java.util.function.Consumer<ItemStack> drop) {
        if (scexPendingDrops.isBusy()) return;
        scexPendingDrops.items().forEach(drop);
        scexPendingDrops.cancel();
    }
}
