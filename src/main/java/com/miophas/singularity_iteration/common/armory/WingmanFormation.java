// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.armory.mind.Wing;
import com.miophas.singularity_iteration.common.suit.ManeuverMode;

/** A Wingman's place beside its owner (0.1.11.422, out of WingmanEntity): the owner's motion as the squad follows it, the place in the formation, and the distance kept from the others. */
public final class WingmanFormation {
    private final WingmanEntity self;

    WingmanFormation(WingmanEntity self) { this.self = self; }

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
        airborneFor = ownerAirborne ? airborneFor + 1 : 0;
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

    /** 0.1.11.445: which place of the formation it takes now ({@link WingmanSquad}), below 0 when it does not fly in it; in a narrow passage the place on the owner's way instead. */
    int seat = -1;
    @Nullable Vec3 column;

    /**
     * 0.1.11.450: what the owner does, for the one formation of the squad ({@link Wing}): each Wingman reckoned it by itself before. A
     * walk, a jump and a step off a ledge are followed on the level; a flight, a glide and a fall as they go.
     */
    /** 0.1.11.466: how much farther off the places are while pieces of a suit fly in between. */
    private static final double ROOM = 1.45;

    Wing.Moves moves(ServerPlayer player) {
        boolean special = ownerAirborne && ManeuverMode.isArmed(player), brakes = special && ManeuverMode.airBraking(player);
        Vec3 at = ownerAirborne || Double.isNaN(ownerFloor) ? player.position() : new Vec3(player.getX(), ownerFloor, player.getZ());
        Vec3 v = ownerAirborne && airborneFor > 6 ? ownerVelocity : new Vec3(ownerVelocity.x, 0, ownerVelocity.z);
        return new Wing.Moves(WingmanGround.v3(at), WingmanGround.v3(v), WingmanGround.v3(Vec3.directionFromRotation(0, player.getYRot())), special ? ManeuverMode.bankRollOf(player) : 0,
            ownerStill >= FORMATION_HOLD_STILL, brakes, special && !brakes && ManeuverMode.inPhaseWake(player), player.getHealth() < player.getMaxHealth() * 0.4F ? 0.6 : SuitCall.dressing(player) ? ROOM : 1);
    }

    private int airborneFor;

    /**
     * Escort place of this Wingman, as the squad's formation has it ({@link WingmanSquad#seat}). Under a low roof or in a doorway it
     * comes down to the owner's level.
     */
    Vec3 place(ServerPlayer player) {
        boolean fresh = formationYawAt != self.tickCount;
        if (fresh) {   // 0.1.11.319 (R3): what its head is turned by; the places have a heading of their own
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
        }
        WingmanSquad squad = WingmanSquad.of(player).think(player);
        ownPace = null;
        if (column != null && (!ownerAirborne || squad.shaft())) return column.add(0, 0.1, 0);
        int n = seat >= 0 ? seat : self.slot;
        Vec3 post = squad.seat(self, player, n);
        if (ownerAirborne) ownPace = squad.pace(n);
        // Low-ceiling / doorway crouch: if the shoulder-height post hits a roof, drop to the owner's level. 0.1.11.322 (S11): the
        // change waits a few ticks and eases over half a second (the squad bobbed under every tree and door frame)
        double floor = Double.isNaN(ownerFloor) ? player.getY() : ownerFloor;
        Vec3 low = new Vec3(post.x, floor + 0.25, post.z);
        if (fresh) {
            boolean want = !WingmanTactics.free(self.level(), post) && WingmanTactics.free(self.level(), low);
            crouchVote = want == crouchWant ? 0 : crouchVote + 1;
            if (crouchVote >= CROUCH_VOTE || want && !WingmanTactics.free(self.level(), post.lerp(low, crouchMix))) { crouchWant = want; crouchVote = 0; }
            crouchMix = (float) Mth.clamp(crouchMix + (crouchWant ? CROUCH_EASE : -CROUCH_EASE), 0, 1);
        }
        return given = crouchMix <= 0 ? post : post.lerp(low, crouchMix);
    }

    /** The place it was given last, and how that moves; null: as the owner does. */
    @Nullable private Vec3 given, ownPace;

    /** 0.1.11.450: the velocity to have at {@code post}: that of its place in the formation, else the owner's. */
    Vec3 pace(Vec3 post) {
        if (post == given && ownPace != null) return ownPace;
        return ownerAirborne ? ownerVelocity : new Vec3(ownerVelocity.x, 0, ownerVelocity.z);   // 0.1.11.322 (S5)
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
