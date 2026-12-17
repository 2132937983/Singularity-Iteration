// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.compat.slashblade;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.armory.blade.BladeTargets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;
import mods.flammpfeil.slashblade.registry.combo.ComboState;
import mods.flammpfeil.slashblade.registry.specialeffects.SpecialEffect;
import mods.flammpfeil.slashblade.slasharts.SlashArts;
import mods.flammpfeil.slashblade.util.AttackManager;
import mods.flammpfeil.slashblade.util.TargetSelector;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.world.entity.OwnableEntity;

/**
 * 0.1.11.234 (SlashBlade collab B2): the SlashBlade content of the collab blades, registered into SlashBlade's registries
 * under {@code mio_icif}: slash arts, special effects and their combo states. Each combo state has its
 * own motion (since R2 to R4) and a timeline (normal, just and super variants, like SlashBlade's own arts). Loaded only by
 * {@link SiSlashBlade} when SlashBlade is installed. The blades name them in {@code data/mio_icif/slashblade/named_blades/}.
 */
final class SiSlashBladeContent {
    private SiSlashBladeContent() {}

    static final DeferredRegister<SlashArts> SLASH_ARTS = DeferredRegister.create(SlashArts.REGISTRY_KEY, Singularity_Iteration.MOD_ID);
    static final DeferredRegister<SpecialEffect> SPECIAL_EFFECTS = DeferredRegister.create(SpecialEffect.REGISTRY_KEY, Singularity_Iteration.MOD_ID);
    static final DeferredRegister<ComboState> COMBO_STATES = DeferredRegister.create(ComboState.REGISTRY_KEY, Singularity_Iteration.MOD_ID);

    /** The nano blade's slash art (the monomolecular fault; the id is older than the art). */
    static final DeferredHolder<SlashArts, SlashArts> PIEZO_CLEAVE = SLASH_ARTS.register("piezo_cleave",
        () -> new SlashArts(user -> id("piezo_cleave")).setComboStateJust(user -> id("piezo_cleave_just"))
            .setComboStateSuper(user -> SiSlashBladeServer.superArt(user, id("piezo_cleave_super"))));

    /** The nano blade's special effect (piezo edge); level 0: it is the blade's own nature, not a reward. */
    static final DeferredHolder<SpecialEffect, SpecialEffect> PIEZO_EDGE = SPECIAL_EFFECTS.register("piezo_edge",
        () -> new SpecialEffect(0, false, false));

    /** 0.1.11.235 (B3): the quantum blade's slash art (the cut of all paths; the id is older) and special effect (entanglement). */
    static final DeferredHolder<SlashArts, SlashArts> COLLAPSE_CUT = SLASH_ARTS.register("collapse_cut",
        () -> new SlashArts(user -> id("collapse_cut")).setComboStateJust(user -> id("collapse_cut_just"))
            .setComboStateSuper(user -> SiSlashBladeServer.superArt(user, id("collapse_cut_super"))));
    static final DeferredHolder<SpecialEffect, SpecialEffect> ENTANGLE = SPECIAL_EFFECTS.register("entangle",
        () -> new SpecialEffect(0, false, false));

    /** 0.1.11.236 (B4): the singularity blade's slash art (event horizon) and special effect (tidal shear). */
    static final DeferredHolder<SlashArts, SlashArts> EVENT_HORIZON = SLASH_ARTS.register("event_horizon",
        () -> new SlashArts(user -> id("event_horizon")).setComboStateJust(user -> id("event_horizon_just"))
            .setComboStateSuper(user -> SiSlashBladeServer.superArt(user, id("event_horizon_super"))));
    static final DeferredHolder<SpecialEffect, SpecialEffect> TIDAL_SHEAR = SPECIAL_EFFECTS.register("tidal_shear",
        () -> new SpecialEffect(0, false, false));

    static void register(IEventBus modEventBus) {
        for (Variant v : Variant.values()) COMBO_STATES.register("event_horizon" + v.suffix, () -> SiSingularityBlade.eventHorizon(v));
        for (Variant v : Variant.values()) COMBO_STATES.register("piezo_cleave" + v.suffix, () -> SiNanoBlade.nanoCut(v));
        for (Variant v : Variant.values()) COMBO_STATES.register("collapse_cut" + v.suffix, () -> SiQuantumBlade.allPaths(v));
        SLASH_ARTS.register(modEventBus);
        SPECIAL_EFFECTS.register(modEventBus);
        COMBO_STATES.register(modEventBus);
    }

    enum Variant {
        NORMAL(""), JUST("_just"), SUPER("_super");

        final String suffix;

        Variant(String suffix) { this.suffix = suffix; }
    }

    static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, path); }

    static ResourceLocation sb(String path) { return ResourceLocation.fromNamespaceAndPath("slashblade", path); }

    /** A timeline that runs every action put at a tick (SlashBlade's builder keeps one per tick). */
    static final class Timeline {
        private final TreeMap<Integer, Consumer<LivingEntity>> actions = new TreeMap<>();

        Timeline put(int tick, Consumer<LivingEntity> action) {
            actions.merge(tick, action, Consumer::andThen);
            return this;
        }

        ComboState.TimeLineTickAction build() {
            var builder = ComboState.TimeLineTickAction.getBuilder();
            actions.forEach(builder::put);
            return builder.build();
        }
    }

    /** Living things the user may hit within {@code radius} of {@code center}. */
    static List<LivingEntity> targets(LivingEntity user, Vec3 center, double radius) {
        Set<LivingEntity> found = new LinkedHashSet<>();   // an enemy made of parts comes once for each of them
        for (Entity e : TargetSelector.getTargettableEntitiesWithinAABB(user.level(), user, new AABB(center, center).inflate(radius), radius + 8.0)) {
            LivingEntity living = BladeTargets.whole(e);
            if (living != null && living != user && living.isAlive() && !friend(user, living)
                && BladeTargets.distanceSqr(living, center) <= radius * radius + 4.0) found.add(living);
        }
        return new ArrayList<>(found);
    }

    /**
     * 0.1.11.243: one hit of a slash art, {@code ratio} times the blade's attack, on the part of the enemy nearest to
     * {@code from}. SlashBlade clears the hurt cooldown of what it hits only; that of a part's owner would let one hit of
     * several through.
     */
    static void strike(LivingEntity user, LivingEntity target, Vec3 from, float ratio) {
        target.invulnerableTime = 0;
        AttackManager.doMeleeAttack(user, BladeTargets.part(target, from), true, true, ratio);
        target.invulnerableTime = 0;
    }

    /** 0.1.11.238: an ally, a pet of the user, or (for a Wingman) its owner: never a target. */
    private static boolean friend(LivingEntity user, LivingEntity e) {
        return user.isAlliedTo(e) || e.isAlliedTo(user)
            || e instanceof OwnableEntity own && user.getUUID().equals(own.getOwnerUUID());
    }

    static void sound(LivingEntity user, SoundEvent sound, float volume, float pitch) {
        user.level().playSound(null, user.getX(), user.getY(), user.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
    }
}
