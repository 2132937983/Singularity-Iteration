// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import org.jetbrains.annotations.Nullable;
import net.minecraft.world.entity.Entity;
import com.miophas.singularity_iteration.common.armory.mind.Frame;
import com.miophas.singularity_iteration.common.armory.WingmanCallouts;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.armory.WingmanCommandPackets.Unit;
import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.armory.WingmanIntent;
import com.miophas.singularity_iteration.common.armory.WingmanMode;
import com.miophas.singularity_iteration.common.armory.WingmanOrder;
import com.miophas.singularity_iteration.common.client.hud.Bearings;
import com.miophas.singularity_iteration.common.client.hud.FlightRing;
import com.miophas.singularity_iteration.common.client.hud.HudInk;
import com.miophas.singularity_iteration.common.client.hud.Roster;
import com.miophas.singularity_iteration.common.client.hud.Visor;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.client.suit.FcsProjection;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import com.miophas.singularity_iteration.common.armory.WingmanCommandPackets;
import com.miophas.singularity_iteration.common.armory.WingmanReason;
import com.miophas.singularity_iteration.common.armory.WingmanRole;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.entity.LivingEntity;

/**
 * The squad on the visor (0.1.10.2, redrawn in 0.1.11.444), while the command link works and the wearer has Wingmen (client option
 * {@code squad_hud}): the {@link Roster} at the left edge, a sign on each Wingman in view, and its direction on the ring round the
 * aim point when it is out of view.
 */
public final class SquadHud {
    private SquadHud() {}

    /** 0.1.11.40 (U-4): every text of the HUD comes from the language files (before: English abbreviations). */
    private static String tr(String key, Object... args) {
        return Component.translatable(key, args).getString();
    }

    /** 0.1.11.302: the tick of each Wingman's last kill (by squad id), for the flash of its card. */
    private static final Map<UUID, Float> KILL_FLASH = ClientState.perSession(new HashMap<>());
    /** Ticks a card flashes after a kill. */
    static final float KILL_FLASH_TICKS = 12;

    /** 0.1.11.302 ({@code WingmanImpactFx}): the Wingman with entity id {@code entityId} killed something; its card flashes. */
    static void onKill(int entityId) {
        for (Unit u : SquadClient.units()) if (u.entityId() == entityId) KILL_FLASH.put(u.id(), SquadClient.ticks + 0F);
        if (KILL_FLASH.size() > 32) KILL_FLASH.clear();
    }

    /** 0.1.11.304 (C5): the health each Wingman showed after its last hit and when ({@code {health, tick}}), by squad id. */
    private static final Map<UUID, float[]> LIVE = ClientState.perSession(new HashMap<>());
    /** 0.1.11.304 (C5): the health a Wingman had before its hits (the bar that drains after them) and the last hit ({@code {health, tick}}). */
    private static final Map<UUID, float[]> CHIP = ClientState.perSession(new HashMap<>());
    /** Ticks a card flashes red after a hit; ticks the lost health stays before it drains, and how fast it drains (per tick). */
    static final float HURT_FLASH_TICKS = 8, CHIP_HOLD = 8, CHIP_DRAIN = 0.03F;

    /** 0.1.11.304 (C5): the Wingman with entity id {@code entityId} was hit and has {@code health} (0 to 1) left. */
    static void onHurt(int entityId, float health) {
        for (Unit u : SquadClient.units()) {
            if (u.entityId() != entityId) continue;
            float before = shownHealth(u, SquadClient.ticks);
            float[] chip = CHIP.get(u.id());
            float from = chip != null && chip[0] > before && SquadClient.ticks - chip[1] < CHIP_HOLD + 30 ? chip[0] : before;
            CHIP.put(u.id(), new float[]{from, SquadClient.ticks});
            LIVE.put(u.id(), new float[]{health, SquadClient.ticks});
        }
        if (LIVE.size() > 32) { LIVE.clear(); CHIP.clear(); }
    }

    /**
     * The health a card shows: the last hit's until the next squad view after it (the view comes every 10 ticks, later on
     * a slow server; 0.1.11.309, audit U10: it was 12 ticks, so the bar jumped back and the drain replayed), else the view's.
     */
    static float shownHealth(Unit u, float t) {
        float hp = Mth.clamp(u.health(), 0, 1);
        float[] live = LIVE.get(u.id());
        return live != null && t - live[1] < 60 && SquadClient.receivedAt() <= live[1] ? Math.min(hp, live[0]) : hp;
    }

    /** 0.1.11.305 (A2): the colour of a role on the squad card. */
    static int roleColor(WingmanRole role) {
        return switch (role) {
            case VANGUARD -> 0xFF8A4C;
            case FLANKER -> 0xC79BFF;
            case SUPPRESSOR -> 0xFFD25C;
            case GUARD -> 0x6FE6FF;
        };
    }

    /** 0.1.11.309 (audit U6): within this many blocks a Wingman's in-view label fades (it stood on the mobs it fought). */
    private static final double NEAR_LABEL = 12;

    private static boolean shown(Visor.Frame f) {
        return FcsClientConfig.squadHud() && SquadClient.commander() && !SquadClient.units().isEmpty() && !(f.mc.screen instanceof CommandWheelScreen);
    }

    /** Returns the y below the roster in units, or -1 without one. */
    public static float draw(HudInk ink, Visor.Frame f) {
        if (!shown(f)) return -1;
        float t = SquadClient.ticks + f.partial, flash = Math.min(1, FcsClientConfig.flashScale());
        List<Unit> units = SquadClient.units();
        boolean all = SquadClient.selection().isEmpty();
        List<Roster.Card> cards = new ArrayList<>(units.size());
        for (Unit u : units) cards.add(card(u, f, t, flash, !all && SquadClient.selected(u.id())));
        var panel = FcsClientConfig.Panel.SQUAD;
        float x = (float) panel.x() * f.view.w(), y = (float) panel.y() * f.view.h();
        int cd = SquadClient.recallCooldown();
        if (cd > 0) {
            ink.text(Component.translatable("gui.mio_icif.command.hud.recall_cd", (cd + 19) / 20), x + 3, y, 5.3F, 0, HudInk.DIM, 0.9F);
            float share = 1 - cd / (float) SquadClient.recallCooldownMax();
            ink.band(x + 3, y + 10, x + 60, y + 10, 1, HudInk.WAVE, share, share, 1, 0, HudInk.BLUE, 0.85F);
            y += 14;
        } else if (SquadClient.datalink()) {   // the squad sees what the wearer sees: a thread runs down along the rings
            ink.line(x + 1, y + 2, x + 1, y + 2 + Math.min(units.size() * 20 - 4, 120), 0.8F, HudInk.BLUE, 0.7F, 6, 0.5F, f.calm ? 0 : ink.time * 9);
        }
        var fin = SquadClient.finisher();
        boolean full = fin.charge() >= 100 && fin.cooldown() == 0;
        Roster.Finisher finisher = null;
        if (units.size() >= 2 || fin.charge() != 0) {
            String text = fin.cooldown() > 0 ? tr("gui.mio_icif.finisher.cooldown", fin.cooldown()) : full && fin.next() >= 0 ? tr("gui.mio_icif.finisher.style." + STYLES[fin.next()])
                : full ? tr("gui.mio_icif.finisher.ready") : fin.charge() + "%";
            finisher = new Roster.Finisher(Component.translatable("gui.mio_icif.finisher.name"), fin.auto() ? tr("gui.mio_icif.finisher.auto") + " " + text : text, fin.charge() / 100F, full);
        }
        Roster.Boss boss = fin.bossId() >= 0 && f.mc.level.getEntity(fin.bossId()) instanceof LivingEntity b
            ? new Roster.Boss(b.getName().getString(), Mth.clamp(b.getHealth() / Math.max(1, b.getMaxHealth()), 0, 1)) : null;
        // 0.1.11.445: how they carry themselves as a squad, over the rings; a single calm Wingman needs no such line
        int p = SquadClient.posture();
        if (p >= 0 && p < POSTURES.length && (units.size() > 1 || p == 2 || p == 3)) {
            String text = tr("gui.mio_icif.wingman.posture." + POSTURES[p]);
            if (SquadClient.temper() != 0) text += " \u00b7 " + tr("gui.mio_icif.wingman.temper." + (SquadClient.temper() + 1));
            y = Roster.posture(ink, x, y, p, text, f.calm);
        }
        return Roster.draw(ink, x, y, f.view.h() - 84, cards, finisher, boss, f.calm);
    }

    private static final String[] POSTURES = {"press", "fight", "cover", "extract", "quiet"};

    static final String[] STYLES = {"sync", "ring", "relay"};

    private static Roster.Card card(Unit u, Visor.Frame f, float t, float flash, boolean selected) {
        Roster.Card c = new Roster.Card();
        Texts tx = texts(u, f.player, f.partial);
        boolean repair = u.where() == WingmanCommandPackets.WHERE_REPAIR;
        c.number = tx.label().substring(1);
        c.rgb = repair ? HudInk.DIM : u.mode() >= 0 ? CommandWheelScreen.modeColor(u.mode()) : HudInk.DIM;
        c.selected = selected;
        c.rank = u.rank();
        c.away = u.where() != 0;
        c.health = shownHealth(u, t);
        if (c.away) {
            c.order = tx.where();
            c.orderRgb = repair ? HudInk.RED : u.where() == WingmanCommandPackets.WHERE_COMING ? HudInk.BLUE : HudInk.AMBER;
            c.down = repair;
            return c;
        }
        c.order = tx.order();
        c.orderRgb = tx.orderCol();
        c.why = tx.why();
        c.whyRgb = tx.bad() ? HudInk.AMBER : HudInk.DIM;
        c.distance = tx.dist();
        c.left = tx.left();
        c.leftRgb = SquadClient.enduranceColor(u.endurance());
        c.kills = u.kills();
        c.shield = u.shieldLeft();
        c.shieldMax = u.shieldMax();
        c.down = u.state() == WingmanEntity.DOWNED;
        c.help = u.needsHelp();
        Float killAt = KILL_FLASH.get(u.id());
        if (killAt != null) c.kill = Mth.clamp(1 - (t - killAt) / KILL_FLASH_TICKS, 0, 1) * flash;
        c.hurt = hurt(u, t) * flash;
        float[] chip = CHIP.get(u.id());
        if (chip != null) {
            float since = t - chip[1];
            c.ghost = Math.min(1, chip[0] - Math.max(0, since - CHIP_HOLD) * CHIP_DRAIN);
            if (c.ghost <= c.health && since > CHIP_HOLD) CHIP.remove(u.id());
        }
        return c;
    }

    /** 1..0 in the moments after a hit. */
    private static float hurt(Unit u, float t) {
        float[] live = LIVE.get(u.id());
        return live == null ? 0 : Mth.clamp(1 - (t - live[1]) / HURT_FLASH_TICKS, 0, 1);
    }

    /** 0.1.11.309 (audit U13): the texts of a card, made once a tick (they were translated and formatted every frame). */
    private record Texts(String label, String order, int orderCol, String why, boolean bad, String dist, String left, String where) { }
    private static final Map<UUID, Texts> TEXTS = ClientState.perSession(new HashMap<>());
    private static int textsTick = Integer.MIN_VALUE;

    private static Texts texts(Unit u, LocalPlayer player, float partial) {
        if (textsTick != SquadClient.ticks) { TEXTS.clear(); textsTick = SquadClient.ticks; }
        return TEXTS.computeIfAbsent(u.id(), id -> {
            String where = u.where() != 0 ? SquadClient.whereText(u) : "";
            WingmanOrder o = SquadClient.order(u);
            Vec3 at = SquadClient.position(u, partial);
            WingmanRole role = WingmanRole.byId(u.role());
            // 0.1.11.427: what it does (it was its role; the colour still is); 0.1.11.445: orders and special flights too, and under it why
            WingmanIntent intent = WingmanIntent.byId(u.intent());
            WingmanReason reason = WingmanReason.byId(u.reason());
            String order = u.retreating() && intent == WingmanIntent.CLOSE ? tr("gui.mio_icif.wingman.order.retreat") : intentText(u, intent);
            if (intent == WingmanIntent.MOVE) {
                Vec3 p = SquadClient.orderPoint(u);
                if (p != null) order += String.format(Locale.ROOT, " %.0fm", at.distanceTo(p));
            }
            // one that fights at its post still has its order
            String why = reason != WingmanReason.NONE ? tr(reason.key()) : o != WingmanOrder.NONE && !intent.told() && intent.fights() ? tr(o.key()) : "";
            boolean bad = reason.bad();
            // 0.1.11.450: a part that is badly worn, unless there is something to say that matters more
            if (!bad && entity(u) instanceof WingmanEntity w && w.frame.parts().most() >= WORN) {
                Frame.Part p = w.frame.parts().worst();
                why = tr("gui.mio_icif.wingman.log.worn_part", tr(WingmanCallouts.partKey(p)), Math.round(100 - 100 * w.frame.parts().wear(p)));
                bad = true;
            }
            float[] oc = CommandFx.orderColor(o);
            int orderCol = intent == WingmanIntent.DOWN ? HudInk.RED : u.retreating() || intent == WingmanIntent.WITHDRAW || intent == WingmanIntent.LEAVING || intent == WingmanIntent.HOMEWARD ? HudInk.AMBER
                : o != WingmanOrder.NONE ? (int) (oc[0] * 255) << 16 | (int) (oc[1] * 255) << 8 | (int) (oc[2] * 255) : role != null ? roleColor(role) : 0x9AA8B0;
            return new Texts(SquadClient.label(u), order, orderCol, why, bad, String.format(Locale.ROOT, "%.0f", at.distanceTo(player.position())),
                SquadClient.enduranceText(u.endurance()), where);
        });
    }

    /** Wear of a part from which its card says so. */
    private static final double WORN = 0.45;

    @Nullable
    private static Entity entity(Unit u) {
        var level = Minecraft.getInstance().level;
        return level == null || u.entityId() < 0 ? null : level.getEntity(u.entityId());
    }

    /** 0.1.11.445: what the Armory's window says of a Wingman: where it is when it cannot be reached; else what it does and why. */
    static List<String> brief(Unit u, LocalPlayer player) {
        Texts t = texts(u, player, 1F);
        if (!t.where().isEmpty()) return List.of(t.where());
        return t.why().isEmpty() ? List.of(t.order()) : List.of(t.order(), t.why());
    }

    /** 0.1.11.427: the few words of an intent, with the name of the mob it is about when the client knows it. */
    private static String intentText(Unit u, WingmanIntent intent) {
        if (!intent.named()) return tr(intent.key());
        var level = Minecraft.getInstance().level;
        var me = Minecraft.getInstance().player;
        if (intent == WingmanIntent.FEED && me != null && u.targetId() == me.getId()) return tr(intent.key() + ".you");
        var mob = level == null || u.targetId() < 0 ? null : level.getEntity(u.targetId());
        return mob == null ? tr(intent.key() + ".plain") : tr(intent.key(), mob.getName());
    }

    /** Signs on the Wingmen in view; the others on the ring. */
    public static void world(HudInk ink, Visor.Frame f, Bearings ring) {
        if (!shown(f)) return;
        float t = SquadClient.ticks + f.partial, margin = 18;
        for (Unit u : SquadClient.units()) {
            boolean unloaded = u.where() == WingmanCommandPackets.WHERE_UNLOADED;
            if (u.where() != 0 && !unloaded) continue;
            Vec3 at = (unloaded ? new Vec3(u.x(), u.y(), u.z()) : SquadClient.position(u, f.partial)).add(0, 1.0, 0);
            double dist = at.distanceTo(f.player.getEyePosition(f.partial));
            if (dist < 3) continue;
            boolean down = u.state() == WingmanEntity.DOWNED, help = !unloaded && (down || u.needsHelp());
            int base = unloaded || u.mode() < 0 || u.mode() >= WingmanMode.VALUES.length ? HudInk.DIM : CommandWheelScreen.modeColor(u.mode());
            float alarm = help ? down || f.calm ? 1 : 0.6F + 0.4F * Mth.sin(ink.time * 8) : hurt(u, t);
            int rgb = FlightRing.mix(base, HudInk.RED, unloaded ? 0 : alarm);
            float[] p = FcsProjection.project(at);
            String number = SquadClient.label(u).substring(1);
            if (p == null || p[0] <= margin || p[0] >= f.guiW() - margin || p[1] <= margin || p[1] >= f.guiH() - margin) {
                ring.add(Bearings.Kind.ALLY, f.azimuth(at), help ? 1 : 0.35F, -1, rgb, number + " " + Math.round(dist) + "m");
                continue;
            }
            ink.push();
            ink.at(p[0], p[1]);
            Roster.sign(ink, number, Long.toString(Math.round(dist)), rgb, !unloaded, dist < NEAR_LABEL && !unloaded && !help ? 0.3F : 0.9F);
            ink.pop();
        }
    }
}
