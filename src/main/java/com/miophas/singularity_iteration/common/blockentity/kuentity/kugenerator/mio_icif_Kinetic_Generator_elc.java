package com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator;

import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.runtime.energy.KineticOutput;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_resources;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.api.capability.IMioIcifCapabilities;
import com.miophas.singularity_iteration.core.runtime.kinetic.KineticStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.core.api.machine.IKineticGeneratorBlock;
import com.miophas.singularity_iteration.common.energy.ElectricMotorKinetics;
import com.miophas.singularity_iteration.common.registry.BlockEntityCapabilities;
import com.miophas.singularity_iteration.core.prefab.inventory.MachineItemHandler;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.items.IItemHandler;
import java.util.List;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Unit;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * 电力动能机方块实
 * 使用电力产生动能，需要电动马达作为核心部
 * 类似电力加热机的逻辑，但是产生动能而非热能
 * 
 * 特点
 * - 从电网接EU 电力
 * - 消EU 电力产生 KU 动能
 * - 产生的动能可以传导到相邻方块
 * - 11 个槽位：1 个电池槽 + 10 个马达槽
 */
@SuppressWarnings("null")
public class mio_icif_Kinetic_Generator_elc extends AbstractProcessingMachineBlockEntity implements IKineticGeneratorBlock, BlockEntityCapabilities.ItemOwner, BlockEntityCapabilities.KineticOwner {

    private static final SlotLayout LAYOUT = SlotLayout.builder()
        .battery()
        .extra(10)
        .build();

    // 槽位定义
    public static final int BATTERY_SLOT = 0;         // 电池
    public static final int MOTOR_SLOT_START = 1;     // 马达槽起
    public static final int MOTOR_SLOT_COUNT = 10;    // 马达槽数
    public static final int TOTAL_SLOTS = 11;         // 总槽位数

    // 每个马达的动能产生速率 (KU/tick)00 KU
    private static final int KINETIC_PER_MOTOR = 100;
    // 最大动能产生速率 (KU/tick)0 个马达：1000 KU
    private static final int MAX_KINETIC_GENERATION = 1000;

    // 默认配置
    public static final long DEFAULT_CAPACITY = 40000L;
    public static final long DEFAULT_MAX_RECEIVE = 2048L;
    public static final long DEFAULT_MAX_EXTRACT = 0L;

    // 动能存储（用于能力系统注册，实际动能直接输出到前方方块）
    private final KineticStorage kineticStorage;
    private final ElectricMotorKinetics scexMotor = new ElectricMotorKinetics(this);
    // KU the front block accepted from the last push, and its game tick (GUI)
    private int lastPushed;
    private long lastPushedAt = Long.MIN_VALUE;

    /**
     * 构造函
     */
    public mio_icif_Kinetic_Generator_elc(BlockPos pos, BlockState state) {
        // 电力容量 40,000 EU，接受 EV 输入。
        // 不需要工作进度，所maxProgress = 1
        // 11 个槽位：1 个电池槽 + 10 个马达槽
        super(pos, state, mio_icif_block_entities.KINETIC_GENERATOR_ELC_ENTITY_TYPE.get(),
                DEFAULT_CAPACITY, DEFAULT_MAX_RECEIVE, DEFAULT_MAX_EXTRACT,
                1, LAYOUT,
                100L, CableTier.EV);

        // 初始化动能存储（用于能力系统，容量等于最大产生速率
        this.kineticStorage = new KineticStorage(MAX_KINETIC_GENERATION, 0, MAX_KINETIC_GENERATION, 10000, 0.0f);
    }

    /**
     * 获取当前能量消耗（根据马达数量
     * 1 个马= 100 EU/t0 个马= 1000 EU/t
     * 能量转换比例 EU = 1 KU
     */
    @Override
    protected MachineItemHandler createItemHandler(SlotLayout layout) {
        var handler = new MachineItemHandler(layout) {
            @Override public int getSlotLimit(int slot) {
                return slot >= MOTOR_SLOT_START && slot < TOTAL_SLOTS ? 1 : super.getSlotLimit(slot);
            }
            @Override protected void onContentsChanged(int slot) { mio_icif_Kinetic_Generator_elc.this.setChanged(); }
        };
        handler.setValidator(this);
        return handler;
    }

    private void scexConvertKinetic() { isWorking = scexMotor.tick(); }
    public long scexStoredKinetic() { return scexMotor.stored(); }
    public long scexUncertainKinetic() { return scexMotor.uncertain(); }
    public boolean scexKineticHeld() { return scexMotor.held(); }

    private long getCurrentEnergyConsumption() {
        return getMotorCount() * 100L;
    }

    @Override
    protected boolean hasEnoughEnergy() {
        // 根据马达数量检查是否有足够能量
        return energyStorage.getAmount() > 0 || prepaidKu > 0;   // 0.1.11.11: pays per KU delivered
    }

    @Override
    protected boolean consumeEnergy() {
        // 根据马达数量消耗能
        long energyNeeded = getCurrentEnergyConsumption();
        if (energyStorage.getAmount() >= energyNeeded) {
            // 使用内部消耗方法，不受 maxExtract 限制
            apiUseEnergy(energyNeeded, false);
            return true;
        }
        return false;
    }

    @Override
    protected boolean canWork() {
        return true; // The paid source buffer exists even with zero motors.
    }

    @Override
    protected void doWork() {
        scexConvertKinetic();
    }

    /**
     * 检查物品是否适合放入指定槽位
     * - 槽位 0：电池槽，只能放入电
     * - 槽位 1-10：马达槽，只能放入马达，每个槽限 1 
     */
    @Override
    protected boolean isItemValidForSlot(int slot, ItemStack stack) {
        // 电池槽（槽位 0）只能放入电
        if (slot == BATTERY_SLOT) {
            return isBattery(stack);
        }

        // 马达槽（槽位 1-10）只能放入马
        if (slot >= MOTOR_SLOT_START && slot < TOTAL_SLOTS) {
            return isMotor(stack);
        }

        return false;
    }

    /**
     * 检查物品是否是马达
     */
    private boolean isMotor(ItemStack stack) {
        if (stack.isEmpty()) {
            return true; // 空物品总是有效的（用于清空槽位
        }
        return stack.getItem() == mio_icif_resources.MOTOR.get();
    }

    @Override
    protected boolean canInsertItem(int slot, ItemStack stack, @Nullable Direction side) {
        // 首先检查槽位是否允许放入该物品
        if (!isItemValidForSlot(slot, stack)) {
            return false;
        }

        // 检查槽位是否已
        ItemStack currentStack = itemHandler.getStackInSlot(slot);
        if (!currentStack.isEmpty()) {
            // 马达槽每个只能放 1 个物
            if (slot >= MOTOR_SLOT_START && slot < TOTAL_SLOTS) {
                return false; // 马达槽已有物品，不能再放
            }
            // 电池槽的检
            if (!ItemStack.isSameItem(currentStack, stack)) {
                return false;
            }
            if (currentStack.getCount() >= currentStack.getMaxStackSize()) {
                return false;
            }
            if (currentStack.getCount() >= itemHandler.getSlotLimit(slot)) {
                return false;
            }
        }

        return true;
    }

    /**
     * 获取指定方向可访问的槽位
     * - 所有方向都可以访问电池槽和马达
     */
    @Override
    protected int[] getSlotsForDirection(Direction side) {
        // 所有槽位都可以从任何方向访
        int[] slots = new int[TOTAL_SLOTS];
        for (int i = 0; i < TOTAL_SLOTS; i++) {
            slots[i] = i;
        }
        return slots;
    }

    @Override
    protected boolean canExtractItem(int slot, @Nullable Direction side) {
        // 只有电池槽可以提
        return slot == BATTERY_SLOT;
    }

    /**
     * 获取马达数量
     */
    public int getMotorCount() {
        int count = 0;
        for (int i = MOTOR_SLOT_START; i < TOTAL_SLOTS; i++) {
            ItemStack stack = itemHandler.getStackInSlot(i);
            if (stack.getItem() == mio_icif_resources.MOTOR.get()) {
                count++;
            }
        }
        return count;
    }

    /**
     * 输出动能到相邻方
     * @param kineticAmount 要输出的动能数量
     */
    /** 0.1.11.11: KU paid for but not yet handed out (0..3, from rounding up to whole EU). */
    private long prepaidKu;

    protected void outputKinetic(int kineticAmount) {
        if (level == null) return;

        // 获取方块朝向
        Direction facing = getBlockState().getValue(BlockStateProperties.FACING);

        // 获取前方方块的动能存储能
        IMioIcifCapabilities.IKineticStorage frontKinetic = KineticOutput.neighbour(this, facing);

        if (frontKinetic != null && frontKinetic.canReceiveKinetic()) {
            // 电力动能机的 RPM 基于马达数量：每个马达提1000 RPM，最10000 RPM
            int myRPM = getMotorCount() * 1000;
            int adjacentRPM = frontKinetic.getRPM();

            // 只有转速差才能传输
            if (myRPM > adjacentRPM) {
                long maxReceive = frontKinetic.getMaxKineticStored() - frontKinetic.getKineticStored();
                long kineticToTransfer = Math.min(kineticAmount, maxReceive);
                if (kineticToTransfer > 0) {
                    long accepted = frontKinetic.receiveKinetic(kineticToTransfer, false);
                    if (accepted > 0) {
                        lastPushed = (int) Math.min(Integer.MAX_VALUE, accepted);
                        lastPushedAt = level.getGameTime();
                    }
                }
            }
        }
    }

    /**
     * tick 更新逻辑
     */
    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_Kinetic_Generator_elc blockEntity) {
        if (level.isClientSide()) {
            return;
        }

        // 调用父类tick 逻辑（处理能量传输和工作逻辑，包含电池槽放电
        AbstractProcessingMachineBlockEntity.tick(level, pos, state, blockEntity);
    }

    /**
     * 获取当前动能产生速率（根据马达数量）
     */
    public int getKineticGeneration() {
        return getMotorCount() * KINETIC_PER_MOTOR;
    }

    @Override
    public int getKineticOutput() {
        return isWorking() ? getKineticGeneration() : 0;
    }

    @Override
    public boolean isGenerating() {
        return isWorking();
    }

    @Override
    public int getBurnTime() {
        return 0;
    }

    @Override
    public int getBurnDuration() {
        return 0;
    }

    @Override
    public int getKineticGenerationRate() {
        return getKineticGeneration();
    }

    @Override
    public int getRotorRPM() {
        return kineticStorage != null ? kineticStorage.getRPM() : 0;
    }

    /** KU the machine handed to the block in front in the last finished tick (both energy modes). */
    public int getKineticDeliveredLastTick() {
        return (int) Math.min(Integer.MAX_VALUE, scexMotor.deliveredLastTick());
    }

    /** IC2 getMaxKU: the KU/t the installed motors allow, 100 each. */
    public int getMaxKineticForMotors() {
        return getMotorCount() * KINETIC_PER_MOTOR;
    }

    /**
     * 获取最大动能产生速率
     */
    public static int getMaxKineticGeneration() {
        return MAX_KINETIC_GENERATION;
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        prepaidKu = Math.clamp(s.io("PrepaidKu", prepaidKu), 0, 3);
        s.beside(scexMotor::save, scexMotor::load, StateIO.SYNC);
    }

    /**
     * 获取动能存储能力
     * 用于能力系统注册
     */
    @Nullable
    public IMioIcifCapabilities.IKineticStorage getKineticStorageCapability(@Nullable Direction side) {
        return scexMotor.port(side);
    }

    /**
     * 获取物品栏能
     * 用于能力系统注册
     */
    public IItemHandler getItemHandlerCapability(@Nullable Direction side) {
        return itemHandler;
    }

    /** EU a tick for the KU of its motors. */
    @Override
    public long getDisplayedEnergyPerTick() { return ElectricMotorKinetics.cost(getKineticGeneration()).whole(); }

    /** It pays for each KU; the limits are those of ten motors. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.main("spec.mio_icif.use", ElectricMotorKinetics.cost(MAX_KINETIC_GENERATION).whole(), SpecSheet.Unit.EU_PER_TICK, SpecSheet.Sense.UP_TO);
        out.main("spec.mio_icif.kinetic_out", MAX_KINETIC_GENERATION, SpecSheet.Unit.KU_PER_TICK, SpecSheet.Sense.UP_TO);
        out.detail("spec.mio_icif.kinetic_per_motor", KINETIC_PER_MOTOR, SpecSheet.Unit.KU_PER_TICK);
    }

    /** 0.1.11.446: no motor, no energy (it pays for each KU, so any energy starts it), or nothing takes the KU. */
    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        out.removeIf(p -> p.cause() == Cause.NO_POWER);
        if (getMotorCount() == 0) {
            out.add(MachineProblem.of(Cause.NO_PART).about(Explain.name(mio_icif_resources.MOTOR.get())).at(MOTOR_SLOT_START));
        } else if (scexMotor.stored() == 0 && energyStorage.getAmount() == 0) {
            out.add(MachineProblem.of(Cause.NO_POWER).amount(0, ElectricMotorKinetics.cost(getKineticGeneration()).whole(), Unit.EU));
        } else if (scexMotor.stored() > 0 && scexMotor.deliveredLastTick() == 0) {
            out.add(noFrontTaker(this));
        }
    }

    /** Nothing takes the KU: no machine in front, or it takes none now. */
    static MachineProblem noFrontTaker(BlockEntity machine) {
        return MachineProblem.of(Cause.NO_TAKER).about(Explain.about(KineticOutput.front(machine) == null ? "front_no_kinetic_machine" : "front_kinetic_full"));
    }

    /** No upgrade slots, thus no overclockers. */
    @Override
    protected void settings(SettingSheet out) {
        super.settings(out);
        out.without("setting.mio_icif.overclock");
    }

    /** 0.1.11.448: what the machine does now, for its sound. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        if (getMaxKineticForMotors() > 0) out.load((double) getKineticDeliveredLastTick() / getMaxKineticForMotors());
    }
}
