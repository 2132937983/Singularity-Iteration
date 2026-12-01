// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.compat.slashblade;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.armory.blade.BladeGlow;
import com.miophas.singularity_iteration.common.armory.blade.CollabBlade;
import com.miophas.singularity_iteration.common.client.armory.NanoThreadFx;
import com.miophas.singularity_iteration.common.client.render.SiRenderTypes;
import mods.flammpfeil.slashblade.capability.slashblade.BladeStateAccess;
import mods.flammpfeil.slashblade.event.client.RenderOverrideEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * 0.1.11.233 (SlashBlade collab B1): the client side of the collab blades on SlashBlade's render hook. SlashBlade draws
 * the {@code effect} object over the sheath while a slash art is charged, with the creeper charge stripes scrolling over
 * it; a collab blade scrolls its own {@code charge.png} instead (nano: graphene honeycomb, quantum: moire fringes,
 * singularity: spiral arms).
 *
 * <p>0.1.11.245: the enchantment glint is off (its purple hid each blade's own colours), and the glowing parts follow the
 * blade's EU and its slash art ({@link BladeGlow}). They are drawn like the eyes of a mob: SlashBlade's own glow is shaded by
 * the direction a part faces, and loses more than half of its light on an upright blade. Loaded only by {@link SiSlashBlade} on the client when SlashBlade is installed.
 */
final class SiSlashBladeClient {
    private SiSlashBladeClient() {}

    static void register(IEventBus modEventBus) {
        modEventBus.addListener(SiSlashBladeBody::setup);   // 0.1.11.239 (R1)
        NeoForge.EVENT_BUS.register(SiSlashBladeClient.class);
    }

    private static ResourceLocation file(CollabBlade kind, String name) {
        return ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "model/slashblade/" + kind.folder() + "/" + name);
    }

    @SubscribeEvent
    static void onRender(RenderOverrideEvent event) {
        CollabBlade kind = CollabBlade.of(event.getStack());
        if (kind == null) return;
        event.setEnableEffect(false);
        String part = event.getTarget();
        if ("effect".equals(part)) event.setTexture(file(kind, "charge.png"));
        else if (part.endsWith("_luminous") && file(kind, "texture.png").equals(event.getOriginalTexture())) {
            long ticks = artTicks(event.getStack());
            BladeGlow glow = BladeGlow.of(CollabBlade.core(event.getStack()), kind, ticks);
            if (glow == BladeGlow.OFF) {
                event.setCanceled(true);
                return;
            }
            if (glow == BladeGlow.IDLE && kind.dimsWhenIdle()) event.setTexture(file(kind, "idle.png"));
            event.setGetRenderType(SiRenderTypes.BLADE_GLOW);
            if (kind == CollabBlade.NANO && glow == BladeGlow.ART && "blade_luminous".equals(part))
                NanoThreadFx.render(event.getPoseStack(), event.getBuffer(),
                    ticks + Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
        }
    }

    /** Ticks since one of our slash arts began with this blade, or -1 when the blade plays another combo. */
    private static long artTicks(ItemStack stack) {
        var level = Minecraft.getInstance().level;
        return level == null ? -1 : BladeStateAccess.of(stack)
            .filter(s -> s.getComboSeq() != null && Singularity_Iteration.MOD_ID.equals(s.getComboSeq().getNamespace()))
            .map(s -> Math.max(0, level.getGameTime() - s.getLastActionTime())).orElse(-1L);
    }
}
