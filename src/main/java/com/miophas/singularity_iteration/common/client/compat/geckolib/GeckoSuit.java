// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.compat.geckolib;

import com.geckolib.animatable.GeoReplacedEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.animation.object.PlayState;
import com.geckolib.animation.state.AnimationTest;
import com.geckolib.util.GeckoLibUtil;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.armory.WingmanRig;
import com.miophas.singularity_iteration.common.client.suit.SuitKeyframes;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * 0.1.11.229 (AN1 part 3): the GeckoLib side of a suited player's keyframe animations, the same bridge as
 * {@link GeckoWingman}: the AN1 rig animated with {@code geckolib/animations/entity/suit_player.animation.json}, read back and laid
 * on the player's model ({@link WingmanRig#flatten}); armour and every layer draw as before. Loaded only with GeckoLib.
 */
public final class GeckoSuit implements SuitKeyframes.Driver {
    static final Identifier ANIMATIONS = Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "entity/suit_player");
    static final String PREFIX = "animation.suit.";

    private final Animatable animatable = new Animatable();
    private final GeckoPose<Animatable> model = new GeckoPose<>(ANIMATIONS);

    private GeckoSuit() {}

    public static GeckoSuit create() { return new GeckoSuit(); }

    private static final Map<String, RawAnimation> RAW = new HashMap<>();

    private static RawAnimation raw(String name) {
        return RAW.computeIfAbsent(name, n -> n.equals("hover") ? RawAnimation.begin().thenLoop(PREFIX + n) : RawAnimation.begin().thenPlay(PREFIX + n));
    }

    static final class Animatable implements GeoReplacedEntity {
        private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
        private final Map<Integer, Integer> triggers = new HashMap<>();

        @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

        @Override
        public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
            controllers.add(new AnimationController<Animatable>("suit", 3, this::suit));
        }

        private PlayState suit(AnimationTest<Animatable> state) {
            if (!(state.getData(GeckoPose.ENTITY) instanceof Player p)) return PlayState.STOP;
            SuitKeyframes.Pick pick = SuitKeyframes.pick(p);
            if (pick == null) { triggers.remove(p.getId()); return PlayState.STOP; }
            Integer last = triggers.put(p.getId(), pick.trigger());
            if (last == null || last != pick.trigger()) state.controller().reset();
            return state.setAndContinue(raw(pick.animation()));
        }
    }

    @Override
    public boolean pose(Player player, HumanoidModel<?> target, float partialTick, SuitKeyframes.Pick pick) {
        WingmanRig.Part[] parts = model.sample(animatable, player, partialTick, player.tickCount + partialTick, !pick.upper());
        if (parts == null) return false;
        float headY = target.head.yRot, headX = target.head.xRot;   // the vanilla look (net head yaw and pitch)
        set(target.body, parts[WingmanRig.BODY]);
        set(target.head, parts[WingmanRig.HEAD]);
        set(target.rightArm, parts[WingmanRig.RIGHT_ARM]);
        set(target.leftArm, parts[WingmanRig.LEFT_ARM]);
        if (!pick.upper()) {
            set(target.rightLeg, parts[WingmanRig.RIGHT_LEG]);
            set(target.leftLeg, parts[WingmanRig.LEFT_LEG]);
        }
        target.head.yRot += headY;
        target.head.xRot += Mth.clamp(headX, -0.8F, 0.8F);
        return true;
    }

    private static void set(ModelPart part, WingmanRig.Part p) {
        part.x = p.x();
        part.y = p.y();
        part.z = p.z();
        part.xRot = p.xRot();
        part.yRot = p.yRot();
        part.zRot = p.zRot();
    }
}
