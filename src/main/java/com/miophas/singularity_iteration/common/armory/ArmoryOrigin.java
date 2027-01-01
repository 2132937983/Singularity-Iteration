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

    /** The place of {@code stack}, which is at {@code piece} now, in the Armory at {@code of}; null: it is not from there. */
    @Nullable
    public HomeLedger.Home home(@Nullable GlobalPos of, ArmoryPiece piece, ItemStack stack) {
        return of == null || stack.isEmpty() || armory.isEmpty() || !armory.get().equals(of) ? null : homes.find(piece.ordinal(), id(stack), HomeTag.of(stack));
    }

    /** {@code stack} of suit {@code set} is at {@code piece} now. It gets a number of its own (0.1.11.469, KINESIS: {@link HomeTag}). */
    ArmoryOrigin came(ArmoryPiece piece, int set, ItemStack stack) { return with(homes.came(piece.ordinal(), set, id(stack), HomeTag.put(stack))); }

    /** {@code stack} went home, or to somebody else. */
    ArmoryOrigin gone(ArmoryPiece piece, ItemStack stack) { return stack.isEmpty() ? this : with(homes.gone(piece.ordinal(), id(stack), HomeTag.of(stack))); }

    /** 0.1.11.469 (KINESIS): there was no room for it at home: it stays with the player and keeps its place. */
    ArmoryOrigin kept(HomeLedger.Home home) { return with(homes.came(home.piece(), home.set(), home.item(), home.number())); }

    private ArmoryOrigin with(HomeLedger next) { return next == homes ? this : new ArmoryOrigin(projector, armory, next); }

    private static String id(ItemStack stack) { return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(); }
}
