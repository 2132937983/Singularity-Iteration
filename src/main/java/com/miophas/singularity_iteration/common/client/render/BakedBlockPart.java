// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;
import org.jspecify.annotations.Nullable;

/** A standalone baked JSON block model used by moving machine parts. */
public final class BakedBlockPart {
    private static final Map<Identifier, BakedBlockPart> KEYS = new ConcurrentHashMap<>();
    private final Identifier location;
    private final StandaloneModelKey<BlockStateModelPart> key;

    private BakedBlockPart(Identifier location) {
        this.location = location;
        this.key = new StandaloneModelKey<>(location::toString);
    }

    public static BakedBlockPart of(Identifier location) {
        return KEYS.computeIfAbsent(location, BakedBlockPart::new);
    }

    public void register(ModelEvent.RegisterStandalone event) {
        event.register(key, SimpleUnbakedStandaloneModel.simpleModelWrapper(location));
    }

    public @Nullable BlockStateModelPart get() {
        return Minecraft.getInstance().getModelManager().getStandaloneModel(key);
    }

    public @Nullable BlockStateModelPart get(ModelEvent.ModifyBakingResult event) {
        return event.getBakingResult().standaloneModels().get(key);
    }

    public static List<BakedQuad> quads(BlockStateModelPart model) {
        List<BakedQuad> all = new ArrayList<>(model.getQuads(null));
        for (Direction side : Direction.values()) all.addAll(model.getQuads(side));
        return all;
    }

    public static void render(PoseStack.Pose pose, VertexConsumer buffer, Iterable<BakedQuad> quads, int color, int light, int overlay) {
        QuadInstance instance = new QuadInstance();
        instance.setColor(color);
        instance.setLightCoords(light);
        instance.setOverlayCoords(overlay);
        for (BakedQuad quad : quads) buffer.putBakedQuad(pose, quad, instance);
    }
}
