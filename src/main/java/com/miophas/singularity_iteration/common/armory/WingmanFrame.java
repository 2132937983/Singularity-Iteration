// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.armory.mind.Frame;
import com.miophas.singularity_iteration.common.armory.mind.V3;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import java.util.Arrays;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.450: the parts of a Wingman's suit ({@link Frame}) in the world: what a hit does to them by where it came from, what a repair
 * gives back, and what everybody who sees it is told. All it changes goes through the numbers the parts leave: the kit the mind plans
 * with, the push and the top speed of its flight, how far it sees, how it aims, what it uses.
 */
public final class WingmanFrame {
    private final WingmanEntity self;
    private final Frame frame = new Frame();
    /** Client: the packed state {@link #frame} was unpacked from. */
    private int shown;
    private Frame.Stage told = Frame.Stage.SOUND;

    WingmanFrame(WingmanEntity self) { this.self = self; }

    /** Its parts as they are (server), or as the client was told. */
    public Frame parts() {
        if (self.level().isClientSide) {
            int now = self.getEntityData().get(WingmanEntity.DATA_FRAME);
            if (now != shown) frame.unpack(shown = now);
        }
        return frame;
    }

    public Frame.Stage stage() { return parts().stage(self.getHealth() / Math.max(1, self.getMaxHealth())); }

    /** A hit that cost {@code share} of its full health. */
    void hit(DamageSource source, float share) {
        int before = failed();
        Frame.Part part = frame.hit(share, from(source), blow(source), self.getRandom().nextDouble());
        if (part == null) return;
        int gone = failed() & ~before;      // 0.1.11.454: also a part that the blow only shook; it broke without a sound
        if (gone != 0) {      // it goes with a bang, once
            Arrays.stream(Frame.Part.values()).filter(p -> (gone >> p.ordinal() & 1) != 0).map(WingmanFrame::failure).distinct()
                .forEach(sound -> self.sound(sound, 0.9F, 0.95F + self.getRandom().nextFloat() * 0.1F));
            if (self.level() instanceof ServerLevel world) world.sendParticles(ParticleTypes.ELECTRIC_SPARK, self.getX(), self.getY() + 1, self.getZ(), 12, 0.25, 0.4, 0.25, 0.22);
        }
        show();
        Frame.Stage now = stage();
        if (now.worse(told) && now.worse(Frame.Stage.SCRATCHED)) WingmanCallouts.damaged(self, frame.worst(), now);
        told = now;
    }

    /** A bit for each part that has failed. */
    private int failed() {
        int all = 0;
        for (Frame.Part p : Frame.Part.values()) if (frame.failed(p)) all |= 1 << p.ordinal();
        return all;
    }

    /** 0.1.11.454: a part that fails is heard by what it is. */
    private static SoundEvent failure(Frame.Part part) {
        return (switch (part) {
            case LEFT, RIGHT -> mio_icif_sounds.WINGMAN_FAULT_THRUST;
            case CORE -> mio_icif_sounds.WINGMAN_FAULT_CORE;
            case EYES -> mio_icif_sounds.WINGMAN_FAULT_EYES;
            case ARMS -> mio_icif_sounds.WINGMAN_FAULT_ARMS;
            case LINK -> mio_icif_sounds.WINGMAN_FAULT_LINK;
        }).get();
    }

    /** 0.1.11.454: what strikes the armour, for the ear; null for what is no blow: water, frost, hunger, withering, a crowd. */
    @Nullable
    static SoundEvent struck(DamageSource s) {
        if (s.is(DamageTypeTags.IS_DROWNING) || s.is(DamageTypeTags.IS_FREEZING) || s.is(DamageTypes.STARVE) || s.is(DamageTypes.WITHER) || s.is(DamageTypes.DRY_OUT)
            || s.is(DamageTypes.IN_WALL) || s.is(DamageTypes.CRAMMING)) return null;
        return (switch (blow(s)) {
            case BLAST -> mio_icif_sounds.WINGMAN_HIT_BLAST;
            case HEAT -> mio_icif_sounds.WINGMAN_HIT_HEAT;
            case SHOCK -> mio_icif_sounds.WINGMAN_HIT_SHOCK;
            case SHOT -> mio_icif_sounds.WINGMAN_HIT_SHOT;
            case BLADE -> edge(s) ? mio_icif_sounds.WINGMAN_HIT_BLADE : mio_icif_sounds.WINGMAN_HIT_SHOT;     // a fist, a fall and a wall are dull
        }).get();
    }

    private static boolean edge(DamageSource s) {
        if (s.is(DamageTypes.THORNS) || s.is(DamageTypes.CACTUS) || s.is(DamageTypes.STALAGMITE) || s.is(DamageTypes.FALLING_STALACTITE) || s.is(DamageTypes.STING)) return true;
        return s.getDirectEntity() instanceof LivingEntity by && (by.getMainHandItem().is(ItemTags.SHARP_WEAPON_ENCHANTABLE) || by.getMainHandItem().is(ItemTags.TRIDENT_ENCHANTABLE));
    }

    /** Shot down: whatever it was, the core has stopped. */
    void broke() {
        frame.worn(Frame.Part.CORE, Math.max(0.8, frame.wear(Frame.Part.CORE)));
        show();
    }

    /** {@code health} came back; {@code home}: in its bay, where all of it is put right. */
    void mend(float health, boolean home) {
        if (frame.whole()) return;
        frame.mend(health / Math.max(1, self.getMaxHealth()), home);
        told = stage();
        show();
    }

    /** There is something a repair in the field would still do. */
    boolean patchable() { return frame.most() > Frame.PATCH + 0.01; }

    /** Without this repair it is no use out here: a part has failed and nothing on it can mend that. */
    boolean spent() { return frame.failed(Frame.Part.CORE) || frame.failed(Frame.Part.LEFT) || frame.failed(Frame.Part.RIGHT); }

    int packed() { return frame.pack(); }

    /** As it was when it was put away, {@code ticks} ago. */
    void restore(int packed, long ticks) {
        frame.unpack(Frame.rested(packed, ticks));
        told = stage();
        show();
    }

    private void show() { self.show(WingmanEntity.DATA_FRAME, frame.pack()); }

    /** Where a hit came from as the suit has it: x to its right, y up, z ahead; zero when nobody knows. */
    V3 from(DamageSource source) {
        Vec3 at = source.getSourcePosition();
        if (at == null) return V3.ZERO;
        return seen(at.subtract(self.getBoundingBox().getCenter()), self.yBodyRot);
    }

    /** {@code way} in the world as one sees it who faces {@code yaw}. */
    static V3 seen(Vec3 way, float yaw) {
        double y = Math.toRadians(yaw), s = Math.sin(y), c = Math.cos(y);
        return new V3(-c * way.x - s * way.z, way.y, -s * way.x + c * way.z).unit();
    }

    private static Frame.Blow blow(DamageSource s) {
        return s.is(DamageTypeTags.IS_EXPLOSION) ? Frame.Blow.BLAST : s.is(DamageTypeTags.IS_FIRE) ? Frame.Blow.HEAT
            : s.is(DamageTypeTags.IS_LIGHTNING) || s.is(DamageTypes.SONIC_BOOM) || s.is(DamageTypes.MAGIC) || s.is(DamageTypes.INDIRECT_MAGIC) ? Frame.Blow.SHOCK
            : s.is(DamageTypeTags.IS_PROJECTILE) ? Frame.Blow.SHOT : Frame.Blow.BLADE;
    }

    void save(CompoundTag tag) { if (!frame.whole()) tag.putInt("Frame", frame.pack()); }

    void load(CompoundTag tag) {
        frame.unpack(tag.getInt("Frame"));   // none in a save before 0.1.11.450: sound
        show();
        told = Frame.Stage.SOUND;
    }
}
