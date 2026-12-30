// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.model;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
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

    /** The kind of a block ({@code namespace:path}), null when nobody has said anything about it. */
    public Kind of(String block) {
        String name = blocks.get(block);
        return name == null ? null : name.isEmpty() ? SILENT : kinds.get(name);
    }

    public Kind named(String name) { return kinds.get(name); }
    public java.util.Collection<Kind> all() { return kinds.values(); }
    public Map<String, String> blocks() { return blocks; }

    /** The sound events that go round and round, unlike those of the changes. */
    public java.util.Set<String> loops() {
        var out = new java.util.TreeSet<String>();
        for (Kind kind : kinds.values()) for (Kind.Layer layer : kind.layers()) out.addAll(layer.sounds());
        return out;
    }

    /** Every sound event any kind uses. */
    public java.util.Set<String> sounds() {
        var out = new java.util.TreeSet<String>();
        for (Kind kind : kinds.values()) {
            out.add(kind.simple());
            for (Kind.Layer layer : kind.layers()) out.addAll(layer.sounds());
            for (Kind.Layer event : kind.events().values()) out.addAll(event.sounds());
        }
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

    private static Kind.Layer layer(String namespace, JsonObject layer) {
        List<String> sounds = new ArrayList<>();
        JsonElement sound = layer.get("sound");
        if (sound instanceof JsonArray many) many.forEach(s -> sounds.add(name(namespace, s.getAsString())));
        else sounds.add(name(namespace, sound.getAsString()));
        String by = layer.has("by") ? layer.get("by").getAsString() : "run";
        return new Kind.Layer(List.copyOf(sounds), number(layer, "gain", 0), Kind.By.valueOf(by.toUpperCase(Locale.ROOT)), number(layer, "pitch", 1));
    }

    private static JsonObject object(JsonObject o, String key) { return o.has(key) ? o.getAsJsonObject(key) : new JsonObject(); }
    private static float number(JsonObject o, String key, float otherwise) { return o.has(key) ? o.get(key).getAsFloat() : otherwise; }
    private static String name(String namespace, String path) { return path.indexOf(':') >= 0 ? path : namespace + ':' + path; }
}
