// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.suit.QuantumNozzles;
import com.miophas.singularity_iteration.common.suit.core.FrameCores;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import com.miophas.singularity_iteration.common.Singularity_Iteration;

/** Which nozzles of {@link QuantumNozzles} a wearer has: by the core of the chestplate, and with the quantum boots those of the soles. */
public final class NozzleDraw {
    private NozzleDraw() {}

    private static final ResourceLocation BOOTS = ResourceLocation.fromNamespaceAndPath(
        Singularity_Iteration.MOD_ID, "armor/item_armor_quantum_boots");

    /** The nozzle set of the chestplate an entity wears. */
    public static QuantumNozzles.Variant variant(LivingEntity e) {
        return QuantumNozzles.Variant.of(FrameCores.core(e.getItemBySlot(EquipmentSlot.CHEST)));
    }

    /** True when the entity wears the quantum boots. */
    public static boolean boots(LivingEntity e) {
        var s = e.getItemBySlot(EquipmentSlot.FEET);
        return !s.isEmpty() && BOOTS.equals(BuiltInRegistries.ITEM.getKey(s.getItem()));
    }

    /** The nozzles of what an entity wears: the chestplate set and, with the quantum boots, the boot set. */
    public static List<QuantumNozzles.Nozzle> worn(LivingEntity e) {
        return worn(e, 0);
    }

    public static List<QuantumNozzles.Nozzle> worn(LivingEntity e, float partial) {
        QuantumNozzles.Variant v = variant(e);
        List<QuantumNozzles.Nozzle> out = QuantumNozzles.chest(v, QuantumWornMounts.podOpening(e, partial));
        if (boots(e)) out.addAll(QuantumNozzles.boots(v));
        return out;
    }
}
