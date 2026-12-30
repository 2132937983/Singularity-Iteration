// SPDX-License-Identifier: Apache-2.0
package lab;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** What {@code facts.py} read from the sources that need Minecraft: costs, bays, couplings, names. */
final class Facts {
    record Burst(String unit, float heat, int cooldown, float reserve) {}
    record Action(String id, String unit, int level, float cost, int cooldown, float perSecond) {}
    record Coupling(String id, String from, String to) {}

    static final Map<String, Burst> BURSTS = new LinkedHashMap<>();
    static final Map<String, Action> ACTIONS = new LinkedHashMap<>();
    static final List<Coupling> COUPLINGS = new ArrayList<>();
    static final Map<String, Double> NUMBERS = new HashMap<>();
    static final Map<String, int[]> BAYS = new HashMap<>();
    static final Map<String, String> NAMES = new HashMap<>();

    static void read(Path file) throws Exception {
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            String[] f = line.split("\t");
            switch (f[0]) {
                case "burst" -> BURSTS.put(f[1], new Burst(f[1], Float.parseFloat(f[3]), Integer.parseInt(f[4]), Float.parseFloat(f[2])));
                case "action" -> ACTIONS.put(f[1], new Action(f[1], f[2], Integer.parseInt(f[3]), Float.parseFloat(f[4]), (int) Double.parseDouble(f[5]), Float.parseFloat(f[6])));
                case "coupling" -> COUPLINGS.add(new Coupling(f[1], f[2], f[3]));
                case "number" -> NUMBERS.put(f[1], Double.parseDouble(f[2]));
                case "bay" -> BAYS.put(f[1], new int[] {Integer.parseInt(f[2]), Integer.parseInt(f[3]), Integer.parseInt(f[4]), Integer.parseInt(f[5])});
                case "name" -> NAMES.put(f[1], f[2]);
                default -> throw new IllegalStateException(line);
            }
        }
    }

    static double number(String key) { return NUMBERS.get(key); }
    static String name(String key) { return NAMES.getOrDefault(key, key); }
}
