package com.miophas.singularity_iteration.common.client.item;

import com.miophas.singularity_iteration.common.item.tools.mio_icif_nanosaber;

import net.minecraft.world.item.ItemStack;

/**
 * Item property function for the nano saber active state.
 * It returns 0 for off and 1 for on.
 * The model override uses it to switch the texture.
 */
@SuppressWarnings({"null", "deprecation"})
public final class NanoSaberActiveProperty {
    private NanoSaberActiveProperty() {}

    public static float value(ItemStack stack) {
        return mio_icif_nanosaber.isActive(stack) ? 1.0F : 0.0F;
    }
}

