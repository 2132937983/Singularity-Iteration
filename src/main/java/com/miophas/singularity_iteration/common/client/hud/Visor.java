// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.hud;

import com.miophas.singularity_iteration.common.client.suit.SuitShell;
import com.miophas.singularity_iteration.common.client.suit.ArrivalHud;
import com.miophas.singularity_iteration.common.client.advent.Fittings;
import com.miophas.singularity_iteration.common.client.suit.FlatInk;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.armory.BladeHud;
import com.miophas.singularity_iteration.common.client.armory.CalloutHud;
import com.miophas.singularity_iteration.common.client.armory.PilotClient;
import com.miophas.singularity_iteration.common.client.armory.SquadHud;
import com.miophas.singularity_iteration.common.client.field.FieldPipeline;
import com.miophas.singularity_iteration.common.client.field.VisorCanvas;
import com.miophas.singularity_iteration.common.client.item.NanoBowHud;
import com.miophas.singularity_iteration.common.client.render.HitMarkerOverlay;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.suit.AimHud;
import com.miophas.singularity_iteration.common.client.suit.DetailHud;
import com.miophas.singularity_iteration.common.client.suit.FcsClient;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.client.suit.FcsState;
import com.miophas.singularity_iteration.common.client.suit.HudLayoutScreen;
import com.miophas.singularity_iteration.common.client.suit.HudMessages;
import com.miophas.singularity_iteration.common.client.suit.PassiveModuleFx;
import com.miophas.singularity_iteration.common.client.suit.SensorHud;
import com.miophas.singularity_iteration.common.client.suit.ShieldHud;
import com.miophas.singularity_iteration.common.client.suit.SmartGuidanceClient;
import com.miophas.singularity_iteration.common.client.suit.SuitUpHud;
import com.miophas.singularity_iteration.common.client.suit.ThermalCamoFx;
import com.miophas.singularity_iteration.common.client.suit.flight.FlightHud;
import com.miophas.singularity_iteration.common.client.suit.flight.LocalFlight;
import com.miophas.singularity_iteration.common.client.suit.nano.CoreHud;
import com.miophas.singularity_iteration.common.client.suit.nano.QuantumClient;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.core.prefab.item.AbstractElectricArmor;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import org.joml.Matrix4f;

/**
 * The visor (0.1.11.444): one layer of the GUI, one picture a frame. The parts say what there is to show; here is decided in which
 * order, how bright and how it hangs before the eye.
 *
 * <p>Light stands at the rim, the wearer in the middle: what belongs to the world sits on the world, what has a direction sits on
 * one ring round the aim point, the state of the suit lies on one bent line at the foot of the view, and what happens is said at the
 * top, two lines at most. At rest there is almost nothing.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class Visor {
    private Visor() {}

    /** A part that draws itself. */
    @FunctionalInterface
    public interface Painter { void draw(HudInk ink, Frame f); }

    /** What every part needs to know of this picture. */
    public static final class Frame {
        public Minecraft mc;
        public LocalPlayer player;
        /** Share of the tick; seconds since the last picture. */
        public float partial, seconds;
        public HudView view;
        /** The aim point in units. */
        public float cx, cy;
        /** Where the view looks, in degrees, and the place of who looks: the ring of bearings goes by them. */
        public float yaw;
        public Vec3 at = Vec3.ZERO;
        public boolean firstPerson, flying, detail;
        /** The wearer wants no pulsing. */
        public boolean calm;
        /** The visor is on and a sensor unit works. */
        public boolean sensors;
        /** The technology of the visor: {@link HudInk#RELAY}, {@link HudInk#CELL} or {@link HudInk#WAVE}. */
        public int order;

        /** The slot of the off hand, or the bar of the attack, stands beside the hotbar: left, right. */
        public boolean besideLeft, besideRight;

        /** Where a place in the world lies round the wearer. */
        public float azimuth(Vec3 place) { return Bearings.azimuth(place.x - at.x, place.z - at.z, yaw); }
        public float guiW() { return view.pxW() / view.guiScale(); }
        public float guiH() { return view.pxH() / view.guiScale(); }
        /** Units of a GUI pixel. */
        public float unit(float gui) { return view.gui(gui); }
    }

    private static final HudInk INK = new HudInk();
    private static final VisorCanvas.Look LOOK = new VisorCanvas.Look();
    private static final Frame FRAME = new Frame();
    public static final HudFocus FOCUS = new HudFocus();
    private static final HudMotion MOTION = new HudMotion();
    private static final Bearings BEARINGS = new Bearings();
    private static final List<Brow.Clock> CLOCKS = ClientState.perSession(new ArrayList<>());

    @SubscribeEvent
    static void layers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "visor"), Visor::render);
    }

    /** The size of the visor now. */
    public static HudView view() {
        var window = Minecraft.getInstance().getWindow();
        return HudView.of(window.getWidth(), window.getHeight(), window.getGuiScale(), FcsClientConfig.hudScale());
    }

    /** The technology of what the wearer has on: the visor first, then the chest. */
    public static int order(LocalPlayer player) {
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST}) {
            var stack = player.getItemBySlot(slot);
            if (SuitModules.isQuantumPiece(stack)) return HudInk.WAVE;
            if (SuitModules.isNanoPiece(stack)) return HudInk.CELL;
            if (stack.getItem() instanceof AbstractElectricArmor) return HudInk.RELAY;
        }
        return HudInk.WAVE;
    }

    /** 0.1.11.467: how the visor shuts and comes on: as its technology, and the second quantum shell in its own way. */
    public static int wake(LocalPlayer player) {
        int order = order(player);
        return order == HudInk.WAVE && Fittings.eclipse(player, EquipmentSlot.HEAD, SuitShell.apex(player)) ? HudInk.UMBRA : order;
    }

    // ------------------------------------------------------------------ the picture

    private static long lastNanos;

    private static Frame frame(DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui) return null;
        Frame f = FRAME;
        f.mc = mc;
        f.player = mc.player;
        f.partial = delta.getGameTimeDeltaPartialTick(false);
        f.view = view();
        f.cx = f.view.w() / 2;
        f.cy = f.view.h() / 2;
        f.firstPerson = mc.options.getCameraType().isFirstPerson();
        f.flying = LocalFlight.isFlying();
        f.detail = FcsClientConfig.hudEnabled() && FcsClient.detailHeld();
        f.calm = FcsClientConfig.flashScale() < 0.5F;
        f.sensors = FcsClientConfig.hudEnabled() && FcsState.anyHud();
        f.order = order(mc.player);
        f.yaw = mc.gameRenderer.getMainCamera().getYRot();
        f.at = (mc.getCameraEntity() == null ? mc.player : mc.getCameraEntity()).getPosition(f.partial);   // or the Wingman that is flown
        boolean right = mc.player.getMainArm() == HumanoidArm.RIGHT, off = !mc.player.getOffhandItem().isEmpty(), bar = mc.options.attackIndicator().get() == AttackIndicatorStatus.HOTBAR;
        f.besideLeft = right ? off : bar;
        f.besideRight = right ? bar : off;
        return f;
    }

    private static void render(GuiGraphics g, DeltaTracker delta) {
        long nanos = System.nanoTime();
        float seconds = Math.min(1, (nanos - lastNanos) / 1.0E9F);
        lastNanos = nanos;
        Frame f = frame(delta);
        if (f == null || f.mc.screen instanceof HudLayoutScreen) return;
        f.seconds = f.mc.isPaused() ? 0 : seconds;
        boolean on = FcsClientConfig.hudEnabled();
        BEARINGS.clear();
        CLOCKS.clear();
        begin(f.view);

        if (f.firstPerson) {
            ShieldHud.rim(INK, f);
            PassiveModuleFx.rim(INK, f);
        }
        ThermalCamoFx.rim(INK, f);   // seen through: that counts in every view
        if (on) CoreHud.rim(INK, f);
        boolean flight = on && f.flying;
        if (flight) {
            FlightHud.rim(INK, f);
            FlightHud.read(f);
        }

        // on the world: it does not move with the visor
        if (f.sensors) {
            SensorHud.world(INK, f, BEARINGS);
            AimHud.world(INK, f);
        }
        SmartGuidanceClient.world(INK, f);
        if (on) SquadHud.world(INK, f, BEARINGS);
        if (flight) FlightHud.world(INK, f);

        focus(f, on);
        motion(f);
        INK.over();
        INK.push();
        INK.move(MOTION.x, MOTION.y);
        float ring = FlightRing.base(f.view);
        if (flight) ring = FlightHud.draw(INK, f, FOCUS.flight) + Math.max(11, 17 * ring / FlightRing.LARGEST);
        BEARINGS.draw(INK, f.cx, f.cy, ring, f.calm);
        if (on) {
            INK.over();
            CoreHud.clocks(CLOCKS, f);
            INK.push();
            INK.move(-MOTION.x * 0.4F, -MOTION.y * 0.5F);   // the far line moves less than the near ring
            CoreHud.horizon(INK, f, FOCUS.suit);
            INK.pop();
            brow(f, flight);
            INK.push();
            INK.fade(FOCUS.aside);
            INK.push();
            INK.fade(FOCUS.squad);
            float below = SquadHud.draw(INK, f);
            INK.pop();
            CalloutHud.draw(INK, f, below);
            INK.pop();
            INK.push();
            INK.fade(FOCUS.cards);
            if (f.sensors) AimHud.cards(INK, f);
            INK.pop();
            INK.over();
            if (f.sensors) DetailHud.draw(INK, f);
        } else {
            CalloutHud.draw(INK, f, -1);
            BladeHud.draw(INK, f);
        }
        INK.pop();

        // at the aim point: it stands still
        INK.over();
        if (on) CoreHud.aim(INK, f);
        if (f.firstPerson) {
            NanoBowHud.draw(INK, f);
            HitMarkerOverlay.draw(INK, f);
        }
        PilotClient.draw(INK, f);
        look(f, on);
        flush(g);
    }

    /** GUI pixels down to which the bars of the bosses reach, and when that was seen. */
    private static float bossEnd;
    private static long bossAt;

    @SubscribeEvent
    static void boss(CustomizeGuiOverlayEvent.BossEventProgress event) {
        bossEnd = event.getY() + 7;
        bossAt = System.currentTimeMillis();
    }

    /** The messages: below the bars of the bosses and the compass, and above the flight ring. */
    private static void brow(Frame f, boolean flight) {
        var panel = FcsClientConfig.Panel.MESSAGES;
        float x = (float) panel.x() * f.view.w(), y = (float) panel.y() * f.view.h(), bottom = Float.MAX_VALUE;
        if (Math.abs(x - f.cx) < 130) {
            if (System.currentTimeMillis() - bossAt < 300) y = Math.max(y, f.unit(bossEnd) + 3);
            if (f.detail && !f.flying && FcsClientConfig.showCompass()) y = Math.max(y, DetailHud.COMPASS_END);
            float top = flight && FOCUS.flight > 0.1F ? FlightHud.top(INK, f) : Float.MAX_VALUE;
            if (y < top) bottom = top;
        }
        Brow.draw(INK, x, y, bottom, HudMessages.lines(), CLOCKS, f.order, f.calm);
    }

    private static void begin(HudView view) {
        INK.begin(view, HudWords::width, (float) (FieldPipeline.now(FRAME.partial) % 3600));
        INK.tone(FcsClientConfig.tone());
        INK.fade(FcsClientConfig.hudOpacity());
    }

    /** One part in a layer of its own, at rest and in full. */
    public static void draw(GuiGraphics g, DeltaTracker delta, Painter part) {
        Frame f = frame(delta);
        if (f == null) return;
        begin(f.view);
        part.draw(INK, f);
        LOOK.calm();
        flush(g);
    }

    /** A picture outside of the game: the layout screen. */
    public static void draw(GuiGraphics g, float partial, java.util.function.Consumer<HudInk> part) {
        FRAME.partial = partial;
        begin(view());
        part.accept(INK);
        LOOK.calm();
        flush(g);
    }

    private static void flush(GuiGraphics g) {
        if (INK.isEmpty()) return;
        g.flush();
        if (!VisorCanvas.draw(INK, LOOK)) plain(g);
        HudWords.draw(g, INK, LOOK);
        g.flush();
    }

    private static void plain(GuiGraphics g) {
        VertexConsumer to = FlatInk.of(g);
        Matrix4f m = g.pose().last().pose();
        float k = 1 / INK.view.guiScale();
        HudFallback.draw(INK, (x0, y0, x1, y1, x2, y2, x3, y3, argb) -> {
            boolean turn = (x1 - x0) * (y2 - y0) - (y1 - y0) * (x2 - x0) > 0;   // the pass leaves out what faces away
            to.addVertex(m, x0 * k, y0 * k, 0).setColor(argb);
            to.addVertex(m, (turn ? x3 : x1) * k, (turn ? y3 : y1) * k, 0).setColor(argb);
            to.addVertex(m, x2 * k, y2 * k, 0).setColor(argb);
            to.addVertex(m, (turn ? x1 : x3) * k, (turn ? y1 : y3) * k, 0).setColor(argb);
        });
        g.flush();
    }

    // ------------------------------------------------------------------ who may speak, and how it hangs

    private static void focus(Frame f, boolean on) {
        if (!on) return;
        FOCUS.step(f.seconds, FcsClientConfig.hudDensity(), SensorHud.danger(), f.flying, FlightHud.still(), CoreHud.busy(f), f.detail);
        float squad = (float) FcsClientConfig.Panel.SQUAD.x() * f.view.w();
        FOCUS.cover(f.seconds, (SuitUpHud.active() || ArrivalHud.active()) && squad < SuitUpHud.LIST_END || f.detail && squad < DetailHud.SUIT_END);
    }

    private static float lastYaw = Float.NaN, lastPitch;
    private static Vec3 lastSpeed = Vec3.ZERO, pull = Vec3.ZERO;
    private static int speedTick;

    private static void motion(Frame f) {
        float yaw = f.player.getViewYRot(f.partial), pitch = f.player.getViewXRot(f.partial);
        if (f.player.tickCount != speedTick) {
            speedTick = f.player.tickCount;
            Vec3 now = f.player.position().subtract(f.player.xo, f.player.yo, f.player.zo);
            pull = now.subtract(lastSpeed).scale(400);
            lastSpeed = now;
            if (pull.lengthSqr() > 600 * 600) pull = Vec3.ZERO;   // carried off, not flown
        }
        float dt = f.seconds;
        if (dt <= 0) return;
        if (Float.isNaN(lastYaw) || !f.firstPerson) {
            lastYaw = yaw;
            lastPitch = pitch;
        }
        double a = Math.toRadians(yaw);
        float side = (float) (-Math.cos(a) * pull.x - Math.sin(a) * pull.z);
        float amount = f.firstPerson ? FcsClientConfig.hudMotion() * (f.flying ? 1 : 0.55F) : 0;
        MOTION.step(dt, (float) Math.toRadians(Mth.wrapDegrees(yaw - lastYaw)) / dt, (float) Math.toRadians(pitch - lastPitch) / dt, side, (float) pull.y, amount);
        lastYaw = yaw;
        lastPitch = pitch;
    }

    // ------------------------------------------------------------------ it comes on, it loses its phase

    /** How long the visor takes to come on, in ms. */
    private static final float BOOT_MS = 900;
    private static long bootAt = -10_000;

    /** The visor comes on: helmet on, HUD key, first unit. */
    public static void boot() { bootAt = System.currentTimeMillis(); }

    /** 0..1, 1 when done or when the wearer does not want it. */
    public static float booted() { return FcsClientConfig.visorBoot() ? Mth.clamp((System.currentTimeMillis() - bootAt) / BOOT_MS, 0, 1) : 1; }

    private static void look(Frame f, boolean on) {
        LOOK.calm();
        if (!on) return;
        float lost = QuantumClient.glitch(f.partial);
        LOOK.clarity = 1 - 0.72F * lost;
        if (lost > 0.02F) {
            float t = INK.time, soft = Math.min(1, FcsClientConfig.flashScale()), jump = soft * (float) (Math.sin(t * 61) * Math.sin(t * 23.7) * Math.sin(t * 9.1));
            LOOK.grain = f.calm ? 1.5F : 18;
            LOOK.slip = (2.2F + 5 * jump) * lost * f.view.unit();
            LOOK.ghost = 0.7F * lost;
        }
        float k = booted();
        if (k >= 1) return;
        // a front of light runs out from the middle; what it has passed is there
        float s = 1 - (1 - k) * (1 - k);
        LOOK.wake = wake(f.player);
        LOOK.frontX = f.view.pxW() / 2F;
        LOOK.frontY = f.view.pxH() / 2F;
        LOOK.frontWidth = 46 * f.view.unit();
        LOOK.front = s * ((float) Math.hypot(LOOK.frontX, LOOK.frontY) + LOOK.frontWidth);
        if (LOOK.wake != HudInk.UMBRA) INK.rim(HudInk.RIM_WAVE, f.order, 0, HudInk.PI, 0.30F, 0.95F, k * 0.9F, 2.2F * k, HudInk.REST, 0.7F * (1 - k));
    }

    static {
        ClientState.onLevelEnd(() -> { lastYaw = Float.NaN; lastSpeed = pull = Vec3.ZERO; });
    }
}
