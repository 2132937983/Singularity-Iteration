// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.state;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * 0.1.11.417: one value the mod remembers about an entity while it is in the world, never saved. The value sits on the entity
 * itself, so it ends with it: a player who logs out, a mob that unloads and a server that stops leave nothing behind, and no
 * class has to clean up. The player of the client and the one of the server in single player are two entities, with two values.
 *
 * <p>Do not use a static map instead. One keyed by UUID needs its own clean-up at logout, at server stop and at respawn, and
 * mixes the two sides. {@code WeakHashMap<Entity, …>} compares entities by {@code equals}, and {@link Entity#equals} compares
 * only the entity id, so it mixes the sides too, and the entities of two worlds. What has to be found without the entity at
 * hand, or gone through as a whole, goes into {@link ServerState}; what has to be saved is a data attachment of its own.
 *
 * <p>A player who dies or comes back from the End gets a new entity. A {@link #perLife} value ends there (where the body was,
 * shots still to fire); a {@link #kept} one moves over (what was sent to the client, limits on packets). A change of dimension
 * keeps the player's entity and both kinds on the server; the client makes a new player there too.
 */
public final class EntityState<T> {
    private static final List<EntityState<?>> ALL = new CopyOnWriteArrayList<>();
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
        DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, "mio_icif");
    private static final DeferredHolder<AttachmentType<?>, AttachmentType<Values>> VALUES =
        ATTACHMENTS.register("entity_state", () -> AttachmentType.builder(Values::new).build());

    /** The values of one entity, by {@link EntityState#index}. */
    private static final class Values {
        Object[] slots = new Object[8];
    }

    private final int index;
    private final boolean kept;

    private EntityState(int index, boolean kept) {
        this.index = index;
        this.kept = kept;
    }

    private static synchronized <T> EntityState<T> create(boolean kept) {
        EntityState<T> state = new EntityState<>(ALL.size(), kept);
        ALL.add(state);
        return state;
    }

    /** A value that ends with the entity, also when a player dies. */
    public static <T> EntityState<T> perLife() { return create(false); }

    /** A value a player keeps through death, until logout. */
    public static <T> EntityState<T> kept() { return create(true); }

    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (PlayerEvent.Clone event) -> carryOver(event.getOriginal(), event.getEntity()));
    }

    /** The value of {@code entity}, or null. */
    @SuppressWarnings("unchecked")
    public T get(Entity entity) {
        Values values = entity.getExistingDataOrNull(VALUES.get());
        return values == null || index >= values.slots.length ? null : (T) values.slots[index];
    }

    public T getOrDefault(Entity entity, T none) {
        T value = get(entity);
        return value == null ? none : value;
    }

    public boolean has(Entity entity) { return get(entity) != null; }

    /** The value of {@code entity}, made by {@code first} when there is none. */
    public T getOrCreate(Entity entity, Supplier<? extends T> first) {
        T value = get(entity);
        if (value == null) put(entity, value = first.get());
        return value;
    }

    /** Sets the value (null: none); returns the one before, or null. */
    public T put(Entity entity, T value) {
        T before = get(entity);
        if (before == null && value == null) return null;
        Values values = entity.getData(VALUES.get());
        if (index >= values.slots.length) values.slots = Arrays.copyOf(values.slots, Math.max(index + 1, ALL.size()));
        values.slots[index] = value;
        return before;
    }

    /** Takes the value away; returns it, or null. */
    public T remove(Entity entity) { return put(entity, null); }

    /** The {@link #kept} values of {@code from} go to {@code to}, the new entity of the same player. */
    public static void carryOver(Entity from, Entity to) {
        for (EntityState<?> state : ALL) if (state.kept) state.move(from, to);
    }

    private void move(Entity from, Entity to) {
        T value = get(from);
        if (value != null) put(to, value);
    }
}
