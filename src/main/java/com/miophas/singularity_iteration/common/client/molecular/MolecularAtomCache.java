// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.molecular;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * 0.1.11.213 (MT1 X1): the atoms of each item, read once from the texture of the item's model (its particle sprite: the
 * item icon for flat items, a face texture for blocks). Cleared on a resource reload.
 */
public final class MolecularAtomCache {
    private MolecularAtomCache() {}

    private static final Map<Identifier, List<MolecularAtoms.Atom>> CACHE = new HashMap<>();
    /** 0.1.11.298: by the stack itself (kept as long as the machine shows it), so a frame does not look up the model. */
    private static final Map<ItemStack, List<MolecularAtoms.Atom>> STACKS = new java.util.WeakHashMap<>();
    /** 0.1.11.298: the "Fast" lists, so they are the same list each frame (and the shuffles made of them are kept). */
    private static final Map<List<MolecularAtoms.Atom>, List<MolecularAtoms.Atom>> THIN = new java.util.IdentityHashMap<>();

    public static synchronized void invalidate() {
        CACHE.clear();
        STACKS.clear();
        THIN.clear();
    }

    /** {@link MolecularAtoms#thin} of a list from here, made once. */
    public static synchronized List<MolecularAtoms.Atom> thin(List<MolecularAtoms.Atom> atoms, int minimum) {
        if (THIN.size() > 256) THIN.clear();
        return THIN.computeIfAbsent(atoms, a -> MolecularAtoms.thin(a, minimum));
    }

    public static synchronized List<MolecularAtoms.Atom> of(ItemStack stack, Level level) {
        if (stack.isEmpty()) return List.of();
        List<MolecularAtoms.Atom> known = STACKS.get(stack);
        if (known != null) return known;
        List<MolecularAtoms.Atom> atoms = lookUp(stack, level);
        STACKS.put(stack, atoms);
        return atoms;
    }

    private static List<MolecularAtoms.Atom> lookUp(ItemStack stack, Level level) {
        Identifier sprite;
        try {
            var renderState = new net.minecraft.client.renderer.item.ItemStackRenderState();
            Minecraft.getInstance().getItemModelResolver().updateForTopItem(renderState, stack, net.minecraft.world.item.ItemDisplayContext.GUI, level, null, 0);
            var particle = renderState.pickParticleMaterial(net.minecraft.util.RandomSource.create(0));
            if (particle == null) return MolecularAtoms.fallback();
            sprite = particle.sprite().contents().name();
        } catch (RuntimeException ex) {
            return MolecularAtoms.fallback();
        }
        return CACHE.computeIfAbsent(sprite, MolecularAtomCache::load);
    }

    private static List<MolecularAtoms.Atom> load(Identifier sprite) {
        Identifier file = Identifier.fromNamespaceAndPath(sprite.getNamespace(), "textures/" + sprite.getPath() + ".png");
        var resource = Minecraft.getInstance().getResourceManager().getResource(file);
        if (resource.isEmpty()) return MolecularAtoms.fallback();
        try (InputStream in = resource.get().open(); NativeImage image = NativeImage.read(in)) {
            int w = image.getWidth(), h = image.getHeight();
            int[] argb = new int[w * h];
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    argb[y * w + x] = image.getPixel(x, y);
                }
            }
            List<MolecularAtoms.Atom> atoms = MolecularAtoms.sample(argb, w, h);
            return atoms.isEmpty() ? MolecularAtoms.fallback() : List.copyOf(atoms);
        } catch (Exception ex) {
            Singularity_Iteration.LOGGER.warn("Cannot read {} for the molecular transformer", file, ex);
            return MolecularAtoms.fallback();
        }
    }
}
