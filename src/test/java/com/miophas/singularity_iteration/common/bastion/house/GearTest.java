// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.house;

import com.miophas.singularity_iteration.common.bastion.plan.Asset;
import com.miophas.singularity_iteration.common.bastion.plan.Loadout.Swap;
import com.miophas.singularity_iteration.common.bastion.plan.Loadout.Want;
import com.miophas.singularity_iteration.common.bastion.plan.Nature.Care;
import java.util.Map;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** The wish of a suit on disk: what is written comes back, and what an older version wrote takes nothing that it should not. */
class GearTest {
    @Test void whatIsWrittenComesBack() {
        for (Swap s : Swap.values()) {
            Want w = new Want(-11, "mio_icif:drill", "pickaxe", Map.of("minecraft:efficiency", 5, "minecraft:fortune", 3), 0, s, false, Set.of(22L, -33L));
            assertEquals(w, Gear.read(Gear.write(w)));
        }
        Want placed = new Want(5, "a:b", "", Map.of(), 0, Swap.SAME, false, Set.of()).slot(8);
        assertEquals(8, Gear.read(Gear.write(placed)).slot());
        assertEquals(-1, placed.slot(9).slot(), "only the quick bar");
        Want plain = new Want(1, "a:b", "", Map.of(), 0, Swap.SAME, false, Set.of());
        assertEquals(plain, Gear.read(Gear.write(plain)));
        assertNull(Gear.read(new CompoundTag()));
    }

    private static CompoundTag old(String... needs) {
        CompoundTag t = new CompoundTag();
        t.putLong("Piece", 11);
        t.putString("Type", "mio_icif:drill");
        ListTag n = new ListTag();
        for (String s : needs) n.add(StringTag.valueOf(s));
        if (!n.isEmpty()) t.put("Needs", n);
        return t;
    }

    @Test void aWishOfAnOlderVersionIsReadWithCare() {
        Want plain = Gear.read(old());
        assertEquals(Swap.SAME, plain.swap());
        assertEquals(11, plain.piece());
        Want enchanted = Gear.read(old("minecraft:efficiency"));
        assertEquals(Swap.THIS, enchanted.swap());
        assertEquals(Map.of("minecraft:efficiency", 1), enchanted.needs());
        assertTrue(enchanted.spares().isEmpty());
        CompoundTag later = old();
        later.putString("Swap", "SOMETHING_NEWER");
        assertEquals(Swap.SAME, Gear.read(later).swap());
    }

    @Test void whatIsSomebodysOwnIsReplacedByNothing() {
        assertEquals(Swap.SAME, Want.of(new Asset(1, "a", "", Map.of(), 1, 1, Care.PLAIN, 0)).swap());
        assertEquals(Swap.THIS, Want.of(new Asset(1, "a", "", Map.of("x", 2), 1, 1, Care.WORKED, 0)).swap());
        assertEquals(Swap.THIS, Want.of(new Asset(1, "a", "", Map.of(), 1, 1, Care.UNIQUE, 0)).swap());
    }
}
