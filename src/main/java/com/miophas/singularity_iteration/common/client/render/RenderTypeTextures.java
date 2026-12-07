// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.render;

import java.util.Optional;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;

/**
 * The texture of a render type, read from its render setup through the mod's access transformer.
 * The holo projector draws any projected gear (vanilla armour,
 * the suits, armour of other mods with their own render types) again with that texture in its hologram render types.
 */
public final class RenderTypeTextures {
    private RenderTypeTextures() {}

    /** The primary texture bound to the render type. */
    public static Optional<Identifier> of(RenderType type) {
        var binding = type.state.textures.get("Sampler0");
        return binding == null ? Optional.empty() : Optional.of(binding.location());
    }

    /** True for the enchantment glint types (their texture is the glint, not the gear). */
    public static boolean isGlint(Identifier texture) {
        return texture.getPath().contains("enchanted_glint");
    }
}
