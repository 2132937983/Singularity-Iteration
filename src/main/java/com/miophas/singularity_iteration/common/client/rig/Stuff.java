// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.rig;

import com.miophas.singularity_iteration.common.client.state.ClientState;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** 0.1.11.455: the colour of a material: what tumbles in the picture of a mill is the colour of what lies in its slot. */
public final class Stuff {
    private Stuff() { }

    // by item, from its texture: the same in every world
    private static final Map<Item, Integer> COLOURS = ClientState.perReload(new HashMap<>());   // the colours of the resource packs

    /** The colour of a fluid in a sight glass, by its registry path; {@code none} for one the drawings do not know. */
    public static int fluid(String path, int none) {
        if (path.isEmpty()) return none;
        if (path.contains("lava")) return 0xFFE8641E;
        if (path.contains("steam")) return 0xFFD9E2E6;
        if (path.contains("diesel")) return 0xFFC9A227;
        if (path.contains("biogas")) return 0xFF7A9A3A;
        if (path.contains("biomass")) return 0xFF6B6B2C;
        if (path.contains("crude") || path.contains("oil")) return 0xFF4A382B;
        if (path.contains("hot_coolant")) return 0xFFC4542E;
        if (path.contains("coolant")) return 0xFF3E9A8A;
        if (path.contains("water")) return Rig.WATER;
        if (path.contains("hydrogen")) return 0xFFC8DCE8;
        if (path.contains("uu")) return 0xFFB04AC8;
        if (path.contains("air") || path.contains("oxygen")) return 0xFFB9D7E6;
        return none;
    }

    /** The mean colour of the item's texture (ARGB), {@code none} for an empty slot or an item without one. */
    public static int of(ItemStack stack, int none) {
        if (stack.isEmpty()) return none;
        Integer known = COLOURS.get(stack.getItem());
        if (known != null) return known;
        int colour = none;
        try {
            var sprite = Minecraft.getInstance().getItemRenderer().getModel(stack, null, null, 0).getParticleIcon();
            var image = sprite.contents().getOriginalImage();
            long r = 0, g = 0, b = 0, n = 0;
            for (int y = 0; y < sprite.contents().height(); y++) for (int x = 0; x < sprite.contents().width(); x++) {
                int abgr = image.getPixelRGBA(x, y);
                if (abgr >>> 24 < 128) continue;
                r += abgr & 255; g += abgr >> 8 & 255; b += abgr >> 16 & 255; n++;
            }
            if (n > 0) colour = 0xFF000000 | (int) (r / n) << 16 | (int) (g / n) << 8 | (int) (b / n);
        } catch (RuntimeException ignored) { }   // a model without a texture of its own
        if (COLOURS.size() > 512) COLOURS.clear();
        COLOURS.put(stack.getItem(), colour);
        return colour;
    }
}
