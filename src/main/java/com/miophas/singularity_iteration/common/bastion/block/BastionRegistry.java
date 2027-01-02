// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.block;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.armory.CradleBlock;
import com.miophas.singularity_iteration.common.bastion.build.Kit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** 0.1.11.470 (BASTION): what a base is built of: four plain blocks, and the modules of {@link Kit}, each under {@code bastion/<name>}. */
public final class BastionRegistry {
    private BastionRegistry() { }

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Singularity_Iteration.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(BuiltInRegistries.BLOCK_ENTITY_TYPE, Singularity_Iteration.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Singularity_Iteration.MOD_ID);
    /** All items in the order of the creative tab. */
    public static final List<DeferredItem<? extends Item>> ALL = new ArrayList<>();
    public static final Map<String, DeferredBlock<BastionModuleBlock>> MODULES = new LinkedHashMap<>();
    /** The walls of the shaft: one item, four pictures. */
    private static final String RIFLED = "wall_r";
    /** Where a suit hangs ({@link CradleBlock}). */
    public static final String CRADLE = "cradle", MAGAZINE = "magazine", DOCK = "dock";
    /** Where weapons and tools hang ({@link GearWallBlock}). */
    public static final String GEAR_WALL = "gear_wall";
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GearWallBlockEntity>> GEAR_WALL_ENTITY =
        BLOCK_ENTITIES.register("gear_wall", () -> BlockEntityType.Builder.of(GearWallBlockEntity::new, MODULES.get(GEAR_WALL).get()).build(null));

    /** Ways through a wall or a roof ({@link GateBlock}). */
    public static final String DOOR = "door", GATE = "gate", SKY = "sky";
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GateBlockEntity>> GATE_ENTITY =
        BLOCK_ENTITIES.register("gate", () -> BlockEntityType.Builder.of(GateBlockEntity::new, MODULES.get(DOOR).get(), MODULES.get(GATE).get(), MODULES.get(SKY).get()).build(null));

    /** Where a lift stops ({@link LiftBlock}), and its deck while it goes. */
    public static final String LANDING = "landing";
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LiftBlockEntity>> LANDING_ENTITY =
        BLOCK_ENTITIES.register("landing", () -> BlockEntityType.Builder.of(LiftBlockEntity::new, MODULES.get(LANDING).get()).build(null));
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(BuiltInRegistries.ENTITY_TYPE, Singularity_Iteration.MOD_ID);
    public static final DeferredHolder<EntityType<?>, EntityType<LiftEntity>> LIFT = ENTITIES.register("bastion_lift",
        () -> EntityType.Builder.<LiftEntity>of(LiftEntity::new, MobCategory.MISC).sized(4.4F, .5F).fireImmune().noSave().noSummon().clientTrackingRange(8).updateInterval(20).build("bastion_lift"));

    /** A plain sheet of a base: a block like any other, lit as the modules are. */
    private static final class SheetBlock extends Block { SheetBlock(Properties p) { super(p); } }

    public static boolean sheet(Block b) { return b instanceof SheetBlock; }

    private static Block.Properties metal() { return Block.Properties.of().mapColor(MapColor.METAL).strength(3, 20).sound(SoundType.METAL).requiresCorrectToolForDrops(); }

    private static BastionModuleBlock block(Kit.Kind kind) {
        return switch (kind.name()) {
            case CRADLE, MAGAZINE, DOCK -> CradleBlock.of(kind, metal().pushReaction(PushReaction.BLOCK));
            case GEAR_WALL -> GearWallBlock.of(kind, metal().pushReaction(PushReaction.BLOCK));
            case LANDING -> LiftBlock.of(kind, metal().pushReaction(PushReaction.BLOCK));
            case DOOR, GATE, SKY -> GateBlock.of(kind, metal().pushReaction(PushReaction.BLOCK));
            default -> BastionModuleBlock.of(kind, metal().pushReaction(PushReaction.BLOCK));
        };
    }

    static {
        for (String name : new String[]{"hull_light", "hull_dark", "deck_light", "deck_dark"}) {
            DeferredBlock<Block> block = BLOCKS.register("bastion/" + name, () -> new SheetBlock(metal()));
            ALL.add(ITEMS.register("bastion/" + name, () -> new BlockItem(block.get(), new Item.Properties())));
        }
        for (Kit.Kind kind : Kit.all()) MODULES.put(kind.name(), BLOCKS.register("bastion/" + kind.name(), () -> block(kind)));
        for (String name : MODULES.keySet()) {
            boolean rifled = name.startsWith(RIFLED);
            if (rifled && !name.equals(RIFLED + 0)) continue;
            List<String> faces = rifled ? MODULES.keySet().stream().filter(n -> n.startsWith(RIFLED)).toList() : List.of(name);
            ALL.add(ITEMS.register("bastion/" + name, () -> new BastionModuleItem(faces.stream().map(n -> MODULES.get(n).get()).toList(), new Item.Properties())));
        }
    }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        ENTITIES.register(bus);
    }
}
