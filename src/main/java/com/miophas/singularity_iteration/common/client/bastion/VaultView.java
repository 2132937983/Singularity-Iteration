// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.bastion;

import com.miophas.singularity_iteration.common.armory.ArmoryBlock;
import com.miophas.singularity_iteration.common.armory.mio_icif_armory;
import com.miophas.singularity_iteration.common.bastion.cube.Cell;
import com.miophas.singularity_iteration.common.bastion.cube.Face;
import com.miophas.singularity_iteration.common.bastion.cube.Swarm;
import com.miophas.singularity_iteration.common.bastion.cube.Vault;
import com.miophas.singularity_iteration.common.bastion.view.Heed;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.bastion.view.Ink;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.488 (BASTION IV): what one sees of an Armory that opens ({@link Vault}). It is a whole block until it has a reason: something leaves it or comes home, it mends, a unit goes in,
 * or its owner stands before it. The roof goes first, the units follow; and the units are home before the roof shuts.
 */
public final class VaultView {
    static final Map<mio_icif_armory, VaultView> ALL = ClientState.perReload(ClientState.perLevel(new WeakHashMap<>()));
    /** Somebody this near is shown what is in it; blocks. */
    private static final double NEAR = 3.5;
    private static final float STAYS = 12, MOVES = 12, FREE = .45F;

    private static final List<Face> LEFT = Vault.lid(false), RIGHT = Vault.lid(true), LOCK = Vault.lock();
    /** The light its roof has while it is shut, and when that was asked. */
    private final int[][] wall = new int[3][];
    private long lit = Long.MIN_VALUE / 2;

    private void lights(mio_icif_armory a, Matrix4f m) {
        if (!(a.getLevel() instanceof ClientLevel level) || Math.abs(level.getGameTime() - lit) < WallLight.AGAIN) return;
        lit = level.getGameTime();
        for (int i = 0; i < 3; i++) wall[i] = WallLight.of(level, i == 0 ? LEFT : i == 1 ? RIGHT : LOCK, Cell.UP, a.getBlockPos(), new Matrix4f().translation(.5F, 1, .5F).mul(m).mul(i < 2 ? Vault.lidAt(i == 1, 0) : Vault.lockAt(0)), Cell.UP);
    }
    /** Round the small picture of a suit over the roof, and round what goes through it in its own size; from the middle of the top. */
    public static final float FOOT = .3F;
    private static final Vector3f LO = new Vector3f(-.36F, FOOT, -.36F), HI = new Vector3f(.36F, FOOT + .96F, .36F), WIDE_LO = new Vector3f(-.48F, .3F, -.42F), WIDE_HI = new Vector3f(.48F, 1.5F, .42F);

    private enum How { REST, TABLE, WORKS, PASSES }

    private How how = How.REST;
    private final Swarm.Flock flock = new Swarm.Flock(Vault.rest(), .25F);
    private float open, began = -1000;
    private double last = Double.NaN, stays = Double.NEGATIVE_INFINITY, origin;
    private long tick = Long.MIN_VALUE;
    private boolean near;
    private final Heed heed = new Heed();

    public static VaultView of(mio_icif_armory a) { return ALL.computeIfAbsent(a, k -> new VaultView()); }

    /** How far the units have made room for the picture of a suit, 0..1. */
    public float shows() { return how == How.TABLE || how == How.WORKS ? Math.min(1, Math.max(0, (now(last) - began) / MOVES)) : 0; }

    /** Time from when it was seen first: a world is too old for the steps of a picture. */
    private float now(double now) { return (float) (now - origin); }

    /** powered: it can show and mend. passes: how far its roof is open for what goes through it. */
    public void step(mio_icif_armory a, boolean powered, boolean works, float passes, double now) {
        if (!(a.getLevel() instanceof ClientLevel level)) return;
        if (Double.isNaN(last) || now < last) { last = now; origin = now - 1; }
        float dt = (float) Math.min(40, now - last);
        last = now;
        if (level.getGameTime() != tick) {
            tick = level.getGameTime();
            BlockPos p = a.getBlockPos();
            near = heed.step(powered && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty() && GearWallView.wanted(level, p.getX() + .5, p.getY() + .9, p.getZ() + .5, 1, 0, 0, NEAR), 1);
        }
        How want = passes > 0 ? How.PASSES : works && near ? How.WORKS : near ? How.TABLE : How.REST;
        boolean home = how == How.REST && !flock.busy(now(now));
        if (open > 0 && !Ajar.open(a.getBlockPos())) open = dt = 0;      // one looked away for so long that the block was shut: it opens once more
        float was = open;
        open = want != How.REST || !home ? Math.min(1, open + dt / Vault.TICKS) : Math.max(0, open - dt / Vault.TICKS);
        open = Math.max(open, passes);
        if (want == How.REST || open > FREE) turn(want, now(now));
        if (open > 0 || was > 0) stays = now + STAYS;
        Ajar.shows(a.getBlockPos(), open > 0);
        if (dt < 5) BaseSound.roof(level, Vec3.atBottomCenterOf(a.getBlockPos()).add(0, 1, 0), was, open);
    }

    private void turn(How to, float now) {
        if (to == how) return;
        how = to;
        began = now;
        Swarm.Figure f = switch (to) {
            case REST -> { float[] p = Vault.rest(); yield t -> p; }
            case TABLE -> { float[] p = Vault.holds(LO, HI); yield t -> p; }
            case PASSES -> { float[] p = Vault.holds(WIDE_LO, WIDE_HI); yield t -> p; }
            case WORKS -> t -> Vault.scans(LO, HI, FOOT + .5F - .42F * (float) Math.cos(t / 40), t / 4);
        };
        flock.go(f, now, to == How.PASSES ? 8 : MOVES, .45F, to == How.REST ? .25F : to == How.WORKS ? 1 : .6F);
    }

    /** The middle of the top of the block is 0 0 0, its window looks to +z. */
    private static Matrix4f space(mio_icif_armory a) { return new Matrix4f().rotateY((float) Math.toRadians(-a.getBlockState().getValue(ArmoryBlock.FACING).toYRot())); }

    /** In the space of the block entity. ready: of each suit, below 0: there is none. */
    public void draw(mio_icif_armory a, float[] ready, PoseStack pose, MultiBufferSource buffers, int light) {
        boolean roof = open > 0 || last < stays, bars = false;
        for (float r : ready) bars |= r >= 0;
        if (!roof && !bars) return;
        pose.pushPose();
        pose.translate(.5, 1, .5);
        Matrix4f m = space(a);
        VertexConsumer vc = CubePen.begin(buffers);
        for (int i = 0; i < ready.length; i++) if (ready[i] >= 0) CubePen.draw(Vault.bar(i, ready[i]), pose.last(), m, vc, light);
        if (roof) {
            Matrix4f r = new Matrix4f(m);
            if (open < 1) lights(a, m);
            if (open <= 0) r.translate(0, -.0015F, 0);      // the block covers them as soon as it is whole again
            CubePen.draw(LEFT, wall[0], 1 - open, pose.last(), new Matrix4f(r).mul(Vault.lidAt(false, open)), vc, light);
            CubePen.draw(RIGHT, wall[1], 1 - open, pose.last(), new Matrix4f(r).mul(Vault.lidAt(true, open)), vc, light);
            if (open < .3F) CubePen.draw(LOCK, wall[2], 1 - open, pose.last(), new Matrix4f(r).mul(Vault.lockAt(open)), vc, light);
        }
        pose.popPose();
    }

    void ink(mio_icif_armory a, double now, Ink ink) {
        if (open <= 0) return;
        BlockPos p = a.getBlockPos();
        flock.ink(ink, space(a).translateLocal((float) (p.getX() + .5 - ink.ox), (float) (p.getY() + 1 - ink.oy), (float) (p.getZ() + .5 - ink.oz)), now(now));
    }
}
