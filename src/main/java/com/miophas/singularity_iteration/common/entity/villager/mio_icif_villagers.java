package com.miophas.singularity_iteration.common.entity.villager;

import com.google.common.collect.ImmutableSet;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.item.normal.mio_icif_normal;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.trading.TradeSet;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.ItemLike;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Predicate;

/** The futures exchange terminal is the job site for the futures trader. */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID)
public final class mio_icif_villagers {
    private static final float TRADE_PRICE_MULTIPLIER = 0.05F;

    public static final DeferredRegister<PoiType> POI_TYPES =
        DeferredRegister.create(BuiltInRegistries.POINT_OF_INTEREST_TYPE, Singularity_Iteration.MOD_ID);
    public static final DeferredRegister<VillagerProfession> VILLAGER_PROFESSIONS =
        DeferredRegister.create(BuiltInRegistries.VILLAGER_PROFESSION, Singularity_Iteration.MOD_ID);

    private static final DeferredRegister<MapCodec<? extends LootItemCondition>> TRADE_CONDITIONS =
        DeferredRegister.create(BuiltInRegistries.LOOT_CONDITION_TYPE, Singularity_Iteration.MOD_ID);

    private static final DeferredHolder<MapCodec<? extends LootItemCondition>, MapCodec<OfferVariant>> OFFER_VARIANT =
        TRADE_CONDITIONS.register("futures_trade_variant", () -> OfferVariant.CODEC);

    public static final ResourceKey<PoiType> FUTURE_ELC_POI_KEY = ResourceKey.create(
        BuiltInRegistries.POINT_OF_INTEREST_TYPE.key(),
        Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "future_elc_poi"));

    public static final DeferredHolder<PoiType, PoiType> FUTURE_ELC_POI = POI_TYPES.register("future_elc_poi",
        () -> new PoiType(ImmutableSet.copyOf(mio_icif_blocks.FUTURE_ELC.get().getStateDefinition().getPossibleStates()), 1, 1));

    public static final DeferredHolder<VillagerProfession, VillagerProfession> FUTURE_TRADER =
        VILLAGER_PROFESSIONS.register("future_trader", () -> {
            Predicate<Holder<PoiType>> jobSite = holder -> holder.is(FUTURE_ELC_POI_KEY);
            return new VillagerProfession(Component.translatable("entity.minecraft.villager.siteration.future_trader"), jobSite, jobSite,
                ImmutableSet.of(), ImmutableSet.of(), SoundEvents.VILLAGER_WORK_LIBRARIAN,
                Int2ObjectMap.ofEntries(Int2ObjectMap.entry(1, tradeSet(1)), Int2ObjectMap.entry(2, tradeSet(2)),
                    Int2ObjectMap.entry(3, tradeSet(3)), Int2ObjectMap.entry(4, tradeSet(4)), Int2ObjectMap.entry(5, tradeSet(5))));
        });

    private mio_icif_villagers() {}

    private static ResourceKey<TradeSet> tradeSet(int level) {
        return ResourceKey.create(Registries.TRADE_SET, Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "future_trader/level_" + level));
    }

    /** A journeyman offers one of the rotor and resin trades together with intelligence. */
    private record OfferVariant(boolean rotor) implements LootItemCondition {
        private static final MapCodec<OfferVariant> CODEC = Codec.BOOL.fieldOf("rotor").xmap(OfferVariant::new, OfferVariant::rotor);

        @Override
        public MapCodec<OfferVariant> codec() {
            return OFFER_VARIANT.get();
        }

        @Override
        public boolean test(LootContext context) {
            var merchant = context.getOptionalParameter(LootContextParams.THIS_ENTITY);
            return merchant != null && ((merchant.getUUID().hashCode() & 1) == 0) == rotor;
        }
    }

    public static void register(IEventBus eventBus) {
        POI_TYPES.register(eventBus);
        VILLAGER_PROFESSIONS.register(eventBus);
        TRADE_CONDITIONS.register(eventBus);
    }

    @SubscribeEvent
    public static void migrateLegacyOffers(EntityJoinLevelEvent event) {
        if (!event.loadedFromDisk() || event.getLevel().isClientSide() || !(event.getEntity() instanceof Villager villager)
                || villager.getVillagerData().profession().value() != FUTURE_TRADER.get()) return;

        var offers = villager.getOffers();
        for (int index = 0; index < offers.size(); index++) {
            var offer = offers.get(index);
            var cost = offer.getBaseCostA();
            var result = offer.getResult();
            if (!cost.is(mio_icif_normal.COIN.get()) || !offer.getCostB().isEmpty() || result.getCount() != 1) continue;

            if (cost.getCount() == 10 && result.is(Items.EMERALD) && offer.getMaxUses() == 12 && offer.getXp() == 2) {
                offers.set(index, offer(Items.PAPER, 24, Items.EMERALD, 1, 16, 2));
            } else if (cost.getCount() == 2000 && result.is(mio_icif_normal.MODIFY.get()) && offer.getMaxUses() == 3 && offer.getXp() == 1) {
                offers.set(index, offer(Items.EMERALD, 4, mio_icif_normal.ADVBAT_LEV0.get(), 1, 4, 15));
            }
        }
    }


    private static MerchantOffer offer(ItemLike cost, int count, ItemLike result, int amount, int maxUses, int xp) {
        return new MerchantOffer(new ItemCost(cost, count), new ItemStack(result, amount), maxUses, xp, TRADE_PRICE_MULTIPLIER);
    }
}
