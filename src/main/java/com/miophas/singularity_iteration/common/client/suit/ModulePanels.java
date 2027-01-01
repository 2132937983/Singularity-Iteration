// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.suit.rule.UnitLineage;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.miophas.singularity_iteration.common.client.render.BakedArmorModel;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.SuitSchemes;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** One face of an existing shell is exchanged for its functional surface, in the same render pass. */
public final class ModulePanels {
    private static final String BAY = "quantum_bay_expander";
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final Map<Map<String,float[][]>,ModulePanels> RIGS = ClientState.perReload(new IdentityHashMap<>());
    private static final Map<float[], Signal> LIGHTS = ClientState.perReload(new WeakHashMap<>());

    private record Piece(int mk, String pair, boolean lamp, float[] move, float[] turn, float[][] faces) {}
    /** {@code unit}: the unit that brings the panel out; since 0.1.11.447 nine panels belong to a unit of another id. */
    private record Panel(String id, String unit, String part, float[] original, List<Piece> groups) {}
    private record Drive(Piece part, float[][] posed, Signal signal) {}

    private static final class Signal {
        final String id;
        final TargetingDrive drive;
        boolean moves, lamp;
        float position, intensity;
        /** The unit the panel belongs to; null for the bay, which is always out. */
        final String unit;
        Signal(String id, String unit) {
            this.id = id;
            this.unit = BAY.equals(id) ? null : unit;
            drive = TargetingDrive.forModule(id);
        }
    }

    private final boolean nano;
    private final EquipmentSlot slot;
    private final List<Panel> panels = new ArrayList<>();
    // A wearer's private moving rows are retained only while the wearer is alive.
    // The immutable armature, artwork and unaffected rows remain shared.
    private final Map<LivingEntity, Instance> worn = new WeakHashMap<>();
    /** What nobody wears: one for each set of units that is in sight, so that two that pass each other do not take the place of one another. */
    private final List<Instance> displays = new ArrayList<>();
    private static final int DISPLAYS = 8;

    private ModulePanels(boolean nano, EquipmentSlot slot) {
        this.nano = nano;
        this.slot = slot;
    }

    private static float[] vector(JsonObject group, String name, int length) {
        if (!group.has(name)) return null;
        JsonArray a = group.getAsJsonArray(name);
        if (a.size() != length) throw new IllegalArgumentException(name);
        var data = new float[length];
        for (int i = 0; i < length; i++) data[i] = a.get(i).getAsFloat();
        return data;
    }

    /** Resolve indices on the complete mesh before the flight rig removes the moving surfaces. */
    public static void register(ResourceLocation id, Map<String,float[][]> shell, JsonObject root) {
        JsonArray data = root.getAsJsonArray("panels");
        if (data == null || data.isEmpty()) return;
        EquipmentSlot slot = EquipmentSlot.byName(data.get(0).getAsJsonObject().get("slot").getAsString());
        if (slot == null || data.size() > 31) throw new IllegalArgumentException("Invalid shell " + id);
        var rig = new ModulePanels(id.getPath().startsWith("armor_models/nano_"), slot);
        var seen = Collections.newSetFromMap(new IdentityHashMap<float[],Boolean>());
        for (var entry : data) {
            JsonObject p = entry.getAsJsonObject();
            String part = p.get("part").getAsString();
            float[] original = shell.get(part)[p.get("replace").getAsInt()];
            if (slot != EquipmentSlot.byName(p.get("slot").getAsString()) || !seen.add(original))
                throw new IllegalArgumentException("Panel ownership " + id);
            List<Piece> groups = new ArrayList<>();
            for (var group : p.getAsJsonArray("groups")) {
                var g = group.getAsJsonObject();
                groups.add(new Piece(g.has("mk") ? g.get("mk").getAsInt() : 0,
                    g.has("pair") ? g.get("pair").getAsString() : "",
                    g.has("lamp") && g.get("lamp").getAsBoolean(), vector(g,"move",3), vector(g,"turn",7),
                    BakedArmorModel.parseFaces(g.getAsJsonArray("quads"))));
            }
            if (groups.isEmpty() || groups.getFirst().faces.length == 0)
                throw new IllegalArgumentException("Missing panel skin " + id);
            for (Piece g : groups) for (float[] face : g.faces) BakedArmorModel.join(face, original);      // 0.1.11.463: a unit comes with the part it sits in
            String panel = p.get("id").getAsString();
            rig.panels.add(new Panel(panel, UnitLineage.current(panel), part, original, groups));
        }
        RIGS.put(shell, rig);
    }

    public static Map<String,float[][]> resolve(Map<String,float[][]> shell, Map<String,float[][]> base,
                                               @Nullable LivingEntity owner, @Nullable ItemStack item, float partial) {
        var rig = RIGS.get(shell);
        if (rig == null || owner == null && item == null) return base;
        ItemStack stack = item != null ? item : owner.getItemBySlot(rig.slot);
        if (!rig.accepts(stack)) return base;
        long grades = rig.grades(stack);
        if (grades == 0) return base;
        long links = rig.links(owner, stack, grades);
        var instance = item == null ? rig.worn.computeIfAbsent(owner, e -> rig.new Instance()) : rig.display(base, grades, links);
        return instance.resolve(base, grades, links, owner, stack, item == null, partial);
    }

    private Instance display(Map<String,float[][]> base, long grades, long links) {
        for (int i = displays.size() - 1; i >= 0; i--) {
            Instance d = displays.get(i);
            if (d.lastBase == base && d.grades == grades && d.links == links) return d;
        }
        if (displays.size() >= DISPLAYS) displays.removeFirst();
        Instance d = new Instance();
        displays.add(d);
        return d;
    }

    /** The grade of the unit in each panel, two bits each; 0: nothing is out. */
    private long grades(ItemStack stack) {
        long out = 0;
        for (int i = 0; i < panels.size(); i++) {
            Panel p = panels.get(i);
            out |= (long) (BAY.equals(p.id) ? SuitModules.bayLevel(stack) : SuitModules.tier(stack, p.unit)) << (2 * i);
        }
        return out;
    }

    /** The panels whose unit has its mate beside it. At most one mating unit per host face: checked by the exporter. */
    private long links(@Nullable LivingEntity owner, ItemStack stack, long grades) {
        long out = 0;
        for (int i = 0; i < panels.size(); i++) {
            if ((grades >>> (2 * i) & 3) == 0) continue;
            for (Piece piece : panels.get(i).groups) {
                if (piece.pair.isEmpty()) continue;
                if (paired(owner, stack, piece.pair.startsWith("!") ? piece.pair.substring(1) : piece.pair)) out |= 1L << i;
                break;
            }
        }
        return out;
    }

    private boolean accepts(ItemStack stack) {
        return nano ? SuitModules.isNanoPiece(stack) : SuitModules.isQuantumPiece(stack);
    }

    private boolean paired(@Nullable LivingEntity owner, ItemStack stack, String id) {
        if (SuitModules.tier(stack, id) != 0) return true;
        if (owner != null) for (var other : ARMOR) {
            if (other == slot) continue;
            var piece = owner.getItemBySlot(other);
            if (accepts(piece) && SuitModules.tier(piece, id) != 0) return true;
        }
        return false;
    }

    public static float intensity(float[] face) {
        var signal = LIGHTS.get(face);
        return signal == null ? 1 : signal.intensity;
    }

    static int glowColour(float[] face, int base) {
        Signal signal = LIGHTS.get(face);
        if (signal == null || !"heat_sink_fins".equals(signal.id)) return base;
        return SuitGlowRules.mix(base, 0xFF6423, (signal.intensity - .64F) * 3.2F);
    }

    /** A dark pilot window remains legible without the emissive pass. */
    public static int tint(float[] face, int colour) {
        Signal signal = LIGHTS.get(face);
        if (signal == null) return colour;
        return (colour & 0xFF000000) | SuitGlowRules.scale(colour, .48F + .52F * signal.intensity);
    }

    private final class Instance {
        Map<String,float[][]> lastBase, surface;
        long grades, links;
        final Map<String,Signal> signals = new HashMap<>();
        final List<Drive> drives = new ArrayList<>();
        int tick = -1;
        float fraction;
        /** 0.1.11.447: how far each unit is out of its bay. Every viewer reads it from the switches of the piece. */
        final Map<String, Float> out = new HashMap<>();
        float seen = Float.NaN;

        Map<String,float[][]> resolve(Map<String,float[][]> base, long next, long paired, @Nullable LivingEntity owner,
                                     ItemStack stack, boolean live, float partial) {
            if (lastBase != base || grades != next || links != paired) {
                grades = next;
                links = paired;
                lastBase = base;
                compose(base, live);
                tick = -1;
            }
            if (live && owner != null && (tick != owner.tickCount || partial != fraction)) {
                tick = owner.tickCount;
                fraction = partial;
                boolean animate = FcsClientConfig.suitGimmicks();
                // the passes of a frame, and the preview in the console, read the clock a part of a tick apart, also backwards
                float now = tick + partial, passed = Float.isNaN(seen) ? -1 : now - seen;
                if (passed < 0 && passed > -2) passed = 0; else seen = now;
                for (var signal : signals.values()) {
                    float k = 1;
                    if (signal.unit != null) {
                        k = PanelMotion.unfold(out.getOrDefault(signal.id, -1F), SuitModules.runs(stack, signal.unit), passed, nano ? SuitSchemes.DEPLOY_NANO : SuitSchemes.DEPLOY_QUANTUM);
                        out.put(signal.id, k);
                    }
                    if (signal.lamp) signal.intensity = PanelMotion.light(ModuleSignals.level(owner, stack, signal.id, partial), k);
                    if (signal.moves) {
                        float target = animate ? PanelMotion.stroke(ModuleSignals.travel(owner, stack, signal.id, partial), k) : 0;
                        signal.position = signal.drive == null ? target : signal.drive.advance(tick, partial, target);
                    }
                }
                for (Drive d : drives)
                    PanelMotion.apply(d.part.faces, d.posed, d.part.move, d.part.turn, d.signal.position);
            }
            return surface;
        }

        private void compose(Map<String,float[][]> base, boolean live) {
            signals.clear();
            drives.clear();
            var remove = Collections.newSetFromMap(new IdentityHashMap<float[],Boolean>());
            var extra = new HashMap<String,List<float[]>>();
            for (int i = 0; i < panels.size(); i++) {
                int grade = (int) (grades >>> (2*i)) & 3;
                if (grade == 0) continue;
                Panel p = panels.get(i);
                boolean linked = (links & (1L << i)) != 0;
                remove.add(p.original);
                var out = extra.computeIfAbsent(p.part, key -> new ArrayList<>());
                for (Piece piece : p.groups) {
                    if (!PanelMotion.visible(grade, piece.mk, piece.pair, id -> linked)) continue;
                    boolean moves = piece.move != null || piece.turn != null;
                    if (!live || !moves && !piece.lamp) {
                        Collections.addAll(out, piece.faces);
                        continue;
                    }
                    Signal signal = signals.computeIfAbsent(p.id, id -> new Signal(id, p.unit));
                    signal.moves |= moves;
                    signal.lamp |= piece.lamp;
                    float[][] rows = new float[piece.faces.length][];
                    for (int j = 0; j < rows.length; j++) {
                        rows[j] = BakedArmorModel.copyFace(piece.faces[j]);
                        if (piece.lamp) LIGHTS.put(rows[j], signal);
                        out.add(rows[j]);
                    }
                    if (moves) drives.add(new Drive(piece, rows, signal));
                }
            }
            surface = new HashMap<>(base);
            extra.forEach((part, added) -> {
                float[][] old = base.get(part);
                List<float[]> rows = new ArrayList<>(old.length + added.size());
                for (float[] q : old) if (!remove.contains(q)) rows.add(q);
                rows.addAll(added);
                surface.put(part, rows.toArray(float[][]::new));
            });
        }
    }
}
