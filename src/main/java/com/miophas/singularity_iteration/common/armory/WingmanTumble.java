// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 0.1.11.430: how a thrown body ({@link WingmanThrow}) is turned, on the client: it stands for the hit-stop, tumbles the way it
 * flies, comes to lie on its back or its front where it lands, and gets up again if it lives. It is only seen: the mob's own
 * place and box do not change.
 */
public final class WingmanTumble {
    /** Ticks it lies, and ticks it takes to get up. */
    static final int LIES = 7, RISES = 7;

    /** The turn about the body's middle, and how far it has sunk from standing to lying (0..1), a tick ago and now. */
    public final Quaternionf wasTurn = new Quaternionf(), turn = new Quaternionf();
    public float wasLow, low;
    private final Vector3f axis;
    private final float spin;
    private final boolean tall;
    private int hold, age, landed = -1;
    private Quaternionf lying;
    private boolean turned;

    /** {@code tall}: it stands on legs and lies down flat; a low broad body (a spider) ends on its feet or its back. */
    public WingmanTumble(Vec3 speed, int hold, boolean tall) {
        this.hold = hold;
        this.tall = tall;
        double flat = speed.horizontalDistance();
        this.axis = flat < 0.02 ? new Vector3f(1, 0, 0) : new Vector3f((float) (speed.z / flat), 0, (float) (-speed.x / flat));
        this.spin = (float) Math.min(0.42, 0.1 + 0.36 * flat);
    }

    /** 0.1.11.431: hit again in the air, it goes on from where it was turned. */
    public WingmanTumble from(WingmanTumble last) {
        turn.set(last.turn);
        wasTurn.set(last.turn);
        turned = last.age > 0 || last.turned;
        return this;
    }

    /** False while it still stands upright, in the hit-stop. */
    public boolean seen() { return hold <= 0 || turned; }

    public boolean landed() { return landed >= 0; }

    /** One tick: false when it stands again. */
    public boolean step(boolean onGround, boolean alive) {
        wasTurn.set(turn);
        wasLow = low;
        if (hold > 0) { hold--; return true; }
        age++;
        if (landed < 0) {
            if (!onGround || age < 3) {
                if (age < 60) turn.premul(new Quaternionf().rotationAxis(spin, axis.x, axis.y, axis.z)).normalize();
                if (age < 80) return true;
            }
            landed = 0;
            lying = lying(turn, tall);
        }
        landed++;
        if (!alive || landed <= LIES) {
            turn.slerp(lying, 0.45F);
            low += (1 - low) * 0.5F;
            return true;
        }
        float u = Math.min(1, (landed - LIES) / (float) RISES);
        u = u * u * (3 - 2 * u);
        turn.set(lying).slerp(new Quaternionf(), u);
        low = 1 - u;
        return landed < LIES + RISES;
    }

    /** The nearest way to lie to {@code turn}. */
    static Quaternionf lying(Quaternionf turn, boolean tall) {
        Vector3f up = turn.transform(new Vector3f(0, 1, 0));
        if (!tall) return new Quaternionf().rotationTo(up, new Vector3f(0, up.y >= 0 ? 1 : -1, 0)).mul(turn).normalize();
        Vector3f along = new Vector3f(up.x, 0, up.z);
        if (along.lengthSquared() < 1.0E-4F) along = turn.transform(new Vector3f(0, 0, 1)).mul(1, 0, 1);
        if (along.lengthSquared() < 1.0E-4F) along.set(1, 0, 0);
        return new Quaternionf().rotationTo(up, along.normalize()).mul(turn).normalize();
    }

    /** Blocks the middle of a body of {@code height} and {@code width} sinks by, as it lies now. */
    public float sink(float partial, float height, float width) {
        return tall ? (wasLow + (low - wasLow) * partial) * Math.max(0, height * 0.5F - width * 0.3F) : 0;
    }
}
