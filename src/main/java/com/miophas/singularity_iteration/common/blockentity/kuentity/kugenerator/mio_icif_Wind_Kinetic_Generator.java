package com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator;

import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractKineticGeneratorBlockEntity;
import com.miophas.singularity_iteration.core.runtime.world.WindSim;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.core.api.capability.IMioIcifCapabilities;
import com.miophas.singularity_iteration.core.api.item.IKineticRotor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import com.miophas.singularity_iteration.common.energy.TickPhase;
import com.miophas.singularity_iteration.common.machine.ClientRunState;
import com.miophas.singularity_iteration.common.registry.BlockEntityCapabilities;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import java.util.List;
import com.miophas.singularity_iteration.common.machine.Explain;
import net.minecraft.network.chat.Component;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Unit;

/**
 * 风力动能发生机方块实体
 * 通过风力产生动能（KU），需要放置转子才能工作
 *
 * 转子属性（IC2兼容）：
 * | 转子材质        | 直径 | 最小风力MCU | 最大风力MCU | 效率  | 耐久    |
 * |----------------|------|------------|------------|-------|---------|
 * | 木             | 5    | 10         | 60         | 0.25  | 10,800  |
 * | 铁/青铜        | 7    | 14         | 75         | 0.50  | 86,400  |
 * | 钢(精炼铁)     | 9    | 17         | 90         | 0.75  | 172,800 |
 * | 碳             | 11   | 20         | 110        | 1.00  | 604,800 |
 * | 钛铁合金       | 9    | 12         | 100        | 0.91  | 192,800 |
 * | 超级铱合金     | 11   | 18         | 155        | 1.00  | MAX_INT |
 *
 * 空间需求：直径×直径×1（前方），深度=直径×3
 * 过载损伤：风力>最大风力时，耐久损伤×4
 */
@SuppressWarnings("null")
public class mio_icif_Wind_Kinetic_Generator extends AbstractKineticGeneratorBlockEntity
        implements ClientRunState, BlockEntityCapabilities.ItemOwner, BlockEntityCapabilities.KineticOwner {
    /** EN: 0.1.8.1: rotor loop sound; "IsGenerating" is already in the update tag. ZH: 0.1.8.1：转子循环音效，“IsGenerating”已在更新标签中。JA: 0.1.8.1：ローター音。「IsGenerating」は更新タグに含まれる。 */
    @Override public boolean clientRunning() { return isGenerating; }

    // 槽位数量：1个转子槽
    public static final int SLOT_COUNT = 1;
    // 转子槽索引
    public static final int ROTOR_SLOT = 0;

    // 最大转速
    public static final int MAX_RPM = 10000;

    // 刷新间隔（IC2 的 getTickRate = 32 刻）
    public static final int UPDATE_INTERVAL = 32;
    // 转子损伤间隔（与刷新同步，IC2 为每 32 刻损伤 1 点）
    public static final int ROTOR_DAMAGE_INTERVAL = IKineticRotor.WIND_WEAR_TICKS;

    // 风力强度范围：由全局风场 WindSim 决定（保留常量以兼容旧引用，不再用作硬上限）
    @SuppressWarnings("unused")
    public static final int MAX_WIND_STRENGTH = 130;

    // IC2动能输出修正系数
    public static final float OUTPUT_MODIFIER = 10.0f;

    public static final int STATUS_MISSING_ROTOR = 0;
    public static final int STATUS_BLOCKED_ROTOR = 1;
    public static final int STATUS_WEAK_WIND = 2;
    public static final int STATUS_GENERATING = 3;
    public static final int STATUS_OVERLOAD = 4;
    /** 0.1.11.9: storm protection has feathered the rotor (wind above its maximum; no output, no wear). */
    public static final int STATUS_FEATHERED = 5;

    // ---- 0.1.11.9: wind direction, wake, storm protection, the wind rose
    private int windBearing, rawWind;
    private double facingFactor = 1, wakeFactor = 1, obstructionFactor = 1;
    /** Distance in blocks to the nearest turbine in front of this rotor (-1 none). */
    private int nearestTurbine = -1;
    /** 0.1.11.22: updates between full space scans (4 × 32 ticks), and the cached result of the last scan. */
    static final int RESCAN_UPDATES = 3;
    private int scanUpdatesLeft = 0;
    private int scanDiameter = -1;
    private int scannedObstruction = 0;
    @Nullable private Direction scanFacing;
    private boolean phased;
    /** New machines start protected; machines saved before 0.1.11.9 keep running in storms as they did. */
    private boolean stormProtection = true;
    private final WindRoseBuffer rose = new WindRoseBuffer();

    // 当前有效风力强度（经全局风场、高度系数与遮挡比例修正后的 MCU 值）
    private int windStrength = 0;
    // 上一次空间扫描的遮挡截面数（-1 表示被其它风力动能发生机完全阻塞）
    private int lastObstruction = 0;
    // 距离下次刷新的刻数
    private int ticksUntilUpdate = UPDATE_INTERVAL;
    /** 0.1.11.22: client only, the rotor's drawn angle and the time it was last drawn (kept per machine). */
    public float rotorAngle;
    public long rotorRenderTime;
    // 距离下次转子损伤的刻数
    private int ticksUntilRotorDamage = ROTOR_DAMAGE_INTERVAL;
    // 当前是否正在产生动能
    private boolean isGenerating = false;
    // 当前计算的动能输出
    private int currentKineticOutput = 0;
    // 当前MCU输出（用于显示）
    private int currentMCU = 0;
    private int generatorStatus = STATUS_MISSING_ROTOR;
    private long lastVisualSyncTick = Long.MIN_VALUE;
    private ItemStack lastVisualRotor = ItemStack.EMPTY;
    private int lastVisualMCU;
    private int lastVisualOutput;
    private boolean lastVisualGenerating;

    /**
     * 构造函数（用于 BlockEntityType.Builder）
     */
    public mio_icif_Wind_Kinetic_Generator(BlockPos pos, BlockState state) {
        super(mio_icif_block_entities.WIND_KINETIC_GENERATOR_ENTITY_TYPE.get(),
              pos, state, SlotLayout.builder().rotor().build(), 0, 0, MAX_RPM);
    }

    /**
     * 获取转子物品
     */
    public ItemStack getRotorStack() {
        return itemHandler.getStackInSlot(ROTOR_SLOT);
    }

    /**
     * 设置转子物品
     */
    public void setRotorStack(ItemStack stack) {
        itemHandler.setStackInSlot(ROTOR_SLOT, stack);
        setChanged();
    }

    /**
     * 获取转子对象（如果槽位中有有效转子）
     */
    @Nullable
    private IKineticRotor getRotor() {
        ItemStack stack = getRotorStack();
        if (stack.isEmpty() || !(stack.getItem() instanceof IKineticRotor rotor)) {
            return null;
        }
        return rotor;
    }

    /**
     * 检查前方空间是否满足转子需求
     * 参考IC2逻辑：
     * - 检查前方一个平面区域（深度1格），看是否有其他方块
     * - 如果前方有其他风能机，返回-1表示完全阻塞
     * @return 如果空间满足需求返回0，发现其他风能机返回-1，有阻塞返回正数
     */
    public int checkSpace(boolean onlyRotor) {
        if (level == null) return -1;

        IKineticRotor rotor = getRotor();
        if (rotor == null) return -1;

        int diameter = rotor.getDiameter(getRotorStack());
        int box = diameter / 2;
        int length = onlyRotor ? 1 : diameter * 3;
        if (!onlyRotor) box *= 2;

        Direction facing = getBlockState().getValue(BlockStateProperties.FACING);
        // 与朝向垂直的两个基准轴：水平朝向以世界向上为“上”，垂直朝向以北方为“上”
        Direction upDir = facing.getAxis().isVertical() ? Direction.NORTH : Direction.UP;
        Direction rightDir = switch (facing) {
            case NORTH -> Direction.EAST;
            case SOUTH -> Direction.WEST;
            case WEST -> Direction.NORTH;
            case EAST -> Direction.SOUTH;
            case UP -> Direction.WEST;
            case DOWN -> Direction.EAST;
        };

        int ret = 0;
        if (!onlyRotor) nearestTurbine = -1;
        // 0.1.11.22: one mutable cursor instead of three BlockPos per cell, and the block entity is only looked up when
        // the block is a wind kinetic generator (0.1.11.9 looked it up on every cell, ~15,000 for a diameter-11 rotor)
        Block turbineBlock = mio_icif_blocks.WIND_KINETIC_GENERATOR.get();
        BlockPos.MutableBlockPos checkPos = new BlockPos.MutableBlockPos();
        int fx = facing.getStepX(), fy = facing.getStepY(), fz = facing.getStepZ();
        int ux = upDir.getStepX(), uy = upDir.getStepY(), uz = upDir.getStepZ();
        int rx = rightDir.getStepX(), ry = rightDir.getStepY(), rz = rightDir.getStepZ();
        int ox = worldPosition.getX(), oy = worldPosition.getY(), oz = worldPosition.getZ();

        for (int up = -box; up <= box; up++) {

            for (int right = -box; right <= box; right++) {
                boolean occupied = false;
                int cx = ox + ux * up + rx * right, cy = oy + uy * up + ry * right, cz = oz + uz * up + rz * right;

                for (int fwd = 0; fwd <= length; fwd++) {
                    if (up == 0 && right == 0 && fwd == 0) continue;

                    checkPos.set(cx + fx * fwd, cy + fy * fwd, cz + fz * fwd);

                    // Do not force-load adjacent chunks during the rotor scan. An unloaded
                    // slice is conservatively treated as blocked until it is loaded.
                    if (!level.isLoaded(checkPos)) {
                        occupied = true;
                        continue;
                    }
                    BlockState checkState = level.getBlockState(checkPos);
                    // 0.1.11.9: another turbine further on puts this rotor in its wake (see updateWindStrength) instead of
                    // blocking it; only one in the rotor's own plane (one block on) still blocks it
                    if (!onlyRotor && checkState.is(turbineBlock)
                            && level.getBlockEntity(checkPos) instanceof mio_icif_Wind_Kinetic_Generator) {
                        if (fwd <= 1) return -1;
                        if (nearestTurbine < 0 || fwd < nearestTurbine) nearestTurbine = fwd;
                        continue;
                    }
                    if (!occupied && !checkState.isAir() && checkState.isSolidRender(level, checkPos)) {
                        occupied = true;
                    }
                }

                if (occupied) ret++;
            }
        }

        return ret;
    }

    /**
     * 更新风力强度（IC2 机制）
     * 每UPDATE_INTERVAL刻刷新一次：
     * 风力取自全局风场 WindSim（含高度三次多项式系数与天气加成），
     * 再按转子遮挡截面比例衰减：wind *= 1 - (遮挡截面/总截面)^2，
     * 少量遮挡（不超过 (直径+1)/2 列）被忽略；
     * 被其它风力动能发生机完全阻塞时风力为 0。
     */
    private void updateWindStrength() {
        if (!(level instanceof ServerLevel server)) {
            windStrength = 0;
            lastObstruction = 0;
            return;
        }
        WindSim sim = WindSim.get(server);
        double simWind = sim.getWindAt(worldPosition.getY() + 0.5);
        windBearing = sim.getWindDirection();
        rawWind = (int) simWind;
        strongWind = simWind * STRONG_FIELD / Math.max(1, sim.getWindStrength());

        IKineticRotor rotor = getRotor();
        if (rotor == null) {
            windStrength = 0;
            lastObstruction = 0;
            facingFactor = wakeFactor = obstructionFactor = 1;
            return;
        }

        int diameter = rotor.getDiameter(getRotorStack());
        // 0.1.11.22: the full space scan (up to ~15,000 cells) runs every RESCAN_UPDATES-th update, or at once when the
        // rotor size or facing changes; in between the obstruction and wake of the last scan are reused
        Direction face = facing();
        if (scanUpdatesLeft <= 0 || scanDiameter != diameter || scanFacing != face) {
            scannedObstruction = checkSpace(false);
            scanUpdatesLeft = RESCAN_UPDATES;
            scanDiameter = diameter;
            scanFacing = face;
        } else {
            scanUpdatesLeft--;
        }
        int obstruction = scannedObstruction;
        lastObstruction = obstruction;

        if (obstruction < 0) {
            windStrength = 0;
            return;
        }

        if (obstruction > 0 && obstruction <= (diameter + 1) / 2) {
            obstruction = 0;
        }

        int crossSection = (diameter * 2 + 1) * (diameter * 2 + 1);
        obstructionFactor = Math.max(0.0, 1.0 - Math.pow((double) obstruction / crossSection, 2.0));
        facingFactor = WindPhysics.facingFactor(windBearing, WindPhysics.bearing(facing()));
        wakeFactor = nearestTurbine > 0 ? 1 - WindPhysics.wakeDeficit(nearestTurbine, diameter) : 1;
        // gusts: a little turbulence on each update (±8 %)
        double gust = 1 + (server.random.nextDouble() - 0.5) * 0.16;
        windStrength = (int) (simWind * obstructionFactor * facingFactor * wakeFactor * gust);
    }

    private Direction facing() {
        return getBlockState().hasProperty(BlockStateProperties.FACING)
            ? getBlockState().getValue(BlockStateProperties.FACING) : Direction.NORTH;
    }

    private void sampleRose() {
        rose.add(windBearing, rawWind);
    }

    /** Menu button 0: storm protection on / off. */
    public void toggleStormProtection() { setStormProtection(!stormProtection); }

    public void setStormProtection(boolean on) {
        if (on == stormProtection) return;
        stormProtection = on;
        currentKineticOutput = calculateKineticOutput();
        setChanged();
    }

    /** The wind and the rotor set the output, thus there is no one figure. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.words("spec.mio_icif.kinetic_out", Component.translatable("spec.mio_icif.kinetic_out.wind", Quantity.exact(OUTPUT_MODIFIER, 1)), true);
    }

    @Override
    protected void settings(SettingSheet out) {
        super.settings(out);
        out.flag("setting.mio_icif.storm_protection", stormProtection, true, this::setStormProtection);
    }

    public boolean hasStormProtection() { return stormProtection; }
    public double getFacingFactor() { return facingFactor; }
    public double getWakeFactor() { return wakeFactor; }
    public int getWindBearing() { return windBearing; }
    /** Where the rotor looks, degrees. */
    public int getFacingBearing() { return WindPhysics.bearing(facing()); }
    /** The wind of the world at its height. */
    public int getRawWind() { return rawWind; }
    public double getObstructionFactor() { return obstructionFactor; }
    /** One of the STATUS_ values. */
    public int getStatus() { return generatorStatus; }
    public WindRoseBuffer getRose() { return rose; }

    /** Comparator: the output as a share of what the rotor gives at its maximum wind. */
    public int comparatorSignal() {
        IKineticRotor rotor = getRotor();
        if (rotor == null || currentKineticOutput <= 0) return 0;
        int max = WindPhysics.output(rotor.getMaxWindStrength(getRotorStack()), 0, Integer.MAX_VALUE, rotor.getEfficiency(getRotorStack()), false);
        return Math.max(1, Math.min(15, (int) Math.ceil(15.0 * currentKineticOutput / Math.max(1, max))));
    }

    /**
     * 计算动能输出（IC2兼容逻辑）
     * 输出 = windStrength * efficiency * OUTPUT_MODIFIER
     * 风力低于最小需求时不发电
     * 风力超过最大承受时仍发电但转子过载损伤
     */
    private int calculateKineticOutput() {
        IKineticRotor rotor = getRotor();
        ItemStack rotorStack = getRotorStack();

        if (rotor == null) {
            currentMCU = 0;
            generatorStatus = STATUS_MISSING_ROTOR;
            return 0;
        }

        // 空间需求已在 updateWindStrength 中扫描（-1 = 被其它风力机完全阻塞）
        if (lastObstruction < 0) {
            currentMCU = 0;
            generatorStatus = STATUS_BLOCKED_ROTOR;
            return 0;
        }

        int minWind = rotor.getMinWindStrength(rotorStack);
        int maxWind = rotor.getMaxWindStrength(rotorStack);
        // 0.1.11.9: the rotor's power curve (WindPhysics): cut-in, linear up to cut-out, then feathered or overloaded
        WindPhysics.State state = WindPhysics.state(windStrength, minWind, maxWind, stormProtection);
        currentMCU = state == WindPhysics.State.WEAK ? 0 : windStrength;
        generatorStatus = switch (state) {
            case WEAK -> STATUS_WEAK_WIND;
            case GENERATING -> STATUS_GENERATING;
            case FEATHERED -> STATUS_FEATHERED;
            case OVERLOAD -> STATUS_OVERLOAD;
        };
        return WindPhysics.output(windStrength, minWind, maxWind, rotor.getEfficiency(rotorStack), stormProtection);
    }

    /**
     * 对转子造成耐久损伤（IC2兼容逻辑）
     * 正常发电：每 32 刻 1 点损伤
     * 过载（风力>最大承受）：4 倍损伤
     */
    private void damageRotor() {
        ItemStack rotorStack = getRotorStack();
        if (rotorStack.isEmpty()) return;

        IKineticRotor rotor = getRotor();
        if (rotor == null) return;

        // IC2过载逻辑：风力超过最大承受时4倍损伤
        int damage = (windStrength > rotor.getMaxWindStrength(rotorStack)) ? 4 : 1;
        ItemStack before = rotorStack.copy();
        rotor.damageRotor(rotorStack, damage);

        if (rotorStack.isEmpty()) {
            itemHandler.setStackInSlot(ROTOR_SLOT, ItemStack.EMPTY);
            rotorBroke(before);
        }

        setChanged();
    }

    /**
     * 每tick更新逻辑
     */
    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_Wind_Kinetic_Generator blockEntity) {
        if (level.isClientSide()) {
            return;
        }

        blockEntity.applyFrictionLoss();

        // 0.1.11.22: spread the turbines' updates over the interval by position, so they do not all scan on one tick
        if (!blockEntity.phased) {
            blockEntity.phased = true;
            blockEntity.ticksUntilUpdate = Math.min(blockEntity.ticksUntilUpdate,
                1 + TickPhase.of(pos, UPDATE_INTERVAL));
        }
        blockEntity.ticksUntilUpdate--;

        // 每UPDATE_INTERVAL刻更新一次风力强度和动能输出
        if (blockEntity.ticksUntilUpdate <= 0) {
            blockEntity.ticksUntilUpdate = UPDATE_INTERVAL;
            blockEntity.updateWindStrength();
            blockEntity.currentKineticOutput = blockEntity.calculateKineticOutput();
            blockEntity.sampleRose();
            level.updateNeighbourForOutputSignal(pos, state.getBlock());
        }

        // 每ROTOR_DAMAGE_INTERVAL刻对转子造成一次损伤
        blockEntity.ticksUntilRotorDamage--;
        if (blockEntity.ticksUntilRotorDamage <= 0) {
            blockEntity.ticksUntilRotorDamage = ROTOR_DAMAGE_INTERVAL;
            if (blockEntity.currentKineticOutput > 0 && blockEntity.untaken <= 1) {   // 0.1.11.455: no wear while nothing takes the KU
                blockEntity.damageRotor();
            }
        }

        boolean wasGenerating = blockEntity.isGenerating;
        // IC2 机制：不主动推送动能。KU 由下游的动能发电机按需从背面拉取
        // （见 extractKinetic），风力条件满足时转子保持运转并损耗耐久。
        blockEntity.isGenerating = blockEntity.currentKineticOutput > 0;
        blockEntity.untaken = blockEntity.isGenerating ? blockEntity.untaken + 1 : 0;

        if (wasGenerating != blockEntity.isGenerating) {
            blockEntity.setChanged();
        }
        blockEntity.syncVisualState();
    }

    // ==================== IC2 式按需动能输出（IKineticSource 语义） ====================
    // 与 IC2 的 drawKineticEnergy 对应：只应答背面（FACING 反方向）的拉取请求，
    // 应答量 = min(请求量, 当前 KU 输出)，不落盘、不缓存，超出当前输出的部分不存在。

    @Override
    public boolean canExtractKinetic() {
        return currentKineticOutput > 0;
    }

    @Override
    public long extractKinetic(long toExtract, boolean simulate) {
        if (toExtract <= 0 || currentKineticOutput <= 0) return 0;
        long served = Math.min(toExtract, currentKineticOutput);
        if (!simulate && served > 0) {
            untaken = 0;
            setChanged();
        }
        return served;
    }

    @Override
    public long getMaxExtract() {
        return Math.max(0, currentKineticOutput);
    }

    /**
     * 只在背面暴露可拉取的动能视图；其余面暴露内部存储（容量 0，不可提取），
     * 与 IC2 中只有背面能输出 KU 的行为一致。
     */
    @Nullable
    @Override
    public IMioIcifCapabilities.IKineticStorage getKineticStorageCapability(@Nullable Direction side) {
        if (side == null) return this;
        Direction facing = getBlockState().getValue(BlockStateProperties.FACING);
        return side == facing.getOpposite() ? this : kineticStorage;
    }

    @Override
    public int getFuelBurnTime(ItemStack fuel) {
        return 0;
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        windStrength = s.io("WindStrength", windStrength, StateIO.READING);
        lastObstruction = s.io("LastObstruction", lastObstruction, StateIO.READING);
        ticksUntilUpdate = s.io("TicksUntilUpdate", ticksUntilUpdate, StateIO.READING);
        ticksUntilRotorDamage = s.io("TicksUntilRotorDamage", ticksUntilRotorDamage);
        currentKineticOutput = s.io("CurrentKineticOutput", currentKineticOutput, StateIO.READING);
        currentMCU = s.io("CurrentMCU", currentMCU, StateIO.READING);
        isGenerating = s.io("IsGenerating", isGenerating, StateIO.READING);
        // machines saved before 0.1.11.9 have no switch and keep their old behaviour (no protection)
        if (s.loading() && !s.receiving() && !s.has("StormProtection")) stormProtection = false;
        stormProtection = s.io("StormProtection", stormProtection);
        if (s.loading() && ticksUntilRotorDamage == 0) ticksUntilRotorDamage = ROTOR_DAMAGE_INTERVAL;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        // Only the single rotor (including appearance components) and public
        // visual state belong on the wire. Persistence keeps its complete NBT.
        CompoundTag tag = new CompoundTag();
        tag.put("Items", itemHandler.serializeNBT(registries));
        tag.putInt("CurrentMCU", currentMCU);
        tag.putInt("CurrentKineticOutput", currentKineticOutput);
        tag.putBoolean("IsGenerating", isGenerating);
        return tag;
    }

    /** Called once after the server tick; setChanged itself only marks saving dirty. */
    private void syncVisualState() {
        if (level == null || level.isClientSide()) return;
        long now = level.getGameTime();
        if (now == lastVisualSyncTick) return;
        ItemStack rotor = getRotorStack();
        boolean discrete = rotor.isEmpty() != lastVisualRotor.isEmpty()
            || rotor.getItem() != lastVisualRotor.getItem() || isGenerating != lastVisualGenerating;
        if (!discrete && lastVisualSyncTick != Long.MIN_VALUE && now - lastVisualSyncTick < UPDATE_INTERVAL) return;
        boolean changed = discrete || currentMCU != lastVisualMCU || currentKineticOutput != lastVisualOutput
            || !ItemStack.matches(rotor, lastVisualRotor);
        if (!changed) return;
        lastVisualSyncTick = now;
        lastVisualRotor = rotor.copy();
        lastVisualMCU = currentMCU;
        lastVisualOutput = currentKineticOutput;
        lastVisualGenerating = isGenerating;
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    // Getter方法供GUI使用
    public int getWindStrength() { return windStrength; }
    public int getCurrentKineticOutput() { return currentKineticOutput; }
    public int getCurrentMCU() { return currentMCU; }
    public boolean isGenerating() { return isGenerating; }

    @Override public int getKineticOutput() { return isGenerating ? currentKineticOutput : 0; }
    @Override public int getBurnTime() { return 0; }
    @Override public int getBurnDuration() { return 0; }
    @Override public int getKineticGenerationRate() { return currentKineticOutput; }
    @Override public int getRotorRPM() { return kineticStorage != null ? kineticStorage.getRPM() : 0; }

    public int getRotorDurability() {
        ItemStack rotorStack = getRotorStack();
        if (rotorStack.isEmpty()) return 0;
        IKineticRotor rotor = getRotor();
        if (rotor == null) return 0;
        return rotor.getDurability(rotorStack);
    }

    public int getRotorMaxDurability() {
        ItemStack rotorStack = getRotorStack();
        if (rotorStack.isEmpty()) return 0;
        IKineticRotor rotor = getRotor();
        if (rotor == null) return 0;
        return rotor.getMaxDurability();
    }

    public int getRotorHealthPercent() {
        int maxDurability = getRotorMaxDurability();
        if (maxDurability <= 0) return 0;
        // 用 long 运算避免超级铱合金转子(INT_MAX 耐久) 的 int 溢出
        int percent = (int) ((long) getRotorDurability() * 100L / maxDurability);
        return Math.max(0, Math.min(100, percent));
    }

    public IItemHandler createItemHandler() {
        return new IItemHandlerModifiable() {
            @Override
            public int getSlots() { return itemHandler.getSlots(); }

            @Override
            public @org.jetbrains.annotations.NotNull ItemStack getStackInSlot(int slot) {
                return itemHandler.getStackInSlot(slot);
            }

            @Override
            public @org.jetbrains.annotations.NotNull ItemStack insertItem(int slot, @org.jetbrains.annotations.NotNull ItemStack stack, boolean simulate) {
                if (slot != ROTOR_SLOT || !(stack.getItem() instanceof IKineticRotor)) return stack;
                ItemStack existing = itemHandler.getStackInSlot(slot);
                if (existing.isEmpty()) {
                    int limit = Math.min(stack.getCount(), getMaxStackSize());
                    if (!simulate) {
                        itemHandler.setStackInSlot(slot, stack.copyWithCount(limit));
                        setChanged();
                    }
                    return stack.getCount() > limit ? stack.copyWithCount(stack.getCount() - limit) : ItemStack.EMPTY;
                }
                return stack;
            }

            @Override
            public @org.jetbrains.annotations.NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
                if (slot != ROTOR_SLOT) return ItemStack.EMPTY;
                ItemStack existing = itemHandler.getStackInSlot(slot);
                if (existing.isEmpty()) return ItemStack.EMPTY;
                int toExtract = Math.min(amount, existing.getCount());
                ItemStack extracted = existing.copyWithCount(toExtract);
                if (!simulate) {
                    existing.shrink(toExtract);
                    if (existing.isEmpty()) itemHandler.setStackInSlot(slot, ItemStack.EMPTY);
                    setChanged();
                }
                return extracted;
            }

            @Override
            public int getSlotLimit(int slot) { return getMaxStackSize(); }

            @Override
            public boolean isItemValid(int slot, @org.jetbrains.annotations.NotNull ItemStack stack) {
                return slot == ROTOR_SLOT && stack.getItem() instanceof IKineticRotor;
            }

            @Override
            public void setStackInSlot(int slot, @org.jetbrains.annotations.NotNull ItemStack stack) {
                itemHandler.setStackInSlot(slot, stack);
            }
        };
    }

    @Nullable
    public IItemHandler getItemHandlerCapability(@Nullable Direction side) {
        return createItemHandler();
    }

    // ---- 0.1.11.446: why it gives nothing, or less than its rotor could -------------------------------------------------

    /** The upper end of the wind field's usual range (WindSim): a height at which this is too weak is a bad place. */
    private static final double STRONG_FIELD = 30;
    /** The wind that {@link #STRONG_FIELD} gives at this height (not saved). */
    private double strongWind;
    /** Ticks in a row in which nothing took the KU (not saved). */
    private int untaken;

    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        IKineticRotor rotor = getRotor();
        if (rotor == null) {
            out.add(MachineProblem.of(Cause.NO_PART).about(Component.translatable("gui.mio_icif.water.rotor")).at(ROTOR_SLOT));
            return;
        }
        int least = rotor.getMinWindStrength(getRotorStack()), most = rotor.getMaxWindStrength(getRotorStack());
        double free = Math.min(obstructionFactor, wakeFactor), worth = mio_icif_Water_Kinetic_Generator.WORTH_SAYING;
        Component inFront = Explain.about(obstructionFactor <= wakeFactor ? "blocks_in_front" : "wake");
        switch (generatorStatus) {
            case STATUS_BLOCKED_ROTOR -> out.add(MachineProblem.of(Cause.PLACE).about(Explain.about("turbine_too_close")));
            case STATUS_WEAK_WIND -> {
                MachineProblem place = MachineProblem.of(Cause.PLACE), wind = MachineProblem.of(Cause.WEATHER), weak;
                if (strongWind < least) weak = place.about(Component.translatable("gui.mio_icif.wind.state.too_low"));
                else if (rawWind >= least && free < worth) weak = place.about(inFront);
                else if (rawWind >= least && facingFactor < worth) weak = wind.about(Explain.about("side_wind"));
                else weak = wind.about(Component.translatable("gui.mio_icif.wind.state.weak"));
                out.add(weak.amount(windStrength, least, Unit.NONE));
            }
            case STATUS_FEATHERED -> out.add(MachineProblem.of(Cause.WEATHER).about(Explain.about("storm_protection")).amount(windStrength, most, Unit.NONE));
            case STATUS_GENERATING, STATUS_OVERLOAD -> {
                mio_icif_Water_Kinetic_Generator.explainBack(out, this, untaken);
                // the wind turns by itself: only blocks and other turbines are for the player to change
                if (free < worth) out.add(MachineProblem.of(Cause.DERATED).about(inFront).amount(free, 1, Unit.PERCENT));
            }
            default -> { }   // the rotor is new: no measurement yet
        }
    }

    /** 0.1.11.448: what the machine does now, for its sound. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        out.running(isGenerating());
    }
}
