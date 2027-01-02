// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.bastion;

import com.miophas.singularity_iteration.common.advent.Curve;
import com.miophas.singularity_iteration.common.bastion.view.Gaze;
import com.miophas.singularity_iteration.common.client.render.IrisCompat;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import org.joml.Matrix4f;

/**
 * 0.1.11.478: the stage of a view that draws the world back: how far it is open. Two views use it, the lattice view
 * ({@link SightView}) and the grid view ({@link GridSightView}); only one is open at a time, and one takes over from the other
 * without the world coming forward in between.
 */
public final class SightStage {
    private static final float OPEN_MS = 750, SHUT_MS = 320;
    static final SightStage LATTICE = new SightStage(), GRID = new SightStage();

    private boolean open;
    private long since = Long.MIN_VALUE / 2;

    private SightStage() { }

    boolean isOpen() { return open; }

    /** 0..1: how far it is open. */
    float amount() {
        float k = (Util.getMillis() - since) / (open ? OPEN_MS : SHUT_MS);
        return open ? Math.min(1, k) : Math.max(0, 1 - k);
    }

    /** False when nobody is there to look. */
    boolean open() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.player.isSpectator()) return false;
        SightStage other = this == GRID ? LATTICE : GRID;
        float amount = Math.max(amount(), other.amount());
        if (other.open) { if (other == GRID) GridSightView.close(); else SightView.close(); }
        other.end();
        open = true;
        since = Util.getMillis() - (long) (amount * OPEN_MS);
        mc.getSoundManager().play(SimpleSoundInstance.forUI(mio_icif_sounds.ARMORY_PULSE.get(), 1.4F, .25F));
        return true;
    }

    void shut() {
        if (!open) return;
        float amount = amount();
        open = false;
        since = Util.getMillis() - (long) ((1 - amount) * SHUT_MS);
    }

    /** At once: the world is gone. */
    void end() { open = false; since = Long.MIN_VALUE / 2; }

    /** True while the world is drawn back, also on the way there and out of it: what is to stand out is drawn after that. */
    public static boolean dims() { return Math.max(LATTICE.amount(), GRID.amount()) > 0 && !IrisCompat.shaderPackInUse(); }

    /** The world steps back. Before all that is drawn for {@code WorldFxEvent}. */
    public static void world(Camera camera, Matrix4f projection, float partial) {
        SightStage now = GRID.amount() > LATTICE.amount() ? GRID : LATTICE;
        float k = now.amount();
        boolean calm = FcsClientConfig.flashScale() < 1 || !now.open;      // who wants no flashes gets no front that runs through the picture either
        SightWorld.run(camera, projection, partial, calm ? Curve.glide(k) : 1, calm ? 1e6F : Gaze.front(k));
    }
}
