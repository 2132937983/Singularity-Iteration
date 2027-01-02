// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.bastion;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.advent.Route;
import com.miophas.singularity_iteration.common.armory.ArmorShowcaseBlockEntity;
import com.miophas.singularity_iteration.common.armory.ArmoryPiece;
import com.miophas.singularity_iteration.common.armory.Bay;
import com.miophas.singularity_iteration.common.armory.SuitCall;
import com.miophas.singularity_iteration.common.armory.mio_icif_armory;
import com.miophas.singularity_iteration.common.bastion.cube.Berth;
import com.miophas.singularity_iteration.common.bastion.plan.Berthing;
import com.miophas.singularity_iteration.common.client.render.IrisCompat;
import com.miophas.singularity_iteration.common.client.render.WorldFxEvent;
import com.miophas.singularity_iteration.common.client.bastion.LatticePainter;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.bastion.view.Ink;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import org.joml.Matrix4f;

/**
 * 0.1.11.488 (BASTION IV): what the units of a bay do ({@link Berth}), from what the server says of it ({@link Berthing.Task}) and who is there. A suit that has just come is looked
 * through before anything is done to it; one that lacks nothing is held, and let go of when somebody steps up to it.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class BerthView {
    private static final Map<ArmorShowcaseBlockEntity, BerthView> ALL = ClientState.perReload(ClientState.perLevel(new WeakHashMap<>()));
    private static final double NEAR = 2.6, FAR = 40;
    /** How many bays may begin something in one tick: each of them works out which unit goes where, and a hall has fifty. */
    private static final int MANY = 8;
    private static long turn = Long.MIN_VALUE;
    private static int turns;
    /** How long a suit that came is looked through, ticks; so long it may be out of sight and is still where it was. */
    private static final int LOOKS = 50, GONE = 5;

    private final Berth berth;
    private final double origin;
    private long tick = Long.MIN_VALUE, came = Long.MIN_VALUE / 2;
    private boolean held;

    private BerthView(boolean wall, double now) { berth = new Berth(wall); origin = now - 1; held = true; }

    /** Every picture in which the bay is in sight. there: a suit hangs here; comes: parts of it are on their way here. */
    public static void step(ArmorShowcaseBlockEntity store, ClientLevel level, Bay bay, boolean there, boolean comes) {
        long now = level.getGameTime();
        BerthView v = ALL.computeIfAbsent(store, s -> new BerthView(s.isDock(), now));
        if (v.tick == now) return;
        boolean first = v.tick == Long.MIN_VALUE;
        v.tick = now;
        if (there && !v.held) v.came = now;
        v.held = there;
        Berthing.Task task = store.task();
        ItemStack chest = store.display().get(ArmoryPiece.CHEST.column());
        if (chest.isEmpty()) for (ArmoryPiece p : ArmoryPiece.COLUMNS) if (chest.isEmpty()) chest = store.display().get(p.column());
        Route r = SuitCall.route(chest, SuitCall.eclipse(chest));
        int kind = !there ? v.kind : r == Route.ECLIPSE ? 2 : r == Route.QUANTUM ? 1 : 0;
        v.kind = kind;
        Berth.State s;
        if (!there) s = comes || task == Berthing.Task.COMES ? Berth.State.AWAIT : Berth.State.EMPTY;
        else if (comes) s = Berth.State.AWAIT;
        else if (now - v.came < LOOKS) s = Berth.State.SCAN;
        else if (task == Berthing.Task.TENDS) s = Berth.State.TEND;
        else s = level.getNearestPlayer(bay.feet().x, bay.feet().y + 1, bay.feet().z, NEAR, false) != null ? Berth.State.READY : Berth.State.HOLD;
        float at = (float) (now - v.origin);
        if (first) { v.berth.was(s, kind, at); return; }
        if (v.berth.is(s, kind)) return;
        if (turn != now) { turn = now; turns = 0; }
        if (turns++ < MANY) v.berth.set(s, kind, at);      // else in the next tick
    }
    private int kind;

    @SubscribeEvent
    static void draw(WorldFxEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || ALL.isEmpty() && VaultView.ALL.isEmpty() || IrisCompat.isShadowPass()) return;
        Camera camera = event.getCamera();
        Vec3 eye = camera.getPosition();
        long tick = mc.level.getGameTime();
        double now = tick + (double) event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Ink ink = new Ink(Math.floor(eye.x), Math.floor(eye.y), Math.floor(eye.z));
        for (Map.Entry<ArmorShowcaseBlockEntity, BerthView> e : ALL.entrySet()) {
            ArmorShowcaseBlockEntity store = e.getKey();
            BerthView v = e.getValue();
            BlockPos p = store.getBlockPos();
            if (store.isRemoved() || store.getLevel() != mc.level || tick - v.tick > GONE || p.distToCenterSqr(eye) > FAR * FAR) continue;
            Bay bay = store.bay();
            if (bay == null) continue;
            boolean wall = store.isDock();
            Matrix4f m = new Matrix4f().translate((float) (p.getX() + .5 + (wall ? bay.x() * .5 : 0) - ink.ox), (float) (p.getY() + (wall ? .5 : 1) - ink.oy), (float) (p.getZ() + .5 + (wall ? bay.z() * .5 : 0) - ink.oz))
                .rotateY((float) Math.toRadians(-bay.yaw()));
            v.berth.ink(ink, m, (float) (now - v.origin));
        }
        for (Map.Entry<mio_icif_armory, VaultView> e : VaultView.ALL.entrySet())
            if (!e.getKey().isRemoved() && e.getKey().getLevel() == mc.level && e.getKey().getBlockPos().distToCenterSqr(eye) < FAR * FAR && Ajar.open(e.getKey().getBlockPos())) e.getValue().ink(e.getKey(), now, ink);
        LatticePainter.paint(ink, List.of(), event.getPoseStack(), mc.renderBuffers().bufferSource(), camera);
    }
}
