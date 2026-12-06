package com.miophas.singularity_iteration.common.entity.villager;

import com.google.common.collect.ImmutableSet;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.item.normal.mio_icif_normal;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_resources;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.common.registry.mio_icif_items;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.ItemLike;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.village.VillagerTradesEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.function.Predicate;

/** The futures exchange terminal is the job site for the futures trader. */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID)
public final class mio_icif_villagers {
    private static final float TRADE_PRICE_MULTIPLIER = 0.05F;
    private static final int INTELLIGENCE_PRICE = 1000;

    public static final DeferredRegister<PoiType> POI_TYPES =
        DeferredRegister.create(BuiltInRegistries.POINT_OF_INTEREST_TYPE, Singularity_Iteration.MOD_ID);
    public static final DeferredRegister<VillagerProfession> VILLAGER_PROFESSIONS =
        DeferredRegister.create(BuiltInRegistries.VILLAGER_PROFESSION, Singularity_Iteration.MOD_ID);

    public static final ResourceKey<PoiType> FUTURE_ELC_POI_KEY = ResourceKey.create(
        BuiltInRegistries.POINT_OF_INTEREST_TYPE.key(),
        ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "future_elc_poi"));

    public static final DeferredHolder<PoiType, PoiType> FUTURE_ELC_POI = POI_TYPES.register("future_elc_poi",
        () -> new PoiType(ImmutableSet.copyOf(mio_icif_blocks.FUTURE_ELC.get().getStateDefinition().getPossibleStates()), 1, 1));

    public static final DeferredHolder<VillagerProfession, VillagerProfession> FUTURE_TRADER =
        VILLAGER_PROFESSIONS.register("future_trader", () -> {
            Predicate<Holder<PoiType>> jobSite = holder -> holder.is(FUTURE_ELC_POI_KEY);
            return new VillagerProfession(Singularity_Iteration.MOD_ID + ":future_trader", jobSite, jobSite,
                ImmutableSet.of(), ImmutableSet.of(), SoundEvents.VILLAGER_WORK_LIBRARIAN);
        });

    private mio_icif_villagers() {}

    public static void register(IEventBus eventBus) {
        POI_TYPES.register(eventBus);
        VILLAGER_PROFESSIONS.register(eventBus);
    }

    @SubscribeEvent
    public static void registerTrades(VillagerTradesEvent event) {
        if (event.getType() != FUTURE_TRADER.get()) return;

        var trades = event.getTrades();
        trades.get(1).addAll(List.of(
            trade(Items.EMERALD, 1, mio_icif_normal.COIN.get(), 5, 12, 1),
            trade(Items.PAPER, 24, Items.EMERALD, 1, 16, 2)));
        trades.get(2).addAll(List.of(
            trade(Items.EMERALD, 8, mio_icif_normal.BAT_LEV0.get(), 1, 8, 5),
            trade(Items.EMERALD, 10, mio_icif_resources.RUBBER.get(), 4, 10, 5)));

        var rotor = trade(Items.EMERALD, 6, mio_icif_items.ROTOR_WOOD.get(), 1, 6, 10);
        var resin = trade(Items.EMERALD, 8, mio_icif_resources.HARZ.get(), 4, 8, 10);
        trades.get(3).addAll(List.of(
            (trader, random) -> (random.nextBoolean() ? rotor : resin).getOffer(trader, random),
            trade(mio_icif_normal.COIN.get(), INTELLIGENCE_PRICE, mio_icif_normal.INTELLIGENCE.get(), 1, 5, 10)));

        trades.get(4).addAll(List.of(
            trade(Items.EMERALD, 4, mio_icif_normal.ADVBAT_LEV0.get(), 1, 4, 15),
            trade(Items.EMERALD, 6, mio_icif_normal.CIRCUIT.get(), 2, 6, 15)));
        trades.get(5).addAll(List.of(
            trade(Items.EMERALD, 2, mio_icif_normal.CRYSTAL_LEV0.get(), 1, 2, 30),
            trade(Items.EMERALD, 1, mio_icif_normal.CRYSTAL_CHARGEBAT_LEV0.get(), 1, 1, 30)));
    }

    @SubscribeEvent
    public static void migrateLegacyOffers(EntityJoinLevelEvent event) {
        if (!event.loadedFromDisk() || event.getLevel().isClientSide() || !(event.getEntity() instanceof Villager villager)
                || villager.getVillagerData().getProfession() != FUTURE_TRADER.get()) return;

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

    private static VillagerTrades.ItemListing trade(ItemLike cost, int count, ItemLike result, int amount, int maxUses, int xp) {
        return (trader, random) -> offer(cost, count, result, amount, maxUses, xp);
    }

    private static MerchantOffer offer(ItemLike cost, int count, ItemLike result, int amount, int maxUses, int xp) {
        return new MerchantOffer(new ItemCost(cost, count), new ItemStack(result, amount), maxUses, xp, TRADE_PRICE_MULTIPLIER);
    }
}
