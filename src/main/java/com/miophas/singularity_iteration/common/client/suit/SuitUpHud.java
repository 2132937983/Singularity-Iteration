// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.suit.SuitEnergyPool;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.SuitSensorData;
import com.miophas.singularity_iteration.common.suit.SuitServer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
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
 *   <li>Each nano or quantum piece that goes on hits the screen edge on its side (boots the bottom, leggings the bottom
 *       and the lower sides, chestplate all round, helmet the top) and dips the camera; the chestplate also narrows the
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
        event.registerBelow(VanillaGuiLayers.CHAT, ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "suit_up"), SuitUpHud::render);
    }

    // ------------------------------------------------------------------ state

    /** Once a client tick, before the visor boot check of {@link FcsClient}. */
    static void tick(Minecraft mc, LocalPlayer player) {
        tick++;
        if (player.hurtTime > 0) lastHurt = tick;
        Item[] now = new Item[4];
        for (int i = 0; i < 4; i++) {
            ItemStack stack = player.getItemBySlot(SLOTS[i]);
            now[i] = SuitModules.isSuitPiece(stack) ? stack.getItem() : null;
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
            if (!seq.bootDone && age >= bootAt) {
                seq.bootDone = true;
                if (seq.lids) {
                    FcsHud.boot();
                    SuitBoot.visor(player);
                    mc.getSoundManager().play(SimpleSoundInstance.forUI(
                        mio_icif_sounds.VISOR_BOOT.get(), 1.0F, 0.5F));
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
        return seq != null && seq.lids && tick - seq.start <= SuitUpRules.BOOT + 1;
    }

    /** True while a suit-up runs: {@link FcsHud} leaves out its boot log (the list, or in combat nothing, takes its place). */
    static boolean listShowing() {
        return seq != null;
    }

    /** False until the line of {@code type} ticked in a running suit-up; true otherwise. */
    static boolean online(SuitModuleType type) {
        Seq s = seq;
        if (s == null) return true;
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

    private static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || !mc.options.getCameraType().isFirstPerson()) return;
        int w = g.guiWidth(), h = g.guiHeight();
        float now = tick + delta.getGameTimeDeltaPartialTick(false);
        for (Impact im : IMPACTS) {
            float s = SuitUpRules.impact(now - im.at);
            if (s > 0.01F) edge(g, w, h, im.slot, s);
        }
        Seq s = seq;
        if (s == null) return;
        float age = now - s.start;
        if (age < 0) return;
        int primary = FcsClientConfig.primary();
        int n = s.units.size();
        float done = SuitUpRules.done(s.full, n);
        if (s.full) {
            if (s.lids) lids(g, w, h, age, primary);
            if (age >= SuitUpRules.LIST && age < done + SuitUpRules.FADE_TO) list(g, mc, h, s, age, done, primary);
        }
        if (age >= done) title(g, w, h, s, age - done, primary);
    }

    /** The flash of a piece locking, on its screen edge. */
    private static void edge(GuiGraphics g, int w, int h, int slot, float s) {
        int t = Math.max(6, h / 26);
        int rgb = 0xCFE8FF;
        boolean top = slot == 2 || slot == 3, bottom = slot != 3, sides = slot == 1 || slot == 2;
        float sideFrom = slot == 1 ? 0.55F : 0F;
        for (int i = 0; i < t; i++) {
            float a = (i == 0 ? 0.95F : 0.75F) * s * (1 - i / (float) t) * (1 - i / (float) t);
            int c = FcsDraw.argb(rgb, a);
            if (top) g.fill(0, i, w, i + 1, c);
            if (bottom) g.fill(0, h - i - 1, w, h - i, c);
            if (sides) {
                int y0 = Math.round(h * sideFrom);
                g.fill(i, y0, i + 1, h, c);
                g.fill(w - i - 1, y0, w - i, h, c);
            }
        }
    }

    /** The helmet lids: close, stay shut ("sealed"), open with the visor boot. */
    private static void lids(GuiGraphics g, int w, int h, float age, int primary) {
        float c;
        if (age < SuitUpRules.SHUT) c = smooth(age / SuitUpRules.SHUT);
        else if (age < SuitUpRules.BOOT) c = 1;
        else if (age < SuitUpRules.BOOT + 3) c = 1 - smooth((age - SuitUpRules.BOOT) / 3F);
        else return;
        int half = Math.round(h / 2F * c);
        g.fill(0, 0, w, half, 0xF2000000);
        g.fill(0, h - half, w, h, 0xF2000000);
        int line = FcsDraw.argb(primary, 0.9F), glow = FcsDraw.argb(primary, 0.22F);
        g.fill(0, half - 1, w, half, line);
        g.fill(0, half, w, half + 3, glow);
        g.fill(0, h - half, w, h - half + 1, line);
        g.fill(0, h - half - 3, w, h - half, glow);
        if (c > 0.999F) {
            FcsDraw.textCentered(g, Component.translatable("hud.mio_icif.suitup.sealed").getString(), w / 2F, h / 2F - 12,
                FcsDraw.argb(primary, 0.85F), 0.7F);
        }
    }

    /** The self-check list at the left. */
    private static void list(GuiGraphics g, Minecraft mc, int h, Seq s, float age, float done, int primary) {
        float fade = age < done + SuitUpRules.FADE_FROM ? 1F
            : 1F - (age - done - SuitUpRules.FADE_FROM) / (SuitUpRules.FADE_TO - SuitUpRules.FADE_FROM);
        float x = 14, y = h * 0.24F, row = 7.5F, scale = 0.7F;
        float vx = x + 78;
        float a0 = in(age, SuitUpRules.LIST) * fade;
        FcsDraw.text(g, s.set.getString() + " // " + Component.translatable("hud.mio_icif.suitup.check").getString(), x, y,
            FcsDraw.argb(primary, a0), scale);
        FcsDraw.fill(g, x, y + 6.5F, x + 100, y + 7, FcsDraw.argb(primary, 0.5F * a0));
        y += row + 2;
        for (int i = 0; i < 4; i++) {
            float a = in(age, SuitUpRules.LIST + 2 + i * SuitUpRules.PIECE_STEP) * fade;
            if (a <= 0) { y += row; continue; }
            FcsDraw.text(g, Component.translatable("hud.mio_icif.suitup.piece." + PIECE_KEYS[i]).getString(), x, y, FcsDraw.argb(primary, a * 0.85F), scale);
            String v = s.pieces[i] ? Component.translatable("hud.mio_icif.suitup.locked").getString() : "—";
            FcsDraw.text(g, v, vx, y, FcsDraw.argb(s.pieces[i] ? 0xFFFFFF : 0x808080, a), scale);
            y += row;
        }
        float ae = in(age, SuitUpRules.ENERGY) * fade;
        if (ae > 0) {
            float charge = SuitServer.suitCharge(mc.player);
            FcsDraw.text(g, Component.translatable("hud.mio_icif.suitup.energy").getString(), x, y, FcsDraw.argb(primary, ae * 0.85F), scale);
            FcsDraw.text(g, Math.round(charge * 100) + "%", vx, y, FcsDraw.argb(0xFFFFFF, ae), scale);
            FcsDraw.fill(g, vx + 22, y + 1.5F, vx + 22 + 30, y + 3.5F, FcsDraw.argb(primary, 0.25F * ae));
            FcsDraw.fill(g, vx + 22, y + 1.5F, vx + 22 + 30 * Mth.clamp(charge * in(age, SuitUpRules.ENERGY, 8), 0, 1), y + 3.5F, FcsDraw.argb(primary, 0.9F * ae));
        }
        y += row;
        if (s.shield) {
            float as = in(age, SuitUpRules.SHIELD) * fade;
            if (as > 0) {
                int max = SuitSensorData.shieldMax();
                float share = max <= 0 ? 0F : SuitSensorData.shieldPoints() / max;
                FcsDraw.text(g, Component.translatable("hud.mio_icif.suitup.shield").getString(), x, y, FcsDraw.argb(ShieldFxRules.BLUE, as * 0.9F), scale);
                FcsDraw.text(g, Math.round(share * 100) + "%", vx, y, FcsDraw.argb(0xFFFFFF, as), scale);
                FcsDraw.fill(g, vx + 22, y + 1.5F, vx + 22 + 30, y + 3.5F, FcsDraw.argb(ShieldFxRules.BLUE, 0.25F * as));
                FcsDraw.fill(g, vx + 22, y + 1.5F, vx + 22 + 30 * Mth.clamp(share, 0, 1), y + 3.5F, FcsDraw.argb(ShieldFxRules.BLUE, 0.9F * as));
            }
            y += row;
        }
        int n = s.units.size();
        if (n == 0) return;
        float ah = in(age, SuitUpRules.MODULES - 3) * fade;
        if (ah > 0) FcsDraw.text(g, Component.translatable("hud.mio_icif.suitup.modules").getString(), x, y + 1, FcsDraw.argb(primary, ah * 0.6F), scale);
        y += row + 1;
        for (int i = 0; i < n; i++) {
            Unit u = s.units.get(i);
            float at = SuitUpRules.moduleAt(true, i, n);
            float a = in(age, at) * fade;
            if (a <= 0) break;
            float flash = Mth.clamp(1 - (age - at) / 4F, 0, 1);
            FcsDraw.fill(g, x, y + 1, x + 3, y + 4, FcsDraw.argb(u.color, a));
            FcsDraw.text(g, u.name.getString(), x + 6, y, FcsDraw.argb(mixWhite(u.color, flash), a * 0.9F), scale);
            FcsDraw.text(g, Component.translatable("hud.mio_icif.suitup.online").getString(), vx, y, FcsDraw.argb(mixWhite(u.color, 0.4F + 0.6F * flash), a), scale);
            y += row;
        }
    }

    /** "<set> online" in the middle (the short version a smaller one). */
    private static void title(GuiGraphics g, int w, int h, Seq s, float age, int primary) {
        float life = s.full ? 50 : 34;
        if (age > life) return;
        float a = Math.min(1, age / 3F) * Mth.clamp((life - age) / 10F, 0, 1);
        if (a <= 0) return;
        String title = Component.translatable("hud.mio_icif.suitup.title", s.set).getString();
        float y = h * (s.full ? 0.3F : 0.34F);
        float scale = s.full ? 1.4F : 0.85F;
        float tw = FcsDraw.width(title, scale);
        FcsDraw.fill(g, w / 2F - tw / 2 - 8, y + 4 * scale, w / 2F - tw / 2 - 3, y + 4 * scale + 0.6F, FcsDraw.argb(primary, a * 0.8F));
        FcsDraw.fill(g, w / 2F + tw / 2 + 3, y + 4 * scale, w / 2F + tw / 2 + 8, y + 4 * scale + 0.6F, FcsDraw.argb(primary, a * 0.8F));
        FcsDraw.textCentered(g, title, w / 2F, y, FcsDraw.argb(0xFFFFFF, a), scale);
        if (s.full) FcsDraw.textCentered(g, s.set.getString() + " · " + Component.translatable("hud.mio_icif.suitup.subtitle").getString(),
            w / 2F, y + 14, FcsDraw.argb(primary, a * 0.85F), 0.65F);
    }

    private static float in(float age, float at) {
        return in(age, at, 3);
    }

    private static float in(float age, float at, float len) {
        return Mth.clamp((age - at) / len, 0, 1);
    }

    private static float smooth(float u) {
        u = Mth.clamp(u, 0, 1);
        return u * u * (3 - 2 * u);
    }

    private static int mixWhite(int rgb, float k) {
        int r = (rgb >> 16) & 255, gr = (rgb >> 8) & 255, b = rgb & 255;
        r += Math.round((255 - r) * k);
        gr += Math.round((255 - gr) * k);
        b += Math.round((255 - b) * k);
        return r << 16 | gr << 8 | b;
    }
}
