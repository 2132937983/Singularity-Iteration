package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.bastion.block.BastionRegistry;
import net.minecraft.resources.ResourceLocation;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.core.api.energy.storage.EUApi;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.network.IContainerFactory;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import com.miophas.singularity_iteration.common.block.MachineBlockItem;
import java.util.function.Supplier;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** All registrations of the Armory system in one place; {@link #register} is called from the mod constructor. */
@SuppressWarnings("null")
public final class ArmoryRegistry {
    private ArmoryRegistry() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Singularity_Iteration.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Singularity_Iteration.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
        DeferredRegister.create(BuiltInRegistries.BLOCK_ENTITY_TYPE, Singularity_Iteration.MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(BuiltInRegistries.MENU, Singularity_Iteration.MOD_ID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(BuiltInRegistries.ENTITY_TYPE, Singularity_Iteration.MOD_ID);
    public static final DeferredRegister<ParticleType<?>> PARTICLES =
        DeferredRegister.create(BuiltInRegistries.PARTICLE_TYPE, Singularity_Iteration.MOD_ID);

    /** Thruster exhaust behind flying suit pieces (glowing, fades blue). */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> THRUST =
        PARTICLES.register("armory_thrust", () -> new SimpleParticleType(false));
    /** White-hot shock-diamond core right at the nozzle. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> CORE =
        PARTICLES.register("armory_core", () -> new SimpleParticleType(true));
    /** Thin compressed-air vapour trail left behind a flying piece. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> TRAIL =
        PARTICLES.register("armory_trail", () -> new SimpleParticleType(false));

    public static final DeferredBlock<ArmoryBlock> ARMORY = BLOCKS.register("producer/block_armory",
        () -> new ArmoryBlock(Block.Properties.of().mapColor(MapColor.METAL).strength(4.0F, 30.0F)
            .sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops().noOcclusion()
            .pushReaction(PushReaction.BLOCK)));
    public static final DeferredItem<BlockItem> ARMORY_ITEM = ITEMS.register("producer/block_armory",
        () -> new MachineBlockItem(ARMORY.get(), new Item.Properties().rarity(Rarity.UNCOMMON)));

    public static final DeferredBlock<ArmorShowcaseBlock> SHOWCASE = BLOCKS.register("producer/block_armor_showcase",
        () -> new ArmorShowcaseBlock(Block.Properties.of().mapColor(MapColor.METAL).strength(2.5F, 12.0F)
            .sound(SoundType.METAL).noOcclusion().lightLevel(state -> 7)
            .pushReaction(PushReaction.BLOCK)));
    public static final DeferredItem<BlockItem> SHOWCASE_ITEM = ITEMS.register("producer/block_armor_showcase",
        () -> new BlockItem(SHOWCASE.get(), new Item.Properties()));

    // 0.1.11.293: the hangar (HangarRules): the pad (controller), decks and posts
    public static final DeferredBlock<ArmoryHangarBlock> HANGAR = BLOCKS.register("producer/block_armory_hangar",
        () -> new ArmoryHangarBlock(Block.Properties.of().mapColor(MapColor.METAL).strength(4.0F, 30.0F)
            .sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops().lightLevel(state -> state.getValue(ArmoryHangarBlock.LIT) ? 13 : 4)
            .pushReaction(PushReaction.BLOCK)));
    public static final DeferredItem<BlockItem> HANGAR_ITEM = ITEMS.register("producer/block_armory_hangar",
        () -> new BlockItem(HANGAR.get(), new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredBlock<ArmoryHangarPartBlock> HANGAR_DECK = BLOCKS.register("producer/block_armory_hangar_deck",
        () -> new ArmoryHangarPartBlock(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0F, 20.0F)
            .sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion(), false));
    public static final DeferredItem<BlockItem> HANGAR_DECK_ITEM = ITEMS.register("producer/block_armory_hangar_deck",
        () -> new BlockItem(HANGAR_DECK.get(), new Item.Properties()));
    public static final DeferredBlock<ArmoryHangarPostBlock> HANGAR_POST = BLOCKS.register("producer/block_armory_hangar_post",
        () -> new ArmoryHangarPostBlock(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0F, 20.0F)
            .sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredItem<BlockItem> HANGAR_POST_ITEM = ITEMS.register("producer/block_armory_hangar_post",
        () -> new BlockItem(HANGAR_POST.get(), new Item.Properties()));

    /** 0.1.11.445: a bay of the full-size hangar ({@link HangarHall}). */
    public static final DeferredBlock<ArmoryHangarBayBlock> HANGAR_BAY = BLOCKS.register("producer/block_armory_hangar_bay",
        () -> new ArmoryHangarBayBlock(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0F, 20.0F)
            .sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion().lightLevel(state -> state.getValue(ArmoryHangarBayBlock.LIT) ? 14 : 0)
            .pushReaction(PushReaction.BLOCK)));
    public static final DeferredItem<BlockItem> HANGAR_BAY_ITEM = ITEMS.register("producer/block_armory_hangar_bay",
        () -> new BlockItem(HANGAR_BAY.get(), new Item.Properties()));

    public static final DeferredItem<ArmoryRemoteItem> REMOTE = ITEMS.register("normal/item_armory_remote",
        () -> new ArmoryRemoteItem(new Item.Properties().rarity(Rarity.UNCOMMON)));
    static {
        // 0.1.11.49 (escort and open Armory phase F0, decision two A): the Connector Kit is gone, the Armory takes the gear
        // of every mod. Old kits resolve to air (they are dropped from the save) instead of a missing registry entry.
        ITEMS.addAlias(ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "normal/item_armory_connector"),
            ResourceLocation.withDefaultNamespace("air"));
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_armory>> ARMORY_ENTITY =
        BLOCK_ENTITIES.register("armory", () -> BlockEntityType.Builder.of(mio_icif_armory::new, ARMORY.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ArmorShowcaseBlockEntity>> SHOWCASE_ENTITY =
        BLOCK_ENTITIES.register("armor_showcase", () -> BlockEntityType.Builder.of(ArmorShowcaseBlockEntity::new, SHOWCASE.get(),
            BastionRegistry.MODULES.get(BastionRegistry.CRADLE).get(), BastionRegistry.MODULES.get(BastionRegistry.MAGAZINE).get(), BastionRegistry.MODULES.get(BastionRegistry.DOCK).get(),
            BastionRegistry.CUBES.get(BastionRegistry.BAY).get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ArmoryHangarBlockEntity>> HANGAR_ENTITY =
        BLOCK_ENTITIES.register("armory_hangar", () -> BlockEntityType.Builder.of(ArmoryHangarBlockEntity::new, HANGAR.get()).build(null));

    public static final DeferredHolder<MenuType<?>, MenuType<ArmoryMenu>> ARMORY_MENU = MENUS.register("armory_menu",
        () -> new MenuType<>((IContainerFactory<ArmoryMenu>) ArmoryMenu::new, FeatureFlags.VANILLA_SET));

    public static final DeferredHolder<EntityType<?>, EntityType<ArmoryPieceEntity>> PIECE_ENTITY = ENTITIES.register("armory_piece",
        () -> EntityType.Builder.<ArmoryPieceEntity>of(ArmoryPieceEntity::new, MobCategory.MISC)
            .sized(0.6F, 0.6F).clientTrackingRange(10).updateInterval(5).fireImmune().noSummon().build("armory_piece"));

    /** Wingman (0.1.8.0): a stored suit that flies as a drone. Player size; saved with the chunk. */
    // 0.1.11.50 (F1): synced every tick (was every 2): at escort speed a Wingman moves up to 12 blocks in two ticks, past
    // the 8 blocks of a relative move packet
    public static final DeferredHolder<EntityType<?>, EntityType<WingmanEntity>> WINGMAN = ENTITIES.register("wingman",
        () -> EntityType.Builder.<WingmanEntity>of(WingmanEntity::new, MobCategory.MISC)
            .sized(0.6F, 1.8F).eyeHeight(1.62F).clientTrackingRange(10).updateInterval(1).noSummon().build("wingman"));

    /** NeoForge data attachments of the Armory system (0.1.8.0). */
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
        DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Singularity_Iteration.MOD_ID);

    /**
     * Player attachment: the holo projector that the worn suit came from. The "return" action
     * sends the suit back there (auto return). It is saved with the player and copied on death.
     */
    public static final Supplier<AttachmentType<ArmoryOrigin>> ORIGIN =
        ATTACHMENTS.register("armory_origin", () -> AttachmentType.builder(() -> ArmoryOrigin.NONE)
            .serialize(ArmoryOrigin.CODEC).copyOnDeath().build());

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);
        ENTITIES.register(modBus);
        PARTICLES.register(modBus);
        ATTACHMENTS.register(modBus);
        ArmoryComponents.COMPONENTS.register(modBus);
        modBus.addListener(ArmoryRegistry::capabilities);
        modBus.addListener(ArmoryRegistry::attributes);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(WINGMAN.get(), WingmanEntity.createAttributes().build());
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(EUApi.SIDED, ARMORY_ENTITY.get(), (entity, side) ->
            entity instanceof AbstractEnergyBlockEntity energy ? energy.getEnergyStorageCapability(side) : null);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ARMORY_ENTITY.get(), (entity, side) ->
            entity.getItemHandlerCapability(side));
        ArmoryMana.register(event, ARMORY_ENTITY.get());
    }
}
