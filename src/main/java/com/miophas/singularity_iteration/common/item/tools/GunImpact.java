// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.item.tools;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import io.netty.buffer.ByteBuf;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import com.miophas.singularity_iteration.common.client.render.GunImpactClient;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;

/**
 * 0.1.11.327 (gun audit, batch B, the demo choice "restrained at the hand, force at the target"): where a shot lands. The
 * server sends one {@link Hit} per impact to the players near it; their clients draw the layered burst, hold the struck
 * mob for a hit-stop, stagger it, fling and dissolve it on a kill, shake the view near heavy impacts and leave a scorch
 * mark ({@code GunImpactClient}). Only the look: the damage, the knockback and the timing of the hit stay the server's.
 *
 * <p>Tiers: {@link #LIGHT} the rifle bolts, {@link #MEDIUM} the plasma gun and the tactical rifle, {@link #HEAVY} the
 * tachyon disruptor, the plasma launcher and the rocket launcher.
 */
public final class GunImpact {
    private GunImpact() {}

    public static final int LIGHT = 0, MEDIUM = 1, HEAVY = 2;
    /** Players this far from an impact get it (blocks). */
    public static final double RANGE = 64;

    /** The tier of a bolt of beam power {@code power} ({@link WeaponChargeFx#power}): 20–1,200 EU light, 3,000–12,000 medium. */
    public static int tier(float power) {
        return power < 0.66F ? LIGHT : power < 0.9F ? MEDIUM : HEAVY;
    }

    /** Hit-stop of the struck mob in ticks: 2 / 3 / 4, a kill 2 more (6 for a heavy kill). */
    public static int hold(int tier, boolean kill) {
        return 2 + tier + (kill ? 2 : 0);
    }

    /** Sends an impact on a mob ({@code kill} read after the damage). */
    public static void onEntity(Entity projectile, Vec3 at, int tier, int color, Entity victim) {
        boolean kill = victim instanceof LivingEntity l && l.isDeadOrDying();
        send(projectile, at, tier, color, victim.getId(), kill, -1, 0);
    }

    /** Sends an impact on a block. */
    public static void onBlock(Entity projectile, BlockHitResult hit, int tier, int color) {
        BlockState state = projectile.level().getBlockState(hit.getBlockPos());
        send(projectile, hit.getLocation(), tier, color, -1, false, hit.getDirection().get3DDataValue(), Block.getId(state));
    }

    /** 0.1.11.354 (bow modes): an impact with no projectile (a chain burst on {@code victim}), straight down. */
    public static void burst(ServerLevel level, @javax.annotation.Nullable Entity owner, Vec3 at, int tier, int color, @javax.annotation.Nullable Entity victim) {
        boolean kill = victim instanceof LivingEntity l && l.isDeadOrDying();
        broadcast(level, at, new Hit(at, new org.joml.Vector3f(0, -1, 0), tier, color & 0xFFFFFF, victim == null ? -1 : victim.getId(), kill,
            victim == null ? 1 : -1, 0, owner == null ? -1 : owner.getId()));
    }

    /** 0.1.11.354 (bow modes): an impact on the ground at {@code at} (the explosive arrow), debris of {@code ground}. */
    public static void burst(ServerLevel level, @javax.annotation.Nullable Entity owner, Vec3 at, int tier, int color,
                             @javax.annotation.Nullable Entity victim, BlockState ground) {
        broadcast(level, at, new Hit(at, new org.joml.Vector3f(0, -1, 0), tier, color & 0xFFFFFF, -1, false, 1, Block.getId(ground),
            owner == null ? -1 : owner.getId()));
    }

    private static void broadcast(ServerLevel level, Vec3 at, Hit hit) {
        for (ServerPlayer sp : level.players()) {
            if (sp.distanceToSqr(at) > RANGE * RANGE || sp.connection == null || !sp.connection.hasChannel(Hit.TYPE)) continue;
            PacketDistributor.sendToPlayer(sp, hit);
        }
    }

    private static void send(Entity projectile, Vec3 at, int tier, int color, int victim, boolean kill, int face, int block) {
        if (!(projectile.level() instanceof ServerLevel level)) return;
        Vec3 v = projectile.getDeltaMovement();
        Vec3 dir = v.lengthSqr() < 1.0E-8 ? new Vec3(0, 0, 1) : v.normalize();
        Entity owner = projectile instanceof Projectile p ? p.getOwner() : null;
        Hit hit = new Hit(at, dir.toVector3f(), tier, color & 0xFFFFFF, victim, kill, face, block, owner == null ? -1 : owner.getId());
        for (ServerPlayer sp : level.players()) {
            // a client without this mod (or a test's mock player) has no channel for it
            if (sp.distanceToSqr(at) > RANGE * RANGE || sp.connection == null || !sp.connection.hasChannel(Hit.TYPE)) continue;
            PacketDistributor.sendToPlayer(sp, hit);
        }
    }

    /**
     * Server to client: one impact. Position, bolt direction, tier, colour, struck entity (-1: a block), whether it died,
     * the block face hit (-1: a mob) and the block state id (debris), the shooter (-1: none).
     */
    public record Hit(Vec3 at, org.joml.Vector3f dir, int tier, int color, int victim, boolean kill, int face, int block, int shooter)
            implements CustomPacketPayload {
        public static final Type<Hit> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "gun_impact"));
        public static final StreamCodec<ByteBuf, Hit> CODEC = StreamCodec.of((b, p) -> {
            FriendlyByteBuf f = new FriendlyByteBuf(b);
            f.writeDouble(p.at.x); f.writeDouble(p.at.y); f.writeDouble(p.at.z);
            f.writeFloat(p.dir.x); f.writeFloat(p.dir.y); f.writeFloat(p.dir.z);
            f.writeByte(p.tier); f.writeInt(p.color); f.writeVarInt(p.victim + 1); f.writeBoolean(p.kill); f.writeByte(p.face);
            f.writeVarInt(p.block); f.writeVarInt(p.shooter + 1);
        }, b -> {
            FriendlyByteBuf f = new FriendlyByteBuf(b);
            Vec3 at = new Vec3(f.readDouble(), f.readDouble(), f.readDouble());
            org.joml.Vector3f dir = new org.joml.Vector3f(f.readFloat(), f.readFloat(), f.readFloat());
            if (!dir.isFinite() || dir.lengthSquared() < 1.0E-6F) dir.set(0, 0, 1);
            dir.normalize();
            int tier = Math.max(LIGHT, Math.min(HEAVY, f.readByte()));
            int color = f.readInt();
            int victim = f.readVarInt() - 1;
            boolean kill = f.readBoolean();
            int face = f.readByte();
            int block = f.readVarInt();
            int shooter = f.readVarInt() - 1;
            return new Hit(at, dir, tier, color, victim, kill, face < 0 || face > 5 ? -1 : face, block, shooter);
        });
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

        @Nullable public Direction direction() { return face < 0 ? null : Direction.from3DDataValue(face); }

        public static void handle(Hit hit, IPayloadContext context) {
            if (FMLEnvironment.dist != Dist.CLIENT) return;
            context.enqueueWork(() -> GunImpactClient.play(hit));
        }
    }
}
