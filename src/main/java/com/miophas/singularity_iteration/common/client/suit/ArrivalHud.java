// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.armory.ArmoryPiece;
import com.miophas.singularity_iteration.common.armory.ArmoryPieceEntity;
import com.miophas.singularity_iteration.common.client.advent.Fitting;
import com.miophas.singularity_iteration.common.client.advent.Fittings;
import com.miophas.singularity_iteration.common.client.hud.ArrivalFigure;
import com.miophas.singularity_iteration.common.client.hud.ArrivalFigure.Plate;
import com.miophas.singularity_iteration.common.client.hud.HudInk;
import com.miophas.singularity_iteration.common.client.hud.Visor;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/**
 * 0.1.11.467: what the wearer is told of the pieces that fly to him, read from the pieces themselves: {@link ArrivalFigure}. It comes up
 * when the first one is on its way (so the call was heard), and goes when the last one is home or the self-check has taken it over.
 */
public final class ArrivalHud {
    private ArrivalHud() {}

    private static final int PIECES = ArmoryPiece.VALUES.length;
    /** Ticks a plate flashes when it is home, and ticks the figure stays when all is done. */
    private static final int FRESH = 8, STAYS = 14, LOST = 24;

    private static final ArmoryPieceEntity[] COMES = new ArmoryPieceEntity[PIECES], GOES = new ArmoryPieceEntity[PIECES];
    /** The tick a piece came home, or was lost on its way; the slot of the hotbar a thing for the hand was called into. */
    private static final int[] HOME = new int[PIECES], GONE = new int[PIECES];
    private static final Plate[] PLATES = {new Plate(), new Plate(), new Plate(), new Plate()};
    private static int tick, hand = -1, since = -1, last = Integer.MIN_VALUE / 2;

    static { ClientState.onLevelEnd(ArrivalHud::clear); }

    private static void clear() {
        java.util.Arrays.fill(COMES, null);
        java.util.Arrays.fill(GOES, null);
        java.util.Arrays.fill(HOME, 0);
        java.util.Arrays.fill(GONE, 0);
        hand = since = -1;
        last = Integer.MIN_VALUE / 2;
    }

    /** Once a tick from every piece under way. */
    public static void see(ArmoryPieceEntity piece) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || piece.target() != player || piece.isRemoved()) return;
        int i = piece.piece().ordinal();
        if (piece.isReturn()) {
            if (piece.age(0) < 20) GOES[i] = piece;
            return;
        }
        if (COMES[i] != piece) {
            COMES[i] = piece;
            HOME[i] = GONE[i] = 0;
            if (piece.piece() == ArmoryPiece.MAINHAND) hand = player.getInventory().selected;
        }
    }

    static void tick() {
        tick++;
        boolean any = false;
        for (int i = 0; i < PIECES; i++) {
            ArmoryPieceEntity p = COMES[i];
            if (p != null) {
                if (HOME[i] == 0 && whole(p)) HOME[i] = tick;
                if (p.isRemoved()) {
                    if (HOME[i] == 0) {
                        if (p.isSeated()) HOME[i] = tick;
                        else GONE[i] = tick;      // it turned back, or there is no room for it
                    }
                    COMES[i] = null;
                } else if (HOME[i] == 0 || tick - HOME[i] < FRESH) any |= i < 4;
            }
            ArmoryPieceEntity g = GOES[i];
            if (g != null && (g.isRemoved() || g.age(0) >= 20)) GOES[i] = null;
            else any |= g != null && i < 4;
            any |= i < 4 && GONE[i] > 0 && tick - GONE[i] < LOST;
        }
        if (any) {
            if (since < 0) since = tick;
            last = tick;
        } else if (tick - last > STAYS) since = -1;
    }

    private static boolean whole(ArmoryPieceEntity p) {
        if (!p.isSeated()) return false;
        if (!p.piece().isArmor()) return true;
        Fitting f = Fittings.of(p);
        return f.way() == null ? p.since(0) >= p.plan().settle() : f.left(0) <= 0;
    }

    /** True while the figure stands. */
    public static boolean active() { return since >= 0; }

    /** {@code checked}: the self-check of the suit draws the figure now. */
    static void draw(HudInk ink, Visor.Frame f, boolean checked) {
        if (!FcsClientConfig.hudEnabled()) return;
        float now = tick + f.partial;
        hands(ink, f, now);
        if (since < 0 || checked) return;
        float left = -1;
        for (int i = 0; i < 4; i++) left = Math.max(left, plate(PLATES[i], i, f, now));
        float alpha = Math.min(1, (now - since) / 4) * Mth.clamp((last + STAYS - now) / 8, 0, 1);
        ArrivalFigure.draw(ink, ArrivalFigure.top(ink, f.view.h()), PLATES, f.order, left / 20, alpha);
    }

    /** Fills in one plate; the ticks until it is closed, or below 0. */
    private static float plate(Plate to, int i, Visor.Frame f, float now) {
        ArmoryPieceEntity p = COMES[i], g = GOES[i];
        float fresh = HOME[i] > 0 ? 1 - (now - HOME[i]) / FRESH : 0;
        if (p != null && HOME[i] == 0 && !p.isRemoved()) {
            float at = p.since(f.partial), settle = p.plan().settle();
            if (p.isSeated()) to.set(Plate.CLOSES, Fittings.of(p).share(f.partial), 0);
            else to.set(Plate.COMES, Mth.clamp(p.age(f.partial) / Math.max(1, p.duration()), 0, 1), 0);
            return Math.max(0, settle - at);
        }
        if (!f.player.getItemBySlot(ArmoryPiece.VALUES[i].slot).isEmpty() && (p != null || HOME[i] > 0 || g == null)) to.set(Plate.WORN, 1, Math.max(0, fresh));
        else if (g != null) to.set(Plate.GOES, Mth.clamp(g.age(f.partial) / 20, 0, 1), 0);
        else to.set(Plate.NONE, 0, GONE[i] > 0 ? Math.min(0, (now - GONE[i]) / LOST - 1) : 0);
        return -1;
    }

    /** What flies into a hand closes the frame of its slot. */
    private static void hands(HudInk ink, Visor.Frame f, float now) {
        for (ArmoryPiece piece : new ArmoryPiece[]{ArmoryPiece.MAINHAND, ArmoryPiece.OFFHAND}) {
            int i = piece.ordinal();
            ArmoryPieceEntity p = COMES[i];
            float fresh = HOME[i] > 0 ? 1 - (now - HOME[i]) / FRESH : 0;
            if ((p == null || HOME[i] > 0) && fresh <= 0) continue;
            float mid = f.guiW() / 2, x;
            if (piece == ArmoryPiece.MAINHAND) {
                if (hand < 0) continue;
                x = mid - 91 + hand * 20 + 1;
            } else x = f.player.getMainArm() == HumanoidArm.RIGHT ? mid - 91 - 29 + 1 : mid + 91 + 8;
            float done = fresh > 0 ? 1 : Mth.clamp(p.age(f.partial) / Math.max(1, p.duration()), 0, 1);
            ArrivalFigure.slot(ink, x, f.guiH() - 21, 20, done, Math.max(0, fresh), 1);
        }
    }

    /** Whether anything is to be drawn. */
    static boolean shows() {
        if (since >= 0) return true;
        for (int i = 4; i < PIECES; i++) if (COMES[i] != null || HOME[i] > 0 && tick - HOME[i] < FRESH) return true;
        return false;
    }
}
