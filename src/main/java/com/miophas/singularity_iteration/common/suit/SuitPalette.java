// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.registry.mio_icif_data_components;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Colour palette of one suit piece (0.1.8.0, data component {@code mio_icif:suit_palette}).
 *
 * <p>{@code primary} tints the plates, {@code accent} is the colour of what gives light. Both
 * are opaque RGB values (0xRRGGBB). A piece without the component has the colours it was built with.
 *
 * <p>The nano suit unlocks the palette first. {@link #supports} lists the pieces.
 */
public record SuitPalette(int primary, int accent) {
    public static final Codec<SuitPalette> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.INT.fieldOf("primary").forGetter(SuitPalette::primary),
        Codec.INT.fieldOf("accent").forGetter(SuitPalette::accent)
    ).apply(i, SuitPalette::new));
    public static final StreamCodec<ByteBuf, SuitPalette> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.INT, SuitPalette::primary, ByteBufCodecs.INT, SuitPalette::accent, SuitPalette::new);

    public SuitPalette {
        primary &= 0xFFFFFF;
        accent &= 0xFFFFFF;
    }

    /** Presets of the palette editor: name key suffix, primary, accent. */
    public record Preset(String id, int primary, int accent) { }
    public static final List<Preset> PRESETS = List.of(
        new Preset("stealth", 0x3A3F46, 0x37E35A),
        new Preset("crimson", 0xC8323C, 0xFFD24A),
        new Preset("arctic", 0xE8F0FF, 0x3FD4FF),
        new Preset("cobalt", 0x2F5FD0, 0xE8F4FF),
        new Preset("desert", 0xC9A86A, 0xFF8A2A),
        new Preset("jungle", 0x4E6B3A, 0xC9F04A),
        new Preset("violet", 0x6C3FB0, 0xFF5AE8),
        new Preset("graphite", 0x5B6168, 0xFF3B30));

    /**
     * Items that accept a palette: the nano suit (0.1.8.0) and the quantum suit (0.1.10.30; the advanced and heavy quantum
     * chestplates are quantum chestplates with a frame core since 0.1.9.0, so they are included).
     */
    private static final List<ResourceLocation> SUPPORTED = List.of(
        id("armor/item_armor_nano_helmet"), id("armor/item_armor_nano_chestplate"),
        id("armor/item_armor_nano_leggings"), id("armor/item_armor_nano_boots"),
        id("armor/item_armor_quantum_helmet"), id("armor/item_armor_quantum_chestplate"),
        id("armor/item_armor_quantum_leggings"), id("armor/item_armor_quantum_boots"));

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("mio_icif", path); }

    /** True when the item accepts a palette. */
    public static boolean supports(ItemStack stack) {
        return !stack.isEmpty() && SUPPORTED.contains(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    /** The palette of a stack, or {@code null}. */
    @Nullable
    public static SuitPalette of(ItemStack stack) {
        if (stack.isEmpty()) return null;
        if (!PREVIEW.isEmpty()) {
            SuitPalette p = PREVIEW.get(stack);
            if (p != null) return p;
        }
        return stack.get(mio_icif_data_components.SUIT_PALETTE.get());
    }

    /**
     * 0.1.10.32: palettes shown instead of the stored ones while the Look page preview draws (keys: the worn stacks, by
     * identity). The client fills it right before the preview render and clears it right after; empty otherwise.
     */
    public static final Map<ItemStack, SuitPalette> PREVIEW = new IdentityHashMap<>();

    /** Sets or removes ({@code null}) the palette. Unsupported items are not changed. */
    public static void set(ItemStack stack, @Nullable SuitPalette palette) {
        if (!supports(stack)) return;
        var type = mio_icif_data_components.SUIT_PALETTE.get();
        if (palette == null) stack.remove(type); else stack.set(type, palette);
    }

    /** Tint of one armor layer in ARGB, 0 to skip the layer: the plates in the primary colour. 0.1.11.469: what gives light are faces of the suit, in the colour of their light. */
    public static int tint(ItemStack stack, int layerIndex) {
        SuitPalette palette = of(stack);
        return layerIndex != 0 ? 0 : palette == null ? 0xFFFFFFFF : 0xFF000000 | palette.primary;
    }
}
