// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.armory.WingmanCommandPackets;
import com.miophas.singularity_iteration.common.armory.WingmanCommands;
import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.armory.WingmanOrder;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import com.miophas.singularity_iteration.common.armory.WingmanCallouts;
import com.miophas.singularity_iteration.common.armory.WingmanCleanSlate;
import com.miophas.singularity_iteration.common.armory.WingmanFriendly;
import com.miophas.singularity_iteration.common.client.suit.flight.FlightLight;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/**
 * Key and set-up of the quantum command:
 * <ul>
 *   <li><b>Tap</b> the command key (default {@code X}, independent of tool toggle {@code G}):
 *       <b>Smart Ping</b> without opening a screen — aiming at an enemy focuses fire, at a friend
 *       (0.1.11.445) protects them, at a block moves &amp; holds that position, and aiming at the sky
 *       recalls anchored Wingmen to form up (or sends them to the air point if already in formation).
 *       While a Wingman is piloted it brings the player back into their body.</li>
 *   <li><b>Tap while sneaking</b>, aimed at one of the own Wingmen: picks it, or drops it from the selection.</li>
 *   <li><b>Hold</b> the command key ({@value #HOLD_TICKS} ticks): opens the command wheel; releasing on a slot
 *       gives that order.</li>
 * </ul>
 */
public final class CommandWheelClient {
    private CommandWheelClient() {}

    public static KeyMapping KEY;
    /** Range of the target capture in blocks. */
    static final double CAPTURE_RANGE = 256, SKY_POINT = 48;
    /** Holding the command key for this many ticks opens the wheel; a shorter tap runs Smart Ping. */
    static final int HOLD_TICKS = 5;

    /** Point and creature in the crosshair when the command triggered. */
    public record Target(Vec3 point, boolean sky, int entityId, @Nullable Component entityName, double distance, boolean friend) { }

    @EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
    public static final class ModEvents {
        @SubscribeEvent
        static void keys(RegisterKeyMappingsEvent event) {
            KEY = new KeyMapping("key.mio_icif.command_wheel", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_X,
                "key.category.mio_icif");
            event.register(KEY);
        }

        @SubscribeEvent
        static void setup(FMLClientSetupEvent event) {
            WingmanCommandPackets.SQUAD_HOOK = SquadClient::accept;
            WingmanCallouts.HOOK = CalloutHud::accept;   // 0.1.11.58 (P6)
            // 0.1.11.319 (R4): your clicks pass through your own Wingmen unless you sneak
            WingmanEntity.PASS_THROUGH = w -> {
                var p = Minecraft.getInstance().player;
                return p != null && !p.isShiftKeyDown() && p.getUUID().equals(w.syncedOwner());
            };
            WingmanCleanSlate.HOOK = b -> {
                if (Minecraft.getInstance().level != null) FlightLight.cleanSlate(b.at());
            };
        }
    }

    @EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
    public static final class GameEvents {
        static {
            ClientState.onSessionEnd(() -> { waitRelease = false; holdTicks = 0; });
        }

        @SubscribeEvent
        static void tick(ClientTickEvent.Post event) {
            SquadClient.ticks++;
            CommandFx.tick();
            WingmanEngineSound.tick(Minecraft.getInstance());   // 0.1.11.65 (Q4)
            HoloTable.tick();
            Minecraft mc = Minecraft.getInstance();
            if (waitRelease && !HeldKeys.down(KEY)) waitRelease = false;
            LocalPlayer player = mc.player;
            // Consume any queued click events so vanilla doesn't buffer them
            boolean pressedThisTick = false;
            while (KEY != null && KEY.consumeClick()) pressedThisTick = true;

            if (player == null || mc.screen != null || waitRelease) {
                holdTicks = 0;
                return;
            }
            boolean down = HeldKeys.down(KEY);
            // 0.1.11.230 (key consolidation): the wheel opens for anyone (its gear and favourites fans need no command link;
            // the squad sectors are grey without one); only the tap (Smart Ping) needs the link
            if (pressedThisTick && holdTicks == 0) holdTicks = 1;
            if (holdTicks > 0) {
                if (down) {
                    if (++holdTicks >= HOLD_TICKS) {
                        holdTicks = 0;
                        mc.setScreen(new CommandWheelScreen(capture(player)));
                    }
                } else {
                    // Released before HOLD_TICKS: execute instant Smart Ping!
                    holdTicks = 0;
                    smartPing(player);
                }
            }
        }

        /** 0.1.11.447: the wearer walks on while the wheel is open; a choice in a fight must not stop the feet. */
        @SubscribeEvent
        static void walk(MovementInputUpdateEvent event) {
            Minecraft mc = Minecraft.getInstance();
            if (!(mc.screen instanceof CommandWheelScreen wheel) || PilotClient.piloting()) return;      // the body of a pilot stands still
            var in = event.getInput();
            var o = mc.options;
            in.up = HeldKeys.down(o.keyUp);
            in.down = HeldKeys.down(o.keyDown);
            in.left = HeldKeys.down(o.keyLeft);
            in.right = HeldKeys.down(o.keyRight);
            in.jumping = HeldKeys.down(o.keyJump);
            in.shiftKeyDown |= wheel.sneaking && (o.toggleCrouch().get() || HeldKeys.down(o.keyShift));
            float slow = mc.player != null && mc.player.isMovingSlowly() ? (float) mc.player.getAttributeValue(Attributes.SNEAKING_SPEED) : 1;
            in.forwardImpulse = in.up == in.down ? 0 : in.up ? slow : -slow;
            in.leftImpulse = in.left == in.right ? 0 : in.left ? slow : -slow;
        }

        /** 0.1.11.313: the HUD (vanilla bars, the hotbar, the suit's own) stays hidden while the wheel is open. */
        @SubscribeEvent
        static void hideHud(RenderGuiEvent.Pre event) {
            if (Minecraft.getInstance().screen instanceof CommandWheelScreen) event.setCanceled(true);
        }
    }

    /** 0.1.11.40: set when a quantum command screen closes while the wheel key is held; cleared at its release. */
    private static boolean waitRelease;
    /** Ticks the command key has been held down in-game (for tap = Smart Ping vs hold = Wheel). */
    private static int holdTicks;

    /**
     * 0.1.11.447: the wheel closes with the walk keys still held. Vanilla reads the keys again then, but not on macOS, where the wearer
     * would stand still until the key is pressed anew.
     */
    static void keepWalking() {
        if (!Minecraft.ON_OSX) return;
        var o = Minecraft.getInstance().options;
        for (KeyMapping key : new KeyMapping[] {o.keyUp, o.keyDown, o.keyLeft, o.keyRight, o.keyJump}) key.setDown(HeldKeys.down(key));
        if (!o.toggleCrouch().get()) o.keyShift.setDown(HeldKeys.down(o.keyShift));
        if (!o.toggleSprint().get()) o.keySprint.setDown(HeldKeys.down(o.keySprint));
    }

    /** Called when the wheel or the holo table closes: a still held wheel key must not reopen the wheel. */
    static void waitForRelease() {
        waitRelease = HeldKeys.down(KEY);
        holdTicks = 0;
    }

    /** Instant context-sensitive Smart Ping (tap command key without opening the wheel). */
    static void smartPing(LocalPlayer player) {
        if (PilotClient.piloting()) { PilotClient.toggle(); return; }
        if (!SquadClient.commander()) {
            if (wearsQuantum(player)) player.displayClientMessage(Component.translatable("message.mio_icif.command.no_link"), true);
            return;
        }
        if (player.isShiftKeyDown() && pick(player)) return;
        List<WingmanCommandPackets.Unit> sel = WheelAction.selected();
        if (sel.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.mio_icif.command.no_unit"), true);
            return;
        }
        Target t = capture(player);
        if (t.entityId() >= 0) {
            SquadClient.send(t.friend() ? WingmanCommands.A_PROTECT : WingmanCommands.A_FOCUS, 0, null, t.entityId());
        } else if (!t.sky()) {
            SquadClient.send(WingmanCommands.A_MOVE, 0, t.point(), -1);
        } else if (sel.stream().anyMatch(u -> SquadClient.order(u) != WingmanOrder.NONE)) {
            SquadClient.send(WingmanCommands.A_FORM_UP, 0, null, -1);
        } else {
            SquadClient.send(WingmanCommands.A_MOVE, 0, t.point(), -1);
        }
    }

    /** Puts the own Wingman in the crosshair into the selection, or takes it out of it; false when there is none. */
    private static boolean pick(LocalPlayer player) {
        Vec3 eye = player.getEyePosition(1.0F), end = eye.add(player.getViewVector(1.0F).scale(64));
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, eye, end, new AABB(eye, end).inflate(1), e -> e instanceof WingmanEntity w && player.getUUID().equals(w.syncedOwner()),
            64 * 64);
        if (hit == null) return false;
        for (WingmanCommandPackets.Unit u : SquadClient.orderable()) {
            if (u.entityId() != hit.getEntity().getId()) continue;
            SquadClient.select(u.id(), true);
            String who = SquadClient.selectedLabel();
            player.displayClientMessage(Component.translatable("message.mio_icif.command.picked", who == null ? Component.translatable("gui.mio_icif.command.chip_all") : who), true);
            return true;
        }
        return false;
    }

    static boolean wearsQuantum(LocalPlayer player) {
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            if (SuitModules.isQuantumPiece(player.getItemBySlot(slot))) return true;
        }
        return false;
    }

    /** The point and creature in the crosshair (see the class comment). */
    public static Target capture(LocalPlayer player) {
        Vec3 eye = player.getEyePosition(1.0F), look = player.getViewVector(1.0F);
        Vec3 far = eye.add(look.scale(CAPTURE_RANGE));
        HitResult block = player.level().clip(new ClipContext(eye, far, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        Vec3 end = block.getType() == HitResult.Type.MISS ? far : block.getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, eye, end, new AABB(eye, end).inflate(1.5),
            e -> e instanceof LivingEntity && e != player && !(e instanceof WingmanEntity) && e.isAlive() && !e.isSpectator(), eye.distanceToSqr(end));
        if (hit != null && hit.getEntity() instanceof LivingEntity living) {
            return new Target(living.position(), false, living.getId(), living.getDisplayName(), eye.distanceTo(living.position()), WingmanFriendly.friend(player, living));
        }
        if (block.getType() == HitResult.Type.MISS) {
            Vec3 air = eye.add(look.scale(SKY_POINT));
            return new Target(air, true, -1, null, SKY_POINT, false);
        }
        return new Target(block.getLocation(), false, -1, null, eye.distanceTo(block.getLocation()), false);
    }
}
