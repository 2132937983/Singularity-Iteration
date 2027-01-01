// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armament;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.miophas.singularity_iteration.common.armament.ArmsModel;
import com.miophas.singularity_iteration.common.armament.Gear;
import com.miophas.singularity_iteration.common.armament.Wear;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.entity.EquipmentSlot;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** 0.1.11.469 (FORGE): what is worn without a suit. */
class WearTest {
    private static final Map<Wear, ArmsModel> ALL = new EnumMap<>(Wear.class);

    @BeforeAll
    static void read() throws Exception {
        for (Wear w : Wear.values()) try (InputStream in = WearTest.class.getResourceAsStream("/assets/mio_icif/armament/" + w.file + ".arms")) {
            assertNotNull(in, w.file);
            ALL.put(w, ArmsModel.read(in));
            assertNotNull(WearTest.class.getResource("/assets/mio_icif/armament/" + w.file + ".png"), w.file);
        }
    }

    private static Set<EquipmentSlot> slots(Wear w) {
        Set<EquipmentSlot> out = EnumSet.noneOf(EquipmentSlot.class);
        for (ArmsModel.Part p : ALL.get(w).parts) if (p.faces.length > 0) out.add(Arms.slot(p));
        return out;
    }

    /** Every item is one that exists, and has something to show in the slot it goes into, and only there. */
    @Test
    void everyItemShowsWhereItIsWorn() throws Exception {
        assertEquals(17, Wear.all().size());
        JsonObject names;
        try (var in = new InputStreamReader(WearTest.class.getResourceAsStream("/assets/mio_icif/lang/en_us.json"), StandardCharsets.UTF_8)) {
            names = JsonParser.parseReader(in).getAsJsonObject();
        }
        for (var e : Wear.all().entrySet()) {
            assertTrue(names.has("item.mio_icif.armor." + e.getKey()), e.getKey());
            EquipmentSlot slot = e.getKey().endsWith("boots") ? EquipmentSlot.FEET : e.getKey().endsWith("leggings") ? EquipmentSlot.LEGS
                : e.getValue().pack() || e.getKey().endsWith("chestplate") ? EquipmentSlot.CHEST : EquipmentSlot.HEAD;
            assertTrue(slots(e.getValue()).contains(slot), e.getKey());
        }
        for (Wear w : Wear.values()) assertEquals(w.closed ? 4 : 1, slots(w).size(), w.file);
        assertSame(Wear.LAPOTRON, Wear.of("armor/item_armor_lappack"));
        assertNull(Wear.of("armor/item_armor_nano_helmet"));
    }

    /** A sleeve is before the eye of whoever wears a coat: there is one on each arm. */
    @Test
    void whatIsClosedHasSleeves() {
        for (Wear w : Wear.values()) for (boolean right : new boolean[]{false, true}) assertEquals(w.closed, ALL.get(w).parts.stream().anyMatch(p -> Shells.onArm(p, right)), w.file);
    }

    private static Matrix4f[] pose(ArmsModel m, Gear g, float v) {
        float[] gear = Shells.still();
        gear[Gear.ENERGY.ordinal()] = 1;
        gear[g.ordinal()] = v;
        Matrix4f[] at = new Matrix4f[m.parts.size()];
        m.pose(gear, at);
        return at;
    }

    /** It blows straight down where it stands, and back when it goes ahead; the column of its battery is as high as what is left. */
    @Test
    void aPackDoesWhatItsWearerDoes() {
        for (Wear w : Wear.values()) {
            ArmsModel m = ALL.get(w);
            assertEquals(w.flies(), m.sockets.containsKey("jet_l") && m.sockets.containsKey("jet_r"), w.file);
            if (!w.flies()) continue;
            var jet = m.sockets.get("jet_l");
            Vector3f stands = pose(m, Gear.FLIGHT, 0)[jet.part()].transformPosition(new Vector3f(jet.at())), goes = pose(m, Gear.FLIGHT, 1)[jet.part()].transformPosition(new Vector3f(jet.at()));
            assertTrue(goes.z < stands.z - 2 && goes.y > stands.y, w.file + " blows from " + stands + " to " + goes);
            ArmsModel.Part left = m.parts.stream().filter(p -> p.name.equals("charge")).findFirst().orElseThrow();
            for (float e : new float[]{1, .5F, .1F}) assertEquals(e, pose(m, Gear.ENERGY, e)[left.index].transformDirection(new Vector3f(0, 1, 0)).length(), 1e-3F, w.file);
        }
    }
}
