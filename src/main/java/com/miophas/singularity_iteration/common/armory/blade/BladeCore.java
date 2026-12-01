// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory.blade;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * 0.1.11.233 (SlashBlade collab B1): what a collab blade carries, as an item data component (persistent and synced, so the
 * HUD reads it off the held stack). {@code kind} is the {@link CollabBlade#id}. 0.1.11.238 (R0): EU is the only resource;
 * a blade saved by 0.1.11.233 to 0.1.11.237 keeps its EU, and its heat or mass is left out when it loads.
 */
public record BladeCore(String kind, long eu) {
    public static final Codec<BladeCore> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.STRING.fieldOf("kind").forGetter(BladeCore::kind),
        Codec.LONG.optionalFieldOf("eu", 0L).forGetter(BladeCore::eu)
    ).apply(i, BladeCore::new));

    public static final StreamCodec<ByteBuf, BladeCore> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.STRING_UTF8, BladeCore::kind,
        ByteBufCodecs.VAR_LONG, BladeCore::eu,
        BladeCore::new);

    public static BladeCore fresh(CollabBlade kind) {
        return new BladeCore(kind.id, 0);
    }

    public BladeCore withEu(long value) { return new BladeCore(kind, value); }
}
