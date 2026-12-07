// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.processing;

import com.miophas.singularity_iteration.core.platform.neoforge.LegacyNbt;

import com.mojang.authlib.GameProfile;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * Versioned identity used for protection-sensitive machine actions.
 *
 * <p>Legacy machines retain their fixed automation profile. Newly placed machines use the
 * placing player's UUID and profile name. Unknown or malformed state is deliberately inert
 * instead of silently becoming a legacy machine.</p>
 */
public final class MachineActionOwner {
    public static final int CURRENT_VERSION = 1;

    public enum Kind {
        LEGACY,
        PLAYER,
        INVALID
    }

    private final Kind kind;
    private final GameProfile profile;

    private MachineActionOwner(Kind kind, @Nullable GameProfile profile) {
        this.kind = Objects.requireNonNull(kind, "kind");
        this.profile = profile == null ? null : identityCopy(profile);
    }

    public static MachineActionOwner legacy(GameProfile profile) {
        return valid(Kind.LEGACY, profile);
    }

    public static MachineActionOwner player(GameProfile profile) {
        return valid(Kind.PLAYER, profile);
    }

    public static MachineActionOwner fromPlacer(@Nullable LivingEntity placer) {
        return placer instanceof Player player ? player(player.getGameProfile()) : invalid();
    }

    public static MachineActionOwner invalid() {
        return new MachineActionOwner(Kind.INVALID, null);
    }

    private static MachineActionOwner valid(Kind kind, GameProfile profile) {
        if (kind == Kind.INVALID || !validIdentity(profile)) return invalid();
        return new MachineActionOwner(kind, profile);
    }

    public Kind kind() {
        return kind;
    }

    public boolean canAct() {
        return kind != Kind.INVALID && profile != null;
    }

    public UUID uuid() {
        return canAct() ? profile.id() : null;
    }

    public String name() {
        return canAct() ? profile.name() : "";
    }

    public GameProfile actorProfile() {
        if (!canAct()) throw new IllegalStateException("Invalid machine owner has no action profile");
        return identityCopy(profile);
    }

    /** Only the same player or two legacy machines may share an automation handoff. */
    public boolean canShareAutomationWith(@Nullable MachineActionOwner other) {
        if (!canAct() || other == null || !other.canAct()) return false;
        if (kind == Kind.LEGACY || other.kind == Kind.LEGACY) {
            return kind == Kind.LEGACY && other.kind == Kind.LEGACY;
        }
        return profile.id().equals(other.profile.id());
    }

    public CompoundTag save() {
        var tag = new CompoundTag();
        tag.putInt("version", CURRENT_VERSION);
        tag.putString("kind", kind.name());
        if (canAct()) {
            tag.store("uuid", net.minecraft.core.UUIDUtil.CODEC, profile.id());
            tag.putString("name", profile.name());
        }
        return tag;
    }

    /** Missing state is an old save; present but unsupported state is inert. */
    public static MachineActionOwner load(CompoundTag parent, String key, GameProfile legacyProfile) {
        Objects.requireNonNull(parent, "parent");
        Objects.requireNonNull(key, "key");
        if (!parent.contains(key)) return legacy(legacyProfile);
        if (!LegacyNbt.hasCompound(parent, key)) return invalid();
        var tag = parent.getCompoundOrEmpty(key);
        if (!LegacyNbt.hasInt(tag, "version") || tag.getIntOr("version", 0) != CURRENT_VERSION
                || !LegacyNbt.hasString(tag, "kind")) return invalid();
        Kind kind;
        try {
            kind = Kind.valueOf(tag.getStringOr("kind", ""));
        } catch (IllegalArgumentException ignored) {
            return invalid();
        }
        if (kind == Kind.INVALID) return invalid();
        if (!tag.read("uuid", net.minecraft.core.UUIDUtil.CODEC).isPresent() || !LegacyNbt.hasString(tag, "name")) return invalid();
        var decoded = new GameProfile(tag.read("uuid", net.minecraft.core.UUIDUtil.CODEC).orElseThrow(), tag.getStringOr("name", ""));
        if (!validIdentity(decoded)) return invalid();
        if (kind == Kind.LEGACY) {
            if (!decoded.id().equals(legacyProfile.id()) || !decoded.name().equals(legacyProfile.name())) {
                return invalid();
            }
            return legacy(legacyProfile);
        }
        return player(decoded);
    }

    private static boolean validIdentity(@Nullable GameProfile profile) {
        return profile != null && profile.id() != null && profile.name() != null
            && !profile.name().isBlank() && profile.name().length() <= 64;
    }

    private static GameProfile identityCopy(GameProfile profile) {
        return new GameProfile(profile.id(), profile.name());
    }
}
