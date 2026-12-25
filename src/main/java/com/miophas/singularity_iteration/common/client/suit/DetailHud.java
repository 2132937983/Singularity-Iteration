// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.NetworkWalker;
import com.miophas.singularity_iteration.common.client.hud.HudInk;
import com.miophas.singularity_iteration.common.client.hud.Visor;
import com.miophas.singularity_iteration.common.client.mio_icif_ClientEvents;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.SuitSensorData;
import com.miophas.singularity_iteration.core.prefab.item.AbstractElectricArmor;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;

/**
 * The view in depth (0.1.11.444): while the key is held, the large holomap at the right and the state of the suit at the left. At
 * other times only the small map, while there is something hostile on it.
 */
public final class DetailHud {
    private DetailHud() {}

    /** Units: where the compass ends below, and the panel of the suit on the right. */
    public static final float COMPASS_END = 47, SUIT_END = 192;

    public static void draw(HudInk ink, Visor.Frame f) {
        boolean map = SensorHud.on(SuitModuleType.HOLOMAP);
        if (f.detail) {
            if (FcsClientConfig.showCompass() && !f.flying) compass(ink, f);
            suit(ink, f);
        }
        if (map) holomap(ink, f);
    }

    // ------------------------------------------------------------------ where the wearer looks

    private static void compass(HudInk ink, Visor.Frame f) {
        float yaw = Mth.wrapDegrees(f.player.getViewYRot(f.partial) + 180), half = Math.min(96, f.view.w() * 0.2F), y = 26, span = 45;
        String[] winds = {"holo.n", "holo.e", "holo.s", "holo.w"};
        for (int d = 0; d < 360; d += 5) {
            float rel = Mth.wrapDegrees(d - yaw), x = rel / span;
            if (Math.abs(x) > 1) continue;
            float a = 1 - x * x, at = f.cx + x * half, bend = 6 * x * x;   // it lies on the same bent line as the foot of the view
            boolean wind = d % 90 == 0;
            ink.line(at, y + bend, at, y + bend - (d % 45 == 0 ? 6 : d % 15 == 0 ? 4 : 2), wind ? 1.4F : 0.9F, d == 0 ? HudInk.REST : HudInk.DIM, a * (d % 15 == 0 ? 0.95F : 0.5F));
            if (wind) ink.text(Component.translatable("hud.mio_icif." + winds[d / 90]), at, y + bend - 8 - ink.height(5.5F), 5.5F, 0.5F, d == 0 ? HudInk.REST : HudInk.DIM, a);
        }
        ink.triangle(f.cx - 3, y + 7, f.cx + 3, y + 7, f.cx, y + 3, HudInk.REST, 0.95F);
        ink.digits(String.format(Locale.ROOT, "%03d", Math.floorMod(Math.round(yaw), 360)), f.cx, y + 10, 6.5F, 0.5F, HudInk.REST, 0.95F);
    }

    // ------------------------------------------------------------------ the suit

    private static final float SMALL = 5.4F, ROW = 9;

    private static void suit(HudInk ink, Visor.Frame f) {
        var units = FcsState.activeSet();
        var grid = FcsState.active(SuitModuleType.GRID_TELEMETRY) ? SuitSensorData.chunkGrid() : null;
        var history = HudMessages.history();
        float row = Math.max(ROW, ink.height(SMALL) + 1), w = 176, h = 32 + row * (1 + units.size()) + (grid == null ? 0 : row * 2 + 4) + (history.isEmpty() ? 0 : row * (1 + history.size()) + 4);
        float x = 12, y = Math.max(10, Math.min(40, f.view.h() - 60 - h)), tall = ink.height(SMALL), l = x + 8, r = x + w - 8;
        ink.plate(x, y, w, h, f.order, HudInk.REST, 1, 0.72F);
        ink.plain(Component.translatable("hud.mio_icif.detail.title"), l, y + 9 - tall / 2, SMALL, 0, HudInk.REST, 0.95F);
        var key = FcsClient.DETAIL_KEY != null && !FcsClient.DETAIL_KEY.isUnbound() ? FcsClient.DETAIL_KEY : mio_icif_ClientEvents.ARMOR_FEATURES_KEY;
        ink.plain(Component.translatable("hud.mio_icif.detail.hold", key == null ? Component.literal("Alt") : key.getTranslatedKeyMessage()), r, y + 9 - tall / 2, SMALL, 1, HudInk.DIM, 0.8F);
        // the charge of the helmet, with the part that came from the micro-capacitors in gold
        var helmet = f.player.getItemBySlot(EquipmentSlot.HEAD);
        long max = helmet.getItem() instanceof AbstractElectricArmor a ? a.getMaxEnergy(helmet) : 1;
        float share = SuitModules.energy(helmet) / (float) Math.max(1, max), gold = Mth.clamp(MicroCapacitorFx.share(helmet), 0, share);
        int rgb = share < 0.08F ? HudInk.RED : share < 0.2F ? HudInk.AMBER : HudInk.REST;
        ink.digits(Quantity.percent(share), l, y + 17, 8, 0, rgb, 0.95F);
        ink.band(l + 34, y + 21, r - 44, y + 21, 2, f.order, share, share, 1, 0, rgb, 0.95F);
        if (gold > 0.01F) ink.band(l + 34 + (r - l - 78) * (share - gold), y + 21, l + 34 + (r - l - 78) * share, y + 21, 2, f.order, 1, 1, 1, 0, 0xFFD45A, 0.95F);
        ink.plain("-" + Quantity.compact(FcsState.drain()) + " EU/t", r, y + 21 - tall / 2, SMALL, 1, HudInk.DIM, 0.9F);
        float at = y + 32;
        ink.plain(Component.translatable("hud.mio_icif.detail.units"), l, at, SMALL, 0, HudInk.DIM, 0.8F);
        ink.plain("EU/t", r, at, SMALL, 1, HudInk.DIM, 0.8F);
        at += row;
        for (SuitModuleType type : units) {
            ink.dot(l + 2, at + tall / 2, 1.5F, type.color(), 0.95F);
            ink.plain(Component.translatable(type.nameKey()), l + 8, at, SMALL, 0, HudInk.REST, 0.9F);
            ink.digits(type.drainPerTick() > 0 ? String.valueOf(type.drainPerTick()) : "-", r, at + tall / 2 - 2.7F, 5.4F, 1, HudInk.DIM, 0.95F);
            at += row;
        }
        if (grid != null) {
            ink.line(l, at + 1, r, at + 1, 0.7F, HudInk.DIM, 0.3F);
            at += 4;
            ink.plain(Component.translatable("hud.mio_icif.detail.chunk"), l, at, SMALL, 0, HudInk.DIM, 0.8F);
            ink.plain(grid.chunkX() + ", " + grid.chunkZ() + "   " + NetworkWalker.tierName(grid.maxVoltage()), r, at, SMALL, 1, HudInk.REST, 0.9F);
            at += row;
            ink.plain("+" + Quantity.compact(grid.generated()) + " EU/t", l, at, SMALL, 0, HudInk.BLUE, 0.95F);
            ink.plain("-" + Quantity.compact(grid.consumed()) + " EU/t", r, at, SMALL, 1, grid.consumed() > grid.generated() ? HudInk.AMBER : HudInk.REST, 0.95F);
            at += row;
        }
        if (history.isEmpty()) return;
        ink.line(l, at + 1, r, at + 1, 0.7F, HudInk.DIM, 0.3F);
        at += 4;
        ink.plain(Component.translatable("hud.mio_icif.detail.recent"), l, at, SMALL, 0, HudInk.DIM, 0.8F);
        at += row;
        long now = f.player.level().getGameTime();
        for (var m : history) {
            int c = m.level() == HudMessages.CRIT ? HudInk.RED : m.level() == HudMessages.WARN ? HudInk.AMBER : HudInk.REST;
            float e = ink.plain(m.label(), l, at, SMALL, 0, c, 0.95F);
            ink.plain(m.detail(), e + 5, at, SMALL, 0, HudInk.REST, 0.85F);
            ink.digits(Quantity.exact(Math.max(0, (now - m.gameTime()) / 20)), r, at + tall / 2 - 2.5F, 5, 1, HudInk.DIM, 0.8F);
            at += row;
        }
    }

    // ------------------------------------------------------------------ the holomap

    private static boolean shown;
    private static long changedMs;
    private static final float OPEN_MS = 350, CLOSE_MS = 250;

    /** The size of the small map in units, before the option of the player. */
    static final float MAP = 112;

    /** The small map comes up by itself while there is something hostile, layer by layer; the large one while the detail key is held. */
    private static void holomap(HudInk ink, Visor.Frame f) {
        HoloMap.mk2 = SuitModules.tier(f.player, SuitModuleType.HOLOMAP) >= 2;
        float yaw = f.player.getViewYRot(f.partial);
        if (f.detail) {
            float size = Math.min(f.view.w() * 0.5F, (f.view.h() - 88) / HoloMap.TALLNESS);
            HoloMap.draw(ink, f.view.w() - size / 2 - 12, 34 + size * HoloMap.TALLNESS / 2, size, yaw, f.order, true);
        } else {
            boolean visible = HoloMap.popupVisible(), moves = FcsClientConfig.quantumFx() > 0;
            long now = System.currentTimeMillis();
            if (visible != shown) {
                shown = visible;
                changedMs = now;
                if (visible && moves) Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.8F, 0.3F));
            }
            float since = now - changedMs, left = visible ? 1 : moves ? 1 - since / CLOSE_MS : 0;
            if (left > 0) {
                float size = MAP * FcsClientConfig.holomapScale(), half = size / 2 + 4, high = size * HoloMap.TALLNESS / 2 + 4;
                var panel = FcsClientConfig.Panel.HOLOMAP;
                HoloMap.build = visible && moves ? Mth.clamp(since / OPEN_MS, 0, 1) : 1;
                ink.push();
                ink.fade(left * left);
                HoloMap.draw(ink, Mth.clamp((float) panel.x() * f.view.w(), half, f.view.w() - half), Mth.clamp((float) panel.y() * f.view.h(), high, f.view.h() - high),
                    size, yaw, f.order, false);
                ink.pop();
            }
        }
        HoloMap.build = 1;
        HoloMap.mk2 = false;
    }
}
