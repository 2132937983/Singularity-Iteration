// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.client.hud.HudInk;
import com.miophas.singularity_iteration.common.client.hud.Visor;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.armory.WingmanCommands;
import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.armory.WingmanPilot;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * 0.1.11.60 (gaze and Iron Man phase P8): remote piloting on the client. The command wheel, or the pilot key when it is bound, asks
 * to fly the selected Wingman (else the nearest; the server decides, {@code WingmanPilot}); a tap of the command key, or the pilot key
 * again, leaves. While piloting:
 * <ul>
 *   <li>the view is the Wingman's (camera entity), turned at once by the mouse (the angles come from the local player's
 *       look, so the turn has no network lag), no hand is drawn, and the own body is seen from outside;</li>
 *   <li>the body does not move (its movement input is cleared), attack and use do not act on the world (they are sent as
 *       the Wingman's controls), and every tick the controls go to the server;</li>
 *   <li>a line on top of the screen shows the Wingman, the link distance and the key to leave.</li>
 * </ul>
 * The server ends the flight on a broken link or a hurt body; the view then returns.
 */
public final class PilotClient {
    private PilotClient() {}

    public static KeyMapping KEY;
    private static int piloted = -1, missing;
    private static boolean useQueued;

    static {
        ClientState.onSessionEnd(() -> { piloted = -1; restore(); });
    }

    public static boolean piloting() { return piloted >= 0; }

    /** 0.1.11.445: into the picked Wingman (else the nearest; the server decides), or back into the body. */
    static void toggle() {
        if (piloting()) SquadClient.send(WingmanCommands.A_PILOT_EXIT, 0);
        else SquadClient.send(WingmanCommands.A_PILOT, 0, null, -1);
    }

    /** The key that ends the flight: the pilot key when it is bound, else a tap of the command key ({@link CommandWheelClient#smartPing}). */
    private static Component wayOut() { return (KEY.isUnbound() && CommandWheelClient.KEY != null ? CommandWheelClient.KEY : KEY).getTranslatedKeyMessage(); }

    static void accept(WingmanPilot.State state) {
        piloted = state.entityId();
        missing = 0;
        if (piloted < 0) restore();
    }

    private static void restore() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.getCameraEntity() != mc.player) mc.setCameraEntity(mc.player);
    }

    @EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
    public static final class ModEvents {
        @SubscribeEvent
        static void keys(RegisterKeyMappingsEvent event) {
            // 0.1.11.230 (key consolidation): unbound by default; the command wheel's suit fan starts the pilot
            KEY = new KeyMapping("key.mio_icif.pilot", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(), "key.category.mio_icif");
            event.register(KEY);
        }

        @SubscribeEvent
        static void setup(FMLClientSetupEvent event) { WingmanPilot.HOOK = PilotClient::accept; }
    }

    @EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
    public static final class GameEvents {
        @SubscribeEvent
        static void tick(ClientTickEvent.Post event) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) return;
            while (KEY != null && KEY.consumeClick()) {
                if (mc.screen != null) continue;
                toggle();
            }
            if (!piloting()) return;
            Entity e = mc.level == null ? null : mc.level.getEntity(piloted);
            if (!(e instanceof WingmanEntity)) {
                if (++missing > 40) SquadClient.send(WingmanCommands.A_PILOT_EXIT, 0);
                return;
            }
            missing = 0;
            if (mc.getCameraEntity() != e) mc.setCameraEntity(e);
            var o = mc.options;
            float forward = (o.keyUp.isDown() ? 1 : 0) - (o.keyDown.isDown() ? 1 : 0);
            float strafe = (o.keyRight.isDown() ? 1 : 0) - (o.keyLeft.isDown() ? 1 : 0);
            float vertical = (o.keyJump.isDown() ? 1 : 0) - (o.keyShift.isDown() ? 1 : 0);
            boolean attack = mc.screen == null && o.keyAttack.isDown();
            var input = new WingmanPilot.Input(mc.screen == null ? forward : 0, mc.screen == null ? strafe : 0, mc.screen == null ? vertical : 0,
                o.keySprint.isDown(), mc.player.getYRot(), mc.player.getXRot(), attack, useQueued);
            useQueued = false;
            if (mc.getConnection() != null && mc.getConnection().hasChannel(WingmanPilot.Input.TYPE)) PacketDistributor.sendToServer(input);
        }

        /** The body stays where it is. */
        @SubscribeEvent
        static void input(MovementInputUpdateEvent event) {
            if (!piloting()) return;
            var in = event.getInput();
            in.forwardImpulse = 0;
            in.leftImpulse = 0;
            in.up = in.down = in.left = in.right = in.jumping = in.shiftKeyDown = false;
        }

        /** Attack and use are the Wingman's controls, not the body's. */
        @SubscribeEvent
        static void interact(InputEvent.InteractionKeyMappingTriggered event) {
            if (!piloting()) return;
            if (event.isUseItem()) useQueued = true;
            event.setSwingHand(false);
            event.setCanceled(true);
        }

        /** The mouse turns the view at once (the local look; the Wingman follows on the server). */
        @SubscribeEvent
        static void angles(ViewportEvent.ComputeCameraAngles event) {
            Minecraft mc = Minecraft.getInstance();
            if (!piloting() || mc.player == null || !(mc.getCameraEntity() instanceof WingmanEntity)) return;
            float pt = (float) event.getPartialTick();
            event.setYaw(mc.player.getViewYRot(pt));
            event.setPitch(mc.player.getViewXRot(pt));
        }

        @SubscribeEvent
        static void hand(RenderHandEvent event) {
            if (piloting()) event.setCanceled(true);
        }
    }

    /** The view of a Wingman: a frame of light, its name and how far the link still reaches. */
    public static void draw(HudInk ink, Visor.Frame f) {
        if (!piloting() || !(f.mc.level.getEntity(piloted) instanceof WingmanEntity w)) return;
        float dist = w.distanceTo(f.player), max = (float) WingmanPilot.RANGE, share = Mth.clamp(1 - dist / max, 0, 1);
        int rgb = share < 0.2F ? HudInk.AMBER : HudInk.BLUE;
        String name = SquadClient.units().stream().filter(u -> u.entityId() == piloted).findFirst().map(SquadClient::label).orElse("W?");
        Component line = Component.translatable("gui.mio_icif.pilot.hud", name, (int) dist, (int) max, wayOut());
        float size = 6, tall = ink.height(size), wide = ink.width(line, size), y = f.view.h() * 0.69F;   // the words over the hotbar stay free
        ink.corners(8, 8, f.view.w() - 16, f.view.h() - 16, 26, 1.4F, rgb, 0.7F);
        ink.text(line, f.cx, y, size, 0.5F, rgb, 0.95F);
        // the link: the farther the weaker the wave
        ink.band(f.cx - wide / 2, y + tall + 3, f.cx + wide / 2, y + tall + 3, 1.4F, HudInk.WAVE, share, share, 0.25F + 0.75F * share, f.calm ? 0 : ink.time * 12, rgb, 0.9F);
    }
}
