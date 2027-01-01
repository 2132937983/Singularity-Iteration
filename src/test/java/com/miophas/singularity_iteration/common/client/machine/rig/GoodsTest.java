// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine.rig;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.miophas.singularity_iteration.common.machine.MachineGoodsPacket;
import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.DoubleUnaryOperator;
import net.minecraft.world.item.Item;
import org.junit.jupiter.api.Test;

/** 0.1.11.456: real goods in the windows of the machines. */
class GoodsTest {
    private static final Path MODELS = Path.of("src/main/resources/assets/mio_icif/models/block");
    private static final Goods.Look IRON = new Goods.Look(Goods.Form.LUMP, new int[] {0x404040, 0x606060, 0x808080, 0xA0A0A0, 0xC0C0C0}, false, 0),
        INGOT = new Goods.Look(Goods.Form.BAR, new int[] {0x505050, 0x707070, 0x909090, 0xB0B0B0, 0xF0F0F0}, false, 0),
        MEAT = new Goods.Look(Goods.Form.SLAB, new int[] {0x801010, 0x901010, 0xA01010, 0xB01010, 0xC01010}, true, 0),
        LAVA = new Goods.Look(Goods.Form.CUBE, new int[] {0x802000, 0x902000, 0xA04000, 0xC06000, 0xF08000}, false, 1);

    private static RigBody body(String goods, String more) {
        RigBody b = new RigBody(RigDef.parse(JsonParser.parseString("{\"spin\":{\"up\":1,\"down\":1},\"parts\":[{\"name\":\"work\",\"show\":\"run\",\"still\":false," + more + "\"goods\":" + goods + "}]}").getAsJsonObject()), 1);
        b.tell(true, RigBody.Fault.NONE, 1, -1, -1, -1, -1);
        for (double t = 0; t < 4; t += 1 / 60.0) b.advance(t);
        return b;
    }

    private static float red(RigBody b) { float[] t = new float[3 * Goods.TONES]; b.tones(b.rig().parts().getFirst(), t); return t[6] - t[8]; }

    @Test
    void tonesRunFromDarkToLightAndLeaveTheOutlineOut() {
        int[] pixels = new int[80];
        Arrays.fill(pixels, 0, 10, 0x000000);      // the outline: an eighth
        for (int i = 10; i < 80; i++) pixels[i] = (40 + 3 * (i - 10)) * 0x010101;
        int[] tones = Goods.tones(pixels);
        assertEquals(Goods.TONES, tones.length);
        for (int t = 1; t < tones.length; t++) assertTrue((tones[t] & 255) > (tones[t - 1] & 255));
        assertTrue((tones[0] & 255) >= 40, "the outline is no colour of the thing");
    }

    @Test
    void everyPictureHasFiveTones() {
        assertArrayEquals(Goods.UNKNOWN.tones(), Goods.tones(new int[0]), "a picture without pixels");
        assertArrayEquals(new int[] {0x123456, 0x123456, 0x123456, 0x123456, 0x123456}, Goods.tones(new int[] {0x123456}), "a single one");
    }

    @Test
    void aPieceInTheFurnaceGlowsHalfWayAndComesOutAsTheProduct() {
        RigBody b = body("{\"of\":\"work\",\"way\":\"hot\",\"at\":[8,8,3]}", "");
        RigDef.Part part = b.rig().parts().getFirst();
        b.tellGoods(IRON, INGOT, null, 0);
        assertEquals(Goods.Form.LUMP, b.form(part));
        assertEquals(0, red(b), 0.02f);
        b.tellGoods(IRON, INGOT, null, 0.5);
        assertTrue(red(b) > 0.3f, "red hot");
        float[] light = new float[4];
        b.light(part, light);
        assertTrue(light[3] > 0.5f);
        b.tellGoods(IRON, INGOT, null, 1);
        assertEquals(Goods.Form.BAR, b.form(part));
        assertTrue(red(b) < 0.2f, "cooled");
    }

    @Test
    void foodBrownsAndDoesNotGlow() {
        RigBody b = body("{\"of\":\"work\",\"way\":\"hot\",\"at\":[8,8,3]}", "");
        Goods.Look steak = new Goods.Look(Goods.Form.SLAB, new int[] {0x402010, 0x503010, 0x604020, 0x705030, 0x806040}, true, 0);
        float[] light = new float[4], tones = new float[3 * Goods.TONES];
        float before = Float.MAX_VALUE;
        for (double done = 0; done <= 1; done += 0.1) {
            b.tellGoods(MEAT, steak, null, done);
            b.light(b.rig().parts().getFirst(), light);
            assertEquals(0.15f, light[3], 1e-4f);
            b.tones(b.rig().parts().getFirst(), tones);
            assertTrue(tones[6] < before, "browner at " + done);
            before = tones[6];
        }
    }

    @Test
    void whatMeltsSinksAndWhatIsCopiedGrows() {
        float[] m = new float[12];
        RigBody b = body("{\"of\":\"piece\",\"way\":\"melt\",\"at\":[8,8,3],\"size\":[-1.5,1,-0.5]}", "");
        RigDef.Part part = b.rig().parts().getFirst();
        float last = 2;
        for (double done = 0; done <= 1; done += 0.25) {
            b.tellGoods(IRON, null, null, done);
            b.pose(part, m);
            assertTrue(m[5] <= last && m[5] > 0);
            assertEquals(-1.5f, m[0], 1e-5f, "turned round for a window in the south");
            last = m[5];
        }
        assertTrue(last < 0.2f);
        b = body("{\"of\":\"product\",\"way\":\"grow\",\"at\":[8,4,3]}", "");
        b.tellGoods(IRON, INGOT, null, 0);
        b.pose(b.rig().parts().getFirst(), m);
        assertTrue(m[0] < 0.2f);
        assertEquals(Goods.Form.BAR, b.form(b.rig().parts().getFirst()));
        b.tellGoods(IRON, INGOT, null, -1);
        b.pose(b.rig().parts().getFirst(), m);
        assertEquals(1, m[0], 1e-5f, "too fast to follow: it stands there whole");
    }

    @Test
    void nothingLiesThereUntilSomebodySaysSo() {
        RigBody b = body("{\"of\":\"piece\",\"at\":[8,8,3]}", "");
        RigDef.Part part = b.rig().parts().getFirst();
        assertFalse(b.shows(part, true));
        b.tellGoods(IRON, null, null, -1);
        assertTrue(b.shows(part, true));
        b.tellGoods(null, null, LAVA, -1);
        assertFalse(b.shows(part, true));
    }

    @Test
    void aFluidColoursItsGlassAndLavaShines() {
        RigBody b = body("{\"of\":\"fluid\",\"plain\":\"4080ff\"}", "\"elements\":[],");
        RigDef.Part part = b.rig().parts().getFirst();
        float[] light = new float[4];
        b.light(part, light);
        assertArrayEquals(new float[] {0x40 / 255f, 0x80 / 255f, 1}, Arrays.copyOf(light, 3), 1e-5f, "the plain colour while nobody has said what it is");
        b.tellGoods(null, null, LAVA, -1);
        b.light(part, light);
        assertEquals(1, light[3]);
        assertTrue(light[0] > light[2]);
    }

    /** The server tells a piece once; the client counts on by itself. */
    @Test
    void theClientCountsOn() {
        var goods = new MachineGoodsPacket.Goods(0, null, null, null, 200, 0.5f, false, List.of(), 1000);
        assertEquals(0.5f, goods.done(1000), 1e-5f);
        assertEquals(0.75f, goods.done(1050), 1e-5f);
        assertEquals(0.25f, goods.done(1150), 1e-5f, "the next piece follows at once");
        var last = new MachineGoodsPacket.Goods(0, null, null, null, 200, 0.5f, true, List.of(), 1000);
        assertEquals(1, last.done(5000), 1e-5f, "the last one stays as it came out");
        assertFalse(last.follows(goods));
        assertFalse(goods.follows(null));
    }

    /** An item to compare with; no registry is there in a plain test. */
    private static Item item() throws ReflectiveOperationException {
        var f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        return (Item) ((sun.misc.Unsafe) f.get(null)).allocateInstance(Item.class);
    }

    /** How often the server tells a player about one machine in ten minutes; {@code says} ticks for a piece by its settings, speed: what it really does at a time. */
    private static int told(Item piece, int says, DoubleUnaryOperator speed) {
        MachineGoodsPacket.Goods told = null;
        int count = 0;
        double done = 0;
        for (int t = 0; t < 12000; t++) {
            done = (done + speed.applyAsDouble(t) / says) % 1;
            if (t % 10 != 0) continue;
            var seen = new MachineGoodsPacket.Goods(0, piece, null, null, says, (float) done, false, List.of(), t);
            if (seen.follows(told)) continue;
            told = seen.measured(told);
            count++;
        }
        return count;
    }

    @Test
    void theServerLearnsHowFastAMachineReallyIs() throws ReflectiveOperationException {
        Item piece = item();
        assertEquals(1, told(piece, 130, t -> 1), "as its settings say: once");
        for (int says : new int[] {30, 130, 400, 3000})
            for (double real : new double[] {0.1, 0.5, 0.97, 1.03, 1.25, 1.5}) {
                int n = told(piece, says, t -> real);
                assertTrue(n <= 4, says + " ticks at " + real + ": told " + n + " times");
            }
        assertTrue(told(piece, 25, t -> 1.5) <= 4, "one that is just too fast to follow does not go to and fro");
        assertTrue(told(piece, 400, t -> 0) <= 3, "nobody takes its heat");
        int n = told(piece, 400, t -> t < 4000 || t > 8000 ? 1 : 0);
        assertTrue(n <= 8, "it stood for a while: told " + n + " times");
    }

    /** A part that stays in sight goes back to the colour it has in the chunk mesh before the machine is put back there. */
    @Test
    void aPartThatStaysInSightEndsInItsPlainColour() {
        RigBody b = body("{\"of\":\"work\",\"plain\":\"4080ff\"}", "\"elements\":[],");
        RigDef.Part run = b.rig().parts().getFirst();
        RigDef.Part part = new RigBody(RigDef.parse(JsonParser.parseString("{\"parts\":[{\"name\":\"bar\",\"elements\":[],\"goods\":{\"of\":\"work\",\"plain\":\"4080ff\"}}]}").getAsJsonObject()), 1).rig().parts().getFirst();
        float[] light = new float[4], other = new float[4];
        b.tellGoods(IRON, INGOT, null, -1);
        b.light(part, light);
        b.light(run, other);
        assertArrayEquals(other, light, 1e-5f, "at work both show the thing");
        b.tell(false, RigBody.Fault.NONE, 0, -1, -1, -1, -1);
        float[] before = light.clone();
        for (double t = 4; !b.rests() && t < 60; t += 1 / 60.0) {
            b.advance(t);
            b.light(part, light);
            for (int i = 0; i < 3; i++) assertEquals(before[i], light[i], 0.12f, "no jump");
            before = light.clone();
        }
        assertArrayEquals(new float[] {0x40 / 255f, 0x80 / 255f, 1, 0}, light, 0.01f);
    }

    /** 0.1.11.457: each cell of a grid or a shelf shows its own thing, and nothing where nothing lies. */
    @Test
    void everyCellHasItsOwnThing() {
        StringBuilder parts = new StringBuilder();
        for (int i = 0; i < 3; i++) parts.append(i == 0 ? "" : ",").append("{\"name\":\"c").append(i).append("\",\"show\":\"level\",\"still\":false,\"goods\":{\"of\":\"cell\",\"cell\":").append(i).append(",\"at\":[8,8,3]}}");
        RigBody b = new RigBody(RigDef.parse(JsonParser.parseString("{\"spin\":{\"up\":1,\"down\":1},\"parts\":[" + parts + "]}").getAsJsonObject()), 1);
        b.tell(false, RigBody.Fault.NONE, 0, -1, -1, -1, 1);
        b.tellCell(0, MEAT);
        b.tellCell(1, null);
        b.tellCell(2, INGOT);
        for (double t = 0; t < 2; t += 1 / 60.0) b.advance(t);
        var p = b.rig().parts();
        assertEquals(Goods.Form.SLAB, b.form(p.get(0)));
        assertTrue(b.shows(p.get(0), true) && !b.shows(p.get(1), true) && b.shows(p.get(2), true), "nothing lies in the second");
        assertEquals(Goods.Form.BAR, b.form(p.get(2)));
        float[] meat = new float[3 * Goods.TONES], bar = new float[3 * Goods.TONES];
        b.tones(p.get(0), meat);
        b.tones(p.get(2), bar);
        assertTrue(meat[6] > meat[8] + 0.2f, "red meat");
        assertEquals(bar[6], bar[8], 0.02f, "grey iron beside it");
        b.tellCell(0, null);
        for (double t = 2; t < 4; t += 1 / 60.0) b.advance(t);
        assertFalse(b.shows(p.get(0), true), "taken out");
    }

    /** The block of every model with goods in it, and the class that must say what they are. */
    private static final String SPEAKERS = """
        generator/block_advanced_drop_generator blockentity.generator.mio_icif_advanced_drop_generator
        generator/block_advanced_semifluid_generator blockentity.generator.mio_icif_advanced_semifluid_generator
        generator/block_diesel_generator blockentity.generator.mio_icif_diesel_generator
        generator/block_drop_generator blockentity.generator.mio_icif_drop_generator
        generator/block_semifluid_generator blockentity.generator.mio_icif_Semifluid_generator
        generator/block_thermal_generator blockentity.mio_icif_Thermal_Generator
        hugenerator/block_fluid_heat_generator blockentity.huentity.hugenerator.mio_icif_fluid_heat_generator
        hugenerator/block_heat_source_fluid blockentity.huentity.hugenerator.mio_icif_heat_source_fluid
        hugenerator/block_solid_heat_generator blockentity.huentity.hugenerator.mio_icif_solid_heat_generator
        producer/block_batch_crafter blockentity.producer.mio_icif_batch_crafter
        producer/block_blast_furnace blockentity.producer.mio_icif_blast_furnace
        producer/block_blast_furnace_advanced blockentity.producer.mio_icif_blast_furnace_advanced
        producer/block_blast_furnace_elc blockentity.producer.mio_icif_blast_furnace_elc
        producer/block_block_cutter blockentity.producer.mio_icif_block_cutter
        producer/block_canner_elc machine.canner.CannerBlockEntity
        producer/block_centrifuge_elc blockentity.producer.mio_icif_centrifuge_elc
        producer/block_compressor_advanced_elc machine.processing.AdvancedCompressorBlockEntity
        producer/block_compressor_elc machine.processing.CompressorBlockEntity
        producer/block_extractor_elc machine.processing.ExtractorBlockEntity
        producer/block_fermenter_elc blockentity.producer.mio_icif_fermenter_elc
        producer/block_fluid_distributor_elc blockentity.producer.mio_icif_fluid_distributor_elc
        producer/block_fluid_regulator_elc blockentity.producer.mio_icif_fluid_regulator_elc
        producer/block_furnace_elc machine.processing.ElectricFurnaceBlockEntity
        producer/block_induction_elc blockentity.producer.mio_icif_induction_elc
        producer/block_item_buffer_elc blockentity.producer.mio_icif_item_buffer_elc
        producer/block_item_distributor_elc blockentity.producer.mio_icif_item_distributor_elc
        producer/block_lathe blockentity.kuentity.mio_icif_lathe
        producer/block_matter_elc blockentity.producer.mio_icif_matter_elc
        producer/block_metal_former blockentity.producer.mio_icif_metal_former
        producer/block_metal_former_cutting blockentity.producer.mio_icif_metal_former
        producer/block_metal_former_extruding blockentity.producer.mio_icif_metal_former
        producer/block_metal_former_advanced blockentity.producer.mio_icif_metal_former_advanced
        producer/block_metal_former_advanced_cutting blockentity.producer.mio_icif_metal_former_advanced
        producer/block_metal_former_advanced_extruding blockentity.producer.mio_icif_metal_former_advanced
        producer/block_oil_refinery_elc blockentity.producer.mio_icif_oil_refinery_elc
        producer/block_powder_advanced_elc machine.processing.AdvancedMaceratorBlockEntity
        producer/block_powder_elc machine.processing.MaceratorBlockEntity
        producer/block_pump_elc blockentity.producer.mio_icif_pump_elc
        producer/block_recycler_elc blockentity.producer.mio_icif_recycler_elc
        producer/block_replicator_elc blockentity.producer.mio_icif_replicator_elc
        producer/block_scanner_elc blockentity.producer.mio_icif_scanner_elc
        producer/block_washer_elc blockentity.producer.mio_icif_washer_elc
        producer/block_weighted_fluid_distributor_elc blockentity.producer.mio_icif_weighted_fluid_distributor_elc
        """;

    /** A window for goods stays empty when the server never says what is in it: each of these machines must tell it, in its own class or one above. */
    @Test
    void everyMachineWithGoodsSaysWhatTheyAre() throws Exception {
        String vitals = "L" + MachineVitals.class.getName().replace('.', '/') + ";", stack = "Lnet/minecraft/world/item/ItemStack;";
        List<String> work = List.of("(" + stack + stack + "DDZ)" + vitals, "(" + vitals + stack + "I" + stack + ")V"), fluid = List.of("(Lnet/neoforged/neoforge/fluids/FluidStack;)" + vitals),
            cells = List.of("(Ljava/util/List;)" + vitals);
        Map<String, String> speakers = new HashMap<>();
        SPEAKERS.lines().map(String::trim).filter(l -> !l.isEmpty()).forEach(l -> speakers.put(l.split(" ")[0], l.split(" ")[1]));
        try (var files = Files.walk(MODELS)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                String text = Files.readString(f);
                if (!text.contains("\"goods\":")) continue;
                String block = MODELS.relativize(f).toString().replace('\\', '/').replace(".json", "");
                assertTrue(speakers.containsKey(block), block + " is not in the list");
                StringBuilder code = new StringBuilder();
                for (Class<?> c = Class.forName("com.miophas.singularity_iteration.common." + speakers.remove(block), false, getClass().getClassLoader()); c.getName().contains(".common."); c = c.getSuperclass())
                    try (var in = c.getResourceAsStream(c.getSimpleName() + ".class")) { code.append(new String(in.readAllBytes(), StandardCharsets.ISO_8859_1)); }
                for (RigDef.Part part : RigDef.parse(JsonParser.parseString(text).getAsJsonObject().getAsJsonObject("rig")).parts())
                    if (part.goods() != null)
                        assertTrue((switch (part.goods().of()) { case FLUID -> fluid; case CELL -> cells; default -> work; }).stream().anyMatch(d -> code.indexOf(d) >= 0), block + ": nobody says what " + part.name() + " shows");
            }
        }
        assertTrue(speakers.isEmpty(), "no goods in the model: " + speakers.keySet());
    }

    /** Every shape of the code is in the model of the shapes, and every machine asks for shapes and colours that exist. */
    @Test
    void theFilesKnowEveryShape() throws IOException {
        Set<String> drawn = new HashSet<>();
        for (var part : JsonParser.parseString(Files.readString(MODELS.resolve("works/goods.json"))).getAsJsonObject().getAsJsonObject("rig").getAsJsonArray("parts"))
            drawn.add(part.getAsJsonObject().get("name").getAsString().replaceAll("_[0-4]$", ""));
        for (Goods.Form form : Goods.Form.values()) assertTrue(drawn.remove(form.name().toLowerCase(java.util.Locale.ROOT)), form.name());
        assertTrue(drawn.isEmpty(), drawn.toString());
        int machines = 0;
        try (var files = Files.walk(MODELS)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                String text = Files.readString(f);
                if (!text.contains("\"goods\":")) continue;
                machines++;
                JsonObject rig = JsonParser.parseString(text).getAsJsonObject().getAsJsonObject("rig");
                for (RigDef.Part part : RigDef.parse(rig).parts())
                    if (part.shaped()) assertTrue((part.show() == RigDef.Show.RUN || part.show() == RigDef.Show.LEVEL) && !part.still(), f + ": goods lie only in a machine that runs or that holds them");
            }
        }
        assertTrue(machines >= 39, machines + " machines show what they work on");
    }
}
