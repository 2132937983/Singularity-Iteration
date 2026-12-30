package com.miophas.singularity_iteration.common.client.integration.jade;

import net.minecraft.world.level.block.Block;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

/**
 * What Jade draws with the client classes of the mod (0.1.11.447). Jade makes this object on a server too, but asks it only on a
 * client; all else is in {@code integration.jade.ICIFJadePlugin}.
 */
@WailaPlugin
public final class JadeClientPlugin implements IWailaPlugin {
    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(ProblemTooltip.INSTANCE, Block.class);
    }
}
