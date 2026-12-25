// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit.nano;

import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.client.armory.BladeHud;
import com.miophas.singularity_iteration.common.client.armory.SquadClient;
import com.miophas.singularity_iteration.common.client.hud.Brow;
import com.miophas.singularity_iteration.common.client.hud.Horizon;
import com.miophas.singularity_iteration.common.client.hud.HudIcon;
import com.miophas.singularity_iteration.common.client.hud.HudInk;
import com.miophas.singularity_iteration.common.client.hud.Visor;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.client.suit.ShockGelFx;
import com.miophas.singularity_iteration.common.client.suit.SolarSkinFx;
import com.miophas.singularity_iteration.common.suit.core.CoreConfig;
import com.miophas.singularity_iteration.common.suit.core.CoreEvents;
import com.miophas.singularity_iteration.common.suit.core.FrameCore;
import com.miophas.singularity_iteration.common.suit.core.FrameCores;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.nano.NanoBursts;
import com.miophas.singularity_iteration.common.suit.nano.NanoConfig;
import com.miophas.singularity_iteration.common.suit.nano.NanoPackets;
import com.miophas.singularity_iteration.common.suit.nano.NanoSuit;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumActions;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumConfig;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumPackets;
import com.miophas.singularity_iteration.common.suit.UnitRef;
import com.miophas.singularity_iteration.core.prefab.item.AbstractElectricArmor;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;

/**
 * What the cores of the suit say on the visor (0.1.11.444): their stores and prices on the {@link Horizon}, the two actions beside the
 * hotbar, what runs as clocks under the messages, and what happens to the wearer at the rim of the view. It only reads the state the
 * server sent; the drawing knows nothing of cores.
 */
public final class CoreHud {
    private CoreHud() {}

    /** Follows a falling value a moment later, so a price that was paid can be seen. */
    private static final class Trail {
        private float at;
        float step(float now, float seconds) { return at = now >= at ? now : now + (at - now) * (float) Math.exp(-2.6F * seconds); }
    }

    private static final Trail RESERVE = new Trail(), COHERENCE = new Trail(), ENERGY = new Trail();
    private static final Horizon.Slot[] SLOTS = {new Horizon.Slot(), new Horizon.Slot(), new Horizon.Slot()};
    private static final boolean[] WAS_READY = new boolean[3];
    private static final float[] READY_AT = {-1000, -1000, -1000};
    private static final String[] LAST_KEY = {"", "", ""};
    private static float drift, changedAt = -1000, lastEnergy = -1, energyAt = -1000;

    private static float ticks(Visor.Frame f) { return NanoClient.ticks + f.partial; }
    private static boolean nano(NanoPackets.CoreSync s) { return s != null && s.online() && FcsClientConfig.nanoHud(); }
    private static boolean quantum(QuantumPackets.CoreSync q) { return q != null && q.online() && FcsClientConfig.quantumHud(); }
    private static Component gauge(String key) { return Component.translatable("hud.mio_icif.gauge." + key); }

    /** Something of the cores is not at rest: the horizon shows. */
    public static boolean busy(Visor.Frame f) {
        float t = ticks(f);
        for (int i = 0; i < 2; i++) if (t - NanoClient.usedAt[i] < 40 || t - NanoClient.deniedAt[i] < 40) return true;
        if (t - NanoClient.coreDeniedAt < 40 || t - changedAt < 100 || BladeHud.gauge(f.player) != null || ShockGelFx.showing(f.partial)) return true;
        if (NanoClient.dischargeCooldownLeft() > 0 && FrameCores.core(f.player.getItemBySlot(EquipmentSlot.CHEST)) == FrameCore.PROPULSION) return true;
        NanoPackets.CoreSync s = NanoClient.sync;
        if (nano(s) && (s.reserve() < 99.5F || s.heat() > 0.5F || NanoClient.camoNow() > 0 || NanoClient.meshNow() > 0 || s.reconTicks() > 0 || NanoClient.hfSync)) return true;
        if (s != null && (s.primaryCooldown() > 0 || s.secondaryCooldown() > 0)) return true;
        QuantumPackets.CoreSync q = QuantumClient.sync;
        if (quantum(q) && (q.coherence() < q.max() - 0.5F || q.decoherent() > 0 || q.phaseTicks() > 0 || q.field() || q.dilationTicks() > 0 || QuantumClient.saturated())) return true;
        if (f.order != HudInk.RELAY) return false;
        float energy = energy(f.player);
        if (Math.abs(energy - lastEnergy) > 0.004F) {
            lastEnergy = energy;
            energyAt = t;
        }
        return energy >= 0 && energy < 0.2F || t - energyAt < 60;
    }

    /** 0..1 of what the electric pieces can hold, -1 without one. */
    private static float energy(LocalPlayer player) {
        double have = 0, max = 0;
        for (var stack : player.getArmorSlots()) if (stack.getItem() instanceof AbstractElectricArmor a) {
            have += SuitModules.energy(stack);
            max += a.getMaxEnergy(stack);
        }
        return max <= 0 ? -1 : (float) (have / max);
    }

    // ------------------------------------------------------------------ the line at the foot

    public static void horizon(HudInk ink, Visor.Frame f, float dim) {
        if (f.player.isSpectator()) return;
        NanoPackets.CoreSync s = NanoClient.sync;
        QuantumPackets.CoreSync q = QuantumClient.sync;
        boolean nano = nano(s), quantum = quantum(q);
        float t = ticks(f);
        List<Horizon.Slot> left = new ArrayList<>(2), right = new ArrayList<>(2);
        List<Horizon.Gauge> have = new ArrayList<>(2), pay = new ArrayList<>(2);
        if (quantum) {
            have.add(coherence(f, q, s));
            if (QuantumClient.bandwidthLoad > 0) pay.add(load());
        }
        if (nano) {
            have.add(reserve(f, s));
            pay.add(heat(f, s));
        } else if (!quantum && f.order == HudInk.RELAY) {
            float energy = energy(f.player);
            if (energy >= 0) {
                Horizon.Gauge g = value(HudInk.RELAY, "energy", Quantity.percent(energy), energy, ENERGY.step(energy, f.seconds));
                g.rgb = energy < 0.08F ? HudInk.RED : energy < 0.2F ? HudInk.AMBER : HudInk.REST;
                g.alarm = energy < 0.08F;
                have.add(g);
            }
        }
        boolean keys = s != null && (nano || s.quantum() && FcsClientConfig.quantumHud()), core = false;
        if (keys) for (int i = 0; i < 2; i++) {
            String choice = i == 0 ? s.primaryChoice() : s.secondaryChoice();
            core |= NanoSuit.CORE_BURST.equals(choice);
            (i == 0 ? left : right).add(NanoSuit.CORE_BURST.equals(choice) ? arc(i, t) : NanoSuit.SQUAD_FINISHER.equals(choice) ? finisher(i, t) : action(i, s, q, t));
        }
        if (!core && FrameCores.core(f.player.getItemBySlot(EquipmentSlot.CHEST)) == FrameCore.PROPULSION && !"-".equals(NanoClient.coreKeyLabel())) left.add(arc(2, t));
        Horizon.Gauge blade = BladeHud.gauge(f.player);
        if (blade != null) pay.add(blade);
        if (dim <= 0.004F) return;
        ink.push();
        ink.fade(dim);
        Horizon.draw(ink, new Horizon.Side(left, have), new Horizon.Side(right, pay), f.besideLeft, f.besideRight, f.detail || t - changedAt < 100, f.calm);
        if (nano) ShockGelFx.hud(ink, f.cx - f.view.besideHotbar(f.besideLeft) - 74, f.view.h() - 58, f.partial);
        ink.pop();
    }

    private static Horizon.Gauge value(int order, String name, String number, float full, float next) {
        Horizon.Gauge g = new Horizon.Gauge();
        g.order = order;
        g.name = gauge(name);
        g.number = number;
        g.full = Mth.clamp(full, 0, 1);
        g.next = Mth.clamp(next, 0, 1);
        return g;
    }

    private static Horizon.Gauge coherence(Visor.Frame f, QuantumPackets.CoreSync q, NanoPackets.CoreSync s) {
        float shown = NanoClient.SHOWN_COHERENCE.get(f.partial, q.coherence()), max = Math.max(1, q.max()), full = shown / max;
        boolean lost = q.decoherent() > 0;
        drift = (drift + f.seconds * (q.field() || q.phaseTicks() > 0 || q.dilationTicks() > 0 ? 7 : q.regenerating() ? -3 : 0.8F)) % 1000;
        Horizon.Gauge g = value(HudInk.WAVE, lost ? "decoherent" : "coherence", lost ? String.format(java.util.Locale.ROOT, "%.1f", q.decoherent() / 20F) : Integer.toString(Math.round(shown)),
            lost ? 1 - q.decoherent() / (float) Math.max(1, q.decoherentMax()) : full, COHERENCE.step(full, f.seconds));
        g.rgb = lost ? HudInk.RED : q.field() && QuantumActionFx.ownFieldLow() ? HudInk.AMBER : HudInk.REST;
        g.alarm = lost;
        g.coherence = lost ? 0.12F : 0.3F + 0.7F * Mth.clamp(full, 0, 1);   // what is left can be seen in how sharp it is
        g.drift = drift;
        if (!lost && s != null) g.marks = marks(price(s.primaryKey(), true) / max, price(s.secondaryKey(), true) / max);
        return g;
    }

    private static Horizon.Gauge load() {
        int load = QuantumClient.bandwidthLoad, budget = Math.max(1, QuantumClient.bandwidthBudget);
        boolean over = load > budget;
        Horizon.Gauge g = value(HudInk.WAVE, over ? "saturated" : "load", load + "/" + budget, load / (float) budget, 0);
        g.rgb = over ? HudInk.RED : load > budget * 0.85F ? HudInk.AMBER : HudInk.REST;
        g.alarm = over;
        g.coherence = over ? 0.4F : 1;
        MutableComponent links = null;
        for (String id : QuantumClient.activeLinks) {
            Component name = Component.translatable("hud.mio_icif.synergy." + id);
            links = links == null ? name.copy() : links.append(" \u00b7 ").append(name);
        }
        if (links != null) {
            g.note = links.getString();
            g.noteRgb = HudInk.BLUE;
        }
        return g;
    }

    private static Horizon.Gauge reserve(Visor.Frame f, NanoPackets.CoreSync s) {
        float shown = NanoClient.SHOWN_RESERVE.get(f.partial, s.reserve()), full = shown / 100;
        Horizon.Gauge g = value(HudInk.CELL, "reserve", Math.round(shown) + "%", full, RESERVE.step(full, f.seconds));
        g.marks = marks(price(s.primaryKey(), false) / 100, price(s.secondaryKey(), false) / 100);
        if (s.generated() > 0) {
            g.note = "+" + Quantity.exact(s.generated()) + " EU/s";
            if (SolarSkinFx.working()) g.noteRgb = SolarSkinFx.GOLD_RGB;
        }
        return g;
    }

    private static Horizon.Gauge heat(Visor.Frame f, NanoPackets.CoreSync s) {
        float cap = Math.max(1, s.heatCap()), shown = NanoClient.SHOWN_HEAT.get(f.partial, s.heat()) / cap;
        SuitModuleType type = SuitModuleType.byId(s.primaryKey());
        var spec = type == null ? null : NanoConfig.burst(type);
        // the part ahead: where the next burst would bring it
        Horizon.Gauge g = value(HudInk.CELL, s.overheated() ? "vent" : "heat", Quantity.percent(shown), shown, s.overheated() || spec == null ? shown : shown + spec.heat() / cap);
        g.rgb = s.overheated() || shown > 0.7F ? HudInk.RED : shown > 0.4F ? HudInk.AMBER : HudInk.REST;
        g.alarm = s.overheated();
        g.limits = true;
        // the limit of the core; what the fins add lies past the second mark; while it vents, where it is back
        float fins = cap > NanoSuit.HEAT_CAP + 0.5F ? NanoSuit.HEAT_CAP / cap : 0;
        g.marks = marks(s.overheated() && s.resumeHeat() > 0 ? s.resumeHeat() / cap : 0.7F, fins);
        int thermo = NanoSuit.level(f.player, SuitModuleType.THERMOREGULATOR);
        if (thermo > 0) g.note = thermo >= 2 ? "\u00d72.5" : "\u00d72";
        return g;
    }

    private static float[] marks(float a, float b) {
        boolean one = a > 0.01F && a < 0.99F, two = b > 0.01F && b < 0.99F && Math.abs(a - b) > 0.01F;
        return one && two ? new float[]{a, b} : one ? new float[]{a} : two ? new float[]{b} : new float[0];
    }

    /** What an action takes from the coherence or from the reserve. */
    private static float price(String key, boolean coherence) {
        if (key.isEmpty() || coherence != QuantumActions.isActionKey(key)) return 0;
        if (coherence) {
            var spec = QuantumActions.spec(UnitRef.byKey(key));
            return spec == null ? 0 : (float) spec.coherenceCost();
        }
        SuitModuleType type = SuitModuleType.byId(key);
        var spec = type == null ? null : NanoConfig.burst(type);
        return spec == null ? 0 : spec.reserveCost();
    }

    // ------------------------------------------------------------------ actions

    /** The part all actions share: when it was used, refused and ready. */
    private static Horizon.Slot slot(int i, String what, String key, float t, int used, int denied) {
        Horizon.Slot o = SLOTS[i];
        if (!what.equals(LAST_KEY[i])) {
            LAST_KEY[i] = what;
            changedAt = t;
            WAS_READY[i] = true;
            READY_AT[i] = -1000;
        }
        if (o.ready && !WAS_READY[i]) READY_AT[i] = t;
        WAS_READY[i] = o.ready;
        o.key = key;
        o.sinceReady = Math.max(0, t - READY_AT[i]) / 20;
        o.sinceUse = Math.max(0, t - used) / 20;
        o.sinceRefusal = Math.max(0, t - denied) / 20;
        return o;
    }

    private static void clean(Horizon.Slot o, int order, HudIcon icon, int rgb, Object name) {
        o.order = order;
        o.icon = icon;
        o.rgb = rgb;
        o.name = name;
        o.empty = o.active = o.ready = false;
        o.charged = o.left = 1;
        o.seconds = o.more = 0;
        o.charges = o.chargesMax = 0;
        o.sinceCharge = 99;
        o.refusal = null;
    }

    private static Horizon.Slot action(int i, NanoPackets.CoreSync s, QuantumPackets.CoreSync q, float t) {
        String key = i == 0 ? s.primaryKey() : s.secondaryKey();
        int cd = i == 0 ? s.primaryCooldown() : s.secondaryCooldown(), cdMax = Math.max(1, i == 0 ? s.primaryCooldownMax() : s.secondaryCooldownMax());
        SuitModuleType type = SuitModuleType.byId(key);
        boolean wave = QuantumActions.isActionKey(key);
        Horizon.Slot o = SLOTS[i];
        clean(o, wave || key.isEmpty() && !s.online() ? HudInk.WAVE : HudInk.CELL, icon(type), wave ? HudInk.BLUE : HudInk.REST, name(key, type));
        o.empty = key.isEmpty();
        if (!o.empty) {
            float price = price(key, wave);
            if (wave) {
                o.ready = QuantumClient.ready(key, cd);
                if (cd <= 0 && !o.ready && q != null && price > 0) o.charged = Mth.clamp(q.coherence() / price, 0, 1);
                if (q != null) quantum(o, key, q, t);
            } else {
                o.ready = cd <= 0 && !s.overheated() && s.reserve() >= price;
                if (cd <= 0 && !o.ready && price > 0) o.charged = Mth.clamp(s.reserve() / price, 0, 1);
                if (type == SuitModuleType.OPTICAL_CAMO && NanoClient.camoNow() > 0) run(o, 1 - NanoClient.camoNow() / (float) Math.max(1, s.camoMax()));
                if (type == SuitModuleType.KINETIC_MESH && NanoClient.meshNow() > 0) run(o, NanoClient.meshNow() / (float) Math.max(1, s.meshMax()));
            }
            if (cd > 0) {
                o.charged = 1 - Mth.clamp(cd / (float) cdMax, 0, 1);
                o.seconds = cd / 20F;
            }
        }
        o.refusal = refusal(NanoClient.deniedReason[i]);
        return slot(i, key, label(i), t, NanoClient.usedAt[i], NanoClient.deniedAt[i]);
    }

    private static void run(Horizon.Slot o, float left) {
        o.active = true;
        o.left = Mth.clamp(left, 0, 1);
    }

    private static void quantum(Horizon.Slot o, String key, QuantumPackets.CoreSync q, float t) {
        QuantumActions.Kind kind = QuantumActions.kind(UnitRef.byKey(key));
        if (kind == null) return;
        switch (kind) {
            case BLINK -> {
                if (q.blinkMax() < 2) return;
                o.charges = q.blinkCharges();
                o.chargesMax = q.blinkMax();
                o.more = q.blinkRecharge() > 0 ? 1 - q.blinkRecharge() / (float) Math.max(1, q.blinkRechargeMax()) : 0;
                o.sinceCharge = Math.max(0, t - QuantumClient.chargeBackAt) / 20;
            }
            case FIELD -> { if (q.field()) run(o, q.coherence() / Math.max(1, q.max())); }
            case PHASE -> { if (q.phaseTicks() > 0) run(o, q.phaseTicks() / (float) Math.max(1, q.phaseMax())); }
            case DILATION -> { if (q.dilationTicks() > 0) run(o, q.dilationTicks() / (float) Math.max(1, q.dilationMax())); }
            default -> { }
        }
    }

    /** The arc discharge of the advanced propulsion core. */
    private static Horizon.Slot arc(int i, float t) {
        Horizon.Slot o = SLOTS[i];
        clean(o, HudInk.WAVE, HudIcon.ARC, HudInk.AMBER, Component.translatable("hud.mio_icif.skill.arc"));
        int cd = NanoClient.dischargeCooldownLeft();
        o.ready = cd <= 0;
        o.charged = 1 - Mth.clamp(cd / (float) Math.max(1, CoreConfig.dischargeCooldown()), 0, 1);
        o.seconds = cd / 20F;
        o.refusal = Component.translatable("hud.mio_icif.deny." + switch (NanoClient.coreDeniedReason) {
            case CoreEvents.DENY_COOLDOWN -> "cooldown";
            case CoreEvents.DENY_ENERGY -> "reserve";
            default -> "no_unit";
        });
        return slot(i, NanoSuit.CORE_BURST, NanoClient.coreKeyLabel(), t, NanoClient.dischargeAt, NanoClient.coreDeniedAt);
    }

    /** The longest wait seen since the last finisher: the server only tells what is left. */
    private static int finisherWait;

    /** The finisher of the squad on a key: how far it is charged. */
    private static Horizon.Slot finisher(int i, float t) {
        Horizon.Slot o = SLOTS[i];
        clean(o, HudInk.WAVE, HudIcon.VOLLEY, HudInk.BLUE, Component.translatable("gui.mio_icif.finisher.name"));
        var fin = SquadClient.finisher();
        o.ready = fin.charge() >= 100 && fin.cooldown() <= 0;
        o.charged = fin.cooldown() > 0 ? 1 - Mth.clamp(fin.cooldown() / (float) Math.max(1, finisherWait = Math.max(finisherWait, fin.cooldown())), 0, 1) : fin.charge() / 100F;
        if (fin.cooldown() <= 0) finisherWait = 0;
        o.seconds = fin.cooldown();
        o.empty = !SquadClient.commander();
        return slot(i, NanoSuit.SQUAD_FINISHER, label(i), t, NanoClient.usedAt[i], NanoClient.deniedAt[i]);
    }

    private static String label(int i) { return i == 0 ? NanoClient.keyLabel(NanoClient.PRIMARY_KEY, "V") : NanoClient.keyLabel(NanoClient.SECONDARY_KEY, "B"); }

    private static Component refusal(int reason) {
        return Component.translatable("hud.mio_icif.deny." + switch (reason) {
            case NanoBursts.DENY_OVERHEAT -> "overheat";
            case NanoBursts.DENY_COOLDOWN -> "cooldown";
            case NanoBursts.DENY_RESERVE -> "reserve";
            case NanoBursts.DENY_OFF -> "offline";
            case NanoBursts.DENY_CONFLICT -> "conflict";
            case NanoBursts.DENY_MOUNTED -> "mounted";
            case NanoClient.DENY_CHARGING -> "charging";
            case QuantumActions.DENY_DECOHERENT -> "decoherent";
            case QuantumActions.DENY_COHERENCE -> "coherence";
            case QuantumActions.DENY_BLOCKED -> "blocked";
            case QuantumActions.DENY_NO_TARGET -> "no_target";
            case QuantumActions.DENY_NO_WINGMAN -> "no_wingman";
            default -> "no_unit";
        });
    }

    private static String word(SuitModuleType type) { return type == null ? "standby" : icon(type) == HudIcon.UNIT ? "ready" : icon(type).name().toLowerCase(java.util.Locale.ROOT); }

    /** The word of a built-in action; the unit of an addon goes by its own name. */
    private static Component name(String key, SuitModuleType type) {
        UnitRef unit = type == null && !key.isEmpty() ? UnitRef.byKey(key) : null;
        return Component.translatable(unit != null ? unit.nameKey() : "hud.mio_icif.skill." + word(type));
    }

    private static HudIcon icon(SuitModuleType type) {
        return type == null ? HudIcon.UNIT : switch (type) {
            case MYOFIBER -> HudIcon.DASH;
            case EMP_EMITTER -> HudIcon.EMP;
            case OPTICAL_CAMO -> HudIcon.CAMO;
            case KINETIC_MESH -> HudIcon.MESH;
            case RECON_CLOUD -> HudIcon.RECON;
            case PHASE_JUMP_DRIVE -> HudIcon.BLINK;
            case PHASE_MODULATOR -> HudIcon.PHASE;
            case DEFLECTOR -> HudIcon.FIELD;
            case BEHAVIOR_PREDICTOR -> HudIcon.DILATION;
            case ENTANGLEMENT_RELAY -> HudIcon.VOLLEY;
            default -> HudIcon.UNIT;
        };
    }

    // ------------------------------------------------------------------ what runs

    public static void clocks(List<Brow.Clock> out, Visor.Frame f) {
        QuantumPackets.CoreSync q = QuantumClient.sync;
        if (q != null && FcsClientConfig.quantumHud()) {
            if (q.phaseTicks() > 0) out.add(new Brow.Clock(HudIcon.PHASE, HudInk.WAVE, HudInk.BLUE, q.phaseTicks() / (float) Math.max(1, q.phaseMax()), q.phaseTicks() / 20F, 0));
            if (q.dilationTicks() > 0) out.add(new Brow.Clock(HudIcon.DILATION, HudInk.WAVE, HudInk.BLUE, q.dilationTicks() / (float) Math.max(1, q.dilationMax()), q.dilationTicks() / 20F, 0));
            if (q.field()) {   // it lasts as long as the coherence does
                double drain = QuantumConfig.fieldPerSecond();
                out.add(new Brow.Clock(HudIcon.FIELD, HudInk.WAVE, HudInk.REST, q.coherence() / Math.max(1, q.max()), drain <= 0 ? -1 : (float) Math.min(99, q.coherence() / drain), 0));
            }
        }
        NanoPackets.CoreSync s = NanoClient.sync;
        if (s == null || !FcsClientConfig.nanoHud()) return;
        int camo = NanoClient.camoNow(), mesh = NanoClient.meshNow();
        if (camo > 0) {
            float left = Math.max(0, s.camoMax() - camo - f.partial);
            out.add(new Brow.Clock(HudIcon.CAMO, HudInk.CELL, HudInk.REST, left / Math.max(1, s.camoMax()), left / 20, 0));
        }
        if (mesh > 0) out.add(new Brow.Clock(HudIcon.MESH, HudInk.CELL, HudInk.AMBER, mesh / (float) Math.max(1, s.meshMax()), mesh / 20F, 0));
        if (s.reconTicks() > 0) out.add(new Brow.Clock(HudIcon.RECON, HudInk.CELL, HudInk.REST, s.reconTicks() / (float) Math.max(1, s.reconMax()), s.reconTicks() / 20F, NanoFx.reconCount()));
        if (NanoClient.hfSync && s.online()) out.add(new Brow.Clock(HudIcon.RESONANCE, HudInk.CELL, HudInk.BLUE, 1, -1, NanoClient.hfLevel));
    }

    // ------------------------------------------------------------------ at the aim point

    private static final String[] COMBOS = {"tunnel", "volley", "barrage", "momentum", "kinetic"};

    /** Two actions that met: two waves that run into each other, and the name of what came of it. And the hits of the own volley. */
    public static void aim(HudInk ink, Visor.Frame f) {
        if (!FcsClientConfig.quantumHud()) return;
        float t = ticks(f), age = (t - QuantumClient.comboAt) / 20;
        int kind = QuantumClient.comboKind;
        if (kind >= 0 && kind < COMBOS.length && age >= 0 && age < 1.5F) {
            float in = Math.min(1, age / 0.22F), a = Math.min(1, (1.5F - age) / 0.4F) * in, size = 8, y = f.cy + 48, reach = 92 - 40 * in * (2 - in);
            Component name = Component.translatable("hud.mio_icif.quantum.combo." + COMBOS[kind]);
            float half = ink.width(name, size) / 2 + 6;
            ink.push();
            ink.fade(a);
            ink.text(name, f.cx, y - ink.height(size) / 2, size, 0.5F, HudInk.REST, 1);
            for (int s = -1; s <= 1; s += 2) ink.band(f.cx + s * (half + reach), y, f.cx + s * half, y, 1.6F, HudInk.WAVE, 1, 1, in, ink.time * 9, HudInk.BLUE, 0.9F);
            ink.pop();
        }
        float hit = (t - QuantumClient.volleyHitAt) / 20;
        if (hit < 0 || hit > 1.2F || QuantumClient.volleyHits <= 0) return;
        float a = Math.min(1, hit * 10) * Math.min(1, (1.2F - hit) * 2.5F), pop = 1 + 0.25F * Math.max(0, 1 - hit * 5);
        ink.text(Component.translatable("hud.mio_icif.quantum.volley_hits", QuantumClient.volleyHits), f.cx, f.cy + 26, 6 * pop, 0.5F, HudInk.BLUE, a);
    }

    // ------------------------------------------------------------------ at the rim

    private static float selfBurstAt = -1000;

    /** The own pulse or discharge left the body (by {@link NanoFx}). */
    static void burst() { selfBurstAt = NanoClient.ticks; }

    /** What the wearer feels: only from inside. */
    public static void rim(HudInk ink, Visor.Frame f) {
        if (!f.firstPerson) return;
        float t = ticks(f), soft = Math.min(1, FcsClientConfig.flashScale());
        NanoPackets.CoreSync s = NanoClient.sync;
        float n = FcsClientConfig.nanoFx() * soft;
        if (nano(s) && n > 0) {
            int camo = NanoClient.camoNow();
            if (camo > 0) ink.rim(HudInk.RIM_WAVE, HudInk.CELL, 0, HudInk.PI, 0.17F, 1, t / 20 * 0.25F, 2, HudInk.DIM, 0.34F * Math.min(1, camo / 10F) * n);
            if (NanoClient.meshNow() > 0) ink.rim(HudInk.RIM_WAVE, HudInk.CELL, 0, HudInk.PI, 0.12F, 1, t / 20 * 0.1F, 2, HudInk.AMBER, 0.42F * n);
            if (NanoClient.dashTick >= 0) ink.rim(HudInk.RIM_STREAKS, HudInk.CELL, 0, HudInk.PI, 1, 1, ink.time, 1, HudInk.REST, 0.8F * (1 - (NanoClient.dashTick + f.partial) / 8) * n);
            float hot = (t - NanoClient.overheatAt) / 20;
            if (s.overheated() || hot < 1) {
                float k = s.overheated() ? f.calm ? 0.55F : 0.55F + 0.3F * Mth.sin(ink.time * 5) : 1 - hot;
                ink.rim(HudInk.RIM_WAVE, HudInk.CELL, HudInk.PI, 1.9F, 0.22F, 0.55F, ink.time * 0.4F, 2, HudInk.RED, 0.6F * k * n);
            } else {   // the last part of the way there: it creeps up from below
                float near = Mth.clamp((s.heat() / Math.max(1, s.heatCap()) - 0.7F) / 0.3F, 0, 1);
                if (near > 0) ink.rim(HudInk.RIM_WAVE, HudInk.CELL, HudInk.PI, 0.7F + 0.8F * near, 0.10F + 0.08F * near, 0.8F, ink.time * 0.2F, 2, HudInk.AMBER, (0.15F + 0.35F * near) * n);
            }
        }
        float burst = (t - selfBurstAt) / 20;
        if (burst >= 0 && burst < 0.7F) ink.rim(HudInk.RIM_WAVE, HudInk.CELL, 0, HudInk.PI, 0.45F, 1, burst, 0.4F + 3 * burst, HudInk.BLUE, 0.9F * (1 - burst / 0.7F) * n);

        QuantumPackets.CoreSync q = QuantumClient.sync;
        float u = FcsClientConfig.quantumFx() * soft;
        if (!quantum(q) || u <= 0) return;
        if (q.decoherent() <= 0) {   // the light frays before it is lost
            float low = Mth.clamp(1 - q.coherence() / (0.25F * Math.max(1, q.max())), 0, 1);
            if (low > 0) ink.rim(HudInk.RIM_WAVE, HudInk.WAVE, 0, HudInk.PI, 0.10F + 0.08F * low, 0.45F - 0.3F * low, ink.time * 0.3F, 2, HudInk.RED, 0.4F * low * u);
        }
        float blink = (t - QuantumClient.blinkAt) / 20;
        if (blink >= 0 && blink < 0.4F) {   // the world comes back into phase
            float k = 1 - blink / 0.4F;
            ink.rim(HudInk.RIM_STREAKS, HudInk.WAVE, 0, HudInk.PI, 1, 1, ink.time, 1, HudInk.BLUE, k * k * u);
            ink.rim(HudInk.RIM_WAVE, HudInk.WAVE, 0, HudInk.PI, 0.5F, 1, blink, 0.2F + 5 * blink, HudInk.REST, 0.9F * k * u);
        }
        if (q.phaseTicks() > 0) {
            float k = Mth.clamp(q.phaseTicks() / 4F, 0, 1) * Mth.clamp((t - QuantumClient.phaseAt) / 4, 0, 1);
            ink.rim(HudInk.RIM_DARK, 0, 0, HudInk.PI, 0.55F, 1, ink.time, 0.55F, 0x0A1430, 0.55F * k * u);
            ink.rim(HudInk.RIM_WAVE, HudInk.WAVE, 0, HudInk.PI, 0.32F, 0.9F, ink.time * 0.5F, 2, HudInk.BLUE, 0.6F * k * u);
        }
        float hit = (t - QuantumClient.fieldHitAt) / 20;
        if (hit >= 0 && hit < 0.9F) ink.rim(HudInk.RIM_WAVE, HudInk.WAVE, (float) Math.toRadians(QuantumClient.fieldHitAngle), 0.75F, 0.38F, 1, hit, 0.3F + 2.4F * hit, HudInk.BLUE, 0.9F * (1 - hit / 0.9F) * u);
        if (q.dilationTicks() > 0) {   // light from a slower world: dark, and red
            float k = Mth.clamp((t - QuantumClient.dilationOnAt) / 8, 0, 1) * Mth.clamp(q.dilationTicks() / 8F, 0, 1);
            ink.rim(HudInk.RIM_DARK, 0, 0, HudInk.PI, 0.6F, 1, ink.time, 0.7F, 0x180A10, 0.6F * k * u);
            ink.rim(HudInk.RIM_WAVE, HudInk.WAVE, 0, HudInk.PI, 0.26F, 0.85F, ink.time * 0.12F, 2, 0xC96A58, 0.42F * k * u);
        }
    }
}
