package com.miophas.singularity_iteration.core.api.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import java.util.function.Supplier;
import net.minecraft.world.level.block.Block;

/** Host-provided structure discovery and construction. */
public interface IMultiblockAccess {
    @Nullable IMultiblockStructure findStructure(Level level, BlockPos position);
    IMultiblockBuilder createBuilder();

    /** Register during common setup, before worlds start. Matches the controller's exact block class. */
    default void registerController(Class<? extends Block> controllerType,
            Supplier<? extends IMultiblockValidator> validatorFactory, String name) {
        throw new UnsupportedOperationException("Controller registration is not supported by this provider");
    }

    default boolean isControllerRegistered(Class<? extends Block> controllerType) {
        throw new UnsupportedOperationException("Controller queries are not supported by this provider");
    }
}
