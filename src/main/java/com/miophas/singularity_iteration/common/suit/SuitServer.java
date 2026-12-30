// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import com.miophas.singularity_iteration.common.suit.rule.Figure;
import com.miophas.singularity_iteration.core.runtime.state.EntityState;
import com.miophas.singularity_iteration.core.runtime.state.Cooldown;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.EnergyNetworkSnapshot;
import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.NetworkWalker;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.miophas.singularity_iteration.core.runtime.energy.grid.EnergyNetGlobal;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import com.miophas.singularity_iteration.common.suit.core.FrameCores;
import com.miophas.singularity_iteration.common.suit.nano.NanoSuit;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumCore;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumSynergies;
import com.miophas.singularity_iteration.core.prefab.item.AbstractElectricArmor;
import java.util.Arrays;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Server side of the upgrade units: power drain, threat sensor, deflector, chunk grid read-out. */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID)
public final class SuitServer {
    private SuitServer() {}

    /** Update period of the threat sensor. */
    public static final int THREAT_INTERVAL = 5;
    /** cos(15 deg): a creature whose view axis is this close to the wearer "looks at" the wearer. */
    public static final double LOOK_COS = 0.966;

    private static final Cooldown GRID_READ = new Cooldown(15);

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        int age = player.tickCount;
        SuitSchemes.tick(player);                             // 0.1.11.447: the scheme, what is around the wearer, the profile sync
        if (age % SuitModules.DRAIN_INTERVAL == 0) SuitModules.drain(player);
        SuitModules.tickAddons(player);                       // 0.1.8.0: addon unit behaviors (public API)
        if (age % THREAT_INTERVAL == 0) tickThreats(player);
        SuitShield.tick(player);                              // 0.1.11.288: deflector shield points
        if (age % PathLink.INTERVAL == 2) PathLink.tick(player);  // 0.1.10.23 (P2): path nodes for Behavior Predictor Mk.II
        NanoSuit.tick(player);   // 0.1.8.5: nano core and passive nano units
        FrameCores.tick(player); // 0.1.9.0: frame cores
        QuantumCore.tick(player);  // 0.1.10.0: coherence and quantum actions
        SuitReflex.tick(player);
    }

    // ------------------------------------------------------------------ threat sensor

    private static void tickThreats(ServerPlayer player) {
        int level = SuitModules.level(player, SuitModuleType.THREAT_SENSOR);
        if (level <= 0) {
            if (threatLast.remove(player) != null) SuitPackets.send(player, new SuitPackets.Threats(new int[0], new byte[0]));
            return;
        }
        double range = Figure.THREAT_RANGE.at(level);
        IntArrayList ids = new IntArrayList();
        it.unimi.dsi.fastutil.bytes.ByteArrayList levels = new it.unimi.dsi.fastutil.bytes.ByteArrayList();
        for (LivingEntity other : player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(range), e -> e != player && e.isAlive() && !e.isSpectator())) {
            int threat = threatLevel(other, player, range);
            if (threat > 0 && ids.size() < 256) { ids.add(other.getId()); levels.add((byte) threat); }
        }
        // 0.1.10.7: send only when the list changed, and refresh an unchanged list every
        // THREAT_REFRESH ticks (the client forgets a list after 1.5 s). Before, the list went out
        // every 5 ticks also when nothing changed. An empty list is not refreshed: it stays empty.
        int[] idArray = ids.toIntArray();
        byte[] levelArray = levels.toByteArray();
        long hash = 31L * Arrays.hashCode(idArray) + Arrays.hashCode(levelArray);
        long now = player.serverLevel().getGameTime();
        long[] last = threatLast.get(player);
        boolean changed = last == null || last[0] != hash;
        boolean refresh = idArray.length > 0 && last != null && now - last[1] >= THREAT_REFRESH;
        if (!changed && !refresh) return;
        threatLast.put(player, new long[]{hash, now});
        SuitPackets.send(player, new SuitPackets.Threats(idArray, levelArray));
    }

    /** 0.1.10.7: ticks after which an unchanged, non-empty threat list is sent again. */
    public static final int THREAT_REFRESH = 20;
    /** 0.1.10.7: per player, the hash of the last threat list sent and the game time it was sent. */
    private static final EntityState<long[]> threatLast = EntityState.kept();

    /**
     * 2 (red): a mob targets the wearer, or a hostile mob looks at the wearer.
     * 1 (yellow): a player or a neutral mob looks at the wearer.
     */
    public static int threatLevel(LivingEntity other, Player wearer) { return threatLevel(other, wearer, Figure.THREAT_RANGE.at(1)); }

    static int threatLevel(LivingEntity other, Player wearer, double range) {
        if (other instanceof Mob mob && mob.getTarget() == wearer) return 2;
        if (other.distanceToSqr(wearer) > range * range) return 0;
        boolean hostile = other instanceof Enemy;
        boolean watcherKind = hostile || other instanceof Player || other instanceof NeutralMob;
        if (!watcherKind || !looksAt(other, wearer)) return 0;
        return hostile ? 2 : 1;
    }

    public static boolean looksAt(LivingEntity watcher, Entity target) {
        Vec3 eye = watcher.getEyePosition();
        Vec3 to = target.getEyePosition().subtract(eye);
        double len = to.length();
        if (len < 1.0E-3) return true;
        double dot = watcher.getViewVector(1.0F).dot(to.scale(1.0 / len));
        // close up the cone is wider: the target fills more of the view
        double cos = len < 4 ? 0.85 : LOOK_COS;
        return dot >= cos && watcher.hasLineOfSight(target);
    }

    /** 0.1.11.447: a suit piece that goes on takes the scheme of its wearer at once. */
    @SubscribeEvent
    public static void onEquipment(LivingEquipmentChangeEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getSlot().isArmor() && SuitModules.isSuitPiece(event.getTo())
            && !ItemStack.isSameItem(event.getFrom(), event.getTo())) SuitSchemes.worn(player);
    }

    /** 0.1.11.447 reflex Feed the hand: between two blocks the tool of any mod may change without starting a block again. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)) return;
        SuitProfile p = SuitProfile.existing(player);
        if (p != null && p.worn) SuitReflex.feed(player, p, true);
    }

    // ------------------------------------------------------------------ deflector

    /**
     * 0.1.11.288: the shield points ({@link SuitShield}) take the damage first, before the electric armour
     * (normal priority) and the health; the EU is paid when the pool refills. (Before 0.1.11.288 the deflector ran
     * after the armour, LOW, and a powered full quantum suit, which takes all of a hit, never left it anything.)
     * Radiation is left to the hazmat rule.
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onDamage(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!SuitModules.isActive(player, SuitModuleType.DEFLECTOR)) { SuitShield.missed(player); return; }
        DamageSource source = event.getSource();
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        if ("mio_icif_killed_by_uranium".equals(source.getMsgId())) return;
        boolean explosion = source.is(DamageTypeTags.IS_EXPLOSION);
        if (!explosion && (source.is(DamageTypeTags.BYPASSES_ARMOR) || source.is(DamageTypeTags.BYPASSES_EFFECTS))) return;
        float damage = event.getNewDamage();
        float stopped = SuitShield.absorb(player, Math.max(0, damage));
        if (stopped <= 0) return;
        event.setNewDamage(damage - stopped);
        // 0.1.10.1 Resonant Deflection synergy: a share of the stopped damage charges the resonance burst
        QuantumSynergies.deflected(player, stopped);
        Vec3 dir = hitDirection(player, source);
        float strength = Math.min(1.0F, 0.25F + stopped / 10.0F);
        // 0.1.10.1: the hex cell shield cracks and changes colour as it falls; 0.1.11.288: by the shield points left
        var hit = new SuitPackets.ShieldHit(player.getId(), (float) dir.x, (float) dir.y, (float) dir.z, strength, SuitShield.share(player));
        // the wearer and everyone close enough to see the effect (channel-checked: no fake players)
        for (ServerPlayer viewer : ((ServerLevel) player.level()).players()) {
            if (viewer.distanceToSqr(player) <= 96 * 96) SuitPackets.send(viewer, hit);
        }
    }

    /** 0.1.10.1: stored share 0..1 of the worn electric armour (all pieces together). */
    public static float suitCharge(Player player) {
        long stored = 0, capacity = 0;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD,
                EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            var piece = player.getItemBySlot(slot);
            if (piece.getItem() instanceof AbstractElectricArmor armor) {
                stored += armor.getEnergy(piece);
                capacity += armor.getMaxEnergy(piece);
            }
        }
        return capacity <= 0 ? 0F : (float) Math.min(1.0, stored / (double) capacity);
    }

    /** Unit vector from the wearer's centre towards the hit. */
    public static Vec3 hitDirection(Player player, DamageSource source) {
        Vec3 centre = player.position().add(0, player.getBbHeight() * 0.55, 0);
        Vec3 from = source.getSourcePosition();
        if (from == null && source.getDirectEntity() != null) from = source.getDirectEntity().position();
        if (from == null && source.getEntity() != null) from = source.getEntity().getEyePosition();
        Vec3 dir = from == null ? player.getViewVector(1.0F) : from.subtract(centre);
        if (dir.lengthSqr() < 1.0E-6) dir = player.getViewVector(1.0F);
        return dir.normalize();
    }

    // ------------------------------------------------------------------ chunk grid read-out

    public static void answerChunkGrid(ServerPlayer player) {
        if (!SuitModules.isActive(player, SuitModuleType.GRID_TELEMETRY)) return;
        long now = player.serverLevel().getGameTime();
        if (!GRID_READ.take(player, now)) return;
        SuitPackets.send(player, chunkGrid(player.serverLevel(), player.chunkPosition()));
    }

    public static SuitPackets.ChunkGrid chunkGrid(ServerLevel level, ChunkPos pos) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(pos.x, pos.z);
        int gens = 0, cons = 0, stores = 0, cables = 0, over = 0;
        double generated = 0, consumed = 0, maxVoltage = 0;
        long stored = 0, capacity = 0;
        if (chunk != null) {
            int scanned = 0;
            for (BlockEntity be : chunk.getBlockEntities().values()) {
                if (++scanned > 2048) break;
                if (NetworkWalker.isConductor(be)) { cables++; continue; }
                EnergyNetworkSnapshot.Category category = NetworkWalker.categorize(be);
                if (category == null) continue;
                var stats = EnergyNetGlobal.getCurrentTickNodeStats(level, be.getBlockPos());
                double in = stats == null ? 0 : stats.getEnergyIn(), out = stats == null ? 0 : stats.getEnergyOut();
                double voltage = stats == null ? 0 : stats.getVoltage();
                maxVoltage = Math.max(maxVoltage, voltage);
                switch (category) {
                    case GENERATOR -> { gens++; generated += out; }
                    case CONSUMER -> { cons++; consumed += in; }
                    case STORAGE -> stores++;
                    case TRANSFORMER -> { }
                }
                if (be instanceof AbstractEnergyBlockEntity machine) {
                    stored += machine.getEnergyStorage().getAmount();
                    capacity += machine.getEnergyStorage().getCapacity();
                    if (category == EnergyNetworkSnapshot.Category.CONSUMER && voltage > 0) {
                        int sink = machine.getSinkTier();
                        if (sink < Integer.MAX_VALUE / 2 && voltage > EnergyNetGlobal.getPowerFromTier(sink)) over++;
                    }
                }
            }
        }
        return new SuitPackets.ChunkGrid(pos.x, pos.z, gens, cons, stores, cables, (float) generated, (float) consumed,
            (float) maxVoltage, stored, capacity, over);
    }
}
