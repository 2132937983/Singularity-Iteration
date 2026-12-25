// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.suit.ManeuverMode;

/** A Wingman's place beside its owner (0.1.11.422, out of WingmanEntity): the owner's motion as the squad follows it, the place in the formation, and the distance kept from the others. */
public final class WingmanFormation {
    private final WingmanEntity self;

    WingmanFormation(WingmanEntity self) { this.self = seat = self; }

    int ownerStill, ownerWalking;
    @Nullable private Vec3 ownerLast;
    /** 0.1.11.50: the owner's smoothed velocity (blocks per tick), measured from its positions. */
    Vec3 ownerVelocity = Vec3.ZERO;

    /** 0.1.11.50: the owner's velocity as this Wingman measures it. */
    Vec3 ownerVelocity() { return ownerVelocity; }

    void trackOwner(ServerPlayer player) {
        Vec3 p = player.position();
        // 0.1.11.50 (F1): the owner's velocity from its positions (the server's velocity of a player is not kept up to date
        // for elytra or maneuver flight)
        ownerVelocity = ownerLast == null ? Vec3.ZERO : WingmanFlight.ownerVelocity(ownerVelocity, p.subtract(ownerLast));
        boolean still = ownerLast != null && player.onGround() && !player.isFallFlying() && !player.getAbilities().flying
            && p.subtract(ownerLast).horizontalDistanceSqr() < 0.06 * 0.06 && Math.abs(p.y - ownerLast.y) < 0.1;
        ownerStill = still ? ownerStill + 1 : 0;
        // 0.1.11.323 (B4): ticks the owner has walked on (a jump in place does not count)
        ownerWalking = ownerLast != null && p.subtract(ownerLast).horizontalDistanceSqr() >= 0.06 * 0.06 ? ownerWalking + 1 : 0;
        ownerLast = p;
        // 0.1.11.322 (S5): the formation's height follows the owner's floor, not each jump or step: a jump (off the ground, not
        // flying, gliding or falling) keeps the height, a step is eased in; a flight, a glide or a fall is followed at once
        ownerAirborne = player.isFallFlying() || player.getAbilities().flying || ownerVelocity.y < -0.5 || player.isInWater();
        boolean jumping = !ownerAirborne && !player.onGround() && !Double.isNaN(ownerFloor) && p.y - ownerFloor < 1.6;
        if (Double.isNaN(ownerFloor) || ownerAirborne || Math.abs(p.y - ownerFloor) > 2.5) ownerFloor = p.y;
        else if (!jumping) ownerFloor += (p.y - ownerFloor) * OWNER_FLOOR_EASE;
    }

    /** 0.1.11.322 (S5): share of a step up or down the formation's height takes per tick. */
    static final double OWNER_FLOOR_EASE = 0.15;
    /** 0.1.11.322 (S5): the owner's floor height as the formation follows it, and whether the owner flies, glides or falls. */
    private double ownerFloor = Double.NaN;
    boolean ownerAirborne;

    /** 0.1.10.8: the separation push, measured every 2nd tick and reused in between. */
    private Vec3 separationPush = Vec3.ZERO;
    private int separationAt = -10;

    /** Push away from the other Wingmen closer than 2.2 blocks, so the squad does not stack up. */
    Vec3 separation() {
        if (self.tickCount >= separationAt && self.tickCount - separationAt < 2) return separationPush;
        separationAt = self.tickCount;
        separationPush = measureSeparation();
        return separationPush;
    }

    private Vec3 measureSeparation() {
        Vec3 push = Vec3.ZERO;
        // 0.1.11.316 (N4): twice as firm near a target, where two blades on one mob met at the same place
        double gain = self.target != null && self.distanceToSqr(self.target) < 5 * 5 ? 0.16 : 0.08;
        for (WingmanEntity other : self.level().getEntitiesOfClass(WingmanEntity.class, self.getBoundingBox().inflate(2.2), w -> w != self)) {
            Vec3 away = self.position().subtract(other.position());
            double d = away.length();
            if (d < 1.0E-3) away = new Vec3(self.getId() % 2 == 0 ? 1 : -1, 0, 0);
            push = push.add(away.normalize().scale((2.2 - Math.min(2.2, d)) * gain));
        }
        // 0.1.11.316 (N3): in a fight, clear of the owner's body and head (it flew through the player's camera on its way in);
        // 0.1.11.319 (R3): out of a fight too, closer in (the tight guard places are 1.4 blocks out)
        ServerPlayer owner = self.ownerPlayer();
        double clear = self.target != null ? OWNER_CLEAR : OWNER_CLEAR_CALM;
        if (owner != null && owner.level() == self.level()) {
            Vec3 me = self.getBoundingBox().getCenter();
            Vec3 near = new Vec3(owner.getX(), Mth.clamp(me.y, owner.getY(), owner.getEyeY() + 0.3), owner.getZ());
            Vec3 away = me.subtract(near);
            double d = away.length();
            if (d < clear) {
                if (d < 1.0E-3) away = new Vec3(0, 1, 0);
                push = push.add(away.normalize().scale((clear - d) * 0.22));
            }
        }
        return push;
    }

    /** 0.1.11.316 (N3): blocks a fighting Wingman keeps from its owner's body. */
    static final double OWNER_CLEAR = 1.8;
    /** 0.1.11.319 (R3): out of a fight. */
    static final double OWNER_CLEAR_CALM = 1.2;
    /** 0.1.11.319 (R3): degrees per tick the slow formation turns after the owner's view (a look back swung every place
     * through the owner's head; now the places go round). */
    static final float FORMATION_TURN = 8;
    float formationYaw = Float.NaN;
    private int formationYawAt = -1;
    private float brakeScatter;
    /** 0.1.11.445: how far the wedge has closed up into the lee behind the owner's breach (0 to 1), and how fast it does and opens again. */
    private float lee;
    private static final float LEE_CLOSES = 0.05F, LEE_OPENS = 0.12F;

    /** 0.1.11.445: whose place it takes now (its own, or one that is nearer: {@link WingmanSquad}); in a narrow passage the place on the owner's way instead. */
    WingmanEntity seat;
    @Nullable Vec3 column;

    /** The place of {@code slot} under the open sky, as this Wingman reckons the formation. */
    Vec3 open(ServerPlayer player, int slot) {
        double k = player.getHealth() < player.getMaxHealth() * 0.4F ? 0.6 : 1.0;
        boolean specialAir = ownerAirborne && !self.ground() && ManeuverMode.isArmed(player);
        float yaw = Float.isNaN(formationYaw) ? player.getYRot() : formationYaw;
        Vec3 at = Double.isNaN(ownerFloor) ? player.position() : new Vec3(player.getX(), ownerFloor, player.getZ()), v = self.upkeep.speedStarved ? Vec3.ZERO : ownerVelocity;
        return specialAir ? WingmanFlight.place3D(player.position(), yaw, v, ManeuverMode.bankRollOf(player), slot, k, brakeScatter, lee) : WingmanFlight.place(at, yaw, v, slot, k);
    }

    /**
     * Escort place of this Wingman: behind and to the side of the owner, at shoulder height; 0.1.11.51 (F2): with speed it
     * follows the flight direction and opens into a V ({@link WingmanFlight#place}); in airborne Special Maneuver V2 flight
     * it tilts in 3D pitch &amp; bank roll and scatters onto combat flanking arcs on Palm Air-Brake ({@link WingmanFlight#place3D}).
     */
    Vec3 place(ServerPlayer player) {
        boolean fresh = formationYawAt != self.tickCount;
        boolean specialAir = ownerAirborne && !self.ground() && ManeuverMode.isArmed(player);
        if (fresh) {   // 0.1.11.319 (R3)
            formationYawAt = self.tickCount;
            float view = player.getYRot();
            // 0.1.11.322 (S4): an owner standing and looking round keeps the formation where it is; it turns after the view has
            // been far off for a second, or when the owner moves (it circled the owner with every look before)
            boolean moving = ownerStill < FORMATION_HOLD_STILL;
            float off = Float.isNaN(formationYaw) ? 0 : Math.abs(Mth.wrapDegrees(view - formationYaw));
            viewOffTicks = off > FORMATION_REANCHOR ? viewOffTicks + 1 : 0;
            if (Float.isNaN(formationYaw)) formationYaw = view;
            else if (moving || viewOffTicks >= FORMATION_REANCHOR_TICKS || formationTurning) {
                formationTurning = !moving && off > 2;   // a re-anchor turns all the way round once it has started
                formationYaw = Mth.approachDegrees(formationYaw, view, FORMATION_TURN);
            }
            float wantScatter = specialAir && ManeuverMode.airBraking(player) ? 1.0F : 0.0F;
            brakeScatter += (wantScatter - brakeScatter) * (wantScatter > brakeScatter ? 0.35F : 0.12F);
            if (brakeScatter < 0.005F) brakeScatter = 0F;
            boolean line = specialAir && wantScatter == 0 && ManeuverMode.inPhaseWake(player);
            lee = Mth.clamp(lee + (line ? LEE_CLOSES : -LEE_OPENS), 0, 1);
        }
        Vec3 at = Double.isNaN(ownerFloor) ? player.position() : new Vec3(player.getX(), ownerFloor, player.getZ());
        if (column != null && !ownerAirborne) return column.add(0, 0.1, 0);
        Vec3 post = open(player, seat.slot);   // 0.1.8.4: tighter when the owner is below 40 % health
        // Low-ceiling / doorway crouch: if the shoulder-height post hits a roof, drop to the owner's level. 0.1.11.322 (S11): the
        // change waits a few ticks and eases over half a second (the squad bobbed under every tree and door frame)
        Vec3 low = new Vec3(post.x, at.y + 0.25, post.z);
        if (fresh) {
            boolean want = !WingmanTactics.free(self.level(), post) && WingmanTactics.free(self.level(), low);
            crouchVote = want == crouchWant ? 0 : crouchVote + 1;
            if (crouchVote >= CROUCH_VOTE || want && !WingmanTactics.free(self.level(), post.lerp(low, crouchMix))) { crouchWant = want; crouchVote = 0; }
            crouchMix = (float) Mth.clamp(crouchMix + (crouchWant ? CROUCH_EASE : -CROUCH_EASE), 0, 1);
        }
        return crouchMix <= 0 ? post : post.lerp(low, crouchMix);
    }

    /** 0.1.11.322 (S4): ticks the owner stands before the formation holds its heading; view offset and time that re-anchor it. */
    static final int FORMATION_HOLD_STILL = 10, FORMATION_REANCHOR_TICKS = 20;
    static final float FORMATION_REANCHOR = 75;
    private int viewOffTicks;
    private boolean formationTurning;
    /** 0.1.11.322 (S11): ticks a ceiling change must last, and the share of the crouch eased in per tick. */
    static final int CROUCH_VOTE = 4;
    static final float CROUCH_EASE = 0.1F;
    private boolean crouchWant;
    private int crouchVote;
    private float crouchMix;
}
