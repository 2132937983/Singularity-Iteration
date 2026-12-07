// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.item;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.input.LifeSupportRingProperty;
import com.miophas.singularity_iteration.common.item.reactor.ReactorConfigCardItem;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_items_tools;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_nano_bow;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_quantum_sword;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperty;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterRangeSelectItemModelPropertyEvent;
import org.jspecify.annotations.Nullable;

@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class ItemModelProperties {
    private ItemModelProperties() {}

    @SubscribeEvent
    static void register(RegisterRangeSelectItemModelPropertyEvent event) {
        register(event, "energy_level", (stack, entity) -> BatteryEnergyProperty.value(stack));
        register(event, "cell_type", (stack, entity) -> DynamicCellFluidProperty.value(stack));
        register(event, "written", (stack, entity) -> ReactorConfigCardItem.layout(stack) != null ? 1F : 0F);
        register(event, "nanosaber_active", (stack, entity) -> NanoSaberActiveProperty.value(stack));
        register(event, "quantum_sword_hyper", (stack, entity) -> mio_icif_quantum_sword.isHyperState(stack) ? 1F : 0F);
        register(event, "ring_energy_value", ModList.get().isLoaded("curios")
            ? (stack, entity) -> LifeSupportRingProperty.value(stack)
            : (stack, entity) -> 0F);
        register(event, "steel_shield_blocking", (stack, entity) -> entity != null && entity.isUsingItem()
            && ItemStack.matches(entity.getUseItem(), stack) ? 1F : 0F);
        register(event, "nano_bow_draw", (stack, entity) -> isDrawingNanoBow(entity, stack)
            ? mio_icif_nano_bow.drawProgress(entity.getTicksUsingItem()) : 0F);
        register(event, "nano_bow_pulling", (stack, entity) -> isDrawingNanoBow(entity, stack) ? 1F : 0F);
    }

    private static void register(RegisterRangeSelectItemModelPropertyEvent event, String path, ModelValue value) {
        event.register(Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, path), new Property(value).type());
    }

    private static boolean isDrawingNanoBow(@Nullable LivingEntity entity, ItemStack stack) {
        if (entity == null || !entity.isUsingItem()) return false;
        ItemStack used = entity.getUseItem();
        return used.is(mio_icif_items_tools.NANO_BOW.get()) && ItemStack.isSameItem(used, stack);
    }

    @FunctionalInterface
    private interface ModelValue {
        float get(ItemStack stack, @Nullable LivingEntity entity);
    }

    private static final class Property implements RangeSelectItemModelProperty {
        private final ModelValue value;
        private final MapCodec<Property> codec = MapCodec.unit(this);

        private Property(ModelValue value) {
            this.value = value;
        }

        @Override
        public float get(ItemStack stack, @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
            return value.get(stack, owner == null ? null : owner.asLivingEntity());
        }

        @Override
        public MapCodec<Property> type() {
            return codec;
        }
    }
}
