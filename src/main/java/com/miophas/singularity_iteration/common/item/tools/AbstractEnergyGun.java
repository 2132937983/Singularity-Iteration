// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.item.tools;

import com.miophas.singularity_iteration.core.api.item.BallisticProfile;
import com.miophas.singularity_iteration.core.api.item.IBallisticWeapon;
import com.miophas.singularity_iteration.core.api.item.IWeaponItem;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The energy-bolt guns (electric rifle, advanced rifle, tactical laser rifle, electric plasma gun, tachyon disruptor),
 * 0.1.11.197 (tool overhaul T4). They were five copies of the same use / fireFrom / ballistics code with other
 * constants. A gun now declares a {@link Spec}; a player's shot and an AI shooter's shot (Wingman) build the same bolt.
 */
public abstract class AbstractEnergyGun extends mio_icif_tool_elc implements IWeaponItem, IBallisticWeapon {

    /**
     * @param name     the gun's id stem (message and tooltip keys {@code message.siteration.<name>.no_energy}, {@code tooltip.siteration.<name>.damage})
     * @param profile  label of the ballistic calculator
     * @param color    beam and charge-flash colour
     * @param damage   damage of a bolt
     * @param speed    bolt speed (blocks a tick)
     * @param maxLife  ticks before the bolt fades
     * @param cooldown ticks between shots
     */
    public record Spec(String name, String profile, int color, float damage, float speed, int maxLife, int cooldown,
                       Supplier<SoundEvent> sound, float volume, float pitch) {}

    private final Spec spec;

    protected AbstractEnergyGun(Properties properties, long maxEnergy, long chargeRate, int tier, long energyPerShot, Spec spec) {
        super(properties, maxEnergy, 0L, spec.name(), chargeRate, energyPerShot, tier);
        this.spec = spec;
    }

    public Spec spec() {
        return spec;
    }

    /** The bolt entity type, set at registration. */
    protected abstract EntityType<mio_icif_energy_bullet> bulletType();

    /** Damage of one bolt from {@code stack} (the tachyon disruptor's tuning changes it). */
    public float damage(ItemStack stack) {
        return spec.damage();
    }

    /** EU a shot takes before Energy Saving (the tachyon disruptor's tuning changes it). */
    public long shotCost(ItemStack stack) {
        return getEnergyPerUse();
    }

    /** What a gun adds to its bolt (area, explosion, piercing). */
    protected void configure(mio_icif_energy_bullet bullet, ItemStack stack) {}

    /** The volume and pitch {@code {volume, pitch}} of a player's shot; the tachyon disruptor makes a heavier shot louder. */
    protected float[] shotSound(ItemStack stack, long cost) { return new float[]{spec.volume(), spec.pitch()}; }

    /**
     * 0.1.11.326: how a player's trigger fires this gun ({@link GunTrigger}); by default one bolt a call at the gun's
     * cooldown, as before. An AI shooter keeps {@link #fireFrom} with the gun's own numbers.
     */
    public GunTrigger trigger() { return GunTrigger.repeat(spec.cooldown()); }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        GunTrigger t = trigger();
        long cost = boltCost(stack, t);
        if (!hasEnoughEnergy(stack, cost)) {
            // 0.1.11.197 (W-18): on the action bar; holding use filled the chat
            // 0.1.11.325 (G-12): and a dry click
            DryFire.refuse(level, player, Component.translatable("message.siteration." + spec.name() + ".no_energy"));
            return InteractionResult.FAIL;
        }
        if (bulletType() == null) return InteractionResult.FAIL;
        long now = level.getGameTime();
        if (t.kind() == GunTrigger.Kind.SPOOL) {
            // 0.1.11.326 (G-13): the gun spools (sparks drawn into the muzzle, a rising whine), then fires by itself
            WeaponChargeFx.spool(level, player, hand, shotCost(stack), spec.color());
            GunTrigger.schedule(player, hand, stack, now + GunTrigger.SPOOL_TICKS, 1, 0, true);
        } else {
            if (!fireBolt(level, player, hand, stack, t, false)) return InteractionResult.FAIL;
            if (t.roundsPerPress() > 1) GunTrigger.schedule(player, hand, stack, now + t.gap(), t.roundsPerPress() - 1, t.gap(), false);
        }
        player.getCooldowns().addCooldown(stack, t.cooldown());
        // 0.1.11.325 (G-08): no arm swing on either side (the client swung, the server did not: the others saw no swing)
        return InteractionResult.CONSUME.heldItemTransformedTo(stack);
    }

    /** 0.1.11.326: the later rounds of a press (the burst, the second bolt of the automatic, the spooled shot). */
    @Override
    public void inventoryTick(ItemStack stack, net.minecraft.server.level.ServerLevel level, net.minecraft.world.entity.Entity entity, net.minecraft.world.entity.EquipmentSlot equipmentSlot) {
        super.inventoryTick(stack, level, entity, equipmentSlot);
        if (!(entity instanceof Player player)) return;
        GunTrigger.Pending due = GunTrigger.due(player, stack);
        if (due == null) return;
        GunTrigger t = trigger();
        if (!hasEnoughEnergy(stack, boltCost(stack, t))) {
            GunTrigger.cancel(player);
            DryFire.refuse(level, player, Component.translatable("message.siteration." + spec.name() + ".no_energy"));
            return;
        }
        fireBolt(level, player, due.hand(), stack, t, due.spooled());
    }

    /** EU of one player bolt: the gun's shot cost times the trigger's share. */
    public long boltCost(ItemStack stack, GunTrigger t) { return Math.max(1L, Math.round(shotCost(stack) * (double) t.share())); }

    /** Damage of one player bolt: the gun's damage times the trigger's share. */
    public float boltDamage(ItemStack stack, GunTrigger t) { return damage(stack) * t.share(); }

    /**
     * One player bolt, on both sides: on the server it pays and flies; on the shooter's client the flash, the kick and the
     * sound play at once (0.1.11.325, G-03). False: it could not be paid.
     */
    private boolean fireBolt(Level level, Player player, InteractionHand hand, ItemStack stack, GunTrigger t, boolean spooled) {
        long cost = boltCost(stack, t);
        if (!level.isClientSide()) {
            if (!consumeEnergy(stack, cost)) return false;
            mio_icif_energy_bullet bullet = new mio_icif_energy_bullet(bulletType(), player, level);
            bullet.setBeam(spec.color(), cost);   // 0.1.11.325 (G-14): a tuned shot looks as heavy as it is
            bullet.setDamage(boltDamage(stack, t));
            bullet.setMaxLife(spec.maxLife());
            bullet.setIgnoreHurtTime(t.ignoreHurtTime());
            configure(bullet, stack);
            // 0.1.11.325 (G-05): straight along the view; shootFromRotation added the shooter's motion (off the crosshair in flight)
            Vec3 look = player.getLookAngle();
            bullet.shoot(look.x, look.y, look.z, spec.speed(), 0.0F);
            level.addFreshEntity(bullet);
        }
        float[] sound = shotSound(stack, cost);
        WeaponChargeFx.shot(level, player, hand, cost, spec.color(), spec.sound().get(), sound[0], sound[1], spooled);
        return true;
    }

    /** An AI shooter's shot (Wingman): the same bolt as {@link #use}. */
    @Override
    public int fireFrom(ItemStack stack, LivingEntity shooter, Vec3 direction, boolean mainHand) {
        return MobWeaponFire.energyBolt(this, stack, shooter, direction, mainHand, bulletType(), shotCost(stack), spec.color(),
            damage(stack), spec.maxLife(), spec.speed(), bullet -> configure(bullet, stack), spec.sound().get(), spec.volume(),
            spec.pitch(), spec.cooldown());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay tooltipDisplay,
                                java.util.function.Consumer<net.minecraft.network.chat.Component> tooltipOutput, TooltipFlag flag) {
        java.util.List<net.minecraft.network.chat.Component> tooltip = new java.util.ArrayList<>();
        super.appendHoverText(stack, context, tooltipDisplay, tooltipOutput, flag);
        float bolt = boltDamage(stack, trigger());
        tooltip.add(Component.translatable("tooltip.siteration." + spec.name() + ".damage", bolt == Math.round(bolt) ? String.format("%.0f", bolt) : String.format("%.1f", bolt)));
        tooltip.forEach(tooltipOutput);
    }

    /**
     * 0.1.11.197 (T4, W-08): melee attributes of a gun that hits in close quarters: a sword's attack speed (1.6 a second)
     * and {@code damage} added while a hit can be paid. The bonus used to be a hidden constant that needed no energy.
     */
    protected static net.minecraft.world.item.component.ItemAttributeModifiers meleeAttributes(double damage) {
        var builder = net.minecraft.world.item.component.ItemAttributeModifiers.builder()
            .add(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED,
                new net.minecraft.world.entity.ai.attributes.AttributeModifier(BASE_ATTACK_SPEED_ID, -2.4,
                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE),
                net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND);
        if (damage > 0) {
            builder.add(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE,
                new net.minecraft.world.entity.ai.attributes.AttributeModifier(BASE_ATTACK_DAMAGE_ID, damage,
                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE),
                net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND);
        }
        return builder.build();
    }

    @Override
    public float getDamage() {
        return spec.damage();
    }

    /** The range an AI shooter engages at (a second of bolt flight), not the bolt's full reach. */
    @Override
    public float getRange() {
        return spec.speed() * 20;
    }

    @Override
    public long getEnergyPerShot() {
        return getEnergyPerUse();
    }

    @Override
    public boolean isRanged() {
        return true;
    }

    @Override
    public BallisticProfile ballistics(ItemStack stack, LivingEntity shooter, int useTicks) {
        return BallisticProfile.straight(spec.profile(), spec.speed(), 0.99, 0.8, canShoot(stack));
    }

    @Override
    public double projectileSpeed() {
        return spec.speed();
    }
}
