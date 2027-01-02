// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.bastion;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.armory.ArmorShowcaseBlockEntity;
import com.miophas.singularity_iteration.common.bastion.block.Ear;
import com.miophas.singularity_iteration.common.bastion.block.GateBlockEntity;
import com.miophas.singularity_iteration.common.bastion.block.DriveBlockEntity;
import com.miophas.singularity_iteration.common.bastion.block.GearWallBlockEntity;
import com.miophas.singularity_iteration.common.bastion.build.Way;
import com.miophas.singularity_iteration.common.bastion.cube.Opening;
import com.miophas.singularity_iteration.common.bastion.block.LiftEntity;
import com.miophas.singularity_iteration.common.bastion.build.Stand;
import com.miophas.singularity_iteration.common.bastion.view.Drum;
import com.miophas.singularity_iteration.common.bastion.view.GearWall;
import com.miophas.singularity_iteration.common.bastion.view.Handover;
import com.miophas.singularity_iteration.common.bastion.view.Leaves;
import com.miophas.singularity_iteration.common.bastion.view.Lift;
import com.miophas.singularity_iteration.common.client.acoustics.game.Fleet;
import com.miophas.singularity_iteration.common.client.acoustics.model.Craft;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.486 (LATTICE): what moves in a base is heard while it moves. A gate lets go of its lock, its plates slide as fast as one sees them slide, and the lock is heard when the last
 * one is home; a deck hums along its rails and settles; a drum turns and comes to rest; the units of a gear wall close on a thing and carry it over.
 *
 * <p>All of it follows from the motion that the client knows already ({@link Leaves}, {@link Lift}, {@link Drum}, {@link Handover}), so the server sends nothing for it, and sound and
 * picture cannot part. What does not move is silent: walls, lamps and floors have no voice, and a base without work is quiet.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class BaseSound {
    private BaseSound() { }

    /** Ticks after which a beginning is no news any more: the place was only loaded now. */
    private static final int NEWS = 12;
    /** Blocks beyond which nobody asks. */
    private static final double FAR = 96;
    /** The places of a wall, or 0 for what moves as one. */
    private static final int PARTS = GearWall.PLACES;

    /** One motion, as far as it has been heard. */
    private static final class Motion {
        long since = Long.MIN_VALUE;
        float age;
        /** Strips that go together. */
        int many = 1;
        @Nullable GearWallBlockEntity.Job job;

        /** Another one than before; true when it is worth to be heard from its beginning. */
        void begins(long at, long now) {
            if (at == since) return;
            since = at;
            age = now - at > NEWS ? now - at : -1;
        }

        boolean passes(float moment, float now) { return age < moment && now >= moment; }
    }

    private static final Map<BlockEntity, Motion[]> MOVING = ClientState.perLevel(new LinkedHashMap<>());
    private static final Map<LiftEntity, Motion> DECKS = ClientState.perLevel(new LinkedHashMap<>());

    /** Called once by the client setup. */
    public static void install() { Ear.Of.client = of -> MOVING.computeIfAbsent(of, b -> fresh()); }

    private static Motion[] fresh() {
        Motion[] out = new Motion[PARTS];
        for (int i = 0; i < PARTS; i++) out[i] = new Motion();
        return out;
    }

    // ------------------------------------------------------------------ what happens once
    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.isPaused()) return;
        long now = mc.level.getGameTime();
        Vec3 ear = mc.gameRenderer.getMainCamera().getPosition();
        MOVING.entrySet().removeIf(e -> {
            BlockEntity be = e.getKey();
            return be.isRemoved() || be.getLevel() != mc.level || be.getBlockPos().distToCenterSqr(ear) > FAR * FAR || !goes(be, e.getValue(), now);
        });
        DECKS.keySet().removeIf(d -> d.isRemoved() || d.level() != mc.level);
        for (LiftEntity d : LiftRide.all()) deck(d, DECKS.computeIfAbsent(d, x -> new Motion()), now);
    }

    /** False: it stands still. */
    private static boolean goes(BlockEntity be, Motion[] parts, long now) {
        return switch (be) {
            case GateBlockEntity gate -> gate(gate, parts[0], now);
            case DriveBlockEntity drive -> drive(drive, parts[0], now);
            case ArmorShowcaseBlockEntity drum -> drum(drum, parts[0], now);
            case GearWallBlockEntity wall -> {
                boolean any = false;
                for (int p = 0; p < parts.length; p++) any |= units(wall, p, parts[p], now);
                yield any;
            }
            default -> false;
        };
    }

    private static boolean gate(GateBlockEntity g, Motion m, long now) {
        Stand s = g.stand();
        Leaves l = s == null ? null : Leaves.of(s.kind().name());
        if (l == null) return false;
        if (m.since != g.since()) m.many = g.roof() ? g.speaks() : 1;
        if (m.many == 0) return false;      // another strip of the roof speaks
        m.begins(g.since(), now);
        float from = g.from(), age = now - g.since(), all = (g.opens() ? 1 - from : from) * l.ticks(), shuts = all + (g.roof() ? Leaves.after(m.many) : 0);
        boolean small = s.kind().name().equals("door");
        // a gate that is told to turn round half way has no lock to leave
        if (g.opens() && from <= Leaves.FREE && m.passes(0, age)) at(g, s, g.roof() ? mio_icif_sounds.BASTION_ROOF_OPEN : small ? mio_icif_sounds.BASTION_DOOR_OPEN : mio_icif_sounds.BASTION_GATE_OPEN);
        if (!g.opens() && all > 0 && m.passes(shuts, age)) at(g, s, g.roof() ? mio_icif_sounds.BASTION_ROOF_SHUT : small ? mio_icif_sounds.BASTION_DOOR_SHUT : mio_icif_sounds.BASTION_GATE_SHUT);
        m.age = age;
        return age < Math.max(shuts, NEWS + 1);      // as long as it could be taken for a new one
    }

    /** 0.1.11.488: what an opening of blocks sounds like follows from how far its plates go: a door, a gate, and a roof if one goes up through it. */
    private static boolean drive(DriveBlockEntity d, Motion m, long now) {
        Opening o = d.leads() ? d.opening() : null;
        if (o == null) return false;
        m.begins(d.since(), now);
        float from = d.from(), age = now - d.since(), all = (d.opens() ? 1 - from : from) * o.ticks();
        boolean small = o.way() <= SMALL, roof = d.roof() && !small;
        Vec3 at = middle(o);
        float pitch = small ? 1.1F - .006F * o.way() : 1.08F - .0015F * o.way();
        if (d.opens() && from <= Opening.SUNK / 2 && m.passes(0, age)) play(d.getLevel(), at, roof ? mio_icif_sounds.BASTION_ROOF_OPEN : small ? mio_icif_sounds.BASTION_DOOR_OPEN : mio_icif_sounds.BASTION_GATE_OPEN, 1, pitch);
        if (!d.opens() && all > 0 && m.passes(all, age)) play(d.getLevel(), at, roof ? mio_icif_sounds.BASTION_ROOF_SHUT : small ? mio_icif_sounds.BASTION_DOOR_SHUT : mio_icif_sounds.BASTION_GATE_SHUT, 1, pitch);
        m.age = age;
        return age < Math.max(all, NEWS + 1);
    }

    /** Pixels that the plates of a door go. */
    private static final float SMALL = 24;

    private static Vec3 middle(Opening o) { Way w = Way.of(o); return new Vec3(w.mx(), w.y0() + w.hi()[1] / 2, w.mz()); }

    /** The roof of an Armory: a small hatch. */
    static void roof(Level level, Vec3 at, float was, float open) {
        if (was <= 0 && open > 0) play(level, at, mio_icif_sounds.BASTION_DOOR_OPEN, .45F, 1.3F);
        if (was > 0 && open <= 0) play(level, at, mio_icif_sounds.BASTION_DOOR_SHUT, .4F, 1.25F);
    }

    /** A row of racks: both flaps at once. */
    static void flaps(Level level, Vec3 at, float was, float open) {
        if (was <= 0 && open > 0) play(level, at, mio_icif_sounds.BASTION_WALL_OPEN, .5F, 1.15F);
        if (was > 0 && open <= 0) play(level, at, mio_icif_sounds.BASTION_WALL_OPEN, .45F, .94F);
    }

    private static boolean drum(ArmorShowcaseBlockEntity d, Motion m, long now) {
        float way = Drum.way(d.drumFrom(), d.linkedSuit()), age = now - d.drumSince();
        if (way == 0) return false;
        m.begins(d.drumSince(), now);
        // however far it turns, its last place is the one in which it brakes
        if (m.passes(Drum.last(way), age)) play(d.getLevel(), middle(d), mio_icif_sounds.BASTION_DRUM_TURN, 1, 1);
        m.age = age;
        return age < Math.max(Drum.ticks(way), NEWS + 1);
    }

    private static boolean units(GearWallBlockEntity w, int place, Motion m, long now) {
        GearWallBlockEntity.Job j = w.job(place);
        if (j != null && !j.equals(m.job)) m.job = j;
        else if (j == null && m.job != null && m.job.take() && !w.item(place).isEmpty()) m.job = null;      // nobody has taken it, and it is where it was
        if (m.job == null) return false;
        m.begins(m.job.since(), now);
        float age = now - m.job.since();
        if (m.passes(0, age) && m.job.take()) play(w.getLevel(), w.mouth(place), mio_icif_sounds.BASTION_CELLS_GRIP, .5F, 1.25F);      // the carrier lets go of it
        if (m.passes(Handover.grips(m.job.take(), m.job.ticks()), age)) play(w.getLevel(), place(w, place, m.job, age), mio_icif_sounds.BASTION_CELLS_GRIP, 1, 1);
        m.age = age;
        if (age < m.job.ticks() + Handover.HOME) return true;
        m.job = null;
        return false;
    }

    private static void deck(LiftEntity d, Motion m, long now) {
        Lift way = d.way();
        int age = d.age();
        if (m.since == Long.MIN_VALUE) {
            m.since = now;
            m.age = age > NEWS ? age : -1;
        }
        if (m.passes(0, age)) play(d.level(), d.position(), mio_icif_sounds.ARMORY_ARM_RELEASE, .7F, .9F);      // what held it lets go
        if (m.passes(way.arrives(), age)) play(d.level(), d.position(), mio_icif_sounds.BASTION_LIFT_STOP, 1, 1);
        m.age = age;
    }

    /** The shutters of a wall: one after the other from the lowest up; down they come together. was, open: 0..1, all of them. */
    static void shutters(Level level, Vec3 foot, float was, float open) {
        if (open == was) return;
        boolean up = open > was;
        for (int p = 0; p < (up ? GearWall.PLACES : 1); p++) {
            float begins = up ? p * .2F / 1.4F : .999F;
            if (up ? was <= begins && open > begins : was >= begins && open < begins)
                play(level, foot.add(0, GearWall.middle(up ? p : 1), 0), mio_icif_sounds.BASTION_WALL_OPEN, up ? .7F : .6F, up ? 1 + .04F * p : .88F);
        }
    }

    // ------------------------------------------------------------------ what lasts
    /** Once a tick: what goes now, where it is and how fast. */
    public static void report(Minecraft mc, Fleet.Roll roll) {
        float loud = FcsClientConfig.machineSounds() ? FcsClientConfig.machineVolume() : 0;
        if (loud <= 0) return;
        long now = mc.level.getGameTime();
        for (var e : MOVING.entrySet()) {
            BlockEntity be = e.getKey();
            Motion[] parts = e.getValue();
            long name = be.getBlockPos().asLong() * PARTS;
            switch (be) {
                case GateBlockEntity g -> {
                    Stand s = g.stand();
                    Leaves l = s == null ? null : Leaves.of(s.kind().name());
                    if (l == null || s.kind().name().equals("door") || parts[0].many == 0) break;      // a small door is over before one could hear it slide
                    float pace = l.pace(g.opens(), g.from(), now - g.since());
                    Vec3 at = middle(s);
                    if (pace > 0) push(roll.part(name, at.x, at.y, at.z, g.roof() ? "roof" : "gate", SoundSource.BLOCKS, loud * (1 + .12F * (Math.min(6, parts[0].many) - 1))), pace);
                }
                case DriveBlockEntity g -> {
                    Opening o = g.leads() ? g.opening() : null;
                    if (o == null || o.way() <= SMALL) break;
                    float pace = Math.abs(o.gone(o.plates() - 1, g.at(now, 1)) - o.gone(o.plates() - 1, g.at(now, 0))) * o.ticks() / o.way() / 2;
                    Vec3 at = middle(o);
                    if (pace > 0) push(roll.part(name, at.x, at.y, at.z, g.roof() ? "roof" : "gate", SoundSource.BLOCKS, loud * Math.min(1.5F, .55F + o.high() * o.way() / 900)), Math.min(1, pace));
                }
                case ArmorShowcaseBlockEntity d -> {
                    float pace = Drum.pace(d.drumFrom(), d.linkedSuit(), now - d.drumSince());
                    Vec3 at = middle(d);
                    if (pace > 0) push(roll.part(name, at.x, at.y, at.z, "drum", SoundSource.BLOCKS, loud), pace);
                }
                case GearWallBlockEntity w -> {
                    for (int p = 0; p < PARTS; p++) {
                        GearWallBlockEntity.Job j = parts[p].job;
                        float busy = j == null ? 0 : Handover.busy(j.take(), j.ticks(), now - j.since());
                        if (busy <= 0) continue;
                        Vec3 at = place(w, p, j, now - j.since());
                        push(roll.part(name + p, at.x, at.y, at.z, "cells", SoundSource.BLOCKS, loud), busy);
                    }
                }
                default -> { }
            }
        }
        for (LiftEntity d : LiftRide.all()) {
            float pace = d.way().pace(d.age());
            if (pace > 0) push(roll.craft(d, 0, "lift", 0, SoundSource.BLOCKS, loud), pace);
        }
    }

    private static void push(@Nullable Craft craft, float pace) { if (craft != null) craft.thrust = pace; }

    // ------------------------------------------------------------------ where
    private static Vec3 middle(Stand s) { return new Vec3(s.mx(), s.y() + s.kind().h() / 2., s.mz()); }

    private static Vec3 middle(ArmorShowcaseBlockEntity d) { return d.bay() == null ? Vec3.atCenterOf(d.getBlockPos()) : d.bay().feet().add(0, 1, 0); }

    /** The units of a place between the wall and the hand. */
    private static Vec3 place(GearWallBlockEntity w, int place, GearWallBlockEntity.Job j, float age) {
        Vec3 wall = w.mouth(place);
        var who = w.getLevel() == null ? null : w.getLevel().getEntity(j.who());
        float away = Math.max(0, Handover.away(j.take(), j.ticks(), age));
        return who == null ? wall : wall.lerp(who.position().add(0, who.getBbHeight() * .6, 0), away);
    }

    private static void at(GateBlockEntity g, Stand s, Supplier<SoundEvent> what) { play(g.getLevel(), middle(s), what, 1, 1); }

    private static void play(@Nullable Level level, Vec3 at, Supplier<SoundEvent> what, float loud, float pitch) {
        if (level != null) level.playLocalSound(at.x, at.y, at.z, what.get(), SoundSource.BLOCKS, loud, pitch, false);
    }
}
