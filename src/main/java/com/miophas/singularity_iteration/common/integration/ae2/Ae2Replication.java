// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.integration.ae2;

import appeng.api.AECapabilities;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.IInWorldGridNodeHost;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_replicator_elc;
import com.miophas.singularity_iteration.common.processing.ReplicatorNetwork;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/** 0.1.11.263: sets up AE2 orders for Replicators. Made by reflection in {@link Ae2Plugin}, only with AE2. */
public final class Ae2Replication implements Ae2Plugin.Replication {
    @Override
    public void register(IEventBus bus) {
        bus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() -> PatternDetailsHelper.registerDecoder(new Ae2ReplicationPattern.Decoder())));
        bus.addListener((RegisterCapabilitiesEvent event) -> event.registerBlockEntity(AECapabilities.IN_WORLD_GRID_NODE_HOST,
            mio_icif_block_entities.REPLICATOR_ELC_ENTITY_TYPE.get(), (machine, ignored) -> machine.networkLink() instanceof IInWorldGridNodeHost host ? host : null));
    }

    @Override
    public ReplicatorNetwork connect(mio_icif_replicator_elc machine, CompoundTag saved) { return new Ae2Replicator(machine, saved); }
}
