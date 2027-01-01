// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.field;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.mojang.blaze3d.platform.GlStateManager;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.system.MemoryStack;

/**
 * One program of the coherent field. Not a vanilla {@code ShaderInstance}: a file that does not compile on some driver must not
 * stop the game from loading, so an error is written to the log once and only that material is left out.
 */
final class FieldProgram {
    private static final String[] ATTRIBUTES = {"Position", "Color", "P0", "P1", "P2"};
    private static final String INCLUDE = "#include field";

    private final int id;
    private final Object2IntOpenHashMap<String> places = new Object2IntOpenHashMap<>();

    private FieldProgram(int id) {
        this.id = id;
        places.defaultReturnValue(-2);
    }

    /** Null when it cannot be built; {@code texts} keeps the files that several programs share. */
    static @Nullable FieldProgram load(String vertex, String fragment, Map<String, String> texts) {
        int vs = 0, fs = 0;
        try {
            vs = compile(GL20.GL_VERTEX_SHADER, vertex + ".vsh", texts);
            fs = compile(GL20.GL_FRAGMENT_SHADER, fragment + ".fsh", texts);
            int id = GlStateManager.glCreateProgram();
            GlStateManager.glAttachShader(id, vs);
            GlStateManager.glAttachShader(id, fs);
            for (int i = 0; i < ATTRIBUTES.length; i++) GlStateManager._glBindAttribLocation(id, i, ATTRIBUTES[i]);
            GlStateManager.glLinkProgram(id);
            if (GlStateManager.glGetProgrami(id, GL20.GL_LINK_STATUS) != GL11.GL_TRUE) {
                String why = GlStateManager.glGetProgramInfoLog(id, 4096);
                GL20.glDeleteProgram(id);
                throw new IOException(vertex + " + " + fragment + " does not link: " + why);
            }
            return new FieldProgram(id);
        } catch (IOException | RuntimeException e) {
            Singularity_Iteration.LOGGER.error("Coherent field: material {} is left out", fragment, e);
            return null;
        } finally {
            if (vs != 0) GlStateManager.glDeleteShader(vs);
            if (fs != 0) GlStateManager.glDeleteShader(fs);
        }
    }

    private static int compile(int type, String name, Map<String, String> texts) throws IOException {
        String source = text(name, texts);
        if (source.contains(INCLUDE)) source = source.replace(INCLUDE, text("field.glsl", texts));
        int shader = GlStateManager.glCreateShader(type);
        GL20.glShaderSource(shader, source);
        GlStateManager.glCompileShader(shader);
        if (GlStateManager.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) != GL11.GL_TRUE) {
            String why = GlStateManager.glGetShaderInfoLog(shader, 4096);
            GlStateManager.glDeleteShader(shader);
            throw new IOException(name + " does not compile: " + why);
        }
        return shader;
    }

    private static String text(String name, Map<String, String> texts) throws IOException {
        String known = texts.get(name);
        if (known != null) return known;
        ResourceLocation at = ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "shaders/field/" + name);
        try (InputStream in = Minecraft.getInstance().getResourceManager().open(at)) {
            String s = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            texts.put(name, s);
            return s;
        }
    }

    void use() { GlStateManager._glUseProgram(id); }

    void delete() { GL20.glDeleteProgram(id); }

    private int place(String name) {
        int at = places.getInt(name);
        if (at == -2) places.put(name, at = GL20.glGetUniformLocation(id, name));
        return at;
    }

    /** The unit of a texture. It has a name of its own: a number that is an int by chance must still arrive as a float. */
    void sampler(String name, int unit) { GL20.glUniform1i(place(name), unit); }
    void set(String name, float x) { GL20.glUniform1f(place(name), x); }
    void set(String name, float x, float y) { GL20.glUniform2f(place(name), x, y); }
    void set(String name, float x, float y, float z, float w) { GL20.glUniform4f(place(name), x, y, z, w); }
    /** An array of vec4. */
    void set(String name, float[] vectors) { GL20.glUniform4fv(place(name), vectors); }

    void set(String name, Matrix4f m) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            GL20.glUniformMatrix4fv(place(name), false, m.get(stack.mallocFloat(16)));
        }
    }
}
