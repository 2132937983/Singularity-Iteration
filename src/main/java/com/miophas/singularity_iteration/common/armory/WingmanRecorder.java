// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.armory.mind.Trait;
import com.miophas.singularity_iteration.common.armory.mind.Owner;
import com.miophas.singularity_iteration.common.armory.mind.Frame;
import com.miophas.singularity_iteration.common.armory.mind.Tactics;
import com.miophas.singularity_iteration.common.armory.mind.Ally;
import com.miophas.singularity_iteration.common.armory.mind.Contact;
import com.miophas.singularity_iteration.common.armory.mind.Job;
import com.miophas.singularity_iteration.common.armory.mind.Kit;
import com.miophas.singularity_iteration.common.armory.mind.SquadMind;
import com.miophas.singularity_iteration.core.runtime.state.ServerState;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.FMLPaths;

/**
 * 0.1.11.445: for whoever looks into why a squad does what it does ({@code /mio_icif wingman}, permission level 2). {@link #report}
 * says what the squad thinks now, in lines. {@link #start} writes some seconds of a real fight to a file that
 * {@code tools/wingman_lab} plays back in three dimensions, with what the squad knew, decided and why. Nothing here runs while
 * nobody records, and nothing here changes what the squad does.
 */
public final class WingmanRecorder {
    /** Longest recording, seconds; half the width and the height of the piece of the world that goes with it, blocks. */
    public static final int LONGEST = 60;
    private static final int HALF = 48, BELOW = 12, TALL = 40;

    private static final Map<UUID, WingmanRecorder> RUNNING = ServerState.byPlayer();

    private final StringBuilder ticks = new StringBuilder(1 << 18);
    private final BlockPos origin;
    private final ServerLevel level;
    private final Map<Integer, String> kits = new LinkedHashMap<>();
    private final Map<EntityType<?>, Integer> kinds = new LinkedHashMap<>();
    private final Map<Integer, Vec3> last = new LinkedHashMap<>();
    private final String blocks;
    private int left;

    private WingmanRecorder(ServerPlayer player, WingmanSquad squad, int seconds) {
        level = player.serverLevel();
        origin = BlockPos.containing(player.getX() - HALF, player.getY() - BELOW, player.getZ() - HALF);
        left = seconds * 20;
        for (Ally a : squad.mind.squad()) {
            kits.put(a.id, a.kit.suit() + " " + a.kit.core() + " " + a.arm());
            last.put(a.id, vec(a));
        }
        blocks = blocks();
    }

    private static Vec3 vec(Ally a) { return WingmanGround.vec(a.pos); }

    /** Records the squad of {@code player} for {@code seconds}; false when it has none here, or records already. */
    public static boolean start(ServerPlayer player, int seconds) {
        WingmanSquad s = squad(player);
        if (s == null || RUNNING.containsKey(player.getUUID())) return false;
        RUNNING.put(player.getUUID(), new WingmanRecorder(player, s, Math.max(1, Math.min(LONGEST, seconds))));
        return true;
    }

    private static WingmanSquad squad(ServerPlayer player) {
        for (WingmanEntity w : WingmanService.of(player)) {
            WingmanSquad s = w.level() == player.level() ? WingmanSquad.of(w) : null;
            if (s != null && player.level().getGameTime() - s.now() < 20 && !s.mind.squad().isEmpty()) return s;
        }
        return null;
    }

    /** After the squad has thought for this tick. */
    static void tick(ServerPlayer player, WingmanSquad squad) {
        if (RUNNING.isEmpty()) return;
        WingmanRecorder r = RUNNING.get(player.getUUID());
        if (r == null) return;
        if (player.serverLevel() == r.level && r.left-- > 0) r.write(player, squad);
        else {
            RUNNING.remove(player.getUUID());
            r.save(player);
        }
    }

    // ---- the file: what tools/wingman_lab/java/lab/Trace.java writes, from the game

    private static String n(double v) {
        double r = Math.rint(v * 100) / 100;
        return r == Math.rint(r) ? Long.toString((long) r) : String.format(Locale.ROOT, "%.2f", r);
    }

    private String at(Vec3 p) { return v(p.subtract(origin.getX(), origin.getY(), origin.getZ())); }
    private static String v(Vec3 p) { return n(p.x) + "," + n(p.y) + "," + n(p.z); }

    private void write(ServerPlayer player, WingmanSquad squad) {
        SquadMind mind = squad.mind;
        long now = squad.now();
        StringBuilder o = ticks;
        o.append(o.isEmpty() ? "" : ",\n").append("{\"o\":[").append(at(player.position())).append(',').append(v(player.getViewVector(1))).append(',').append(n(player.getHealth())).append("],\"d\":[");
        String sep = "";
        for (int id : kits.keySet()) {
            o.append(sep).append('[').append(id).append(',');
            sep = ",";
            if (level.getEntity(id) instanceof WingmanEntity w && !w.isRemoved()) {
                Ally a = mind.ally(id);
                WingmanIntent doing = WingmanIntent.of(w, player);
                last.put(id, w.position());
                o.append(at(w.position())).append(',').append(v(w.getDeltaMovement())).append(',').append(n(w.getHealth() / Math.max(1, w.getMaxHealth()))).append(',')
                    .append(w.currentTarget() == null ? a.job().on() : w.currentTarget().getId()).append(",\"").append(doing.name().toLowerCase(Locale.ROOT)).append("\",\"")
                    .append(a.job().why()).append("\",\"\",").append("0,[");
                List<Vec3> path = w.nav.path();
                if (path != null) for (int i = Math.max(0, w.nav.index()), k = 0; i < path.size() && k < 12; i++, k++) o.append(k == 0 ? "" : ",").append(at(path.get(i)));
                o.append("]]");
            } else o.append(at(last.get(id))).append(",0,0,0,0,-1,\"down\",\"NOTHING\",\"\",0,[]]");
        }
        o.append("],\"m\":[");
        sep = "";
        for (Mob m : level.getEntitiesOfClass(Mob.class, new AABB(player.position(), player.position()).inflate(HALF), e -> e.isAlive() && !(e instanceof WingmanEntity))) {
            Contact c = mind.picture.get(m.getId());
            if (c == null && !WingmanSquad.concerns(m, player, squad.call())) continue;
            o.append(sep).append('[').append(m.getId()).append(',').append(kinds.computeIfAbsent(m.getType(), t -> kinds.size())).append(',').append(at(m.position())).append(',')
                .append(n(m.getHealth() / Math.max(1, m.getMaxHealth()))).append(',').append(c == null ? Contact.NOBODY : c.sight().prey()).append(',').append(c != null && c.sight().is(Contact.Sight.FUSED) ? 1 : 0).append(']');
            sep = ",";
        }
        o.append("],\"s\":[");
        sep = "";
        for (Projectile p : level.getEntitiesOfClass(Projectile.class, new AABB(player.position(), player.position()).inflate(HALF))) {
            Entity by = p.getOwner();
            o.append(sep).append('[').append(by == player || by instanceof WingmanEntity ? 1 : 0).append(',').append(at(p.position())).append(',').append(v(p.getDeltaMovement())).append(']');
            sep = ",";
        }
        o.append("],\"p\":\"").append(mind.nerve.posture()).append(' ').append(n(mind.nerve.share())).append("\",\"k\":[");
        sep = "";
        for (Contact c : mind.picture.all()) {
            o.append(sep).append('[').append(c.id).append(',').append(at(WingmanGround.vec(c.where(now)))).append(',').append(n(c.sure(now))).append(',').append(n(c.blur(now))).append(']');
            sep = ",";
        }
        o.append("],\"n\":[");
        sep = "";
        List<Integer> order = new ArrayList<>(kits.keySet());
        for (SquadMind.Note x : mind.notes()) if (x.at() == now) {
            o.append(sep).append("\"W").append(order.indexOf(x.who()) + 1).append(": ").append(word(x.from())).append(" -> ").append(word(x.to())).append(" (").append(x.to().why()).append(")\"");
            sep = ",";
        }
        o.append("]}");
    }

    private static String word(Job j) { return j.kind() + (j.on() >= 0 ? " #" + j.on() : ""); }

    /** The solid blocks round the place it starts at, as runs along x; those with a solid block on every side but these are left out. */
    private String blocks() {
        int wide = HALF * 2;
        boolean[] solid = new boolean[wide * wide * TALL];
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int y = 0; y < TALL; y++) for (int z = 0; z < wide; z++) for (int x = 0; x < wide; x++) {
            p.set(origin.getX() + x, origin.getY() + y, origin.getZ() + z);
            solid[(y * wide + z) * wide + x] = level.isLoaded(p) && !level.getBlockState(p).getCollisionShape(level, p).isEmpty();
        }
        StringBuilder w = new StringBuilder();
        for (int y = 0; y < TALL; y++) for (int z = 0; z < wide; z++) for (int x = 0; x < wide; ) {
            int row = (y * wide + z) * wide, e = x;
            if (!solid[row + x]) { x++; continue; }
            boolean inside = y > 0 && y < TALL - 1 && z > 0 && z < wide - 1;
            while (e < wide && solid[row + e]) {
                inside = inside && solid[row + e + wide * wide] && solid[row + e - wide] && solid[row + e + wide];
                e++;
            }
            if (!inside) w.append(w.isEmpty() ? "" : ",").append(x).append(',').append(y).append(',').append(z).append(',').append(e - x).append(",1");
            x = e;
        }
        return w.toString();
    }

    private void save(ServerPlayer player) {
        StringBuilder out = new StringBuilder(ticks.length() + blocks.length() + 512);
        out.append("{\"scene\":\"game\",\"what\":\"").append(level.dimension().location()).append("\",\"policy\":\"new\",\"size\":[").append(HALF * 2).append(',').append(TALL).append(',').append(HALF * 2)
            .append("],\"blocks\":[").append(blocks).append("],\"kits\":{");
        String sep = "";
        for (var e : kits.entrySet()) { out.append(sep).append('"').append(e.getKey()).append("\":\"").append(e.getValue()).append('"'); sep = ","; }
        out.append("},\"kinds\":[");
        sep = "";
        for (EntityType<?> t : kinds.keySet()) { out.append(sep).append("[\"").append(EntityType.getKey(t).getPath()).append("\",").append(n(t.getWidth())).append(',').append(n(t.getHeight())).append(']'); sep = ","; }
        out.append("],\"ticks\":[\n").append(ticks).append("]}");
        if (ticks.isEmpty()) return;
        Path file = FMLPaths.GAMEDIR.get().resolve("wingman_records").resolve(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + ".json");
        CompletableFuture.supplyAsync(() -> {
            try {
                Files.createDirectories(file.getParent());
                Files.writeString(file, out);
                return Component.translatable("command.mio_icif.wingman.saved", file.getParent().getFileName() + "/" + file.getFileName());
            } catch (IOException e) {
                return Component.translatable("command.mio_icif.wingman.not_saved", String.valueOf(e.getMessage()));
            }
        }, Util.ioPool()).thenAcceptAsync(player::sendSystemMessage, player.server);
    }

    // ---- in lines

    /** What the squad of {@code player} thinks now; empty when it has none here. */
    public static List<Component> report(ServerPlayer player) {
        WingmanSquad s = squad(player);
        List<Component> out = new ArrayList<>();
        if (s == null) return out;
        SquadMind mind = s.mind;
        long now = s.now();
        int seen = 0, guessed = 0;
        for (Contact c : mind.picture.all()) if (c.known(now) == Contact.Known.SEEN) seen++; else guessed++;
        out.add(Component.translatable("command.mio_icif.wingman.squad", mind.nerve.posture().name(), Math.round(mind.nerve.share() * 100), mind.squad().size(), seen, guessed,
            WingmanSquad.BUDGET.perTick() - WingmanSquad.BUDGET.left(now), WingmanSquad.BUDGET.perTick(), WingmanSquad.BUDGET.refused()));
        for (Ally a : mind.squad()) {
            if (!(level(player).getEntity(a.id) instanceof WingmanEntity w)) continue;
            Job j = a.job();
            Kit k = a.kit;
            WingmanIntent doing = WingmanIntent.of(w, player);
            Entity on = j.on() < 0 ? null : level(player).getEntity(j.on());
            out.add(Component.translatable("command.mio_icif.wingman.one", w.set() + 1, j.kind().name(), on == null ? "-" : on.getName(), j.why().name(), n(j.worth()),
                doing.name(), WingmanReason.of(w, doing).name(), w.activity().name(), k.suit() + "/" + k.core() + "/" + k.arm(), n(w.getDeltaMovement().length()), w.navProbe().name()));
            // 0.1.11.450: what else it could have done and what that was worth to it, and what its parts take from it
            StringBuilder other = new StringBuilder();
            for (Tactics.Option o : mind.tactics.options(a, 4)) {
                Entity e = o.on() == Owner.ID ? player : o.on() < 0 ? null : level(player).getEntity(o.on());
                other.append(other.isEmpty() ? "" : ", ").append(o.kind()).append(e == null ? "" : " " + e.getName().getString()).append(' ').append(n(o.gain()));
            }
            Frame f = w.frame.parts();
            StringBuilder worn = new StringBuilder(w.frame.stage().name());
            for (Frame.Part p : Frame.Part.values()) if (f.wear(p) > 0.02) worn.append(' ').append(p).append(' ').append(n(1 - f.wear(p)));
            Trait t = a.trait;
            out.add(Component.translatable("command.mio_icif.wingman.other", other.isEmpty() ? "-" : other.toString(), worn.toString(),
                "bold " + n(t.boldness()) + ", loyal " + n(t.loyalty()) + ", patient " + n(t.patience()) + ", guile " + n(t.guile()) + ", verve " + n(t.verve())));
        }
        for (SquadRadio.Said word : SquadRadio.said(player).stream().limit(4).toList())
            out.add(Component.translatable("command.mio_icif.wingman.said", n((now - word.at()) / 20.0), word.line().text()));
        return out;
    }

    private static ServerLevel level(ServerPlayer player) { return player.serverLevel(); }
}
