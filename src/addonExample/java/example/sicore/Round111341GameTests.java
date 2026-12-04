package example.sicore;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.341 (nano audit, N1 rules): bursts in a row can overheat, the thermal camouflage works while walking, the jammer
 * lets a creature the wearer hit turn on it, the EMP spares the wearer's side, the higher tier of a doubled unit works, and
 * a Mk.II unit gives a Wingman more than a Mk.I.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111341GameTests {
    private Round111341GameTests() {}

    private static final Class<?> CFG = Round33GameTests.common("suit.nano.NanoConfig");
    private static final Class<?> BURSTS = Round33GameTests.common("suit.nano.NanoBursts");

    private static int heat(String unit) {
        Object type = Enum.valueOf((Class) Round33GameTests.common("suit.SuitModuleType"), unit);
        Object spec = Round33GameTests.call(CFG, "burst", type);
        return ((Number) Round33GameTests.call(spec, "heat")).intValue();
    }

    @GameTest(template = "empty", batch = "round111341_heat", timeoutTicks = 20)
    public static void burstsInARowCanOverheat(GameTestHelper h) {
        // an EMP and three dashes (95 reserve, 2 s apart) against 4 heat shed a second for about 4 s
        float peak = heat("EMP_EMITTER") + 3 * heat("MYOFIBER") - 4 * 4;
        h.assertTrue(peak >= 100, "bursts in a row still cannot overheat: " + peak);
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111341_camo", timeoutTicks = 20)
    public static void thermalCamoWorksWalking(GameTestHelper h) {
        Class<?> ev = Round33GameTests.common("suit.nano.NanoEvents");
        double walk1 = (Double) Round33GameTests.call(ev, "thermalVisibility", 1, false);
        double sneak1 = (Double) Round33GameTests.call(ev, "thermalVisibility", 1, true);
        double sneak2 = (Double) Round33GameTests.call(ev, "thermalVisibility", 2, true);
        h.assertTrue(walk1 < 1 && sneak1 < walk1 && sneak2 < sneak1, "thermal camo: " + walk1 + " " + sneak1 + " " + sneak2);
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111341_jam", timeoutTicks = 40)
    public static void jammerLetsRevengeThrough(GameTestHelper h) {
        ServerPlayer p = Round33GameTests.survivalPlayer(h);
        Zombie z = h.spawn(EntityType.ZOMBIE, 2, 2, 2);
        Class<?> nano = Round33GameTests.common("suit.nano.NanoSuit");
        h.assertTrue(!(Boolean) Round33GameTests.call(nano, "jammerIgnores", z, p), "a zombie that was never hit ignores the jammer");
        z.setLastHurtByMob(p);
        h.assertTrue((Boolean) Round33GameTests.call(nano, "jammerIgnores", z, p), "a zombie the wearer hit cannot turn on it");
        z.discard();
        Round33GameTests.remove(p);
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111341_emp", timeoutTicks = 40)
    public static void empSparesTheWearersSide(GameTestHelper h) {
        ServerPlayer p = Round33GameTests.survivalPlayer(h);
        Zombie z = h.spawn(EntityType.ZOMBIE, 2, 2, 2);
        Entity w = Round1102GameTests.wingman(h, p, new Vec3(1, 0, 1));
        Arrow hostile = new Arrow(EntityType.ARROW, h.getLevel());
        hostile.setOwner(z);
        hostile.setDeltaMovement(0.5, 0, 0);
        Arrow ally = new Arrow(EntityType.ARROW, h.getLevel());
        ally.setOwner(w);
        ally.setDeltaMovement(0.5, 0, 0);
        Arrow stuck = new Arrow(EntityType.ARROW, h.getLevel());
        stuck.setOwner(z);
        stuck.setDeltaMovement(Vec3.ZERO);
        h.assertTrue(!(Boolean) Round33GameTests.call(BURSTS, "empSpares", p, (Projectile) hostile, false), "a zombie arrow in flight was spared");
        h.assertTrue((Boolean) Round33GameTests.call(BURSTS, "empSpares", p, (Projectile) ally, false), "the Wingman's arrow was erased");
        h.assertTrue((Boolean) Round33GameTests.call(BURSTS, "empSpares", p, (Projectile) stuck, false), "a stuck arrow was erased");
        IronGolem golem = h.spawn(EntityType.IRON_GOLEM, 3, 2, 3);
        golem.setPlayerCreated(true);
        h.assertTrue((Boolean) Round33GameTests.call(BURSTS, "friendly", p, (Entity) golem), "a player-built golem was stunned");
        h.assertTrue(!(Boolean) Round33GameTests.call(BURSTS, "friendly", p, (Entity) z), "a zombie counts as friendly");
        golem.discard();
        z.discard();
        w.discard();
        Round33GameTests.remove(p);
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111341_dup", timeoutTicks = 20)
    public static void higherTierOfADoubledUnitWorks(GameTestHelper h) {
        ServerPlayer p = Round33GameTests.survivalPlayer(h);
        ItemStack helmet = Round33GameTests.charged("armor/item_armor_nano_helmet");
        ItemStack chest = Round33GameTests.charged("armor/item_armor_nano_chestplate");
        h.assertTrue(Round1100GameTests.install(helmet, "SELF_REPAIR", 1), "no Mk.I self-repair on the helmet");
        h.assertTrue(Round1100GameTests.install(chest, "SELF_REPAIR", 2), "no Mk.II self-repair on the chest");
        p.setItemSlot(EquipmentSlot.HEAD, helmet);
        p.setItemSlot(EquipmentSlot.CHEST, chest);
        Object type = Enum.valueOf((Class) Round33GameTests.common("suit.SuitModuleType"), "SELF_REPAIR");
        int tier = (Integer) Round33GameTests.call(Round33GameTests.common("suit.SuitModules"), "tier", p, type);
        h.assertTrue(tier == 2, "the Mk.I hides the Mk.II: tier " + tier);
        Round33GameTests.remove(p);
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111341_wing", timeoutTicks = 20)
    public static void wingmanMk2GivesMore(GameTestHelper h) {
        Class<?> wm = Round33GameTests.common("armory.WingmanModules");
        ItemStack one = Round33GameTests.charged("armor/item_armor_nano_leggings");
        ItemStack two = Round33GameTests.charged("armor/item_armor_nano_leggings");
        Round1100GameTests.install(one, "MYOFIBER", 1);
        Round1100GameTests.install(two, "MYOFIBER", 2);
        float m1 = (Float) Round33GameTests.call(Round33GameTests.call(wm, "of", (Iterable<ItemStack>) java.util.List.of(one)), "melee");
        float m2 = (Float) Round33GameTests.call(Round33GameTests.call(wm, "of", (Iterable<ItemStack>) java.util.List.of(two)), "melee");
        h.assertTrue(m1 > 1.1F && m2 > m1, "Mk.II myofiber gives a Wingman no more: " + m1 + " / " + m2);
        h.succeed();
    }
}
