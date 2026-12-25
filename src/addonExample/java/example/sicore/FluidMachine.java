package example.sicore;

import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.prefab.blockentity.GenericMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** 附属只用 core 公开入口声明的带流体槽机器：罐体由构建器配置创建。 */
public final class FluidMachine extends GenericMachineBlockEntity {

    public static final int TANK_CAPACITY = 8000, WATER_PER_OPERATION = 1000;

    public FluidMachine(BlockPos pos, BlockState state, BlockEntityType<?> type) {
        super(pos, state, type, 10000, 32, 0, 200, SlotLayout.builder().extra(1).output(1).build(), 16, CableTier.LV);
        var builder = MioIcifAPI.instance().getMachineBuilderAPI().createElectricMachineBuilder()
            .setName("fluid_machine")
            .setEnergyCapacity(10000)
            .setEnergyPerTick(16)
            .setProcessTime(200)
            .useStandardLayout(1, 1, false, 0)
            .addFluidTank(TANK_CAPACITY)
            .addFluidTank(TANK_CAPACITY)
            .withEntityType(type);
        setConfiguration(builder.getConfiguration());
        builder.buildAndRegister(CoreExampleMod.ID);
    }

    /** 停机原因：窗口、Jade 与终端都读这里。供电、红石和远程关闭由基类说明。 */
    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        var tanks = fluidHandler(null);
        if (tanks != null && tanks.getFluidInTank(0).isEmpty()) out.add(MachineProblem.of(MachineProblem.Cause.NO_FLUID)
            .amount(0, WATER_PER_OPERATION, MachineProblem.Unit.MILLIBUCKETS));
    }

    /** 规格：物品提示与手册的 SiSpecs 标签都读这里；电压、耗电与时长由基类写出。 */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.main("spec.mio_icif.tank", TANK_CAPACITY, SpecSheet.Unit.MILLIBUCKETS);
    }

    /** 延迟解析实体类型，避免注册期的初始化顺序问题。 */
    public static FluidMachine create(BlockPos pos, BlockState state) {
        return new FluidMachine(pos, state, CoreExampleMod.FLUID_MACHINE_ENTITY.get());
    }
}
