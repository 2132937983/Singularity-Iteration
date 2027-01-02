// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.game;

import com.miophas.singularity_iteration.common.client.suit.ResonanceFieldClient;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.LoopSounds;
import com.miophas.singularity_iteration.common.client.acoustics.model.Craft;
import com.miophas.singularity_iteration.common.client.acoustics.model.CraftKind;
import com.miophas.singularity_iteration.common.client.acoustics.model.Stage;
import com.miophas.singularity_iteration.common.client.armory.ArmoryClientEffects;
import com.miophas.singularity_iteration.common.client.armory.WingmanDrive;
import com.miophas.singularity_iteration.common.client.bastion.BaseSound;
import com.miophas.singularity_iteration.common.client.flight.JetpackSoundClient;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.suit.SuitCooling;
import com.miophas.singularity_iteration.common.client.suit.flight.FlightSound;
import com.miophas.singularity_iteration.common.client.tool.ToolMotor;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.core.FrameCores;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * 0.1.11.451: everything that moves under its own power and can be heard. Each kind of body says once a tick where it is and what
 * its drive does; the {@link Stage} makes the sound of it. With the dynamic acoustics off, each has one plain loop of the game that
 * follows the same numbers.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class Fleet {
    private Fleet() {}

    /** Takes the reports of one tick. */
    public interface Roll {
        /**
         * The body with this key. The caller fills in what its drive does.
         *
         * @param part  tells the sounds of one entity apart, 0..15
         * @param up    blocks above the feet
         * @param source the slider it follows, {@code option} the one of this mod on top
         */
        @Nullable Craft craft(Entity body, int part, String kind, double up, SoundSource source, float option);

        /** 0.1.11.486: something that moves and is no entity: a gate, a drum. {@code name} tells it from all others. */
        @Nullable Craft part(long name, double x, double y, double z, String kind, SoundSource source, float option);
    }

    /** Blocks from the ear within which somebody has to report. */
    public static final double RANGE = 112;

    /** Where the ear is: the player, or whoever a spectator looks out of. */
    public static Entity listener(Minecraft mc) { return mc.getCameraEntity() == null ? mc.player : mc.getCameraEntity(); }

    private static void report(Minecraft mc, Roll roll) {
        JetpackSoundClient.report(mc, roll);
        FlightSound.report(mc, roll);
        WingmanDrive.report(mc, roll);
        ArmoryClientEffects.report(mc, roll);
        ResonanceFieldClient.report(mc, roll);
        ToolMotor.report(mc, roll);
        SuitCooling.report(mc, roll);
        BaseSound.report(mc, roll);
    }

    /** A kind by its name, when its slider lets anything through. */
    @Nullable
    private static CraftKind kind(Minecraft mc, String kind, SoundSource source, float option) {
        return mc.options.getSoundSourceVolume(source) * option <= 0 ? null : Acoustics.kinds().craft("mio_icif:" + kind);
    }

    /** No entity has a number below 0. */
    private static long key(long name) { return name * 0x9e3779b97f4a7c15L | Long.MIN_VALUE; }

    static void report(Minecraft mc, Stage stage) {
        report(mc, new Roll() {
            @Override
            public Craft craft(Entity body, int part, String kind, double up, SoundSource source, float option) {
                CraftKind what = kind(mc, kind, source, option);
                return what == null ? null : fill(stage.craft(key(body, part), what, body.getX(), body.getY() + up, body.getZ()), mc, body, mc.options.getSoundSourceVolume(source) * option);
            }

            @Override
            public Craft part(long name, double x, double y, double z, String kind, SoundSource source, float option) {
                CraftKind what = kind(mc, kind, source, option);
                return what == null ? null : fill(stage.craft(key(name), what, x, y, z), mc.options.getSoundSourceVolume(source) * option);
            }
        });
    }

    private static long key(Entity body, int part) { return (long) body.getId() << 4 | part; }

    /** 0.1.11.452: whose voice the drive has: 1 the ink suit, 2 the white arc, 3 the eclipse, 0 none of them. A tool says its own number. */
    private static int suit(Entity body) {
        if (!(body instanceof net.minecraft.world.entity.LivingEntity wearer)) return 0;
        boolean nano = true, quantum = true;
        for (var slot : com.miophas.singularity_iteration.common.suit.SuitEnergyPool.ARMOR_SLOTS) {
            var piece = wearer.getItemBySlot(slot);
            nano &= SuitModules.isNanoPiece(piece);
            quantum &= SuitModules.isQuantumPiece(piece);
        }
        return nano ? 1 : !quantum ? 0 : FrameCores.eclipse(wearer) ? 3 : 2;
    }

    private static Craft fill(Craft craft, Minecraft mc, Entity body, float volume) {
        fill(craft, volume);
        craft.own = body == mc.player;
        var look = body.getLookAngle();
        craft.hx = look.x;
        craft.hy = look.y;
        craft.hz = look.z;
        craft.wet = mc.level.getFluidState(BlockPos.containing(body.getX(), body.getY() + body.getBbHeight() * 0.5, body.getZ())).is(FluidTags.WATER);
        craft.variant = suit(body);
        return craft;
    }

    private static Craft fill(Craft craft, float volume) {
        craft.own = craft.wet = craft.starved = false;
        craft.volume = volume;
        craft.speed = -1;
        craft.variant = 0;
        craft.boost = craft.field = craft.charge = craft.wear = craft.bearing = craft.core = craft.shell = 0;
        craft.running = true;
        return craft;
    }

    // ------------------------------------------------------------------ without the dynamic acoustics

    private static final Long2ObjectOpenHashMap<Loop> LOOPS = ClientState.perLevel(new Long2ObjectOpenHashMap<>());

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.isPaused()) return;
        if (Acoustics.wanted()) {
            LOOPS.values().forEach(loop -> loop.craft.running = false);
            LOOPS.clear();
            return;
        }
        LOOPS.long2ObjectEntrySet().removeIf(e -> !LoopSounds.playing(e.getValue()));
        report(mc, new Roll() {
            @Override
            public Craft craft(Entity body, int part, String kind, double up, SoundSource source, float option) {
                Loop loop = body.distanceToSqr(mc.player) > 48 * 48 ? null : loop(mc, key(body, part), kind, body, up, source, option);
                return loop == null ? null : fill(loop.craft, mc, body, option);
            }

            @Override
            public Craft part(long name, double x, double y, double z, String kind, SoundSource source, float option) {
                Loop loop = mc.player.distanceToSqr(x, y, z) > 48 * 48 ? null : loop(mc, key(name), kind, null, 0, source, option);
                if (loop == null) return null;
                loop.craft.x = x;
                loop.craft.y = y;
                loop.craft.z = z;
                return fill(loop.craft, option);
            }
        });
    }

    @Nullable
    private static Loop loop(Minecraft mc, long key, String kind, @Nullable Entity body, double up, SoundSource source, float option) {
        CraftKind what = Acoustics.kinds().craft("mio_icif:" + kind);
        if (what == null) return null;
        Loop loop = LOOPS.get(key);
        if (loop == null || loop.craft.kind != what) {
            if (option <= 0 || !LoopSounds.audible(source)) return null;
            if (loop != null) loop.craft.running = false;
            LOOPS.put(key, loop = new Loop(new Craft(key, what), body, up, source));
            mc.getSoundManager().play(loop);
        }
        loop.said = 0;
        return loop;
    }

    /** One body as one loop of the game. */
    private static final class Loop extends AbstractTickableSoundInstance {
        private final Craft craft;
        /** Null: it is where the craft is. */
        @Nullable private final Entity body;
        private final double up;
        private int said;

        Loop(Craft craft, @Nullable Entity body, double up, SoundSource source) {
            super(SoundEvent.createVariableRangeEvent(ResourceLocation.parse(craft.kind.simple())), source, RandomSource.create(craft.key));
            this.craft = craft;
            this.body = body;
            this.up = up;
            looping = true;
            delay = 0;
            volume = 0.01F;
            relative = body != null && body == Minecraft.getInstance().player;
            if (!relative) follow();
        }

        private void follow() { x = craft.x; y = craft.y; z = craft.z; }

        @Override public boolean canStartSilent() { return true; }

        @Override
        public void tick() {
            if (body != null && body.isRemoved() || ++said > 3) craft.running = false;
            if (body != null) {
                craft.x = body.getX();
                craft.y = body.getY() + up;
                craft.z = body.getZ();
            }
            if (!relative) follow();
            float[] heard = craft.simple(0.05);
            volume = heard[0];
            pitch = heard[1];
            if (!craft.running && volume < 0.01F) stop();
        }
    }
}
