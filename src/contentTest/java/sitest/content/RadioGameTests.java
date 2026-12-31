package sitest.content;

import com.google.gson.JsonParser;
import com.miophas.singularity_iteration.common.armory.SquadRadio;
import com.miophas.singularity_iteration.common.armory.WingmanCallouts;
import com.miophas.singularity_iteration.common.armory.WingmanCallouts.Kind;
import com.miophas.singularity_iteration.common.armory.WingmanCallouts.Line;
import com.miophas.singularity_iteration.common.armory.WingmanCallouts.Tone;
import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.armory.WingmanRescue;
import com.miophas.singularity_iteration.common.armory.WingmanRole;
import com.miophas.singularity_iteration.common.armory.WingmanRoster;
import com.miophas.singularity_iteration.common.armory.WingmanService;
import com.miophas.singularity_iteration.common.armory.mind.Frame;
import com.miophas.singularity_iteration.common.armory.mind.Radio;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.451: the squad radio can be believed. Each word is said because of what really happened in the world, once, and not at all
 * when it did not happen or is over by the time it could be said.
 */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class RadioGameTests {
    private RadioGameTests() {}

    private static final Vec3 OWNER = new Vec3(12.5, 1, 3.5);

    private static WingmanEntity deploy(GameTestHelper h, ServerPlayer owner, Vec3 at) { return WingmanAttackSlotGameTests.deploy(h, owner, at); }
    private static ServerPlayer owner(GameTestHelper h, Vec3 at) { return WingmanAttackSlotGameTests.owner(h, at); }

    /** The number it is called by in the squad (W1). */
    private static int number(WingmanEntity w) {
        try {
            var callsign = WingmanEntity.class.getDeclaredMethod("callsign");
            callsign.setAccessible(true);
            return (int) callsign.invoke(w);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("callsign", e);
        }
    }

    /** Its owner tells it, from the panel, to be the guard: it still thinks for itself. */
    private static void guard(WingmanEntity w) {
        try {
            var lock = w.duty.getClass().getDeclaredMethod("setRoleLock", WingmanRole.class);
            lock.setAccessible(true);
            lock.invoke(w.duty, WingmanRole.GUARD);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("role", e);
        }
    }

    /** What was said, the oldest first. */
    private static List<Kind> words(ServerPlayer owner) {
        List<Kind> out = new ArrayList<>();
        for (var word : SquadRadio.said(owner)) out.addFirst(Kind.values()[word.line().kind()]);
        return out;
    }

    private static Line line(ServerPlayer owner, Kind kind) {
        for (var word : SquadRadio.said(owner)) if (word.line().kind() == kind.ordinal()) return word.line();
        return null;
    }

    /** Whether that place of the line names this one: "Number Two" is {@code unit.2}; the second of a number (two Armories) is W1b. */
    private static boolean names(Component text, int argument, int number) {
        Component said = (Component) ((TranslatableContents) text.getContents()).getArgs()[argument];
        return said.getContents() instanceof TranslatableContents unit ? unit.getKey().endsWith("." + number) : said.getString().equals(WingmanEntity.callsign(number));
    }

    // ------------------------------------------------------------------ the channel

    /** Small lines keep their distance; the pressing word goes ahead of them, and the same word is not said again at once. */
    @GameTest(template = "empty", timeoutTicks = 120)
    public static void theChannelIsNotFlooded(GameTestHelper h) {
        ServerPlayer owner = owner(h, new Vec3(1.5, 2, 1.5));
        WingmanEntity w = deploy(h, owner, new Vec3(1.5, 2, 3.5));
        h.assertTrue(WingmanCallouts.say(w, Kind.LOCK, Component.literal("a")), "a first line is held back");
        h.assertTrue(!WingmanCallouts.say(w, Kind.LOCK, Component.literal("b")), "a Wingman spoke again within 3 s");
        h.assertTrue(WingmanCallouts.say(w, Kind.HELP), "an urgent line was held back by a small one");
        for (int i = 0; i < 20; i++) h.runAtTickTime(1 + i * 4, () -> WingmanCallouts.say(w, Kind.HELP));
        h.runAtTickTime(100, () -> {
            var said = words(owner);
            WingmanMeleeGameTests.end(h, owner, List.of(), w);
            h.assertTrue(said.equals(List.of(Kind.LOCK, Kind.HELP)), "said: " + said);
            h.succeed();
        });
    }

    /** A word that is not true any more when its turn comes is not said. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void whatIsOverIsNotSaid(GameTestHelper h) {
        ServerPlayer owner = owner(h, new Vec3(1.5, 2, 1.5));
        boolean[] true_ = {true};
        SquadRadio.suit(owner, Kind.ECLIPSE_DARK, () -> true);
        SquadRadio.suit(owner, Kind.ECLIPSE_OVER, () -> true_[0]);
        h.runAtTickTime(2, () -> true_[0] = false);
        h.runAtTickTime(70, () -> {
            var said = words(owner);
            WingmanMeleeGameTests.end(h, owner, List.of());
            h.assertTrue(said.equals(List.of(Kind.ECLIPSE_DARK)), "said: " + said);
            h.succeed();
        });
    }

    /** A kill line says it is one (the client merges them, in four languages), has no tone, and a burn is only called when it hurts. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void aKillLineSaysItIsOne(GameTestHelper h) throws IOException {
        Component x = Component.literal("x");
        h.assertTrue(new Line(x, false, Kind.KILL.ordinal(), 1, 5).kill(), "a kill line is not one");
        h.assertTrue(!new Line(x, false, Kind.LOCK.ordinal(), 1, 5).kill(), "a lock line counts as a kill");
        h.assertTrue(new Line(x, false, Kind.KILL.ordinal(), 1, 5).tone() == Tone.NONE && new Line(x, false, 9999, 1, 5).tone() == Tone.NONE, "a tone for a kill, or for a kind that is not known");
        h.assertTrue(WingmanCallouts.OWNER_HURT_MIN > 1, "every burn tick is still called");
        for (String lang : new String[] {"zh_cn", "en_us", "ja_jp", "ru_ru"})
            try (var in = new InputStreamReader(Kind.class.getResourceAsStream("/assets/mio_icif/lang/" + lang + ".json"), StandardCharsets.UTF_8)) {
                var texts = JsonParser.parseReader(in).getAsJsonObject();
                h.assertTrue(texts.get("callout.mio_icif.wingman.kills").getAsString().split("%s", -1).length == 3, lang + ": the merged kill line needs the label and the count");
                for (Kind kind : Kind.values()) h.assertTrue(texts.has(kind.key()), lang + " has no " + kind.key());
                for (int i = 1; i <= 4; i++) h.assertTrue(texts.has("callout.mio_icif.wingman.unit." + i), lang + " has no name for number " + i);
            }
        h.succeed();
    }

    /** Lines that only tell what one can see have no tone: a sound on the radio means something. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void onlyNewsHasATone(GameTestHelper h) {
        for (Kind kind : Kind.values()) {
            h.assertTrue(kind.weight != Radio.Weight.ASIDE || kind.tone == Tone.NONE, kind + " chirps for a small thing");
            h.assertTrue(kind.weight != Radio.Weight.RESCUE || kind.tone != Tone.NONE, kind + " is not heard");
        }
        h.succeed();
    }

    // ------------------------------------------------------------------ what happens in the world

    /** A squad that is well, with nothing going on, has nothing to say. */
    @GameTest(template = "arena", timeoutTicks = 260, batch = "radio_quiet")
    public static void aQuietSquadIsQuiet(GameTestHelper h) {
        ServerPlayer owner = owner(h, OWNER);
        WingmanEntity a = deploy(h, owner, new Vec3(10.5, 4, 6.5)), b = deploy(h, owner, new Vec3(14.5, 4, 6.5)), c = deploy(h, owner, new Vec3(12.5, 4, 8.5));
        h.runAtTickTime(240, () -> {
            var said = words(owner);
            WingmanMeleeGameTests.end(h, owner, List.of(), a, b, c);
            h.assertTrue(said.isEmpty(), "said for nothing: " + said);
            h.succeed();
        });
    }

    /** A thruster fails, and there is nobody to fight: after 20 s it says so and really flies home. Said once. */
    @GameTest(template = "arena", timeoutTicks = 640, batch = "radio_drive")
    public static void aBrokenThrusterIsCalled(GameTestHelper h) {
        ServerPlayer owner = owner(h, OWNER);
        WingmanEntity a = deploy(h, owner, new Vec3(10.5, 4, 6.5)), b = deploy(h, owner, new Vec3(14.5, 4, 6.5));
        int who = number(b);     // it is home, and has none, at the end
        h.runAtTickTime(30, () -> b.frame.parts().worn(Frame.Part.LEFT, 1));
        int[] said = {-1, -1};
        h.onEachTick(() -> {
            if (said[0] < 0 && line(owner, Kind.BREAK_DRIVE) != null) said[0] = (int) h.getTick();
            if (said[1] < 0 && b.state() == WingmanEntity.RETURNING) said[1] = (int) h.getTick();
        });
        h.runAtTickTime(620, () -> {
            var words = words(owner);
            Line line = line(owner, Kind.BREAK_DRIVE);
            WingmanMeleeGameTests.end(h, owner, List.of(), a, b);
            h.assertTrue(said[1] > 0, "it did not fly home");
            h.assertTrue(line != null && line.who() == who && names(line.text(), 0, who), "said: " + words);
            h.assertTrue(Math.abs(said[0] - said[1]) <= 2, "said at " + said[0] + ", it left at " + said[1]);
            h.assertTrue(words.stream().filter(k -> k == Kind.BREAK_DRIVE).count() == 1, "said again: " + words);
            h.succeed();
        });
    }

    /** Two are shot down one right after the other: both are called, also when the wreck is gone before its turn comes. */
    @GameTest(template = "arena", timeoutTicks = 160, batch = "radio_down")
    public static void bothThatFallAreCalled(GameTestHelper h) {
        ServerPlayer owner = owner(h, OWNER);
        WingmanEntity a = deploy(h, owner, new Vec3(10.5, 4, 6.5)), b = deploy(h, owner, new Vec3(14.5, 4, 6.5));
        h.runAtTickTime(20, () -> a.hurt(a.damageSources().generic(), 1e6F));
        h.runAtTickTime(22, () -> b.hurt(b.damageSources().generic(), 1e6F));
        h.runAtTickTime(26, () -> { if (!b.isRemoved()) b.discard(); });
        h.runAtTickTime(130, () -> {
            var words = words(owner);
            WingmanMeleeGameTests.end(h, owner, List.of(), a, b);
            h.assertTrue(words.stream().filter(k -> k == Kind.DOWN).count() == 2, "said: " + words);
            h.succeed();
        });
    }

    /** They were far apart and come back without one: nobody says that all are back. */
    @GameTest(template = "arena", timeoutTicks = 320, batch = "radio_not_all")
    public static void withoutOneTheyAreNotAllBack(GameTestHelper h) {
        ServerPlayer owner = owner(h, OWNER);
        WingmanEntity a = deploy(h, owner, new Vec3(10.5, 4, 6.5)), b = deploy(h, owner, new Vec3(14.5, 4, 6.5)), c = deploy(h, owner, new Vec3(12.5, 4, 8.5));
        Vec3 away = h.absoluteVec(new Vec3(12.5, 30, 3.5));
        h.onEachTick(() -> {
            // held up there for 4 s, out of reach
            if (h.getTick() >= 20 && h.getTick() < 100) { c.teleportTo(away.x, away.y, away.z); c.setDeltaMovement(Vec3.ZERO); }
            if (h.getTick() == 100) c.discard();
        });
        h.runAtTickTime(300, () -> {
            var words = words(owner);
            WingmanMeleeGameTests.end(h, owner, List.of(), a, b, c);
            h.assertTrue(!words.contains(Kind.ALL_BACK), "said: " + words);
            h.succeed();
        });
    }

    /**
     * A chunk goes to sleep and wakes up again: the game tells the Wingman only the first. It is on the roster of the far ones then, and
     * back in the squad when it moves again.
     */
    @GameTest(template = "arena", timeoutTicks = 60, batch = "radio_sleep")
    public static void whoSleptInAChunkIsStillInTheSquad(GameTestHelper h) {
        ServerPlayer owner = owner(h, OWNER);
        WingmanEntity a = deploy(h, owner, new Vec3(10.5, 4, 6.5));
        h.runAtTickTime(20, () -> {
            h.assertTrue(WingmanService.of(owner).contains(a), "it was not in the squad");
            a.onRemovedFromLevel();
            h.assertTrue(!WingmanService.of(owner).contains(a), "asleep, and still in the squad");
            h.assertTrue(WingmanRoster.get(owner.server).of(owner.getUUID()).stream().anyMatch(e -> e.wingman().equals(a.getUUID())), "nobody knows where it is");
        });
        h.runAtTickTime(24, () -> {
            boolean back = WingmanService.of(owner).contains(a);
            boolean far = WingmanRoster.get(owner.server).of(owner.getUUID()).stream().anyMatch(e -> e.wingman().equals(a.getUUID()));
            WingmanMeleeGameTests.end(h, owner, List.of(), a);
            h.assertTrue(back && !far, "in the squad " + back + ", far off " + far);
            h.succeed();
        });
    }

    /** A client that hears of a jump puts the Wingman there at once: on a flight there it got stuck in a chunk that client had put away. */
    @GameTest(template = "arena", timeoutTicks = 40, batch = "radio_sleep")
    public static void aJumpIsNotFlown(GameTestHelper h) {
        ServerPlayer owner = owner(h, OWNER);
        WingmanEntity a = deploy(h, owner, new Vec3(10.5, 4, 6.5));
        h.runAtTickTime(5, () -> {
            Vec3 from = a.position();
            a.lerpTo(from.x + 3, from.y, from.z, 0, 0, 3);
            boolean flies = a.position().equals(from);
            a.lerpTo(from.x, from.y + 60, from.z, 0, 0, 3);
            boolean jumps = a.position().distanceTo(from.add(0, 60, 0)) < 1e-6;
            WingmanMeleeGameTests.end(h, owner, List.of(), a);
            h.assertTrue(flies && jumps, "a step is flown " + flies + ", a jump is not " + jumps);
            h.succeed();
        });
    }

    /** The guard falls out and another one takes its place: that is said when it is so, with both names. */
    @GameTest(template = "arena", timeoutTicks = 400, batch = "radio_relief")
    public static void aReliefIsNamed(GameTestHelper h) {
        ServerPlayer owner = owner(h, OWNER);
        WingmanEntity a = deploy(h, owner, new Vec3(12.5, 3, 5.5)), b = deploy(h, owner, new Vec3(14.5, 4, 8.5));
        guard(a);
        Zombie z = WingmanMeleeGameTests.husk(h, new Vec3(12.5, 2, 18.5), 1000, true);
        int left = number(a), stays = number(b);
        h.runAtTickTime(80, () -> {
            h.assertTrue(line(owner, Kind.RELIEF) == null, "a relief before anybody fell out: " + words(owner));
            z.setTarget(a);
            a.setHealth(a.getMaxHealth() * 0.3F);
            a.hurt(h.getLevel().damageSources().mobAttack(z), a.getMaxHealth() * 0.15F);
        });
        h.runAtTickTime(84, () -> {
            h.assertTrue(a.duty.withdrawing(), "the guard stays, badly hurt");
            guard(b);
        });
        h.runAtTickTime(300, () -> {
            var words = words(owner);
            Line line = line(owner, Kind.RELIEF);
            WingmanMeleeGameTests.end(h, owner, List.of(z), a, b);
            h.assertTrue(line != null, "no relief: " + words);
            h.assertTrue(line.who() == stays && names(line.text(), 0, stays) && names(line.text(), 1, left), "the wrong names: " + line.text());
            h.assertTrue(words.stream().filter(k -> k == Kind.RELIEF).count() == 1, "said again: " + words);
            h.succeed();
        });
    }

    /** The owner falls: it is said that one comes, then that it has them, in this order, and the second only when it is so. */
    @GameTest(template = "arena", timeoutTicks = 200, batch = "radio_fall")
    public static void aFallIsCalledAndTheCatch(GameTestHelper h) {
        ServerPlayer owner = owner(h, new Vec3(12.5, 70, 12.5));
        owner.getAbilities().invulnerable = false;
        WingmanEntity a = deploy(h, owner, new Vec3(16.5, 66, 12.5)), b = deploy(h, owner, new Vec3(8.5, 72, 16.5));
        double ground = h.absoluteVec(new Vec3(0, 2, 0)).y;
        int[] at = {-1, -1};
        double[] sinks = {0, 0};
        h.onEachTick(() -> {
            // there is no client: the fall of a player, and what is asked in every tick of a player, are done here
            Vec3 v = owner.getDeltaMovement();
            boolean held = a.special.rescuing() && owner.fallDistance < 1 || b.special.rescuing() && owner.fallDistance < 1;
            double y = owner.hasEffect(net.minecraft.world.effect.MobEffects.SLOW_FALLING) || held ? Math.max(v.y, -0.4) : (v.y - 0.08) * 0.98;
            boolean down = owner.getY() + y <= ground;
            owner.setPos(owner.getX(), Math.max(ground, owner.getY() + y), owner.getZ());
            owner.setDeltaMovement(0, down ? 0 : y, 0);
            owner.setOnGround(down);
            if (!down && !held) owner.fallDistance += (float) -y;
            WingmanRescue.check(owner);
            for (int i = 0; i < 2; i++)
                if (at[i] < 0 && line(owner, i == 0 ? Kind.RESCUING : Kind.CAUGHT) != null) { at[i] = (int) h.getTick(); sinks[i] = y; }
        });
        h.runAtTickTime(180, () -> {
            var words = words(owner);
            WingmanMeleeGameTests.end(h, owner, List.of(), a, b);
            h.assertTrue(at[0] > 0, "nobody says it comes: " + words);
            h.assertTrue(at[1] > at[0], "coming at " + at[0] + ", caught at " + at[1] + ": " + words);
            h.assertTrue(sinks[1] > sinks[0], "caught at a speed of " + sinks[1] + " after " + sinks[0]);
            h.assertTrue(words.stream().filter(k -> k == Kind.RESCUING || k == Kind.CAUGHT).count() == 2, "said again: " + words);
            h.succeed();
        });
    }

    /** They were sent far away and come back: once all of them are there, and not before. */
    @GameTest(template = "arena", timeoutTicks = 500, batch = "radio_back")
    public static void allBackIsSaidWhenAllAre(GameTestHelper h) {
        ServerPlayer owner = owner(h, OWNER);
        WingmanEntity a = deploy(h, owner, new Vec3(10.5, 4, 6.5)), b = deploy(h, owner, new Vec3(14.5, 4, 6.5));
        Vec3 away = h.absoluteVec(new Vec3(12.5, 40, 3.5));
        double[] most = {-1};
        h.onEachTick(() -> {
            if (h.getTick() > 10 && h.getTick() < 90) b.setPos(away);     // held far off
            if (most[0] < 0 && line(owner, Kind.ALL_BACK) != null) most[0] = Math.max(a.distanceTo(owner), b.distanceTo(owner));
        });
        h.runAtTickTime(89, () -> h.assertTrue(line(owner, Kind.ALL_BACK) == null, "all back while one is 40 blocks off"));
        h.runAtTickTime(480, () -> {
            var words = words(owner);
            WingmanMeleeGameTests.end(h, owner, List.of(), a, b);
            h.assertTrue(most[0] >= 0 && most[0] <= 16, "said with one " + most[0] + " blocks off: " + words);
            h.assertTrue(words.stream().filter(k -> k == Kind.ALL_BACK).count() == 1, "said again: " + words);
            h.succeed();
        });
    }
}
