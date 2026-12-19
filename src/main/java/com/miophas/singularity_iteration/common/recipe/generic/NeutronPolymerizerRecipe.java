// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.recipe.generic;

import com.miophas.singularity_iteration.common.recipe.ItemRecipe;
import com.miophas.singularity_iteration.common.recipe.ItemRecipeKind;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.level.block.Blocks;

/** The Particle Polymerizer's recipe: an {@link ItemRecipe} that may say what happens to the material (0.1.11.8). */
public final class NeutronPolymerizerRecipe extends ItemRecipe {
    private final PolymerizerProcess process;

    private NeutronPolymerizerRecipe(ItemRecipeKind<NeutronPolymerizerRecipe> kind, Written written, PolymerizerProcess process) {
        super(kind, written);
        this.process = process;
    }

    public static ItemRecipeKind<NeutronPolymerizerRecipe> newKind() {
        return new ItemRecipeKind<>("neutron_polymerizer", 200, 10, Blocks.BEACON,
            kind -> RecordCodecBuilder.mapCodec(i -> i.group(
                ItemRecipeKind.SINGLE.forGetter(ItemRecipe::written),
                PolymerizerProcess.CODEC.optionalFieldOf("process", PolymerizerProcess.UNKNOWN).forGetter(NeutronPolymerizerRecipe::getProcess)
            ).apply(i, (written, process) -> new NeutronPolymerizerRecipe(kind, written, process))),
            kind -> ItemRecipeKind.stream(StreamCodec.ofMember(PolymerizerProcess::write, PolymerizerProcess::read),
                (written, process) -> new NeutronPolymerizerRecipe(kind, written, process), NeutronPolymerizerRecipe::getProcess));
    }

    /** What the step does physically; {@link PolymerizerProcess#UNKNOWN} when the recipe does not say. */
    public PolymerizerProcess getProcess() { return process; }
}
