package com.miophas.singularity_iteration.core.api.item;

import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Kinetic rotor interface.
 * <p>
 * Equivalent to {@code IKineticRotor} in IC2 1.12.2.
 * An item that implements this interface can be the rotor of a wind or water kinetic generator.
 * The rotor converts wind or water flow into kinetic energy.
 */
public interface IKineticRotor extends TechnicalItem {

    int getDiameter(ItemStack stack);

    ResourceLocation getRotorRenderTexture(ItemStack stack);

    /** A rotor at work loses one point of durability in this many ticks. */
    int WIND_WEAR_TICKS = 32, WATER_WEAR_TICKS = 10;

    float getEfficiency(ItemStack stack);

    int getMinWindStrength(ItemStack stack);

    int getMaxWindStrength(ItemStack stack);

    boolean isAcceptedType(ItemStack stack, GearboxType type);

    default void damageRotor(ItemStack stack, int amount) {
    }

    default int getDurability(ItemStack stack) {
        return stack.getMaxDamage() - stack.getDamageValue();
    }

    default int getMaxDurability() {
        return 0;
    }

    default boolean isWaterCompatible() {
        return false;
    }

    /** 0.1.11.446: the figures that the wind and water kinetic generators calculate with. */
    @Override
    default void specs(ItemStack stack, SpecSheet out) {
        String k = "spec.mio_icif.rotor.";
        out.main(k + "diameter", getDiameter(stack), SpecSheet.Unit.BLOCKS);
        out.main(k + "efficiency", getEfficiency(stack), SpecSheet.Unit.PERCENT);
        out.words(k + "wind", Component.literal(getMinWindStrength(stack) + "\u2013" + getMaxWindStrength(stack) + " MCU"), true);
        if (getMaxDurability() > 0) out.main(k + "life", (double) getMaxDurability() * WIND_WEAR_TICKS, SpecSheet.Unit.TICKS);
        if (!isAcceptedType(stack, GearboxType.WATER)) out.words(k + "water", Component.translatable("gui.no"), true);
        else if (getMaxDurability() > 0) out.main(k + "life_water", (double) getMaxDurability() * WATER_WEAR_TICKS, SpecSheet.Unit.TICKS);
    }

    enum GearboxType {
        WATER,
        WIND
    }
}
