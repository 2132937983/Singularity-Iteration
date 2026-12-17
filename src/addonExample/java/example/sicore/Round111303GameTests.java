package example.sicore;

import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.303 (Wingman combat batch 2): the owner's call is taken by at most two blades and the third goes for another threat;
 * a blow on the mob the owner just hit is a combo (x1.3); heavy blows stagger (a staggered mob's blows do nothing, a boss is
 * not staggered); shots are aimed and spread wider the farther; the volley hits as hard as the weapon. The common classes
 * are reached by reflection.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111303GameTests {
    private Round111303GameTests() {}

    private static Class<?> entity() { return Round33GameTests.common("armory.WingmanEntity"); }

    private static Class<?> impact() { return Round33GameTests.common("armory.WingmanImpact"); }

    private static Object field(Object o, String name) {
        try {
            var f = o.getClass().getDeclaredField(name);
            f.setAccessible(true);
            return f.get(o);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(name, e);
        }
    }

    private static Zombie zombie(GameTestHelper h, double x, double z) {
        Zombie m = EntityType.ZOMBIE.create(h.getLevel());
        m.moveTo(h.absoluteVec(new Vec3(x, 2, z)));
        m.setNoAi(true);
        h.getLevel().addFreshEntity(m);
        return m;
    }

    /** Three sword Wingmen, the owner hits one zombie: the two nearest take it, the third the other zombie. */
    @GameTest(template = "empty", batch = "round111303_relay", timeoutTicks = 20)
    public static void ownerCallIsTakenByTwoBlades(GameTestHelper h) {
        ServerPlayer owner = Round33GameTests.survivalPlayer(h);
        owner.moveTo(h.absoluteVec(new Vec3(1.5, 2, 1.5)));
        Zombie called = zombie(h, 4.5, 4.5), other = zombie(h, 1.5, 4.5);
        Mob[] w = new Mob[3];
        double[] x = {5.5, 4.5, 8.5};
        for (int i = 0; i < 3; i++) {
            w[i] = (Mob) Round1102GameTests.wingman(h, owner, new Vec3(x[i], 2.5, 6.5));
            w[i].setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        }
        h.runAfterDelay(2, () -> {
            owner.setLastHurtMob(called);
            for (Mob m : w) Round33GameTests.call(m, "tickOffensive", owner);
            int onCalled = 0;
            for (Mob m : w) if (field(m, "target") == called) onCalled++;
            h.assertTrue(onCalled == 2, "blades on the called zombie: " + onCalled);
            h.assertTrue(field(w[2], "target") == other, "the farthest blade takes " + field(w[2], "target"));
            for (Mob m : w) m.discard();
            Round33GameTests.remove(owner);
            h.succeed();
        });
    }

    /** A Wingman's blow on the mob its owner just hit does x1.3; on another mob it does not. */
    @GameTest(template = "empty", batch = "round111303_combo", timeoutTicks = 20)
    public static void ownerHitMakesACombo(GameTestHelper h) {
        ServerPlayer owner = Round33GameTests.survivalPlayer(h);
        Mob w = (Mob) Round1102GameTests.wingman(h, owner, new Vec3(2.5, 2.5, 2.5));
        Zombie z = zombie(h, 4.5, 2.5);
        h.runAfterDelay(2, () -> {
            z.invulnerableTime = 0;   // 0.1.11.380: the sun may have burnt it already, then only the difference counts
            float a = z.getHealth();
            z.hurt(h.getLevel().damageSources().mobAttack(w), 6);
            float normal = a - z.getHealth();
            z.invulnerableTime = 0;
            owner.setLastHurtMob(z);
            float b = z.getHealth();
            z.hurt(h.getLevel().damageSources().mobAttack(w), 6);
            float combo = b - z.getHealth();   // the same zombie, the same armour
            h.assertTrue(normal > 5 && Math.abs(combo / normal - 1.3F) < 0.01F, "combo hit took " + combo + ", plain " + normal);
            w.discard();
            Round33GameTests.remove(owner);
            h.succeed();
        });
    }

    /** A staggered zombie's blow does nothing; an iron golem (100 health) is not staggered. */
    @GameTest(template = "empty", batch = "round111303_stagger", timeoutTicks = 20)
    public static void staggerStopsBlowsButNotGiants(GameTestHelper h) {
        ServerPlayer owner = Round33GameTests.survivalPlayer(h);
        Mob w = (Mob) Round1102GameTests.wingman(h, owner, new Vec3(2.5, 2.5, 2.5));
        Zombie z = zombie(h, 4.5, 2.5);
        Zombie hitter = zombie(h, 6.5, 2.5);
        IronGolem golem = h.spawn(EntityType.IRON_GOLEM, new Vec3(1.5, 2, 6.5));
        golem.setNoAi(true);
        h.runAfterDelay(2, () -> {
            Round33GameTests.call(impact(), "stagger", w, z, 20);
            Round33GameTests.call(impact(), "stagger", w, golem, 20);
            h.assertTrue((Boolean) Round33GameTests.call(impact(), "staggered", z), "the zombie reels");
            h.assertTrue(!(Boolean) Round33GameTests.call(impact(), "staggered", golem), "the golem does not");
            float before = hitter.getHealth();
            z.doHurtTarget(hitter);
            h.assertTrue(hitter.getHealth() == before, "a staggered blow hurt: " + (before - hitter.getHealth()));
            w.discard();
            Round33GameTests.remove(owner);
            h.succeed();
        });
    }

    /** Aim times by weapon, a spread that grows with the distance, and the volley set by the weapon. */
    @GameTest(template = "empty", batch = "round111303_numbers", timeoutTicks = 20)
    public static void aimSpreadAndVolleyNumbers(GameTestHelper h) {
        h.assertTrue((Integer) Round33GameTests.call(entity(), "aimTicks", new ItemStack(Items.BOW)) == 8, "a bow aims 8 ticks");
        h.assertTrue((Integer) Round33GameTests.call(entity(), "aimTicks", new ItemStack(Items.CROSSBOW)) == 6, "a crossbow 6");
        h.assertTrue((Integer) Round33GameTests.call(entity(), "aimTicks", new ItemStack(Items.TRIDENT)) == 10, "a trident 10");
        float near = (Float) Round33GameTests.call(entity(), "spread", 2.0), far = (Float) Round33GameTests.call(entity(), "spread", 16.0);
        h.assertTrue(near < 1F && far > 2F, "spread near " + near + ", far " + far);
        ServerPlayer owner = Round33GameTests.survivalPlayer(h);
        Mob sword = (Mob) Round1102GameTests.wingman(h, owner, new Vec3(2.5, 2.5, 2.5));
        Mob bare = (Mob) Round1102GameTests.wingman(h, owner, new Vec3(5.5, 2.5, 2.5));
        Mob bow = (Mob) Round1102GameTests.wingman(h, owner, new Vec3(2.5, 2.5, 5.5));
        sword.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
        bow.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        h.runAfterDelay(2, () -> {
            double s = (Double) Round33GameTests.call(sword, "volleyFactor"), b = (Double) Round33GameTests.call(bare, "volleyFactor"),
                a = (Double) Round33GameTests.call(bow, "volleyFactor");
            h.assertTrue(Math.abs(a - 1.0) < 1e-6, "a bow volleys x1: " + a);
            h.assertTrue(s > 1.1 && s < 1.4, "a diamond sword volleys x" + s);
            h.assertTrue(Math.abs(b - 0.5) < 1e-6, "a bare hand volleys x0.5: " + b);
            for (Entity e : List.of(sword, bare, bow)) e.discard();
            Round33GameTests.remove(owner);
            h.succeed();
        });
    }
}
