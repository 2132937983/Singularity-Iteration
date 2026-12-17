package example.sicore;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.305 (Wingman combat A2): the roles of an attacking squad (vanguard, flanker, suppressor, guard) follow the weapons
 * and the squad order; a flanker's blow in the back does x1.25; a suppressor puts the archers first. The common classes are
 * reached by reflection.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111305GameTests {
    private Round111305GameTests() {}

    private static Class<?> roles() { return Round33GameTests.common("armory.WingmanRole"); }

    private static Object role(String name) { return Round1102GameTests.constant("armory.WingmanRole", name); }

    @SuppressWarnings("unchecked")
    private static List<Object> assign(boolean[] ranged, int[] heft) {
        try {
            var ctor = Round33GameTests.common("armory.WingmanRole$Fighter").getDeclaredConstructors()[0];
            ctor.setAccessible(true);
            List<Object> squad = new ArrayList<>();
            for (int i = 0; i < ranged.length; i++) squad.add(ctor.newInstance(ranged[i], heft[i]));
            return (List<Object>) Round33GameTests.call(roles(), "assign", squad);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static void setRole(Object w, String name) {
        try {
            var f = w.getClass().getDeclaredField("role");
            f.setAccessible(true);
            f.set(w, name == null ? null : role(name));
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    /** Sword, sword, axe, bow: the axe stays as the guard (last melee of four), the first sword leads, the bow suppresses. */
    @GameTest(template = "empty", batch = "round111305_rules", timeoutTicks = 5)
    public static void rolesFollowWeapons(GameTestHelper h) {
        List<Object> four = assign(new boolean[]{false, false, false, true}, new int[]{1, 1, 2, 0});
        h.assertTrue(four.equals(List.of(role("VANGUARD"), role("FLANKER"), role("GUARD"), role("SUPPRESSOR"))), "four: " + four);
        List<Object> three = assign(new boolean[]{false, false, true}, new int[]{1, 2, 0});
        h.assertTrue(three.equals(List.of(role("FLANKER"), role("VANGUARD"), role("SUPPRESSOR"))), "the axe leads: " + three);
        List<Object> one = assign(new boolean[]{false}, new int[]{0});
        h.assertTrue(one.equals(List.of(role("VANGUARD"))), "alone: " + one);
        List<Object> bows = assign(new boolean[]{true, true, true, true}, new int[]{0, 0, 0, 0});
        h.assertTrue(bows.equals(List.of(role("SUPPRESSOR"), role("SUPPRESSOR"), role("SUPPRESSOR"), role("GUARD"))), "four bows: " + bows);
        h.succeed();
    }

    /** In the world: an axe, a sword and a bow Wingman get vanguard, flanker and suppressor. */
    @GameTest(template = "empty", batch = "round111305_world", timeoutTicks = 20)
    public static void squadGetsItsRoles(GameTestHelper h) {
        ServerPlayer owner = Round33GameTests.survivalPlayer(h);
        Mob[] w = new Mob[3];
        net.minecraft.world.item.Item[] weapons = {Items.IRON_SWORD, Items.IRON_AXE, Items.BOW};
        for (int i = 0; i < 3; i++) {
            w[i] = (Mob) Round1102GameTests.wingman(h, owner, new Vec3(1.5 + i, 2.0, 1.5));
            w[i].setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(weapons[i]));
        }
        h.runAfterDelay(2, () -> {
            for (Mob m : w) Round33GameTests.call(m, "updateRole", owner);
            Object[] got = {Round33GameTests.call(w[0], "role"), Round33GameTests.call(w[1], "role"), Round33GameTests.call(w[2], "role")};
            h.assertTrue(got[0] == role("FLANKER") && got[1] == role("VANGUARD") && got[2] == role("SUPPRESSOR"),
                "roles " + java.util.Arrays.toString(got));
            for (Mob m : w) m.discard();
            Round33GameTests.remove(owner);
            h.succeed();
        });
    }

    /** A flanker's blow in the back of a zombie does x1.25 of the same blow from the front. */
    @GameTest(template = "empty", batch = "round111305_backstab", timeoutTicks = 20)
    public static void flankerStabsTheBack(GameTestHelper h) {
        ServerPlayer owner = Round33GameTests.survivalPlayer(h);
        Mob w = (Mob) Round1102GameTests.wingman(h, owner, new Vec3(2.5, 2.0, 1.5));
        Zombie z = EntityType.ZOMBIE.create(h.getLevel());
        z.moveTo(h.absoluteVec(new Vec3(2.5, 2, 3.5)));
        z.setNoAi(true);
        h.getLevel().addFreshEntity(z);
        h.runAfterDelay(2, () -> {
            setRole(w, "FLANKER");
            Vec3 toW = w.position().subtract(z.position());
            float facingW = (float) Math.toDegrees(Math.atan2(-toW.x, toW.z));
            z.setYHeadRot(facingW);
            h.assertTrue(!(Boolean) Round33GameTests.call(Round33GameTests.common("armory.WingmanImpact"), "behind", w, z), "the front is behind");
            z.invulnerableTime = 0;   // 0.1.11.384: the sun may have burned it just now
            float a = z.getHealth();
            z.hurt(h.getLevel().damageSources().mobAttack(w), 6);
            float front = a - z.getHealth();
            z.invulnerableTime = 0;
            z.setYHeadRot(facingW + 180);
            h.assertTrue((Boolean) Round33GameTests.call(Round33GameTests.common("armory.WingmanImpact"), "behind", w, z), "the back is not");
            float b = z.getHealth();
            z.hurt(h.getLevel().damageSources().mobAttack(w), 6);
            float back = b - z.getHealth();
            h.assertTrue(front > 5 && Math.abs(back / front - 1.25F) < 0.01F, "back " + back + ", front " + front);
            w.discard();
            z.discard();
            Round33GameTests.remove(owner);
            h.succeed();
        });
    }

    /** A suppressor scores a skeleton above a zombie at the same place; a flanker does not prefer it by that much. */
    @GameTest(template = "empty", batch = "round111305_threat", timeoutTicks = 20)
    public static void suppressorPutsArchersFirst(GameTestHelper h) {
        ServerPlayer owner = Round33GameTests.survivalPlayer(h);
        Mob w = (Mob) Round1102GameTests.wingman(h, owner, new Vec3(2.5, 2.0, 1.5));
        Zombie z = EntityType.ZOMBIE.create(h.getLevel());
        Skeleton s = EntityType.SKELETON.create(h.getLevel());
        z.moveTo(h.absoluteVec(new Vec3(1.5, 2, 3.5)));
        s.moveTo(h.absoluteVec(new Vec3(3.5, 2, 3.5)));
        for (Mob m : new Mob[]{z, s}) { m.setNoAi(true); h.getLevel().addFreshEntity(m); }
        h.runAfterDelay(2, () -> {
            Class<?> tactics = Round33GameTests.common("armory.WingmanTactics");
            setRole(w, "SUPPRESSOR");
            double sz = (Double) Round33GameTests.call(tactics, "threat", w, owner, z, null), ss = (Double) Round33GameTests.call(tactics, "threat", w, owner, s, null);
            setRole(w, "FLANKER");
            double fz = (Double) Round33GameTests.call(tactics, "threat", w, owner, z, null), fs = (Double) Round33GameTests.call(tactics, "threat", w, owner, s, null);
            h.assertTrue(ss - sz > 25 && (ss - sz) - (fs - fz) > 25, "suppressor " + (ss - sz) + ", flanker " + (fs - fz));
            for (Entity e : List.of(w, z, s)) e.discard();
            Round33GameTests.remove(owner);
            h.succeed();
        });
    }
}
