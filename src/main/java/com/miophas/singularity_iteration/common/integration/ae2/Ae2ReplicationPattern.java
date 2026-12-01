// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.integration.ae2;

import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.IPatternDetailsDecoder;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.item.resource.ReplicationPatternItem;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_resources;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.263: a pattern of a Replicator for AE2: UU-matter in, the item out. Equal patterns of several Replicators are the same
 * pattern, so AE2 shares a job among them. Only loaded with AE2.
 */
final class Ae2ReplicationPattern implements IPatternDetails {
    private final AEItemKey definition;
    private final ReplicationPatternItem.Pattern pattern;
    private final IInput[] inputs;
    private final List<GenericStack> outputs;

    private Ae2ReplicationPattern(AEItemKey definition, ReplicationPatternItem.Pattern pattern) {
        this.definition = definition;
        this.pattern = pattern;
        this.inputs = new IInput[]{new Input(pattern.mb())};
        this.outputs = List.of(new GenericStack(AEItemKey.of(pattern.item()), pattern.count()));
    }

    static AEFluidKey uu() { return AEFluidKey.of(mio_icif_fluids.UUMATTER.get()); }

    static @Nullable Ae2ReplicationPattern of(ReplicationPatternItem.Pattern pattern, HolderLookup.Provider registries) {
        AEItemKey key = AEItemKey.of(mio_icif_resources.REPLICATION_PATTERN.get().encode(pattern, registries));
        return key == null ? null : new Ae2ReplicationPattern(key, pattern);
    }

    ReplicationPatternItem.Pattern pattern() { return pattern; }

    @Override
    public AEItemKey getDefinition() { return definition; }

    @Override
    public IInput[] getInputs() { return inputs; }

    @Override
    public List<GenericStack> getOutputs() { return outputs; }

    /** Put into a pattern provider, it must not push UU-matter into whatever stands beside it. */
    @Override
    public boolean supportsPushInputsToExternalInventory() { return false; }

    @Override
    public boolean equals(Object other) { return other instanceof Ae2ReplicationPattern o && definition.equals(o.definition); }

    @Override
    public int hashCode() { return definition.hashCode(); }

    private record Input(long mb) implements IInput {
        @Override
        public GenericStack[] getPossibleInputs() { return new GenericStack[]{new GenericStack(uu(), 1)}; }

        @Override
        public long getMultiplier() { return mb; }

        @Override
        public boolean isValid(AEKey input, Level level) { return uu().equals(input); }

        @Override
        public @Nullable AEKey getRemainingKey(AEKey template) { return null; }
    }

    /** Reads the patterns of saved crafting jobs. */
    static final class Decoder implements IPatternDetailsDecoder {
        @Override
        public boolean isEncodedPattern(ItemStack stack) { return stack.getItem() instanceof ReplicationPatternItem; }

        @Override
        public @Nullable IPatternDetails decodePattern(AEItemKey what, Level level) {
            var pattern = what == null || level == null ? null : ReplicationPatternItem.decode(what.getReadOnlyStack(), level.registryAccess());
            return pattern == null ? null : new Ae2ReplicationPattern(what, pattern);
        }
    }
}
