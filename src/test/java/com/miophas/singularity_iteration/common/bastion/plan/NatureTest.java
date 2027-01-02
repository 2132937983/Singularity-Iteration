// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.plan;

import com.miophas.singularity_iteration.common.bastion.plan.Nature.Care;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** What is plain may be taken without asking, so nothing that somebody has made his own may count as plain. */
class NatureTest {
    private static Care care(Set<String> components, Map<String, Boolean> data, Map<String, Integer> enchantments, boolean own) { return Nature.of(components, data, enchantments, own).care(); }

    @Test void useMakesNothingPrecious() {
        assertEquals(Care.PLAIN, care(Set.of(), Map.of(), Map.of(), true));
        assertEquals(Care.PLAIN, care(Set.of("minecraft:damage", "mio_icif:battery_energy", "minecraft:repair_cost"), Map.of(), Map.of(), true));
        assertEquals(Care.PLAIN, care(Set.of("minecraft:custom_data"), Map.of("mio_icif_home", true, "iridium_driller_mode", true, "DrillArea", true), Map.of(), true), "its number, and two switches");
    }

    @Test void enchantmentsAreKnownWithTheirLevels() {
        Nature n = Nature.of(Set.of("minecraft:enchantments"), Map.of(), Map.of("minecraft:efficiency", 5), false);
        assertEquals(Care.WORKED, n.care());
        assertEquals(5, n.traits().get("minecraft:efficiency"));
    }

    @Test void whateverElseIsOnItIsSomebodys() {
        for (String c : new String[]{"minecraft:custom_name", "minecraft:lore", "minecraft:trim", "minecraft:dyed_color", "minecraft:unbreakable", "minecraft:attribute_modifiers",
            "mio_icif:suit_modules", "mio_icif:suit_palette", "mio_icif:blade_core", "tconstruct:tool_data", "null"}) {
            assertEquals(Care.UNIQUE, care(Set.of(c), Map.of(), Map.of(), true), c);
            assertEquals(Care.UNIQUE, care(Set.of(c, "minecraft:enchantments"), Map.of(), Map.of("minecraft:mending", 1), false), c);
        }
    }

    @Test void aThingOfAnotherModIsNotJudgedByItsData() {
        assertEquals(Care.UNIQUE, care(Set.of("minecraft:custom_data"), Map.of("Level", true), Map.of(), false));
        assertEquals(Care.PLAIN, care(Set.of("minecraft:custom_data"), Map.of("mio_icif_home", true), Map.of(), false), "only our number is on it");
        assertEquals(Care.UNIQUE, care(Set.of("minecraft:custom_data"), Map.of("HandHeldItems", false), Map.of(), true), "something is in it");
    }
}
