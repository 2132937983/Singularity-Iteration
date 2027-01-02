// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.lattice;

import com.miophas.singularity_iteration.common.client.lattice.SightMachines.Machine;
import com.miophas.singularity_iteration.common.lattice.view.Entry;
import com.miophas.singularity_iteration.common.lattice.view.Hush;
import com.miophas.singularity_iteration.common.lattice.view.Hush.Say;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.486 (LATTICE): what the lattice sounds like, all of it in one place. The recordings are those of the screens of this mod, quieter; what lies somewhere is heard from there, so one
 * hears in which direction the machines are and where something stands still. {@link Hush} decides what may be said.
 */
final class LatticeVoice {
    /** Blocks from the ear at which a thing far away is heard: its direction counts, not how far it is. */
    private static final double NEAR = 4;

    private final Hush hush = new Hush();
    private final List<Machine> nodes = new ArrayList<>();
    /** The machines that worked when one last looked; null: nobody has looked since the view opened. */
    @Nullable private Set<BlockPos> fine;

    void opens(Minecraft mc, Entry.Pace pace, List<Machine> all, boolean fight) {
        fine = null;
        nodes.clear();
        // the nearest one of each direction
        int seen = 0;
        for (Machine m : all) {
            if (nodes.size() >= Hush.nodes(pace)) break;
            Vec3 way = m.at.getCenter().subtract(mc.player.getEyePosition());
            int side = 1 << (int) ((Math.atan2(way.z, way.x) / Math.PI + 1) * 3.999);
            if ((seen & side) != 0) continue;
            seen |= side;
            nodes.add(m);
        }
        say(mc, pace == Entry.Pace.FIRST ? Say.WAKE : Say.OPEN, null, fight);
    }

    /** Once a tick while it is open. */
    void tick(Minecraft mc, Entry entry, SightMachines machines, boolean calm, boolean fight, boolean look) {
        long now = Util.getMillis();
        float front = entry.front(now, calm);
        Vec3 eye = mc.player.getEyePosition();
        nodes.removeIf(m -> {
            Vec3 way = m.at.getCenter().subtract(eye);
            if (front < Math.max(Math.abs(way.x), Math.max(Math.abs(way.y), Math.abs(way.z)))) return false;
            say(mc, Say.NODE, m.at, fight);
            return true;
        });
        if (!look || entry.amount(now) < 1) return;
        Set<BlockPos> works = new HashSet<>();
        Machine fault = null;
        for (Machine m : machines.all()) {
            if (!m.stands()) works.add(m.at);
            else if (fault == null && (fine == null || fine.contains(m.at))) fault = m;
        }
        fine = works;
        if (fault != null) say(mc, Say.TROUBLE, fault.at, fight);
    }

    void say(Minecraft mc, Say what, @Nullable BlockPos from, boolean fight) {
        if (mc.player == null || !hush.may(what, Util.getMillis(), fight)) return;
        switch (what) {
            case WAKE -> play(mc, mio_icif_sounds.TERMINAL_CONNECT, .84F, .4F, from);
            case OPEN -> play(mc, mio_icif_sounds.UI_OPEN, .9F, .4F, from);
            case SHUT -> play(mc, mio_icif_sounds.UI_CLOSE, .9F, .3F, from);
            case SENT -> play(mc, mio_icif_sounds.UI_CONFIRM, 1, .45F, from);
            case AGAIN -> play(mc, mio_icif_sounds.UI_FILTER, .9F, .5F, from);
            case NEXT -> play(mc, mio_icif_sounds.UI_PAGE, 1.05F, .35F, from);
            case LOST -> play(mc, mio_icif_sounds.TERMINAL_DISCONNECT, .9F, .35F, from);
            case BACK -> play(mc, mio_icif_sounds.TERMINAL_CONNECT, 1, .35F, from);
            case TROUBLE -> play(mc, mio_icif_sounds.TERMINAL_ISOLATE, .8F, .5F, from);
            case FOCUS -> play(mc, mio_icif_sounds.UI_SELECT, .95F, .25F, from);
            case NODE -> play(mc, mio_icif_sounds.UI_SLIDER, .92F, .4F, from);
        }
    }

    private static void play(Minecraft mc, Supplier<SoundEvent> what, float pitch, float loud, @Nullable BlockPos from) {
        if (from == null) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(what.get(), pitch, loud));
            return;
        }
        Vec3 ear = mc.gameRenderer.getMainCamera().getPosition(), way = from.getCenter().subtract(ear);
        Vec3 at = way.length() > NEAR ? ear.add(way.normalize().scale(NEAR)) : from.getCenter();
        mc.getSoundManager().play(new SimpleSoundInstance(what.get(), SoundSource.MASTER, loud * 1.3F, pitch, RandomSource.create(), at.x, at.y, at.z));
    }
}
