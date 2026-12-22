package sitest.content;

import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.armory.WingmanMoves;
import com.miophas.singularity_iteration.common.armory.WingmanMoves.Move;
import com.miophas.singularity_iteration.common.armory.WingmanStrikes;
import com.miophas.singularity_iteration.common.armory.WingmanStrikes.Action;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3f;

/** 0.1.11.428: the strikes defined once ({@link WingmanMoves}): the server's times are the motion's, the blade is where the blow lands, and no two blows spoil each other. */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class WingmanMovesGameTests {
    private WingmanMovesGameTests() {}

    private static final Action[] CUTS = {Action.MELEE_1, Action.MELEE_2, Action.MELEE_3, Action.HEAVY};
    /** The end of a sword from the hand, in model pixels: ahead is -z. */
    private static final Vector3f SWORD = new Vector3f(0, 2.5F, -14.2F);

    /** Changes with every action, also when the same one comes again. */
    private static int counter(WingmanEntity w) {
        try {
            var data = WingmanEntity.class.getDeclaredField("DATA_ACTION");
            data.setAccessible(true);
            return ((Number) w.getEntityData().get((net.minecraft.network.syncher.EntityDataAccessor<?>) data.get(null))).intValue();
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static Vector3f tip(Move m, float x, boolean left) { return WingmanMoves.weapon(m, x, left, new Vector3f(SWORD)); }

    /** The damage, the length and the hit-stop of a strike are those of its motion, and the blow lands inside the cut. */
    @GameTest(template = "arena", timeoutTicks = 5, batch = "wingman_moves")
    public static void aStrikeHasOneClock(GameTestHelper h) {
        for (Action a : Action.values()) {
            Move m = a.move;
            if (m == null) continue;
            h.assertTrue(a.animation == null, a + " still names a keyframe animation");
            h.assertTrue(a.impact == Math.round(m.hit) && a.length >= m.end, a + ": " + a.impact + " / " + a.length + " but its motion " + m.hit + " / " + m.end);
            h.assertTrue(WingmanStrikes.hitStop(a, false, false) == m.stop, a + " stops " + WingmanStrikes.hitStop(a, false, false));
        }
        for (Action a : CUTS) h.assertTrue(a.move.cutFrom() < a.move.hit && a.move.hit < a.move.cutTo(), a + " lands outside its cut");
        h.succeed();
    }

    /** As the blow lands the edge is out in front, moving fast: across for the first two cuts, down for the finisher and the heavy blow. */
    @GameTest(template = "arena", timeoutTicks = 5, batch = "wingman_moves")
    public static void theEdgeIsOnTheTargetWhenItLands(GameTestHelper h) {
        for (Action a : CUTS) {
            Vector3f at = tip(a.move, a.move.hit, false), before = tip(a.move, a.move.hit - 0.5F, false), way = new Vector3f(at).sub(before);
            h.assertTrue(at.z < -16, a + ": the edge is only " + -at.z / 16 + " blocks ahead");
            h.assertTrue(way.length() > 6, a + ": the edge moves only " + way.length() / 16 + " blocks in the last half tick");
            boolean down = a == Action.MELEE_3 || a == Action.HEAVY;
            h.assertTrue(!down || way.y > Math.abs(way.x), a + " does not come down: " + way);
        }
        float first = tip(Action.MELEE_1.move, 5.6F, false).x - tip(Action.MELEE_1.move, 4.4F, false).x, second = tip(Action.MELEE_2.move, 5.6F, false).x - tip(Action.MELEE_2.move, 4.4F, false).x;
        h.assertTrue(first * second < 0, "the second cut does not come back: " + first + " " + second);
        for (Action a : CUTS) {   // in the left hand all of it is mirrored
            Vector3f r = tip(a.move, a.move.hit, false), l = tip(a.move, a.move.hit, true);
            h.assertTrue(Math.abs(r.x + l.x) < 0.01F && Math.abs(r.y - l.y) < 0.01F && Math.abs(r.z - l.z) < 0.01F, a + " is not mirrored: " + r + " " + l);
        }
        h.succeed();
    }

    /** No part jumps inside a strike, and every cut ends in the guard the next one starts from. */
    @GameTest(template = "arena", timeoutTicks = 5, batch = "wingman_moves")
    public static void aStrikeRunsWithoutAJump(GameTestHelper h) {
        for (Action a : Action.values()) {
            Move m = a.move;
            if (m == null) continue;
            float[] last = m.pose(0);
            for (float x = 0.01F; x <= m.end; x += 0.01F) {
                float[] p = m.pose(x);
                for (int i = 0; i < p.length; i++) h.assertTrue(Math.abs(p[i] - last[i]) < 4 && Float.isFinite(p[i]), a + " jumps at " + x + " (number " + i + ")");
                last = p;
            }
        }
        float[] guard = WingmanMoves.MELEE_1.pose(0);
        for (Action a : new Action[]{Action.MELEE_1, Action.MELEE_2, Action.MELEE_3, Action.HEAVY, Action.SLAM_IMPACT}) {
            float[] end = a.move.pose(a.move.end);
            for (int i = 0; i < end.length; i++) h.assertTrue(Math.abs(end[i] - guard[i]) < 0.01F, a + " does not end in guard (number " + i + ")");
        }
        h.succeed();
    }

    /** The hit-stop holds the pose on the moment of the blow, also when the news of it comes early, and lets it creep. */
    @GameTest(template = "arena", timeoutTicks = 20, batch = "wingman_moves")
    public static void theHitStopHoldsTheBlow(GameTestHelper h) {
        ServerPlayer owner = WingmanAttackSlotGameTests.owner(h, new Vec3(12.5, 1, 3.5));
        WingmanEntity w = WingmanAttackSlotGameTests.deploy(h, owner, new Vec3(12.5, 4, 4.5));
        try {
            var act = WingmanEntity.class.getDeclaredMethod("act", Action.class);
            var tick = w.anim.getClass().getDeclaredMethod("tickAnimation");
            act.setAccessible(true);
            tick.setAccessible(true);
            tick.invoke(w.anim);
            act.invoke(w, Action.MELEE_3);
            tick.invoke(w.anim);
            w.tickCount += 5;
            w.anim.hitStop(4, 0);
            float hit = WingmanMoves.MELEE_3.hit;
            h.assertTrue(Math.abs(w.anim.sinceAction(0) - hit) < 0.01F, "stopped at " + w.anim.sinceAction(0) + ", the blow is at " + hit);
            w.tickCount += 4;
            h.assertTrue(Math.abs(w.anim.sinceAction(0) - hit - 0.2F) < 0.01F, "after the stop at " + w.anim.sinceAction(0));
            w.tickCount += 1;
            h.assertTrue(Math.abs(w.anim.sinceAction(0) - hit - 1.2F) < 0.01F, "it does not go on: " + w.anim.sinceAction(0));
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
        WingmanMeleeGameTests.end(h, owner, List.of(), w);
        h.succeed();
    }

    /** Two Wingmen on one mob do not swing so that the second blow lands while the first still protects it. */
    @GameTest(template = "arena", timeoutTicks = 260, batch = "wingman_moves_turns")
    public static void twoBlowsDoNotSpoilEachOther(GameTestHelper h) {
        ServerPlayer owner = WingmanAttackSlotGameTests.owner(h, new Vec3(12.5, 1, 3.5));
        Zombie z = WingmanMeleeGameTests.husk(h, new Vec3(12.5, 2, 13.5), 1000, true);
        WingmanEntity[] w = {WingmanAttackSlotGameTests.deploy(h, owner, new Vec3(9.5, 4, 4.5)), WingmanAttackSlotGameTests.deploy(h, owner, new Vec3(15.5, 4, 4.5))};
        int[] last = {-1, -1}, strikes = {0};
        long[] lands = {-100, -100};
        StringBuilder bad = new StringBuilder();
        h.onEachTick(() -> {
            for (int i = 0; i < 2; i++) {
                int at = counter(w[i]);
                if (at == last[i]) continue;
                last[i] = at;
                Action a = w[i].action();
                if (a != Action.MELEE_1 && a != Action.MELEE_2 && a != Action.MELEE_3 && a != Action.DASH) continue;
                lands[i] = h.getTick() + (a == Action.MELEE_3 ? Action.MELEE_1.impact : a.impact);   // the swing is chosen by the first cut's time
                strikes[0]++;
                if (Math.abs(lands[0] - lands[1]) < 9) bad.append(" ").append(h.getTick());
            }
            if (h.getTick() < 240) return;
            WingmanMeleeGameTests.end(h, owner, List.of(z), w);
            h.assertTrue(strikes[0] >= 10, "only " + strikes[0] + " strikes");
            h.assertTrue(bad.isEmpty(), "blows within the other's protection at" + bad);
            h.succeed();
        });
    }
}
