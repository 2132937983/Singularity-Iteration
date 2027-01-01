// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.machine.rig.Goods;
import com.miophas.singularity_iteration.common.client.machine.rig.RigMesh;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.456: how any item or fluid looks in the window of a machine. The colours are taken from its own picture, the shape from what it
 * is; no item is named here, so those of other mods need nothing. Each is worked out once, when it is first seen.
 */
final class GoodsLooks {
    private GoodsLooks() {}

    private static final Map<Item, Goods.Look> ITEMS = ClientState.perReload(new IdentityHashMap<>());
    private static final Map<Fluid, Goods.Look> FLUIDS = ClientState.perReload(new IdentityHashMap<>());
    private static final ModelResourceLocation SHAPES = ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "block/works/goods"));
    private static RigMesh[][] shapes;
    static { ClientState.onReload(() -> shapes = null); }

    @EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    static final class Registration {
        private Registration() {}

        @SubscribeEvent
        static void models(ModelEvent.RegisterAdditional event) { event.register(SHAPES); }
    }

    /** The shape of the goods, one mesh for each tone; null where the shape has nothing in it. */
    static RigMesh[] shape(Goods.Form form) {
        if (shapes == null) {
            RigMesh[][] all = new RigMesh[Goods.Form.values().length][Goods.TONES];
            if (Minecraft.getInstance().getModelManager().getModel(SHAPES) instanceof MachineModel.Baked model)
                for (int i = 0; i < model.meshes.length; i++)
                    for (Goods.Form f : Goods.Form.values())
                        for (int tone = 0; tone < Goods.TONES; tone++)   // lump_0; a resource pack may have written anything
                            if (model.rig.parts().get(i).name().equals(f.name().toLowerCase(Locale.ROOT) + '_' + tone)) all[f.ordinal()][tone] = model.meshes[i];
            shapes = all;
        }
        return shapes[form.ordinal()];
    }

    @Nullable
    static Goods.Look of(@Nullable Item item) { return item == null || item == Items.AIR ? null : ITEMS.computeIfAbsent(item, GoodsLooks::look); }

    @Nullable
    static Goods.Look of(@Nullable Fluid fluid) { return fluid == null ? null : FLUIDS.computeIfAbsent(fluid, GoodsLooks::look); }

    private static Goods.Look look(Item item) {
        try {
            ItemStack stack = new ItemStack(item);
            Minecraft mc = Minecraft.getInstance();
            BakedModel model = mc.getItemRenderer().getModel(stack, null, null, 0);
            IntArrayList pixels = new IntArrayList();
            Set<TextureAtlasSprite> seen = new HashSet<>();
            if (!model.isCustomRenderer()) {
                RandomSource random = RandomSource.create(42);
                for (int i = 0; i <= 6; i++)
                    for (BakedQuad quad : model.getQuads(null, i == 6 ? null : Direction.from3DDataValue(i), random))
                        if (seen.add(quad.getSprite())) add(quad.getSprite(), quad.isTinted() ? mc.getItemColors().getColor(stack, quad.getTintIndex()) : -1, pixels);
            }
            if (pixels.isEmpty()) add(model.getParticleIcon(), -1, pixels);
            return new Goods.Look(form(stack, model.isGui3d()), Goods.tones(pixels.toIntArray()), stack.has(DataComponents.FOOD), 0);
        } catch (RuntimeException broken) {
            return Goods.UNKNOWN;   // a model of another mod that cannot be asked like this
        }
    }

    private static Goods.Look look(Fluid fluid) {
        try {
            var client = IClientFluidTypeExtensions.of(fluid);
            IntArrayList pixels = new IntArrayList();
            add(Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(client.getStillTexture()), client.getTintColor(), pixels);
            return new Goods.Look(Goods.Form.CUBE, Goods.tones(pixels.toIntArray()), false, Math.min(1, fluid.getFluidType().getLightLevel() / 15f));
        } catch (RuntimeException broken) {
            return Goods.UNKNOWN;
        }
    }

    /** The pixels of the first picture that are not transparent, in the tint of the item. */
    private static void add(TextureAtlasSprite sprite, int tint, IntArrayList into) {
        for (int y = 0, h = sprite.contents().height(); y < h; y++)
            for (int x = 0, w = sprite.contents().width(); x < w; x++) {
                int c = sprite.getPixelRGBA(0, x, y);   // it is ABGR
                if (c >>> 24 <= 120) continue;
                int r = (c & 255) * (tint >> 16 & 255) / 255, g = (c >> 8 & 255) * (tint >> 8 & 255) / 255, b = (c >> 16 & 255) * (tint & 255) / 255;
                into.add(r << 16 | g << 8 | b);
            }
    }

    private static Goods.Form form(ItemStack stack, boolean solid) {
        if (stack.is(ItemTags.LOGS)) return Goods.Form.LOG;
        if (solid && stack.getItem() instanceof BlockItem item) return item.getBlock() instanceof FallingBlock ? Goods.Form.HEAP : Goods.Form.CUBE;
        if (stack.has(DataComponents.FOOD)) return Goods.Form.SLAB;
        // Not every mod gives its things the common tags: then the name says it.
        String name = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        if (stack.is(Tags.Items.INGOTS) || stack.is(Tags.Items.BRICKS) || name.contains("ingot")) return Goods.Form.BAR;
        if (stack.is(Tags.Items.DUSTS) || name.contains("dust") || name.contains("powder") || name.contains("crushed")) return Goods.Form.HEAP;
        if (name.contains("plate") || name.contains("sheet") || name.contains("casing")) return Goods.Form.SHEET;
        if (stack.is(Tags.Items.RODS) || name.endsWith("rod") || name.contains("cable") || name.contains("wire")) return Goods.Form.ROD;
        return Goods.Form.LUMP;
    }
}
