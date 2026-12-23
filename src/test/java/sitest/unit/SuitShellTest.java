// SPDX-License-Identifier: Apache-2.0
package sitest.unit;

import static org.junit.jupiter.api.Assertions.*;

import com.miophas.singularity_iteration.common.client.suit.SuitFxRules;
import com.miophas.singularity_iteration.common.client.suit.SuitShell.Piece;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** Offline checks. Nothing here constructs a renderer, bootstraps registries or opens a world. */
class SuitShellTest {
    @Test
    void onlyTheFourWearableQuantumMeshesChange() {
        for (String name : List.of("helmet", "chestplate", "leggings", "boots")) {
            Piece piece = Piece.forPath("armor_models/quantum_" + name + ".json");
            assertNotNull(piece);
            assertEquals("armor_models/quantum_apex_" + name + ".json", piece.apex);
            assertNull(Piece.forPath(piece.apex));
            assertNull(Piece.forPath("armor_models/nano_" + name + ".json"));
        }
        for (String name : List.of("quantum_mounts", "advanced_quantum_chestplate", "heavy_quantum_chestplate",
                "nano_modules", "ultimate_solar_helmet")) assertNull(Piece.forPath("armor_models/" + name + ".json"));
    }

    @Test
    void outgoingAndIncomingFramesDoNotBorrowEachOthersCores() {
        for (Piece piece : Piece.values()) {
            assertFalse(piece.useApex(false, false));
            assertTrue(piece.useApex(true, true));
            assertEquals(piece == Piece.CHEST, piece.useApex(true, false));
            assertEquals(piece != Piece.CHEST, piece.useApex(false, true));
        }
    }

    @Test
    void lockTheWholePlateEvenWhereItCrossesTheOldPlane() {
        for (boolean helmet : List.of(true, false)) {
            float cut = helmet ? -3.5F : 1F;
            for (float z : new float[]{cut - 2, cut, cut + 2}) {
                assertTrue(SuitFxRules.front(1, z, helmet));
                assertFalse(SuitFxRules.front(2, z, helmet));
                assertEquals(z < cut, SuitFxRules.front(0, z, helmet));
            }
        }
    }

    @Test
    void armProjectionFollowsTheFieldAcrossMirrorsAndBevels() {
        for (int sign : new int[]{-1, 1}) {
            assertEquals(0, SuitFxRules.plane(sign, 0.1F, 0.5F));
            assertEquals(1, SuitFxRules.plane(0.5F, sign, 0.2F));
            assertEquals(2, SuitFxRules.plane(0.5F, 0.5F, sign));
            assertEquals(2, SuitFxRules.plane(sign, 0, sign));
        }
        assertEquals(13, SuitFxRules.CELL_UV * 16 * 64 / (8 * Math.sqrt(3)), 1e-5);
        assertEquals(30, SuitFxRules.WAVE_UV * 16 * 30 * 2 * Math.PI, 1e-5);
    }

    @Test
    void bothQuantumMeshesUseOneSetOfCompleteMasks() throws IOException {
        Path root = Path.of("src/main/resources/assets/mio_icif");
        for (Piece piece : Piece.values()) {
            assertTrue(Files.isRegularFile(root.resolve(piece.base)), piece.base);
            assertTrue(Files.isRegularFile(root.resolve(piece.apex)), piece.apex);
            assertNotEquals(-1L, Files.mismatch(root.resolve(piece.base), root.resolve(piece.apex)), piece.base);
            Path folder = root.resolve("textures/models/armor");
            String name = Path.of(piece.base).getFileName().toString().replace(".json", "");
            var base = ImageIO.read(folder.resolve(name + ".png").toFile());
            var glow = ImageIO.read(folder.resolve(name + "_glow.png").toFile());
            var accent = ImageIO.read(folder.resolve(name + "_accent.png").toFile());
            for (var layer : List.of(accent, glow, ImageIO.read(folder.resolve(name + "_plating.png").toFile()))) {
                assertEquals(base.getWidth(), layer.getWidth(), name);
                assertEquals(base.getHeight(), layer.getHeight(), name);
            }
            int lit = 0;
            for (int y = 0; y < base.getHeight(); y++) for (int x = 0; x < base.getWidth(); x++) {
                if ((glow.getRGB(x, y) >>> 24) != 0) lit++;
                else if ((accent.getRGB(x, y) >>> 24) != 0) fail(name + " has an unlit accent at " + x + "," + y);
            }
            assertTrue(lit > 60, name);
        }
    }
}
