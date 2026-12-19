package sitest.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.miophas.singularity_iteration.common.client.state.ClientState;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Each life of the client's static state ends at its own moment and at no other (0.1.11.419). */
class ClientStateTest {
    @Test
    void eachLifeEndsAtItsOwnMoment() {
        List<String> level = ClientState.perLevel(new ArrayList<>()), session = ClientState.perSession(new ArrayList<>()),
            reload = ClientState.perReload(new ArrayList<>());
        for (var list : List.of(level, session, reload)) list.add("x");
        ClientState.endLevel();
        assertEquals(List.of(0, 1, 1), List.of(level.size(), session.size(), reload.size()));
        level.add("y");
        ClientState.endSession();
        assertEquals(List.of(1, 0, 1), List.of(level.size(), session.size(), reload.size()));
        ClientState.reloaded();
        assertEquals(List.of(1, 0, 0), List.of(level.size(), session.size(), reload.size()));
        // the registration stays: the next world is cleaned up too
        ClientState.endLevel();
        assertTrue(level.isEmpty());
    }

    @Test
    void valuesEndBeforeTheTableIsEmptied() {
        var sounds = new HashMap<Integer, String>();
        var ended = new ArrayList<String>();
        assertSame(sounds, ClientState.perLevel(sounds, v -> { assertTrue(sounds.containsValue(v)); ended.add(v); }));
        sounds.put(1, "drill");
        ClientState.endLevel();
        ClientState.endLevel();
        assertEquals(List.of("drill"), ended);
        assertTrue(sounds.isEmpty());
    }
}
