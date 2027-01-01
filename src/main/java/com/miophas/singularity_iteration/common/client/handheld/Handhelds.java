// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.handheld;

import com.google.gson.JsonParser;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.advent.hand.Rig;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import java.io.Reader;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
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
 * 0.1.11.464: which items are things in the hand ({@link Rig}), and where the game draws them as such. The picture in the inventory stays
 * as it is: only the model that the game takes for a hand, the ground or a frame is another one. Nothing changes in the item, in its
 * model file or in a resource pack that gives it another picture. Without the setting, or when a pack breaks the file, the old model is
 * drawn with the old way to hold it.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class Handhelds {
    private Handhelds() {}

    /** The last part of the item id; the files are {@code handheld/<name>.json} and {@code textures/item/handheld/<name>.png}. */
    public static final Set<String> NAMES = Set.of(
        // by hand
        "item_tool_bronze_pickaxe", "item_tool_bronze_axe", "item_tool_bronze_shovel", "item_tool_bronze_hoe", "item_tool_bronze_sword", "item_tool_hammer", "item_tool_cutter",
        "item_tool_wrench", "item_tool_wooden_treetap", "item_weeding_trowel", "item_painter", "item_cf_sprayer", "item_toolbox", "item_toolbox_x", "item_contain_ment_box",
        // by motor
        "item_tool_iron_driller", "item_tool_diamond_driller", "item_tool_iridium_driller", "item_tool_iron_chainsaw", "item_tool_iron_hoe", "item_tool_wrench_elc", "item_tool_treetap_elc",
        "item_electric_fishing_rod", "item_electric_lighter", "item_obscurator", "item_tool_power_unit", "item_tool_power_unit_small",
        // to strike with and behind
        "item_tool_nanosaber", "item_tool_quantum_sword", "item_tool_steel_shield",
        // to shoot with
        "item_tool_laser_miner", "item_tool_electric_rifle", "item_tool_advanced_electric_rifle", "item_tool_tactical_laser_rifle", "item_tool_electric_plasma_gun", "item_tool_tachyon_disruptor",
        "item_tool_plasma_launcher", "item_tool_plasma_air_cannon", "item_tool_rocket_launcher", "item_tool_nano_bow", "item_rocket", "item_dynamite", "item_sticky_dynamite",
        // to measure with
        "item_tool_meter", "item_tool_area_scanner", "item_tool_windmeter", "item_geomagnetic_detector", "item_tool_od_scanner", "item_tool_ov_scanner", "item_crop_analyzer",
        "item_electric_wireless_manager", "item_tesu_connector", "item_electric_nutrition_supply", "item_electric_first_aid_life_support", "item_electric_force_field_generator",
        // what carries an order or a record
        "item_freq", "item_remote", "item_armory_remote", "item_portable_futures_trader", "item_settings_card", "item_reactor_config_card", "item_id_card", "item_reactor_blackbox",
        "item_intelligence", "item_modify");

    private static final Map<String, Optional<Rig>> RIGS = ClientState.perReload(new HashMap<>());

    /** The name of the thing an item is, or null. One roller serves all the colours. */
    @Nullable
    public static String name(ResourceLocation id) {
        if (!Singularity_Iteration.MOD_ID.equals(id.getNamespace())) return null;
        String name = id.getPath().substring(id.getPath().lastIndexOf('/') + 1);
        if (name.startsWith("item_painter")) name = "item_painter";
        return NAMES.contains(name) ? name : null;
    }

    /** Made once, when the items are registered; it never changes. */
    private static final class Items {
        static final Map<Item, String> ALL = make();

        private static Map<Item, String> make() {
            Map<Item, String> all = new IdentityHashMap<>();
            for (Item item : BuiltInRegistries.ITEM) {
                String name = name(BuiltInRegistries.ITEM.getKey(item));
                if (name != null) all.put(item, name);
            }
            return Collections.unmodifiableMap(all);
        }
    }

    public static Set<Item> all() { return Items.ALL.keySet(); }

    public static boolean wanted() { return FcsClientConfig.handheldModels(); }

    /** What is drawn for {@code stack} in a hand; null: as the game draws it. */
    @Nullable
    public static Rig rig(ItemStack stack) {
        if (stack.isEmpty() || !wanted()) return null;
        String name = Items.ALL.get(stack.getItem());
        return name == null ? null : rig(name);
    }

    @Nullable
    private static Rig rig(String name) { return RIGS.computeIfAbsent(name, Handhelds::load).orElse(null); }

    private static Optional<Rig> load(String name) {
        ResourceLocation file = ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "handheld/" + name + ".json");
        try (Reader in = Minecraft.getInstance().getResourceManager().openAsReader(file)) {
            return Optional.of(new Rig(name, JsonParser.parseReader(in).getAsJsonObject()));
        } catch (Exception e) {
            Singularity_Iteration.LOGGER.error("Thing in the hand {} cannot be read; its old model is used", file, e);
            return Optional.empty();
        }
    }

    // ---------------------------------------------------------------------------------------------- the model of the item
    @SubscribeEvent
    static void modifyBakingResult(ModelEvent.ModifyBakingResult event) {
        var models = event.getModels();
        for (Item item : BuiltInRegistries.ITEM) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
            String name = name(id);
            if (name == null) continue;
            models.computeIfPresent(ModelResourceLocation.inventory(id), (k, flat) -> flat instanceof Model ? flat : new Model(flat, name));
        }
    }

    /** The model of the item as it was; in a hand, on the ground and in a frame it hands over to {@link HandheldRenderer}. */
    public static final class Model extends BakedModelWrapper<BakedModel> {
        private final String name;
        private final ItemOverrides overrides;
        /** What the game draws by calling the renderer of the item. */
        private final BakedModel inHand;

        private Model(BakedModel flat, String name) {
            super(flat);
            this.name = name;
            inHand = new BakedModelWrapper<>(flat) {
                @Override public boolean isCustomRenderer() { return true; }
            };
            overrides = new ItemOverrides() {
                private final Map<BakedModel, Model> others = new ConcurrentHashMap<>();

                @Override
                public BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity entity, int seed) {
                    BakedModel other = originalModel.getOverrides().resolve(originalModel, stack, level, entity, seed);
                    return other == null ? null : other == originalModel ? Model.this : others.computeIfAbsent(other, m -> new Model(m, name));
                }
            };
        }

        @Override public ItemOverrides getOverrides() { return overrides; }

        @Override
        public BakedModel applyTransform(ItemDisplayContext context, PoseStack pose, boolean left) {
            return context == ItemDisplayContext.GUI || !wanted() || rig(name) == null ? super.applyTransform(context, pose, left) : inHand;
        }

        /** What it is in the hand now; null: the old model. */
        @Nullable
        public Rig rig() { return wanted() ? Handhelds.rig(name) : null; }

        private static Rig rig(String name) { return Handhelds.rig(name); }
    }
}
