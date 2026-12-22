// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.client.field.FieldFrame;
import com.miophas.singularity_iteration.common.client.suit.flight.FlightLight;
import com.miophas.singularity_iteration.common.client.suit.flight.Flyers;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import net.minecraft.sounds.SoundSource;
import com.miophas.singularity_iteration.core.runtime.state.EntityState;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.flight.JetpackSoundClient;
import com.miophas.singularity_iteration.common.item.armor.ArmorFeatureToggle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import com.miophas.singularity_iteration.common.item.armor.mio_icif_boots_quantum;

/**
 * 0.1.10.31 (S-4): the quantum suit in normal mode, on every client and for every nearby player.
 * <ul>
 *   <li><b>Boost jump</b> (quantum boots): a wave on the ground at the take-off point and a pop. The own player starts it from
 *       the boots at the boost ({@link #ownBoostJump}); other players are recognised by {@link MotionFxRules} from the synced
 *       motion.</li>
 *   <li><b>Hard landing</b> (quantum boots): the wave of a landing at the landed point.</li>
 *   <li><b>Sprint</b> (quantum leggings with speed boost on): threads of light trail from the calves.</li>
 * </ul>
 * Option {@code motion_fx}. The pieces must hold charge; Special Maneuver flight, jetpack thrust, elytra, water and riding
 * pause the tracking.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class SuitMotionFx {
    private SuitMotionFx() {}

    private static final int STREAK_POINTS = 9;
    private static final ResourceLocation BOOTS = id("armor/item_armor_quantum_boots"), LEGGINGS = id("armor/item_armor_quantum_leggings");
    private static final EntityState<State> STATES = EntityState.perLife();

    static {
        mio_icif_boots_quantum.BOOST_JUMP = SuitMotionFx::ownBoostJump;
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, path);
    }

    private static final class State {
        final MotionFxRules.Tracker tracker = new MotionFxRules.Tracker();
        boolean ownJumpPending;
        /** Calf streak points, newest first: {x, y, z} per streak (4 streaks). */
        final double[][] streak = new double[STREAK_POINTS][12];
        int streakCount;
        float streakAlpha;
    }

    static boolean wearing(Player p, EquipmentSlot slot, ResourceLocation item) {
        ItemStack stack = p.getItemBySlot(slot);
        return !stack.isEmpty() && item.equals(BuiltInRegistries.ITEM.getKey(stack.getItem())) && SuitGlowLayer.charge(stack) > 0F;
    }

    /** Hook of the quantum boots (client): the own player starts a boost jump now. */
    public static void ownBoostJump(Player player) {
        if (!(player instanceof LocalPlayer) || !FcsClientConfig.motionFx()) return;
        State s = STATES.getOrCreate(player, () -> new State());
        if (!s.ownJumpPending) {
            s.ownJumpPending = true;               // the tracker must not raise it again
            boostJump(player, player.position(), 0.85F);
        }
    }

    private static void boostJump(Player p, Vec3 at, float strength) {
        FlightLight.leap(at, strength);
        p.level().playLocalSound(at.x, at.y, at.z, mio_icif_sounds.ARMORY_PULSE.get(), SoundSource.PLAYERS, 0.45F + 0.35F * strength, 0.7F + p.getRandom().nextFloat() * 0.1F, false);
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        Player p = event.getEntity();
        if (!p.level().isClientSide || !FcsClientConfig.motionFx()) return;
        boolean boots = wearing(p, EquipmentSlot.FEET, BOOTS);
        ItemStack legs = p.getItemBySlot(EquipmentSlot.LEGS);
        boolean leggings = wearing(p, EquipmentSlot.LEGS, LEGGINGS) && ArmorFeatureToggle.isEnabled(legs, "speed_boost");
        State s = STATES.get(p);
        if (!boots && !leggings) {
            if (s != null) STATES.remove(p);
            return;
        }
        if (s == null) STATES.put(p, s = new State());
        boolean local = p instanceof LocalPlayer;
        if (boots) {
            boolean flight = p.isFallFlying() || p.isInWater() || p.isPassenger() || p.isSpectator() || Flyers.inManeuver(p)
                || JetpackSoundClient.throttle(p) > 0F || local && p.getAbilities().flying;
            double target = local ? p.getY() : p.lerpTargetY();
            int e = s.tracker.tick(p.getY(), p.getY() - p.yo, target, p.onGround(), flight);
            if (e == MotionFxRules.JUMP && !s.ownJumpPending) {
                boostJump(p, new Vec3(local ? p.getX() : p.lerpTargetX(), s.tracker.eventY, local ? p.getZ() : p.lerpTargetZ()),
                    s.tracker.strength);
            } else if (e == MotionFxRules.LAND) {
                Vec3 at = new Vec3(local ? p.getX() : p.lerpTargetX(), s.tracker.eventY, local ? p.getZ() : p.lerpTargetZ());
                FlightLight.landing(at, 0.35F + 0.6F * s.tracker.strength);
                p.level().playLocalSound(at.x, at.y, at.z, mio_icif_sounds.THRUSTER_LAND.get(), SoundSource.PLAYERS, 0.5F + 0.5F * s.tracker.strength, 0.9F + p.getRandom().nextFloat() * 0.1F, false);
            }
            if (p.onGround()) s.ownJumpPending = false;
        }
        // sprint streaks: four points per tick (two per calf), newest first
        double speed = Math.sqrt((p.getX() - p.xo) * (p.getX() - p.xo) + (p.getZ() - p.zo) * (p.getZ() - p.zo));
        boolean run = leggings && MotionFxRules.streaks(p.isSprinting(), p.onGround(), speed);
        s.streakAlpha = Mth.clamp(s.streakAlpha + (run ? 0.25F : -0.2F), 0F, 1F);
        if (s.streakAlpha > 0F) {
            for (int i = STREAK_POINTS - 1; i > 0; i--) System.arraycopy(s.streak[i - 1], 0, s.streak[i], 0, 12);
            double yaw = Math.toRadians(p.yBodyRot);
            double rx = -Math.cos(yaw), rz = -Math.sin(yaw);          // body right
            double fx = -Math.sin(yaw), fz = Math.cos(yaw);           // body forward
            double[] now = s.streak[0];
            int k = 0;
            for (int side = -1; side <= 1; side += 2) {
                for (int level = 0; level < 2; level++) {
                    double lateral = 0.19 * side, height = level == 0 ? 0.24 : 0.42, back = -0.12;
                    now[k++] = p.getX() + rx * lateral + fx * back;
                    now[k++] = p.getY() + height;
                    now[k++] = p.getZ() + rz * lateral + fz * back;
                }
            }
            s.streakCount = run ? Math.min(STREAK_POINTS, s.streakCount + 1) : s.streakCount;
        } else {
            s.streakCount = 0;
        }
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused()) return;
        SuitRippleLayer.prune(mc.level.getGameTime());              // 0.1.10.32 finished hit ripples
    }

    /** The sprint: a thread of light from each calf, thinner and redder with its age (0.1.11.444). */
    public static void show(FieldFrame f, float partial) {
        if (!FcsClientConfig.motionFx()) return;
        Minecraft mc = Minecraft.getInstance();
        boolean firstPerson = mc.options.getCameraType().isFirstPerson();
        for (Player p : mc.level.players()) {
            State s = STATES.get(p);
            if (s == null || s.streakCount < 3 || s.streakAlpha <= 0.05F || p == mc.getCameraEntity() && firstPerson) continue;
            if (f.distanceTo(p.getX(), p.getY(), p.getZ()) > 64) continue;
            for (int k = 0; k < 4; k++) {
                var line = f.light(0.7F * s.streakAlpha).strand(FieldFrame.FILAMENT, 0.35F, 1, f.time * 8 + k * 1.7F, 0.6F);
                for (int i = 0; i < s.streakCount; i++) {
                    // the entries are ends of ticks: drawn between the last two
                    double[] a = s.streak[i], b = s.streak[Math.min(i + 1, s.streakCount - 1)];
                    float age = (i + partial) / (s.streakCount - 1), u = 1 - partial;
                    float[] c = FieldFrame.shiftColor(FieldFrame.mix(0.6F, -0.5F, Math.min(1, age)));
                    line.point(a[k * 3] + (b[k * 3] - a[k * 3]) * u, a[k * 3 + 1] + (b[k * 3 + 1] - a[k * 3 + 1]) * u, a[k * 3 + 2] + (b[k * 3 + 2] - a[k * 3 + 2]) * u,
                        0.012F + 0.010F * age, Math.max(0, 1 - age), c[0], c[1], c[2]);
                }
                line.end();
            }
        }
    }
}
