package com.miophas.singularity_iteration.common.blockentity;

import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.FuelValues;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.jspecify.annotations.Nullable;

/** Shared fuel lookup for generators and client menu previews. */
public final class GeneratorFuel {
    private GeneratorFuel() {}

    public static int burnTime(ItemStack stack, @Nullable Level level) {
        if (level != null) return stack.getBurnTime(null, level.fuelValues());
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) return stack.getBurnTime(null, server.overworld().fuelValues());
        return stack.getBurnTime(null, DefaultFuel.VALUES);
    }

    private static class DefaultFuel {
        private static final FuelValues VALUES = FuelValues.vanillaBurnTimes(
            RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY), FeatureFlags.DEFAULT_FLAGS);
    }
}
