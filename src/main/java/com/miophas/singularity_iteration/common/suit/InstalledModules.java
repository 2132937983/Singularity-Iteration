// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit;

import com.miophas.singularity_iteration.common.suit.rule.LoadRules;
import com.miophas.singularity_iteration.common.suit.rule.UnitLineage;
import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.component.CustomData;
import org.jetbrains.annotations.Nullable;

/**
 * Data component value: the upgrade units installed in one suit piece, in install order. Built-in units store their bare id;
 * addon units (0.1.8.0 public API) store their full id ("addon:unit"). The format is unchanged, so old saves load as before.
 *
 * <p>0.1.11.447: an id of a unit that went into another one counts as that one ({@link UnitLineage}) without a change of the
 * data, so a piece in a chest, on a Wingman or in the armory works at once; {@link SuitModules#migrate} rewrites the data when
 * a player wears the piece or puts it into a station.
 */
public final class InstalledModules {
    public static final InstalledModules EMPTY = new InstalledModules(List.of());
    public static final Codec<InstalledModules> CODEC = Codec.STRING.listOf().xmap(InstalledModules::new, InstalledModules::ids);
    public static final StreamCodec<ByteBuf, InstalledModules> STREAM_CODEC =
        ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(64)).map(InstalledModules::new, InstalledModules::ids);

    private final List<String> ids;
    /** The ids as they count now, each once, in install order; the same list when nothing was merged. */
    private final List<String> current;
    /** The running units of the last piece that asked (see {@link #running}). */
    @Nullable private volatile Running running;

    public InstalledModules(List<String> ids) {
        this.ids = List.copyOf(ids);
        this.current = UnitLineage.needed(this.ids) ? UnitLineage.migrate(this.ids, Set.of()).ids() : this.ids;
    }

    /** The ids as they are stored. */
    public List<String> ids() { return ids; }
    public boolean isEmpty() { return ids.isEmpty(); }
    /** True when the data still holds ids of units that went into others. */
    public boolean outdated() { return UnitLineage.needed(ids); }

    public boolean has(SuitModuleType type) { return current.contains(type.id()); }
    public boolean has(String key) { return current.contains(UnitLineage.current(key)); }

    /** Known built-in units only (an id from a removed unit type is kept in the data but ignored). */
    public List<SuitModuleType> types() {
        List<SuitModuleType> out = new ArrayList<>(current.size());
        for (String id : current) {
            SuitModuleType type = SuitModuleType.byId(id);
            if (type != null) out.add(type);
        }
        return out;
    }

    /** Known units of both kinds (built-in and registered addon units), in install order. */
    public List<UnitRef> units() {
        List<UnitRef> out = new ArrayList<>(current.size());
        for (String id : current) {
            UnitRef unit = UnitRef.byKey(id);
            if (unit != null) out.add(unit);
        }
        return out;
    }

    public InstalledModules with(SuitModuleType type) { return with(type.id()); }
    public InstalledModules without(SuitModuleType type) { return without(type.id()); }

    public InstalledModules with(String key) {
        if (has(key)) return this;
        List<String> next = new ArrayList<>(ids);
        next.add(key);
        return new InstalledModules(next);
    }

    /** Without the first stored id that counts as {@code key}. */
    public InstalledModules without(String key) {
        List<String> next = new ArrayList<>(ids);
        if (!next.remove(key)) {
            String now = UnitLineage.current(key);
            for (int i = 0; i < next.size(); i++) if (UnitLineage.current(next.get(i)).equals(now)) { next.remove(i); break; }
        }
        return new InstalledModules(next);
    }

    /** What runs in a piece with these units, switch data {@code data} and this bay. */
    record Running(@Nullable CustomData data, LoadRules.Bay bay, boolean nano, List<LoadRules.Unit> units, Set<String> keys, LoadRules.Load load) {
        boolean of(@Nullable CustomData d, LoadRules.Bay b, boolean n) { return data == d && nano == n && bay.equals(b); }
    }

    /** The cached answer for a piece; the switch data is immutable, so its identity is enough. */
    @Nullable
    Running running(@Nullable CustomData data, LoadRules.Bay bay, boolean nano) {
        Running r = running;
        return r != null && r.of(data, bay, nano) ? r : null;
    }

    Running remember(Running r) { running = r; return r; }

    @Override public boolean equals(Object o) { return o instanceof InstalledModules other && ids.equals(other.ids); }
    @Override public int hashCode() { return Objects.hashCode(ids); }
    @Override public String toString() { return "InstalledModules" + ids; }
}
