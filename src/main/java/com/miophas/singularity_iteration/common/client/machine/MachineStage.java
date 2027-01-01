// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.block.producer.mio_icif_block_item_distributor_elc;
import com.miophas.singularity_iteration.common.client.machine.rig.RigBody;
import com.miophas.singularity_iteration.common.client.machine.rig.RigDef;
import com.miophas.singularity_iteration.common.client.machine.rig.RigMesh;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.machine.MachineGoodsPacket.Goods;
import com.miophas.singularity_iteration.common.machine.RunProperty;
import com.miophas.singularity_iteration.common.machine.storage.StorageBoxBlock;
import com.miophas.singularity_iteration.core.api.machine.MachineStatus;
import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

/**
 * 0.1.11.456 (PROJECT GENESIS): moves the machines that work and that somebody can see. Every other machine is part of its chunk
 * ({@link MachineModel}) and is not looked at here.
 *
 * <p>A machine comes on the stage when it is seen near the player and works (or has something to tell: a fault, how full it is). Its
 * chunk is then meshed without its parts and they are drawn here, all machines in one go with the texture and the render type of
 * blocks. It leaves when it has come to rest, or when it is too far away: first the chunk takes the parts back, then they are no
 * longer drawn. They stand in the same place both times, so nothing is seen of it.
 *
 * <p>When there are more machines than {@link Quality} allows, the stage gets smaller until they fit.
 */
public final class MachineStage implements BlockEntityRenderer<BlockEntity> {

    /** How far machines move (blocks), and how many at once. */
    public enum Quality {
        FULL(48, 640), NEAR(20, 160), OFF(0, 0);

        final int reach, most;

        Quality(int reach, int most) {
            this.reach = reach;
            this.most = most;
        }
    }

    /** Within this distance also the small parts are drawn. */
    private static final double DETAIL = 18;
    /** A machine leaves the stage only when it is this much farther away than where it came on. */
    private static final double SLACK = 1.2;
    /** Ticks: how often distances are looked at, how long a machine stays after it came to rest; and how long both draw the parts. */
    private static final int LOOK = 10, STAY = 100;
    public static final int OVERLAP = 14;
    /** Ticks: a machine that was seen standing so shortly ago has just been started, and gathers speed. */
    private static final int JUST = 20;
    /** What a store holds is read, not watched: its cells are drawn at every quality, this far away (blocks) and for so many stores. */
    private static final int GAUGE_REACH = 64, GAUGES = 1024;

    private static final class Actor {
        final BlockPos at;
        BlockState state;
        MachineModel.Baked model;
        RigBody body;
        /** Its parts are left out of the chunk. */
        boolean moves;
        /** Ticks since it came to rest; since the chunk was asked to take the parts back (-1: it was not). */
        int rested, leaving = -1;
        double distance;
        /** The brightest light at the six sides, for cells that lie on all of them, and when it was looked up. */
        int around, aroundAt = Integer.MIN_VALUE;

        Actor(BlockPos at) { this.at = at; }
    }

    private static final Long2ObjectOpenHashMap<Actor> ACTORS = ClientState.perLevel(new Long2ObjectOpenHashMap<>());
    /** The places whose parts are drawn here. The threads that mesh chunks read it. */
    private static final Set<Long> MOVING = ClientState.perLevel(ConcurrentHashMap.newKeySet());
    /** The model of a block state, {@link #NONE} when it has nothing to move. */
    private static final Map<BlockState, Object> MODELS = ClientState.perReload(new IdentityHashMap<>());
    private static final Object NONE = new Object();
    /** When a machine was last seen standing. */
    private static final Long2IntOpenHashMap STOOD = ClientState.perLevel(new Long2IntOpenHashMap());
    private static final MachineVitals SCRATCH = new MachineVitals();

    private static int ticks;
    /** The part of the reach that is used, less than 1 when there are too many machines. */
    private static double share = 1;
    private static Quality last = Quality.FULL;
    /** How many machines have their parts on the stage. The stores that only show their cells do not count. */
    private static int movers;

    // The chunks are meshed again after a reload: with all their parts.
    static { ClientState.onReload(() -> { ACTORS.clear(); MOVING.clear(); movers = 0; }); }

    /** Seconds on the clock of the machines. It stands while the game is paused. */
    private static double now() { return (ticks + Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true)) / 20.0; }

    static boolean moves(BlockPos at) { return !MOVING.isEmpty() && MOVING.contains(at.asLong()); }

    @Nullable
    private static MachineModel.Baked model(BlockState state) {
        Object model = MODELS.get(state);
        if (model == null) {
            // Nothing is remembered before the models are there. A model that another mod has wrapped stays with its chunk.
            var baked = Minecraft.getInstance().getBlockRenderer().getBlockModel(state);
            MODELS.put(state, model = baked instanceof MachineModel.Baked machine && !machine.rig.parts().isEmpty() ? machine : NONE);
        }
        return model == NONE ? null : (MachineModel.Baked) model;
    }

    // ------------------------------------------------------------------ who is on the stage

    private static void tell(Actor actor, BlockEntity machine) {
        MachineVitals now = ClientVitals.read(machine, SCRATCH);
        actor.body.tell(now.status() == MachineStatus.RUNNING,
            now.status() == MachineStatus.NO_POWER ? RigBody.Fault.NO_POWER : now.status() == MachineStatus.BLOCKED ? RigBody.Fault.BLOCKED : RigBody.Fault.NONE,
            now.load(), now.speed(), now.heat(), now.flow(), now.level());
        if (!actor.model.goods || !Goods.shown(now)) return;   // what it had in hand stays there while it runs down
        Goods goods = ClientVitals.goods(actor.at.asLong());
        if (goods == null) return;
        actor.body.tellGoods(GoodsLooks.of(goods.piece()), GoodsLooks.of(goods.product()), GoodsLooks.of(goods.fluid()),
            goods.followed() ? goods.done(machine.getLevel().getGameTime()) : -1);
        for (int i = 0; i < MachineVitals.MAX_CELLS; i++) actor.body.tellCell(i, i < goods.cells().size() ? GoodsLooks.of(goods.cells().get(i)) : null);
    }

    /** The machine at this place when it is on the stage, or comes on it now. */
    @Nullable
    private static Actor actor(BlockEntity machine) {
        BlockPos at = machine.getBlockPos();
        Actor actor = ACTORS.get(at.asLong());
        if (actor != null) return actor;
        MachineModel.Baked model = model(machine.getBlockState());
        if (model == null) return null;
        MachineVitals now = ClientVitals.read(machine, SCRATCH);
        boolean runs = now.status() == MachineStatus.RUNNING;
        if (!runs) {
            STOOD.put(at.asLong(), ticks);
            // One that stands is whole in its chunk, unless it shows what it holds or what is wrong.
            if (!(now.level() >= 0 && model.gauge) && !(now.status() != MachineStatus.OFF && model.lamp)) return null;
        }
        Quality quality = FcsClientConfig.machineMotion();
        double distance = distance(at);
        boolean fits = distance <= quality.reach * share && movers < quality.most;
        if (!fits && !(now.level() >= 0 && model.gauge && distance <= GAUGE_REACH && ACTORS.size() - movers < GAUGES)) return null;
        actor = new Actor(at.immutable());
        actor.state = machine.getBlockState();
        actor.model = model;
        actor.distance = distance;
        actor.body = new RigBody(model.rig, at.asLong());
        if (runs && STOOD.containsKey(at.asLong()) && ticks - STOOD.get(at.asLong()) <= JUST) actor.body.tell(false, RigBody.Fault.NONE, 0, 0, 0, 0, now.level());
        STOOD.remove(at.asLong());
        tell(actor, machine);
        ACTORS.put(at.asLong(), actor);
        if (fits && model.moving && actor.body.running()) move(actor);
        return actor;
    }

    private static double distance(BlockPos at) {
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        return Math.sqrt(at.distToCenterSqr(eye.x, eye.y, eye.z));
    }

    private static void move(Actor actor) {
        actor.rested = 0;
        if (actor.moves && actor.leaving < 0) return;
        actor.leaving = -1;     // also one that was about to go: its chunk may have the parts already
        if (!actor.moves) movers++;
        actor.moves = true;
        MOVING.add(actor.at.asLong());
        mesh(actor.at);
    }

    /** The chunk is asked to take the parts back. */
    private static void leave(Actor actor) {
        if (!actor.moves || actor.leaving >= 0) return;
        actor.leaving = 0;
        MOVING.remove(actor.at.asLong());
        mesh(actor.at);
    }

    /** Another block may stand there already, and its chunk may be meshed without the parts. */
    private static void gone(Actor actor) {
        if (MOVING.remove(actor.at.asLong())) mesh(actor.at);
    }

    private static void mesh(BlockPos at) {
        Minecraft.getInstance().levelRenderer.setSectionDirty(SectionPos.blockToSectionCoord(at.getX()), SectionPos.blockToSectionCoord(at.getY()), SectionPos.blockToSectionCoord(at.getZ()));
    }

    // 0.1.11.461: machines with a renderer of their own that take their parts out of the chunk mesh while they move them (the turrets)

    /** The chunk leaves the parts of the machine at this place to the caller. */
    public static void take(BlockPos at) { if (MOVING.add(at.asLong())) mesh(at); }

    /** The chunk takes them back. Draw them as they stand at rest for {@link #OVERLAP} more ticks: it is meshed in the meantime. */
    public static void giveBack(BlockPos at) { if (MOVING.remove(at.asLong())) mesh(at); }

    @EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
    static final class Ticks {
        private Ticks() {}

        @SubscribeEvent
        static void tick(ClientTickEvent.Post event) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || mc.isPaused()) return;
            ticks++;
            Quality quality = FcsClientConfig.machineMotion();
            if (ACTORS.isEmpty()) movers = 0;
            if (quality != last || movers == 0) share = 1;
            last = quality;
            if (!ACTORS.isEmpty()) MachineStage.tick(mc.level, quality);
        }
    }

    private static void tick(ClientLevel level, Quality quality) {
        boolean look = ticks % LOOK == 0;
        if (look) share = Math.clamp(share * (movers >= quality.most ? 0.9 : movers < quality.most * 0.7 ? 1.1 : 1), 0.2, 1);
        double reach = quality.reach * share * SLACK, now = now();
        MachineAir.begin(level);
        int count = 0;
        for (var all = ACTORS.long2ObjectEntrySet().fastIterator(); all.hasNext(); ) {
            Actor actor = all.next().getValue();
            BlockEntity machine = level.getBlockEntity(actor.at);
            BlockState state = machine == null ? null : machine.getBlockState();
            if (state == null || state.getBlock() != actor.state.getBlock()) {
                gone(actor);
                all.remove();
                continue;
            }
            if (state != actor.state) {
                MachineModel.Baked model = model(state);
                if (model == null) {
                    gone(actor);
                    all.remove();
                    continue;
                }
                actor.state = state;
                actor.model = model;
                actor.body.refit(model.rig);
            }
            tell(actor, machine);
            if (look) actor.distance = distance(actor.at);
            boolean far = actor.distance > reach, gauge = actor.model.gauge && actor.body.level() >= 0;
            if (actor.body.running() && actor.model.moving && !far && (actor.moves || movers < quality.most)) move(actor);
            if (actor.moves) {
                if (actor.leaving >= 0) {
                    if (++actor.leaving > OVERLAP) actor.moves = false;
                } else if (far) {
                    leave(actor);
                } else if (!actor.body.rests()) {
                    actor.rested = 0;
                } else if (++actor.rested > STAY) {
                    leave(actor);
                }
            }
            if (!actor.moves && (gauge ? actor.distance > GAUGE_REACH * SLACK : far || !actor.body.running() && !actor.body.signals())) {
                all.remove();
                continue;
            }
            // Nobody may be looking: a machine behind the player still runs down.
            actor.body.advance(now);
            if (!actor.moves) continue;
            count++;
            MachineAir.breathe(level, actor.at, actor.model, actor.body, actor.distance);
        }
        movers = count;
    }

    // ------------------------------------------------------------------ the picture

    private static final float[] PLACE = new float[12], LIGHT = new float[4], TONES = new float[3 * com.miophas.singularity_iteration.common.client.machine.rig.Goods.TONES];

    /** Writes the corners into the buffer of the blocks. */
    private static final class Pen implements RigMesh.Corner {
        final Matrix4f pose = new Matrix4f();
        VertexConsumer to;
        int light;

        @Override
        public void add(float x, float y, float z, float u, float v, int color, float nx, float ny, float nz) {
            to.addVertex(pose.m00() * x + pose.m10() * y + pose.m20() * z + pose.m30(), pose.m01() * x + pose.m11() * y + pose.m21() * z + pose.m31(),
                pose.m02() * x + pose.m12() * y + pose.m22() * z + pose.m32(), color, u, v, OverlayTexture.NO_OVERLAY, light, nx, ny, nz);
        }
    }
    private static final Pen PEN = new Pen();

    @Override
    public void render(BlockEntity machine, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) { draw(machine, pose, buffers); }

    /** Draws what moves on a machine. A machine with a renderer of its own calls it from there. */
    public static void draw(BlockEntity machine, PoseStack pose, MultiBufferSource buffers) {
        if (machine.getLevel() != Minecraft.getInstance().level) return;
        Actor actor = actor(machine);
        if (actor == null) return;
        RigBody body = actor.body;
        body.advance(now());
        MachineModel.Baked model = actor.model;
        boolean near = actor.distance < DETAIL;
        VertexConsumer to = null;
        int sideLight = -1;
        Direction litSide = null;
        for (int i = 0; i < model.meshes.length; i++) {
            RigDef.Part part = model.rig.parts().get(i);
            if (!actor.moves && part.show() != RigDef.Show.LEVEL && part.show() != RigDef.Show.FAULT || !body.shows(part, near)) continue;
            if (part.goods() != null && part.goods().of() == com.miophas.singularity_iteration.common.client.machine.rig.Goods.Of.CELL && model.sides[i] != null && !before(model.sides[i], actor.at)) continue;
            if (to == null) {
                PEN.to = to = buffers.getBuffer(RenderType.cutout());
                PEN.pose.set(pose.last().pose());
            }
            body.pose(part, PLACE);
            RigMesh.compose(model.orient, PLACE);
            body.light(part, LIGHT);
            if (sideLight < 0 || model.sides[i] != litSide) {
                litSide = model.sides[i];
                sideLight = litSide == null ? around(actor, machine.getLevel()) : LevelRenderer.getLightColor(machine.getLevel(), actor.state, actor.at.relative(litSide));
            }
            PEN.light = MachineModel.glow(sideLight, LIGHT[3]);
            if (!part.shaped()) {
                model.meshes[i].write(PLACE, LIGHT, PEN);
                continue;
            }
            RigMesh[] shape = GoodsLooks.shape(body.form(part));
            body.tones(part, TONES);
            for (int t = 0; t < shape.length; t++) {
                if (shape[t] == null) continue;
                System.arraycopy(TONES, t * 3, LIGHT, 0, 3);
                shape[t].write(PLACE, LIGHT, PEN);
            }
        }
        PEN.to = null;
    }

    /** Cells lie at the back of their window: only who stands before that side can see them. */
    private static boolean before(Direction side, BlockPos at) {
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double off = eye.get(side.getAxis()) - at.get(side.getAxis());
        return side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? off > 1 : off < 0;
    }

    /** Inside a block it is dark: what lies on all its sides takes the brightest of them. */
    private static int around(Actor actor, Level level) {
        if (ticks - actor.aroundAt >= 0 && ticks - actor.aroundAt < LOOK) return actor.around;
        int block = 0, sky = 0;
        for (Direction d : Direction.values()) {
            int light = LevelRenderer.getLightColor(level, actor.state, actor.at.relative(d));
            block = Math.max(block, LightTexture.block(light));
            sky = Math.max(sky, LightTexture.sky(light));
        }
        actor.aroundAt = ticks;
        return actor.around = LightTexture.pack(block, sky);
    }

    /** Most machines stand still; they are turned away here. */
    @Override
    public boolean shouldRender(BlockEntity machine, Vec3 eye) {
        if (ACTORS.containsKey(machine.getBlockPos().asLong())) return true;
        MachineModel.Baked model = model(machine.getBlockState());
        int reach = model == null ? 0 : model.gauge ? GAUGE_REACH : Quality.FULL.reach;
        return machine.getBlockPos().distToCenterSqr(eye.x, eye.y, eye.z) < reach * reach;
    }

    @Override public int getViewDistance() { return GAUGE_REACH + 16; }
    @Override public AABB getRenderBoundingBox(BlockEntity machine) { return new AABB(machine.getBlockPos()); }

    @EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    static final class Registration {
        private Registration() {}

        /** All block entities of the mod that can run or hold energy. The machines with a renderer of their own replace this one later. */
        @SuppressWarnings({"unchecked", "rawtypes"})
        @SubscribeEvent(priority = EventPriority.HIGHEST)
        static void renderers(EntityRenderersEvent.RegisterRenderers event) {
            MachineStage stage = new MachineStage();
            for (BlockEntityType<?> type : BuiltInRegistries.BLOCK_ENTITY_TYPE) {
                if (!BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type).getNamespace().equals(Singularity_Iteration.MOD_ID)) continue;
                for (Block block : type.getValidBlocks())
                    if (RunProperty.exists(block.defaultBlockState()) || block instanceof StorageBoxBlock || block instanceof mio_icif_block_item_distributor_elc) {
                        event.registerBlockEntityRenderer((BlockEntityType) type, context -> stage);
                        break;
                    }
            }
        }
    }
}
