// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.client.field.ActionField;
import com.miophas.singularity_iteration.common.client.field.FieldFrame;
import com.miophas.singularity_iteration.common.client.field.FieldMoments;
import com.miophas.singularity_iteration.common.client.field.FieldPipeline;
import com.miophas.singularity_iteration.common.client.hud.HudInk;
import com.miophas.singularity_iteration.common.client.hud.Visor;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.suit.nano.NanoClient;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.suit.Coupling;
import com.miophas.singularity_iteration.common.suit.SuitControl;
import com.miophas.singularity_iteration.common.suit.SuitProfile;
import com.miophas.singularity_iteration.common.suit.core.FrameCore;
import com.miophas.singularity_iteration.common.suit.nano.NanoPackets;
import com.miophas.singularity_iteration.common.suit.rule.Reflex;
import com.miophas.singularity_iteration.common.suit.rule.Scheme;
import com.miophas.singularity_iteration.common.suit.rule.Totality;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * The scheme of the suit on the client (0.1.11.447): what the server says of it, how a change, a reflex, the totality and a gravity
 * well look, and the requests of the wheel and the console.
 */
public final class SchemeClient {
    private SchemeClient() {}

    /** The eclipse form of a wearer: when it began and when it ends, in seconds of the field clock. */
    private record Eclipse(double since, double until) {}
    private record Well(double x, double y, double z, float radius, double since, double until, double ground) {}

    private static final Int2ObjectOpenHashMap<Eclipse> ECLIPSES = ClientState.perLevel(new Int2ObjectOpenHashMap<>());
    private static final List<Well> WELLS = ClientState.perLevel(new ArrayList<>());
    private static final FieldMoments LIGHT = new FieldMoments();

    /** The banner of the last change: scheme, by hand, and when (milliseconds). */
    private static int changedTo = -1;
    private static boolean byHand;
    private static long changedAt = Long.MIN_VALUE / 2;

    // ------------------------------------------------------------------ what the wearer has

    /** The profile of the local wearer, or null before the server sent it. */
    @Nullable
    public static SuitProfile profile() {
        LocalPlayer p = Minecraft.getInstance().player;
        return p == null ? null : SuitProfile.existing(p);
    }

    /** The last change of the scheme while its name still shows, else null. */
    @Nullable
    public static Scheme changed() { return changedTo < 0 || age() > 1.8F ? null : Scheme.byIndex(changedTo); }
    public static float age() { return (System.currentTimeMillis() - changedAt) / 1000F; }
    public static boolean byHand() { return byHand; }

    public static void send(SuitControl.Request request) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection != null && connection.hasChannel(SuitControl.Request.TYPE)) PacketDistributor.sendToServer(request);
    }

    /** Client tick: after a change the visor names the scheme, its focus and what the two keys do now. */
    public static void tick() {
        Scheme s = changed();
        SuitProfile p = s == null ? null : profile();
        if (p == null || p.scheme != s) return;
        HudMessages.post("scheme", HudMessages.P_REFLEX + 1, HudMessages.NOTE, Component.translatable("suit.mio_icif.scheme.now", Component.translatable(s.nameKey())),
            Component.translatable("suit.mio_icif.scheme.keys", Component.translatable(p.focus(s).nameKey()), NanoClient.keyAction(0), NanoClient.keyAction(1)));
    }

    // ------------------------------------------------------------------ packets

    /** The kinds from {@link NanoPackets#FX_SCHEME} on. */
    public static void acceptFx(NanoPackets.Fx fx, boolean self) {
        Minecraft mc = Minecraft.getInstance();
        double now = FieldPipeline.now();
        Entity e = mc.level == null ? null : mc.level.getEntity(fx.entityId());
        switch (fx.kind()) {
            case NanoPackets.FX_SCHEME -> {
                Scheme to = Scheme.byIndex((int) fx.a());
                if (self) {
                    changedTo = to.ordinal();
                    byHand = fx.b() > 0.5F;
                    changedAt = System.currentTimeMillis();
                }
                if (e instanceof LivingEntity body) {
                    SuitFieldLayer.boot(body);
                    if (!eyes(e)) ActionField.retune(LIGHT, now, place(fx.entityId()), body.getBbHeight(), shift(to));
                }
            }
            case NanoPackets.FX_FOCUS -> { if (e instanceof LivingEntity body) SuitFieldLayer.boot(body); }
            case NanoPackets.FX_SCHEME_DENIED -> {
                if (!self) return;
                NanoClient.play(mio_icif_sounds.NANO_DENIED.get(), 0.9F, 0.5F);
                if (mc.player != null) mc.player.displayClientMessage(Component.translatable("suit.mio_icif.denied." + (fx.a() < 0.5F ? "busy" : "no_suit")), true);
            }
            case NanoPackets.FX_REFLEX -> {
                int i = (int) fx.a();
                if (!self || i < 0 || i >= Reflex.VALUES.length) return;
                Reflex r = Reflex.VALUES[i];
                HudMessages.post("reflex_" + r.id, HudMessages.P_REFLEX, HudMessages.NOTE, Component.translatable(r.nameKey()), Component.translatable(r.saidKey()));
            }
            case NanoPackets.FX_COUPLING -> {
                int i = (int) fx.a();
                if (!self || i < 0 || i >= Coupling.VALUES.length) return;
                Coupling c = Coupling.VALUES[i];
                HudMessages.post("coupling_" + c.id, HudMessages.P_REFLEX, HudMessages.NOTE, Component.translatable(c.nameKey()),
                    Component.translatable(c.nameKey() + (fx.b() > 0 ? ".said" : ".ready"), Math.round(fx.b())));
            }
            case NanoPackets.FX_TOTALITY -> {
                int ticks = (int) fx.a();
                Eclipse before = ECLIPSES.remove(fx.entityId());
                if (e == null || ticks <= 0 && before == null) return;
                double y = e.getY() + e.getBbHeight() * 0.6;
                boolean begins = ticks >= Totality.LENGTH;                      // less: it was running before this player saw it
                if (ticks > 0) ECLIPSES.put(fx.entityId(), new Eclipse(now - (Totality.LENGTH - ticks) / 20.0, now + ticks / 20.0));
                if (begins) {
                    ActionField.front(LIGHT, now, e.getX(), y, e.getZ(), 7, 0.2F, 1.1F, 0.9F);
                }
                if (self && begins) HudMessages.post("totality", HudMessages.P_REFLEX, HudMessages.WARN, Component.translatable("suit.mio_icif.totality"),
                    Component.translatable("suit.mio_icif.totality.said", Totality.LENGTH / 20, Totality.DARK / 20));
            }
            case NanoPackets.FX_WELL -> {
                if (self) NanoClient.coreActed(FrameCore.GRAVITON);
                double ground = ground(mc, fx);
                WELLS.add(new Well(fx.x(), fx.y(), fx.z(), Math.max(1, fx.a()), now, now + Math.max(1, fx.b()) / 20.0, ground));
            }
            default -> { }
        }
    }

    /** The scheme changes the frequency of the field: more motion is blue, hiding is red. */
    private static float shift(Scheme s) {
        return switch (s) {
            case COMBAT -> 0.1F;
            case MOBILITY -> 0.8F;
            case WORKS -> 0.35F;
            case STEALTH -> -0.8F;
        };
    }

    private static double ground(Minecraft mc, NanoPackets.Fx fx) {
        if (mc.level == null) return fx.y();
        var at = new net.minecraft.core.BlockPos.MutableBlockPos(Mth.floor(fx.x()), Mth.floor(fx.y()), Mth.floor(fx.z()));
        for (int i = 0; i < 6; i++, at.move(0, -1, 0)) if (!mc.level.getBlockState(at).getCollisionShape(mc.level, at).isEmpty()) return at.getY() + 1.02;
        return fx.y() - 1;
    }

    // ------------------------------------------------------------------ light

    private static ActionField.Place place(int entity) {
        return () -> {
            var level = Minecraft.getInstance().level;
            Entity e = level == null ? null : level.getEntity(entity);
            if (e == null) return null;
            var at = e.getPosition(Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
            return new double[] {at.x, at.y, at.z};
        };
    }

    /** The body from whose eyes the view looks. */
    private static boolean eyes(Entity e) {
        Minecraft mc = Minecraft.getInstance();
        return e == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
    }

    /** What the field shows of it in this frame. */
    public static void show(FieldFrame f, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        double now = FieldPipeline.now(partial);
        float fx = FcsClientConfig.quantumFx(), was = f.strength;
        if (fx <= 0) return;
        f.strength *= fx;
        if (!ECLIPSES.isEmpty()) {
            ECLIPSES.values().removeIf(x -> now > x.until || now < x.since - 60);
            for (var x : ECLIPSES.int2ObjectEntrySet()) {
                if (!(mc.level.getEntity(x.getIntKey()) instanceof LivingEntity e) || e.isInvisible()) continue;
                Eclipse c = x.getValue();
                var at = e.getPosition(partial);
                double yaw = Math.toRadians(Mth.rotLerp(partial, e.yBodyRotO, e.yBodyRot));
                ActionField.totality(f, at.x, at.y, at.z, e.getBbHeight(), (float) Math.sin(yaw), (float) -Math.cos(yaw), (float) (now - c.since),
                    (float) Math.max(0, (c.until - now) / (c.until - c.since)), eyes(e));
            }
        }
        if (!WELLS.isEmpty()) {
            WELLS.removeIf(w -> now > w.until || now < w.since - 60);
            for (Well w : WELLS) ActionField.well(f, w.x, w.y, w.z, w.radius, (float) (now - w.since), (float) (w.until - now), w.ground);
        }
        LIGHT.show(f, now);
        f.strength = was;
    }

    /** The rim of the own view in the totality: the corona, seen from behind the black sun. */
    public static void rim(HudInk ink, Visor.Frame f, float soft) {
        SuitProfile p = SuitProfile.existing(f.player);
        long now = f.player.level().getGameTime();
        if (p == null || !p.totality.running(now)) return;
        float left = p.totality.left(now) - f.partial, in = Mth.clamp((Totality.LENGTH - left) / 10, 0, 1) * Mth.clamp(left / 12, 0, 1), k = FcsClientConfig.quantumFx() * soft * in;
        if (k <= 0) return;
        ink.rim(HudInk.RIM_DARK, 0, 0, HudInk.PI, 0.5F, 1, ink.time, 0.55F, 0x05060A, 0.6F * k);
        ink.rim(HudInk.RIM_WAVE, HudInk.WAVE, 0, HudInk.PI, 0.2F, 1, ink.time * 0.3F, 2, 0xFFD9A0, (left < 60 && !f.calm ? 0.45F + 0.25F * Mth.sin(ink.time * 9) : 0.55F) * k);
    }

    static {
        ClientState.onSessionEnd(() -> {
            changedTo = -1;
            LIGHT.clear();
        });
    }
}
