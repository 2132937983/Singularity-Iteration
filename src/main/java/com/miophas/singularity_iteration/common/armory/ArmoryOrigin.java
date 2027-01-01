// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Where the suit that a player wears came from (0.1.8.0, player data attachment
 * {@code mio_icif:armory_origin}). A summon from a holo projector sets it; the return action sends
 * the suit back to that projector and clears it. An empty value means "the paired Armory".
 * 0.1.11.466: for the Armory it also knows the place of each piece ({@link HomeLedger}).
 */
public record ArmoryOrigin(Optional<GlobalPos> projector, Optional<GlobalPos> armory, HomeLedger homes) {
    public static final ArmoryOrigin NONE = new ArmoryOrigin(Optional.empty(), Optional.empty(), HomeLedger.EMPTY);

    public static final Codec<ArmoryOrigin> CODEC = RecordCodecBuilder.create(i -> i.group(
        GlobalPos.CODEC.optionalFieldOf("projector").forGetter(ArmoryOrigin::projector),
        GlobalPos.CODEC.optionalFieldOf("armory").forGetter(ArmoryOrigin::armory),
        HomeLedger.CODEC.optionalFieldOf("homes", HomeLedger.EMPTY).forGetter(ArmoryOrigin::homes)
    ).apply(i, ArmoryOrigin::new));

    public static ArmoryOrigin of(GlobalPos projector) { return new ArmoryOrigin(Optional.of(projector), Optional.empty(), HomeLedger.EMPTY); }

    /** A suit of {@code from} is on its way: what came from the same Armory before is still known. */
    public ArmoryOrigin called(GlobalPos from) {
        return new ArmoryOrigin(Optional.empty(), Optional.of(from), armory.isPresent() && armory.get().equals(from) ? homes : HomeLedger.EMPTY);
    }

    /** The suit of the Armory at {@code of} that {@code stack} at {@code piece} belongs to, or -1. */
    public int home(@Nullable GlobalPos of, ArmoryPiece piece, ItemStack stack) {
        return of == null || armory.isEmpty() || !armory.get().equals(of) ? -1 : homes.of(piece.ordinal(), id(stack));
    }

    ArmoryOrigin came(ArmoryPiece piece, int set, ItemStack stack) { return new ArmoryOrigin(projector, armory, homes.came(piece.ordinal(), set, id(stack))); }

    ArmoryOrigin gone(ArmoryPiece piece, ItemStack stack) { return new ArmoryOrigin(projector, armory, homes.gone(piece.ordinal(), id(stack))); }

    private static String id(ItemStack stack) { return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(); }
}
