// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.screen.control;

import com.miophas.singularity_iteration.common.client.state.ClientState;
import java.util.HashMap;
import java.util.Map;

/**
 * 0.1.11.446: where the player was in a screen (page, list position, filter), until logout. A screen reads its places when it
 * is made and writes them when it goes. The names begin with the screen's own.
 */
public final class Recall {
    private static final Map<String, Object> PLACES = ClientState.perSession(new HashMap<>());

    private Recall() {}

    public static int number(String place, int first) { return PLACES.get(place) instanceof Integer i ? i : first; }

    public static String text(String place, String first) { return PLACES.get(place) instanceof String s ? s : first; }

    public static void keep(String place, Object value) { PLACES.put(place, value); }
}
