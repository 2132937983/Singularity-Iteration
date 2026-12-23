// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.client.hud.FlightRing;
import com.miophas.singularity_iteration.common.client.hud.HudInk;
import com.miophas.singularity_iteration.common.client.hud.Visor;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.fcs.MobTrack;
import com.miophas.singularity_iteration.common.suit.SmartGuidance;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.PacketDistributor;
import com.miophas.singularity_iteration.common.client.suit.nano.QuantumClient;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.suit.TargetRating;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumLinks;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumSynergy;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

/**
 * Smart Trajectory Guidance, HUD and lock logic (0.1.8.0).
 *
 * <p>While the unit is on and the player holds a ranged weapon, a large search frame opens in
 * the middle of the view ({@link #FRAME_W} x {@link #FRAME_H} of the screen). A hostile creature
 * (or one that attacks the player, or the last one the player hit) inside the frame, in line of
 * sight and within {@link SmartGuidance#RANGE} blocks, builds up a lock in {@link #LOCK_TICKS}
 * ticks: three arcs close in on it. A full lock is a closed ring with its number. The
 * lock decays in {@link #DECAY_TICKS} ticks outside the frame. At most
 * {@link SmartGuidance#MAX_LOCKS} locks; the client sends the locked ids when they change.
 *
 * <p>0.1.10.23 (P5): a full lock whose creature goes behind cover or out of the frame stays in
 * memory for {@link SmartGuidance#lockMemory} ticks (1 s, Mk.II 2 s) at its predicted position
 * ({@code fcs.MobTrack}, a broken ring): it is locked again at once when the creature
 * shows up inside the gate around that position, and dropped when the memory runs out, the creature
 * shows up elsewhere (a teleport) or the track keeps missing. Before, a lock was lost on the first
 * tick out of sight and took 0.6 s in the frame to come back. (P6): the locks are ordered by the
 * {@code fcs.TargetPriority} score (nearest first before), so the lock limit keeps the most
 * dangerous creatures.
 */
@OnlyIn(Dist.CLIENT)
public final class SmartGuidanceClient {
    private SmartGuidanceClient() {}

    static final float FRAME_W = 0.46F, FRAME_H = 0.36F;
    static final int LOCK_TICKS = 12, DECAY_TICKS = 6, MAX_CANDIDATES = 24;

    private static final Map<Integer, Float> PROGRESS = ClientState.perLevel(new HashMap<>());
    private static final List<Integer> LOCKED = ClientState.perLevel(new ArrayList<>());
    /** 0.1.10.23 (P5): the track of each full lock. */
    private static final Map<Integer, MobTrack> TRACKS = ClientState.perLevel(new HashMap<>());
    private static int[] sent = new int[0];
    private static boolean active;

    static boolean active() { return active; }

    static float acquisition() {
        if (!active) return 0;
        if (!LOCKED.isEmpty()) return 1;
        float best = 0;
        for (float k : PROGRESS.values()) best = Math.max(best, k);
        return best;
    }

    public static void tick(Minecraft mc, LocalPlayer player) {
        boolean on = FcsClientConfig.hudEnabled() && FcsState.active(SuitModuleType.SMART_GUIDANCE) && holdsRanged(player);
        if (!on) {
            if (active || sent.length > 0) { PROGRESS.clear(); LOCKED.clear(); TRACKS.clear(); send(new int[0]); }
            active = false;
            return;
        }
        active = true;
        var window = mc.getWindow();
        float w = window.getGuiScaledWidth(), h = window.getGuiScaledHeight();
        float x0 = w * (0.5F - FRAME_W / 2), x1 = w * (0.5F + FRAME_W / 2), y0 = h * (0.5F - FRAME_H / 2), y1 = h * (0.5F + FRAME_H / 2);
        double range = SmartGuidance.RANGE;
        List<LivingEntity> candidates = new ArrayList<>(mc.level.getEntitiesOfClass(LivingEntity.class,
            new AABB(player.position(), player.position()).inflate(range), e -> eligible(player, e)));
        candidates.sort((a, b) -> Double.compare(a.distanceToSqr(player), b.distanceToSqr(player)));
        Set<Integer> inside = new HashSet<>();
        for (int i = 0; i < candidates.size() && i < MAX_CANDIDATES; i++) {
            LivingEntity e = candidates.get(i);
            float[] p = FcsProjection.project(e.getBoundingBox().getCenter());
            if (p == null || p[0] < x0 || p[0] > x1 || p[1] < y0 || p[1] > y1 || !player.hasLineOfSight(e)) continue;
            inside.add(e.getId());
        }
        // 0.1.10.23 (P5): full locks keep a track; a creature seen again elsewhere (a teleport) loses its lock
        int memoryTicks = SmartGuidance.lockMemory(player);
        for (Iterator<Map.Entry<Integer, MobTrack>> it = TRACKS.entrySet().iterator(); it.hasNext(); ) {
            var en = it.next();
            Entity e = mc.level.getEntity(en.getKey());
            MobTrack track = en.getValue();
            if (!(e instanceof LivingEntity l) || !l.isAlive()) { it.remove(); continue; }
            if (inside.contains(en.getKey())) {
                if (track.unseen() > 0 && !track.accepts(e.getX(), e.getY(), e.getZ())) {
                    it.remove();
                    PROGRESS.remove(en.getKey());
                    inside.remove(en.getKey());
                    continue;
                }
                track.observe(e.getX(), e.getY(), e.getZ());
            } else {
                track.coast();
            }
            if (track.lost(memoryTicks)) { it.remove(); PROGRESS.put(en.getKey(), 0.99F); }
        }
        float step = 1.0F / lockTicks(player);
        for (int id : inside) PROGRESS.merge(id, step, (a, b) -> Math.min(1, a + b));
        for (Iterator<Map.Entry<Integer, Float>> it = PROGRESS.entrySet().iterator(); it.hasNext(); ) {
            var en = it.next();
            boolean alive = mc.level.getEntity(en.getKey()) instanceof LivingEntity l && l.isAlive();
            if (!alive) { it.remove(); TRACKS.remove(en.getKey()); continue; }
            if (!inside.contains(en.getKey()) && !TRACKS.containsKey(en.getKey())) {
                float next = en.getValue() - 1.0F / DECAY_TICKS;
                if (next <= 0) it.remove(); else en.setValue(next);
            }
        }
        List<Integer> locked = new ArrayList<>();
        for (var en : PROGRESS.entrySet()) {
            if (en.getValue() < 1) continue;
            locked.add(en.getKey());
            if (!TRACKS.containsKey(en.getKey()) && mc.level.getEntity(en.getKey()) instanceof LivingEntity l) {
                MobTrack track = new MobTrack(TargetRating.flies(l));
                track.observe(l.getX(), l.getY(), l.getZ());
                TRACKS.put(en.getKey(), track);
            }
        }
        // 0.1.10.23 (P6): highest priority first (nearest first when the predictor has no score)
        locked.sort((a, b) -> {
            double pa = SensorTracker.priority(a), pb = SensorTracker.priority(b);
            if (!Double.isNaN(pa) && !Double.isNaN(pb) && pa != pb) return Double.compare(pb, pa);
            var ea = mc.level.getEntity(a); var eb = mc.level.getEntity(b);
            return Double.compare(ea == null ? 1e9 : ea.distanceToSqr(player), eb == null ? 1e9 : eb.distanceToSqr(player));
        });
        int max = SmartGuidance.maxLocks(player);                     // 0.1.10.1 Mk.II and Predictive Guidance
        while (locked.size() > max) TRACKS.remove(locked.remove(locked.size() - 1));
        for (int id : locked) {
            if (!LOCKED.contains(id)) {
                mc.getSoundManager().play(SimpleSoundInstance.forUI(
                    mio_icif_sounds.FCS_LOCK.get(), 1.35F, 0.4F));
            }
        }
        lockSounds(mc, inside, locked);
        LOCKED.clear();
        LOCKED.addAll(locked);
        int[] ids = locked.stream().mapToInt(Integer::intValue).toArray();
        if (!Arrays.equals(ids, sent)) send(ids);
    }

    /**
     * 0.1.11.332: the lock sounds, this client only: a soft tick every 3 ticks while a lock builds (higher as it fills),
     * and a low note when a full lock is lost while its creature lives (the full lock keeps its {@code FCS_LOCK}).
     */
    private static void lockSounds(Minecraft mc, Set<Integer> inside, List<Integer> locked) {
        var sounds = mc.getSoundManager();
        float building = -1;
        for (int id : inside) {
            Float k = PROGRESS.get(id);
            if (k != null && k < 1) building = Math.max(building, k);
        }
        if (building >= 0 && mc.level.getGameTime() % 3 == 0)
            sounds.play(SimpleSoundInstance.forUI(
                SoundEvents.NOTE_BLOCK_HAT.value(), 1.3F + 0.6F * building, 0.12F));
        for (int id : LOCKED) {
            if (locked.contains(id) || !(mc.level.getEntity(id) instanceof LivingEntity l) || !l.isAlive()) continue;
            sounds.play(SimpleSoundInstance.forUI(
                SoundEvents.NOTE_BLOCK_BASS.value(), 0.7F, 0.3F));
            break;
        }
    }

    /**
     * 0.1.10.1: ticks to a full lock: {@link #LOCK_TICKS}, 30 % less with the Ballistic Sync synergy,
     * and 2 inside one's own time dilation (the Frozen Volley combo locks at once).
     */
    static int lockTicks(LocalPlayer player) {
        var q = QuantumClient.sync();
        if (q != null && q.dilationTicks() > 0) return 2;
        boolean sync = QuantumLinks.active(player,
            QuantumSynergy.BALLISTIC_SYNC);
        return sync ? Math.round(LOCK_TICKS * 0.7F) : LOCK_TICKS;
    }

    /** 0.1.10.1: the locked entity ids, nearest first (Ballistic Sync draws their guided paths). */
    public static List<Integer> locked() {
        return List.copyOf(LOCKED);
    }

    private static boolean eligible(LocalPlayer player, LivingEntity e) {
        if (e == player || !e.isAlive() || e.isSpectator() || player.isAlliedTo(e)) return false;
        if (e instanceof Player) return false;                                   // no player locks on the client side
        if (e instanceof Enemy) return true;
        if (e instanceof Mob mob && mob.getTarget() == player) return true;
        return e == player.getLastHurtMob() || e == player.getLastHurtByMob();
    }

    private static boolean holdsRanged(LocalPlayer player) {
        return ranged(player, player.getMainHandItem()) || ranged(player, player.getOffhandItem());
    }

    private static boolean ranged(LocalPlayer player, ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.getItem() instanceof ProjectileWeaponItem || stack.getItem() instanceof TridentItem) return true;
        return BallisticSolver.profile(player, stack) != null;
    }

    private static void send(int[] ids) {
        sent = ids;
        var connection = Minecraft.getInstance().getConnection();
        var payload = new SmartGuidance.Locks(ids);
        if (connection != null && connection.hasChannel(payload.type())) PacketDistributor.sendToServer(payload);
    }

    static {
        ClientState.onSessionEnd(() -> { sent = new int[0]; active = false; });
    }

    // ------------------------------------------------------------------ on the visor

    /** Three arcs close round what comes into the frame; closed they are the lock. Behind cover it stays as a broken ring that runs out. */
    public static void world(HudInk ink, Visor.Frame f) {
        if (!active) return;
        float w = f.view.w() * FRAME_W, h = f.view.h() * FRAME_H, x = f.cx - w / 2, y = f.cy - h / 2;
        boolean building = PROGRESS.size() > LOCKED.size();
        ink.corners(x, y, w, h, Math.min(w, h) * 0.13F, 1.2F, building ? HudInk.BLUE : HudInk.DIM, building ? 0.9F : 0.5F);
        int memoryTicks = SmartGuidance.lockMemory(f.player);
        for (var en : PROGRESS.entrySet()) {
            if (!(f.mc.level.getEntity(en.getKey()) instanceof LivingEntity e)) continue;
            MobTrack track = TRACKS.get(en.getKey());
            int at = LOCKED.indexOf(en.getKey());
            boolean memory = track != null && track.unseen() > 0 && at >= 0;
            Vec3 c = e.getPosition(f.partial);
            if (memory) {
                double[] there = new double[3];
                track.predicted(there);
                c = new Vec3(there[0], there[1], there[2]);
            }
            float[] p = FcsProjection.project(c.x, c.y + e.getBbHeight() * 0.55, c.z);
            if (p == null) continue;
            ink.push();
            ink.at(p[0], p[1]);
            if (memory) {
                float left = Mth.clamp(1 - track.unseen() / (float) memoryTicks, 0, 1);
                for (int k = 0; k < 8; k++) if (k < Math.ceil(left * 8)) ink.arc(0, 0, 8.5F, k * HudInk.TAU / 8, (k + 0.55F) * HudInk.TAU / 8, 1.2F, HudInk.BLUE, 0.45F + 0.4F * left);
            } else if (at >= 0) {
                ink.circle(0, 0, 8.5F, 1.4F, HudInk.BLUE, 1);
                ink.dot(0, 0, 1.6F, HudInk.BLUE, 1);
            } else {
                float k = en.getValue(), r = 24 - 15.5F * k, spin = ink.time * 3, open = 0.35F + 0.7F * k;
                for (int i = 0; i < 3; i++) ink.arc(0, 0, r, spin + i * HudInk.TAU / 3 - open, spin + i * HudInk.TAU / 3 + open, 1.2F, FlightRing.mix(HudInk.REST, HudInk.BLUE, k), 0.45F + 0.5F * k);
            }
            if (at >= 0) ink.digits(Integer.toString(at + 1), 12, -10, 6, 0, HudInk.BLUE, memory ? 0.6F : 1);
            ink.pop();
        }
        JammerFx.frameStatic(ink, f, x, y, x + w, y + h);   // 0.1.11.348
        float size = 5.3F, tall = ink.height(size);
        Component word = Component.translatable("hud.mio_icif.sight.lock");
        String count = LOCKED.size() + "/" + SmartGuidance.maxLocks(f.player);
        float wide = ink.width(word, size) + 4 + ink.digits(count, 5.6F), end = ink.text(word, f.cx - wide / 2, y + h + 5, size, 0, LOCKED.isEmpty() ? HudInk.DIM : HudInk.BLUE, 0.9F);
        ink.digits(count, end + 4, y + h + 5 + tall / 2 - 2.8F, 5.6F, 0, LOCKED.isEmpty() ? HudInk.DIM : HudInk.BLUE, 0.95F);
    }
}
