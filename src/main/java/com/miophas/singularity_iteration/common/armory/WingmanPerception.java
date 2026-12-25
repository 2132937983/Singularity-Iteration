// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.armory.mind.Contact.Sight;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.223 (cave overhaul G4, decisions four A and five A): what a Wingman knows about the creatures round its owner.
 *
 * <p>A creature is a target only when it is <em>known</em>: somebody of the squad or the owner sees it, or it goes for one of them and
 * is near enough to be heard. Out of sight, it is remembered at the place it was last seen, less and less surely.
 *
 * <p>0.1.11.445: the squad has one common picture ({@link com.miophas.singularity_iteration.common.armory.mind.Picture}); it was one for
 * each Wingman, and each cast its own rays. This is one Wingman's view of it. A creature that goes for the owner behind rock is no
 * longer followed by its true place: it is where it can be heard, or where it was last.
 */
public final class WingmanPerception {
    public static final int REACH_TICKS = 40, REACH_EVERY = 10;
    /** Cells one search for a way to a creature nobody sees may look at (fewer than a flight path's: it only has to tell whether there is one). */
    public static final int REACH_NODES = 900;

    /** One known creature: where it is, or was when it was last seen or heard; whether somebody sees it now. */
    public record Contact(Vec3 pos, boolean visible) { }

    private final WingmanEntity w;

    WingmanPerception(WingmanEntity w) { this.w = w; }

    /** What is known of {@code e}, or null when it is not known. */
    @Nullable public Contact contact(LivingEntity e) {
        WingmanSquad s = WingmanSquad.of(w);
        var c = s == null ? null : s.mind.picture.get(e.getId());
        if (c == null) return null;
        boolean seen = c.seenAt() >= s.lookedAt() && !c.sight().is(Sight.HEARD);
        return new Contact(seen ? e.position() : WingmanGround.vec(c.where(s.now())), seen);
    }

    public boolean known(LivingEntity e) { return contact(e) != null; }

    /** Looks round, with all the eyes of the squad, when it is time to. */
    void update(ServerPlayer owner, Vec3 around, double range) { WingmanSquad.of(owner).think(owner).look(owner, around, range, w.level().getGameTime()); }

    /** It was not where it was thought to be. */
    void forget(LivingEntity e) {
        WingmanSquad s = WingmanSquad.of(w);
        if (s != null) s.mind.picture.notThere(e.getId(), s.now());
    }

    /** True when it is no use going there: nobody knows it, or no way leads to it. */
    boolean rejects(LivingEntity e) {
        WingmanSquad s = WingmanSquad.of(w);
        return s == null || !known(e) || e instanceof Mob m && !contact(e).visible() && s.apart(m);
    }

    /** True when it is known, but nobody sees it now: it is looked for where it was last seen or heard. */
    boolean lost(LivingEntity e) {
        Contact c = contact(e);
        return c != null && !c.visible;
    }
}
