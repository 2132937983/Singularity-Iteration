// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.registry;

import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * For the GUI lab only (tools/gui_lab/README.md), in front of the class of the mod on its class path: the names of the sounds a
 * window asks for, without the registry that needs a started game. It is in no JAR.
 */
public final class mio_icif_sounds {
    private mio_icif_sounds() {}

    public static final DeferredHolder<SoundEvent, SoundEvent> UI_CLICK = null, UI_CLOSE = null, UI_FILTER = null, UI_REJECT = null, UI_SELECT = null, UI_SLIDER = null, UI_TAB = null, UI_TOGGLE = null;
}
