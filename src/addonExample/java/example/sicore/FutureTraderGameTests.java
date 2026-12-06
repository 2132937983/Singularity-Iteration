package example.sicore;

import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.behavior.AcquirePoi;
import net.minecraft.world.entity.ai.behavior.AssignProfessionFromJobSite;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class FutureTraderGameTests {
    private static final ResourceLocation FUTURE_TRADER = id("future_trader");
    private static final ResourceLocation WORKSTATION_POI = id("future_elc_poi");

    private FutureTraderGameTests() {}

    @GameTest(template = "empty", batch = "future_trader", timeoutTicks = 120)
    public static void joblessVillagerClaimsAFuturesMachine(GameTestHelper h) {
        for (int x = 0; x <= 4; x++) {
            for (int z = 0; z <= 4; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        }
        BlockPos localSite = new BlockPos(2, 1, 2);
        h.setBlock(localSite, BuiltInRegistries.BLOCK.get(id("producer/block_future_elc")));
        var level = h.getLevel();
        BlockPos site = h.absolutePos(localSite);
        var villager = h.spawn(EntityType.VILLAGER, new BlockPos(2, 1, 1));
        // Freeze scheduling and movement while running the original job-site behaviors on a supported mob.
        villager.setNoAi(true);
        villager.setOnGround(true);

        var acquireSite = AcquirePoi.create(poi -> poi.is(WORKSTATION_POI) && VillagerProfession.NONE.acquirableJobSite().test(poi), MemoryModuleType.JOB_SITE,
                MemoryModuleType.POTENTIAL_JOB_SITE, true, Optional.empty());
        var assignProfession = AssignProfessionFromJobSite.create();
        GlobalPos expectedSite = GlobalPos.of(level.dimension(), site);

        h.startSequence().thenWaitUntil(() -> {
            var poi = level.getPoiManager().getType(site);
            h.assertTrue(poi.isPresent() && poi.get().is(WORKSTATION_POI), "placing a futures machine did not create the job site");
            h.assertTrue(VillagerProfession.NONE.acquirableJobSite().test(poi.get()), "unemployed villagers cannot claim the POI");
            if (villager.getBrain().getMemory(MemoryModuleType.POTENTIAL_JOB_SITE).isEmpty()) {
                acquireSite.tryStart(level, villager, level.getGameTime());
            }
            var selected = villager.getBrain().getMemory(MemoryModuleType.POTENTIAL_JOB_SITE);
            h.assertTrue(selected.filter(expectedSite::equals).isPresent(),
                    "vanilla AcquirePoi selected " + selected + "; expected " + expectedSite + "; villager is at "
                            + villager.position() + " (on ground: " + villager.onGround() + ")");
        }).thenExecute(() -> {
            h.assertTrue(level.getPoiManager().getCountInRange(p -> p.is(WORKSTATION_POI), site, 0,
                    PoiManager.Occupancy.IS_OCCUPIED) == 1, "claiming the futures machine did not take its POI ticket");
            h.assertTrue(assignProfession.tryStart(level, villager, level.getGameTime()), "vanilla profession assignment did not run");
            h.assertTrue(BuiltInRegistries.VILLAGER_PROFESSION.getKey(villager.getVillagerData().getProfession()).equals(FUTURE_TRADER),
                    "the futures machine did not employ the villager as a trader");
            h.assertTrue(villager.getBrain().getMemory(MemoryModuleType.JOB_SITE).filter(expectedSite::equals).isPresent(),
                    "the trader did not keep its job site");
            h.assertTrue(villager.getName().getContents() instanceof TranslatableContents name
                    && name.getKey().equals("entity.minecraft.villager.mio_icif.future_trader"), "unexpected trader name key");
            villager.discard();
        }).thenSucceed();
    }

    @GameTest(template = "empty", batch = "future_trader", timeoutTicks = 30)
    public static void allTraderLevelsOfferGoodsAndTheCoreUsesPhysicalCoins(GameTestHelper h) {
        Item coin = item("normal/item_coin");
        Item core = item("normal/item_intelligence");
        Item modifier = item("normal/item_modify");
        Villager journeyman = null;

        for (int level = 1; level <= 5; level++) {
            Villager villager = trader(h, level);
            List<MerchantOffer> offers = villager.getOffers();
            h.assertTrue(offers.size() == 2, "level " + level + " generated " + offers.size() + " offers");
            h.assertTrue(offers.stream().noneMatch(offer -> offer.getResult().is(modifier)), "the trader offered a price modifier");
            switch (level) {
                case 1 -> {
                    h.assertTrue(offers.stream().anyMatch(offer -> trades(offer, Items.EMERALD, 1, coin, 5)), "novice coin sale missing");
                    h.assertTrue(offers.stream().anyMatch(offer -> trades(offer, Items.PAPER, 24, Items.EMERALD, 1)), "novice paper purchase missing");
                }
                case 2 -> assertOutputs(h, offers, "normal/item_bat_lev0", "resource/item_rubber");
                case 3 -> {
                    h.assertTrue(offers.stream().anyMatch(offer -> trades(offer, coin, 1000, core, 1)), "fixed smart core offer missing");
                    h.assertTrue(offers.stream().anyMatch(offer -> offer.getResult().is(item("rotors/item_wood_rotor"))
                            || offer.getResult().is(item("resource/item_harz"))), "journeyman ordinary offer missing");
                    journeyman = villager;
                    continue;
                }
                case 4 -> assertOutputs(h, offers, "normal/item_advbat_lev0", "normal/item_circuit");
                case 5 -> assertOutputs(h, offers, "normal/item_crystal_lev0", "normal/item_crystal_chargebat_lev0");
                default -> throw new IllegalStateException("Unexpected villager level " + level);
            }
            villager.discard();
        }

        if (journeyman == null) throw new AssertionError("Journeyman was not created");
        MerchantOffer coreOffer = journeyman.getOffers().stream().filter(offer -> trades(offer, coin, 1000, core, 1))
                .findFirst().orElseThrow();
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        journeyman.setTradingPlayer(player);
        var menu = new MerchantMenu(0, player.getInventory(), journeyman);
        menu.setSelectionHint(journeyman.getOffers().indexOf(coreOffer));
        var payment = menu.getSlot(0);
        var result = menu.getSlot(2);
        payment.set(new ItemStack(coin, 999));
        h.assertTrue(result.getItem().isEmpty(), "a stack below 1000 coins was accepted");
        payment.set(new ItemStack(coin, 1037));
        h.assertTrue(result.getItem().is(core), "1037 physical coins did not unlock the smart core");
        ItemStack taken = result.remove(1);
        result.onTake(player, taken);
        h.assertTrue(taken.is(core) && taken.getCount() == 1, "the player's result was not one smart core");
        h.assertTrue(payment.getItem().is(coin) && payment.getItem().getCount() == 37, "the merchant did not debit exactly 1000 coins");
        h.assertTrue(coreOffer.getUses() == 1 && result.getItem().isEmpty(), "the vanilla merchant did not record the sale");
        journeyman.setTradingPlayer(null);
        journeyman.discard();
        h.succeed();
    }

    @GameTest(template = "empty", batch = "future_trader", timeoutTicks = 30)
    public static void loadingAFuturesTraderReplacesOnlyRetiredOffers(GameTestHelper h) {
        Item coin = item("normal/item_coin");
        Item modifier = item("normal/item_modify");
        Item core = item("normal/item_intelligence");
        var previous = trader(h, 4);
        var savedOffers = previous.getOffers();
        savedOffers.clear();
        savedOffers.add(new MerchantOffer(new ItemCost(coin, 10), new ItemStack(Items.EMERALD), 12, 2, 0.05F));
        savedOffers.add(new MerchantOffer(new ItemCost(coin, 2000), new ItemStack(modifier), 3, 1, 0.05F));
        var existingCore = new MerchantOffer(new ItemCost(coin, 1000), new ItemStack(core), 5, 1, 0.05F);
        existingCore.increaseUses();
        savedOffers.add(existingCore);
        CompoundTag saved = previous.saveWithoutId(new CompoundTag());
        previous.discard();

        Villager restored = EntityType.VILLAGER.create(h.getLevel());
        if (restored == null) throw new AssertionError("Could not create the restored villager");
        restored.load(saved);
        NeoForge.EVENT_BUS.post(new EntityJoinLevelEvent(restored, h.getLevel(), true));
        var offers = restored.getOffers();
        h.assertTrue(offers.size() == 3 && restored.getVillagerData().getLevel() == 4, "the existing villager lost its level or offers");
        h.assertTrue(offers.stream().anyMatch(offer -> trades(offer, Items.PAPER, 24, Items.EMERALD, 1)), "legacy coin buyback was not replaced");
        h.assertTrue(offers.stream().anyMatch(offer -> trades(offer, Items.EMERALD, 4, item("normal/item_advbat_lev0"), 1)),
                "legacy price modifier was not replaced");
        h.assertTrue(offers.stream().anyMatch(offer -> trades(offer, coin, 1000, core, 1) && offer.getUses() == 1),
                "a retained offer lost its trade history");
        h.succeed();
    }

    private static Villager trader(GameTestHelper h, int level) {
        var villager = h.spawn(EntityType.VILLAGER, new Vec3(2.5, 1, 2.5));
        villager.setNoAi(true);
        var profession = BuiltInRegistries.VILLAGER_PROFESSION.getOptional(FUTURE_TRADER).orElseThrow();
        villager.setVillagerData(villager.getVillagerData().setProfession(profession).setLevel(level));
        return villager;
    }

    private static void assertOutputs(GameTestHelper h, List<MerchantOffer> offers, String first, String second) {
        for (String output : List.of(first, second)) {
            h.assertTrue(offers.stream().anyMatch(offer -> offer.getResult().is(item(output))), "missing trade output " + output);
        }
    }

    private static boolean trades(MerchantOffer offer, Item payment, int cost, Item output, int amount) {
        return offer.getBaseCostA().is(payment) && offer.getBaseCostA().getCount() == cost && offer.getCostB().isEmpty()
                && offer.getResult().is(output) && offer.getResult().getCount() == amount;
    }

    private static Item item(String path) { return BuiltInRegistries.ITEM.get(id(path)); }
    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("mio_icif", path); }
}
