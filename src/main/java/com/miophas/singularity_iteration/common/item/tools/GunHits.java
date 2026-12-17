// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.item.tools;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import com.miophas.singularity_iteration.common.client.render.HitMarkerOverlay;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;

/**
 * 0.1.11.326 (gun audit G-11, bow audit B-11): what a player's shot does when it lands.
 *
 * <ul>
 *   <li>The shooter gets a hit marker at the crosshair and a short ping; a kill a larger red one and a deeper cue
 *   ({@link Marker}). Only shots of this mod's guns and of the Nano Bow, only a player's (a Wingman's hits show nothing).</li>
 *   <li>Power on the Nano Bow: vanilla adds 0.5 + 0.5 per level to the arrow's base damage of 1 before the speed multiplies
 *   it, so Power V made a shot 4.5 times as strong. A nano arrow now gains 10 % a level.</li>
 * </ul>
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID)
public final class GunHits {
    private GunHits() {}

    /** Share of damage a level of Power adds to a nano arrow. */
    public static final float POWER_PER_LEVEL = 0.1F;

    /** True for a projectile of this mod's guns or a nano bow arrow. */
    public static boolean ours(Entity direct) {
        return direct instanceof mio_icif_energy_bullet || direct instanceof mio_icif_laser_bullet || direct instanceof mio_icif_plasma_bullet
            || direct instanceof mio_icif_rocket_entity || direct instanceof IndependentElectricProjectile
            || direct instanceof AbstractArrow arrow && arrow.getPersistentData().getBoolean(mio_icif_nano_bow.ARROW_TAG);
    }

    /** The factor a nano arrow's damage takes with Power {@code level}: from vanilla's (1 + 0.5 + 0.5 L) to 1 + 0.1 L. */
    public static float powerScale(int level) {
        if (level <= 0) return 1F;
        float base = (float) mio_icif_nano_bow.ARROW_BASE_DAMAGE;
        return base * (1F + POWER_PER_LEVEL * level) / (base + 0.5F + 0.5F * level);
    }

    @SubscribeEvent
    public static void incoming(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getDirectEntity() instanceof AbstractArrow arrow) || !arrow.getPersistentData().getBoolean(mio_icif_nano_bow.ARROW_TAG))
            return;
        ItemStack bow = arrow.getWeaponItem();
        if (bow == null || bow.isEmpty()) return;
        int power = arrow.level().registryAccess().registry(Registries.ENCHANTMENT)
            .flatMap(r -> r.getHolder(Enchantments.POWER)).map(h -> EnchantmentHelper.getItemEnchantmentLevel(h, bow)).orElse(0);
        if (power > 0) event.setAmount(event.getAmount() * powerScale(power));
    }

    @SubscribeEvent
    public static void dealt(LivingDamageEvent.Post event) {
        Entity direct = event.getSource().getDirectEntity();
        if (!ours(direct) || !(((Projectile) direct).getOwner() instanceof ServerPlayer shooter)) return;
        LivingEntity victim = event.getEntity();
        // a client without this mod (or a test's mock player) has no channel for the marker
        if (victim == shooter || event.getNewDamage() <= 0 || shooter.connection == null || !shooter.connection.hasChannel(Marker.TYPE)) return;
        PacketDistributor.sendToPlayer(shooter, new Marker(victim.isDeadOrDying()));
    }

    /** Server to the shooter: a shot of its landed; {@code kill} when the target died of it. */
    public record Marker(boolean kill) implements CustomPacketPayload {
        public static final Type<Marker> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "gun_hit_marker"));
        public static final StreamCodec<ByteBuf, Marker> CODEC = ByteBufCodecs.BOOL.map(Marker::new, Marker::kill);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

        public static void handle(Marker marker, IPayloadContext context) {
            if (FMLEnvironment.dist != Dist.CLIENT) return;
            context.enqueueWork(() -> HitMarkerOverlay.hit(marker.kill()));
        }
    }
}
