// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.client.hud.HudInk;
import com.miophas.singularity_iteration.common.client.hud.Visor;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.suit.SuitSensorData;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;

/**
 * 0.1.11.288: the own shield points on screen ({@link com.miophas.singularity_iteration.common.suit.SuitShield}).
 * <ul>
 *   <li>The shield row: a standing wave of ten crests above the armour bar (0.1.11.444).</li>
 *   <li>A hit, the break, the refill: waves at the rim of the view, from the side they come from.</li>
 *   <li>0.1.11.333: a low beacon rise as the refill starts, a light amethyst chime when it is full (own only; the break
 *       sound is {@code GridTelemetryFx#shieldBreak}, heard by the players near).</li>
 * </ul>
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class ShieldHud {
    private ShieldHud() {}

    /** Wall time (ms) of the last break and of the last refill start; the direction of the last change (-1, 0, 1). */
    private static long breakAt = -100_000, rechargeAt = -100_000;
    private static int trend;
    /** It was down, and has not begun to fill since. */
    private static boolean broken;

    @SubscribeEvent
    static void layers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.ARMOR_LEVEL, ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "shield_row"),
            ShieldHud::renderRow);
        SuitSensorData.SHIELD_HOOK = ShieldHud::onState;
    }

    /** A new shield state arrived (network thread work runs on the main thread). */
    private static void onState() {
        float now = SuitSensorData.shieldPoints(), before = SuitSensorData.shieldPrevPoints();
        int max = SuitSensorData.shieldMax();
        long ms = System.currentTimeMillis();
        if (max <= 0) {
            trend = 0;
            return;
        }
        if (now < before - 0.01F) {
            if (now <= 0.01F && before > 0.01F) {
                breakAt = ms;
                broken = true;
                play(mio_icif_sounds.ARMOR_BREAK.get(), 1.0F, 1.0F);
            }
            trend = -1;
        } else if (now > before + 0.01F) {
            if (trend < 0 && !SuitSensorData.shieldBooting()) {
                rechargeAt = ms;
                if (broken && Minecraft.getInstance().player != null) QuantumFx.shield(Minecraft.getInstance().player, true);
                broken = false;
                play(mio_icif_sounds.ARMOR_CHARGE.get(), 1.0F, 0.6F);   // own only
            }
            trend = 1;
        }
        // full again: it seals
        if (now >= max - 0.01F && before < max - 0.01F) play(mio_icif_sounds.ARMORY_SEAL.get(), 1.15F, 0.5F);
    }

    private static void play(SoundEvent sound, float pitch, float volume) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        mc.getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
    }

    /** True while the shield row shows (an online deflector, a mode that takes damage, the HUD not hidden). */
    static boolean shown(Minecraft mc) {
        return SuitSensorData.shieldMax() > 0 && mc.player != null && !mc.options.hideGui && mc.gameMode != null && mc.gameMode.canHurtPlayer();
    }

    // ------------------------------------------------------------------ shield row

    /**
     * The shield as a standing wave over the armour: ten crests, a tenth of the pool each. The fuller it is the sharper it stands;
     * down, only the red ghost of the wave is left.
     */
    private static void renderRow(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (!shown(mc)) return;
        int x0 = g.guiWidth() / 2 - 91, y = g.guiHeight() - mc.gui.leftHeight;
        float share = Mth.clamp(SuitSensorData.shieldPoints() / SuitSensorData.shieldMax(), 0, 1);
        boolean down = SuitSensorData.shieldPoints() <= 0.01F, low = !down && share < ShieldFxRules.LOW, back = trend > 0 && share < 1;
        Visor.draw(g, delta, (ink, f) -> {
            float beat = (low || down) && !f.calm ? 0.68F + 0.32F * Mth.sin(ink.time * (down ? 5 : 13)) : 1;
            ink.gui();
            ink.soften(x0, y, 81, 9, 0.45F);
            ink.pitch = 8.1F;   // these are GUI pixels already
            ink.band(x0, y + 4.5F, x0 + 81, y + 4.5F, 3, HudInk.WAVE, share, down ? 0 : Math.min(1, share + (back ? 0.05F : 0)), down ? 0.35F : 0.55F + 0.45F * share, 0,
                low || down ? HudInk.RED : HudInk.BLUE, (down ? 0.75F : 0.98F) * beat);
        });
        mc.gui.leftHeight += 10;
    }

    // ------------------------------------------------------------------ at the rim of the view

    /** What strikes the shield runs in from its side; the break tears the field all round; the refill closes it again. */
    public static void rim(HudInk ink, Visor.Frame f) {
        long ms = System.currentTimeMillis();
        float soft = 0.35F + 0.65F * Math.min(1, FcsClientConfig.flashScale());
        int n = 0;
        List<SuitSensorData.Hit> hits = List.copyOf(SuitSensorData.shieldHits());
        for (int i = hits.size() - 1; i >= 0 && n < MOST; i--) {   // the newest first
            SuitSensorData.Hit hit = hits.get(i);
            float age = (ms - hit.startMs()) / 1000F, end = ShieldFxRules.PATCH_TICKS / 20 + 0.35F;
            if (hit.entityId() != f.player.getId() || age < 0 || age > end) continue;
            n++;
            float left = 1 - age / end, full = Mth.clamp(hit.charge(), 0, 1);
            ink.rim(HudInk.RIM_WAVE, HudInk.WAVE, bearing(f, hit), 0.8F, 0.34F + 0.1F * Math.min(1, hit.strength()), 0.45F + 0.55F * full, age, 0.25F + 2.6F * age,
                hit.charge() < ShieldFxRules.LOW ? HudInk.RED : HudInk.BLUE, 0.9F * left * soft);
        }
        float since = (ms - breakAt) / 1000F, span = ShieldFxRules.BREAK_TICKS / 20;
        if (since >= 0 && since < span) {
            float k = since / span;
            ink.rim(HudInk.RIM_DARK, 0, 0, HudInk.PI, 0.5F, 1, since, 0.85F, 0x4A0E08, 0.7F * (1 - k) * soft);
            ink.rim(HudInk.RIM_WAVE, HudInk.WAVE, 0, HudInk.PI, 0.5F, 0.9F - 0.85F * Math.min(1, k * 1.6F), since, 0.3F + 3 * since, HudInk.RED, 0.95F * (1 - k) * soft);
        }
        word(ink, f, "down", HudInk.RED, since / (ShieldFxRules.BREAK_TEXT_TICKS / 20));
        since = (ms - rechargeAt) / 1000F;
        if (SuitSensorData.shieldMax() <= 0) return;
        span = ShieldFxRules.RECHARGE_TICKS / 20;
        if (since >= 0 && since < span) {
            float k = since / span;
            ink.rim(HudInk.RIM_WAVE, HudInk.WAVE, 0, HudInk.PI, 0.3F, 0.3F + 0.7F * k, since, 0.4F + 2 * k, HudInk.BLUE, 0.7F * Mth.sin(k * Mth.PI) * soft);
        }
        word(ink, f, "recharging", HudInk.BLUE, since / (ShieldFxRules.RECHARGE_TICKS / 20));
    }

    private static void word(HudInk ink, Visor.Frame f, String key, int rgb, float k) {
        if (k >= 0 && k < 1) ink.text(Component.translatable("hud.mio_icif.shield." + key), f.cx, f.cy + 36, 7, 0.5F, rgb, Math.min(1, (1 - k) * 2.5F));
    }

    /** Hits shown at once at most; more are the newest. */
    private static final int MOST = 4;

    /** Where a hit came from, clockwise from straight ahead. */
    private static float bearing(Visor.Frame f, SuitSensorData.Hit hit) {
        float yaw = f.player.getViewYRot(f.partial) * Mth.DEG_TO_RAD;
        double ahead = -Mth.sin(yaw) * hit.dx() + Mth.cos(yaw) * hit.dz(), right = -Mth.cos(yaw) * hit.dx() - Mth.sin(yaw) * hit.dz();
        return ShieldFxRules.bearing(right, ahead);
    }

    static {
        ClientState.onSessionEnd(() -> { breakAt = rechargeAt = -100_000; trend = 0; broken = false; });
    }
}
