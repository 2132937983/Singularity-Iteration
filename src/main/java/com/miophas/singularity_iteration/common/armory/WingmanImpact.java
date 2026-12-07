// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.302 (Wingman combat batch 1, the feel): what a Wingman's blows tell the clients near it. A melee blow that lands
 * holds the Wingman and its target still for a moment (the hit-stop, {@link WingmanStrikes#hitStop}) and flashes where it
 * hit; a shot that hits (an arrow, a trident, a gun's bolt fired by a Wingman) flashes a spark and gives the owner a small
 * hit tone; a kill, by any weapon, flashes a burst on the body, gives the owner the kill tone and counts on the squad HUD.
 *
 * <p>The packet goes to the players tracking the Wingman; the client ({@code WingmanImpactFx}) draws and plays it.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID)
public final class WingmanImpact {
    private WingmanImpact() {}

    /** The kinds of impact. */
    public static final byte STRIKE = 0, HEAVY = 1, SLAM = 2, SHOT = 3, KILL = 4;
    /** 0.1.11.303: a blow that the owner set up (the combo), and a mob staggered (its {@code stop} is the ticks it lasts). */
    public static final byte COMBO = 5, STAGGER = 6;
    /**
     * 0.1.11.304 (batch 3), to the owner only: the Wingman was hit ({@code stop}: its health in percent after the hit), shot
     * down, or calls for help (its health in percent).
     */
    public static final byte HURT = 7, DOWN = 8, HELP = 9;
    /** 0.1.11.311 (P8): the closing blow of a squad finisher (a white flash and a ring; {@code stop}: the hit-stop). */
    public static final byte FINISH = 10;
    /**
     * 0.1.11.318 (T1, T3): the gathering before a squad finisher (one per Wingman; {@code victim} the target, {@code stop} its
     * ticks), and a Wingman's shield breaking ({@code victim} the Wingman).
     */
    public static final byte GATHER = 11, SHIELD_BREAK = 12;

    /** 0.1.11.303 (A1): a Wingman's blow on the mob its owner hit this many ticks before does {@link #COMBO_FACTOR} the damage. */
    public static final int COMBO_TICKS = 20;
    public static final float COMBO_FACTOR = 1.3F;
    /** 0.1.11.303 (A4): a shot of a heavy gun (rockets, plasma), aimed longer, hits harder. */
    public static final float HEAVY_SHOT_FACTOR = 1.25F;

    /** Lines of the kill callout of one Wingman closer than this (ticks) are one line (a slam that kills three). */
    public static final int KILL_LINE_GAP = 20;

    public record Packet(int wingman, int victim, byte kind, byte stop, float x, float y, float z) implements CustomPacketPayload {
        public static final Type<Packet> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "wingman_impact"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Packet> CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeVarInt(p.wingman);
                b.writeVarInt(p.victim + 1);
                b.writeByte(p.kind);
                b.writeByte(p.stop);
                b.writeFloat(p.x);
                b.writeFloat(p.y);
                b.writeFloat(p.z);
            },
            b -> new Packet(b.readVarInt(), b.readVarInt() - 1, b.readByte(), b.readByte(), b.readFloat(), b.readFloat(), b.readFloat()));

        public Vec3 at() { return new Vec3(x, y, z); }

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Set on the client by {@code WingmanImpactFx}. */
    public static volatile Consumer<Packet> HOOK;

    public static void register(PayloadRegistrar registrar) {
        registrar.playToClient(Packet.TYPE, Packet.CODEC, (p, c) -> {
            if (FMLEnvironment.getDist() != Dist.CLIENT) return;
            c.enqueueWork(() -> {
                Consumer<Packet> hook = HOOK;
                if (hook != null) hook.accept(p);
            });
        });
    }

    /** The point a blow on {@code victim} shows: a little above its middle. */
    public static Vec3 hitPoint(Entity victim) { return victim.position().add(0, victim.getBbHeight() * 0.6, 0); }

    /**
     * The point a blow from {@code from} shows on {@code victim}: on the side of its body facing the blow, a little outside it
     * (a flash inside the body is hidden by the model).
     */
    public static Vec3 hitPoint(Entity victim, Vec3 from) {
        Vec3 mid = hitPoint(victim), d = from.subtract(mid).multiply(1, 0, 1);
        if (d.lengthSqr() < 1.0E-6) return mid;
        return mid.add(d.normalize().scale(victim.getBbWidth() * 0.5 + 0.15));
    }

    /** Sends an impact of {@code w} on {@code victim} to the players tracking the Wingman. */
    public static void send(WingmanEntity w, @Nullable Entity victim, byte kind, int stop, Vec3 at) {
        if (w.level().isClientSide()) return;
        PacketDistributor.sendToPlayersTrackingEntity(w, new Packet(w.getId(), victim == null ? -1 : victim.getId(), kind,
            (byte) Math.max(0, Math.min(kind == STAGGER || kind == GATHER ? 100 : WingmanStrikes.MAX_STOP, stop)), (float) at.x, (float) at.y, (float) at.z));
    }

    /** 0.1.11.304: an event of {@code w} for its owner alone ({@link #HURT}, {@link #HELP}); {@code value} 0 to 100. */
    public static void sendOwner(WingmanEntity w, net.minecraft.server.level.ServerPlayer owner, byte kind, int value) {
        if (owner.connection == null || !owner.connection.hasChannel(Packet.TYPE)) return;
        Vec3 at = w.position().add(0, w.getBbHeight() * 0.6, 0);
        PacketDistributor.sendToPlayer(owner, new Packet(w.getId(), w.getId(), kind, (byte) Math.max(0, Math.min(100, value)),
            (float) at.x, (float) at.y, (float) at.z));
    }

    /** The impact kind of a melee strike. */
    public static byte kindOf(WingmanStrikes.Action a) {
        return a == WingmanStrikes.Action.SLAM_IMPACT ? SLAM : a == WingmanStrikes.Action.HEAVY ? HEAVY : STRIKE;
    }

    /** The Wingman behind a damage source, or null. */
    @Nullable
    static WingmanEntity wingmanOf(@Nullable Entity e) { return e instanceof WingmanEntity w ? w : null; }

    // ---- 0.1.11.303 (Wingman combat batch 2)

    /** True when {@code owner} hit {@code victim} at most {@link #COMBO_TICKS} ago (a Wingman's blow on it is a combo). */
    public static boolean combo(@Nullable net.minecraft.server.level.ServerPlayer owner, LivingEntity victim) {
        return owner != null && owner.getLastHurtMob() == victim && owner.tickCount - owner.getLastHurtMobTimestamp() <= COMBO_TICKS;
    }

    /** Staggered mobs and the game tick their stagger ends (server). */
    private static final java.util.Map<LivingEntity, Long> STAGGERED = new java.util.WeakHashMap<>();
    /** 0.1.11.308 (audit C6): mobs that cannot be staggered before the game tick given (the stagger and a grace after it). */
    private static final java.util.Map<LivingEntity, Long> IMMUNE = new java.util.WeakHashMap<>();
    /** Ticks after a stagger ends in which the mob cannot be staggered again. */
    public static final int STAGGER_GRACE = 50;

    /** True while {@code e} cannot be staggered (it reels, or has just stopped). */
    public static boolean staggerImmune(LivingEntity e) {
        Long immune = IMMUNE.get(e);
        return immune != null && e.level().getGameTime() < immune;
    }

    /** 0.1.11.308 (audit C7): a staggered creeper's fuse keeps going back every tick (its AI would light it again). */
    @SubscribeEvent
    static void onCreeperTick(net.neoforged.neoforge.event.tick.EntityTickEvent.Post event) {
        if (STAGGERED.isEmpty() || !(event.getEntity() instanceof net.minecraft.world.entity.monster.Creeper c) || c.level().isClientSide()) return;
        if (!c.isIgnited() && staggered(c)) c.setSwellDir(-1);
    }

    /** True for a mob a blow cannot stagger: a boss, or one of 100 health or more. */
    public static boolean unshaken(LivingEntity e) {
        return e.getType().builtInRegistryHolder().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES) || e.getMaxHealth() >= 100;
    }

    /**
     * 0.1.11.303 (A3): {@code victim} reels for {@code ticks}: it cannot strike (its melee blows do nothing), it all but stops
     * (slowness V), a fusing creeper's fuse goes back, a drawn bow is let down. A boss is not staggered.
     */
    public static void stagger(WingmanEntity w, LivingEntity victim, int ticks) {
        if (ticks <= 0 || unshaken(victim) || victim.level().isClientSide() || !WingmanConfig.stagger()) return;
        if (WingmanLinkage.marked(victim)) ticks = ticks * 3 / 2;
        ticks = Math.round(ticks * w.modules().stagger());   // 0.1.11.312 (P6): EMP emitter   // 0.1.11.311 (P11): the owner's shockwave or EMP marked it
        long now = victim.level().getGameTime();
        // 0.1.11.308 (audit C6): no chain: a mob cannot be staggered again while it reels or for STAGGER_GRACE ticks after
        Long immune = IMMUNE.get(victim);
        if (immune != null && now < immune) return;
        long until = now + ticks;
        STAGGERED.put(victim, until);
        IMMUNE.put(victim, until + STAGGER_GRACE);
        victim.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS, ticks, 4,
            false, false, false));
        if (victim instanceof net.minecraft.world.entity.Mob m) m.getNavigation().stop();
        if (victim instanceof net.minecraft.world.entity.monster.Creeper c) c.setSwellDir(-1);
        if (victim.isUsingItem()) victim.stopUsingItem();
        send(w, victim, STAGGER, ticks, victim.position().add(0, victim.getBbHeight(), 0));
        WingmanFinisher.gain(w.ownerPlayer(), WingmanFinisher.GAIN_STAGGER * w.modules().charge());
    }

    /** True while {@code e} is staggered. */
    public static boolean staggered(LivingEntity e) {
        Long until = STAGGERED.get(e);
        if (until == null) return false;
        if (e.level().getGameTime() < until) return true;
        STAGGERED.remove(e);
        return false;
    }

    /**
     * Before a hit: a staggered mob's own blow does nothing; a Wingman's blow on the mob its owner just hit does {@link
     * #COMBO_FACTOR} (flashed, and a tone for the owner); a heavy gun's shot {@link #HEAVY_SHOT_FACTOR}.
     */
    @SubscribeEvent
    static void onIncoming(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) {
        Entity attacker = event.getSource().getEntity(), direct = event.getSource().getDirectEntity();
        // 0.1.11.308 (audit C7): only its blows; a blast (a creeper lit before the stagger) still hurts
        if (attacker instanceof LivingEntity mob && direct == mob && !(mob instanceof net.minecraft.world.entity.player.Player)
            && !event.getSource().is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION) && staggered(mob)) {
            event.setCanceled(true);
            return;
        }
        // 0.1.11.311 (P10): a Wingman's force field takes most of a hit
        if (event.getEntity() instanceof WingmanEntity shielded && WingmanSkills.shielded(shielded)) event.setAmount(event.getAmount() * WingmanSkills.FIELD_LETS);
        WingmanEntity w = wingmanOf(attacker);
        if (w == null) return;
        LivingEntity victim = event.getEntity();
        // 0.1.11.307 (audit S1, S2, S8): no Wingman hit of any kind (a stray arrow or trident, a rocket or plasma blast, a
        // piloted blow) on its owner, the owner's pets and other Wingmen, villagers, or players and their pets when pvp is off
        if (victim != w && WingmanFriendly.spares(w.owner(), victim)) {
            event.setCanceled(true);
            return;
        }
        // 0.1.11.304 (C2): an idle mob a Wingman hits turns on the Wingman
        if (victim instanceof net.minecraft.world.entity.Mob m && m instanceof net.minecraft.world.entity.monster.Enemy && m.getTarget() == null
            && !m.isNoAi() && !w.modules().stealth()) m.setTarget(w);   // 0.1.11.312 (P6): optical camouflage stays unseen
        float amount = event.getAmount();
        boolean shot = shot(w, event.getSource());
        if (shot && WingmanEntity.heavyGun(w.getMainHandItem())) amount *= WingmanConfig.heavyShotFactor();
        if (w.role() == WingmanRole.FLANKER && !shot && direct == w && behind(w, victim)) amount *= WingmanConfig.backstabFactor();   // 0.1.11.305 (A2)
        if (WingmanSkills.bursting(w)) amount *= WingmanSkills.BURST_FACTOR;
        // 0.1.11.312 (P6): the modules: myofiber and behaviour predictor (melee), ballistic (shots), compute core, phase modulator (bosses)
        WingmanModules.Profile mods = w.modules();
        amount *= mods.all() * (shot ? mods.ranged() : mods.melee()) * (WingmanBoss.isBoss(victim) ? mods.boss() : 1);   // 0.1.11.311 (P10): nano burst
        if (combo(w.ownerPlayer(), victim)) {
            amount *= WingmanConfig.comboFactor();
            WingmanFinisher.gain(w.ownerPlayer(), WingmanFinisher.GAIN_COMBO * w.modules().charge());
            send(w, victim, COMBO, 0, hitPoint(victim, direct != null && direct != w ? direct.position() : shot ? event.getSource().getSourcePosition() != null ? event.getSource().getSourcePosition() : w.position() : w.position()));
        }
        event.setAmount(amount);
    }

    /** A shot of a Wingman that hit (the direct entity is not the Wingman itself): the spark and the owner's hit tone. */
    @SubscribeEvent
    static void onDamage(LivingDamageEvent.Post event) {
        if (event.getHealthDamage() <= 0) return;
        WingmanEntity w = wingmanOf(event.getSource().getEntity());
        Entity direct = event.getSource().getDirectEntity();
        if (w == null || !shot(w, event.getSource())) return;
        LivingEntity victim = event.getEntity();
        // 0.1.11.308 (audit C19): one spark and tone per Wingman per SHOT_GAP ticks (many-part hits, damage over time, a blast)
        long now = w.level().getGameTime();
        Long last = LAST_SHOT.get(w);
        if (last == null || now - last >= SHOT_GAP || now < last) {
            LAST_SHOT.put(w, now);
            Vec3 from = direct != w ? direct.position().subtract(direct.getDeltaMovement().scale(4))
                : event.getSource().getSourcePosition() != null ? event.getSource().getSourcePosition() : w.position();
            send(w, victim, SHOT, 0, hitPoint(victim, from));
        }
        // 0.1.11.305 (A2): a suppressor's hit slows
        if (w.role() == WingmanRole.SUPPRESSOR && victim.isAlive())
            victim.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS,
                WingmanRole.SUPPRESS_TICKS, 0, false, true, false));
    }

    /** 0.1.11.308 (audit C19): ticks between two hit sparks of one Wingman's shots. */
    public static final int SHOT_GAP = 4;
    private static final java.util.Map<WingmanEntity, Long> LAST_SHOT = new java.util.WeakHashMap<>();

    /**
     * 0.1.11.308 (audit C11): a hit by a Wingman's shot: a projectile, or the blast of its heavy gun (a rocket explodes in the
     * Wingman's name, so its direct entity is the Wingman).
     */
    static boolean shot(WingmanEntity w, net.minecraft.world.damagesource.DamageSource source) {
        Entity direct = source.getDirectEntity();
        if (direct == null) return false;
        if (direct != w) return true;
        return source.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION) && WingmanEntity.heavyGun(w.getMainHandItem());
    }

    /** 0.1.11.305 (A2): {@code w} is behind {@code victim} (more than 100 degrees off where it looks). */
    public static boolean behind(Entity w, LivingEntity victim) {
        Vec3 to = w.position().subtract(victim.position()).multiply(1, 0, 1);
        Vec3 look = Vec3.directionFromRotation(0, victim.getYHeadRot());
        return to.lengthSqr() > 1.0E-4 && to.normalize().dot(look) < -0.17;
    }

    /** A kill by a Wingman, by any weapon: counted, called and shown. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDeath(LivingDeathEvent event) {
        if (event.isCanceled()) return;
        WingmanEntity w = wingmanOf(event.getSource().getEntity());
        if (w == null || w.level().isClientSide()) return;
        LivingEntity victim = event.getEntity();
        w.countKill(victim);
        send(w, victim, KILL, 0, hitPoint(victim, w.position()));
        WingmanFinisher.gain(w.ownerPlayer(), WingmanFinisher.GAIN_KILL * w.modules().charge());
    }
}
