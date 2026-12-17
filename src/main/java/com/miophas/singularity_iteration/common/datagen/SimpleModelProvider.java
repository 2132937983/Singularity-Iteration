package com.miophas.singularity_iteration.common.datagen;

import com.google.gson.JsonObject;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

/**
 * 0.1.11.382: the item models and block states that follow from the files beside them. A hand-written file in
 * {@code src/main/resources} always wins; a block or item that has none and fits no rule stops the run with its name.
 *
 * <ul>
 *   <li>Item: {@code models/block/<id>} when it is a block that has that model, else the flat {@code textures/item/<id>}.
 *       Tools held by the handle, cables shown flat and the like keep a file of their own.</li>
 *   <li>Block without properties, and fluids: {@code models/block/<id>}.</li>
 *   <li>Block with {@code facing}: the model looks north and is turned, up and down included when the property has them.</li>
 *   <li>Block with {@code lit} or {@code active} too: one model {@code <id>_on}, {@code <id>_active} or {@code <id>_lit}
 *       for the working state. Without one it needs a hand-written file, so a forgotten model does not go unseen.</li>
 * </ul>
 */
final class SimpleModelProvider implements DataProvider {
    private static final Set<String> KNOWN = Set.of("facing", "lit", "active", "waterlogged");
    private static final List<String> ON = List.of("_on", "_active", "_lit");

    private final PackOutput.PathProvider itemModels;
    private final PackOutput.PathProvider blockStates;
    private final ExistingFileHelper existing;

    SimpleModelProvider(PackOutput output, ExistingFileHelper existing) {
        itemModels = output.createPathProvider(PackOutput.Target.RESOURCE_PACK, "models/item");
        blockStates = output.createPathProvider(PackOutput.Target.RESOURCE_PACK, "blockstates");
        this.existing = existing;
    }

    @Override
    public String getName() {
        return "SI simple models";
    }

    @Override
    public CompletableFuture<?> run(CachedOutput cache) {
        List<CompletableFuture<?>> writes = new ArrayList<>();
        Set<String> wrong = new TreeSet<>();
        own(BuiltInRegistries.ITEM).forEach((id, item) -> {
            if (exists(id, "models/item", ".json")) return;
            JsonObject model = itemModel(id, item);
            if (model == null) wrong.add("item " + id + ": no models/item, models/block or textures/item file");
            else writes.add(DataProvider.saveStable(cache, model, itemModels.json(id)));
        });
        own(BuiltInRegistries.BLOCK).forEach((id, block) -> {
            if (exists(id, "blockstates", ".json")) return;
            JsonObject variants = variants(id, block);
            if (variants == null) {
                wrong.add("block " + id + " " + names(block) + ": write its blockstates file, or the models the rules look for");
                return;
            }
            JsonObject states = new JsonObject();
            states.add("variants", variants);
            writes.add(DataProvider.saveStable(cache, states, blockStates.json(id)));
        });
        if (!wrong.isEmpty()) throw new IllegalStateException(wrong.size() + " without a model:\n" + String.join("\n", wrong));
        return CompletableFuture.allOf(writes.toArray(CompletableFuture[]::new));
    }

    private JsonObject itemModel(ResourceLocation id, Item item) {
        JsonObject model = new JsonObject();
        if (item instanceof BlockItem && blockModel(id)) {
            model.addProperty("parent", id.withPrefix("block/").toString());
        } else if (exists(id, "textures/item", ".png")) {
            model.addProperty("parent", "minecraft:item/generated");
            JsonObject textures = new JsonObject();
            textures.addProperty("layer0", id.withPrefix("item/").toString());
            model.add("textures", textures);
        } else {
            return null;
        }
        return model;
    }

    /** The variants of a block the rules cover, or null. */
    private JsonObject variants(ResourceLocation id, Block block) {
        if (!blockModel(id)) return null;
        JsonObject variants = new JsonObject();
        Set<String> names = names(block);
        if (names.isEmpty() || block instanceof LiquidBlock) {
            variants.add("", variant(id, null));
            return variants;
        }
        if (!KNOWN.containsAll(names) || names.contains("lit") && names.contains("active")) return null;
        String power = names.contains("lit") ? "lit" : names.contains("active") ? "active" : null;
        List<ResourceLocation> on = ON.stream().map(id::withSuffix).filter(this::blockModel).toList();
        if (power != null && on.size() != 1) return null;
        List<Direction> facings = new ArrayList<>();
        Property<?> facing = block.getStateDefinition().getProperty("facing");
        if (facing == null) facings.add(null);
        else facing.getPossibleValues().forEach(d -> facings.add((Direction) d));
        for (Direction d : facings) {
            String key = d == null ? "" : "facing=" + d.getSerializedName();
            if (power == null) {
                variants.add(key, variant(id, d));
            } else {
                String and = key.isEmpty() ? "" : key + ",";
                variants.add(and + power + "=false", variant(id, d));
                variants.add(and + power + "=true", variant(on.get(0), d));
            }
        }
        return variants;
    }

    private static JsonObject variant(ResourceLocation model, Direction facing) {
        JsonObject variant = new JsonObject();
        variant.addProperty("model", model.withPrefix("block/").toString());
        if (facing == Direction.DOWN) variant.addProperty("x", 90);
        else if (facing == Direction.UP) variant.addProperty("x", 270);
        else if (facing != null && facing != Direction.NORTH) variant.addProperty("y", ((int) facing.toYRot() + 180) % 360);
        return variant;
    }

    private static Set<String> names(Block block) {
        return block.getStateDefinition().getProperties().stream().map(Property::getName).collect(Collectors.toCollection(TreeSet::new));
    }

    private static <T> Map<ResourceLocation, T> own(Registry<T> registry) {
        Stream<ResourceLocation> ids = registry.keySet().stream().filter(id -> id.getNamespace().equals(Singularity_Iteration.MOD_ID));
        return ids.collect(Collectors.toMap(id -> id, registry::get));
    }

    private boolean blockModel(ResourceLocation id) {
        return exists(id, "models/block", ".json");
    }

    private boolean exists(ResourceLocation id, String folder, String suffix) {
        return existing.exists(id, PackType.CLIENT_RESOURCES, suffix, folder);
    }
}
