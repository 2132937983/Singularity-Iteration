// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.handheld;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.armament.Issue;
import com.miophas.singularity_iteration.common.client.armament.Arms;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;

/**
 * 0.1.11.464: where the game draws the things in the hand ({@link Issue}) as such. The picture in the inventory stays as it is: only the model that the game takes for a hand, the ground
 * or a frame is another one. Nothing changes in the item, in its model file or in a resource pack that gives it another picture. Without the setting, or when a pack breaks the file, the
 * flat picture is drawn with the old way to hold it.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class Handhelds {
    private Handhelds() {}

    /** The items that are such a thing. */
    static List<Item> all() {
        List<Item> all = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) if (issued(BuiltInRegistries.ITEM.getKey(item))) all.add(item);
        return all;
    }

    private static boolean issued(ResourceLocation id) { return Singularity_Iteration.MOD_ID.equals(id.getNamespace()) && Issue.of(id.getPath()) != null; }

    @SubscribeEvent
    static void modifyBakingResult(ModelEvent.ModifyBakingResult event) {
        var models = event.getModels();
        for (Item item : all())
            models.computeIfPresent(ModelResourceLocation.inventory(BuiltInRegistries.ITEM.getKey(item)), (k, flat) -> flat instanceof Model ? flat : new Model(flat, item));
    }

    /** The model of the item as it was; in a hand, on the ground and in a frame it hands over to {@link HandheldRenderer}. */
    private static final class Model extends BakedModelWrapper<BakedModel> {
        private final Item item;
        private final ItemOverrides overrides;
        /** What the game draws by calling the renderer of the item. */
        private final BakedModel inHand;

        private Model(BakedModel flat, Item item) {
            super(flat);
            this.item = item;
            inHand = new BakedModelWrapper<>(flat) {
                @Override public boolean isCustomRenderer() { return true; }
            };
            overrides = new ItemOverrides() {
                private final Map<BakedModel, Model> others = new ConcurrentHashMap<>();

                @Override
                public BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity entity, int seed) {
                    BakedModel other = originalModel.getOverrides().resolve(originalModel, stack, level, entity, seed);
                    return other == null ? null : other == originalModel ? Model.this : others.computeIfAbsent(other, m -> new Model(m, item));
                }
            };
        }

        @Override public ItemOverrides getOverrides() { return overrides; }

        @Override
        public BakedModel applyTransform(ItemDisplayContext context, PoseStack pose, boolean left) {
            return context == ItemDisplayContext.GUI || Arms.thing(item) == null ? super.applyTransform(context, pose, left) : inHand;
        }
    }
}
