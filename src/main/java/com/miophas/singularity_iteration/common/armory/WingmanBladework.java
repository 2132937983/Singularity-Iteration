// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.core.runtime.state.Cooldown;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.armory.blade.BladeResources;
import com.miophas.singularity_iteration.common.armory.blade.CollabBlade;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.monster.Creeper;

/** A Wingman with a SlashBlade: Resharped blade (0.1.11.422, out of WingmanEntity): whole combo chains ({@link BladeChain}) on the ground and in the air, and Slash Arts between them. */
public final class WingmanBladework {
    private final WingmanEntity self;

    WingmanBladework(WingmanEntity self) { this.self = self; }

    int artsCooldown;
    /** Ticks between two Slash Arts of a blade-wielding Wingman. */
    private static final int ARTS_INTERVAL = 200;
    /** 0.1.11.243: ticks a Wingman waits for the last motion to run out when its art is refused, and then before it tries again. */
    private static final int ARTS_WAIT = 30, ARTS_RETRY = 40;
    private int artsWait;

    /** 0.1.10.11: ticks of the arm cut of one combo input (the client key frames; 0.1.11.53: the chains time the inputs). */
    static final int BLADE_COMBO_TICKS = 8;

    // ---- SlashBlade combos (0.1.11.53, gaze and Iron Man phase P1, decision two A)
    //
    // The Wingman plays whole chains ({@link BladeChain}): in the air the aerial chains A and B by turns, opening a fight
    // from above with the aerial cleave (a dive onto the target, the landing slash); against a target on the ground with
    // room beside it, it lands there (onGround picks the ground chains) for the chains A (a4, or a4_ex and a5ex when
    // powered), C and the B flurry, stays down until the finisher has played and takes off. During a chain it stays at
    // the target (no circling, which took it out of reach and broke the chain), and a Slash Art comes only between chains.

    /** Most blocks to the target at which a chain starts or goes on (SlashBlade's reach). */
    static final double BLADE_REACH = 3.5;
    /** Chance that a chain against a target on the ground is played on the ground. */
    static final float GROUND_CHANCE = 0.6F;
    /** Ticks a Wingman tries to reach its ground spot or the cleave perch before it plays an aerial chain instead. */
    static final int SETUP_TICKS = 20;
    /** Ticks after the kick of aerial_rave_b3 in which the Wingman does not steer (the blade lifts it). */
    static final int KICK_TICKS = 6;
    /** Cooldown between Rapid Slash gap-closers (ticks). */
    static final int RAPID_SLASH_COOLDOWN = 40;

    private final BladeChain chain = new BladeChain();
    private final WingmanBladeStyle bladeStyle = new WingmanBladeStyle();
    /** The chain chosen next and where it is set up (the ground spot or the cleave perch), and since when. */
    @Nullable private BladeChain.Kind planned;
    @Nullable private Vec3 setupAt;
    int setupTicks, kickTicks, rapidSlashCooldown, bladeChainStep, restElapsed;
    private boolean aerialB, firstChain = true, driftedThisChain;
    @Nullable private LivingEntity chainTarget;

    /** 0.1.11.53: the chain scheduler (tests). */
    BladeChain bladeChain() { return chain; }
    WingmanBladeStyle bladeStyle() { return bladeStyle; }

    /** Picks a different nearby hostile to weave toward in Swarm Dragon style, or null. */
    @Nullable
    private LivingEntity pickNextDragonTarget(LivingEntity current, ServerPlayer player) {
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (LivingEntity e : self.level().getEntitiesOfClass(LivingEntity.class, self.getBoundingBox().inflate(8.5),
                m -> m != current && m instanceof Enemy && m.isAlive() && self.hasLineOfSight(m))) {
            double d = e.distanceTo(self);
            // Prefer edge targets 3..7.5 blocks away so the Wingman weaves cleanly across the crowd
            double score = Math.abs(d - 4.8) + e.distanceTo(player) * 0.15;
            if (score < bestScore) { bestScore = score; best = e; }
        }
        return best;
    }

    /** 0.1.11.297: the fusing creeper near and the enemies round this Wingman, as last looked for (blade combat). */
    @Nullable private Creeper bladeFusing;
    private int bladeNearby, bladeLooked = -1;

    /**
     * SlashBlade: dash in with the rapid slash from 3.5 to 9 blocks, chain the combo in reach
     * (0.1.10.11: one input every {@link #BLADE_COMBO_TICKS} ticks, so every cut is seen; before,
     * every 5 ticks cut each motion short), release a Slash Art every {@link #ARTS_INTERVAL} ticks
     * of contact. The blade's own tick actions do the cutting.
     */
    void engageBlade(LivingEntity enemy, ServerPlayer player) {
        // Evade fusing Creepers before committing to a grounded or close-range chain
        // 0.1.11.297: the creeper and the crowd are looked for every 4 ticks (two entity searches each tick before)
        if (self.targeting.due(4) || bladeLooked < 0) {
            bladeLooked = self.tickCount;
            bladeFusing = WingmanTactics.fusingCreeper(self, 4.5);
            bladeNearby = self.level().getEntitiesOfClass(LivingEntity.class, self.getBoundingBox().inflate(WingmanBladeStyle.SWARM_RADIUS),
                e -> e instanceof Enemy && e.isAlive()).size();
        }
        var fusing = bladeFusing != null && bladeFusing.isAlive() && !WingmanMelee.throwsOff(bladeFusing, enemy, player) ? bladeFusing : null;
        if (fusing != null && self.helm.boostCooldown == 0) {
            chain.end(self.level().getGameTime(), 0);
            self.helm.skateTicks = 0;
            self.helm.boost(self.position().subtract(fusing.position()));
            return;
        }
        self.gaze.faceSmooth(enemy.getEyePosition(), WingmanGaze.GAZE_TURN);
        if (self.helm.skateTicks > 0 && self.level() instanceof ServerLevel world) {
            self.helm.tickGroundSkate(world);
            return;
        }
        long now = self.level().getGameTime();
        // Update adaptive blade style (Swarm Dragon vs Duelist) with hysteresis
        int nearby = bladeNearby;
        WingmanBladeStyle.Style style = bladeStyle.update(now, nearby, enemy.getMaxHealth(), self.duty.order == WingmanOrder.FOCUS);
        if (enemy != chainTarget) { chainTarget = enemy; firstChain = true; planned = null; driftedThisChain = false; restElapsed = 0; chain.end(now, 0); }
        double d = self.distanceTo(enemy);
        BladeChain.Kind running = chain.running(now);
        if (running != null) {
            playChain(enemy, player, running, style, now, d);
            return;
        }
        if (!chain.free(now)) {
            self.slots.roundDone();   // 0.1.11.426: the chain is over: a waiting Wingman goes in while this one rests
            holdAtBlade(enemy, player, false);
            return;
        }
        // 0.1.11.425: between chains, no strike slot on this mob: keep the waiting place in its ring
        if (!self.slots.mayStrike(enemy, player)) { self.slots.hold(enemy, player); return; }
        // Ground Skate + Rapid Slash gap-closer: dash straight into reach from 3.8..9.5 blocks with clear LOS
        if (rapidSlashCooldown == 0 && d >= 3.8 && d <= 9.5 && self.hasLineOfSight(enemy)) {
            if (SlashBladeCombat.attack(self, enemy, SlashBladeCombat.Command.FORWARD, SlashBladeCombat.Command.SPRINT) != null) {
                self.slash(WingmanEntity.SLASH_DASH);
                rapidSlashCooldown = RAPID_SLASH_COOLDOWN;
                if (self.onGround() && self.footing.standsOnFloor(enemy)) self.helm.groundSkate(enemy.position().subtract(self.position()), 0.95, 6);
                else self.helm.boost(enemy.position().subtract(self.position()));
                return;
            }
        }
        // between chains: a Slash Art when it is ready (Dragon prefers 2+ hostiles ahead; Duelist fires on cooldown)
        boolean saGood = style == WingmanBladeStyle.Style.DUELIST || nearby >= 2 || d < 5.0;
        if (artsCooldown == 0 && saGood && d < 7 && self.hasLineOfSight(enemy) && artAffordable()) {
            if (SlashBladeCombat.slashArts(self, enemy) != null) {
                self.slash(WingmanEntity.SLASH_ARTS);
                artsCooldown = ARTS_INTERVAL;
                artsWait = 0;
                // 0.1.11.243: a collab blade's art takes no clicks until it is over: stand and see it through
                var collab = CollabBlade.of(self.getMainHandItem());
                chain.end(now, collab == null ? 16 : collab.artTicks());
                if (collab != null) return;
                if (self.onGround()) self.helm.groundSkate(WingmanBladeStyle.finisherDriftDir(style, self.position(), enemy.position(), null,
                    player.position(), self.mode() == WingmanMode.ESCORT, self.helm.strafeSign), 0.78, 6);
                else self.helm.boost(self.position().subtract(enemy.position()));
                self.helm.strafeSign = -self.helm.strafeSign;
                return;
            }
            if (++artsWait < ARTS_WAIT) { holdAtBlade(enemy, player, false); return; }
            artsWait = 0;
            artsCooldown = ARTS_RETRY;
        }
        if (planned == null) plan(enemy, style, now);
        if (planned == null) { self.melee.engageMelee(enemy, player); return; }   // the bridge went off: a plain sword
        switch (planned) {
            case CLEAVE -> {
                // above the target, a little to the side; then the dive
                if (setupAt == null || self.position().distanceTo(setupAt) > 1.2) {
                    if (setupAt == null || ++setupTicks > SETUP_TICKS) { planned = BladeChain.Kind.AERIAL_A; setupAt = null; return; }
                    self.helm.steer(setupAt, WingmanHelm.COMBAT, player);
                    return;
                }
                startChain(BladeChain.Kind.CLEAVE, now);
                playChain(enemy, player, BladeChain.Kind.CLEAVE, style, now, d);
            }
            case GROUND_A, GROUND_B, GROUND_C -> {
                if (setupAt == null || ++setupTicks > SETUP_TICKS || setupAt.distanceTo(enemy.position()) > BLADE_REACH + 1.5) {
                    planned = aerialB ? BladeChain.Kind.AERIAL_B : BladeChain.Kind.AERIAL_A;
                    setupAt = null;
                    return;
                }
                if (!descendTo(setupAt, player)) return;
                BladeChain.Kind k = planned;
                startChain(k, now);
                playChain(enemy, player, k, style, now, d);
            }
            default -> {
                if (d > BLADE_REACH) { self.helm.steer(enemy.position().add(0, enemy.getBbHeight() * 0.5, 0).add(enemy.getDeltaMovement().scale(3)), WingmanHelm.COMBAT, player); return; }
                BladeChain.Kind k = planned;
                startChain(k, now);
                playChain(enemy, player, k, style, now, d);
            }
        }
    }

    /** Chooses the next chain (ground-first against grounded targets, style-matched) and where to set it up. */
    private void plan(LivingEntity enemy, WingmanBladeStyle.Style style, long now) {
        if (!SlashBladeCombat.isBlade(self.getMainHandItem())) return;
        setupTicks = 0;
        setupAt = null;
        Vec3 side = self.position().subtract(enemy.position()).multiply(1, 0, 1);
        side = side.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : side.normalize();
        Vec3 spot = self.footing.standsOnFloor(enemy) ? self.footing.findLanding(enemy.position().add(side.scale(1.8)).add(0, 1.0, 0)) : null;
        if (spot != null && Math.abs(spot.y - enemy.getY()) > 1.1) spot = null;
        Vec3 perch = enemy.position().add(side.scale(1.2)).add(0, 4.0, 0);
        // Only open with Aerial Cleave when already elevated above the target (avoids wasting 2s climbing from ground level)
        if (firstChain && spot != null && self.getY() > enemy.getY() + 1.8
                && self.level().noCollision(self, self.getBoundingBox().move(perch.subtract(self.position())).expandTowards(0, -3.0, 0))) {
            planned = BladeChain.Kind.CLEAVE;
            setupAt = perch;
        } else if (spot != null) {
            // Ground-first swordsman: always fight on the ground when a clean floor spot exists
            planned = WingmanBladeStyle.pickGroundChain(style, bladeChainStep++);
            setupAt = spot;
        } else {
            planned = aerialB ? BladeChain.Kind.AERIAL_B : BladeChain.Kind.AERIAL_A;
        }
        firstChain = false;
    }

    private void startChain(BladeChain.Kind kind, long now) {
        chain.start(kind, now);
        planned = null;
        setupAt = null;
        driftedThisChain = false;
        restElapsed = 0;
        if (kind == BladeChain.Kind.AERIAL_A || kind == BladeChain.Kind.AERIAL_B) aerialB = !aerialB;
    }

    /** Flies down onto {@code spot} (a floor point); true when the Wingman stands on it. */
    private boolean descendTo(Vec3 spot, ServerPlayer player) {
        Vec3 to = spot.subtract(self.position());
        if (self.onGround() && to.horizontalDistanceSqr() < 0.6 * 0.6) return true;
        if (to.horizontalDistanceSqr() > 0.5 * 0.5) self.helm.steer(new Vec3(spot.x, Math.max(spot.y + 0.6, Math.min(self.getY(), spot.y + 2.5)), spot.z), WingmanHelm.COMBAT, player);
        else self.setDeltaMovement(to.x * 0.4, Math.max(-0.4, Math.min(-0.08, to.y * 0.5)), to.z * 0.4);
        return false;
    }

    /** One tick of a running chain: ground footwork or aerial hover, click when due, and thruster finisher drift. */
    private void playChain(LivingEntity enemy, ServerPlayer player, BladeChain.Kind kind, WingmanBladeStyle.Style style, long now, double d) {
        // Smart finisher cancel: if the target died or fled out of reach during finisher rest, cut recovery short and pursue
        if (chain.resting(now)) {
            if (!enemy.isAlive() || d > BLADE_REACH + 2.0) {
                chain.end(now, 0);
                return;
            }
            // Seamless CLEAVE touchdown: shorten landing recovery straight into ground swordplay
            if (kind == BladeChain.Kind.CLEAVE && self.onGround() && restElapsed >= 6) {
                chain.end(now, 0);
                return;
            }
            // Finisher Thruster Drift: after the final cut lands (5 ticks), skate into a back-orbit (Duelist) or weave to next mob (Dragon)
            if (++restElapsed >= 5 && !driftedThisChain && kind.grounded && self.onGround() && self.helm.boostCooldown == 0) {
                driftedThisChain = true;
                LivingEntity next = style == WingmanBladeStyle.Style.DRAGON ? pickNextDragonTarget(enemy, player) : null;
                Vec3 dir = WingmanBladeStyle.finisherDriftDir(style, self.position(), enemy.position(),
                    next == null ? null : next.position(), player.position(), self.mode() == WingmanMode.ESCORT, self.helm.strafeSign);
                self.helm.strafeSign = -self.helm.strafeSign;
                self.helm.groundSkate(dir, style == WingmanBladeStyle.Style.DRAGON ? 0.90 : 0.72, style == WingmanBladeStyle.Style.DRAGON ? 7 : 5);
                if (next != null) self.target = next;
                chain.end(now, 4);
                return;
            }
        }
        if (kind.grounded) {
            if (!self.onGround() && chain.clicks() > 0 && !chain.resting(now)) { chain.end(now, BladeChain.MISS_REST); return; }   // knocked off the ground: the chain is lost
            // Ground-hugging footwork: track knocked-back enemies smoothly while keeping onGround() true
            self.setDeltaMovement(WingmanBladeStyle.groundFootwork(self.position(), enemy.position(), 2.2));
            if (!chain.resting(now) && d > BLADE_REACH + 1.0) { chain.end(now, BladeChain.MISS_REST); return; }   // the target left
        } else if (kind == BladeChain.Kind.CLEAVE) {
            // the dive: the blade drives the Wingman down (3 blocks per tick) until it lands; no steering against it
            if (chain.resting(now) && self.onGround()) self.setDeltaMovement(0, -0.1, 0);
        } else if (kickTicks > 0) {
            kickTicks--;
        } else {
            holdAtBlade(enemy, player, true);
            if (self.onGround() && chain.clicks() == 0) return;   // an aerial chain starts in the air (onGround picks the chain)
        }
        if (!chain.due(now)) return;
        if (kind != BladeChain.Kind.CLEAVE && d > BLADE_REACH + 0.5) return;   // wait for reach (the window may still hold)
        ResourceLocation combo = kind == BladeChain.Kind.CLEAVE
            ? SlashBladeCombat.input(self, enemy, SlashBladeCombat.Command.SNEAK, SlashBladeCombat.Command.BACK, SlashBladeCombat.Command.R_CLICK)
            : SlashBladeCombat.attack(self, enemy);
        String path = combo == null ? null : combo.getPath();
        if (chain.clicked(now, path)) {
            self.slash(WingmanEntity.SLASH_COMBO);
            if ("aerial_rave_b3".equals(path)) kickTicks = KICK_TICKS;
        }
        if (BLADE_LOG) Singularity_Iteration.LOGGER.info("Wingman {} blade {} click -> {} (chain {}, clicks {})", self.getId(), kind, path,
            chain.running(now), chain.clicks());
    }

    /** Debug log of the blade clicks (-Dsi.wingman.bladeLog=true; the capture scene and the tests read it). */
    static final boolean BLADE_LOG = Boolean.getBoolean("si.wingman.bladeLog") || "wingman_blade".equals(System.getProperty("si.capture.scene"));

    /** Hover at the target within reach, on the side the Wingman is on (no circling). */
    private void holdAtBlade(LivingEntity enemy, ServerPlayer player, boolean close) {
        if (self.onGround() && chain.resting(self.level().getGameTime())) { self.setDeltaMovement(0, -0.1, 0); return; }
        Vec3 side = self.position().subtract(enemy.position()).multiply(1, 0, 1);
        side = side.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : side.normalize();
        Vec3 at = enemy.position().add(side.scale(close ? 2.0 : 2.6)).add(0, enemy.getBbHeight() * 0.35, 0);
        self.helm.steer(at, WingmanHelm.COMBAT, player);
    }

    /**
     * 0.1.11.237 (SlashBlade collab B5): a collab blade's slash art is fired only when the blade has the EU for it.
     * Any other blade: true.
     */
    private boolean artAffordable() {
        ItemStack blade = self.getMainHandItem();
        var kind = CollabBlade.of(blade);
        return kind == null || BladeResources.affordable(
            CollabBlade.core(blade), kind);
    }
}
