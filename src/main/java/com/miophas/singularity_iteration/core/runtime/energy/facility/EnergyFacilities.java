// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy.facility;

import com.miophas.singularity_iteration.core.api.energy.facility.EnergyFacility;
import com.miophas.singularity_iteration.core.api.energy.facility.FacilitySpec;
import com.miophas.singularity_iteration.core.api.energy.facility.IEnergyFacilities;
import com.miophas.singularity_iteration.core.api.energy.facility.IFacilityPort;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jetbrains.annotations.Nullable;

/** 0.1.11.473: the service behind {@link IEnergyFacilities}, and the two moments of a tick at which the accounts are settled. */
public final class EnergyFacilities implements IEnergyFacilities {
    public static final EnergyFacilities INSTANCE = new EnergyFacilities();
    private static boolean installed;
    private EnergyFacilities() { }

    /** Call once, during mod setup. */
    public static synchronized void install() {
        if (installed) return;
        installed = true;
        // after the catch-up of the networks (normal priority): it still settles with the loans of the last tick
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, (LevelTickEvent.Pre event) -> turn(event, true));
        // before the networks settle (low priority): what was generated in this tick leaves in this tick
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, (LevelTickEvent.Post event) -> turn(event, false));
    }

    private static void turn(LevelTickEvent event, boolean tick) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var book = FacilityBook.known(level);
        if (book != null) book.turn(tick);
    }

    private static ServerLevel server(BlockEntity tile) {
        if (!(tile.getLevel() instanceof ServerLevel level) || !level.getServer().isSameThread()) throw new IllegalStateException("Facility accounts belong to the server thread");
        return level;
    }

    @Override public EnergyFacility claim(BlockEntity controller, @Nullable UUID saved, FacilitySpec spec) { return FacilityBook.of(server(controller)).claim(controller, saved, spec); }

    @Override public @Nullable EnergyFacility find(ServerLevel level, UUID id) {
        var book = FacilityBook.known(level);
        return book == null ? null : book.facility(id);
    }

    @Override public Collection<EnergyFacility> all(ServerLevel level) {
        var book = FacilityBook.known(level);
        return book == null ? List.of() : List.copyOf(book.facilities());
    }

    private static @Nullable Facility of(BlockEntity port) {
        if (!(port instanceof IFacilityPort member) || member.facilityId() == null) return null;
        var book = FacilityBook.known(server(port));
        return book == null ? null : book.facility(member.facilityId());
    }

    @Override public boolean resume(BlockEntity port) {
        var facility = of(port);
        return facility != null && facility.resume(port);
    }

    @Override public void suspend(BlockEntity port, boolean gone) {
        var facility = of(port);
        if (facility != null) facility.suspend(port, gone);
    }

    /** The faces of {@code port} changed. */
    public void facesChanged(BlockEntity port) {
        var facility = of(port);
        if (facility != null) facility.facesChanged();
    }
}
