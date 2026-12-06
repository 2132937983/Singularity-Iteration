package example.sicore;

import com.miophas.singularity_iteration.core.api.item.IBatteryItem;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.326 (gun audit, batch A): each rifle its own trigger, and a player's damage a second and EU per damage stay those
 * of the number table; the fast rifle fires two bolts a press and its small bolts land through the target's hurt time; the
 * plasma gun's burst hurts a mob next to the one struck; Power adds 10 % a level to a nano arrow. The marker, the ping and
 * the spool are seen and heard in game.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111326GameTests {
    private Round111326GameTests() {}

    private static final String TOOLS = "com.miophas.singularity_iteration." + "common.item.tools.";

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", id));
    }

    private static Class<?> type(String name) {
        try {
            return Class.forName(TOOLS + name);
        } catch (ClassNotFoundException e) {
            throw new AssertionError(e);
        }
    }

    private static ItemStack charged(String id) {
        ItemStack stack = new ItemStack(item(id));
        ((IBatteryItem) stack.getItem()).setEnergy(stack, ((IBatteryItem) stack.getItem()).getMaxEnergy(stack));
        return stack;
    }

    /** A shooter inside the test area facing -x (the shared one stands in the area's edge, where a bolt hits at once). */
    private static ServerPlayer inside(GameTestHelper h) {
        ServerPlayer p = ArmoryServiceGameTests.player(h);
        Vec3 at = h.absoluteVec(new Vec3(4.5, 2, 2.5));
        p.moveTo(at.x, at.y, at.z, 90, 0);
        return p;
    }

    @GameTest(template = "empty", batch = "round111326_table", timeoutTicks = 20)
    public static void eachRifleKeepsTheTable(GameTestHelper h) {
        StringBuilder bad = new StringBuilder();
        // the plasma gun keeps its trigger (held, one shot each 12 ticks as before)
        for (String id : new String[] {"item_tool_electric_rifle", "item_tool_advanced_electric_rifle", "item_tool_tactical_laser_rifle",
                "item_tool_tachyon_disruptor"}) {
            Object gun = item(id), spec = ArmoryServiceGameTests.call(gun, "spec"), t = ArmoryServiceGameTests.call(gun, "trigger");
            double damage = ((Number) ArmoryServiceGameTests.call(spec, "damage")).doubleValue();
            int cooldown = ((Number) ArmoryServiceGameTests.call(spec, "cooldown")).intValue();
            double table = damage * Math.min(20.0 / cooldown, 2.0);
            double share = ((Number) ArmoryServiceGameTests.call(t, "share")).doubleValue();
            double bps = ((Number) ArmoryServiceGameTests.call(t, "boltsPerSecond")).doubleValue();
            boolean through = (Boolean) ArmoryServiceGameTests.call(t, "ignoreHurtTime");
            double dps = damage * share * (through ? bps : Math.min(bps, 2.0));
            if (Math.abs(dps - table) > table * 0.05) bad.append(id).append(": ").append(dps).append(" against ").append(table).append("; ");
            ItemStack stack = new ItemStack((Item) gun);
            long cost = (Long) ArmoryServiceGameTests.call(gun, "boltCost", stack, t);
            float bolt = (Float) ArmoryServiceGameTests.call(gun, "boltDamage", stack, t);
            long full = (Long) ArmoryServiceGameTests.call(gun, "shotCost", stack);
            if (Math.abs(cost / (double) bolt - full / damage) > full / damage * 0.02) bad.append(id).append(" EU per damage; ");
        }
        h.assertTrue(bad.isEmpty(), bad.toString());
        Object auto = ArmoryServiceGameTests.call(item("item_tool_electric_rifle"), "trigger");
        h.assertTrue(((Number) ArmoryServiceGameTests.call(auto, "boltsPerSecond")).floatValue() == 10F, "the electric rifle's stream");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111326_auto", timeoutTicks = 60)
    public static void theFastRifleLandsBothBolts(GameTestHelper h) {
        ServerPlayer p = inside(h);
        ItemStack rifle = charged("item_tool_electric_rifle");
        p.setItemInHand(InteractionHand.MAIN_HAND, rifle);
        p.setXRot(0);
        Mob target = EntityType.PIG.create(h.getLevel());   // no armour, does not burn
        Vec3 at = p.position().add(p.getLookAngle().scale(3));
        target.moveTo(at.x, p.getEyeY() - 0.45, at.z, 0, 0);   // a pig is low: hung at eye height
        target.setNoAi(true);
        target.setNoGravity(true);
        h.getLevel().addFreshEntity(target);
        float health = target.getHealth();
        float bolt = (Float) ArmoryServiceGameTests.call(rifle.getItem(), "boltDamage", rifle, ArmoryServiceGameTests.call(rifle.getItem(), "trigger"));
        AABB around = p.getBoundingBox().inflate(8);
        rifle.getItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        h.assertTrue(h.getLevel().getEntitiesOfClass(Projectile.class, around).size() == 1, "the first bolt");
        StringBuilder log = new StringBuilder();
        for (int d = 0; d < 5; d++) {
            int dd = d;
            h.runAfterDelay(d, () -> log.append(" t").append(dd).append(" hp ").append(target.getHealth()).append(" hurt ").append(target.hurtTime)
                .append(" src ").append(target.getLastDamageSource()).append(" bolts ").append(h.getLevel().getEntitiesOfClass(Projectile.class, around).stream()
                    .map(e -> e.position() + " v " + e.getDeltaMovement()).toList()));
        }
        h.runAfterDelay(2, () -> rifle.getItem().inventoryTick(rifle, h.getLevel(), p, 0, true));
        h.runAfterDelay(3, () -> rifle.getItem().inventoryTick(rifle, h.getLevel(), p, 0, true));   // nothing more is queued
        h.runAfterDelay(20, () -> {
            float lost = health - target.getHealth();
            h.assertTrue(Math.abs(lost - 2 * bolt) < 0.01F, "two bolts land 2 ticks apart: lost " + lost + ", a bolt " + bolt + "; target at "
                + target.position() + ", player " + p.getEyePosition() + " look " + p.getLookAngle() + ", bolts left "
                + h.getLevel().getEntitiesOfClass(Projectile.class, around).stream().map(e -> e.position().toString()).toList() + log);
            target.discard();
            p.discard();
            h.succeed();
        });
    }

    @GameTest(template = "empty", batch = "round111326_spool", timeoutTicks = 20)
    public static void theTachyonDisruptorFiresWithASpareInTheHotbar(GameTestHelper h) {
        assertSpoolFires(h, "item_tool_tachyon_disruptor", InteractionHand.MAIN_HAND, 50_000);
    }

    @GameTest(template = "empty", batch = "round111326_spool", timeoutTicks = 20)
    public static void thePlasmaLauncherFiresWithASpareInTheMainHand(GameTestHelper h) {
        assertSpoolFires(h, "item_tool_plasma_launcher", InteractionHand.OFF_HAND, 2_000);
    }

    @GameTest(template = "empty", batch = "round111326_spool", timeoutTicks = 20)
    public static void theTachyonSpoolCannotFireAReplacementGun(GameTestHelper h) {
        ServerPlayer player = inside(h);
        ItemStack held = charged("item_tool_tachyon_disruptor");
        ItemStack replacement = held.copy();
        IBatteryItem battery = (IBatteryItem) held.getItem();
        long initialEnergy = battery.getEnergy(held);
        player.setItemInHand(InteractionHand.MAIN_HAND, held);

        h.assertTrue(player.gameMode.useItem(player, h.getLevel(), held, InteractionHand.MAIN_HAND).consumesAction(),
            "the trigger starts the spool");
        h.runAfterDelay(1, () -> player.setItemInHand(InteractionHand.MAIN_HAND, replacement));
        h.runAfterDelay(4, () -> {
            player.getInventory().tick();
            var shots = h.getLevel().getEntitiesOfClass(Projectile.class, player.getBoundingBox().inflate(8),
                projectile -> projectile.getOwner() == player);
            h.assertTrue(shots.isEmpty(), "a different stack in the same hand cannot inherit a shot");
            h.assertTrue(battery.getEnergy(replacement) == initialEnergy, "the replacement keeps its charge");
            player.discard();
            h.succeed();
        });
    }

    private static void assertSpoolFires(GameTestHelper h, String id, InteractionHand hand, long cost) {
        ServerPlayer player = inside(h);
        ItemStack held = charged(id);
        ItemStack spare = held.copy();
        IBatteryItem battery = (IBatteryItem) held.getItem();
        long initialEnergy = battery.getEnergy(held);
        player.getInventory().setItem(0, spare);
        player.getInventory().selected = hand == InteractionHand.MAIN_HAND ? 1 : 0;
        player.setItemInHand(hand, held);

        h.assertTrue(player.gameMode.useItem(player, h.getLevel(), held, hand).consumesAction(), "the trigger starts the spool");
        h.runAfterDelay(1, player.getInventory()::tick);
        h.runAfterDelay(3, () -> {
            player.getInventory().tick();
            h.assertTrue(battery.getEnergy(held) == initialEnergy, "spooling should not spend EU early");
        });
        h.runAfterDelay(4, () -> {
            player.getInventory().tick();
            player.getInventory().tick();
            var shots = h.getLevel().getEntitiesOfClass(Projectile.class, player.getBoundingBox().inflate(8),
                projectile -> projectile.getOwner() == player);
            h.assertTrue(shots.size() == 1, "the held weapon fires exactly once after spooling");
            h.assertTrue(battery.getEnergy(held) == initialEnergy - cost, "only one shot is charged to the held weapon");
            h.assertTrue(battery.getEnergy(spare) == initialEnergy, "the spare keeps its charge");
            shots.forEach(Projectile::discard);
            player.discard();
            h.succeed();
        });
    }

    @GameTest(template = "empty", batch = "round111326_splash", timeoutTicks = 60)
    public static void thePlasmaGunSplashesMobs(GameTestHelper h) {
        ServerPlayer p = inside(h);
        ItemStack gun = charged("item_tool_electric_plasma_gun");
        p.setItemInHand(InteractionHand.MAIN_HAND, gun);
        p.setXRot(0);
        Vec3 ahead = p.getLookAngle();
        Mob struck = EntityType.ZOMBIE.create(h.getLevel()), beside = EntityType.ZOMBIE.create(h.getLevel());
        Vec3 at = p.position().add(ahead.scale(3));
        struck.moveTo(at.x, p.getY(), at.z, 0, 0);
        Vec3 side = at.add(new Vec3(-ahead.z, 0, ahead.x).scale(1.2));
        beside.moveTo(side.x, p.getY(), side.z, 0, 0);
        for (Mob m : List.of(struck, beside)) { m.setNoAi(true); h.getLevel().addFreshEntity(m); }
        float health = beside.getHealth();
        gun.getItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        h.runAfterDelay(20, () -> {
            h.assertTrue(struck.getHealth() < struck.getMaxHealth(), "the struck mob");
            h.assertTrue(beside.getHealth() < health, "the mob beside the struck one took no splash");
            struck.discard();
            beside.discard();
            p.discard();
            h.succeed();
        });
    }

    @GameTest(template = "empty", batch = "round111326_pure", timeoutTicks = 20)
    public static void powerAddsATenth(GameTestHelper h) {
        Class<?> hits = type("GunHits");
        float none = (Float) ArmoryServiceGameTests.call(hits, "powerScale", 0), five = (Float) ArmoryServiceGameTests.call(hits, "powerScale", 5);
        // vanilla Power V: 1 + 0.5 + 2.5 = 4 times the base of 1; now 1.5
        h.assertTrue(none == 1F && Math.abs(five * 4F - 1.5F) < 1.0E-4F, "Power scale " + none + ", " + five);
        h.succeed();
    }
}
