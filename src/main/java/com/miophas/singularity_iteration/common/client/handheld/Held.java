// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.handheld;

import com.miophas.singularity_iteration.common.advent.hand.Channel;
import com.miophas.singularity_iteration.common.advent.hand.Motion;
import com.miophas.singularity_iteration.common.advent.hand.Rig;
import com.miophas.singularity_iteration.common.client.item.LaserGunPose;
import com.miophas.singularity_iteration.common.client.item.NanoBowClient;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.tool.Digging;
import com.miophas.singularity_iteration.common.item.normal.ContainmentBoxMenu;
import com.miophas.singularity_iteration.common.item.tools.AbstractDrill;
import com.miophas.singularity_iteration.common.item.tools.NanoBowMode;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_electric_hoe;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_iron_chainsaw;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_laser_miner;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_nano_bow;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_nanosaber;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_plasma_air_cannon;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_quantum_sword;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_rocket_launcher;
import com.miophas.singularity_iteration.common.menu.tool.mio_icif_toolbox_menu;
import com.miophas.singularity_iteration.core.api.item.IBatteryItem;
import com.miophas.singularity_iteration.core.runtime.state.EntityState;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4f;

/**
 * 0.1.11.464: what one hand of one body holds and is doing. It reads what the client knows anyway (the stack, the swing of the arm, the
 * key, the shot that arrived) and nothing is sent for it. Only who is drawn is asked; a second look at the same moment costs nothing.
 */
public final class Held {
    private static final EntityState<Held[]> HELD = EntityState.perLife();
    /** Seconds a motor turns on for one click. */
    private static final float CLICK = 0.35F;
    /** Ticks in which a gun is ready again after a shot, for the eye. */
    private static final float RECOVERS = 20;

    private Item item;
    private Rig rig;
    private Motion motion = new Motion();
    private final Motion.Input in = new Motion.Input();
    private Matrix4f[] at;
    private double time = Double.NaN, clicked = -99;
    // what is written on the stack, read again only when it changes
    private CustomData data;
    private boolean open;
    private float wide, mode;
    // the arm and the work
    private final Digging.Arm arm = new Digging.Arm();
    private int tick = Integer.MIN_VALUE, dug = -99, bit = -99, swingTime;
    private boolean swung;
    private float yaw = Float.NaN, pitch;
    /** Points of it as it was drawn last: the working end (a muzzle, the end of a rod, a tip, a bit), and the other. */
    public final Points end = new Points(), root = new Points();
    private boolean hard;
    private int blocks;

    /** 0.1.11.465: {@code body} has stopped a blow with what it holds up: that drives it back. */
    public static void blocked(LivingEntity body) {
        Held h = body.isUsingItem() ? last(body, body.getUsedItemHand()) : null;
        if (h != null) h.blocks++;
    }

    public Motion motion() { return motion; }

    /** 0.1.12: what was read last of the one who holds it. Nobody else may write into it. */
    public Motion.Input input() { return in; }

    /** A tool that turns is in rock or metal. */
    boolean grinds() { return hard && in.bites && in.works; }

    public float[] channels() { return motion.ch; }
    Matrix4f[] at() { return at; }

    /** What {@code body} has in {@code hand}, brought to this moment. */
    public static Held of(LivingEntity body, InteractionHand hand, ItemStack stack, Rig rig, float partial) {
        Held[] both = HELD.get(body);
        if (both == null) HELD.put(body, both = new Held[2]);
        int i = hand == InteractionHand.MAIN_HAND ? 0 : 1;
        if (both[i] == null) both[i] = new Held();
        both[i].step(body, hand, stack, rig, partial);
        return both[i];
    }

    /** What was drawn last in that hand; null: nothing of ours. */
    @Nullable
    public static Held last(LivingEntity body, InteractionHand hand) {
        Held[] both = HELD.get(body);
        return both == null ? null : both[hand == InteractionHand.MAIN_HAND ? 0 : 1];
    }

    private void step(LivingEntity body, InteractionHand hand, ItemStack stack, Rig now, float partial) {
        double t = body.tickCount + partial;
        if (rig != now || item != stack.getItem()) {
            boolean taken = item != null && item != stack.getItem();
            rig = now;
            item = stack.getItem();
            motion = new Motion();
            if (taken) motion.draw();
            at = null;
            data = null;
            time = Double.NaN;
            clicked = -99;
            dug = bit = -99;
            end.clear();
            root.clear();
        } else if (t == time) return;
        float dt = time != time || t < time - 20 ? 0 : (float) Math.max(0, (t - time) / 20);
        read(body, hand, stack, partial, dt);
        motion.step(dt, rig.motor, in);
        at = rig.pose(motion.ch, at);
        if (!(t < time) || t < time - 20) time = t;        // a picture of the body in a window is a little ahead
    }

    private void read(LivingEntity body, InteractionHand hand, ItemStack stack, float partial, float dt) {
        written(stack);
        boolean gun = Handling.gun(item), uses = body.isUsingItem() && body.getUsedItemHand() == hand;
        in.crosses = rig.hold.strikes;
        in.uses = uses;
        in.wide = wide;
        in.mode = mode;
        in.open = open;
        in.energy = energy(stack);
        // the arm: every swing that begins is a click
        boolean swings = body.swinging && body.swingingArm == hand;
        if (swings && (!swung || body.swingTime < swingTime)) {
            if (!gun) in.strokes++;
            clicked = body.tickCount + partial;
        }
        swung = swings;
        swingTime = body.swingTime;
        // the work: what the motor is heard to do is what it is seen to do
        boolean electric = item instanceof IBatteryItem;
        if (body.tickCount != tick) {
            tick = body.tickCount;
            BlockState block = electric && !gun && hand == InteractionHand.MAIN_HAND && body instanceof Player p ? Digging.block(p, arm) : null;
            if (block != null) {
                dug = tick;
                hard = block.requiresCorrectToolForDrops();
                if (item.getDestroySpeed(stack, block) > 1) bit = tick;
            }
        }
        in.bites = tick - bit <= 1;
        in.draw = 0;
        in.aims = gun && (uses || LaserGunPose.aim(body) > 0);
        in.works = electric && in.energy > 0 && (gun ? in.aims : tick - dug <= Digging.HOLD || body.tickCount + partial - clicked < CLICK * 20);
        in.shots = blocks;
        if (gun) {
            int shots = LaserGunPose.shots(body);
            in.shots = shots;
            in.draw = Math.min(1, LaserGunPose.sinceShot(body, partial) / RECOVERS);
            if (item instanceof mio_icif_rocket_launcher) in.strokes = shots;
        }
        if (uses) {
            float held = body.getTicksUsingItem() + partial;
            if (item instanceof mio_icif_nano_bow) in.draw = NanoBowClient.pull(held, NanoBowMode.byId(Math.round(mode)));
            else if (item instanceof mio_icif_plasma_air_cannon) in.draw = Math.min(1, held / mio_icif_plasma_air_cannon.MAX_CHARGE);      // as full as the blast will be
        } else if (item instanceof mio_icif_plasma_air_cannon) in.draw = 0;
        if (body instanceof Player p) {
            if (p.fishing != null && hand == InteractionHand.MAIN_HAND) in.open |= rig.sockets.containsKey("line");
            if (p == Minecraft.getInstance().player && rig.motor.open() > 0 && (p.containerMenu instanceof mio_icif_toolbox_menu || p.containerMenu instanceof ContainmentBoxMenu)) in.open |= rig.hold.hands == 1 && !(item instanceof IBatteryItem);
        }
        turn(body, partial, dt);
    }

    /** How fast the own player turns: what it holds hangs behind by its weight. */
    private void turn(LivingEntity body, float partial, float dt) {
        in.yawRate = in.pitchRate = 0;
        if (body != Minecraft.getInstance().player) return;
        float y = body.getViewYRot(partial), x = body.getViewXRot(partial);
        if (yaw == yaw && dt > 0) {
            in.yawRate = Mth.wrapDegrees(y - yaw) / dt;
            in.pitchRate = (x - pitch) / dt;
        }
        if (dt > 0 || yaw != yaw) {
            yaw = y;
            pitch = x;
        }
    }

    private void written(ItemStack stack) {
        CustomData d = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        if (d == data) return;
        data = d;
        open = item instanceof mio_icif_nanosaber ? mio_icif_nanosaber.isActive(stack) : item instanceof mio_icif_quantum_sword && mio_icif_quantum_sword.isHyperState(stack);
        wide = item instanceof AbstractDrill ? AbstractDrill.getRadius(stack) / 2F : item instanceof mio_icif_iron_chainsaw ? mio_icif_iron_chainsaw.isFelling(stack) ? 1 : 0
            : item instanceof mio_icif_electric_hoe ? mio_icif_electric_hoe.getRange(stack).ordinal() / (float) Math.max(1, mio_icif_electric_hoe.Range.values().length - 1) : 0;
        mode = item instanceof mio_icif_laser_miner ? mio_icif_laser_miner.getMode(stack).ordinal() : item instanceof mio_icif_nano_bow ? NanoBowMode.of(stack).ordinal() : 0;
    }

    private static float energy(ItemStack stack) {
        if (stack.getItem() instanceof IBatteryItem battery) {
            long max = battery.getMaxEnergy(stack);
            return max <= 0 ? 0 : (float) Math.min(1, battery.getEnergy(stack) / (double) max);
        }
        return stack.isDamageableItem() ? 1 - stack.getDamageValue() / (float) Math.max(1, stack.getMaxDamage()) : 1;
    }

    /** How a thing lies there that nobody holds, and where its groups are then. It is shared: nobody may write into it. */
    record Still(float[] ch, Matrix4f[] at) { }

    /** A wall of frames shows a few things in a few states: each is worked out once. */
    private static final Map<Rig, Map<Integer, Still>> STILL = ClientState.perReload(new IdentityHashMap<>());
    /** Steps in which the charge of such a thing is shown, and how many states of one thing are kept. */
    private static final int STEPS = 64, STATES = 256;
    private static final Held READER = new Held();

    /** A thing that nobody holds: as it lies there. */
    static Still still(ItemStack stack, Rig rig) {
        READER.item = stack.getItem();
        READER.data = null;
        READER.written(stack);
        int energy = Mth.ceil(energy(stack) * STEPS), key = energy | (READER.open ? 1 : 0) << 7 | Math.round(READER.wide * 15) << 8 | Math.round(READER.mode) << 12;
        Map<Integer, Still> of = STILL.computeIfAbsent(rig, r -> new HashMap<>());
        Still s = of.get(key);
        if (s != null) return s;
        float[] ch = Motion.rest();
        ch[Channel.ENERGY.ordinal()] = energy / (float) STEPS;
        ch[Channel.OPEN.ordinal()] = READER.open ? 1 : 0;
        ch[Channel.WIDE.ordinal()] = READER.wide;
        ch[Channel.MODE.ordinal()] = READER.mode;
        if (of.size() >= STATES) of.clear();
        of.put(key, s = new Still(ch, rig.pose(ch, null)));
        return s;
    }
}
