package sitest.content;

import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** 0.1.11.426 (a squad that fights by itself): the dash stab hits from above, a Wingman answers its attacker, the guard joins in, and four clear a crowd in time. */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class WingmanMeleeGameTests {
    private WingmanMeleeGameTests() {}

    private static final Vec3 OWNER = new Vec3(12.5, 1, 3.5);

    /** A husk (it does not burn) with {@code health}; {@code speed} 0: it stays where it is. */
    /** Removes the mobs that earlier tests left around this one (a Wingman without room at its target goes for them). Only in a batch of its own. */
    static void alone(GameTestHelper h) {
        var around = new net.minecraft.world.phys.AABB(h.absolutePos(BlockPos.ZERO)).inflate(96);
        h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, around).forEach(net.minecraft.world.entity.Entity::discard);
    }

    static Zombie husk(GameTestHelper h, Vec3 rel, double health, boolean still) {
        Zombie z = EntityType.HUSK.create(h.getLevel());
        z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        z.setHealth((float) health);
        if (still) {
            z.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            z.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(0);
            z.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        }
        z.setBaby(false);
        z.setPersistenceRequired();
        Vec3 at = h.absoluteVec(rel);
        z.moveTo(at.x, at.y, at.z, 0, 0);
        h.getLevel().addFreshEntity(z);
        return z;
    }

    static void end(GameTestHelper h, ServerPlayer owner, List<Zombie> mobs, WingmanEntity... squad) {
        for (WingmanEntity w : squad) w.discard();
        for (Zombie z : mobs) z.discard();
        h.getLevel().getServer().getPlayerList().remove(owner);
    }

    /** Upkeep for the test (there is no Armory: a Wingman without a target would fly home after 5 s). */
    private static void charge(WingmanEntity w) {
        try {
            var part = WingmanEntity.class.getDeclaredField("upkeep");
            part.setAccessible(true);
            var reserve = part.getType().getDeclaredField("reserve");
            reserve.setAccessible(true);
            reserve.setLong(part.get(w), 1_000_000);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("charge", e);
        }
    }

    /** A dash stab begun four blocks above the target comes down on it (it flew over its head). */
    @GameTest(template = "arena", timeoutTicks = 200, batch = "wingman_dash")
    public static void aDashFromAboveHits(GameTestHelper h) {
        ServerPlayer owner = WingmanAttackSlotGameTests.owner(h, OWNER);
        Zombie z = husk(h, new Vec3(12.5, 2, 14.5), 1000, true);
        WingmanEntity w = WingmanAttackSlotGameTests.deploy(h, owner, new Vec3(12.5, 5, 4.5));
        int[] dashes = {0}, hits = {0}, since = {-1};      // dashes: those that came to their end within the test
        float[] before = {0};
        StringBuilder miss = new StringBuilder();
        boolean[] dashing = {false};
        h.onEachTick(() -> {
            boolean now = w.action() == com.miophas.singularity_iteration.common.armory.WingmanStrikes.Action.DASH;
            if (now && !dashing[0] && since[0] >= 0) { dashes[0]++; miss.append(" [cut short]"); }
            if (now && !dashing[0]) { since[0] = 0; before[0] = z.getHealth(); }
            dashing[0] = now;
            if (since[0] >= 0 && ++since[0] == 8) { dashes[0]++; if (z.getHealth() < before[0]) hits[0]++; else miss.append(String.format(" [%.1f %.1f %.1f]", w.getX() - z.getX(), w.getY() - z.getY(), w.getZ() - z.getZ())); since[0] = -1; }
            if (h.getTick() == 190) {
                end(h, owner, List.of(z), w);
                h.assertTrue(dashes[0] > 0 && hits[0] == dashes[0], hits[0] + " of " + dashes[0] + " dash stabs hit, missed from" + miss);
                h.succeed();
            }
        });
    }

    /**
     * A Wingman that waits its turn at one mob turns on another that hits it. The first mob goes for another Wingman all the
     * time: from a mob that is on itself no other one draws it off, by design.
     */
    @GameTest(template = "arena", timeoutTicks = 260, batch = "wingman_answer")
    public static void aWingmanAnswersItsAttacker(GameTestHelper h) {
        alone(h);
        ServerPlayer owner = WingmanAttackSlotGameTests.owner(h, OWNER);
        List<Zombie> mobs = new ArrayList<>(List.of(husk(h, new Vec3(12.5, 2, 13.5), 1000, true)));
        WingmanEntity[] w = new WingmanEntity[3];
        for (int i = 0; i < 3; i++) w[i] = WingmanAttackSlotGameTests.deploy(h, owner, new Vec3(8.5 + i * 2.5, 4, 4.5));
        WingmanEntity[] victim = {null};
        long[] at = {0};
        h.onEachTick(() -> {
            if (victim[0] == null) {
                if (h.getTick() < 80) return;
                for (WingmanEntity x : w) if (x.slots.waiting()) victim[0] = x;
                if (victim[0] == null) return;
                mobs.get(0).setTarget(victim[0] == w[0] ? w[1] : w[0]);
                Zombie b = husk(h, new Vec3(0, 2, 0), 1000, true);
                b.moveTo(victim[0].getX(), b.getY(), victim[0].getZ(), 0, 0);
                b.setTarget(victim[0]);
                victim[0].hurt(h.getLevel().damageSources().mobAttack(b), 1);
                mobs.add(b);
                at[0] = h.getTick();
                return;
            }
            mobs.get(0).setTarget(victim[0] == w[0] ? w[1] : w[0]);
            if (victim[0].lockedTargetId() == mobs.get(1).getId()) {
                end(h, owner, mobs, w);
                h.succeed();
            } else if (h.getTick() - at[0] > 20) {
                end(h, owner, mobs, w);
                h.fail("hit a second ago and still on another mob");
            }
        });
    }

    /** The guard of a squad of four fights while nothing goes for the owner, and is at the owner's attacker when something does. */
    @GameTest(template = "arena", timeoutTicks = 300, batch = "wingman_guard")
    public static void theGuardFightsUntilTheOwnerIsThreatened(GameTestHelper h) {
        ServerPlayer owner = WingmanAttackSlotGameTests.owner(h, OWNER);
        List<Zombie> mobs = new ArrayList<>(List.of(husk(h, new Vec3(12.5, 2, 14.5), 1000, true)));
        WingmanEntity[] w = new WingmanEntity[4];
        for (int i = 0; i < 4; i++) w[i] = WingmanAttackSlotGameTests.deploy(h, owner, new Vec3(8.5 + i * 2.5, 4, 4.5));
        h.onEachTick(() -> {
            WingmanEntity guard = null;
            for (WingmanEntity x : w) if (x.duty.role() == com.miophas.singularity_iteration.common.armory.WingmanRole.GUARD) guard = x;
            if (h.getTick() == 70) {
                h.assertTrue(guard != null, "no guard in a squad of four");
                h.assertTrue(guard.lockedTargetId() == mobs.get(0).getId(), "the guard looks on");
                mobs.add(husk(h, new Vec3(12.5, 2, 5.5), 1000, true));
            }
            if (h.getTick() >= 70) mobs.get(1).setTarget(owner);
            if (h.getTick() == 110) {
                int on = guard == null ? -1 : guard.lockedTargetId(), want = mobs.get(1).getId();
                end(h, owner, mobs, w);
                h.assertTrue(on == want, "the guard is not at the owner's attacker " + on + " want " + want + " " + Arrays.stream(w).map(x -> x.duty.role() + "/" + x.lockedTargetId() + "/" + x.activity()).toList());
                h.succeed();
            }
        });
    }

    /** Four Wingmen with iron swords clear eight husks without their owner's help (about 10 s; it took about 16). */
    @GameTest(template = "arena", timeoutTicks = 400, batch = "wingman_clear")
    public static void fourClearACrowd(GameTestHelper h) {
        ServerPlayer owner = WingmanAttackSlotGameTests.owner(h, OWNER);
        WingmanEntity[] w = new WingmanEntity[4];
        for (int i = 0; i < 4; i++) {
            w[i] = WingmanAttackSlotGameTests.deploy(h, owner, new Vec3(8.5 + i * 2.5, 4, 4.5));
            w[i].setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            w[i].setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
            charge(w[i]);
        }
        List<Zombie> mobs = new ArrayList<>();
        for (int i = 0; i < 8; i++) mobs.add(husk(h, new Vec3(4 + i * 2.2, 2, 12 + i % 3 * 3.5), 20, false));
        h.onEachTick(() -> {
            long left = mobs.stream().filter(Zombie::isAlive).count();
            if (left > 0 && h.getTick() < 300) return;
            String squad = Arrays.stream(w).map(x -> x.activity() + "/" + x.getHealth()).toList().toString();
            end(h, owner, mobs, w);
            h.assertTrue(left == 0, left + " of 8 husks left after 15 s: " + squad);
            h.succeed();
        });
    }
}
