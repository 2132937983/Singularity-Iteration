// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.item.tools;

import com.miophas.singularity_iteration.common.Singularity_Iteration_Config;
import com.miophas.singularity_iteration.core.api.tool.ToggleableElectricTool;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Ten SI-declared modes with independent, explicit candidate tuning. */
@SuppressWarnings("deprecation")
public class mio_icif_laser_miner extends mio_icif_tool_elc implements com.miophas.singularity_iteration.core.api.tool.IToolModeProvider,
        com.miophas.singularity_iteration.core.api.item.IWeaponItem {
    public static final long LASER_MAX_ENERGY = 300_000;
    public static EntityType<mio_icif_laser_bullet> LASER_BULLET_ENTITY;
    private static final String MODE_KEY = "ScexLaserMode";

    // Mode names come from admitted SI resources; numeric parity still requires gameplay observation.
    public enum Mode {
        MINING("mining", 1_250, 8, 64, 8, 0),
        LOW_FOCUS("low_focus", 100, 1, 16, 2, 0),
        LONG_RANGE("long_range", 5_000, 16, 128, 12, 0),
        HORIZONTAL("horizontal", 3_000, 8, 64, 8, 0),
        COMBAT("combat", 10_000, 0, 64, 20, 0),
        SUPER_HEAT("super_heat", 2_500, 8, 64, 8, 0),
        SCATTER("scatter", 10_000, 3, 32, 4, 0),
        EXPLOSIVE("explosive", 5_000, 0, 64, 8, 2),
        THREE_BY_THREE("3x3", 10_000, 1, 64, 4, 0),
        // 0.1.10.36: 32767 (Short.MAX_VALUE) for a direct hit; LaserUltraBlastDamage gives it to everything in the blast radius
        NUCLEAR_EXPLOSIVE("nuclear_explosive", 100_000, 0, 64, LaserUltraBlastDamage.DAMAGE, 18.566355F);

        final String translation;
        final long cost;
        final int blocks;
        final double range;
        final float damage;
        final float explosion;
        Mode(String translation, long cost, int blocks, double range, float damage, float explosion) {
            this.translation = translation; this.cost = cost; this.blocks = blocks;
            this.range = range; this.damage = damage; this.explosion = explosion;
        }
        public static Mode byIndex(int index) {
            return index >= 0 && index < values().length ? values()[index] : MINING;
        }
        public Component displayName() { return Component.translatable("hud.siteration.laser_miner.mode_" + translation); }
    }
    public mio_icif_laser_miner(Properties properties) {
        super(properties, LASER_MAX_ENERGY, 0, "laser_miner", 512, Mode.MINING.cost, 3);
    }
    public static void setLaserBulletEntity(EntityType<mio_icif_laser_bullet> type) { LASER_BULLET_ENTITY = type; }

    /** 0.1.10.36: EU the laser pays per mining route when a Miner uses it as its drill (IC2C: 250 EU per block). */
    public static final long MINER_LASER_COST = 250;
    /** 0.1.11.325 (G-17): the colour of the muzzle flash, the beam's crimson ({@code mio_icif_LaserBullet}). */
    public static final int FX_COLOR = 0xFF3A2A;

    /** 0.1.10.36: a Miner works with the laser in Mining mode (normal drops) or Super Heat mode (smelted drops) only. */
    public static boolean minerMode(ItemStack stack) {
        Mode mode = getMode(stack);
        return mode == Mode.MINING || mode == Mode.SUPER_HEAT;
    }

    /** True when the laser is in Super Heat mode: its drops are smelted ({@link #superHeat}). */
    public static boolean superHeating(ItemStack stack) { return getMode(stack) == Mode.SUPER_HEAT; }

    /** The drops smelted as by the Super Heat mode (a drop without a smelting recipe stays as it is). */
    public static java.util.List<ItemStack> superHeat(net.minecraft.server.level.ServerLevel level, java.util.List<ItemStack> drops) {
        var smelted = new ArrayList<ItemStack>();
        for (ItemStack drop : drops) {
            var input = new net.minecraft.world.item.crafting.SingleRecipeInput(drop);
            var recipe = ((net.minecraft.server.level.ServerLevel) level).getServer().getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.SMELTING, input, level);
            if (recipe.isEmpty()) { smelted.add(drop); continue; }
            ItemStack output = recipe.get().value().assemble(input);
            if (output.isEmpty()) { smelted.add(drop); continue; }
            // Preserve count even if a modded recipe emits multiple items per input.
            for (int count = 0; count < drop.getCount(); count++) smelted.add(output.copy());
        }
        return smelted;
    }
    public static Mode getMode(ItemStack stack) {
        return Mode.byIndex(stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getIntOr(MODE_KEY, 0));
    }
    @Override public void toggleActive(ItemStack stack, Player player) {
        if (player.level().isClientSide()) return;
        Mode next = Mode.byIndex((getMode(stack).ordinal() + 1) % Mode.values().length);
        var data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        data.putInt(MODE_KEY, next.ordinal());
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        player.sendOverlayMessage(next.displayName());
    }
    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            toggleActive(stack, player);
            return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME).heldItemTransformedTo(stack);
        }
        Mode mode = getMode(stack);
        if (mode == Mode.NUCLEAR_EXPLOSIVE && !Singularity_Iteration_Config.ENABLE_LASER_NUCLEAR_EXPLOSIVE.get()) {
            if (!level.isClientSide()) player.sendOverlayMessage(Component.translatable("hud.siteration.laser_miner.disabled", mode.displayName()));
            return InteractionResult.FAIL;
        }
        if (!hasEnoughEnergy(stack, mode.cost) || LASER_BULLET_ENTITY == null) {
            // 0.1.11.325 (G-12): a dry click and a line (it failed silently)
            if (LASER_BULLET_ENTITY != null) DryFire.refuse(level, player, Component.translatable("message.siteration.laser_miner.no_energy"));
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide() && !fire(stack, player, mode, player.getYRot(), player.getXRot())) return InteractionResult.FAIL;
        // 0.1.11.325 (G-03): the cooldown, the flash, the kick and the sound at once on the shooter's screen; the flash in the
        // beam's colour (G-17: it was orange on a crimson beam)
        player.getCooldowns().addCooldown(stack, 4);
        WeaponChargeFx.shot(level, player, hand, mode.cost, FX_COLOR,
            com.miophas.singularity_iteration.common.registry.mio_icif_sounds.LASER_SHOT.get(), 0.7F, 0.95F);
        return InteractionResult.CONSUME.heldItemTransformedTo(stack);   // no melee swing: the gun recoils instead
    }

    /** The bolts of one shot from {@code shooter} along yaw/pitch; pays {@code mode.cost}. False: nothing fired. */
    private boolean fire(ItemStack stack, net.minecraft.world.entity.LivingEntity shooter, Mode mode, float yawDeg, float pitchDeg) {
        Level level = shooter.level();
        var bullets = new ArrayList<mio_icif_laser_bullet>();
        // 0.1.10.36: the 3x3 mode fires one bolt that mines a 3x3 around the block it hits. Before, nine parallel bolts
        // started beside the shooter's eyes and each took the first block on its own line (a chest next to the player).
        int radius = mode == Mode.SCATTER ? 1 : 0;
        for (int x = -radius; x <= radius; x++) for (int y = -radius; y <= radius; y++) {
            var bullet = new mio_icif_laser_bullet(LASER_BULLET_ENTITY, shooter, level);
            bullet.configure(mode);
            float pitch = mode == Mode.HORIZONTAL ? 0 : pitchDeg;
            float yaw = yawDeg;
            if (mode == Mode.SCATTER) { pitch += y * 5; yaw += x * 5; }
            // A straight beam does not inherit the shooter's movement.
            Vec3 velocity = Vec3.directionFromRotation(pitch, yaw);
            bullet.shoot(velocity.x, velocity.y, velocity.z, 3.0F, 0.0F);
            bullets.add(bullet);
        }
        if (!consumeEnergy(stack, mode.cost)) return false;
        for (var bullet : bullets) {
            if (!level.addFreshEntity(bullet)) {
                for (var spawned : bullets) spawned.discard();
                addEnergy(stack, mode.cost);
                return false;
            }
        }
        return true;
    }

    // ---- 0.1.10.4: AI shooters (Armory Wingman, IWeaponItem)
    //
    // A Wingman fires the selected mode. Its bolts never mine or blast (the laser bolt breaks blocks
    // and explodes only for a player who may build), so the mining, explosive and nuclear modes hit
    // living targets with their damage only; a mode without damage is fired as the combat mode.

    /** Ticks between two shots of an AI shooter (a player: 4). */
    public static final int AI_COOLDOWN = 10;

    private static Mode aiMode(ItemStack stack) {
        Mode mode = getMode(stack);
        return mode.damage <= 0 || mode == Mode.NUCLEAR_EXPLOSIVE ? Mode.COMBAT : mode;
    }

    @Override public float getDamage() { return Mode.COMBAT.damage; }
    @Override public float getRange() { return (float) Mode.MINING.range; }
    @Override public long getEnergyPerShot() { return Mode.MINING.cost; }
    @Override public boolean isRanged() { return true; }
    @Override public int getFireRate() { return AI_COOLDOWN; }
    @Override public double projectileSpeed() { return 3.0; }
    @Override public double[] engagementRange() { return new double[]{8, 24}; }
    @Override public boolean canShoot(ItemStack stack) { return hasEnoughEnergy(stack, aiMode(stack).cost); }

    @Override
    public int fireFrom(ItemStack stack, net.minecraft.world.entity.LivingEntity shooter, Vec3 direction, boolean mainHand) {
        Level level = shooter.level();
        if (level.isClientSide() || LASER_BULLET_ENTITY == null || direction.lengthSqr() < 1.0E-6) return -1;
        Mode mode = aiMode(stack);
        if (!hasEnoughEnergy(stack, mode.cost)) return -1;
        Vec3 d = direction.normalize();
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
        if (!fire(stack, shooter, mode, yaw, pitch)) return -1;
        WeaponChargeFx.emit(shooter, mainHand, mode.cost, FX_COLOR);
        level.playSound(null, shooter.getX(), shooter.getY(), shooter.getZ(), com.miophas.singularity_iteration.common.registry.mio_icif_sounds.LASER_SHOT.get(),
            SoundSource.NEUTRAL, 0.7F, 0.95F + level.getRandom().nextFloat() * 0.1F);
        return AI_COOLDOWN;
    }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay tooltipDisplay,
                                java.util.function.Consumer<net.minecraft.network.chat.Component> tooltipOutput, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltipDisplay, tooltipOutput, flag);
        tooltipOutput.accept(getMode(stack).displayName());
    }

    // ---- equipment console (IToolModeProvider)
    @Override public java.util.List<net.minecraft.network.chat.Component> toolModes(ItemStack stack) {
        java.util.List<net.minecraft.network.chat.Component> out = new java.util.ArrayList<>();
        for (Mode mode : Mode.values()) out.add(mode.displayName());
        return out;
    }
    @Override public int toolModeIndex(ItemStack stack) { return getMode(stack).ordinal(); }
    @Override public java.util.List<net.minecraft.network.chat.Component> toolModeDetails(ItemStack stack, int index) {
        Mode mode = Mode.byIndex(index);
        java.util.List<net.minecraft.network.chat.Component> out = new java.util.ArrayList<>();
        out.add(net.minecraft.network.chat.Component.translatable("tool_mode.siteration.detail.cost", mode.cost));
        out.add(net.minecraft.network.chat.Component.translatable("tool_mode.siteration.detail.range", (int) mode.range));
        if (mode.blocks > 0) out.add(net.minecraft.network.chat.Component.translatable("tool_mode.siteration.detail.blocks", mode.blocks));
        if (mode.damage > 0) out.add(net.minecraft.network.chat.Component.translatable("tool_mode.siteration.detail.damage", (int) mode.damage));
        if (mode.explosion > 0) out.add(net.minecraft.network.chat.Component.translatable("tool_mode.siteration.detail.explosion", String.format("%.1f", mode.explosion)));
        return out;
    }
    @Override public void selectToolMode(ItemStack stack, Player player, int index) {
        if (index < 0 || index >= Mode.values().length) return;
        var data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        data.putInt(MODE_KEY, index);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
    }
}
