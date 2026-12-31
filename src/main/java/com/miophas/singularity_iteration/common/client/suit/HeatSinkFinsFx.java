package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.suit.nano.NanoClient;
import com.miophas.singularity_iteration.common.suit.nano.NanoPackets;
import com.miophas.singularity_iteration.common.suit.nano.NanoSuit;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.joml.Vector3f;

/** Tracks the temperature and hinge motion for the socketed fins. Particles and sound follow the same state. */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class HeatSinkFinsFx {
    private HeatSinkFinsFx() {}

    /** Heat share at which the fins open, and below which they fold again. */
    public static final float OPEN_AT = 0.40F, CLOSE_AT = 0.33F;
    private static final double RANGE = 64;
    private static final RandomSource RANDOM = RandomSource.create();
    private static final Vector3f SPARK = new Vector3f(1.0F, 0.38F, 0.12F), COLD = new Vector3f(0.62F, 0.85F, 1.0F);

    /** Per fin wearer: tiers, heat share, whether overheated, the fan opening (0 folded, 1 open, more when overheated). */
    private static final class Fins {
        int chest, legs;
        float heat, spread, prevSpread;
        boolean open, over;
    }

    private static final Int2ObjectOpenHashMap<Fins> FINS = ClientState.perLevel(new Int2ObjectOpenHashMap<>());
    /** Heat steps of other players from the server (see NanoSuit.finStep). */
    private static final Int2IntOpenHashMap STEPS = ClientState.perLevel(new Int2IntOpenHashMap());

    /** The fins of this entity are drawn (its overheat shows as fin sparks, not back steam). */
    public static boolean has(Entity e) {
        return e != null && FINS.containsKey(e.getId());
    }

    public static void state(NanoPackets.Fx fx) {
        if ((int) fx.a() < 0) STEPS.remove(fx.entityId());
        else STEPS.put(fx.entityId(), (int) fx.a());
    }

    /** The fan opening for a heat share: folded below {@link #OPEN_AT}, fully open 15 % later; past full when overheated. */
    public static float target(float heat, boolean over) {
        return over ? 1.15F : Mth.clamp((heat - OPEN_AT) / 0.15F, 0F, 1F);
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.isPaused()) return;
        boolean fx = PassiveModuleFx.strength() > 0;
        FINS.int2ObjectEntrySet().removeIf(e -> !(level.getEntity(e.getIntKey()) instanceof Player));
        for (Player p : level.players()) {
            if (mc.player != null && p.distanceToSqr(mc.player) > RANGE * RANGE || p.isSpectator()) { FINS.remove(p.getId()); continue; }
            int chest = NanoSuit.finTier(p.getItemBySlot(EquipmentSlot.CHEST)), legs = NanoSuit.finTier(p.getItemBySlot(EquipmentSlot.LEGS));
            if (chest == 0 && legs == 0) { FINS.remove(p.getId()); continue; }
            Fins f = FINS.computeIfAbsent(p.getId(), k -> new Fins());
            f.chest = chest;
            f.legs = legs;
            boolean wasOver = f.over;
            if (p == mc.player) {
                var s = NanoClient.sync();
                f.heat = s == null ? 0F : Mth.clamp(s.heat() / Math.max(1F, s.heatCap()), 0F, 1F);
                f.over = s != null && s.overheated();
            } else {
                int step = STEPS.getOrDefault(p.getId(), 0);
                f.over = step >= 11;
                f.heat = f.over ? 1F : step / 10F;
            }
            f.prevSpread = f.spread;
            f.spread += Mth.clamp(target(f.heat, f.over) - f.spread, -0.08F, 0.10F);
            // the click: open past 40 %, folded again below 33 %
            if (!f.open && (f.heat > OPEN_AT || f.over)) {
                f.open = true;
                level.playLocalSound(p.getX(), p.getY() + 1.2, p.getZ(), mio_icif_sounds.ARMOR_SERVO.get(), SoundSource.PLAYERS, 0.4F, 1.25F, false);
            } else if (f.open && f.heat < CLOSE_AT && !f.over) {
                f.open = false;
                level.playLocalSound(p.getX(), p.getY() + 1.2, p.getZ(), mio_icif_sounds.ARMOR_SERVO.get(), SoundSource.PLAYERS, 0.35F, 1.05F, false);
            }
            if (f.over && !wasOver) level.playLocalSound(p.getX(), p.getY() + 1.2, p.getZ(), SoundEvents.BEACON_AMBIENT, SoundSource.PLAYERS, 0.5F, 0.6F, false);
            if (fx && !p.isInvisible()) particles(level, p, f, mc);
        }
    }

    private static void particles(ClientLevel level, Player p, Fins f, Minecraft mc) {
        boolean fp = p == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
        float yaw = p.yBodyRot * Mth.DEG_TO_RAD;
        double bx = Math.sin(yaw), bz = -Math.cos(yaw);                // behind the body
        double rx = -Math.cos(yaw), rz = -Math.sin(yaw);               // to its right
        if (f.over) {
            DustParticleOptions spark = new DustParticleOptions(SPARK, 0.7F);
            for (int i = 0; i < 2; i++) {
                boolean leg = f.legs > 0 && (f.chest == 0 || RANDOM.nextFloat() < 0.3F);
                double side = (RANDOM.nextBoolean() ? 1 : -1) * (leg ? 0.32 : 0.18 + RANDOM.nextDouble() * 0.25);
                double y = leg ? 0.35 + RANDOM.nextDouble() * 0.3 : 1.4 + RANDOM.nextDouble() * 0.3;
                double x = p.getX() + bx * (leg ? 0.05 : 0.3) + rx * side, z = p.getZ() + bz * (leg ? 0.05 : 0.3) + rz * side;
                double v = 0.12 + RANDOM.nextDouble() * 0.12;
                level.addParticle(RANDOM.nextInt(3) == 0 ? ParticleTypes.SMALL_FLAME : spark, x, p.getY() + y, z,
                    bx * v + rx * side * 0.1, 0.03 + RANDOM.nextDouble() * 0.04, bz * v + rz * side * 0.1);
            }
            if (!fp && p.tickCount % 3 == 0) {
                level.addParticle(ParticleTypes.WHITE_SMOKE, p.getX() + bx * 0.35, p.getY() + 1.6, p.getZ() + bz * 0.35, bx * 0.04, 0.04, bz * 0.04);
            }
        } else if (!fp && f.spread > 0.3F && f.heat > 0.45F && p.tickCount % 7 == 0) {
            boolean mk2 = Math.max(f.chest, f.legs) >= 2;
            double side = (RANDOM.nextBoolean() ? 1 : -1) * (0.2 + RANDOM.nextDouble() * 0.2);
            double x = p.getX() + bx * 0.3 + rx * side, z = p.getZ() + bz * 0.3 + rz * side;
            level.addParticle(ParticleTypes.WHITE_SMOKE, x, p.getY() + 1.65, z, 0, 0.03, 0);
            if (mk2) level.addParticle(new DustParticleOptions(COLD, 0.5F), x, p.getY() + 1.6, z, 0, 0.02, 0);
        }
    }

    static float heat(Entity e) {
        Fins f = FINS.get(e.getId());
        return f == null ? 0 : f.over ? 1F : f.heat;
    }

    static float spread(Entity e, float partial) {
        Fins f = FINS.get(e.getId());
        return f == null ? 0 : Mth.clamp(Mth.lerp(partial, f.prevSpread, f.spread), 0F, 1F);
    }
}
