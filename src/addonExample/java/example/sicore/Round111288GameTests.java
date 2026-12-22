package example.sicore;

import com.miophas.singularity_iteration.core.prefab.item.AbstractElectricArmor;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.288: the deflector holds shield points (20, Mk.II 30). They charge when the deflector comes online, take the
 * damage after armour before the health, and refill 3 s after the last hit at 4 points a second, 4,000 EU (Mk.II
 * 3,000) per point. (Common classes by reflection.)
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111288GameTests {
    private Round111288GameTests() {}

    private static Object call(Object target, String name, Object... args) { return Round33GameTests.call(target, name, args); }

    private static Class<?> shield() { return Round33GameTests.common("suit.SuitShield"); }

    private static float points(ServerPlayer p) { return (float) call(shield(), "points", p); }

    private static ServerPlayer wearer(GameTestHelper h, int tier) {
        ServerPlayer p = Round33GameTests.survivalPlayer(h);
        ItemStack chest = Round33GameTests.charged("armor/item_armor_quantum_chestplate");
        Object unit = call(Round33GameTests.common("suit.UnitRef"), "of", Round33GameTests.unitType("deflector"));
        call(Round33GameTests.common("suit.SuitModules"), "install", chest, unit, tier);
        p.setItemSlot(EquipmentSlot.CHEST, chest);
        return p;
    }

    private static long energy(ServerPlayer p) {
        ItemStack worn = p.getItemBySlot(EquipmentSlot.CHEST);
        return ((AbstractElectricArmor) worn.getItem()).getEnergy(worn);
    }

    /** Coming online charges 20 points in 14 ticks for 80,000 EU; hits take the pool first, then the health. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void shieldChargesThenTakesDamageBeforeHealth(GameTestHelper h) {
        ServerPlayer p = wearer(h, 1);
        long before = energy(p);
        call(shield(), "tick", p);
        h.assertTrue(points(p) > 1.3F && points(p) < 1.6F, "first boot tick " + points(p));
        for (int i = 0; i < 15; i++) call(shield(), "tick", p);
        long paid = before - energy(p);
        h.assertTrue(Math.abs(points(p) - 20F) < 0.01F, "full after the boot: " + points(p));
        h.assertTrue((int) call(shield(), "max", p) == 20, "Mk.I pool " + call(shield(), "max", p));
        h.assertTrue(paid >= 80_000 && paid <= 80_020, "boot charge paid " + paid);
        p.setHealth(20);
        p.invulnerableTime = 0;
        p.hurt(h.getLevel().damageSources().cactus(), 8);
        float afterOne = points(p);
        h.assertTrue(p.getHealth() >= 19.99F, "first hit reached the health: " + p.getHealth());
        h.assertTrue(afterOne < 20F && afterOne > 10F, "first hit took " + (20 - afterOne) + " points");
        p.invulnerableTime = 0;
        p.hurt(h.getLevel().damageSources().cactus(), 40);
        h.assertTrue(points(p) == 0F, "the pool broke: " + points(p));
        h.assertTrue(p.getHealth() < 20F, "the rest reached the health");
        // a hit restarts the refill delay: ticks in the same game tick add nothing
        call(shield(), "tick", p);
        h.assertTrue(points(p) == 0F, "no refill right after a hit: " + points(p));
        Round33GameTests.remove(p);
        h.succeed();
    }

    /** With a powered full quantum suit (whose EU absorption takes all of a hit) the shield still takes the hit first. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void shieldTakesHitsBeforeAFullSuit(GameTestHelper h) {
        ServerPlayer p = wearer(h, 1);
        String[] pieces = {"helmet", "leggings", "boots"};
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        for (int i = 0; i < 3; i++) p.setItemSlot(slots[i], Round33GameTests.charged("armor/item_armor_quantum_" + pieces[i]));
        for (int i = 0; i < 16; i++) call(shield(), "tick", p);
        long before = energy(p);
        p.setHealth(20);
        p.invulnerableTime = 0;
        p.hurt(h.getLevel().damageSources().cactus(), 6);
        float left = points(p);
        Round33GameTests.remove(p);
        // the armour points (vanilla) still come first; the shield takes what is left of the 6
        h.assertTrue(left < 19.9F && left >= 14F, "the shield took " + (20 - left) + " of 6");
        h.assertTrue(p.getHealth() >= 19.99F, "health " + p.getHealth());
        h.assertTrue(before == energy(p), "the armour paid for a hit the shield took: " + (before - energy(p)) + " EU");
        h.succeed();
    }

    /** A Mk.II deflector holds 30 points and pays 3,000 EU each. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void mk2ShieldHoldsThirty(GameTestHelper h) {
        ServerPlayer p = wearer(h, 2);
        long before = energy(p);
        for (int i = 0; i < 16; i++) call(shield(), "tick", p);
        long paid = before - energy(p);
        h.assertTrue((int) call(shield(), "max", p) == 30 && Math.abs(points(p) - 30F) < 0.01F, "Mk.II pool " + points(p));
        h.assertTrue(paid >= 90_000 && paid <= 90_020, "Mk.II boot charge paid " + paid);
        // without the deflector online the pool is gone
        p.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        call(shield(), "tick", p);
        h.assertTrue((int) call(shield(), "max", p) == 0, "pool after the chest came off");
        Round33GameTests.remove(p);
        h.succeed();
    }

    /** The refill rule: nothing for 3 s after a hit, then 4 points a second; the boot charge has no delay. */
    @GameTest(template = "empty", timeoutTicks = 5)
    public static void refillRule(GameTestHelper h) {
        Class<?> s = shield();
        float boot = (float) call(s, "regenStep", 0F, 20, true, 0L);
        float wait = (float) call(s, "regenStep", 10F, 20, false, 59L);
        float go = (float) call(s, "regenStep", 10F, 20, false, 60L);
        float last = (float) call(s, "regenStep", 19.9F, 20, false, 600L);
        float full = (float) call(s, "regenStep", 20F, 20, false, 600L);
        h.assertTrue(Math.abs(boot - 20F / 14) < 1e-4, "boot step " + boot);
        h.assertTrue(wait == 0F, "step inside the delay " + wait);
        h.assertTrue(Math.abs(go - 0.2F) < 1e-4, "step after the delay " + go);
        h.assertTrue(Math.abs(last - 0.1F) < 1e-3, "step capped by the room left " + last);
        h.assertTrue(full == 0F, "step when full " + full);
        h.assertTrue((int) call(s, "maxFor", 1) == 20 && (int) call(s, "maxFor", 2) == 30 && (int) call(s, "maxFor", 0) == 0, "pool sizes");
        h.assertTrue((long) call(s, "euPerPoint", 1) == 4000L && (long) call(s, "euPerPoint", 2) == 3000L, "EU per point");
        // 0.1.11.444: the bearing of a hit at the rim of the view: x to the right, z ahead
        Class<?> fx = Round33GameTests.common("client.suit.ShieldFxRules");
        h.assertTrue(Math.abs((float) call(fx, "bearing", 0.0, 1.0)) < 1e-4 && Math.abs(Math.abs((float) call(fx, "bearing", 0.0, -1.0)) - Math.PI) < 1e-4
            && (float) call(fx, "bearing", 1.0, 0.3) > 1.2F && (float) call(fx, "bearing", -1.0, 0.3) < -1.2F, "hit bearings");
        h.succeed();
    }
}
