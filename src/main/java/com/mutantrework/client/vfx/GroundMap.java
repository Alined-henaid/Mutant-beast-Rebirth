package com.mutantrework.client.vfx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Alturas del suelo alrededor de un punto. Permite pintar una textura casilla a casilla sobre el terreno real,
 * en vez de un plano que flota en los huecos y se hunde en las cuestas.
 */
final class GroundMap {
    static final float MAX_RADIUS = 12.0F;
    private static final int UP = 2;

    private final Vec3 center;
    private final int minX;
    private final int minZ;
    private final int side;
    private final int down;
    private final float[] heights;

    GroundMap(BlockGetter level, Vec3 center, float radius, int down) {
        this.center = center;
        this.down = down;
        float r = Math.min(radius, MAX_RADIUS);
        this.minX = Mth.floor(center.x - r);
        this.minZ = Mth.floor(center.z - r);
        this.side = Math.max(Mth.floor(center.x + r) - this.minX, Mth.floor(center.z + r) - this.minZ) + 1;
        this.heights = new float[this.side * this.side];
        this.scan(level);
    }

    /** Vuelve a leer el terreno, por si se rompieron bloques. */
    void scan(BlockGetter level) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < this.side; i++) {
            for (int j = 0; j < this.side; j++) {
                this.heights[i * this.side + j] = heightAt(level, pos, this.minX + i, this.center.y, this.minZ + j, this.down);
            }
        }
    }

    /** Altura del primer suelo con espacio encima, relativa a {@code y}. NaN si no hay. */
    static float heightAt(BlockGetter level, BlockPos.MutableBlockPos pos, int x, double y, int z, int down) {
        int base = Mth.floor(y + 0.01);
        boolean open = false;
        for (int by = base + UP; by >= base - down; by--) {
            pos.set(x, by, z);
            VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
            if (shape.isEmpty()) {
                open = true;
            } else if (open) {
                return (float) (by + Math.min(shape.max(Direction.Axis.Y), 1.0) - y);
            }
        }
        return Float.NaN;
    }

    AABB bounds() {
        return new AABB(this.minX, this.center.y - this.down, this.minZ,
                this.minX + this.side, this.center.y + UP + 1, this.minZ + this.side);
    }

    /** Pinta la textura centrada, con el radio y giro dados. {@code lift} separa capas para que no parpadeen. */
    void draw(PoseStack.Pose pose, VertexConsumer buffer, Vec3 camera, float radius, float rotation, float lift, int argb) {
        if (radius < 0.05F || argb >>> 24 < 4) return;
        float cos = Mth.cos(rotation) / (2.0F * radius);
        float sin = Mth.sin(rotation) / (2.0F * radius);
        float baseX = (float) (this.center.x - camera.x);
        float baseY = (float) (this.center.y - camera.y) + lift;
        float baseZ = (float) (this.center.z - camera.z);
        float reach = (radius + 0.75F) * (radius + 0.75F);
        for (int i = 0; i < this.side; i++) {
            float cellX = (float) (this.minX + i - this.center.x);
            float x0 = Math.max(cellX, -radius);
            float x1 = Math.min(cellX + 1.0F, radius);
            if (x0 >= x1) continue;
            for (int j = 0; j < this.side; j++) {
                float height = this.heights[i * this.side + j];
                if (Float.isNaN(height)) continue;
                float cellZ = (float) (this.minZ + j - this.center.z);
                float z0 = Math.max(cellZ, -radius);
                float z1 = Math.min(cellZ + 1.0F, radius);
                float midX = cellX + 0.5F;
                float midZ = cellZ + 0.5F;
                if (z0 >= z1 || midX * midX + midZ * midZ > reach) continue;
                float y = baseY + height;
                corner(pose, buffer, baseX, y, baseZ, x0, z0, cos, sin, argb);
                corner(pose, buffer, baseX, y, baseZ, x0, z1, cos, sin, argb);
                corner(pose, buffer, baseX, y, baseZ, x1, z1, cos, sin, argb);
                corner(pose, buffer, baseX, y, baseZ, x1, z0, cos, sin, argb);
            }
        }
    }

    private static void corner(PoseStack.Pose pose, VertexConsumer buffer, float baseX, float y, float baseZ,
                               float x, float z, float cos, float sin, int argb) {
        VfxDraw.vertex(pose, buffer, baseX + x, y, baseZ + z,
                0.5F + x * cos - z * sin, 0.5F + x * sin + z * cos, argb);
    }
}
