// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime;

import java.lang.reflect.Method;
import net.neoforged.bus.EventBus;
import net.neoforged.bus.ListenerList;
import net.neoforged.bus.api.Event;
import net.neoforged.neoforge.common.NeoForge;

/**
 * 0.1.11.437: whether anyone listens to a kind of event. The bus has no public question for that, and an overclocked machine
 * posted 64 events a tick to nobody. When the inside of the bus is not as expected the answer is always "yes".
 */
public final class EventAudience {
    private final Class<? extends Event> kind;
    private boolean asked;
    /** The bus keeps one list per kind of event for good and adds later listeners to it. */
    private ListenerList listeners;

    public EventAudience(Class<? extends Event> kind) { this.kind = kind; }

    /** False only when a post of this kind now would reach no listener. */
    public boolean any() {
        if (!asked) {
            asked = true;
            try {
                Method list = EventBus.class.getDeclaredMethod("getListenerList", Class.class);
                list.setAccessible(true);
                listeners = (ListenerList) list.invoke(NeoForge.EVENT_BUS, kind);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError other) {
                listeners = null;
            }
        }
        return listeners == null || listeners.getListeners().length > 0;
    }
}
