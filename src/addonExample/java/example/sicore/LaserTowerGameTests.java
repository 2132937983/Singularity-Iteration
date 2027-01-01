package example.sicore;

import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * The turrets: multi-target volleys capped per tier, exact EU cost per target, hostile-only targeting and the adjustable scan box.
 * 0.1.11.461: the rail gun (laser_defense_tower) takes the targets of a volley one after another, the star array all at once.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class LaserTowerGameTests {
    private static Block block(String path) { return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", path)); }

    private static List<Husk> zombies(GameTestHelper h, int count) {
        List<Husk> list = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Husk z = h.spawn(EntityType.HUSK, new BlockPos(4 + (i % 4) * 2, 2, 5 + (i / 4) * 2));
            z.setNoAi(true);
            list.add(z);
        }
        return list;
    }

    private static long hurt(List<Husk> list) {
        return list.stream().filter(z -> !z.isAlive() || z.getHealth() < z.getMaxHealth()).count();
    }

    private static AbstractEnergyBlockEntity place(GameTestHelper h, String id, long energy) {
        BlockPos pos = new BlockPos(2, 2, 2);
        h.setBlock(pos, block(id));
        var tower = (AbstractEnergyBlockEntity) h.getBlockEntity(pos);
        tower.getEnergyStorageInternal().setEnergy(energy);
        return tower;
    }

    /** Sets the scan box through the saved-data path (clamped on load); returns the applied {h, v}. */
    private static int[] setRange(GameTestHelper h, AbstractEnergyBlockEntity tower, int horizontal, int vertical) {
        var registries = h.getLevel().registryAccess();
        CompoundTag tag = tower.saveWithoutMetadata(registries);
        tag.putInt("TowerRangeH", horizontal);
        tag.putInt("TowerRangeV", vertical);
        tower.loadWithComponents(tag, registries);
        CompoundTag saved = tower.saveWithoutMetadata(registries);
        return new int[]{saved.getInt("TowerRangeH"), saved.getInt("TowerRangeV")};
    }

    @GameTest(template = "reactor_loop", batch = "tower_ground", timeoutTicks = 120)
    public static void groundTowerHitsFiveTargetsPerVolley(GameTestHelper h) {
        var tower = place(h, "producer/block_laser_defense_tower", 100_000);
        h.assertTrue(tower.getEnergyStorageInternal().getCapacity() == 250_000, "Laser Defense Tower stores 250k EU");
        var targets = zombies(h, 7);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(h.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, 2, 4.5)));
        float playerHealth = player.getHealth();
        h.succeedWhen(() -> {
            long spent = 100_000 - tower.getEnergyStorageInternal().getAmount();
            h.assertTrue(spent > 0, "Tower has not fired yet");
            h.assertTrue(hurt(targets) == 5, "First volley must hit exactly 5 of 7 hostiles, hit " + hurt(targets));
            h.assertTrue(spent == 5 * 800, "Volley must cost 800 EU per target (1250 before 0.1.11.455), spent " + spent);
            h.assertTrue(player.getHealth() == playerHealth, "Tower must never target players");
        });
    }

    @GameTest(template = "reactor_loop", batch = "tower_sky", timeoutTicks = 120)
    public static void skyPatrolHitsTenTargetsPerVolley(GameTestHelper h) {
        var tower = place(h, "producer/block_sky_patrol_laser_tower", 400_000);
        h.assertTrue(tower.getEnergyStorageInternal().getCapacity() == 500_000, "Sky Patrol station stores 500k EU");
        int[] range = setRange(h, tower, 8, 4);   // keep the scan inside this test's structure
        h.assertTrue(range[0] == 8 && range[1] == 4, "Range adjustment must apply");
        var targets = zombies(h, 12);
        h.succeedWhen(() -> {
            long spent = 400_000 - tower.getEnergyStorageInternal().getAmount();
            h.assertTrue(spent > 0, "Tower has not fired yet");
            h.assertTrue(hurt(targets) == 10, "First volley must hit exactly 10 of 12 hostiles, hit " + hurt(targets));
            h.assertTrue(spent == 10 * 1_600, "Volley must cost 1600 EU per target (2500 before 0.1.11.455), spent " + spent);
        });
    }

    @GameTest(template = "reactor_loop", batch = "tower_range", timeoutTicks = 120)
    public static void towerRespectsAdjustedRangeAndEnergy(GameTestHelper h) {
        var tower = place(h, "producer/block_laser_defense_tower", 800);   // enough for one target only
        int[] clamped = setRange(h, tower, -100, 1000);
        h.assertTrue(clamped[0] == 1 && clamped[1] == 32, "Range must clamp to 1..max, got " + clamped[0] + "/" + clamped[1]);
        setRange(h, tower, 3, 2);
        var near = h.spawn(EntityType.HUSK, new BlockPos(4, 2, 2));
        near.setNoAi(true);
        var near2 = h.spawn(EntityType.HUSK, new BlockPos(2, 2, 4));
        near2.setNoAi(true);
        var far = h.spawn(EntityType.HUSK, new BlockPos(8, 2, 2));
        far.setNoAi(true);
        h.succeedWhen(() -> {
            int hit = (near.getHealth() < near.getMaxHealth() ? 1 : 0) + (near2.getHealth() < near2.getMaxHealth() ? 1 : 0);
            h.assertTrue(hit == 1, "Exactly one target is affordable with 800 EU, hit " + hit);
            h.assertTrue(tower.getEnergyStorageInternal().getAmount() == 0, "The single shot must spend the buffer");
            h.assertTrue(far.getHealth() == far.getMaxHealth(), "Zombie outside the scan box must be ignored");
        });
    }

    private static void setFilter(GameTestHelper h, AbstractEnergyBlockEntity tower, String mode, String... entries) {
        var registries = h.getLevel().registryAccess();
        CompoundTag tag = tower.saveWithoutMetadata(registries);
        CompoundTag filter = new CompoundTag();
        filter.putString("Mode", mode);
        net.minecraft.nbt.ListTag list = new net.minecraft.nbt.ListTag();
        for (String e : entries) list.add(net.minecraft.nbt.StringTag.valueOf(e));
        filter.put("Entries", list);
        tag.put("TowerFilter", filter);
        tower.loadWithComponents(tag, registries);
    }

    @GameTest(template = "reactor_loop", batch = "tower_whitelist", timeoutTicks = 120)
    public static void whitelistAttacksOnlyListedEntities(GameTestHelper h) {
        var tower = place(h, "producer/block_laser_defense_tower", 100_000);
        setFilter(h, tower, "WHITELIST", "minecraft:cow");
        var cow = h.spawn(EntityType.COW, new BlockPos(5, 2, 2));
        cow.setNoAi(true);
        var spider = h.spawn(EntityType.SPIDER, new BlockPos(2, 2, 5));   // hostile, does not burn in daylight
        spider.setNoAi(true);
        h.succeedWhen(() -> {
            h.assertTrue(cow.getHealth() < cow.getMaxHealth() || !cow.isAlive(), "Whitelisted cow must be attacked");
            h.assertTrue(spider.getHealth() == spider.getMaxHealth(), "Unlisted spider must be ignored in whitelist mode");
        });
    }

    @GameTest(template = "reactor_loop", batch = "tower_blacklist", timeoutTicks = 120)
    public static void blacklistSparesListedHostilesAndRecordsStats(GameTestHelper h) {
        var tower = place(h, "producer/block_laser_defense_tower", 100_000);
        setFilter(h, tower, "BLACKLIST", "creeper");   // bare vanilla name resolves to minecraft:creeper
        var creeper = h.spawn(EntityType.CREEPER, new BlockPos(5, 2, 2));
        creeper.setNoAi(true);
        var zombie = h.spawn(EntityType.HUSK, new BlockPos(2, 2, 5));
        zombie.setNoAi(true);
        h.succeedWhen(() -> {
            h.assertTrue(zombie.getHealth() < zombie.getMaxHealth(), "Hostile zombie must be attacked");
            h.assertTrue(creeper.getHealth() == creeper.getMaxHealth(), "Blacklisted creeper must be spared");
            CompoundTag stats = tower.saveWithoutMetadata(h.getLevel().registryAccess()).getCompound("TowerStats");
            long hits = stats.getLong("Hits");
            h.assertTrue(hits >= 1 && stats.getCompound("HitsByType").getLong("minecraft:husk") == hits,
                "Stats must record the zombie hits, got " + stats);
            h.assertTrue(stats.getLong("Energy") == hits * 800 && stats.getLong("Volleys") >= 1, "Stats energy/volleys mismatch " + stats);
        });
    }

    private static long hits(GameTestHelper h, AbstractEnergyBlockEntity tower) {
        return tower.saveWithoutMetadata(h.getLevel().registryAccess()).getCompound("TowerStats").getLong("Hits");
    }

    /** 0.1.11.461: notes the tick of each hit of a turret, until {@code n} hits are known. */
    private static void watch(GameTestHelper h, AbstractEnergyBlockEntity tower, List<Long> at, int n, Runnable then) {
        boolean[] done = {false};
        h.onEachTick(() -> {
            if (done[0]) return;
            long hits = hits(h, tower);
            while (at.size() < hits) at.add(h.getTick());
            if (at.size() < n) return;
            done[0] = true;
            then.run();
        });
    }

    /** 0.1.11.461: five shots within five ticks, and the volleys as far apart as ever: no target is hit less often. */
    @GameTest(template = "reactor_loop", batch = "tower_sweep", timeoutTicks = 120)
    public static void railGunTakesItsTargetsOneAfterAnother(GameTestHelper h) {
        var tower = place(h, "producer/block_laser_defense_tower", 250_000);
        for (Husk z : zombies(h, 5)) { z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000); z.setHealth(1000); }
        var player = h.makeMockServerPlayerInLevel();     // somebody sees it, so the clients are told of each step
        player.teleportTo(h.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 2, 1.5)).x, h.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 2, 1.5)).y, h.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 2, 1.5)).z);
        List<Long> at = new ArrayList<>();
        watch(h, tower, at, 11, () -> {
            long first = at.get(0);
            h.assertTrue(at.subList(0, 5).stream().distinct().count() == 5, "Each shot has a tick of its own: " + at);
            h.assertTrue(at.get(4) - first == 5, "The fifth shot comes five ticks after the first: " + at);
            h.assertTrue(at.get(5) - first == 15 && at.get(10) - first == 30, "The volleys stay 15 ticks apart: " + at);
            h.assertTrue(250_000 - tower.getEnergyStorageInternal().getAmount() == hits(h, tower) * 800, "Each hit is paid as it is made");
            h.succeed();
        });
    }

    /** 0.1.11.462: the same targets are hit every 11 ticks with one overclocker, and every 10 ticks, the most a body takes, with four. */
    @GameTest(template = "reactor_loop", batch = "tower_pace_one", timeoutTicks = 120)
    public static void railGunKeepsThePaceWithOneOverclocker(GameTestHelper h) { pace(h, 1, 11); }

    @GameTest(template = "reactor_loop", batch = "tower_pace_four", timeoutTicks = 120)
    public static void railGunKeepsThePaceWithFourOverclockers(GameTestHelper h) { pace(h, 4, 10); }

    private static AbstractEnergyBlockEntity overclocked(GameTestHelper h, String id, long energy, int overclockers) {
        var tower = place(h, id, energy);
        ((com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity) tower).getItemHandler()
            .insertItem(1, item("upgrade/overclocker_upgrade", overclockers), false);
        return tower;
    }

    /** 0.1.11.462: those it has not hit yet do not wait for the 10 ticks of the others: the next volley takes them. */
    @GameTest(template = "reactor_loop", batch = "tower_fresh", timeoutTicks = 120)
    public static void overclockedRailGunTurnsToFreshTargetsAtOnce(GameTestHelper h) {
        var tower = overclocked(h, "producer/block_laser_defense_tower", 250_000, 4);
        for (Husk z : zombies(h, 10)) z.setHealth(1);
        List<Long> at = new ArrayList<>();
        watch(h, tower, at, 10, () -> {
            h.assertTrue(at.get(5) - at.get(0) == 4, "The second five are hit four ticks after the first: " + at);
            h.succeed();
        });
    }

    /** 0.1.11.462: what an overclocker cannot give as more hits on one target it gives as a heavier hit: 56 instead of 20 with four, for the same EU as before. */
    @GameTest(template = "reactor_loop", batch = "tower_heavy", timeoutTicks = 120)
    public static void overclockedStarArrayHitsHarder(GameTestHelper h) {
        var tower = overclocked(h, "producer/block_sky_patrol_laser_tower", 400_000, 4);
        setRange(h, tower, 8, 4);
        Husk z = zombies(h, 1).get(0);
        for (var a : List.of(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR, net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS)) z.getAttribute(a).setBaseValue(0);
        z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
        z.setHealth(1000);
        List<Long> at = new ArrayList<>();
        watch(h, tower, at, 3, () -> {
            h.assertTrue(at.get(1) - at.get(0) == 10 && at.get(2) - at.get(1) == 10, "One target is hit every ten ticks: " + at);
            h.assertTrue(Math.abs(1000 - z.getHealth() - 3 * 56) < 0.01, "Three hits of 56, it lost " + (1000 - z.getHealth()));
            h.assertTrue(400_000 - tower.getEnergyStorageInternal().getAmount() == 3 * 8_100, "Three hits at ceil(1600*1.5^4) EU, spent " + (400_000 - tower.getEnergyStorageInternal().getAmount()));
            h.succeed();
        });
    }

    private static void pace(GameTestHelper h, int overclockers, int ticks) {
        var tower = overclocked(h, "producer/block_laser_defense_tower", 250_000, overclockers);
        for (Husk z : zombies(h, 5)) { z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000); z.setHealth(1000); }
        List<Long> at = new ArrayList<>();
        watch(h, tower, at, 21, () -> {
            for (int volley = 1; volley <= 4; volley++)
                h.assertTrue(at.get(volley * 5) - at.get(0) == (long) volley * ticks, "Volley " + volley + " begins " + volley * ticks + " ticks after the first, hits at " + at);
            h.succeed();
        });
    }

    /** 0.1.11.461: the new hull has a new outline, but what stops the sight of the turret is as it was: it hits the same places below it. */
    @GameTest(template = "reactor_loop", batch = "tower_shape", timeoutTicks = 40)
    public static void turretsSeeAsMuchAsBefore(GameTestHelper h) {
        for (String id : new String[] {"producer/block_laser_defense_tower", "producer/block_sky_patrol_laser_tower"}) {
            BlockPos pos = new BlockPos(2, 2, 2);
            h.setBlock(pos, block(id));
            var shape = h.getBlockState(pos).getCollisionShape(h.getLevel(), h.absolutePos(pos));
            h.assertTrue(shape.min(net.minecraft.core.Direction.Axis.X, 0.5, 0.5) == 1 / 16.0 && shape.max(net.minecraft.core.Direction.Axis.Y, 0.2, 0.2) == 15 / 16.0, id + " stands in its own way: " + shape);
        }
        h.succeed();
    }

    /** 0.1.11.461: the energy ends in the middle of a volley: what it could pay for has been hit, and nothing more. */
    @GameTest(template = "reactor_loop", batch = "tower_dry", timeoutTicks = 120)
    public static void railGunStopsWhenItsEnergyEnds(GameTestHelper h) {
        var tower = place(h, "producer/block_laser_defense_tower", 3 * 800 + 100);
        var targets = zombies(h, 5);
        List<Long> at = new ArrayList<>();
        watch(h, tower, at, 3, () -> h.runAfterDelay(25, () -> {
            h.assertTrue(hits(h, tower) == 3, "Three shots were paid for, hits " + hits(h, tower));
            h.assertTrue(hurt(targets) == 3, "Three of five are hurt, not " + hurt(targets));
            h.assertTrue(tower.getEnergyStorageInternal().getAmount() == 100, "What is left is not spent: " + tower.getEnergyStorageInternal().getAmount());
            h.succeed();
        }));
    }

    /** 0.1.11.461: the coil is drawn in the open, but what stands on it or beside it still finds a whole block. */
    @GameTest(template = "reactor_loop", batch = "tower_coil_block", timeoutTicks = 40)
    public static void teslaCoilStaysAWholeBlockForItsNeighbours(GameTestHelper h) {
        BlockPos pos = new BlockPos(2, 2, 2);
        h.setBlock(pos, block("producer/block_tesla"));
        var state = h.getBlockState(pos);
        BlockPos at = h.absolutePos(pos);
        for (var side : net.minecraft.core.Direction.values()) h.assertTrue(state.isFaceSturdy(h.getLevel(), at, side), "A lever holds on the " + side);
        h.assertTrue(state.isRedstoneConductor(h.getLevel(), at), "It passes a signal on as before");
        h.assertFalse(state.canOcclude(), "What lies behind it is seen");
        h.assertTrue(state.getShape(h.getLevel(), at).bounds().maxY < 1, "It is outlined as it looks");
        h.succeed();
    }

    /** 0.1.11.461: the array fires all its beams in one tick. */
    @GameTest(template = "reactor_loop", batch = "tower_salvo", timeoutTicks = 120)
    public static void starArrayFiresAllAtOnce(GameTestHelper h) {
        var tower = place(h, "producer/block_sky_patrol_laser_tower", 400_000);
        setRange(h, tower, 8, 4);
        zombies(h, 8);
        List<Long> at = new ArrayList<>();
        watch(h, tower, at, 8, () -> {
            h.assertTrue(at.subList(0, 8).stream().distinct().count() == 1, "All eight in one tick: " + at);
            h.succeed();
        });
    }

    private static net.minecraft.world.item.ItemStack item(String path, int count) {
        return new net.minecraft.world.item.ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", path)), count);
    }

    /** Upgrade bay: overclockers speed volleys up and raise the per-target cost (x0.7 / x1.5 since 0.1.11.455), transformer raises the tier. */
    @GameTest(template = "reactor_loop", batch = "tower_upgrades", timeoutTicks = 120)
    public static void towerUpgradeBayAcceptsOverclockerAndTransformer(GameTestHelper h) {
        var tower = (com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity)
            place(h, "producer/block_laser_defense_tower", 250_000);
        var inv = tower.getItemHandler();
        h.assertTrue(inv.getSlots() == 5, "Tower must expose battery + 4 upgrade slots, got " + inv.getSlots());
        h.assertTrue(tower.getUpgradeSlotStart() == 1 && tower.getUpgradeSlotCount() == 4, "Upgrade range must be slots 1..4");
        h.assertTrue(!inv.isItemValid(1, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIRT)), "Dirt is not an upgrade");
        h.assertTrue(!inv.isItemValid(1, item("upgrade/ejector_upgrade", 1)), "Ejector upgrade means nothing to a tower");
        h.assertTrue(inv.isItemValid(1, item("upgrade/overclocker_upgrade", 1)), "Overclocker must fit the bay");
        h.assertTrue(inv.isItemValid(2, item("upgrade/transformer_upgrade", 1)), "Transformer upgrade must fit the bay");
        int baseTier = tower.getEffectiveCableTier().getTier();
        long baseReceive = tower.getEffectiveMaxReceive();
        inv.insertItem(1, item("upgrade/overclocker_upgrade", 2), false);
        inv.insertItem(2, item("upgrade/transformer_upgrade", 1), false);
        List<Husk> targets = zombies(h, 7);
        long start = tower.getEnergyStorageInternal().getAmount();
        // 0.1.11.155: judged on the first volley, kept when it is seen, and on the tower's own hits (its stats). The check used
        // the spend at each later tick (a first look that failed never recovered and the report gave the last volleys' spend)
        // and counted every hurt husk: the radiation zones the nuclear tests leave in the test world hurt some when the test
        // lands in one.
        long[] first = {0, 0, 0};   // EU spent, the tower's hits, tick
        h.succeedWhen(() -> {
            long spent = start - tower.getEnergyStorageInternal().getAmount();
            // 0.1.11.461: the five shots of a volley follow each other; it is complete when the fifth has hit
            long hits = hits(h, tower);
            if (first[0] == 0 && hits >= 5) {
                first[0] = spent;
                first[1] = hits;
                first[2] = h.getTick();
            }
            h.assertTrue(first[0] > 0, "Tower has not fired yet");
            if (first[0] != 5 * 1_800L) h.fail("Two overclockers must cost ceil(800*1.5^2)=1800 EU per target, the first volley seen (tick " + first[2] + ", " + first[1] + " hits) spent " + first[0]);
            if (tower.getEffectiveCableTier().getTier() != baseTier + 1) h.fail("Transformer upgrade must raise the input tier: " + baseTier + " -> " + tower.getEffectiveCableTier().getTier());
            if (tower.getEffectiveMaxReceive() <= baseReceive) h.fail("Transformer upgrade must raise the accepted packet size");
            h.assertTrue(first[1] == 5, "Overclocked tower still hits 5 per volley (the first volley seen hit " + first[1] + ")");
            CompoundTag saved = tower.saveWithoutMetadata(h.getLevel().registryAccess());
            h.assertTrue(saved.toString().contains("overclocker_upgrade"), "Upgrades must persist with the tower");
        });
    }
}
