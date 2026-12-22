package sitest.content;

import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.armory.WingmanImpact;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** 0.1.11.432: the squad and what cannot be thrown: in turn, from all sides, till its stance breaks; then all at once. */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class WingmanBossGameTests {
    private WingmanBossGameTests() {}

    private static Object stance(String name, Class<?>[] types, Object... args) {
        try {
            var m = Class.forName("com.miophas.singularity_iteration.common.armory.WingmanStance").getDeclaredMethod(name, types);
            m.setAccessible(true);
            return m.invoke(null, args);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(name, e);
        }
    }

    private static float worn(LivingEntity e) { return (float) stance("worn", new Class<?>[]{LivingEntity.class}, e); }

    private static boolean broken(LivingEntity e) { return (boolean) stance("broken", new Class<?>[]{LivingEntity.class}, e); }

    private static boolean wear(WingmanEntity w, LivingEntity e, float more) {
        return (boolean) stance("wear", new Class<?>[]{WingmanEntity.class, LivingEntity.class, float.class}, w, e, more);
    }

    private record Blow(long at, int by, Vec3 side, boolean broken) { }

    @GameTest(template = "arena", timeoutTicks = 420, batch = "wingman_boss_1")
    public static void inTurnFromAllSidesThenAllAtOnce(GameTestHelper h) {
        ServerPlayer owner = WingmanAttackSlotGameTests.owner(h, new Vec3(12.5, 1, 1.5));
        Zombie z = WingmanMeleeGameTests.husk(h, new Vec3(12.5, 2, 13.5), 1000, true);
        WingmanEntity[] w = new WingmanEntity[4];
        for (int i = 0; i < 4; i++) w[i] = WingmanAttackSlotGameTests.deploy(h, owner, new Vec3(8.5 + i * 2.5, 4, 4.5));
        List<Blow> blows = new ArrayList<>();
        float[] health = {1000};
        long[] broke = {-1};
        h.onEachTick(() -> {
            long now = h.getTick();
            if (broken(z) && broke[0] < 0) {
                broke[0] = now;
                h.assertTrue(WingmanImpact.staggered(z), "its stance is broken and it can strike");
            }
            if (z.getHealth() < health[0] - 0.01F && z.getLastHurtByMob() instanceof WingmanEntity x)
                blows.add(new Blow(now, x.getId(), x.position().subtract(z.position()).multiply(1, 0, 1).normalize(), broke[0] >= 0 && now > broke[0] + 1));
            health[0] = z.getHealth();
            if ((broke[0] < 0 || now < broke[0] + 46) && now < 400) return;
            WingmanMeleeGameTests.end(h, owner, List.of(z), w);
            h.assertTrue(broke[0] >= 0, "the stance holds after " + blows.size() + " blows: " + worn(z));
            int turns = 0, others = 0, sides = 0;
            for (int i = 1; i < blows.size(); i++) {
                Blow a = blows.get(i - 1), b = blows.get(i);
                if (b.broken) break;
                turns++;
                if (a.by != b.by) others++;
                if (a.side.dot(b.side) < 0.5) sides++;
            }
            h.assertTrue(turns >= 8 && others * 10 >= turns * 8, "the same one strikes again: " + others + " changes in " + turns);
            h.assertTrue(sides * 10 >= turns * 5, "the blows come from one side: " + sides + " of " + turns);
            Set<Integer> rush = new HashSet<>();
            int hits = 0;
            for (Blow b : blows) if (b.broken) { rush.add(b.by); hits++; }
            h.assertTrue(rush.size() >= 3, "only " + rush.size() + " went in on the broken stance");
            h.assertTrue(hits >= 7, "only " + hits + " blows on the broken stance");
            h.succeed();
        });
    }

    /** The wear adds up, goes when the mob is left alone, starts over after a break; a common mob has none. */
    @GameTest(template = "arena", timeoutTicks = 260, batch = "wingman_boss_2")
    public static void aStanceComesBack(GameTestHelper h) {
        ServerPlayer owner = WingmanAttackSlotGameTests.owner(h, new Vec3(2.5, 1, 2.5));
        WingmanEntity w = WingmanAttackSlotGameTests.deploy(h, owner, new Vec3(2.5, 6, 3.5));
        w.setNoAi(true);
        Zombie boss = WingmanMeleeGameTests.husk(h, new Vec3(12.5, 2, 12.5), 1000, true), common = WingmanMeleeGameTests.husk(h, new Vec3(18.5, 2, 12.5), 20, true);
        h.assertTrue(!wear(w, common, 1000) && worn(common) == 0, "a common mob has a stance");
        h.assertTrue(!wear(w, boss, 14) && Math.abs(worn(boss) - 0.5F) < 0.01F, "half of it is " + worn(boss));
        h.runAfterDelay(50, () -> h.assertTrue(Math.abs(worn(boss) - 0.5F) < 0.01F, "it comes back at once: " + worn(boss)));
        h.runAfterDelay(140, () -> {
            h.assertTrue(worn(boss) == 0, "it does not come back: " + worn(boss));
            h.assertTrue(!wear(w, boss, 14) && wear(w, boss, 14) && broken(boss) && worn(boss) == 0, "it does not break");
            h.assertTrue(!wear(w, boss, 1000), "it breaks twice");
        });
        h.runAfterDelay(185, () -> {
            h.assertTrue(!broken(boss) && !WingmanImpact.staggered(boss), "it does not recover");
            WingmanMeleeGameTests.end(h, owner, List.of(boss, common), w);
            h.succeed();
        });
    }
}
