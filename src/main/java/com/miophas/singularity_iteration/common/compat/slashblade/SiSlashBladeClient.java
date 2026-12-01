// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.compat.slashblade;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.armory.blade.BladeGlow;
import com.miophas.singularity_iteration.common.armory.blade.CollabBlade;
import com.miophas.singularity_iteration.common.client.armory.BladeHoleFx;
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
        String part = event.getTarget();
        if (kind == null) {
            // 0.1.11.247: the piece a broken blade drops is another item with the blade's model; it has no EU
            if ("blade_fragment_luminous".equals(part))
                for (CollabBlade of : CollabBlade.values())
                    if (file(of, "texture.png").equals(event.getOriginalTexture())) event.setCanceled(true);
            return;
        }
        event.setEnableEffect(false);
        if ("effect".equals(part)) event.setTexture(file(kind, "charge.png"));
        else if (part.endsWith("_luminous") && file(kind, "texture.png").equals(event.getOriginalTexture())) {
            long ticks = artTicks(event.getStack());
            BladeGlow glow = BladeGlow.of(CollabBlade.core(event.getStack()), kind, ticks);
            if (glow == BladeGlow.OFF) {
                event.setCanceled(true);
                return;
            }
            if (glow == BladeGlow.IDLE) event.setTexture(file(kind, "idle.png"));
            event.setGetRenderType(SiRenderTypes.BLADE_GLOW);
            if (kind == CollabBlade.NANO && glow == BladeGlow.ART && "blade_luminous".equals(part))
                NanoThreadFx.render(event.getPoseStack(), event.getBuffer(),
                    ticks + Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
            if (kind == CollabBlade.SINGULARITY) singularity(event, part.substring(0, part.length() - "_luminous".length()), glow);
        }
    }

    /**
     * 0.1.11.247: what the singularity blade has besides: the disk round its hole, and the cells of its charge on the
     * sheath (objects of their own, {@code sheath_cell0} to {@code 4}; the same for the item models with a sheath).
     */
    private static void singularity(RenderOverrideEvent event, String part, BladeGlow glow) {
        boolean art = glow == BladeGlow.ART;
        if ("blade".equals(part) || "blade_damaged".equals(part)) {
            var mc = Minecraft.getInstance();
            float time = mc.level == null ? 0 : mc.level.getGameTime() % 24000 + mc.getTimer().getGameTimeDeltaPartialTick(false);
            BladeHoleFx.render(event.getPoseStack(), event.getBuffer(), art ? BURNING : HOT, art ? 1.5F : 0.95F, time * (art ? 0.16F : 0.05F));
        }
        int cells = BladeGlow.cells(CollabBlade.core(event.getStack()), CollabBlade.SINGULARITY);
        if (cells > 0 && ("sheath".equals(part) || "item_blade".equals(part) || "item_damaged".equals(part))) {
            String[] lit = new String[cells];
            for (int i = 0; i < cells; i++) lit[i] = part + "_cell" + i;
            event.getModel().tessellateOnly(event.getBuffer().getBuffer(SiRenderTypes.BLADE_GLOW.apply(event.getTexture())), event.getPoseStack(),
                event.getPackedLightIn(), -1, lit);
        }
    }

    /** The colour of the hole's disk at rest, and in the art (blue-white, as the hole glows when it evaporates). */
    private static final float[] HOT = {1, 0.29F, 0.11F}, BURNING = {0.56F, 0.77F, 1};

    /** Ticks since one of our slash arts began with this blade, or -1 when the blade plays another combo. */
    private static long artTicks(ItemStack stack) {
        var level = Minecraft.getInstance().level;
        return level == null ? -1 : BladeStateAccess.of(stack)
            .filter(s -> s.getComboSeq() != null && Singularity_Iteration.MOD_ID.equals(s.getComboSeq().getNamespace()))
            .map(s -> Math.max(0, level.getGameTime() - s.getLastActionTime())).orElse(-1L);
    }
}
