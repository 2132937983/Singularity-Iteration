// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.turret;

import com.miophas.singularity_iteration.common.block.producer.mio_icif_block_laser_tower;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_laser_tower;
import com.miophas.singularity_iteration.common.client.machine.MachineModel;
import com.miophas.singularity_iteration.common.client.machine.rig.RigMesh;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** 0.1.11.461: draws the parts of an open turret where {@link GunMotion} and {@link StarMotion} put them. A closed one is drawn by its chunk. */
final class TurretRenderer implements BlockEntityRenderer<mio_icif_laser_tower> {
    private static final Artist ARTIST = new Artist();

    @Override
    public void render(mio_icif_laser_tower tower, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Turret turret = tower.getLevel() == Minecraft.getInstance().level ? Turrets.at(tower.getBlockPos()) : null;
        if (turret == null || !turret.drawn()) return;
        if (!(Minecraft.getInstance().getBlockRenderer().getBlockModel(tower.getBlockState()) instanceof MachineModel.Baked model)) return;   // a resource pack gave it another
        turret.advance(Turrets.now() + Turrets.partial());
        ARTIST.model = model;
        ARTIST.to = buffers.getBuffer(RenderType.cutout());
        ARTIST.pose.set(pose.last().pose());
        ARTIST.around = Math.max(LevelRenderer.getLightColor(tower.getLevel(), tower.getBlockPos()), LevelRenderer.getLightColor(tower.getLevel(), tower.getBlockPos().above()));
        ARTIST.light = light;
        turret.show(ARTIST, tower.getBlockState().getValue(mio_icif_block_laser_tower.ACTIVE));
        ARTIST.model = null;
        ARTIST.to = null;
    }

    /** Writes the parts into the buffer of the blocks; what has sunk into the block is cut off at its deck. */
    private static final class Artist implements TurretMath.Parts, RigMesh.Corner {
        final Matrix4f pose = new Matrix4f();
        MachineModel.Baked model;
        VertexConsumer to;
        int around, light;
        private int lit;
        private double floor;
        private final float[] shine = new float[4];
        /** The corners of the face at hand: place and texture. */
        private final float[][] face = new float[4][5];
        private int corner;

        @Override
        public void part(String name, float[] place, boolean fixed, double floor, double red, double green, double blue, double self) {
            RigMesh mesh = model.mesh(name);
            if (mesh == null) return;
            float[] m = place;
            if (fixed) RigMesh.compose(model.orient(), m = place.clone());
            shine[0] = (float) red;
            shine[1] = (float) green;
            shine[2] = (float) blue;
            shine[3] = (float) self;
            lit = MachineModel.glow(fixed ? light : around, shine[3]);
            this.floor = floor;
            corner = 0;
            mesh.write(m, shine, this);
        }

        @Override
        public void add(float x, float y, float z, float u, float v, int color, float nx, float ny, float nz) {
            if (floor < -9) {
                put(x, y, z, u, v, color, nx, ny, nz);
                return;
            }
            float[] c = face[corner];
            c[0] = x; c[1] = y; c[2] = z; c[3] = u; c[4] = v;
            if (++corner < 4) return;
            corner = 0;
            cut(color, nx, ny, nz);
        }

        /** The face above the floor: three, four or five corners, drawn as one or two faces. */
        private void cut(int color, float nx, float ny, float nz) {
            float[][] out = new float[6][];
            int n = 0;
            for (int i = 0; i < 4; i++) {
                float[] a = face[i], b = face[(i + 1) % 4];
                boolean in = a[1] >= floor, next = b[1] >= floor;
                if (in) out[n++] = a;
                if (in != next) {
                    float t = (float) ((floor - a[1]) / (b[1] - a[1]));
                    float[] e = new float[5];
                    for (int k = 0; k < 5; k++) e[k] = a[k] + (b[k] - a[k]) * t;
                    out[n++] = e;
                }
            }
            for (int i = 1; i + 1 < n; i += 2)
                for (float[] c : new float[][] {out[0], out[i], out[i + 1], out[Math.min(n - 1, i + 2)]}) put(c[0], c[1], c[2], c[3], c[4], color, nx, ny, nz);
        }

        private void put(float x, float y, float z, float u, float v, int color, float nx, float ny, float nz) {
            to.addVertex(pose.m00() * x + pose.m10() * y + pose.m20() * z + pose.m30(), pose.m01() * x + pose.m11() * y + pose.m21() * z + pose.m31(),
                pose.m02() * x + pose.m12() * y + pose.m22() * z + pose.m32(), color, u, v, OverlayTexture.NO_OVERLAY, lit, nx, ny, nz);
        }
    }

    @Override public boolean shouldRender(mio_icif_laser_tower tower, Vec3 eye) { return Turrets.at(tower.getBlockPos()) != null && tower.getBlockPos().distToCenterSqr(eye) < Turrets.REACH * Turrets.REACH; }
    @Override public int getViewDistance() { return (int) Turrets.REACH; }
    @Override public AABB getRenderBoundingBox(mio_icif_laser_tower tower) { return new AABB(tower.getBlockPos()).inflate(2, 0, 2).expandTowards(0, 2, 0); }
}
