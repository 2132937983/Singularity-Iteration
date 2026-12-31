package com.miophas.singularity_iteration.common.blockentity.generator;

import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.api.machine.IGeneratorBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import com.miophas.singularity_iteration.common.energy.GeneratorOutput;
import com.miophas.singularity_iteration.core.api.machine.IComparatorSource;
import com.miophas.singularity_iteration.core.runtime.TickMarks;
import net.neoforged.neoforge.items.IItemHandler;
import java.util.List;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Unit;

/**
 * 量子发电机 (Quantum Generator)
 *
 * 两条太阳能路线的合流终点（0.1.11.103：由量子太阳能发电机和终极光子振谐太阳能发电机合成）。
 * 不需要阳光，不受天气和温度影响，全天候发电。界面只显示状态，没有调节功率或电压的控件。
 *
 * - 发电功率: 8192 EU/t，乘配置 GeneratorOutput 的倍率
 * - 电压等级: IV，每 tick 一个包
 */
@SuppressWarnings("null")
public class mio_icif_QuantumGenerator extends AbstractEnergyBlockEntity implements IComparatorSource, IGeneratorBlock {

    // 默认配置 (参考ASP)
    /** 0.1.11.12: an endgame generator (was 512 EU/t at HV); 0.1.11.103: made from both solar routes' top panels. */
    public static final int DEFAULT_PRODUCTION = 8192;
    public static final int DEFAULT_TIER = 5; // IV
    public static final long DEFAULT_CAPACITY = 100000000L; // 1亿 EU

    // 当前配置
    private int production;
    private int tier;
    private boolean active = true;   // 0.1.11.11: on (nothing could ever switch it on, so it never made any energy)
    /** 0.1.11.131: EU made in the last tick (0 while the storage is full), for the screen. */
    private long lastGenerated;

    public mio_icif_QuantumGenerator(BlockPos pos, BlockState state) {
        super(pos, state, 
              mio_icif_block_entities.QUANTUM_GENERATOR_ENTITY_TYPE.get(),
              DEFAULT_CAPACITY, 0, getCableTierFromIndexStatic(DEFAULT_TIER - 1).powerRating,
              getCableTierFromIndexStatic(DEFAULT_TIER - 1));
        this.production = DEFAULT_PRODUCTION;
        this.tier = DEFAULT_TIER;
        setAsPowerSource(production);
    }

    /**
     * 静态方法：根据索引获取 CableTier
     */
    private static CableTier getCableTierFromIndexStatic(int index) {
        return switch (index) {
            case 0 -> CableTier.LV;
            case 1 -> CableTier.MV;
            case 2 -> CableTier.HV;
            case 3 -> CableTier.EV;
            case 4 -> CableTier.IV;
            case 5 -> CableTier.LuV;
            case 6 -> CableTier.ZPMV;
            case 7 -> CableTier.UV;
            case 8 -> CableTier.UHV;
            case 9 -> CableTier.UEV;
            case 10 -> CableTier.UIV;
            case 11 -> CableTier.UXV;
            case 12 -> CableTier.OpV;
            case 13 -> CableTier.MAX;
            default -> CableTier.LV;
        };
    }

    /**
     * 根据索引获取 CableTier
     */
    private CableTier getCableTierFromIndex(int index) {
        return switch (index) {
            case 0 -> CableTier.LV;
            case 1 -> CableTier.MV;
            case 2 -> CableTier.HV;
            case 3 -> CableTier.EV;
            case 4 -> CableTier.IV;
            case 5 -> CableTier.LuV;
            case 6 -> CableTier.ZPMV;
            case 7 -> CableTier.UV;
            case 8 -> CableTier.UHV;
            case 9 -> CableTier.UEV;
            case 10 -> CableTier.UIV;
            case 11 -> CableTier.UXV;
            case 12 -> CableTier.OpV;
            case 13 -> CableTier.MAX;
            default -> CableTier.LV;
        };
    }

    /**
     * 每 tick 更新逻辑
     */
    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_QuantumGenerator blockEntity) {
        if (level.isClientSide()) {
            return;
        }

        // 如果激活且未满，则发电
        blockEntity.lastGenerated = 0;
        if (blockEntity.active) {
            long energyToGenerate = Math.min(GeneratorOutput.eu(blockEntity, blockEntity.production),   // 0.1.8.4
                blockEntity.energyStorage.getCapacity() - blockEntity.energyStorage.getAmount());
            if (energyToGenerate > 0) {
                blockEntity.apiGenerateEnergy(energyToGenerate, false);
                blockEntity.lastGenerated = energyToGenerate;
            }
        }

        // 0.1.10.10 (D1): save mark only (setChanged() every tick also updated the six neighbours)
        TickMarks.saved(blockEntity);
    }

    /**
     * 获取发电功率
     */
    public int getProduction() {
        return production;
    }

    /**
     * 获取电压等级
     */
    public int getTier() {
        return tier;
    }

    /**
     * 设置激活状态
     */
    public void setActive(boolean active) {
        this.active = active;
        setChanged();
    }

    /** 0.1.11.131: EU made in the last tick (0 while the storage is full). */
    public long getLastGenerated() {
        return lastGenerated;
    }

    /**
     * 是否激活
     */
    public boolean isActive() {
        return active;
    }

    // ==================== NBT 数据保存 ====================

    @Override
    protected void state(StateIO s) {
        super.state(s);
        production = Math.max(DEFAULT_PRODUCTION, s.io("Production", production, StateIO.SYNC));
        tier = Math.clamp(s.io("Tier", tier, StateIO.SYNC), DEFAULT_TIER, 14);
        active = s.io("Active", active, StateIO.SYNC);
        if (s.loading()) {
            energyStorage.setMaxExtract(getCableTierFromIndex(tier - 1).powerRating);   // 0.1.11.11: the saved tier's output limit
            if (!s.receiving()) active = true;   // 0.1.11.11: saves before it say false (it could never be switched on)
        }
    }

    // ==================== IGeneratorBlock ?𦻖?藁摰䂿緵 ====================

    @Override
    public boolean isBurning() {
        return active;
    }

    @Override
    public int getBurnTime() {
        return 0;
    }

    @Override
    public int getMaxBurnTime() {
        return 0;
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
    public boolean isGenerating() {
        return active;
    }

    @Override
    public long getGenerationRate() {
        return production;
    }

    @Override
    public CableTier getCableTier() {
        return getCableTierFromIndex(this.tier - 1);
    }

    @Override
    public long getPowerOutput() {
        return production;
    }

    // ==================== IBurnControl ?𦻖?藁摰䂿緵 ====================

    @Override
    public int getDefaultBurnTime() {
        return 0;
    }

    @Override
    public void setBurnTime(int ticks) {
        // Not applicable for quantum generator
    }

    /** 0.1.11.13: comparator by the share of the energy storage filled. */
    @Override
    public int comparatorSignal() {
        return IComparatorSource.fill(energyStorage.getAmount(), energyStorage.getCapacity());
    }

    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.main("spec.mio_icif.output", production * GeneratorOutput.multiplier(this), SpecSheet.Unit.EU_PER_TICK);
    }

    /** A source has no priority as a load. */
    @Override
    protected void settings(SettingSheet out) {
        super.settings(out);
        out.without("setting.mio_icif.priority");
    }

    /** 0.1.11.446 */
    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        long stored = energyStorage.getAmount(), cap = energyStorage.getCapacity();
        if (!active) out.add(MachineProblem.of(Cause.SWITCHED_OFF));
        if (stored >= cap) out.add(MachineProblem.of(Cause.STORE_FULL).amount(stored, cap, Unit.EU));
    }

    /** 0.1.11.448: what the machine does now, for its sound. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        if (getProduction() > 0) out.load((double) getLastGenerated() / getProduction());
    }
}
