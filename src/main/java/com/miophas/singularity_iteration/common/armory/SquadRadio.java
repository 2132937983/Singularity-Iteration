// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.armory.WingmanCallouts.Kind;
import com.miophas.singularity_iteration.common.armory.WingmanCallouts.Line;
import com.miophas.singularity_iteration.common.armory.mind.Job;
import com.miophas.singularity_iteration.common.armory.mind.Radio;
import com.miophas.singularity_iteration.core.runtime.state.ServerState;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * 0.1.11.451: the squad radio of one owner. Everything said on it goes through {@link Radio}: one at a time, the pressing word first,
 * asked again whether it is true right before it is sent. What only the squad as a whole can know is found here from what its members
 * really do: that another one took over the guard, and that all are back.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID)
public final class SquadRadio {
    private static final Map<UUID, SquadRadio> BY_OWNER = ServerState.byPlayer();

    /** Ticks a guard must have held its place to count, and within which its place must be taken for that to be a relief. */
    private static final int HELD = 20, TAKEN = 160;
    /** All are back: this close to the owner for so long, after one was this far away. */
    private static final double BACK = 14, AWAY = 24;
    private static final int STAYS = 40, AWAY_FOR = 60;

    /** @param told runs when it is really said */
    private record Word(Line line, Runnable told) {}
    private static final Runnable NOTHING = () -> {};
    private final Radio<Word> radio = new Radio<>();
    /** The last words, the newest first: for {@code /… wingman why} and the tests. */
    private final Deque<Said> said = new ArrayDeque<>();
    public record Said(long at, Line line) {}
    private static final int REMEMBERS = 12;
    /** Who guards the owner since when; who fell out of it when. */
    private final Map<Integer, Long> guards = new HashMap<>();
    private long lostAt = Long.MIN_VALUE / 2;
    private int lost;
    private long awaySince = Long.MIN_VALUE, backSince = Long.MIN_VALUE;
    private boolean scattered;
    /** Who was in the squad when it was scattered. */
    private final Set<Integer> members = new HashSet<>();

    static SquadRadio of(ServerPlayer owner) { return BY_OWNER.computeIfAbsent(owner.getUUID(), u -> new SquadRadio()); }

    /** The words of the suit itself, or of the squad as one: no Wingman says them. */
    public static void suit(ServerPlayer owner, Kind kind, BooleanSupplier still, Object... args) {
        of(owner).say(owner, kind, 0, -1, still, args);
    }

    boolean say(ServerPlayer owner, Kind kind, int who, int body, BooleanSupplier still, Object... args) { return say(owner, kind, who, body, still, NOTHING, args); }

    boolean say(ServerPlayer owner, Kind kind, int who, int body, BooleanSupplier still, Runnable told, Object... args) {
        long now = owner.level().getGameTime();
        Component text = Component.translatable(kind.key(), args);
        boolean taken = radio.offer(new Radio.Call<>(new Word(new Line(text, kind.urgent(), kind.ordinal(), who, body), told), kind.weight, kind.about + who, kind.name() + who,
            now + kind.lasts, still), now);
        if (taken) speak(owner, now);
        return taken;
    }

    private void speak(ServerPlayer owner, long now) {
        Radio.Call<Word> call = radio.next(now);
        if (call == null) return;
        Line line = call.what().line();
        said.addFirst(new Said(now, line));
        if (said.size() > REMEMBERS) said.removeLast();
        send(owner, line);
        call.what().told().run();
    }

    /** What was said on the radio of {@code owner}, the newest first. */
    public static List<Said> said(ServerPlayer owner) { return List.copyOf(of(owner).said); }

    static void send(ServerPlayer owner, Line line) {
        if (owner.connection != null && owner.connection.hasChannel(Line.TYPE)) PacketDistributor.sendToPlayer(owner, line);
    }

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        for (var e : BY_OWNER.entrySet()) {
            if (e.getValue().radio.idle()) continue;
            ServerPlayer owner = event.getServer().getPlayerList().getPlayer(e.getKey());
            if (owner != null) e.getValue().speak(owner, owner.level().getGameTime());
        }
    }

    // ------------------------------------------------------------------ what the squad as a whole does

    /** Once a tick, after the squad has thought. */
    void watch(ServerPlayer owner, WingmanSquad squad, List<WingmanEntity> here, long now) {
        relief(owner, squad, here, now);
        back(owner, squad, here, now);
    }

    /** A guard fell out (shot down, sent home, too badly hurt), and another one stands in its place. */
    private void relief(ServerPlayer owner, WingmanSquad squad, List<WingmanEntity> here, long now) {
        guards.entrySet().removeIf(g -> {
            WingmanEntity w = owner.level().getEntity(g.getKey()) instanceof WingmanEntity one ? one : null;
            boolean out = w == null || w.state() != WingmanEntity.ACTIVE || w.duty.withdrawing();
            if (out && w != null && now - g.getValue() >= HELD) {
                lost = w.callsign();
                lostAt = now;
            }
            return out || squad.ally(w).job().kind() != Job.Kind.GUARD;
        });
        for (WingmanEntity w : here) {
            if (w.duty.withdrawing() || squad.ally(w).job().kind() != Job.Kind.GUARD) continue;
            long since = guards.computeIfAbsent(w.getId(), id -> now);
            if (since < lostAt || now - since < HELD || now - lostAt > TAKEN || w.callsign() == lost) continue;
            lostAt = Long.MIN_VALUE / 2;
            WingmanCallouts.say(w, Kind.RELIEF, () -> guards.containsKey(w.getId()), WingmanCallouts.unit(lost));
        }
    }

    /** They were all over the place, now every one of them is at its owner's side and nobody hunts. */
    private void back(ServerPlayer owner, WingmanSquad squad, List<WingmanEntity> here, long now) {
        double most = 0;
        boolean calm = true;
        for (WingmanEntity w : here) {
            most = Math.max(most, w.distanceTo(owner));
            Job.Kind job = squad.ally(w).job().kind();
            calm &= !job.hunts() && job != Job.Kind.CATCH && job != Job.Kind.TOW && !w.duty.busy() && w.target == null;
        }
        if (most > AWAY) {
            if (awaySince == Long.MIN_VALUE) awaySince = now;
            if (now - awaySince >= AWAY_FOR) scattered = true;
        } else awaySince = Long.MIN_VALUE;
        // "All" are those that were out: when one of them does not come back, nobody says so.
        Set<Integer> fit = new HashSet<>();
        for (WingmanEntity w : WingmanService.of(owner)) if (w.state() == WingmanEntity.ACTIVE) fit.add(w.getId());
        if (!scattered) members.clear();
        else if (members.isEmpty()) members.addAll(fit);
        else if (!fit.containsAll(members)) { scattered = false; members.clear(); awaySince = Long.MIN_VALUE; }
        // One that still falls, or flies home hurt, is not back; and one alone is no squad.
        boolean all = here.size() >= 2 && calm && most <= BACK && WingmanService.of(owner).stream().allMatch(w -> w.state() == WingmanEntity.ACTIVE);
        if (!all) { backSince = Long.MIN_VALUE; return; }
        if (backSince == Long.MIN_VALUE) backSince = now;
        if (!scattered || now - backSince < STAYS) return;
        scattered = false;
        say(owner, Kind.ALL_BACK, 0, -1, () -> backSince != Long.MIN_VALUE);
    }
}
