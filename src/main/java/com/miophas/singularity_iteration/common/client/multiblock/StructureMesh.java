package com.miophas.singularity_iteration.common.client.multiblock;

import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * 0.1.11.483: a large structure, drawn once and then kept on the graphics card: turning it costs one matrix a frame, however many blocks it has. A {@link StructureView} of a few
 * hundred blocks and more uses it; a small one is drawn as before. The last {@value #KEPT} are kept, so leafing back costs nothing.
 *
 * <p>The light falls on the structure from one side and turns with it.
 */
@OnlyIn(Dist.CLIENT)
final class StructureMesh implements AutoCloseable {
    /** Blocks from which it is worth it; how many are kept. */
    static final int FROM = 400;
    private static final int KEPT = 3;
    private static final Map<StructureView, StructureMesh> MESHES =
        ClientState.perReload(ClientState.perLevel(new LinkedHashMap<>(8, .75F, true), StructureMesh::close), StructureMesh::close);

    private record Part(RenderType type, VertexBuffer mesh) { }

    private final Object of;
    private final List<Part> parts = new ArrayList<>();

    private StructureMesh(Object of) { this.of = of; }

    /** The mesh of {@code view} while it shows {@code of}; draw: puts all its blocks into the buffers. */
    static StructureMesh of(StructureView view, Object of, BiConsumer<PoseStack, MultiBufferSource> draw) {
        StructureMesh m = MESHES.get(view);
        if (m != null && m.of == of) return m;
        if (m != null) { MESHES.remove(view); m.close(); }
        m = new StructureMesh(of);
        m.bake(draw);
        MESHES.put(view, m);
        for (var i = MESHES.values().iterator(); MESHES.size() > KEPT && i.hasNext(); ) { StructureMesh old = i.next(); i.remove(); old.close(); }
        return m;
    }

    private void bake(BiConsumer<PoseStack, MultiBufferSource> draw) {
        Map<RenderType, ByteBufferBuilder> memory = new LinkedHashMap<>();
        Map<RenderType, BufferBuilder> builders = new LinkedHashMap<>();
        PoseStack view = new PoseStack(), pose = new PoseStack();
        view.scale(1, -1, 1);
        view.mulPose(Axis.XP.rotationDegrees(StructureView.PITCH));
        view.mulPose(Axis.YP.rotationDegrees(StructureView.YAW));
        pose.last().normal().set(view.last().normal());
        try {
            draw.accept(pose, type -> builders.computeIfAbsent(type, t -> new BufferBuilder(memory.computeIfAbsent(t, k -> new ByteBufferBuilder(k.bufferSize())), t.mode(), t.format())));
            builders.forEach((type, b) -> {
                MeshData data = b.build();
                if (data == null) return;
                VertexBuffer mesh = new VertexBuffer(VertexBuffer.Usage.STATIC);
                parts.add(new Part(type, mesh));
                mesh.bind();
                mesh.upload(data);
            });
            VertexBuffer.unbind();
        } finally { memory.values().forEach(ByteBufferBuilder::close); }
    }

    /** pose: from the blocks of the structure to the screen. */
    void draw(Matrix4f pose) {
        Matrix4f at = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(pose);
        for (Part p : parts) {
            p.type.setupRenderState();
            ShaderInstance shader = RenderSystem.getShader();
            if (shader != null) { p.mesh.bind(); p.mesh.drawWithShader(at, RenderSystem.getProjectionMatrix(), shader); }
            p.type.clearRenderState();
        }
        VertexBuffer.unbind();
    }

    @Override
    public void close() { parts.forEach(p -> p.mesh.close()); parts.clear(); }
}
