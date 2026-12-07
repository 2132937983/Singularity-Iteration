package com.miophas.singularity_iteration.common.client.lathe;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.item.lathe.LatheProfileTooltip;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.client.event.RegisterSpecialModelRendererEvent;

/**
 * Turning blanks on the client: the item is drawn by its current profile (IC2 LatheRenderer; the
 * item models use builtin/entity) and its tooltip shows the profile.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class LatheBlankClient {
    private LatheBlankClient() {}

    @SubscribeEvent
    static void registerModelRenderer(RegisterSpecialModelRendererEvent event) {
        event.register(Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "lathe_profile"), LatheProfileRenderer.Unbaked.CODEC);
    }

    @SubscribeEvent
    static void registerTooltipComponents(RegisterClientTooltipComponentFactoriesEvent event) {
        event.register(LatheProfileTooltip.class, ClientLatheProfileTooltip::new);
    }
}
