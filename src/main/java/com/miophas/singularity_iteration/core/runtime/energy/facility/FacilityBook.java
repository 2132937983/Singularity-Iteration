// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy.facility;

import com.miophas.singularity_iteration.core.api.energy.facility.FacilitySpec;
import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyAmount;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.473: the facility accounts of a dimension, saved with it. An account thus exists while its blocks are not loaded, and it
 * exists once: a block that is copied copies only an id.
 */
final class FacilityBook extends SavedData {
    private static final String NAME = "mio_icif_facilities";
    private final ServerLevel level;
    private final Map<UUID, Facility> facilities = new LinkedHashMap<>();
    /** Facilities whose last turn failed: reported once. */
    private final Set<UUID> failed = new HashSet<>();

    private FacilityBook(ServerLevel level) { this.level = level; }

    private static SavedData.Factory<FacilityBook> factory(ServerLevel level) {
        return new SavedData.Factory<>(() -> new FacilityBook(level), (tag, registries) -> load(level, tag));
    }

    /** The book of {@code level}, made when there is none. */
    static FacilityBook of(ServerLevel level) { return level.getDataStorage().computeIfAbsent(factory(level), NAME); }
    /** The book of {@code level}, or null when it never had a facility. */
    static @Nullable FacilityBook known(ServerLevel level) { return level.getDataStorage().get(factory(level), NAME); }

    ServerLevel level() { return level; }
    Collection<Facility> facilities() { return facilities.values(); }
    @Nullable Facility facility(UUID id) { return facilities.get(id); }
    void forget(Facility facility) { failed.remove(facility.id()); if (facilities.remove(facility.id(), facility)) setDirty(); }

    Facility claim(BlockEntity controller, @Nullable UUID saved, FacilitySpec spec) {
        var facility = saved == null ? null : facilities.get(saved);
        if (facility != null && !facility.free(controller, spec.type())) {
            LogUtils.getLogger().info("The {} at {} is a copy: it gets an account of its own, not the one of {}", spec.type(), controller.getBlockPos(), facility);
            facility = null;
        } else if (facility == null) {
            if (saved != null) LogUtils.getLogger().warn("The account {} of the {} at {} is not in this dimension", saved, spec.type(), controller.getBlockPos());
            for (var candidate : facilities.values()) if (candidate.releasedAt(controller.getBlockPos(), spec.type())) { facility = candidate; break; }
        }
        if (facility == null) {
            var id = UUID.randomUUID();
            facility = new Facility(this, id, spec.type(), controller.getBlockPos(), spec.keepsDelivering(), new AccountLedger(EnergyAmount.ZERO, spec.capacity()));
            facilities.put(id, facility);
            setDirty();
        }
        facility.seat(controller, spec);
        return facility;
    }

    void turn(boolean tick) {
        if (facilities.isEmpty()) return;
        for (var facility : List.copyOf(facilities.values())) {
            try { facility.turn(tick); failed.remove(facility.id()); }
            catch (RuntimeException error) {   // the limits of a port come from addon code
                facility.shut();
                if (failed.add(facility.id())) LogUtils.getLogger().error("{} failed; its ports stay closed until this is over", facility, error);
            }
        }
    }

    private static FacilityBook load(ServerLevel level, CompoundTag tag) {
        var book = new FacilityBook(level);
        for (Tag row : tag.getList("facilities", Tag.TAG_COMPOUND)) {
            var facility = Facility.load(book, (CompoundTag) row);
            if (facility != null) book.facilities.put(facility.id(), facility);
        }
        return book;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        var rows = new ListTag();
        for (var facility : new ArrayList<>(facilities.values())) {
            if (!facility.worthKeeping()) { facilities.remove(facility.id()); continue; }
            rows.add(facility.save());
        }
        tag.put("facilities", rows);
        return tag;
    }
}
