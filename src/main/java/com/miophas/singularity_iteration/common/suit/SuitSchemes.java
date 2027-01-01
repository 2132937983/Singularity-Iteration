// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit;

import com.miophas.singularity_iteration.common.registry.mio_icif_data_components;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.suit.core.FrameCore;
import com.miophas.singularity_iteration.common.suit.core.FrameCores;
import com.miophas.singularity_iteration.common.suit.nano.NanoPackets;
import com.miophas.singularity_iteration.common.suit.nano.NanoSuit;
import com.miophas.singularity_iteration.common.suit.rule.Discipline;
import com.miophas.singularity_iteration.common.suit.rule.Duty;
import com.miophas.singularity_iteration.common.suit.rule.LevelRules;
import com.miophas.singularity_iteration.common.suit.rule.LoadRules;
import com.miophas.singularity_iteration.common.suit.rule.PowerRules;
import com.miophas.singularity_iteration.common.suit.rule.Autonomy;
import com.miophas.singularity_iteration.common.suit.rule.Reflex;
import com.miophas.singularity_iteration.common.suit.rule.Scheme;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

/**
 * The schemes of the suit (0.1.11.447): four arrangements of the installed units, one key press apart. The switches of a piece
 * are the truth of the scheme that runs; the other schemes are on the piece ({@link SchemeBook}) when the wearer changed them,
 * and are worked out from the units when not. A change moves no item and creates none.
 */
public final class SuitSchemes {
    private SuitSchemes() {}

    /** Ticks between two changes of the scheme or the focus, and the time in which a unit unfolds. */
    public static final int SWITCH_GAP = 60, DEPLOY_NANO = 20, DEPLOY_QUANTUM = 12;
    private static final int LOOK = 20;

    // ------------------------------------------------------------------ pieces (no player needed)

    public static SchemeBook book(ItemStack piece) {
        SchemeBook book = piece.get(mio_icif_data_components.SUIT_SCHEMES.get());
        return book == null ? SchemeBook.EMPTY : book;
    }

    /** The units that the suit itself would run in {@code scheme}. */
    public static Set<String> plan(ItemStack piece, Scheme scheme) {
        InstalledModules.Running r = SuitModules.running(piece);
        return LoadRules.arrange(r.units(), r.bay(), SuitModules.weights(scheme));
    }

    /** The units that run in {@code scheme}: the running ones, the wearer's own choice, or the plan. */
    public static Set<String> units(ItemStack piece, Scheme scheme) {
        SchemeBook book = book(piece);
        if (book.scheme() == scheme) return SuitModules.runningKeys(piece);
        List<String> own = book.units(scheme);
        if (own == null) return plan(piece, scheme);
        InstalledModules.Running r = SuitModules.running(piece);
        return LoadRules.trim(r.units(), r.bay(), own::contains, SuitModules.weights(scheme));
    }

    /** True when the running scheme of the piece is as the suit would arrange it. */
    static boolean arranged(ItemStack piece) {
        return SuitModules.runningKeys(piece).equals(plan(piece, book(piece).scheme()));
    }

    /** True when the wearer changed {@code scheme} on this piece by hand. */
    public static boolean custom(ItemStack piece, Scheme scheme) {
        SchemeBook book = book(piece);
        return book.scheme() == scheme ? !arranged(piece) : book.units(scheme) != null;
    }

    /** Puts the piece into {@code to}; returns the units that start with it. */
    public static Set<String> apply(ItemStack piece, Scheme to) {
        SchemeBook book = book(piece);
        if (book.scheme() == to || !SuitModules.isSuitPiece(piece)) return Set.of();
        Set<String> before = SuitModules.runningKeys(piece), next = units(piece, to);
        SchemeBook kept = book.with(book.scheme(), arranged(piece) ? null : List.copyOf(before)).with(to, null).at(to);
        SuitModules.writeSwitches(piece, next, List.of());
        piece.set(mio_icif_data_components.SUIT_SCHEMES.get(), kept);
        Set<String> started = new LinkedHashSet<>(next);
        started.removeAll(before);
        return started;
    }

    /** Gives a scheme of the piece back to the suit; returns the units that start with it. */
    public static Set<String> arrange(ItemStack piece, Scheme scheme) {
        SchemeBook book = book(piece);
        if (book.scheme() == scheme) {
            Set<String> started = new LinkedHashSet<>(plan(piece, scheme));
            Set<String> before = SuitModules.runningKeys(piece);
            SuitModules.writeSwitches(piece, started, List.of());
            started.removeAll(before);
            return started;
        }
        if (book.units(scheme) != null) piece.set(mio_icif_data_components.SUIT_SCHEMES.get(), book.with(scheme, null));
        return Set.of();
    }

    /** After an installation: the suit arranges again when it had arranged before; the new unit starts when there is room for it. */
    static void installed(ItemStack piece, UnitRef unit, boolean arranged) {
        Set<String> on = new LinkedHashSet<>(arranged ? plan(piece, book(piece).scheme()) : withoutNew(piece, unit));
        InstalledModules.Running r = SuitModules.running(piece);
        if (LoadRules.canStart(r.units(), on::contains, r.bay(), unit.key())) on.add(unit.key());
        SuitModules.writeSwitches(piece, on, List.of());
    }

    private static Set<String> withoutNew(ItemStack piece, UnitRef unit) {
        Set<String> on = new LinkedHashSet<>();
        for (UnitRef u : SuitModules.installed(piece).units()) {
            if (u.key().equals(unit.key())) continue;
            if (!u.switchable() || com.miophas.singularity_iteration.core.prefab.item.ArmorFeatureState.isEnabled(piece, u.featureKey())) on.add(u.key());
        }
        return on;
    }

    /** After a removal: a scheme of the suit's own takes the free room again. */
    static void removed(ItemStack piece, UnitRef unit, boolean arranged) {
        SchemeBook book = book(piece);
        if (!book.custom().isEmpty()) piece.set(mio_icif_data_components.SUIT_SCHEMES.get(), book.without(unit.key()));
        SuitModules.writeSwitches(piece, arranged ? plan(piece, book.scheme()) : SuitModules.runningKeys(piece), List.of(unit.key()));
    }

    // ------------------------------------------------------------------ the wearer (server)

    /** Why a change of the scheme was refused (the {@code a} of {@code FX_SCHEME_DENIED}). */
    public static final int DENY_BUSY = 0, DENY_NO_SUIT = 1;

    /** Switches the whole suit to a scheme. */
    public static boolean select(ServerPlayer player, Scheme to, boolean byHand) {
        if (!player.isAlive() || player.isSpectator()) return false;
        SuitProfile p = SuitProfile.of(player);
        long now = player.level().getGameTime();
        if (!wearsSuit(player)) { if (byHand) deny(player, DENY_NO_SUIT); return false; }
        if (byHand) p.auto.byHand(now);
        if (p.scheme == to) return false;
        if (now < p.readyAt) { if (byHand) deny(player, DENY_BUSY); return false; }
        p.storeKeys(player);
        p.scheme = to;
        p.loadKeys(player);
        p.readyAt = now + SWITCH_GAP;
        for (EquipmentSlot slot : SuitEnergyPool.ARMOR_SLOTS) {
            ItemStack piece = player.getItemBySlot(slot);
            if (!SuitModules.isSuitPiece(piece)) continue;
            for (String key : apply(piece, to)) p.deploy(key, now + unfold(piece));
        }
        p.changed();
        NanoPackets.broadcast(player, NanoPackets.Fx.simple(player, NanoPackets.FX_SCHEME, to.ordinal(), byHand ? 1 : 0, 0), 64);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), mio_icif_sounds.SCHEME.get(), SoundSource.PLAYERS, 0.8F, 0.9F + 0.08F * to.ordinal());
        return true;
    }

    /** 0.1.11.466: a whole suit was called and its chestplate is on: it goes on as it was worn last. One that was never worn has nothing to say. */
    public static void arrived(ServerPlayer player, ItemStack chest) {
        if (!SuitModules.isSuitPiece(chest) || !chest.has(mio_icif_data_components.SUIT_SCHEMES.get())) return;
        // the pause between two changes of one suit is not for another suit: refused here, the chestplate would take over what the last one ran and forget its own
        SuitProfile.of(player).readyAt = 0;
        select(player, book(chest).scheme(), false);
    }

    /** Ticks in which a unit of the piece unfolds. */
    private static int unfold(ItemStack piece) { return SuitModules.isNanoPiece(piece) ? DEPLOY_NANO : DEPLOY_QUANTUM; }

    /** The focus of a scheme. For the running scheme it takes the same pause as a change of the scheme. */
    static void focus(ServerPlayer player, Scheme scheme, String discipline, boolean second) {
        if (!discipline.isEmpty() && Discipline.byId(discipline) == null) return;
        SuitProfile p = SuitProfile.of(player);
        long now = player.level().getGameTime();
        Discipline held = second ? p.second(scheme) : p.focus(scheme);
        if (held != null && held.id.equals(discipline)) return;                          // nothing changes, so nothing has to wait
        if (scheme == p.scheme) {
            if (now < p.readyAt) { deny(player, DENY_BUSY); return; }
            p.readyAt = now + SWITCH_GAP;
        }
        SuitProfile.Setup setup = p.setup(scheme);
        Discipline before = p.focus(scheme);
        if (second) setup.second = discipline;
        else {
            setup.focus = discipline;
            // the new first focus was the second one: they change places
            if (discipline.equals(setup.second)) setup.second = before.id;
        }
        p.changed();
        if (scheme == p.scheme) {
            NanoPackets.broadcast(player, NanoPackets.Fx.simple(player, NanoPackets.FX_FOCUS, p.focus(scheme).ordinal(), 0, 0), 64);
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), mio_icif_sounds.LINK_ON.get(), SoundSource.PLAYERS, 0.5F, 1.35F);
        }
    }

    /** 0.1.11.450: how much the suit may do by itself. */
    static void autonomy(ServerPlayer player, Autonomy level) {
        SuitProfile p = SuitProfile.of(player);
        p.reflexes = level.reflexes();
        p.changed();
    }

    static void reflex(ServerPlayer player, Reflex reflex, boolean on) {
        SuitProfile p = SuitProfile.of(player);
        p.reflexes = on ? p.reflexes | reflex.bit() : p.reflexes & ~reflex.bit();
        p.changed();
    }

    /** What would run in the piece after {@code key} was started by hand (the lightest units make room), or null when it never fits. */
    @Nullable
    public static Set<String> started(ItemStack piece, String key) {
        InstalledModules.Running r = SuitModules.running(piece);
        return LoadRules.makeRoom(r.units(), r.bay(), r.keys()::contains, key, SuitModules.weights(book(piece).scheme()));
    }

    /** The wearer starts or stops one unit of the running scheme. */
    static void unit(ServerPlayer player, EquipmentSlot slot, String key, boolean on) {
        ItemStack piece = player.getItemBySlot(slot);
        UnitRef unit = UnitRef.byKey(key);
        if (unit == null || !unit.switchable() || !SuitModules.isSuitPiece(piece) || !SuitModules.installed(piece).has(key) || SuitModules.runs(piece, key) == on) return;
        Set<String> next = on ? started(piece, key) : new LinkedHashSet<>(SuitModules.runningKeys(piece));
        if (next == null) return;
        if (!on) next.remove(key);
        SuitModules.writeSwitches(piece, next, List.of());
        SuitProfile p = SuitProfile.of(player);
        long now = player.level().getGameTime();
        if (on) p.deploy(key, now + unfold(piece));
        p.changed();
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), (on ? mio_icif_sounds.UNIT_OUT : mio_icif_sounds.UNIT_IN).get(), SoundSource.PLAYERS, 0.5F, 1.0F);
    }

    /** Every worn piece goes back to what the suit would run in {@code scheme}. */
    static void arrange(ServerPlayer player, Scheme scheme) {
        SuitProfile p = SuitProfile.of(player);
        for (EquipmentSlot slot : SuitEnergyPool.ARMOR_SLOTS) {
            ItemStack piece = player.getItemBySlot(slot);
            if (!SuitModules.isSuitPiece(piece)) continue;
            for (String key : arrange(piece, scheme)) p.deploy(key, player.level().getGameTime() + unfold(piece));
        }
        p.changed();
    }

    /** The switch of a worn piece was used from outside the suit page (equipment page, command): a unit that starts so unfolds too. */
    public static void switched(ServerPlayer player, ItemStack piece, String feature) {
        if (!SuitModules.isSuitPiece(piece)) return;
        for (UnitRef unit : SuitModules.installed(piece).units()) {
            if (!unit.featureKey().equals(feature)) continue;
            SuitProfile p = SuitProfile.of(player);
            if (SuitModules.runs(piece, unit.key())) p.deploy(unit.key(), player.level().getGameTime() + unfold(piece));
            p.changed();
            return;
        }
    }

    private static void deny(ServerPlayer player, int reason) {
        SuitPackets.send(player, NanoPackets.Fx.simple(player, NanoPackets.FX_SCHEME_DENIED, reason, 0, 0));
    }

    static boolean wearsSuit(Player player) {
        for (EquipmentSlot slot : SuitEnergyPool.ARMOR_SLOTS) if (SuitModules.isSuitPiece(player.getItemBySlot(slot))) return true;
        return false;
    }

    /** The disciplines whose units work one level higher: the focus, the second one with a compute core, what the frame cores bring. */
    static int resonance(Player player, SuitProfile p, long now) {
        Discipline second = SuitModules.isActive(player, SuitModuleType.COMPUTE_CORE) ? p.second(p.scheme) : null;
        Discipline core = FrameCores.active(player, FrameCore.PROPULSION) ? Discipline.VECTOR
            : FrameCores.active(player, FrameCore.GRAVITON) ? Discipline.BASTION : null;
        boolean all = p.totality.running(now), sun = solarCore(player);
        int mask = 0;
        for (Discipline d : Discipline.VALUES)
            if (LevelRules.resonant(d, p.focus(p.scheme), second, core, all) || sun && d == Discipline.WORKS) mask |= 1 << d.ordinal();
        return mask;
    }

    private static boolean solarCore(Player player) {
        FrameCore core = FrameCores.core(player.getItemBySlot(EquipmentSlot.HEAD));
        return core != null && core.isSolar() && FrameCores.active(player, core) && player instanceof ServerPlayer sp && NanoSuit.inSun(sp.serverLevel(), sp);
    }

    /**
     * Brings the worn pieces in line with the wearer: old units into the new ones (what lost its place goes back to the player),
     * the scheme of the suit, no more running than the bay takes. Doing it again changes nothing.
     */
    static void adopt(ServerPlayer player, SuitProfile p) {
        List<ItemStack> back = new ArrayList<>();
        boolean migrated = false;
        for (EquipmentSlot slot : SuitEnergyPool.ARMOR_SLOTS) {
            ItemStack piece = player.getItemBySlot(slot);
            if (!SuitModules.isSuitPiece(piece) || SuitModules.installed(piece).isEmpty()) continue;
            if (SuitModules.installed(piece).outdated()) {
                back.addAll(SuitModules.migrate(piece));
                migrated = true;
            }
            apply(piece, p.scheme);
            // a switch that was written from outside and does not fit goes off, so that what the panel shows is what runs
            Set<String> runs = SuitModules.runningKeys(piece);
            for (UnitRef unit : SuitModules.installed(piece).units())
                if (unit.switchable() && !runs.contains(unit.key())
                    && com.miophas.singularity_iteration.core.prefab.item.ArmorFeatureState.isEnabled(piece, unit.featureKey())) {
                    SuitModules.writeSwitches(piece, runs, List.of());
                    break;
                }
        }
        if (!migrated) return;
        p.changed();
        for (ItemStack stack : back) ItemHandlerHelper.giveItemToPlayer(player, stack);
        player.sendSystemMessage(Component.translatable("suit.mio_icif.migrated", back.size()));
    }

    /** Server, each tick, before the units work. */
    static void tick(ServerPlayer player) {
        SuitProfile p = player.getExistingDataOrNull(SuitRegistry.SUIT_PROFILE);
        boolean look = player.tickCount % LOOK == 0;
        if (p == null) {
            if (!look || !wearsSuit(player)) return;
            p = SuitProfile.of(player);
        }
        long now = player.level().getGameTime();
        if (look && !(p.worn = wearsSuit(player))) p.shed = false;
        if (!p.worn) {
            if (p.sentHash == 0) SuitControl.sync(player, p, now);                       // a setting changed without a suit on
            return;
        }
        if (look) {
            p.check(now);
            adopt(player, p);
            int asked = 0;
            for (SuitModuleType type : SuitModuleType.VALUES)
                if (type.drainPerTick() > 0 && !SuitModules.wornPieceWith(player, type).isEmpty()) asked |= type.blueprint().duty.bit();
            p.scene = SuitSense.look(player, p, asked);
            boolean shed = p.reflex(Reflex.POWER) && PowerRules.shed(p.shed, SuitServer.suitCharge(player));
            if (shed != p.shed) {
                p.shed = shed;
                if (shed) SuitReflex.said(player, Reflex.POWER);
            }
            SuitReflex.feed(player, p, false);
            if (p.reflex(Reflex.SCHEME)) {
                Scheme next = p.auto.tick(p.scheme, SuitSense.scene(player, p, now), now);
                if (next != null && select(player, next, false)) SuitReflex.said(player, Reflex.SCHEME);
            }
        }
        SuitControl.sync(player, p, now);
    }

    /** A suit piece was put on or taken off. */
    static void worn(ServerPlayer player) {
        SuitProfile p = SuitProfile.of(player);
        p.worn = true;
        adopt(player, p);
        p.changed();
    }
}
