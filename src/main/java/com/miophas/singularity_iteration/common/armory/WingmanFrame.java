// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.armory.mind.Frame;
import com.miophas.singularity_iteration.common.armory.mind.V3;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.phys.Vec3;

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
        int before = frame.pack();
        Frame.Part part = frame.hit(share, from(source), blow(source), self.getRandom().nextDouble());
        if (part == null) return;
        if (frame.failed(part) && !Frame.of(before).failed(part)) {      // it goes with a bang, once
            self.sound(mio_icif_sounds.WINGMAN_PART_FAILS.get(), 0.9F, 0.95F + self.getRandom().nextFloat() * 0.1F);
            if (self.level() instanceof ServerLevel world) world.sendParticles(ParticleTypes.ELECTRIC_SPARK, self.getX(), self.getY() + 1, self.getZ(), 12, 0.25, 0.4, 0.25, 0.22);
        }
        show();
        Frame.Stage now = stage();
        if (now.worse(told) && now.worse(Frame.Stage.SCRATCHED)) WingmanCallouts.damaged(self, frame.worst(), now);
        told = now;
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
