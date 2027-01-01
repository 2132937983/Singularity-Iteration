// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.client.hud.ArrivalFigure;
import com.miophas.singularity_iteration.common.client.advent.Fittings;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.client.hud.FlightRing;
import com.miophas.singularity_iteration.common.client.hud.HudInk;
import com.miophas.singularity_iteration.common.client.hud.Visor;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.suit.SuitEnergyPool;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.SuitSensorData;
import com.miophas.singularity_iteration.common.suit.SuitServer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;

/**
 * 0.1.11.289: the first-person suit-up, for any way a suit piece goes on (the Armory, the inventory, a dispenser).
 * <ul>
 *   <li>Each nano or quantum piece that goes on answers at the rim of the view on its side (boots the bottom, leggings the
 *       bottom and the lower sides, chestplate all round, helmet the top) and dips the camera; the chestplate also narrows the
 *       view for a moment.</li>
 *   <li>When the set is complete, or a suit helmet goes on, the suit boots ({@link SuitUpRules}): with a new helmet the
 *       lids close to black and open with the visor boot; the self-check list ticks the pieces, energy, shield and each
 *       installed unit, and each unit's HUD lights when its line does; then the set title. Within
 *       {@link SuitUpRules#COMBAT_TICKS} ticks of a hit the short version runs: no lids, no list, all units at once.</li>
 * </ul>
 * The client option {@code visor_boot} turns the boot off (the impacts stay).
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class SuitUpHud {
    private SuitUpHud() {}

    /** Feet, legs, chest, head: the order of the impact tables and the list. */
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD};
    private static final String[] PIECE_KEYS = {"feet", "legs", "chest", "head"};

    private record Impact(int slot, long at) { }

    private record Unit(SuitModuleType type, int color, Component name) { }

    private static final class Seq {
        long start;
        boolean full, lids, bootDone;
        /** The figure of the pieces that flew in stands already: the check takes it over. */
        boolean figure;
        boolean[] pieces = new boolean[4];
        boolean shield;
        List<Unit> units = new ArrayList<>();
        Component set;
    }

    private static Item[] prev;
    private static boolean prevFull;
    private static long tick, lastHurt = -10_000;
    private static final List<Impact> IMPACTS = ClientState.perLevel(new ArrayList<>());
    private static Seq seq;

    @SubscribeEvent
    static void layers(RegisterGuiLayersEvent event) {
        event.registerBelow(VanillaGuiLayers.CHAT, ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "suit_up"), (g, delta) -> {
            if (seq != null || !IMPACTS.isEmpty() || ArrivalHud.shows()) Visor.draw(g, delta, SuitUpHud::draw);
        });
    }

    // ------------------------------------------------------------------ state

    /** Once a client tick, before the visor boot check of {@link FcsClient}. */
    static void tick(Minecraft mc, LocalPlayer player) {
        tick++;
        ArrivalHud.tick();
        if (player.hurtTime > 0) lastHurt = tick;
        Item[] now = new Item[4];
        for (int i = 0; i < 4; i++) {
            ItemStack stack = player.getItemBySlot(SLOTS[i]);
            // 0.1.11.463: what still closes round the wearer does not count; the lids shut with the last part of the visor
            now[i] = SuitModules.isSuitPiece(stack) && Fittings.left(player, SLOTS[i]) <= (i == 3 ? SuitUpRules.SHUT : 0) ? stack.getItem() : null;
        }
        boolean full = SuitEnergyPool.fullSet(player) != null && now[0] != null && now[1] != null && now[2] != null && now[3] != null;
        if (prev == null) {
            // joining with a suit on: boot it, without impacts
            prev = now;
            prevFull = full;
            if (FcsClientConfig.visorBoot() && (full || now[3] != null)) start(player, tick, now[3] != null);
            return;
        }
        int k = 0;
        long latest = tick;
        for (int i = 0; i < 4; i++) {
            if (now[i] == null || now[i] == prev[i]) continue;
            long at = tick + (long) k * SuitUpRules.IMPACT_STAGGER;
            IMPACTS.add(new Impact(i, at));
            latest = Math.max(latest, at);
            k++;
        }
        boolean helmetOn = now[3] != null && now[3] != prev[3];
        if (FcsClientConfig.visorBoot() && (full && !prevFull || helmetOn)) start(player, latest, helmetOn);
        prev = now;
        prevFull = full;
        IMPACTS.removeIf(im -> tick - im.at > SuitUpRules.IMPACT_TICKS);
        if (seq != null) {
            float age = tick - seq.start;
            float bootAt = seq.full && seq.lids ? SuitUpRules.BOOT : 0;
            if (age == SuitUpRules.SHUT && seq.full && seq.lids) mc.getSoundManager().play(SimpleSoundInstance.forUI(mio_icif_sounds.ARMORY_SEAL.get(), 1.0F, 0.35F));
            if (!seq.bootDone && age >= bootAt) {
                seq.bootDone = true;
                if (seq.lids) {
                    Visor.boot();
                    SuitBoot.visor(player);
                    int wake = Visor.wake(player);
                    mc.getSoundManager().play(SimpleSoundInstance.forUI(mio_icif_sounds.VISOR_BOOT.get(), SuitBoot.pitch(wake), wake == HudInk.UMBRA ? 0.3F : 0.5F));
                }
            }
            if (age > SuitUpRules.end(seq.full, seq.units.size())) seq = null;
        }
    }

    private static void start(LocalPlayer player, long at, boolean lids) {
        Seq s = new Seq();
        s.start = at;
        s.full = tick - lastHurt >= SuitUpRules.COMBAT_TICKS;
        s.lids = lids;
        s.figure = ArrivalHud.active();
        ItemStack[] order = new ItemStack[4];
        for (int i = 0; i < 4; i++) {
            order[i] = player.getItemBySlot(SLOTS[i]);
            s.pieces[i] = SuitModules.isSuitPiece(order[i]);
        }
        boolean quantum = false;
        for (ItemStack st : order) quantum |= SuitModules.isQuantumPiece(st);
        s.set = Component.translatable("hud.mio_icif.suitup.set." + (quantum ? "quantum" : "nano"));
        // units from the head down: the visor units first
        for (int i = 3; i >= 0; i--) {
            for (String id : SuitModules.installed(order[i]).ids()) {
                SuitModuleType type = SuitModuleType.byId(id);
                s.units.add(new Unit(type, type != null ? type.color() : 0xB0B0B0, Component.translatable("module.mio_icif." + id)));
                if (type == SuitModuleType.DEFLECTOR) s.shield = true;
            }
        }
        seq = s;
    }

    /** True while a suit-up runs (the old Armory corner scan steps aside). */
    public static boolean active() {
        return seq != null;
    }

    /** True while the suit-up will boot the visor itself ({@link FcsClient} skips its own boot). */
    static boolean ownsBoot() {
        return seq != null && seq.lids && tick - seq.start <= SuitUpRules.BOOT + 1 || helmetCloses();
    }

    /** 0.1.11.463: the helmet is on and not shut: there is no visor yet to show anything on. */
    private static boolean helmetCloses() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && Fittings.left(player, EquipmentSlot.HEAD) > 0;
    }

    /** False until the line of {@code type} ticked in a running suit-up; true otherwise. */
    static boolean online(SuitModuleType type) {
        Seq s = seq;
        if (s == null) return !helmetCloses();
        int n = s.units.size();
        for (int i = 0; i < n; i++) {
            if (s.units.get(i).type == type) return tick - s.start >= SuitUpRules.moduleAt(s.full, i, n);
        }
        return true;
    }

    static {
        ClientState.onSessionEnd(() -> { prev = null; prevFull = false; seq = null; lastHurt = -10_000; });
    }

    // ------------------------------------------------------------------ camera

    @SubscribeEvent
    static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        if (IMPACTS.isEmpty() || !Minecraft.getInstance().options.getCameraType().isFirstPerson()) return;
        float now = tick + (float) event.getPartialTick();
        float pitch = 0, roll = 0;
        for (Impact im : IMPACTS) {
            float s = SuitUpRules.impact(now - im.at);
            pitch += SuitUpRules.DIP[im.slot] * s;
            roll += SuitUpRules.ROLL[im.slot] * s;
        }
        event.setPitch(event.getPitch() + pitch);
        event.setRoll(event.getRoll() + roll);
    }

    @SubscribeEvent
    static void onFov(ViewportEvent.ComputeFov event) {
        if (IMPACTS.isEmpty() || !Minecraft.getInstance().options.getCameraType().isFirstPerson()) return;
        float now = tick + (float) event.getPartialTick();
        float punch = 0;
        for (Impact im : IMPACTS) if (im.slot == 2) punch += SuitUpRules.CHEST_FOV * SuitUpRules.impact(now - im.at);
        if (punch > 0) event.setFOV(event.getFOV() - punch);
    }

    // ------------------------------------------------------------------ drawing

    private static void draw(HudInk ink, Visor.Frame f) {
        if (!f.firstPerson) {
            ArrivalHud.draw(ink, f, false);
            return;
        }
        float now = tick + f.partial, flash = 0.4F + 0.6F * Math.min(1, FcsClientConfig.flashScale());
        for (Impact im : IMPACTS) impact(ink, f, im.slot, now - im.at, flash);
        Seq s = seq;
        float age = s == null ? -1 : now - s.start;
        if (age >= 0 && s.full && s.lids) lids(ink, f, age);
        ArrivalHud.draw(ink, f, age >= SuitUpRules.LIST && s.full);      // over the lids: when it is dark inside, the figure is what is left
        if (age < 0) return;
        float done = SuitUpRules.done(s.full, s.units.size());
        if (s.full) {
            if (age >= SuitUpRules.LIST && age < done + SuitUpRules.FADE_TO) list(ink, f, s, age, done);
        }
        if (age >= done) title(ink, f, s, age - done);
    }

    /** A piece locks: its side of the view answers in the pattern of the suit. */
    private static void impact(HudInk ink, Visor.Frame f, int slot, float age, float flash) {
        float s = SuitUpRules.impact(age);
        if (s <= 0.01F) return;
        float from = slot == 3 ? 0 : HudInk.PI, sector = switch (slot) { case 0 -> 0.9F; case 1 -> 1.7F; case 2 -> HudInk.PI; default -> 1.2F; };
        ink.rim(HudInk.RIM_WAVE, f.order, from, sector, slot == 2 ? 0.26F : 0.2F, 1, age / 20, 3, HudInk.REST, s * flash);
    }

    /** The helmet closes, stays shut ("sealed") and opens with the visor, each suit in its own way; who wants no flicker gets plain lids. */
    private static void lids(HudInk ink, Visor.Frame f, float age) {
        float c;
        if (age < SuitUpRules.SHUT) c = smooth(age / SuitUpRules.SHUT);
        else if (age < SuitUpRules.BOOT) c = 1;
        else if (age < SuitUpRules.BOOT + SuitUpRules.OPEN) c = 1 - smooth((age - SuitUpRules.BOOT) / SuitUpRules.OPEN);
        else return;
        ink.rim(HudInk.RIM_LIDS, f.calm ? HudInk.RELAY : Visor.wake(f.player), 0, HudInk.PI, age < SuitUpRules.BOOT ? 1 : 2, 1, ink.time, 1 - c, HudInk.REST, 1);
        if (c > 0.999F) ink.text(Component.translatable("hud.mio_icif.suitup.sealed"), f.cx, f.cy - ink.height(7) - 6, 7, 0.5F, HudInk.REST, 0.9F);
    }

    private static final float[] FIGURE = ArrivalFigure.WIDTH;
    private static final float LIST_SIZE = ArrivalFigure.SIZE;
    /** Units: where the list ends on the right. */
    public static final float LIST_END = 150;

    /** The suit checks itself: a figure whose four pieces come in, what it has in store, then its units one by one. */
    private static void list(HudInk ink, Visor.Frame f, Seq s, float age, float done) {
        float fade = age < done + SuitUpRules.FADE_FROM ? 1 : 1 - (age - done - SuitUpRules.FADE_FROM) / (SuitUpRules.FADE_TO - SuitUpRules.FADE_FROM);
        float x = ArrivalFigure.X, y = f.view.h() * 0.19F, row = ArrivalFigure.ROW, tall = ink.height(LIST_SIZE), right = x + 126, a0 = in(age, SuitUpRules.LIST);
        ink.push();
        ink.fade(fade);
        float end = ink.text(s.set, x, y, LIST_SIZE, 0, HudInk.REST, a0);
        ink.text(Component.translatable("hud.mio_icif.suitup.check"), end + 6, y, LIST_SIZE, 0, HudInk.DIM, 0.8F * a0);
        y += tall + 3;
        ink.line(x, y, x + (right - x) * smooth(in(age, SuitUpRules.LIST, 8)), y, 0.7F, HudInk.REST, 0.45F * a0);
        y += 9;
        for (int i = 3; i >= 0; i--, y += row) {
            float a = in(age, SuitUpRules.LIST + 2 + i * SuitUpRules.PIECE_STEP), w = FIGURE[i];
            float there = s.figure && s.pieces[i] ? 1 : a;
            if (s.pieces[i] && there > 0) ink.band(x + 14 - w, y, x + 14 + w, y, 3, f.order, 1, 1, there, 0, HudInk.REST, Math.max(a, 0.9F * there));
            else ink.line(x + 14 - w, y, x + 14 + w, y, 0.8F, HudInk.DIM, 0.45F * a0, 2.4F, 0.5F, 0);
            ink.text(Component.translatable("hud.mio_icif.suitup.piece." + PIECE_KEYS[i]), x + 36, y - tall / 2, LIST_SIZE, 0, s.pieces[i] ? HudInk.REST : HudInk.DIM, s.pieces[i] ? 0.35F + 0.6F * a : 0.45F * a0);
        }
        y += 4;
        float charge = Mth.clamp(SuitServer.suitCharge(f.player), 0, 1), ae = in(age, SuitUpRules.ENERGY);
        store(ink, "energy", x, y, right, tall, charge * in(age, SuitUpRules.ENERGY, 8), charge, f.order, HudInk.REST, ae);
        y += row + 2;
        if (s.shield) {
            int max = SuitSensorData.shieldMax();
            float share = max <= 0 ? 0 : Mth.clamp(SuitSensorData.shieldPoints() / max, 0, 1), as = in(age, SuitUpRules.SHIELD);
            store(ink, "shield", x, y, right, tall, share * in(age, SuitUpRules.SHIELD, 8), share, HudInk.WAVE, ShieldFxRules.BLUE, as);
            y += row + 2;
        }
        int n = s.units.size();
        if (n > 0) {
            float ah = in(age, SuitUpRules.MODULES - 3);
            ink.text(Component.translatable("hud.mio_icif.suitup.modules"), x, y, LIST_SIZE, 0, HudInk.DIM, 0.8F * ah);
            y += row + 1;
            int rows = Math.max(1, (int) ((f.view.h() - 92 - y) / row));
            for (int i = 0; i < n; i++) {
                float at = SuitUpRules.moduleAt(true, i, n), a = in(age, at);
                if (a <= 0) break;
                Unit u = s.units.get(i);
                float ux = x + 4 + i / rows * 104, uy = y + i % rows * row, fresh = Mth.clamp(1 - (age - at) / 5, 0, 1);
                ink.dot(ux, uy + tall / 2, 1.7F, u.color, a);
                if (fresh > 0) ink.circle(ux, uy + tall / 2, 2 + 6 * (1 - fresh), 1, u.color, fresh);
                ink.text(u.name, ux + 7, uy, LIST_SIZE, 0, FlightRing.mix(HudInk.REST, 0xFFFFFF, fresh), a * (0.75F + 0.25F * fresh));
            }
        }
        ink.pop();
    }

    /** What the suit has in store: its name, a grating, a number. */
    private static void store(HudInk ink, String key, float x, float y, float right, float tall, float shown, float share, int order, int rgb, float a) {
        if (a <= 0) return;
        ink.text(Component.translatable("hud.mio_icif.suitup." + key), x, y - tall / 2, LIST_SIZE, 0, HudInk.REST, 0.9F * a);
        ink.band(x + 36, y, right - 24, y, 2.4F, order, shown, shown, 1, 0, rgb, 0.95F * a);
        ink.digits(Quantity.percent(share), right, y - 3, 6, 1, rgb, a);
    }

    /** The suit is one: its name, and under it the light falls into step. */
    private static void title(HudInk ink, Visor.Frame f, Seq s, float age) {
        float life = s.full ? 50 : 34;
        if (age > life) return;
        float a = Math.min(1, age / 4) * Mth.clamp((life - age) / 10, 0, 1), k = smooth(Math.min(1, age / 9));
        if (a <= 0) return;
        Component line = Component.translatable("hud.mio_icif.suitup.title", s.set);
        float size = s.full ? 12 : 8, y = f.view.h() * (s.full ? 0.27F : 0.31F), half = (ink.width(line, size) / 2 + 14) * k, low = y + ink.height(size) + 4;
        ink.text(line, f.cx, y, size, 0.5F, HudInk.REST, a);
        ink.band(f.cx - half, low, f.cx + half, low, s.full ? 1.8F : 1.3F, f.order, 1, 1, 0.2F + 0.8F * k, 0, HudInk.REST, 0.9F * a);
        if (s.full) ink.text(Component.translatable("hud.mio_icif.suitup.subtitle"), f.cx, low + 5, 5.6F, 0.5F, HudInk.DIM, 0.85F * a);
    }

    private static float in(float age, float at) { return in(age, at, 3); }

    private static float in(float age, float at, float len) { return Mth.clamp((age - at) / len, 0, 1); }

    private static float smooth(float u) {
        u = Mth.clamp(u, 0, 1);
        return u * u * (3 - 2 * u);
    }
}
