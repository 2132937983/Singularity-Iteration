// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.mixin.compat;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.me.cells.BasicCellInventory;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = BasicCellInventory.class, remap = false)
public abstract class Ae2CellInventoryMixin {
    // Item decoding can make two formerly distinct machine stacks share a key. Keep both quantities.
    @ModifyReturnValue(method = "getStoredStacks", at = @At("RETURN"), remap = false)
    private List<GenericStack> siteration$mergeLoadedStacks(List<GenericStack> stored) {
        if (stored.size() < 2) return stored;
        Map<AEKey, Long> amounts = new LinkedHashMap<>();
        for (GenericStack stack : stored) amounts.merge(stack.what(), stack.amount(), Long::sum);
        if (amounts.size() == stored.size()) return stored;
        return amounts.entrySet().stream().map(entry -> new GenericStack(entry.getKey(), entry.getValue())).toList();
    }
}
