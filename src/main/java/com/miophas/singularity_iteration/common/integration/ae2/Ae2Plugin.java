package com.miophas.singularity_iteration.common.integration.ae2;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_replicator_elc;
import com.miophas.singularity_iteration.common.processing.ReplicatorNetwork;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.bus.api.IEventBus;
import org.jetbrains.annotations.Nullable;

@SuppressWarnings("null")
public class Ae2Plugin {

    /** 0.1.11.263: AE2 orders for Replicators; its class refers to AE2, so it is only named here. */
    public interface Replication {
        void register(IEventBus bus);

        ReplicatorNetwork connect(mio_icif_replicator_elc machine, CompoundTag saved);
    }

    private static boolean initialized = false;
    private static @Nullable Replication replication;

    public static void init(IEventBus modBus) {
        if (initialized) return;
        initialized = true;
        if (!AE2Compat.isAE2Loaded()) return;
        Singularity_Iteration.LOGGER.info("[Ae2Plugin] AE2 compatibility layer enabled. AE2 energy acceptors will be handled by wire scanning.");
        try {
            Replication found = (Replication) Class.forName("com.miophas.singularity_iteration.common.integration.ae2.Ae2Replication")
                .getDeclaredConstructor().newInstance();
            found.register(modBus);
            replication = found;
        } catch (ReflectiveOperationException | LinkageError e) {
            Singularity_Iteration.LOGGER.error("[Ae2Plugin] AE2 orders for Replicators do not work with this AE2", e);
        }
    }

    /** Whether Replicators can take AE2 orders. */
    public static boolean replication() { return replication != null; }

    /** The connection of a Replicator; null without AE2, or when this AE2 does not fit. */
    public static @Nullable ReplicatorNetwork connect(mio_icif_replicator_elc machine, CompoundTag saved) {
        if (replication == null) return null;
        try {
            return replication.connect(machine, saved);
        } catch (LinkageError | RuntimeException e) {
            Singularity_Iteration.LOGGER.error("[Ae2Plugin] AE2 orders for Replicators are off", e);
            replication = null;
            return null;
        }
    }
}
