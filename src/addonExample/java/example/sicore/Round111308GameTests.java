package example.sicore;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.ZombifiedPiglin;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.308 (wingman audit batch 2, combat logic): a stagger cannot be chained; a staggered creeper's blast still hurts
 * (only its blows do nothing) and its fuse stays down; a calm neutral mob is no target; a rocket launcher picks no target
 * next to its owner, its blast counts as a shot and its volley as a heavy weapon. The common classes are reached by
 * reflection.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111308GameTests {
    private Round111308GameTests() {}

    private static final String IMPACT = "armory.WingmanImpact", TACTICS = "armory.WingmanTactics";

    private static Object call(Object target, String name, Object... args) { return Round33GameTests.call(target, name, args); }

    private static boolean staggered(LivingEntity e) { return (Boolean) call(Round33GameTests.common(IMPACT), "staggered", e); }

    private static void stagger(Object w, LivingEntity e, int ticks) { call(Round33GameTests.common(IMPACT), "stagger", w, e, ticks); }

    /** C6: a zombie staggered for 10 ticks cannot be staggered again 5 ticks after it recovered. */
    @GameTest(template = "empty", batch = "round111308_chain", timeoutTicks = 40)
    public static void staggerDoesNotChain(GameTestHelper h) {
        ServerPlayer owner = Round33GameTests.survivalPlayer(h);
        Mob w = (Mob) Round1102GameTests.wingman(h, owner, new Vec3(3.5, 2.5, 3.5));
        Zombie zombie = h.spawn(EntityType.ZOMBIE, new Vec3(1.5, 2, 1.5));
        zombie.setNoAi(true);
        h.runAfterDelay(1, () -> {
            stagger(w, zombie, 10);
            h.assertTrue(staggered(zombie), "not staggered");
        });
        h.runAfterDelay(16, () -> {
            h.assertTrue(!staggered(zombie), "still staggered");
            stagger(w, zombie, 10);
            h.assertTrue(!staggered(zombie), "staggered again within the grace");
            w.discard();
            Round33GameTests.remove(owner);
            h.succeed();
        });
    }

    /** C7: a staggered creeper's blow does nothing, its blast still hurts, and its fuse is held back every tick. */
    @GameTest(template = "empty", batch = "round111308_creeper", timeoutTicks = 40)
    public static void staggeredCreeperStillExplodes(GameTestHelper h) {
        ServerPlayer owner = Round33GameTests.survivalPlayer(h);
        Mob w = (Mob) Round1102GameTests.wingman(h, owner, new Vec3(3.5, 2.5, 3.5));
        Creeper creeper = h.spawn(EntityType.CREEPER, new Vec3(1.5, 2, 1.5));
        Zombie zombie = h.spawn(EntityType.ZOMBIE, new Vec3(1.5, 2, 3.5));
        creeper.setNoAi(true);
        zombie.setNoAi(true);
        h.runAfterDelay(1, () -> {
            stagger(w, creeper, 30);
            creeper.setSwellDir(1);
        });
        h.runAfterDelay(4, () -> {
            h.assertTrue(creeper.getSwellDir() < 0, "the fuse goes on: " + creeper.getSwellDir());
            float before = zombie.getHealth();
            zombie.hurt(h.getLevel().damageSources().mobAttack(creeper), 4);
            h.assertTrue(zombie.getHealth() == before, "a staggered blow hurt");
            zombie.invulnerableTime = 0;
            zombie.hurt(h.getLevel().damageSources().explosion(creeper, creeper), 4);
            h.assertTrue(zombie.getHealth() < before, "the blast did nothing");
            w.discard();
            Round33GameTests.remove(owner);
            h.succeed();
        });
    }

    /** C1, C15: a calm zombified piglin is calm; a named zombie is left alone unless it fights. */
    @GameTest(template = "empty", batch = "round111308_calm", timeoutTicks = 20)
    public static void calmMobsAreNoTargets(GameTestHelper h) {
        ServerPlayer owner = Round33GameTests.survivalPlayer(h);
        owner.moveTo(h.absoluteVec(new Vec3(4.5, 2, 4.5)));
        Mob w = (Mob) Round1102GameTests.wingman(h, owner, new Vec3(3.5, 2.5, 3.5));
        ZombifiedPiglin piglin = h.spawn(EntityType.ZOMBIFIED_PIGLIN, new Vec3(1.5, 2, 1.5));
        Zombie zombie = h.spawn(EntityType.ZOMBIE, new Vec3(1.5, 2, 3.5));
        piglin.setNoAi(true);
        zombie.setNoAi(true);
        h.runAfterDelay(1, () -> {
            Class<?> tactics = Round33GameTests.common(TACTICS);
            h.assertTrue((Boolean) call(tactics, "calm", piglin, owner), "a calm piglin is not calm");
            piglin.setPersistentAngerTarget(owner.getUUID());
            piglin.setRemainingPersistentAngerTime(400);
            h.assertTrue(!(Boolean) call(tactics, "calm", piglin, owner), "an angry piglin is calm");
            // meddles is true when the mob may be a target (0.1.11.445: was leaveAlone)
            h.assertTrue((Boolean) call(tactics, "meddles", zombie, false, false), "a plain zombie is no target");
            zombie.setCustomName(net.minecraft.network.chat.Component.literal("Pet"));
            h.assertTrue(!(Boolean) call(tactics, "meddles", zombie, false, false), "a named zombie is a target");
            h.assertTrue((Boolean) call(tactics, "meddles", zombie, false, true), "a named zombie that fights is no target");
            w.discard();
            Round33GameTests.remove(owner);
            h.succeed();
        });
    }

    /** C10, C11: a rocket launcher skips a mob by its owner; its blast is a shot; its volley is a heavy weapon's. */
    @GameTest(template = "empty", batch = "round111308_rocket", timeoutTicks = 20)
    public static void rocketBlastIsAShot(GameTestHelper h) {
        ServerPlayer owner = Round33GameTests.survivalPlayer(h);
        owner.moveTo(h.absoluteVec(new Vec3(1.5, 2, 1.5)));
        Mob w = (Mob) Round1102GameTests.wingman(h, owner, new Vec3(3.5, 2.5, 3.5));
        Zombie zombie = h.spawn(EntityType.ZOMBIE, new Vec3(2.5, 2, 1.5));
        zombie.setNoAi(true);
        h.runAfterDelay(1, () -> {
            Class<?> impact = Round33GameTests.common(IMPACT), squad = Round33GameTests.common("armory.WingmanSquad");
            owner.setLastHurtMob(zombie);
            var blast = h.getLevel().damageSources().explosion(w, w);
            h.assertTrue(!(Boolean) call(impact, "shot", w, blast), "an empty hand's blast is a shot");
            h.assertTrue((Double) call(squad, "worth", w, owner, zombie) > 0, "melee skips the zombie");
            w.setItemSlot(EquipmentSlot.MAINHAND, Round33GameTests.item("item_tool_rocket_launcher"));
            h.assertTrue((Boolean) call(impact, "shot", w, blast), "the rocket's blast is no shot");
            h.assertTrue((Double) call(squad, "worth", w, owner, zombie) == Double.NEGATIVE_INFINITY, "rockets on a mob by the owner");
            double factor = (Double) call(w, "volleyFactor");
            h.assertTrue(factor > 2, "rocket volley factor " + factor);
            w.discard();
            Round33GameTests.remove(owner);
            h.succeed();
        });
    }
}
