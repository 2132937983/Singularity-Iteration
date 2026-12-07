package com.miophas.singularity_iteration.common.client.input;

import com.miophas.singularity_iteration.common.integration.curios.ElectricLifeSupportRingCurio;

import net.minecraft.world.item.ItemStack;

@SuppressWarnings({"null", "deprecation"})
public final class LifeSupportRingProperty {
    private LifeSupportRingProperty() {}

    public static float value(ItemStack stack) {
        if (stack.getItem() instanceof ElectricLifeSupportRingCurio ring) {
            long energy = ring.getEnergy(stack);
            long maxEnergy = ring.getMaxEnergy();
            if (maxEnergy <= 0 || energy <= 0) {
                return 0.0f;
            }
            float ratio = (float) energy / maxEnergy;
            return Math.round(ratio * 4.0f) / 4.0f;
        }
        return 0.0f;
    }
}