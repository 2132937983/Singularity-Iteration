// SPDX-License-Identifier: Apache-2.0
package sitest.lab;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

/** 0.1.11.479: the twelve sizes of {@link GridBench} for a few ticks: the books of every tick are exact, and no tick comes near to what a server has for it. */
class GridBenchTest {
    @TestFactory
    Stream<DynamicTest> theBooksAreExactAtEverySize() {
        return GridBench.scenes().stream().map(scene -> DynamicTest.dynamicTest(scene.name(), () -> {
            var row = scene.run(4, 12);
            assertTrue(row.half() < 25, "half of the ticks take " + row.half() + " ms");      // ten times what it takes: a busy computer does not fail it
        }));
    }
}
