package com.miophas.singularity_iteration.common.item.tools;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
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
        super(properties.enchantable(1), MAX_ENERGY, 0L, "nano_bow", standardChargeRate(TIER), ENERGY_PER_SHOT, TIER);
    }

    /**
     * 0.1.11.354 (bow modes): EU the first arrow of {@code mode} needs, an energy arrow included when no arrow is carried: the
     * shot; rapid fire its first arrow; the frame its first step of three arrows.
     */
    public static long firstCost(NanoBowMode mode, boolean noArrow) {
        long arrow = noArrow ? ENERGY_ARROW_EU : 0;
        return switch (mode) {
            case NORMAL -> shotCost(noArrow, false);
            case FRAME -> 3L * mode.eu + arrow;
            default -> mode.eu + arrow;
        };
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        // 0.1.11.325 (bow audit B-05): with no arrow or no energy the bow is not drawn at all (it drew in full and then did
        // nothing, silently): a dry click and a line on the action bar
        // 0.1.11.328 (the demo choice "both"): with no arrow it makes an energy arrow for 1,000 EU more
        // 0.1.11.354: by the mode's first arrow
        boolean noArrow = findAmmo(player).isEmpty();
        if (!hasEnoughEnergy(stack, firstCost(NanoBowMode.of(stack), noArrow))) {
            DryFire.refuse(level, player, Component.translatable("message.siteration.nano_bow." + (noArrow ? "no_energy_arrow" : "no_energy")));
            return InteractionResult.FAIL;
        }
        player.startUsingItem(hand);
        return InteractionResult.CONSUME.heldItemTransformedTo(stack);
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entityLiving, int timeLeft) {
        if (!(entityLiving instanceof Player player)) return false;
        NanoBowMode mode = NanoBowMode.of(stack);
        int held = this.getUseDuration(stack, entityLiving) - timeLeft;
        // 0.1.11.354: rapid fire shoots while held; let go, a long burst vents its heat
        if (mode == NanoBowMode.RAPID) {
            rapidVent(level, player, held);
            return false;
        }

        ItemStack arrowStack = findAmmo(player);
        boolean energyArrow = arrowStack.isEmpty();

        int chargeTicks = net.neoforged.neoforge.event.EventHooks.onArrowLoose(stack, level, player, held, !energyArrow);
        if (chargeTicks < 0) return false;
        // 0.1.11.354: the chain, the sniper and the explosive shot need the full draw
        if (mode.needsFull() && chargeTicks < mode.fullTicks) {
            if (!level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("message.siteration.nano_bow.need_full"));
                level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.35F, 1.6F);
            }
            return false;
        }
        if (mode == NanoBowMode.FRAME) {
            releaseFrame(level, player, stack, arrowStack, chargeTicks);
            return true;
        }
        long cost = mode == NanoBowMode.NORMAL ? shotCost(energyArrow, false) : mode.eu + (energyArrow ? ENERGY_ARROW_EU : 0);
        if (!hasEnoughEnergy(stack, cost)) return false;
        // overcharged only when it can be paid; else a plain full shot
        boolean over = mode == NanoBowMode.NORMAL && overcharged(chargeTicks) && hasEnoughEnergy(stack, shotCost(energyArrow, true));

        // 使用METS原版的箭矢速度计算方法
        float arrowVelocity = getNanoArrowVelocity(chargeTicks);

        if ((double) arrowVelocity < 0.1) return false;
        float speed = arrowVelocity * 3.0F * (mode == NanoBowMode.SNIPER ? NanoBowMode.SNIPER_SPEED : 1F);
        float spread = mode == NanoBowMode.SNIPER ? 0F : 1F;

        if (!level.isClientSide()) {
            // 消耗能量
            consumeEnergy(stack, over ? shotCost(energyArrow, true) : cost);
            // 0.1.11.328 (bow audit B-08): a critical only at the full draw (every shot was one)
            boolean crit = drawProgress(chargeTicks) >= 1.0F;
            if (energyArrow) {
                if (level instanceof ServerLevel serverlevel) {
                    NanoEnergyArrow arrow = new NanoEnergyArrow(com.miophas.singularity_iteration.common.entity.mio_icif_entities.NANO_ENERGY_ARROW.get(),
                        player, level, stack);
                    Projectile shot = prepare(arrow, crit, over, mode);
                    this.shootProjectile(player, shot, 0, speed, spread, 0.0F, null);
                    serverlevel.addFreshEntity(shot);
                }
            } else {
                List<ItemStack> list = draw(stack, arrowStack, player);
                if (level instanceof ServerLevel serverlevel && !list.isEmpty()) {
                    this.shoot(serverlevel, player, player.getUsedItemHand(), stack, list, speed, spread, crit, null, over, mode);
                }
            }

            // 0.1.11.195 (T2, W-06): the arrow is taken in useAmmo, as a vanilla bow takes it (Infinity and creative keep it)
        }

        double x = player.getX(), y = player.getY(), z = player.getZ();
        level.playSound(
            null, x, y, z,
            SoundEvents.ARROW_SHOOT,
            SoundSource.PLAYERS,
            1.0F,
            // 0.1.11.325 (B-07): by the draw, as a vanilla bow (it added the speed, up to 2.5, and always squeaked at 2.0)
            1.0F / (level.getRandom().nextFloat() * 0.4F + 1.2F) + drawProgress(chargeTicks) * 0.5F
        );
        // 0.1.11.328: the overcharged release, a rush of hard light under the twang
        if (over) level.playSound(null, x, y, z, SoundEvents.TRIDENT_RIPTIDE_1, SoundSource.PLAYERS, 0.6F, 1.7F);
        // 0.1.11.354: each mode's release
        switch (mode) {
            case SNIPER -> {
                level.playSound(null, x, y, z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 1.2F, 0.55F);
                level.playSound(null, x, y, z, SoundEvents.TRIDENT_RIPTIDE_3, SoundSource.PLAYERS, 0.5F, 1.5F);
                if (level instanceof ServerLevel server) {
                    var at = player.getEyePosition().add(player.getLookAngle().scale(2.2));
                    server.sendParticles(net.minecraft.core.particles.ParticleTypes.SONIC_BOOM, at.x, at.y, at.z, 1, 0, 0, 0, 0);
                }
            }
            case CHAIN -> level.playSound(null, x, y, z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.7F, 1.8F);
            case EXPLOSIVE -> level.playSound(null, x, y, z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.6F, 1.3F);
            default -> { }
        }
        player.awardStat(Stats.ITEM_USED.get(this));
        return true;
    }

    /** 0.1.11.354: the frame's volley, the arrows loaded by the draw, one a tick (as many as the charge pays). */
    private void releaseFrame(Level level, Player player, ItemStack stack, ItemStack arrowStack, int ticks) {
        int loaded = NanoBowMode.frameArrows(ticks);
        if (loaded <= 0) return;
        boolean energyArrow = arrowStack.isEmpty();
        long extra = energyArrow ? ENERGY_ARROW_EU : 0;
        int n = (int) Math.min(loaded, Math.max(0, (getEnergy(stack) - extra) / NanoBowMode.FRAME.eu));
        if (n <= 0) return;
        if (level instanceof ServerLevel server) {
            consumeEnergy(stack, extra + (long) n * NanoBowMode.FRAME.eu);
            if (!energyArrow) useAmmo(stack, arrowStack, player, false);
            for (int i = 0; i < n; i++) {
                int slot = i;
                NanoBowEffects.later(server, i, () -> frameArrow(server, player, stack, slot));
            }
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.CROSSBOW_SHOOT, SoundSource.PLAYERS, 0.8F, 1.3F);
        }
        player.awardStat(Stats.ITEM_USED.get(this));
    }

    /**
     * 0.1.11.354: one arrow of the frame from its slot of the 3×3 frame (slot 0 top left, row by row), aimed at a point 24 blocks
     * out shifted as far as its slot, so the volley covers a patch the size of a few mobs.
     */
    static void frameArrow(ServerLevel level, Player player, ItemStack bow, int slot) {
        if (!player.isAlive() || player.level() != level) return;
        net.minecraft.world.phys.Vec3 look = player.getLookAngle();
        net.minecraft.world.phys.Vec3 right = look.cross(new net.minecraft.world.phys.Vec3(0, 1, 0));
        right = right.lengthSqr() < 1.0E-6 ? new net.minecraft.world.phys.Vec3(1, 0, 0) : right.normalize();
        net.minecraft.world.phys.Vec3 up = right.cross(look).normalize();
        int col = slot % 3 - 1, row = 1 - slot / 3;
        net.minecraft.world.phys.Vec3 eye = player.getEyePosition();
        net.minecraft.world.phys.Vec3 from = eye.add(0, -0.1, 0).add(right.scale(col * 0.35)).add(up.scale(row * 0.3));
        net.minecraft.world.phys.Vec3 aim = eye.add(look.scale(24)).add(right.scale(col * 1.4)).add(up.scale(row));
        net.minecraft.world.phys.Vec3 dir = aim.subtract(from).normalize();
        NanoEnergyArrow arrow = new NanoEnergyArrow(com.miophas.singularity_iteration.common.entity.mio_icif_entities.NANO_ENERGY_ARROW.get(),
            player, level, bow);
        prepare(arrow, false, false, NanoBowMode.FRAME);
        arrow.setPos(from.x, from.y, from.z);
        arrow.shoot(dir.x, dir.y, dir.z, MAX_VELOCITY * 3.0F, 0.6F);
        level.addFreshEntity(arrow);
        level.playSound(null, from.x, from.y, from.z, SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 0.55F, 1.5F + slot * 0.06F);
    }

    /** 0.1.11.354: rapid fire, one arrow of hard light (an arrow from the quiver every tenth shot, or 1,000 EU more). */
    void rapidShot(ServerLevel level, Player player, ItemStack stack, int ticks) {
        int number = NanoBowMode.rapidShots(ticks);
        boolean takeArrow = (number - 1) % NanoBowMode.RAPID_ARROW_EVERY == 0;
        ItemStack ammo = takeArrow ? findAmmo(player) : ItemStack.EMPTY;
        long cost = NanoBowMode.RAPID.eu + (takeArrow && ammo.isEmpty() ? ENERGY_ARROW_EU : 0);
        if (!hasEnoughEnergy(stack, cost)) {
            player.stopUsingItem();
            DryFire.refuse(level, player, Component.translatable("message.siteration.nano_bow.no_energy"));
            return;
        }
        consumeEnergy(stack, cost);
        if (!ammo.isEmpty()) useAmmo(stack, ammo, player, false);
        NanoEnergyArrow arrow = new NanoEnergyArrow(com.miophas.singularity_iteration.common.entity.mio_icif_entities.NANO_ENERGY_ARROW.get(),
            player, level, stack);
        prepare(arrow, false, false, NanoBowMode.RAPID);
        shootProjectile(player, arrow, 0, MAX_VELOCITY * 3.0F, 1.5F, 0F, null);
        level.addFreshEntity(arrow);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 0.5F,
            1.7F + level.getRandom().nextFloat() * 0.2F);
    }

    /** 0.1.11.354: after a burst of over 1.5 s the rapid bow vents a puff of steam. */
    static void rapidVent(Level level, Player player, int held) {
        if (held <= 30 || !(level instanceof ServerLevel server)) return;
        var at = player.getEyePosition().add(player.getLookAngle().scale(0.8)).add(0, -0.3, 0);
        server.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD, at.x, at.y, at.z, 10, 0.12, 0.1, 0.12, 0.03);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.45F, 1.6F);
    }

    /**
     * 0.1.11.328 (bow audit B-06, overcharge B): the draw is heard by everyone near (each sound once: {@code playSound} with
     * the player leaves the player out on the server and plays only for it on its client). The string stretches, a chime
     * rings at the full draw, held on the string crackles with sparks and rings again when the arrow is overcharged.
     * 0.1.11.354 (bow modes): each third of a mode's draw clicks; the frame slots its arrows, the sniper locks, the explosive
     * core beeps faster; rapid fire shoots from here. Motes of light gather where the arrow head is.
     */
    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
        if (!(entity instanceof Player player)) return;
        int ticks = getUseDuration(stack, entity) - remaining;
        NanoBowMode mode = NanoBowMode.of(stack);
        double x = player.getX(), y = player.getEyeY() - 0.2, z = player.getZ();
        if (mode == NanoBowMode.RAPID) {
            if (ticks == 1) level.playSound(player, x, y, z, SoundEvents.CROSSBOW_QUICK_CHARGE_1.value(), SoundSource.PLAYERS, 0.5F, 1.6F);
            if (level instanceof ServerLevel server && NanoBowMode.rapidFiresAt(ticks)) rapidShot(server, player, stack, ticks);
            return;
        }
        if (ticks == 1) level.playSound(player, x, y, z, SoundEvents.CROSSBOW_LOADING_START.value(), SoundSource.PLAYERS, 0.45F, 1.5F);
        int step = mode.step(ticks);
        if (step > 0 && step != mode.step(ticks - 1)) {
            level.playSound(player, x, y, z, SoundEvents.CROSSBOW_LOADING_MIDDLE.value(), SoundSource.PLAYERS, 0.5F, 1.3F + 0.15F * step);
            if (mode == NanoBowMode.FRAME)
                level.playSound(player, x, y, z, SoundEvents.AMETHYST_CLUSTER_PLACE, SoundSource.PLAYERS, 0.7F, 1.3F + 0.2F * step);
            if (step == 3) {
                level.playSound(player, x, y, z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8F, 1.8F);
                if (mode == NanoBowMode.SNIPER) level.playSound(player, x, y, z, SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.35F, 2.0F);
            }
        }
        if (mode == NanoBowMode.EXPLOSIVE) {
            int gap = Math.max(2, 8 - ticks / 3);
            if (ticks % gap == 0)
                level.playSound(player, x, y, z, SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.3F, Math.min(2.0F, 1.4F + ticks * 0.02F));
        }
        if (level.isClientSide() && ticks % 2 == 0 && step > 0) gather(level, player, mode, step);
        if (mode != NanoBowMode.NORMAL) return;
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
            if (level.isClientSide() && level.getRandom().nextInt(2) == 0) {
                var look = player.getLookAngle();
                var at = player.getEyePosition().add(look.scale(0.6)).add(0, -0.15, 0);
                level.addParticle(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, at.x + (level.getRandom().nextDouble() - 0.5) * 0.5,
                    at.y + (level.getRandom().nextDouble() - 0.5) * 0.5, at.z + (level.getRandom().nextDouble() - 0.5) * 0.5, 0, 0, 0);
            }
        }
    }

    /** 0.1.11.354: motes drawn in to the arrow head while the bow is drawn, more each step (client). */
    private static void gather(Level level, Player player, NanoBowMode mode, int step) {
        var look = player.getLookAngle();
        var at = player.getEyePosition().add(look.scale(1.1)).add(0, -0.18, 0);
        var particle = switch (mode) {
            case CHAIN -> net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK;
            case EXPLOSIVE -> net.minecraft.core.particles.ParticleTypes.SMALL_FLAME;
            default -> net.minecraft.core.particles.ParticleTypes.END_ROD;
        };
        for (int i = 0; i < step; i++) {
            double ox = level.getRandom().nextGaussian(), oy = level.getRandom().nextGaussian(), oz = level.getRandom().nextGaussian();
            double len = Math.sqrt(ox * ox + oy * oy + oz * oz);
            if (len < 1.0E-3) continue;
            double r = 0.45 + 0.1 * step;
            ox = ox / len * r; oy = oy / len * r; oz = oz / len * r;
            level.addParticle(particle, at.x + ox, at.y + oy, at.z + oz, -ox * 0.12, -oy * 0.12, -oz * 0.12);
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
        boolean over,
        NanoBowMode mode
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
                Projectile projectile = this.createProjectile(level, shooter, weapon, itemstack, isCrit, over, mode);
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

    protected Projectile createProjectile(Level level, LivingEntity shooter, ItemStack weapon, ItemStack ammo, boolean isCrit, boolean over,
                                          NanoBowMode mode) {
        net.minecraft.world.entity.projectile.arrow.AbstractArrow abstractarrow = 
            ((net.minecraft.world.item.ArrowItem) ammo.getItem()).createArrow(level, ammo, shooter, weapon);
        return customArrow((net.minecraft.world.entity.projectile.arrow.AbstractArrow) prepare(abstractarrow, isCrit, over, mode), ammo, weapon);
    }

    /**
     * A nano arrow: no gravity, the base damage, the flags; overcharged it hits 1.6 times as hard and pierces 2 mobs.
     * 0.1.11.354: the mode sets the base damage and is kept on the arrow; rapid and frame arrows are no criticals; the
     * sniper's pierces 5.
     */
    static Projectile prepare(net.minecraft.world.entity.projectile.arrow.AbstractArrow arrow, boolean crit, boolean over, NanoBowMode mode) {
        arrow.setCritArrow(crit && !mode.lightVolley());
        arrow.setNoGravity(true);
        arrow.setBaseDamage(ARROW_BASE_DAMAGE * mode.damage * (over ? OVER_DAMAGE : 1.0D));
        arrow.getPersistentData().putBoolean(ARROW_TAG, true);   // 0.1.11.193 (W-05): flight time limit
        arrow.getPersistentData().putByte(NanoBowMode.ARROW_TAG, (byte) mode.ordinal());
        if (over) {
            arrow.getPersistentData().putBoolean(OVER_TAG, true);
            arrow.setPierceLevel((byte) Math.max(arrow.getPierceLevel(), OVER_PIERCE));
        }
        if (mode == NanoBowMode.SNIPER) arrow.setPierceLevel((byte) Math.max(arrow.getPierceLevel(), NanoBowMode.SNIPER_PIERCE));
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

    /** 0.1.11.354: the mode on the tooltip, in its colour. */
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay tooltipDisplay,
                                java.util.function.Consumer<net.minecraft.network.chat.Component> tooltipOutput, net.minecraft.world.item.TooltipFlag flag) {
        java.util.List<net.minecraft.network.chat.Component> tooltip = new java.util.ArrayList<>();
        super.appendHoverText(stack, context, tooltipDisplay, tooltipOutput, flag);
        NanoBowMode mode = NanoBowMode.of(stack);
        tooltip.add(Component.translatable("tooltip.siteration.nano_bow.mode", Component.translatable(mode.key())
            .withStyle(st -> st.withColor(mode.color))).withStyle(net.minecraft.ChatFormatting.GRAY));
        tooltip.forEach(tooltipOutput);
    }

    /** 0.1.11.195 (T2, D2): takes the bow enchantments (Power, Punch, Flame, Infinity) and Energy Saving. */
    public net.minecraft.world.entity.projectile.arrow.AbstractArrow customArrow(
        net.minecraft.world.entity.projectile.arrow.AbstractArrow arrow, ItemStack projectileStack, ItemStack weaponStack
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
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.BOW;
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
        if (shooter.level().isClientSide() || direction.lengthSqr() < 1.0E-6) return -1;
        if (!hasEnoughEnergy(stack, ENERGY_PER_SHOT) || !consumeEnergy(stack, ENERGY_PER_SHOT)) return -1;
        ItemStack ammo = new ItemStack(net.minecraft.world.item.Items.ARROW);
        net.minecraft.world.entity.projectile.arrow.AbstractArrow arrow =
            ((net.minecraft.world.item.ArrowItem) net.minecraft.world.item.Items.ARROW).createArrow(shooter.level(), ammo, shooter, stack);
        arrow.setCritArrow(true);
        arrow.setNoGravity(true);
        arrow.setBaseDamage(ARROW_BASE_DAMAGE);
        arrow.getPersistentData().putBoolean(ARROW_TAG, true);   // 0.1.11.193 (W-05): flight time limit
        arrow.pickup = net.minecraft.world.entity.projectile.arrow.AbstractArrow.Pickup.DISALLOWED;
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
