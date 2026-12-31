// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.model;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.miophas.singularity_iteration.common.client.acoustics.dsp.Score;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * All kinds of machines and the blocks they belong to. Files are added one over the other, the later one wins, so a resource
 * pack may give one machine another voice and an addon brings its own file.
 */
public final class Kinds {
    /** A block without a sound on purpose; the reason stands in the file. */
    public static final Kind SILENT = new Kind("silent", Body.HUM, 0, 1, 0, 0, "", List.of(), Map.of());

    private final Map<String, Kind> kinds = new HashMap<>();
    private final Map<String, String> blocks = new HashMap<>();
    private final Map<String, CraftKind> crafts = new HashMap<>();
    /** By sound event, or by its beginning up to a star. The longest one that fits counts. */
    private final Map<String, Cue> cues = new HashMap<>();
    private final Map<String, Modelled> scores = new HashMap<>();
    private final Map<String, java.util.Optional<Cue>> asked = new java.util.concurrent.ConcurrentHashMap<>();

    /** 0.1.11.452: a loop nobody recorded. A pack may bring the recording all the same: {@code sounds/<recording>.ogg}, then it is played. */
    public record Modelled(Score score, String recording) {}

    /** How a loop is worked out; null when it is a recording. */
    public Modelled modelled(String sound) { return scores.get(sound); }
    public java.util.Set<String> modelled() { return java.util.Collections.unmodifiableSet(scores.keySet()); }

    /** The kind of a block ({@code namespace:path}), null when nobody has said anything about it. */
    public Kind of(String block) {
        String name = blocks.get(block);
        return name == null ? null : name.isEmpty() ? SILENT : kinds.get(name);
    }

    public Kind named(String name) { return kinds.get(name); }
    public CraftKind craft(String name) { return crafts.get(name); }
    public java.util.Collection<CraftKind> crafts() { return crafts.values(); }

    /** How a sound event that plays once behaves; null when the game shall play it. */
    public Cue cue(String sound) {
        return asked.computeIfAbsent(sound, s -> {
            if (cues.containsKey(s)) return java.util.Optional.ofNullable(cues.get(s));
            for (int end = s.length(); end > 0; end--) {
                String start = s.substring(0, end) + '*';
                if (cues.containsKey(start)) return java.util.Optional.ofNullable(cues.get(start));
            }
            return java.util.Optional.empty();
        }).orElse(null);
    }

    /** Whether somebody has decided about a sound event, be it that the game plays it. */
    public boolean decided(String sound) {
        if (cues.containsKey(sound)) return true;
        for (int end = sound.length(); end > 0; end--) if (cues.containsKey(sound.substring(0, end) + '*')) return true;
        return false;
    }
    public java.util.Collection<Kind> all() { return kinds.values(); }
    public Map<String, String> blocks() { return blocks; }

    /** The sound events that go round and round, unlike those of the changes. */
    public java.util.Set<String> loops() {
        var out = new java.util.TreeSet<String>();
        for (Kind kind : kinds.values()) for (Kind.Layer layer : kind.layers()) out.addAll(layer.sounds());
        for (CraftKind craft : crafts.values()) for (CraftKind.Layer layer : craft.layers()) out.addAll(layer.sounds());
        out.remove("");
        return out;
    }

    /** Every sound event any kind of machine or craft uses. */
    public java.util.Set<String> sounds() {
        var out = new java.util.TreeSet<String>();
        for (Kind kind : kinds.values()) {
            out.add(kind.simple());
            for (Kind.Layer layer : kind.layers()) out.addAll(layer.sounds());
            for (Kind.Layer event : kind.events().values()) out.addAll(event.sounds());
        }
        for (CraftKind craft : crafts.values()) {
            out.add(craft.simple());
            for (CraftKind.Layer layer : craft.layers()) out.addAll(layer.sounds());
            for (Kind.Layer event : craft.events().values()) out.addAll(event.sounds());
        }
        out.remove("");
        return out;
    }

    /** Reads one file. A wrong entry throws with its name; the entries before it are kept. */
    public Kinds add(String namespace, JsonObject file) {
        for (var e : object(file, "kinds").entrySet()) {
            String name = name(namespace, e.getKey());
            try {
                kinds.put(name, kind(name, namespace, e.getValue().getAsJsonObject()));
            } catch (RuntimeException wrong) {
                throw new IllegalArgumentException("kind " + name + ": " + wrong.getMessage(), wrong);
            }
        }
        for (var e : object(file, "blocks").entrySet()) {
            String kind = name(namespace, e.getKey());
            if (!kinds.containsKey(kind)) throw new IllegalArgumentException("blocks of an unknown kind: " + kind);
            for (JsonElement block : e.getValue().getAsJsonArray()) blocks.put(name(namespace, block.getAsString()), kind);
        }
        for (var e : object(file, "silent").entrySet())
            for (JsonElement block : e.getValue().getAsJsonArray()) blocks.put(name(namespace, block.getAsString()), "");
        for (var e : object(file, "crafts").entrySet()) {
            String name = name(namespace, e.getKey());
            try {
                crafts.put(name, craft(name, namespace, e.getValue().getAsJsonObject()));
            } catch (RuntimeException wrong) {
                throw new IllegalArgumentException("craft " + name + ": " + wrong.getMessage(), wrong);
            }
        }
        for (var e : object(file, "cues").entrySet()) {
            try {
                Cue cue = cue(e.getValue().getAsJsonObject());
                for (JsonElement sound : e.getValue().getAsJsonObject().getAsJsonArray("sounds")) cues.put(name(namespace, sound.getAsString()), cue);
            } catch (RuntimeException wrong) {
                throw new IllegalArgumentException("cue " + e.getKey() + ": " + wrong.getMessage(), wrong);
            }
        }
        Map<String, String> alike = new HashMap<>();
        for (var e : object(file, "scores").entrySet()) {
            String name = name(namespace, e.getKey());
            if (e.getValue().isJsonPrimitive()) {   // a name instead of a score: it sounds like that one
                alike.put(name, name(namespace, e.getValue().getAsString()));
                continue;
            }
            try {
                JsonObject o = e.getValue().getAsJsonObject();
                scores.put(name, new Modelled(Score.of(o), o.has("recording") ? name(namespace, o.get("recording").getAsString()) : null));
            } catch (RuntimeException wrong) {
                throw new IllegalArgumentException("score " + name + ": " + wrong.getMessage(), wrong);
            }
        }
        for (var e : alike.entrySet()) {
            if (!scores.containsKey(e.getValue())) throw new IllegalArgumentException("score " + e.getKey() + ": there is no " + e.getValue());
            scores.put(e.getKey(), scores.get(e.getValue()));
        }
        for (var e : object(file, "plain").entrySet())
            for (JsonElement sound : e.getValue().getAsJsonArray()) cues.put(name(namespace, sound.getAsString()), null);
        asked.clear();
        return this;
    }

    private static Kind kind(String name, String namespace, JsonObject o) {
        List<Kind.Layer> layers = new ArrayList<>();
        for (JsonElement e : o.getAsJsonArray("layers")) layers.add(layer(namespace, e.getAsJsonObject()));
        Map<String, Kind.Layer> events = new HashMap<>();
        for (var e : object(o, "events").entrySet()) events.put(e.getKey(), layer(namespace, e.getValue().getAsJsonObject()));
        return new Kind(name, Body.valueOf(o.get("body").getAsString().toUpperCase(Locale.ROOT)), number(o, "level", 0), number(o, "radius", 0.9f),
            number(o, "floor", 0), number(o, "reach", 48), o.has("simple") ? name(namespace, o.get("simple").getAsString()) : layers.get(0).sound(0), List.copyOf(layers), Map.copyOf(events));
    }

    private static Cue cue(JsonObject o) {
        return new Cue(Cue.Group.valueOf(o.get("group").getAsString().toUpperCase(Locale.ROOT)), number(o, "level", 0), number(o, "carry", 1), number(o, "own", Cue.NOT_OWN),
            (int) number(o, "alike", 3), number(o, "gap", 0.05f), number(o, "duck", 0), (int) number(o, "priority", 4));
    }

    private static CraftKind craft(String name, String namespace, JsonObject o) {
        List<CraftKind.Layer> layers = new ArrayList<>();
        for (JsonElement e : o.getAsJsonArray("layers")) {
            JsonObject layer = e.getAsJsonObject();
            JsonArray pitch = layer.has("pitch") ? layer.getAsJsonArray("pitch") : null;
            layers.add(new CraftKind.Layer(sounds(namespace, layer), CraftKind.By.valueOf(layer.get("by").getAsString().toUpperCase(Locale.ROOT)),
                number(layer, "gain", 0), number(layer, "idle", -40), pitch == null ? 1 : pitch.get(0).getAsFloat(), pitch == null ? 1 : pitch.get(1).getAsFloat(),
                number(layer, "inside", 0), number(layer, "outside", 0)));
        }
        Map<String, Kind.Layer> events = new HashMap<>();
        for (var e : object(o, "events").entrySet()) events.put(e.getKey(), layer(namespace, e.getValue().getAsJsonObject()));
        return new CraftKind(name, number(o, "level", 0), number(o, "carry", 2), number(o, "reach", 96), number(o, "rear", 0), number(o, "fast", 60), number(o, "up", 0.5f), number(o, "down", 0.5f),
            o.has("simple") ? name(namespace, o.get("simple").getAsString()) : layers.get(0).sound(0), List.copyOf(layers), Map.copyOf(events));
    }

    private static Kind.Layer layer(String namespace, JsonObject layer) {
        String by = layer.has("by") ? layer.get("by").getAsString() : "run";
        return new Kind.Layer(sounds(namespace, layer), number(layer, "gain", 0), Kind.By.valueOf(by.toUpperCase(Locale.ROOT)), number(layer, "pitch", 1));
    }

    private static List<String> sounds(String namespace, JsonObject layer) {
        List<String> sounds = new ArrayList<>();
        JsonElement sound = layer.get("sound");
        if (sound instanceof JsonArray many) many.forEach(s -> sounds.add(name(namespace, s.getAsString())));
        else sounds.add(name(namespace, sound.getAsString()));
        return List.copyOf(sounds);
    }

    private static JsonObject object(JsonObject o, String key) { return o.has(key) ? o.getAsJsonObject(key) : new JsonObject(); }
    private static float number(JsonObject o, String key, float otherwise) { return o.has(key) ? o.get(key).getAsFloat() : otherwise; }
    private static String name(String namespace, String path) { return path.isEmpty() || path.indexOf(':') >= 0 ? path : namespace + ':' + path; }
}
