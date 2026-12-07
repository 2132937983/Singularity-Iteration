package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.registry.TransferCapabilities;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import net.minecraft.resources.Identifier;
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
    public static final DeferredRegister<net.minecraft.core.particles.ParticleType<?>> PARTICLES =
        DeferredRegister.create(BuiltInRegistries.PARTICLE_TYPE, Singularity_Iteration.MOD_ID);

    /** Thruster exhaust behind flying suit pieces (glowing, fades blue). */
    public static final DeferredHolder<net.minecraft.core.particles.ParticleType<?>, net.minecraft.core.particles.SimpleParticleType> THRUST =
        PARTICLES.register("armory_thrust", () -> new net.minecraft.core.particles.SimpleParticleType(false));
    /** White-hot shock-diamond core right at the nozzle. */
    public static final DeferredHolder<net.minecraft.core.particles.ParticleType<?>, net.minecraft.core.particles.SimpleParticleType> CORE =
        PARTICLES.register("armory_core", () -> new net.minecraft.core.particles.SimpleParticleType(true));
    /** Thin compressed-air vapour trail left behind a flying piece. */
    public static final DeferredHolder<net.minecraft.core.particles.ParticleType<?>, net.minecraft.core.particles.SimpleParticleType> TRAIL =
        PARTICLES.register("armory_trail", () -> new net.minecraft.core.particles.SimpleParticleType(false));

    public static final DeferredBlock<ArmoryBlock> ARMORY = BLOCKS.register("producer/block_armory",
        registryId -> new ArmoryBlock(Block.Properties.of().setId(com.miophas.singularity_iteration.common.registry.PortRegistryKeys.block(registryId)).mapColor(MapColor.METAL).strength(4.0F, 30.0F)
            .sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops().noOcclusion()
            .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
    public static final DeferredItem<BlockItem> ARMORY_ITEM = ITEMS.register("producer/block_armory",
        registryId -> new com.miophas.singularity_iteration.common.block.MachineBlockItem(ARMORY.get(), new Item.Properties().setId(com.miophas.singularity_iteration.common.registry.PortRegistryKeys.item(registryId)).useBlockDescriptionPrefix().rarity(Rarity.UNCOMMON)));

    public static final DeferredBlock<ArmorShowcaseBlock> SHOWCASE = BLOCKS.register("producer/block_armor_showcase",
        registryId -> new ArmorShowcaseBlock(Block.Properties.of().setId(com.miophas.singularity_iteration.common.registry.PortRegistryKeys.block(registryId)).mapColor(MapColor.METAL).strength(2.5F, 12.0F)
            .sound(net.minecraft.world.level.block.SoundType.METAL).noOcclusion().lightLevel(state -> 7)
            .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
    public static final DeferredItem<BlockItem> SHOWCASE_ITEM = ITEMS.register("producer/block_armor_showcase",
        registryId -> new BlockItem(SHOWCASE.get(), new Item.Properties().setId(com.miophas.singularity_iteration.common.registry.PortRegistryKeys.item(registryId)).useBlockDescriptionPrefix()));

    // 0.1.11.293: the hangar (HangarRules): the pad (controller), decks and posts
    public static final DeferredBlock<ArmoryHangarBlock> HANGAR = BLOCKS.register("producer/block_armory_hangar",
        registryId -> new ArmoryHangarBlock(Block.Properties.of().setId(com.miophas.singularity_iteration.common.registry.PortRegistryKeys.block(registryId)).mapColor(MapColor.METAL).strength(4.0F, 30.0F)
            .sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops().lightLevel(state -> 4)
            .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
    public static final DeferredItem<BlockItem> HANGAR_ITEM = ITEMS.register("producer/block_armory_hangar",
        registryId -> new BlockItem(HANGAR.get(), new Item.Properties().setId(com.miophas.singularity_iteration.common.registry.PortRegistryKeys.item(registryId)).useBlockDescriptionPrefix().rarity(Rarity.UNCOMMON)));
    public static final DeferredBlock<ArmoryHangarPartBlock> HANGAR_DECK = BLOCKS.register("producer/block_armory_hangar_deck",
        registryId -> new ArmoryHangarPartBlock(Block.Properties.of().setId(com.miophas.singularity_iteration.common.registry.PortRegistryKeys.block(registryId)).mapColor(MapColor.METAL).strength(3.0F, 20.0F)
            .sound(net.minecraft.world.level.block.SoundType.METAL).requiresCorrectToolForDrops().noOcclusion(), false));
    public static final DeferredItem<BlockItem> HANGAR_DECK_ITEM = ITEMS.register("producer/block_armory_hangar_deck",
        registryId -> new BlockItem(HANGAR_DECK.get(), new Item.Properties().setId(com.miophas.singularity_iteration.common.registry.PortRegistryKeys.item(registryId)).useBlockDescriptionPrefix()));
    public static final DeferredBlock<ArmoryHangarPostBlock> HANGAR_POST = BLOCKS.register("producer/block_armory_hangar_post",
        registryId -> new ArmoryHangarPostBlock(Block.Properties.of().setId(com.miophas.singularity_iteration.common.registry.PortRegistryKeys.block(registryId)).mapColor(MapColor.METAL).strength(3.0F, 20.0F)
            .sound(net.minecraft.world.level.block.SoundType.METAL).requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredItem<BlockItem> HANGAR_POST_ITEM = ITEMS.register("producer/block_armory_hangar_post",
        registryId -> new BlockItem(HANGAR_POST.get(), new Item.Properties().setId(com.miophas.singularity_iteration.common.registry.PortRegistryKeys.item(registryId)).useBlockDescriptionPrefix()));

    public static final DeferredItem<ArmoryRemoteItem> REMOTE = ITEMS.register("normal/item_armory_remote",
        registryId -> new ArmoryRemoteItem(new Item.Properties().setId(com.miophas.singularity_iteration.common.registry.PortRegistryKeys.item(registryId)).rarity(Rarity.UNCOMMON)));
    static {
        // 0.1.11.49 (escort and open Armory phase F0, decision two A): the Connector Kit is gone, the Armory takes the gear
        // of every mod. Old kits resolve to air (they are dropped from the save) instead of a missing registry entry.
        ITEMS.addAlias(Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "normal/item_armory_connector"),
            Identifier.withDefaultNamespace("air"));
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_armory>> ARMORY_ENTITY =
        BLOCK_ENTITIES.register("armory", () -> new BlockEntityType<>(mio_icif_armory::new, ARMORY.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ArmorShowcaseBlockEntity>> SHOWCASE_ENTITY =
        BLOCK_ENTITIES.register("armor_showcase", () -> new BlockEntityType<>(ArmorShowcaseBlockEntity::new, SHOWCASE.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ArmoryHangarBlockEntity>> HANGAR_ENTITY =
        BLOCK_ENTITIES.register("armory_hangar", () -> new BlockEntityType<>(ArmoryHangarBlockEntity::new, HANGAR.get()));

    public static final DeferredHolder<MenuType<?>, MenuType<ArmoryMenu>> ARMORY_MENU = MENUS.register("armory_menu",
        () -> new MenuType<>((IContainerFactory<ArmoryMenu>) ArmoryMenu::new, FeatureFlags.VANILLA_SET));

    public static final DeferredHolder<EntityType<?>, EntityType<ArmoryPieceEntity>> PIECE_ENTITY = ENTITIES.register("armory_piece",
        () -> EntityType.Builder.<ArmoryPieceEntity>of(ArmoryPieceEntity::new, MobCategory.MISC)
            .sized(0.6F, 0.6F).clientTrackingRange(10).updateInterval(5).fireImmune().noSummon().build(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE, net.minecraft.resources.Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "armory_piece"))));

    /** Wingman (0.1.8.0): a stored suit that flies as a drone. Player size; saved with the chunk. */
    // 0.1.11.50 (F1): synced every tick (was every 2): at escort speed a Wingman moves up to 12 blocks in two ticks, past
    // the 8 blocks of a relative move packet
    public static final DeferredHolder<EntityType<?>, EntityType<WingmanEntity>> WINGMAN = ENTITIES.register("wingman",
        () -> EntityType.Builder.<WingmanEntity>of(WingmanEntity::new, MobCategory.MISC)
            .sized(0.6F, 1.8F).eyeHeight(1.62F).clientTrackingRange(10).updateInterval(1).noSummon().build(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE, net.minecraft.resources.Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "wingman"))));

    /** NeoForge data attachments of the Armory system (0.1.8.0). */
    public static final DeferredRegister<net.neoforged.neoforge.attachment.AttachmentType<?>> ATTACHMENTS =
        DeferredRegister.create(net.neoforged.neoforge.registries.NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Singularity_Iteration.MOD_ID);

    /**
     * Player attachment: the holo projector that the worn suit came from. The "return" action
     * sends the suit back there (auto return). It is saved with the player and copied on death.
     */
    public static final java.util.function.Supplier<net.neoforged.neoforge.attachment.AttachmentType<ArmoryOrigin>> ORIGIN =
        ATTACHMENTS.register("armory_origin", () -> net.neoforged.neoforge.attachment.AttachmentType.builder(() -> ArmoryOrigin.NONE)
            .serialize(ArmoryOrigin.CODEC).copyOnDeath().build());

    private static final DeferredRegister<net.minecraft.server.level.TicketType> TICKET_TYPES =
        DeferredRegister.create(BuiltInRegistries.TICKET_TYPE, Singularity_Iteration.MOD_ID);
    static final DeferredHolder<net.minecraft.server.level.TicketType, net.minecraft.server.level.TicketType> REMOTE_TICKET =
        TICKET_TYPES.register("armory_remote", () -> new net.minecraft.server.level.TicketType(
            ArmoryRemoteService.REMOTE_TICKET_TICKS, net.minecraft.server.level.TicketType.FLAG_LOADING));
    static final DeferredHolder<net.minecraft.server.level.TicketType, net.minecraft.server.level.TicketType> RECALL_TICKET =
        TICKET_TYPES.register("wingman_recall", () -> new net.minecraft.server.level.TicketType(
            WingmanCommands.RECALL_TICKET_TICKS, net.minecraft.server.level.TicketType.FLAG_LOADING | net.minecraft.server.level.TicketType.FLAG_SIMULATION));

    public static void register(IEventBus modBus) {
        TICKET_TYPES.register(modBus);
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

    private static void attributes(net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent event) {
        event.put(WINGMAN.get(), WingmanEntity.createAttributes().build());
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(EUApi.SIDED, ARMORY_ENTITY.get(), (entity, side) ->
            entity instanceof AbstractEnergyBlockEntity energy ? energy.getEnergyStorageCapability(side) : null);
        TransferCapabilities.registerItemBlockEntity(event, ARMORY_ENTITY.get(), (entity, side) ->
            entity.getItemHandlerCapability(side));
        ArmoryMana.register(event, ARMORY_ENTITY.get());
    }
}
