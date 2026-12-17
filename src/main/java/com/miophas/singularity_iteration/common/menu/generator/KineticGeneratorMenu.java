package com.miophas.singularity_iteration.common.menu.generator;

import com.miophas.singularity_iteration.common.energy.ShaftMachine;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_Water_Kinetic_Generator;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_Wind_Kinetic_Generator;
import com.miophas.singularity_iteration.core.api.capability.IMioIcifCapabilities;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractGeneratorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jetbrains.annotations.Nullable;

/** The kinetic generators. */
public class KineticGeneratorMenu<E extends AbstractGeneratorBlockEntity & ShaftMachine> extends GeneratorMenu<E> {
    /** EU/t, KU/t taken and the most it takes, thousandths of an EU for each KU. */
    public final Value output = value(m -> Math.round(m.getLastProduction())), input = value(m -> m.getLastKuInput()),
        maxInput = value(m -> m.getKineticStorage().getMaxReceive()), euPerKu = value(m -> Math.round(m.getEuPerKu() * 1000));
    private final Values source = values(2, m -> source(m.getLevel(), m.getBlockPos(), m.getBlockState().getValue(BlockStateProperties.FACING)));

    public KineticGeneratorMenu(MenuType<?> type, int id, Inventory inventory, @Nullable E machine) {
        super(type, id, inventory, machine, null, 0, m -> m.getEnergyStorage());
        player(inventory);
    }

    /** What drives it: 0 nothing, 1 wind or water, 2 something else. */
    public int sourceKind() { return source.get(0); }
    public int sourceRpm() { return source.get(1); }

    /** {@link #sourceKind} and {@link #sourceRpm} of a generator that faces {@code facing}. */
    public static int[] source(@Nullable Level level, BlockPos pos, Direction facing) {
        BlockPos at = pos.relative(facing);
        BlockEntity source = level == null || !level.isLoaded(at) ? null : level.getBlockEntity(at);
        var ku = source == null ? null : level.getCapability(IMioIcifCapabilities.KINETIC_STORAGE_BLOCK, at, facing.getOpposite());
        if (ku == null) return new int[2];
        return new int[] {source instanceof mio_icif_Wind_Kinetic_Generator || source instanceof mio_icif_Water_Kinetic_Generator ? 1 : 2, Math.max(0, ku.getRPM())};
    }
}
