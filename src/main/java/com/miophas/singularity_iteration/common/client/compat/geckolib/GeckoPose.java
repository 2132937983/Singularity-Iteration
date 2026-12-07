// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.compat.geckolib;

import com.geckolib.animatable.GeoAnimatable;
import com.geckolib.animation.AnimationProcessor;
import com.geckolib.animation.state.BoneSnapshot;
import com.geckolib.animation.state.ControllerState;
import com.geckolib.constant.DataTickets;
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.GeoRenderState;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.armory.WingmanRig;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/** Samples the shared humanoid rig for models drawn by Minecraft. */
final class GeckoPose<T extends GeoAnimatable> extends GeoModel<T> {
    static final DataTicket<Entity> ENTITY = DataTickets.create("siteration_pose_entity", Entity.class);
    private static final Identifier MODEL = Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "entity/si_humanoid_rig");
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "textures/entity/wingman_endoskeleton.png");

    private final Identifier animations;

    GeckoPose(Identifier animations) {
        this.animations = animations;
    }

    @Override
    public Identifier getModelResource(GeoRenderState state) {
        return MODEL;
    }

    @Override
    public Identifier getTextureResource(GeoRenderState state) {
        return TEXTURE;
    }

    @Override
    public Identifier getAnimationResource(T animatable) {
        return animations;
    }

    @Nullable
    WingmanRig.Part[] sample(T animatable, Entity entity, float partialTick, double age, boolean includeRoot) {
        GeoRenderState state = new GeoRenderState.Impl();
        long instanceId = entity.getId();
        state.addGeckolibData(DataTickets.ANIMATABLE_CLASS, animatable.getClass());
        state.addGeckolibData(DataTickets.ANIMATABLE_INSTANCE_ID, instanceId);
        state.addGeckolibData(DataTickets.ANIMATABLE_MANAGER, animatable.getAnimatableInstanceCache().getManagerForId(instanceId));
        state.addGeckolibData(DataTickets.PARTIAL_TICK, partialTick);
        state.addGeckolibData(DataTickets.TICK, age);
        state.addGeckolibData(ENTITY, entity);
        var model = getBakedModel(getModelResource(state));
        Map<String, BoneSnapshot> snapshots = new HashMap<>(WingmanRig.BONES);
        for (String name : WingmanRig.NAMES) {
            var bone = model.getBone(name).orElse(null);
            if (bone == null) return null;
            snapshots.put(name, BoneSnapshot.create(bone));
        }
        AnimationProcessor.extractControllerStates(animatable, state, this);
        ControllerState[] controllers = state.getGeckolibData(DataTickets.ANIMATION_CONTROLLER_STATES);
        if (controllers == null || controllers.length == 0) return null;
        BoneSnapshots bones = name -> Optional.ofNullable(snapshots.get(name));
        for (ControllerState controller : controllers) {
            AnimationProcessor.createBoneSnapshots(controller, bones);
        }

        float[][] degrees = new float[WingmanRig.BONES][3];
        float[][] offset = new float[WingmanRig.BONES][3];
        for (int i = includeRoot ? WingmanRig.ROOT : WingmanRig.BODY; i < WingmanRig.BONES; i++) {
            BoneSnapshot bone = snapshots.get(WingmanRig.NAMES[i]);
            // Restore the authored axes before flattening the rig into Minecraft's parts.
            degrees[i][0] = (float) -Math.toDegrees(bone.getBone().baseRotX() + bone.getRotX());
            degrees[i][1] = (float) -Math.toDegrees(bone.getBone().baseRotY() + bone.getRotY());
            degrees[i][2] = (float) Math.toDegrees(bone.getBone().baseRotZ() + bone.getRotZ());
            offset[i][0] = bone.getTranslateX();
            offset[i][1] = bone.getTranslateY();
            offset[i][2] = bone.getTranslateZ();
        }
        float[][][] local = WingmanRig.fromAuthored(degrees, offset);
        return WingmanRig.flatten(local[0], local[1]);
    }
}
