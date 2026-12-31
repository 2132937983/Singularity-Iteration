// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.armory.mind.Frame;
import com.miophas.singularity_iteration.common.armory.mind.Logbook;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.450: the {@link Logbook} of the suit a Wingman flies in. The chest piece carries it: put on, it is read; taken off (to go home,
 * or onto its owner in a suit swap), it is written, with how the suit is just then: its worn parts, its health, the skills that are not
 * ready. So a suit that comes home beaten and is sent out again at once is still beaten, and none forgets its skills' waits by
 * going home.
 */
public final class WingmanLog {
    static final String KEY = "mio_icif_service";
    /** Ticks at home from no health to all of it; from a broken part to a whole one ({@link Frame#rested}). */
    static final int HEALS = 1200, MENDS = 1800;
    /** Nothing that waits, waits longer than this: a clock beyond it is from another world. */
    private static final long LONGEST = 24_000;

    private final WingmanEntity self;
    /** Null without a chest piece: there is nothing to write it in, the row of its Armory counts for it as it always did. */
    @Nullable private Logbook book;
    /** Kills of this flight that are in {@link #book}; the number of the suit whose sortie is counted. */
    private int entered, flew;
    /** It flew when the update came: what its row counted is not in the book yet. */
    private boolean older;

    WingmanLog(WingmanEntity self) { this.self = self; }

    // ---- on the gear

    /** What {@code chest} carries, or null. */
    @Nullable
    public static Logbook read(ItemStack chest) {
        if (chest.isEmpty()) return null;
        CustomData data = chest.get(DataComponents.CUSTOM_DATA);
        return data == null || !data.contains(KEY) ? null : Logbook.unpack(data.copyTag().getLongArray(KEY));
    }

    static void write(ItemStack chest, Logbook b) {
        if (!chest.isEmpty()) CustomData.update(DataComponents.CUSTOM_DATA, chest, tag -> tag.put(KEY, new LongArrayTag(b.pack())));
    }

    /** A suit that never flew gets its number. {@code temper}: what its leanings are made from. */
    static Logbook commission(ServerLevel world, long temper) {
        WingmanSorties ledger = WingmanSorties.get(world.getServer());
        Logbook b = new Logbook(ledger == null ? 1 : ledger.number(), day(world), temper);
        b.mark(Logbook.Kind.COMMISSIONED, 0, day(world));
        return b;
    }

    /** What the leanings of a suit were made from before it had a number: its row and its owner. */
    static long rowTemper(int set, @Nullable UUID owner) { return set * 7919L + (owner == null ? 0 : owner.getLeastSignificantBits()); }

    private static int day(ServerLevel world) { return (int) Math.max(0, world.getServer().overworld().getDayTime() / 24_000); }

    // ---- put on, taken off

    void on(ItemStack chest) {
        if (chest.isEmpty() || !(self.level() instanceof ServerLevel world)) return;
        book = read(chest);
        if (book == null) book = commission(world, self.getRandom().nextLong());
        if (!self.isAddedToLevel()) return;      // it is only made: out() sends it
        begin();                                 // it changes suits in the air
        mio_icif_armory home = self.loadedArmory(world);
        if (home != null && self.sortie() != null && self.sortie().equals(home.sortieOf(self.set()))) home.careerFrom(self.set(), book);
    }

    void off(ItemStack chest) {
        if (book == null) return;
        if (!chest.isEmpty()) {
            enter();
            if (flew == book.number()) book.rest(rest());      // one that did not get out is as it was
            write(chest, book);
        }
        book = null;
    }

    /** It is on its way from {@code armory}: this counts as a sortie, and it is as rested as it is. The share of its health it leaves with. */
    float out(mio_icif_armory armory) {
        if (book == null) {
            armory.recordSortie(self.set());
            self.setCareerKills(armory.career(self.set(), WingmanRank.KILL));
            return 1;
        }
        begin();
        armory.careerFrom(self.set(), book);
        return (float) health(book.rest(), self.level().getGameTime());
    }

    private void begin() {
        if (flew == book.number()) return;
        flew = book.number();
        book.add(Logbook.Count.SORTIES, 1);
        self.setCareerKills(book.get(Logbook.Count.KILLS));
        Logbook.Rest r = book.rest();
        long now = self.level().getGameTime();
        if (r == null) {      // nothing is known of it: it is whole, whatever the suit before it was (a swap in the air)
            self.frame.restore(0, 0);
            clocks(new long[WingmanSkills.CLOCKED + 1], now);
            return;
        }
        self.frame.restore(r.wear(), mended(r, now));
        clocks(r.clocks(), now);
    }

    /** Ticks at home as {@link Frame#rested} counts them; a world that repairs faster mends parts faster too. */
    private static long mended(Logbook.Rest r, long now) {
        int full = Math.min(MENDS, WingmanConfig.repairTicks());
        return full <= 0 || now < r.at() ? MENDS : Math.min(MENDS, (now - r.at()) * MENDS / full);
    }

    private static double health(@Nullable Logbook.Rest r, long now) {
        return r == null || now < r.at() ? 1 : Math.max(0.05, Math.min(1, r.health() + (now - r.at()) / (double) HEALS));
    }

    /** How well the suit of {@code chest} would fly at {@code now}: the worse of its health and its worst part, 0 to 1. */
    static double fitness(ItemStack chest, long now) {
        Logbook b = read(chest);
        return b == null || b.rest() == null ? 1 : Math.min(health(b.rest(), now), 1 - parts(b.rest(), now, false).most());
    }

    /** Ticks until its parts are fit to fly again, when it is put away as it is now. */
    int untilFit() {
        int full = Math.min(MENDS, WingmanConfig.repairTicks());
        return full <= 0 ? 0 : (int) ((long) Frame.untilFit(self.frame.packed()) * full / MENDS);
    }

    private Logbook.Rest rest() {
        long now = self.level().getGameTime();
        long[] skills = WingmanSkills.clocks(self), all = java.util.Arrays.copyOf(skills, skills.length + 1);
        all[skills.length] = self.special.rescueReady();
        return new Logbook.Rest(now, self.frame.packed(), self.getHealth() / Math.max(1, self.getMaxHealth()), all);
    }

    private void clocks(long[] at, long now) {
        int skills = WingmanSkills.CLOCKED;
        if (at.length < skills + 1) return;
        for (long t : at) if (t > now + LONGEST) return;
        WingmanSkills.clocks(self, at, now);
        self.special.rescueReady(at[skills]);
    }

    // ---- what happens

    @Nullable Logbook book() { return book; }
    /** Its number, 0 without one. */
    public int number() { return book == null ? 0 : book.number(); }
    long temper() { return book == null ? rowTemper(self.set(), self.owner()) : book.temper(); }

    /** Its kills in all, this flight's too. */
    int kills(int before) { return book == null ? before + self.kills : book.get(Logbook.Count.KILLS) + self.kills - entered; }

    private void enter() {
        book.add(Logbook.Count.KILLS, self.kills - entered);
        entered = self.kills;
    }

    void count(Logbook.Count what, int n) { if (book != null) book.add(what, n); }

    private void mark(Logbook.Kind kind, int with) {
        if (book != null && self.level() instanceof ServerLevel world) book.mark(kind, with, day(world));
    }

    void ranked(int rank) { mark(Logbook.Kind.RANKED, rank); }

    void killed(LivingEntity victim) { if (WingmanBoss.isBoss(victim)) mark(Logbook.Kind.FELLED, 0); }

    void downed() {
        count(Logbook.Count.DOWNS, 1);
        mark(Logbook.Kind.DOWNED, 0);
    }

    /** It had {@code mate} on its line until that one could fly by itself. */
    void caught(WingmanEntity mate) {
        count(Logbook.Count.MATES, 1);
        mark(Logbook.Kind.CAUGHT, mate.log.number());
        mate.log.count(Logbook.Count.CAUGHT, 1);
        mate.log.mark(Logbook.Kind.CAUGHT_BY, number());
    }

    void savedOwner() {
        count(Logbook.Count.OWNER, 1);
        mark(Logbook.Kind.SAVED_OWNER, 0);
    }

    /** Its suit is put away: the last lines. What {@code home} counted for one that flew when the update came goes in here. */
    @Nullable
    Logbook close(@Nullable mio_icif_armory home, boolean shotDown) {
        if (book == null) return null;
        if (older && home != null) {
            book.add(Logbook.Count.SORTIES, home.career(self.set(), WingmanRank.SORTIE));
            book.add(Logbook.Count.DOWNS, home.career(self.set(), WingmanRank.DOWN));
            home.careerTaken(self.set());
            older = false;
        }
        enter();
        Frame.Part worst = self.frame.parts().worst();
        if (!shotDown && self.frame.parts().failed(worst)) mark(Logbook.Kind.LIMPED_HOME, worst.ordinal());
        if (shotDown || !self.frame.parts().whole()) count(Logbook.Count.REPAIRS, 1);
        return book;
    }

    /** The parts of a suit put away as {@code r} says, at {@code now}; one that flies now ({@code flies}) is as it was written down. */
    static Frame parts(Logbook.Rest r, long now, boolean flies) { return Frame.of(flies ? r.wear() : Frame.rested(r.wear(), mended(r, now))); }

    /** Writes what is so far on {@code copy} of its chest piece: for a screen. */
    void show(ItemStack copy) {
        if (book == null || copy.isEmpty()) return;
        enter();
        book.rest(rest());
        write(copy, book);
    }

    // ---- with the Wingman, while it flies

    void save(CompoundTag tag) {
        tag.putInt("ServiceFlew", flew);
        if (book == null || !(self.level() instanceof ServerLevel)) return;
        enter();
        book.rest(rest());
        tag.putLongArray("Service", book.pack());
        if (older) tag.putBoolean("ServiceOlder", true);
    }

    /** After its gear, its set and its kills were read. */
    void load(CompoundTag tag, ItemStack chest, int careerKills) {
        entered = self.kills;      // with its chest piece on the way (a swap) too: the piece has them
        flew = tag.getInt("ServiceFlew");
        if (chest.isEmpty() || !(self.level() instanceof ServerLevel world)) return;
        book = tag.contains("Service", Tag.TAG_LONG_ARRAY) ? Logbook.unpack(tag.getLongArray("Service")) : null;
        older = tag.getBoolean("ServiceOlder");
        if (book == null) {      // it was out when 0.1.11.450 came
            book = commission(world, rowTemper(self.set(), self.owner()));
            book.add(Logbook.Count.KILLS, careerKills);
            older = true;
            entered = 0;
        }
        flew = book.number();
        if (book.rest() != null) clocks(book.rest().clocks(), self.level().getGameTime());
    }
}
