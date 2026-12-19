package com.miophas.singularity_iteration.common.service.registry;

import com.google.common.base.Suppliers;
import com.miophas.singularity_iteration.core.api.registry.IMioIcifRegistries;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * mio_icif 注册表 API 实现：方块、物品和流体各一份按 ID 排序的只读目录，第一次查询时建立（那时注册已经完成）。
 *
 * <p>0.1.11.423：分类改成按真实 ID 写的规则表（{@link #BLOCK_RULES}、{@link #ITEM_RULES}），从上到下第一条命中的算数，
 * 所以每个方块和物品正好属于一类，没有命中的归 {@code OTHER}。之前分类是拿一个词去比 ID 的开头，
 * 而 ID 带文件夹（{@code normal/item_circuit}），14 类物品里有 9 类、10 类方块里有 4 类永远是空的。
 */
public class MioIcifRegistriesImpl implements IMioIcifRegistries {

    private static final Logger LOGGER = LoggerFactory.getLogger(MioIcifRegistriesImpl.class);
    private static final String MOD_ID = "mio_icif";

    private record Rule<C>(C category, Pattern ids) {
        static <C> Rule<C> of(C category, String regex) { return new Rule<>(category, Pattern.compile(regex)); }
    }

    private static final List<Rule<BlockCategory>> BLOCK_RULES = List.of(
        Rule.of(BlockCategory.CABLE, "wiring/(cable/.*|.*_cable)"),
        Rule.of(BlockCategory.STORAGE, "wiring/.*"),                       // 储能、变压器和它们的多方块部件
        Rule.of(BlockCategory.OTHER, "reactor/block_(reactor_nuke|ic_tnt)"),
        Rule.of(BlockCategory.GENERATOR, "(generator|hugenerator|kugenerator|reactor|fusion)/.*"),
        Rule.of(BlockCategory.BUILDING, "producer/block_machine_hull_.*"),
        Rule.of(BlockCategory.MACHINE, "(producer|produce|oilrig|energy_converter|checker)/.*"),
        Rule.of(BlockCategory.FLUID, "pipe/.*|build/.*_tank"),
        Rule.of(BlockCategory.BUILDING, "build/.*|block_(fence_iron|electric_light)|stripped_rubber_wood"),
        Rule.of(BlockCategory.CROP, "crop/.*|block_(have_)?rub_.*"),       // 作物和橡胶树
        Rule.of(BlockCategory.ORE, "block_ore_.*"),
        Rule.of(BlockCategory.RESOURCE, "block_.*"),
        Rule.of(BlockCategory.OTHER, "environment/.*"),
        Rule.of(BlockCategory.FLUID, "[^/]+"));                            // 流体方块的 ID 就是流体名

    private static final List<Rule<ItemCategory>> ITEM_RULES = List.of(
        Rule.of(ItemCategory.UPGRADE, "(upgrade|module)/.*|normal/item_(tool_mfsu_upgrade_kit|trade_box_upgrade)"),
        Rule.of(ItemCategory.ARMOR, "armor/.*|normal/item_(solar_helmet|static_boots)"),
        Rule.of(ItemCategory.REACTOR, "reactor/.*"),
        Rule.of(ItemCategory.FLUID_CONTAINER, "cell/.*|[^/]+_bucket|normal/item_(empty_)?fuel_can"),
        Rule.of(ItemCategory.BATTERY, "normal/item_(.*bat_lev0|.*_battery|su_bat|.*crystal.*)"),
        Rule.of(ItemCategory.CIRCUIT, "normal/item_(adv|super_|living_)?circuit"),
        Rule.of(ItemCategory.SEED, "crop/.*_seed|normal/item_crop_seed"),
        Rule.of(ItemCategory.FOOD, "normal/item_(tin_filled_can|ale|beer|rum|brew|dragonblood|youngster|coffee_\\d|red_mug)"),
        Rule.of(ItemCategory.COMPONENT, "item_tool_power_unit(_small)?|rotors/.*|normal/item_(steam_turbin.*|field_generator|lens|diamond_lens)"
            + "|resource/item_.*(casing|shaft|blade|coil|motor|heatconductor|boiler|drill_bit|_core|coal_fabre|coal_mesh|crystal_memory(_raw)?)"),
        Rule.of(ItemCategory.TOOL, "item_tool_.*|item_electric_.*|item_.*_lathing_tool|item_geomagnetic_detector|build/item_.*"
            + "|normal/item_(toolbox.*|crop_analyzer|weeding_trowel|remote|armory_remote|freq|debug)"),
        Rule.of(ItemCategory.INGOT, "resource/item_(ingot_.*|.*_ingot)"),
        Rule.of(ItemCategory.DUST, "resource/item_.*_dust(_small)?"),
        Rule.of(ItemCategory.PLATE, "resource/item_.*(_|dense)plate"));

    /** 一个注册表里本模组的全部内容。 */
    private record Catalog<T, C extends Enum<C>>(Map<ResourceLocation, T> byId, NavigableMap<String, T> byPath, Map<C, List<T>> byCategory) {
        static <T, C extends Enum<C>> Catalog<T, C> read(Registry<T> registry, Class<C> categories, List<Rule<C>> rules, C other) {
            Map<ResourceLocation, T> byId = registry.entrySet().stream()
                .filter(entry -> entry.getKey().location().getNamespace().equals(MOD_ID))
                .collect(Collectors.toUnmodifiableMap(entry -> entry.getKey().location(), Map.Entry::getValue));
            NavigableMap<String, T> byPath = new TreeMap<>();
            byId.forEach((id, entry) -> byPath.put(id.getPath(), entry));
            Map<C, List<T>> byCategory = new EnumMap<>(categories);
            byCategory.putAll(byPath.entrySet().stream().collect(Collectors.groupingBy(entry -> rules.stream()
                .filter(rule -> rule.ids().matcher(entry.getKey()).matches()).findFirst().map(Rule::category).orElse(other),
                Collectors.mapping(Map.Entry::getValue, Collectors.toUnmodifiableList()))));
            return new Catalog<>(byId, byPath, byCategory);
        }

        Collection<T> withPrefix(@Nullable String prefix) {
            if (prefix == null) return List.of();
            return List.copyOf(byPath.subMap(prefix, true, prefix + Character.MAX_VALUE, false).values());
        }

        Collection<T> in(@Nullable C category) {
            return category == null ? List.of() : byCategory.getOrDefault(category, List.of());
        }

        Collection<T> containing(@Nullable String keyword) {
            if (keyword == null || keyword.isEmpty()) return List.of();
            String wanted = keyword.toLowerCase(Locale.ROOT);
            return byPath.entrySet().stream().filter(entry -> entry.getKey().contains(wanted)).map(Map.Entry::getValue).toList();
        }
    }

    private final Supplier<Catalog<Block, BlockCategory>> blocks = Suppliers.memoize(() ->
        Catalog.read(BuiltInRegistries.BLOCK, BlockCategory.class, BLOCK_RULES, BlockCategory.OTHER));
    private final Supplier<Catalog<Item, ItemCategory>> items = Suppliers.memoize(() ->
        Catalog.read(BuiltInRegistries.ITEM, ItemCategory.class, ITEM_RULES, ItemCategory.OTHER));
    private final Supplier<Catalog<Fluid, BlockCategory>> fluids = Suppliers.memoize(() ->
        Catalog.read(BuiltInRegistries.FLUID, BlockCategory.class, List.of(), BlockCategory.FLUID));

    /** 本模组里叫 {@code id} 的那一个；没有、为空或写法不合法时是 null。 */
    private static <T> @Nullable T find(Registry<T> registry, @Nullable String id) {
        return id == null || id.isEmpty() ? null : find(registry, ResourceLocation.tryBuild(MOD_ID, id));
    }

    private static <T> @Nullable T find(Registry<T> registry, @Nullable ResourceLocation id) {
        return id == null ? null : registry.getOptional(id).orElse(null);   // 带默认值的注册表对没有的 ID 会给空气
    }

    // ========== 方块 ==========

    @Override public @Nullable Block getBlock(String id) { return find(BuiltInRegistries.BLOCK, id); }
    @Override public @Nullable Block getBlock(ResourceLocation id) { return find(BuiltInRegistries.BLOCK, id); }
    @Override public boolean hasBlock(String id) { return getBlock(id) != null; }
    @Override public boolean hasBlock(ResourceLocation id) { return getBlock(id) != null; }
    @Override public Collection<Block> getBlocksByPrefix(String prefix) { return blocks.get().withPrefix(prefix); }
    @Override public Collection<Block> getBlocksByCategory(BlockCategory category) { return blocks.get().in(category); }
    @Override public Map<ResourceLocation, Block> getAllBlocks() { return blocks.get().byId(); }
    @Override public Collection<String> getAllBlockIds() { return List.copyOf(blocks.get().byPath().keySet()); }
    @Override public Collection<Block> searchBlocks(String keyword) { return blocks.get().containing(keyword); }

    @Override public @Nullable BlockEntityType<?> getBlockEntityType(String id) { return find(BuiltInRegistries.BLOCK_ENTITY_TYPE, id); }
    @Override public @Nullable BlockEntityType<?> getBlockEntityType(ResourceLocation id) { return find(BuiltInRegistries.BLOCK_ENTITY_TYPE, id); }

    // ========== 物品 ==========

    @Override public @Nullable Item getItem(String id) { return find(BuiltInRegistries.ITEM, id); }
    @Override public @Nullable Item getItem(ResourceLocation id) { return find(BuiltInRegistries.ITEM, id); }
    @Override public boolean hasItem(String id) { return getItem(id) != null; }
    @Override public boolean hasItem(ResourceLocation id) { return getItem(id) != null; }
    @Override public Collection<Item> getItemsByPrefix(String prefix) { return items.get().withPrefix(prefix); }
    @Override public Collection<Item> getItemsByCategory(ItemCategory category) { return items.get().in(category); }
    @Override public Map<ResourceLocation, Item> getAllItems() { return items.get().byId(); }
    @Override public Collection<String> getAllItemIds() { return List.copyOf(items.get().byPath().keySet()); }
    @Override public Collection<Item> searchItems(String keyword) { return items.get().containing(keyword); }

    @Override
    public ItemStack getItemStack(String id, int count) {
        if (count <= 0) return ItemStack.EMPTY;
        Item item = getItem(id);
        if (item == null) LOGGER.warn("Item not found: {}", id);
        return item == null ? ItemStack.EMPTY : new ItemStack(item, count);
    }

    // ========== 流体 ==========

    @Override public @Nullable Fluid getFluid(String id) { return find(BuiltInRegistries.FLUID, id); }
    @Override public @Nullable Fluid getFluid(ResourceLocation id) { return find(BuiltInRegistries.FLUID, id); }
    @Override public Map<ResourceLocation, Fluid> getAllFluids() { return fluids.get().byId(); }
    @Override public Collection<String> getAllFluidIds() { return List.copyOf(fluids.get().byPath().keySet()); }
}
