// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.armory.blade.BladeCore;
import com.miophas.singularity_iteration.common.armory.blade.BladeResources;
import com.miophas.singularity_iteration.common.armory.blade.CollabBlade;
import com.miophas.singularity_iteration.common.client.hud.Horizon;
import com.miophas.singularity_iteration.common.client.hud.HudInk;
import com.miophas.singularity_iteration.common.client.hud.Visor;
import java.util.List;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

/**
 * The EU of a SlashBlade collab blade in the main hand (0.1.11.233, a gauge of the {@link Horizon} since 0.1.11.444), only while it is
 * below {@link CollabBlade#LOW}. It turns red when the EU no longer pays a slash art (the blade then uses SlashBlade's own). Reads the
 * synced {@link BladeCore} off the held stack; no SlashBlade class here.
 */
public final class BladeHud {
    private BladeHud() {}

    @Nullable
    public static Horizon.Gauge gauge(LocalPlayer player) {
        var stack = player.getMainHandItem();
        CollabBlade kind = CollabBlade.of(stack);
        BladeCore c = kind == null || player.isSpectator() ? null : CollabBlade.core(stack);
        if (c == null || !BladeResources.low(c, kind)) return null;
        Horizon.Gauge g = new Horizon.Gauge();
        g.order = kind == CollabBlade.NANO ? HudInk.CELL : HudInk.WAVE;
        g.full = g.next = Mth.clamp(c.eu() / (float) kind.euMax, 0, 1);
        g.number = Quantity.percent(g.full);
        g.name = Component.translatable("item.mio_icif." + kind.id);
        g.alarm = !BladeResources.affordable(c, kind);
        g.rgb = g.alarm ? HudInk.RED : HudInk.AMBER;
        return g;
    }

    /** Alone, while the visor is off. */
    public static void draw(HudInk ink, Visor.Frame f) {
        Horizon.Gauge g = gauge(f.player);
        if (g != null) Horizon.draw(ink, new Horizon.Side(List.of(), List.of()), new Horizon.Side(List.of(), List.of(g)), f.besideLeft, f.besideRight, false, f.calm);
    }
}
