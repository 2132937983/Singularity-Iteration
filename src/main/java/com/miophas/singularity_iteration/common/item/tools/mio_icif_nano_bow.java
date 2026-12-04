package com.miophas.singularity_iteration.common.item.tools;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

import com.miophas.singularity_iteration.core.api.item.IWeaponItem;
import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Predicate;

@SuppressWarnings("null")
public class mio_icif_nano_bow extends mio_icif_tool_elc implements IWeaponItem, com.miophas.singularity_iteration.core.api.item.IBallisticWeapon {
    /** 0.1.11.193 (T0, W-05): persistent-data flag of an arrow shot by a nano bow. */
    public static final String ARROW_TAG = "mio_icif_nano_arrow";
    /**
     * 0.1.11.193 (T0, W-05): a nano arrow still in flight is removed this many ticks (10 s) after it was shot; with the drag of
     * 0.99 a tick it has flown about 1,300 blocks by then (0.1.11.325: it said 3,000).
     */
    public static final int ARROW_FLIGHT_TICKS = 200;

    public static final int MAX_ENERGY = 500000;
    /** 0.1.11.197 (T4, D5): 500 EU a shot (it was 300; the item's per-use figure said 512). */
    public static final int ENERGY_PER_SHOT = 500;
    /**
     * 0.1.11.197 (T4, D5): base damage of a nano arrow. A full draw flies at 15 blocks a tick, so a hit deals 15 (about 20
     * as a critical); with the vanilla 2.0 it dealt 30 to 46 and outdid the tier-5 rifles.
     */
    public static final double ARROW_BASE_DAMAGE = 1.0D;
    public static final int TIER = 3;
    public static final float MAX_VELOCITY = 5.0F;

    // ---- 0.1.11.328 (bow audit, batch C)
    /** Ticks of draw to the full shot (the arrow speed is full at 5). */
    public static final int FULL_TICKS = 5;
    /** Ticks held past the full draw before the arrow is overcharged (1 s). */
    public static final int OVER_TICKS = 20;
    /** EU an energy arrow costs on top of the shot, when the player carries no arrow. */
    public static final int ENERGY_ARROW_EU = 1000;
    /** EU an overcharged shot costs on top. */
    public static final int OVER_EU = 1000;
    /** Base damage of an overcharged arrow (1.6 times), and the mobs it passes through. */
    public static final double OVER_DAMAGE = 1.6D;
    public static final byte OVER_PIERCE = 2;
    /** Persistent-data flags of a nano arrow (synced to clients by {@link NanoArrowMark}): overcharged. */
    public static final String OVER_TAG = "mio_icif_nano_over";

    /** True when {@code ticks} of draw overcharge the arrow. */
    public static boolean overcharged(int ticks) {
        return ticks >= FULL_TICKS + OVER_TICKS;
    }

    /** EU a shot costs: the shot, an energy arrow when no arrow is carried, the overcharge. */
    public static long shotCost(boolean energyArrow, boolean over) {
        return ENERGY_PER_SHOT + (energyArrow ? ENERGY_ARROW_EU : 0) + (over ? OVER_EU : 0);
    }

    public mio_icif_nano_bow(Properties properties) {
        super(properties, MAX_ENERGY, 0L, "nano_bow", standardChargeRate(TIER), ENERGY_PER_SHOT, TIER);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        // 0.1.11.325 (bow audit B-05): with no arrow or no energy the bow is not drawn at all (it drew in full and then did
        // nothing, silently): a dry click and a line on the action bar
        // 0.1.11.328 (the demo choice "both"): with no arrow it makes an energy arrow for 1,000 EU more
        boolean noArrow = findAmmo(player).isEmpty();
        if (!hasEnoughEnergy(stack, shotCost(noArrow, false))) {
            DryFire.refuse(level, player, Component.translatable("message.mio_icif.nano_bow." + (noArrow ? "no_energy_arrow" : "no_energy")));
            return InteractionResultHolder.fail(stack);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entityLiving, int timeLeft) {
        if (!(entityLiving instanceof Player player)) return;

        ItemStack arrowStack = findAmmo(player);
        boolean energyArrow = arrowStack.isEmpty();
        if (!hasEnoughEnergy(stack, shotCost(energyArrow, false))) return;

        int chargeTicks = this.getUseDuration(stack, entityLiving) - timeLeft;
        chargeTicks = net.neoforged.neoforge.event.EventHooks.onArrowLoose(stack, level, player, chargeTicks, !energyArrow);
        if (chargeTicks < 0) return;
        // overcharged only when it can be paid; else a plain full shot
        boolean over = overcharged(chargeTicks) && hasEnoughEnergy(stack, shotCost(energyArrow, true));

        // 使用METS原版的箭矢速度计算方法
        float arrowVelocity = getNanoArrowVelocity(chargeTicks);

        if ((double) arrowVelocity < 0.1) return;

        if (!level.isClientSide) {
            // 消耗能量
            consumeEnergy(stack, shotCost(energyArrow, over));
            // 0.1.11.328 (bow audit B-08): a critical only at the full draw (every shot was one)
            boolean crit = drawProgress(chargeTicks) >= 1.0F;
            if (energyArrow) {
                if (level instanceof ServerLevel serverlevel) {
                    NanoEnergyArrow arrow = new NanoEnergyArrow(com.miophas.singularity_iteration.common.entity.mio_icif_entities.NANO_ENERGY_ARROW.get(),
                        player, level, stack);
                    Projectile shot = prepare(arrow, crit, over);
                    this.shootProjectile(player, shot, 0, arrowVelocity * 3.0F, 1.0F, 0.0F, null);
                    serverlevel.addFreshEntity(shot);
                }
            } else {
                List<ItemStack> list = draw(stack, arrowStack, player);
                if (level instanceof ServerLevel serverlevel && !list.isEmpty()) {
                    this.shoot(serverlevel, player, player.getUsedItemHand(), stack, list, arrowVelocity * 3.0F, 1.0F, crit, null, over);
                }
            }

            // 0.1.11.195 (T2, W-06): the arrow is taken in useAmmo, as a vanilla bow takes it (Infinity and creative keep it)
        }

        level.playSound(
            null,
            player.getX(),
            player.getY(),
            player.getZ(),
            SoundEvents.ARROW_SHOOT,
            SoundSource.PLAYERS,
            1.0F,
            // 0.1.11.325 (B-07): by the draw, as a vanilla bow (it added the speed, up to 2.5, and always squeaked at 2.0)
            1.0F / (level.getRandom().nextFloat() * 0.4F + 1.2F) + drawProgress(chargeTicks) * 0.5F
        );
        // 0.1.11.328: the overcharged release, a rush of hard light under the twang
        if (over) level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TRIDENT_RIPTIDE_1, SoundSource.PLAYERS, 0.6F, 1.7F);
        player.awardStat(Stats.ITEM_USED.get(this));
    }

    /**
     * 0.1.11.328 (bow audit B-06, overcharge B): the draw is heard by everyone near (each sound once: {@code playSound} with
     * the player leaves the player out on the server and plays only for it on its client). The string stretches, a chime
     * rings at the full draw, held on the string crackles with sparks and rings again when the arrow is overcharged.
     */
    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
        if (!(entity instanceof Player player)) return;
        int ticks = getUseDuration(stack, entity) - remaining;
        double x = player.getX(), y = player.getEyeY() - 0.2, z = player.getZ();
        if (ticks == 1) level.playSound(player, x, y, z, SoundEvents.CROSSBOW_LOADING_START.value(), SoundSource.PLAYERS, 0.45F, 1.5F);
        if (ticks == FULL_TICKS) {
            level.playSound(player, x, y, z, SoundEvents.CROSSBOW_LOADING_MIDDLE.value(), SoundSource.PLAYERS, 0.5F, 1.7F);
            level.playSound(player, x, y, z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8F, 1.8F);
        }
        boolean enough = hasEnoughEnergy(stack, shotCost(findAmmo(player).isEmpty(), true));
        if (!enough) return;
        if (ticks > FULL_TICKS + 4 && ticks < FULL_TICKS + OVER_TICKS && ticks % 5 == 0)
            level.playSound(player, x, y, z, SoundEvents.AMETHYST_BLOCK_STEP, SoundSource.PLAYERS, 0.4F, 1.2F + 0.04F * (ticks - FULL_TICKS));
        if (ticks == FULL_TICKS + OVER_TICKS) {
            level.playSound(player, x, y, z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 1.5F);
            level.playSound(player, x, y, z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.35F, 2.0F);
        }
        if (overcharged(ticks)) {
            if (ticks % 6 == 0) level.playSound(player, x, y, z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.08F, 2.0F);
            if (level.isClientSide && level.random.nextInt(2) == 0) {
                var look = player.getLookAngle();
                var at = player.getEyePosition().add(look.scale(0.6)).add(0, -0.15, 0);
                level.addParticle(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, at.x + (level.random.nextDouble() - 0.5) * 0.5,
                    at.y + (level.random.nextDouble() - 0.5) * 0.5, at.z + (level.random.nextDouble() - 0.5) * 0.5, 0, 0, 0);
            }
        }
    }

    protected void shoot(
        ServerLevel level,
        LivingEntity shooter,
        InteractionHand hand,
        ItemStack weapon,
        List<ItemStack> projectileItems,
        float velocity,
        float inaccuracy,
        boolean isCrit,
        @Nullable LivingEntity target,
        boolean over
    ) {
        float f = 0.0F;
        float f1 = projectileItems.size() == 1 ? 0.0F : 2.0F * f / (float)(projectileItems.size() - 1);
        float f2 = (float)((projectileItems.size() - 1) % 2) * f1 / 2.0F;
        float f3 = 1.0F;

        for (int i = 0; i < projectileItems.size(); i++) {
            ItemStack itemstack = projectileItems.get(i);
            if (!itemstack.isEmpty()) {
                float f4 = f2 + f3 * (float)((i + 1) / 2) * f1;
                f3 = -f3;
                Projectile projectile = this.createProjectile(level, shooter, weapon, itemstack, isCrit, over);
                this.shootProjectile(shooter, projectile, i, velocity, inaccuracy, f4, target);
                level.addFreshEntity(projectile);
            }
        }
    }

    protected void shootProjectile(
        LivingEntity shooter, Projectile projectile, int index, float velocity, float inaccuracy, float angle, @Nullable LivingEntity target
    ) {
        // 使用shoot而不是shootFromRotation，避免添加射击者的移动速度导致箭矢轨道偏移
        float yaw = shooter.getYRot() + angle;
        float pitch = shooter.getXRot();
        float f = -net.minecraft.util.Mth.sin(yaw * 0.017453292F) * net.minecraft.util.Mth.cos(pitch * 0.017453292F);
        float f1 = -net.minecraft.util.Mth.sin(pitch * 0.017453292F);
        float f2 = net.minecraft.util.Mth.cos(yaw * 0.017453292F) * net.minecraft.util.Mth.cos(pitch * 0.017453292F);
        projectile.shoot((double)f, (double)f1, (double)f2, velocity, inaccuracy);
    }

    protected Projectile createProjectile(Level level, LivingEntity shooter, ItemStack weapon, ItemStack ammo, boolean isCrit, boolean over) {
        net.minecraft.world.entity.projectile.AbstractArrow abstractarrow = 
            ((net.minecraft.world.item.ArrowItem) ammo.getItem()).createArrow(level, ammo, shooter, weapon);
        return customArrow((net.minecraft.world.entity.projectile.AbstractArrow) prepare(abstractarrow, isCrit, over), ammo, weapon);
    }

    /** A nano arrow: no gravity, the base damage, the flags; overcharged it hits 1.6 times as hard and pierces 2 mobs. */
    static Projectile prepare(net.minecraft.world.entity.projectile.AbstractArrow arrow, boolean crit, boolean over) {
        arrow.setCritArrow(crit);
        arrow.setNoGravity(true);
        arrow.setBaseDamage(over ? ARROW_BASE_DAMAGE * OVER_DAMAGE : ARROW_BASE_DAMAGE);
        arrow.getPersistentData().putBoolean(ARROW_TAG, true);   // 0.1.11.193 (W-05): flight time limit
        if (over) {
            arrow.getPersistentData().putBoolean(OVER_TAG, true);
            arrow.setPierceLevel((byte) Math.max(arrow.getPierceLevel(), OVER_PIERCE));
        }
        return arrow;
    }

    protected static List<ItemStack> draw(ItemStack weapon, ItemStack ammo, LivingEntity shooter) {
        if (ammo.isEmpty()) {
            return List.of();
        } else {
            int i = 1;
            List<ItemStack> list = new java.util.ArrayList<>(i);
            ItemStack itemstack1 = ammo.copy();

            for (int j = 0; j < i; j++) {
                ItemStack itemstack = useAmmo(weapon, j == 0 ? ammo : itemstack1, shooter, j > 0);
                if (!itemstack.isEmpty()) {
                    list.add(itemstack);
                }
            }

            return list;
        }
    }

    /**
     * 0.1.11.195 (T2, W-06): vanilla {@code ProjectileWeaponItem.useAmmo}. Before, every arrow was marked intangible (it could
     * never be picked up) and one was taken anyway, and Infinity did nothing. Now an arrow that is taken can be picked up
     * again, and Infinity or creative shoots an arrow that is neither taken nor picked up.
     */
    protected static ItemStack useAmmo(ItemStack weapon, ItemStack ammo, LivingEntity shooter, boolean intangible) {
        int taken = !intangible && !shooter.hasInfiniteMaterials() && shooter.level() instanceof ServerLevel server
            ? net.minecraft.world.item.enchantment.EnchantmentHelper.processAmmoUse(server, weapon, ammo, 1) : 0;
        if (taken > ammo.getCount()) return ItemStack.EMPTY;
        if (taken == 0) {
            ItemStack free = ammo.copyWithCount(1);
            free.set(net.minecraft.core.component.DataComponents.INTANGIBLE_PROJECTILE, net.minecraft.util.Unit.INSTANCE);
            return free;
        }
        ItemStack shot = ammo.split(taken);
        if (ammo.isEmpty() && shooter instanceof Player player) player.getInventory().removeItem(ammo);
        return shot;
    }

    /** 0.1.11.195 (T2, D2): takes the bow enchantments (Power, Punch, Flame, Infinity) and Energy Saving. */
    @Override
    public boolean isEnchantable(ItemStack stack) {
        return true;
    }

    @Override
    public int getEnchantmentValue() {
        return 1;
    }

    public net.minecraft.world.entity.projectile.AbstractArrow customArrow(
        net.minecraft.world.entity.projectile.AbstractArrow arrow, ItemStack projectileStack, ItemStack weaponStack
    ) {
        return arrow;
    }

    /**
     * 使用METS原版的箭矢速度计算方法
     */
    public static float getNanoArrowVelocity(int charge) {
        float v = (float) charge;
        v = (v * v + v * 2.0F) / 5.0F;
        if (v > MAX_VELOCITY) {
            v = MAX_VELOCITY;
        }
        return v;
    }

    /**
     * Draw progress for the bow model, 0..1 (0.1.8.3): the arrow speed after {@code ticks} of draw
     * divided by the full speed. It reaches 1 at the tick the shot reaches full power (5 ticks; 4.8 of 5 at 4 ticks).
     */
    public static float drawProgress(int ticks) {
        return ticks <= 0 ? 0.0F : getNanoArrowVelocity(ticks) / MAX_VELOCITY;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 72000;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BOW;
    }

    public Predicate<ItemStack> getAllSupportedProjectiles() {
        return p -> p.is(net.minecraft.tags.ItemTags.ARROWS);
    }

    public int getDefaultProjectileRange() {
        return 15;
    }

    /**
     * 自定义查找箭矢的方法（模仿METS原版）
     * 因为继承的是mio_icif_tool_elc而不是ProjectileWeaponItem，所以player.getProjectile()无法工作
     */
    protected ItemStack findAmmo(Player player) {
        if (isArrow(player.getItemInHand(InteractionHand.OFF_HAND))) {
            return player.getItemInHand(InteractionHand.OFF_HAND);
        } else if (isArrow(player.getItemInHand(InteractionHand.MAIN_HAND))) {
            return player.getItemInHand(InteractionHand.MAIN_HAND);
        } else {
            for (int i = 0; i < player.getInventory().getContainerSize(); ++i) {
                ItemStack itemstack = player.getInventory().getItem(i);
                if (isArrow(itemstack)) {
                    return itemstack;
                }
            }
            return ItemStack.EMPTY;
        }
    }

    protected boolean isArrow(ItemStack stack) {
        return stack.is(ItemTags.ARROWS);
    }

    // ==================== IWeaponItem API ====================

    @Override
    public float getDamage() {
        return 6.0F;
    }

    @Override
    public float getRange() {
        return getDefaultProjectileRange();
    }

    @Override
    public long getEnergyPerShot() {
        return ENERGY_PER_SHOT;
    }

    @Override
    public boolean isRanged() {
        return true;
    }

    /**
     * 0.1.8.4: shot of an AI shooter (Wingman): a full-power arrow (no ammunition is used; the
     * arrow cannot be picked up), paid from the bow charge.
     */
    @Override
    public int fireFrom(ItemStack stack, LivingEntity shooter, net.minecraft.world.phys.Vec3 direction, boolean mainHand) {
        if (shooter.level().isClientSide || direction.lengthSqr() < 1.0E-6) return -1;
        if (!hasEnoughEnergy(stack, ENERGY_PER_SHOT) || !consumeEnergy(stack, ENERGY_PER_SHOT)) return -1;
        ItemStack ammo = new ItemStack(net.minecraft.world.item.Items.ARROW);
        net.minecraft.world.entity.projectile.AbstractArrow arrow =
            ((net.minecraft.world.item.ArrowItem) net.minecraft.world.item.Items.ARROW).createArrow(shooter.level(), ammo, shooter, stack);
        arrow.setCritArrow(true);
        arrow.setNoGravity(true);
        arrow.setBaseDamage(ARROW_BASE_DAMAGE);
        arrow.getPersistentData().putBoolean(ARROW_TAG, true);   // 0.1.11.193 (W-05): flight time limit
        arrow.pickup = net.minecraft.world.entity.projectile.AbstractArrow.Pickup.DISALLOWED;
        var d = direction.normalize();
        arrow.shoot(d.x, d.y, d.z, MAX_VELOCITY * 3.0F, 0.5F);
        shooter.level().addFreshEntity(arrow);
        shooter.level().playSound(null, shooter.getX(), shooter.getY(), shooter.getZ(), SoundEvents.ARROW_SHOOT, SoundSource.NEUTRAL,
            1.0F, 1.1F + shooter.getRandom().nextFloat() * 0.2F);
        return 12;
    }

    @Override
    public double projectileSpeed() { return MAX_VELOCITY * 3.0; }

    /** 0.1.8.0 ballistic calculator profile (see IBallisticWeapon). */
    @Override
    public com.miophas.singularity_iteration.core.api.item.BallisticProfile ballistics(ItemStack stack, net.minecraft.world.entity.LivingEntity shooter, int useTicks) {
        return com.miophas.singularity_iteration.core.api.item.BallisticProfile.straight("NANOBOW", getNanoArrowVelocity(Math.max(1, useTicks == 0 ? 72000 : useTicks)) * 3.0, 0.99, 0.6, useTicks > 0 && getNanoArrowVelocity(useTicks) >= getNanoArrowVelocity(72000) * 0.999F);
    }
}
