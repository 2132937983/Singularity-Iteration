package com.miophas.singularity_iteration.common.blockentity.huentity.hugenerator;

import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.prefab.inventory.ItemHandlerContainer;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_resources;
import com.miophas.singularity_iteration.core.api.capability.IMioIcifCapabilities;
import com.miophas.singularity_iteration.core.api.machine.IHeatGeneratorBlock;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.api.machine.IBurnControl;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.machine.StandardMachineBlock;
import com.miophas.singularity_iteration.common.registry.BlockEntityCapabilities;
import com.miophas.singularity_iteration.core.api.util.BoundedUnits;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractHeatBlockEntity;
import com.miophas.singularity_iteration.core.runtime.energy.ThermalOutput;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import java.util.List;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause;

/**
 * 固体加热机方块实体
 * 通过燃烧可燃烧物（除了岩浆）来产生热能
 *
 * 特点：
 * - 燃烧燃料产生 HU 热能
 * - 每次燃烧产生一个灰烬(item_ash)
 * - 输出 20 HU/t
 * - 不存储热能，只有前面有方块需要热能时才会燃烧
 * - 等效于火力发电加电力加热器
 */
@SuppressWarnings("null")
public class mio_icif_solid_heat_generator extends AbstractHeatBlockEntity implements ItemHandlerContainer, WorldlyContainer, IHeatGeneratorBlock, IBurnControl, BlockEntityCapabilities.ItemOwner, BlockEntityCapabilities.HeatOwner {

    // 槽位定义
    public static final int FUEL_SLOT = 0;
    public static final int ASH_SLOT = 1;
    public static final int TOTAL_SLOTS = 2;

    // 热能产生速率 (HU/tick)
    public static final int HEAT_GENERATION_RATE = 28;   // 20 before 0.1.11.455

    // 对齐原版 IC2 固体加热机：每份燃料的可燃烧时长 = 原版熔炉燃烧时间 / 4，
    // 燃烧期间每 tick 消耗 1 点 fuel 并产出 HEAT_GENERATION_RATE HU
    // （即 1 个煤炭 = 1600/4 = 400 tick × 28 HU = 11200 HU）
    private static final int VANILLA_TICKS_PER_FUEL_UNIT = 4;

    private static final SlotLayout LAYOUT = SlotLayout.builder()
        .fuel()
        .output(1)
        .build();

    // 燃烧时间
    private int burnTime;
    private long scexHeatCredit;
    private boolean scexAshPending;
    // 最大燃烧时间
    private int maxBurnTime;

    // 机器是否正在工作
    protected boolean isWorking;

    /**
     * 构造函数
     */
    public mio_icif_solid_heat_generator(BlockPos pos, BlockState state) {
        super(mio_icif_block_entities.SOLID_HEAT_GENERATOR.get(), pos, state, LAYOUT, 1, 0, 0, 20, 1000, 0);

        this.burnTime = 0;
        this.maxBurnTime = 0;
        this.isWorking = false;
    }

    /**
     * 每 tick 更新逻辑
     */
    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_solid_heat_generator blockEntity) {
        if (level.isClientSide()) {
            return;
        }

        // 处理燃烧逻辑 - 只在前面有方块需要热能时才燃烧
        blockEntity.handleBurning();

        // 更新方块状态（运行/停止）
        boolean isActive = state.getValue(StandardMachineBlock.ACTIVE);
        if (blockEntity.isWorking != isActive) {
            level.setBlock(pos, state.setValue(StandardMachineBlock.ACTIVE, blockEntity.isWorking), 3);
        }
    }

    /**
     * 处理燃烧逻辑
     */
    private boolean scexStoreAsh(boolean simulate) {
        var before = itemHandler.getStackInSlot(ASH_SLOT).copy();
        var ash = new ItemStack(mio_icif_resources.ASH.get());
        int limit = Math.min(itemHandler.getSlotLimit(ASH_SLOT), ash.getMaxStackSize());
        if (limit < 1 || !before.isEmpty() && (!ItemStack.isSameItemSameComponents(before, ash) || before.getCount() >= limit)) return false;
        if (simulate) return true;
        var after = before.isEmpty() ? ash : before.copyWithCount(before.getCount() + 1);
        scexAshPending = false;
        if (!itemHandler.scexCommitSlots(new int[]{ASH_SLOT}, new ItemStack[]{before}, new ItemStack[]{after})) {
            scexAshPending = true; return false;
        }
        return true;
    }

    private void scexBurnSolid() {
        boolean previousWorking = isWorking;
        long previousCredit = scexHeatCredit;
        boolean previousAsh = scexAshPending;
        isWorking = false;
        if (scexHeatCredit == 0 && scexAshPending && !scexStoreAsh(false)) {
            if (previousWorking) setChanged();
            return;
        }
        var receiver = ThermalOutput.front(this);
        // 对齐原版 IC2：只要没在“燃烧”（credit 为 0）就装下一份燃料，不检查用热方是否有空间；
        // 未被抽走的热量留在 scexHeatCredit 里（等价于 IC2 的无上限 HeatBuffer），
        // 因此不会出现目标满时输出在 20/0 之间抖动。
        if (scexHeatCredit == 0 && scexStoreAsh(true)) {
            var before = itemHandler.getStackInSlot(FUEL_SLOT).copy();
            // duration 现表示"可燃烧 tick 数"，与原版 IC2 一致（熔炉燃烧时间 / 4）
            int duration = getBurnTime(before) / VANILLA_TICKS_PER_FUEL_UNIT;
            if (duration > 0) {
                var container = before.copyWithCount(1).getCraftingRemainingItem();
                if (container.isEmpty() || before.getCount() == 1 && container.getCount() <= itemHandler.getSlotLimit(FUEL_SLOT)) {
                    var after = before.getCount() == 1 ? container : before.copyWithCount(before.getCount() - 1);
                    scexHeatCredit = (long) duration * HEAT_GENERATION_RATE;
                    scexAshPending = true;
                    if (itemHandler.scexCommitSlots(new int[]{FUEL_SLOT}, new ItemStack[]{before}, new ItemStack[]{after})) {
                        maxBurnTime = duration;
                        inFire = before.copyWithCount(1);
                    } else { scexHeatCredit = 0; scexAshPending = false; }
                }
            }
        }
        long accepted = ThermalOutput.offer(receiver, Math.min(HEAT_GENERATION_RATE, scexHeatCredit));
        scexHeatCredit -= accepted;
        untaken = accepted > 0 ? 0 : untaken + 1;
        burnTime = (int) Math.min(Integer.MAX_VALUE, (scexHeatCredit + HEAT_GENERATION_RATE - 1) / HEAT_GENERATION_RATE);
        // 原版 IC2 的激活状态 = “还在燃烧”(fuel > 0)，而不是“本 tick 真的输出出去了”
        isWorking = scexHeatCredit > 0;
        if (scexHeatCredit == 0 && scexAshPending) scexStoreAsh(false);
        if (previousCredit != scexHeatCredit || previousAsh != scexAshPending || previousWorking != isWorking) setChanged();
    }

    private void handleBurning() {
        scexBurnSolid();
    }

    /**
     * 获取物品的燃烧时间
 * 像原版熔一样，根据物品是否可燃的标签对其进行燃烧发热
     * 排除岩浆桶
     */
    public static int getBurnTime(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }

        // 排除岩浆桶
        if (stack.is(Items.LAVA_BUCKET)) {
            return 0;
        }

        int burnTime = stack.getBurnTime(null);
        return burnTime > 0 ? burnTime : 0;
    }

    /**
     * 检查物品是否是燃料（可燃烧且不是岩浆桶）
     */
    public static boolean isFuel(ItemStack stack) {
        return getBurnTime(stack) > 0;
    }

    /**
     * 检查物品是否适合放入指定槽位
     */
    public boolean isItemValidForSlot(int slot, ItemStack stack) {
        if (slot == FUEL_SLOT) {
            return isFuel(stack);
        }
        return false; // 灰烬槽不能手动放入物品
    }

    // ==================== NBT 序列化 ====================

    @Override
    protected void state(StateIO s) {
        super.state(s);
        s.items("Items", itemHandler);
        burnTime = s.io("burnTime", burnTime);
        maxBurnTime = s.io("maxBurnTime", maxBurnTime);
        isWorking = s.io("isWorking", isWorking);
        if (s.loading()) {   // a save from before 0.1.8 has only the burn time
            scexHeatCredit = (long) Math.max(0, burnTime) * HEAT_GENERATION_RATE;
            scexAshPending = burnTime > 0;
        }
        scexHeatCredit = s.io("scex_heat_credit_hu", scexHeatCredit);
        scexAshPending = s.io("scex_ash_pending", scexAshPending);
        if (s.loading()) {
            burnTime = Math.max(0, burnTime);
            maxBurnTime = Math.max(0, maxBurnTime);
            scexHeatCredit = BoundedUnits.clamp(scexHeatCredit, (long) Integer.MAX_VALUE * HEAT_GENERATION_RATE);
        }
    }

    // ==================== Getter 方法 ====================

    /** 0.1.10.42: the heat is offered on the front face only (where the machine it heats sits). */
    @Nullable
    @Override
    public IMioIcifCapabilities.IHeatStorage getHeatStorageCapability(@Nullable Direction side) {
        return side == null || side == getBlockState().getValue(BlockStateProperties.FACING) ? this : null;
    }

    /**
     * 获取当前燃烧时间
     */
    public int getBurnTime() {
        return burnTime;
    }

    /**
     * 获取最大燃烧时间
     */
    public int getMaxBurnTime() {
        return maxBurnTime;
    }

    /**
     * 获取燃烧进度（0-100）
     */
    public int getBurnProgress() {
        if (maxBurnTime <= 0) {
            return 0;
        }
        return (int) (Math.max(0L, (long) maxBurnTime - burnTime) * 100 / maxBurnTime);
    }

    /**
     * 检查机器是否正在工作
     */
    public boolean isWorking() {
        return isWorking;
    }

    @Nullable
    @Override
    public IItemHandler getItemHandler() {
        return itemHandler;
    }

    /**
     * 获取指定方向的物品处理器（带方向限制）
     */
    public IItemHandler getItemHandlerCapability(@Nullable Direction side) {
        return new SidedItemHandler(side);
    }

    // ==================== Container 接口实现 ====================

    /** The container is these slots; see {@link ItemHandlerContainer}. */
    @Override
    public IItemHandlerModifiable containerItems() { return itemHandler; }

    // ==================== WorldlyContainer 接口实现 ====================

    @Override
    public int[] getSlotsForFace(Direction side) {
        // 燃料槽可以从任何方向访问，灰烬槽也可以从任何方向提取
        return new int[]{FUEL_SLOT, ASH_SLOT};
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        // 只能向燃料槽放入燃料
        return slot == FUEL_SLOT && isFuel(stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        // 只能提取灰烬槽的物品
        return slot == ASH_SLOT;
    }

    // ==================== SidedItemHandler 内部类 ====================

    /**
     * 带方向限制的 IItemHandler 包装器
     */
    @SuppressWarnings("unused")
    protected class SidedItemHandler implements IItemHandler {
        private final Direction side;

        public SidedItemHandler(@Nullable Direction side) {
            this.side = side;
        }

        @Override
        public int getSlots() {
            return itemHandler.getSlots();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return itemHandler.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (!canInsertItem(slot, stack)) {
                return stack;
            }
            return itemHandler.insertItem(slot, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (!canExtractItem(slot)) {
                return ItemStack.EMPTY;
            }
            return itemHandler.extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return itemHandler.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return itemHandler.isItemValid(slot, stack);
        }

        private boolean canInsertItem(int slot, ItemStack stack) {
            // 只能向燃料槽放入燃料
            return slot == FUEL_SLOT && isFuel(stack);
        }

        private boolean canExtractItem(int slot) {
            // 只能提取灰烬槽的物品
            return slot == ASH_SLOT;
        }
    }

    // ==================== IHeatGeneratorBlock 接口实现 ====================

    @Override
    public int getHeatOutput() {
        return isWorking ? HEAT_GENERATION_RATE : 0;
    }

    @Override
    public boolean isGenerating() {
        return isWorking;
    }

    @Override
    public int getBurnDuration() {
        return maxBurnTime;
    }

    @Override
    public int getHeatGenerationRate() {
        return HEAT_GENERATION_RATE;
    }

    // ==================== IBurnControl 接口实现 ====================

    @Override
    public int getDefaultBurnTime() {
        return maxBurnTime;
    }

    @Override
    public void setBurnTime(int ticks) {
        this.burnTime = Math.max(0, ticks);
        scexHeatCredit = (long) this.burnTime * HEAT_GENERATION_RATE;
        scexAshPending |= this.burnTime > 0;
        setChanged();
    }

    /** 0.1.11.446: ticks in a row in which nothing took the heat (not saved). */
    private int untaken;

    /** It stores no heat. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.without("spec.mio_icif.heat_buffer");
        out.main("spec.mio_icif.heat_out", HEAT_GENERATION_RATE, SpecSheet.Unit.HU_PER_TICK);
        out.detail("spec.mio_icif.burn_time", 1.0 / VANILLA_TICKS_PER_FUEL_UNIT, SpecSheet.Unit.PERCENT);
    }

    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        ItemStack fuel = itemHandler.getStackInSlot(FUEL_SLOT);
        if (isWorking) {
            mio_icif_fluid_heat_generator.explainFront(out, this, untaken);
        } else if (!scexStoreAsh(true)) {
            out.add(Explain.outputFull(itemHandler, ASH_SLOT));
        } else if (getBurnTime(fuel) / VANILLA_TICKS_PER_FUEL_UNIT <= 0) {
            out.add(MachineProblem.of(Cause.NO_FUEL).at(FUEL_SLOT));
        } else if (fuel.getCount() > 1 && !fuel.getCraftingRemainingItem().isEmpty()) {
            out.add(MachineProblem.of(Cause.NO_FUEL).about(Explain.about("one_at_a_time")).at(FUEL_SLOT));   // its container needs the slot
        }
    }

    /** 0.1.11.448: what the machine does now, for its sound. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        out.load((double) getHeatOutput() / HEAT_GENERATION_RATE);
        out.work(inFire, ItemStack.EMPTY, 1 - (double) burnTime / Math.max(1, maxBurnTime), maxBurnTime, itemHandler.getStackInSlot(FUEL_SLOT).isEmpty());
    }

    /** 0.1.11.456: what burns now, for the window; not saved: after a load the next lump shows again. */
    private ItemStack inFire = ItemStack.EMPTY;
}
