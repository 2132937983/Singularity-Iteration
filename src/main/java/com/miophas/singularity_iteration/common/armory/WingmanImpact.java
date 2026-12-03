// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.302 (Wingman combat batch 1, the feel): what a Wingman's blows tell the clients near it. A melee blow that lands
 * holds the Wingman and its target still for a moment (the hit-stop, {@link WingmanStrikes#hitStop}) and flashes where it
 * hit; a shot that hits (an arrow, a trident, a gun's bolt fired by a Wingman) flashes a spark and gives the owner a small
 * hit tone; a kill, by any weapon, flashes a burst on the body, gives the owner the kill tone and counts on the squad HUD.
 *
 * <p>The packet goes to the players tracking the Wingman; the client ({@code WingmanImpactFx}) draws and plays it.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID)
public final class WingmanImpact {
    private WingmanImpact() {}

    /** The kinds of impact. */
    public static final byte STRIKE = 0, HEAVY = 1, SLAM = 2, SHOT = 3, KILL = 4;

    /** Lines of the kill callout of one Wingman closer than this (ticks) are one line (a slam that kills three). */
    public static final int KILL_LINE_GAP = 20;

    public record Packet(int wingman, int victim, byte kind, byte stop, float x, float y, float z) implements CustomPacketPayload {
        public static final Type<Packet> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "wingman_impact"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Packet> CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeVarInt(p.wingman);
                b.writeVarInt(p.victim + 1);
                b.writeByte(p.kind);
                b.writeByte(p.stop);
                b.writeFloat(p.x);
                b.writeFloat(p.y);
                b.writeFloat(p.z);
            },
            b -> new Packet(b.readVarInt(), b.readVarInt() - 1, b.readByte(), b.readByte(), b.readFloat(), b.readFloat(), b.readFloat()));

        public Vec3 at() { return new Vec3(x, y, z); }

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Set on the client by {@code WingmanImpactFx}. */
    public static volatile Consumer<Packet> HOOK;

    public static void register(PayloadRegistrar registrar) {
        registrar.playToClient(Packet.TYPE, Packet.CODEC, (p, c) -> {
            if (FMLEnvironment.dist != Dist.CLIENT) return;
            c.enqueueWork(() -> {
                Consumer<Packet> hook = HOOK;
                if (hook != null) hook.accept(p);
            });
        });
    }

    /** The point a blow on {@code victim} shows: a little above its middle. */
    public static Vec3 hitPoint(Entity victim) { return victim.position().add(0, victim.getBbHeight() * 0.6, 0); }

    /**
     * The point a blow from {@code from} shows on {@code victim}: on the side of its body facing the blow, a little outside it
     * (a flash inside the body is hidden by the model).
     */
    public static Vec3 hitPoint(Entity victim, Vec3 from) {
        Vec3 mid = hitPoint(victim), d = from.subtract(mid).multiply(1, 0, 1);
        if (d.lengthSqr() < 1.0E-6) return mid;
        return mid.add(d.normalize().scale(victim.getBbWidth() * 0.5 + 0.15));
    }

    /** Sends an impact of {@code w} on {@code victim} to the players tracking the Wingman. */
    public static void send(WingmanEntity w, @Nullable Entity victim, byte kind, int stop, Vec3 at) {
        if (w.level().isClientSide) return;
        PacketDistributor.sendToPlayersTrackingEntity(w, new Packet(w.getId(), victim == null ? -1 : victim.getId(), kind,
            (byte) Math.max(0, Math.min(WingmanStrikes.MAX_STOP, stop)), (float) at.x, (float) at.y, (float) at.z));
    }

    /** The impact kind of a melee strike. */
    public static byte kindOf(WingmanStrikes.Action a) {
        return a == WingmanStrikes.Action.SLAM_IMPACT ? SLAM : a == WingmanStrikes.Action.HEAVY ? HEAVY : STRIKE;
    }

    /** The Wingman behind a damage source, or null. */
    @Nullable
    static WingmanEntity wingmanOf(@Nullable Entity e) { return e instanceof WingmanEntity w ? w : null; }

    /** A shot of a Wingman that hit (the direct entity is not the Wingman itself): the spark and the owner's hit tone. */
    @SubscribeEvent
    static void onDamage(LivingDamageEvent.Post event) {
        if (event.getNewDamage() <= 0) return;
        WingmanEntity w = wingmanOf(event.getSource().getEntity());
        Entity direct = event.getSource().getDirectEntity();
        if (w == null || direct == null || direct == w) return;
        LivingEntity victim = event.getEntity();
        send(w, victim, SHOT, 0, hitPoint(victim, direct.position().subtract(direct.getDeltaMovement().scale(4))));
    }

    /** A kill by a Wingman, by any weapon: counted, called and shown. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDeath(LivingDeathEvent event) {
        if (event.isCanceled()) return;
        WingmanEntity w = wingmanOf(event.getSource().getEntity());
        if (w == null || w.level().isClientSide) return;
        LivingEntity victim = event.getEntity();
        w.countKill(victim);
        send(w, victim, KILL, 0, hitPoint(victim, w.position()));
    }
}
