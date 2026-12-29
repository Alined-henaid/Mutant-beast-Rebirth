package com.mutantrework.client.vfx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Efectos pintados sobre el suelo. */
final class GroundEffects {
    private GroundEffects() {
    }

    /** Anillo que crece rapido, frena y se apaga. */
    static final class Ring extends VfxEffect {
        private final GroundMap ground;
        private final float radius;
        private final int color;

        Ring(ClientLevel level, Vec3 pos, float radius, int color, int duration, int depth) {
            super(level, duration);
            this.radius = Math.min(radius, GroundMap.MAX_RADIUS);
            this.color = color;
            this.ground = new GroundMap(level, pos, this.radius, depth);
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            float t = this.progress(partialTick);
            float left = 1.0F - t;
            float size = this.radius * (1.0F - left * left * left);
            float alpha = 1.0F - t * t;
            VertexConsumer buffer = buffers.getBuffer(VfxDraw.RING);
            this.ground.draw(pose, buffer, camera, size, 0.0F, 0.05F, VfxDraw.color(this.color, alpha * 0.8F));
            // Segundo anillo, claro y algo mas atrasado: da grosor a la onda
            this.ground.draw(pose, buffer, camera, size * 0.8F, 0.0F, 0.06F,
                    VfxDraw.color(VfxDraw.mix(this.color, 0xFFFFFF, 0.65F), alpha * 0.45F));
        }

        @Override
        AABB bounds() {
            return this.ground.bounds();
        }
    }

    /** Grieta: nace incandescente, se enfria y se desvanece. */
    static final class Crack extends VfxEffect {
        private static final int COLD = 0x15100C;
        private final GroundMap ground;
        private final float radius;
        private final float rotation;
        private final int color;

        Crack(ClientLevel level, Vec3 pos, float radius, int color, int duration, int depth) {
            super(level, duration);
            this.radius = Math.min(radius, GroundMap.MAX_RADIUS);
            this.color = color;
            this.rotation = level.random.nextFloat() * Mth.TWO_PI;
            this.ground = new GroundMap(level, pos, this.radius, depth);
        }

        @Override
        boolean tick() {
            if (this.age % 10 == 9) this.ground.scan(this.level);
            return super.tick();
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            float time = this.age + partialTick;
            float t = this.progress(partialTick);
            float size = this.radius * Mth.clamp(time / 2.0F, 0.3F, 1.0F);
            float alpha = 0.9F * (1.0F - Mth.clamp((t - 0.5F) * 2.0F, 0.0F, 1.0F));
            int rgb = VfxDraw.mix(VfxDraw.mix(this.color, 0xFFFFFF, 0.4F), COLD, time / 14.0F);
            this.ground.draw(pose, buffers.getBuffer(VfxDraw.CRACK), camera, size, this.rotation, 0.02F,
                    VfxDraw.color(rgb, alpha));
        }

        @Override
        AABB bounds() {
            return this.ground.bounds();
        }
    }

    /** Circulo de peligro que se llena desde el centro. */
    static final class Warning extends VfxEffect {
        private final GroundMap ground;
        private final float radius;
        private final int color;
        @Nullable
        private final Entity owner;

        Warning(ClientLevel level, Vec3 pos, float radius, int color, int duration, @Nullable Entity owner) {
            super(level, duration);
            this.radius = Math.min(radius, GroundMap.MAX_RADIUS);
            this.color = color;
            this.owner = owner;
            this.ground = new GroundMap(level, pos, this.radius, 4);
        }

        @Override
        boolean tick() {
            return super.tick() && (this.owner == null || !this.owner.isRemoved());
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            float t = this.progress(partialTick);
            float alpha = warningAlpha(this.age, this.duration, partialTick);
            VertexConsumer buffer = buffers.getBuffer(VfxDraw.WARNING);
            this.ground.draw(pose, buffer, camera, this.radius, 0.0F, 0.03F, VfxDraw.color(this.color, alpha));
            this.ground.draw(pose, buffer, camera, this.radius * t, (this.age + partialTick) * 0.03F, 0.04F,
                    VfxDraw.color(VfxDraw.mix(this.color, 0xFFFFFF, 0.3F), alpha * 0.8F));
        }

        @Override
        AABB bounds() {
            return this.ground.bounds();
        }

        @Override
        boolean isWarning() {
            return true;
        }
    }

    /** Franja de peligro delante de una entidad. La sigue hasta los dos tercios de la preparacion y se fija. */
    static final class Lane extends VfxEffect {
        private static final float WIDTH = 1.5F;
        private static final float START = 1.5F;
        private static final int PER_BLOCK = 2;

        private final Entity owner;
        private final int color;
        private final float[] heights;
        private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        private Vec3 origin = Vec3.ZERO;
        private Vec3 dir = Vec3.ZERO;

        Lane(ClientLevel level, Entity owner, float length, int color, int duration) {
            super(level, duration);
            this.owner = owner;
            this.color = color;
            this.heights = new float[Math.max(1, Mth.ceil((length - START) * PER_BLOCK))];
            this.aim();
        }

        private void aim() {
            this.origin = this.owner.position();
            this.dir = Vec3.directionFromRotation(0.0F, this.owner.getYHeadRot());
            for (int i = 0; i < this.heights.length; i++) {
                float distance = START + (i + 0.5F) / PER_BLOCK;
                this.heights[i] = GroundMap.heightAt(this.level, this.cursor,
                        Mth.floor(this.origin.x + this.dir.x * distance), this.origin.y,
                        Mth.floor(this.origin.z + this.dir.z * distance), 4);
            }
        }

        @Override
        boolean tick() {
            if (this.owner.isRemoved()) return false;
            if (this.age * 3 < this.duration * 2) this.aim();
            return super.tick();
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            float alpha = warningAlpha(this.age, this.duration, partialTick);
            float filled = this.progress(partialTick) * this.heights.length;
            float sideX = (float) -this.dir.z * WIDTH;
            float sideZ = (float) this.dir.x * WIDTH;
            float baseX = (float) (this.origin.x - camera.x);
            float baseY = (float) (this.origin.y - camera.y) + 0.03F;
            float baseZ = (float) (this.origin.z - camera.z);
            VertexConsumer buffer = buffers.getBuffer(VfxDraw.LANE);
            int empty = VfxDraw.color(this.color, alpha * 0.5F);
            int full = VfxDraw.color(VfxDraw.mix(this.color, 0xFFFFFF, 0.25F), alpha);
            for (int i = 0; i < this.heights.length; i++) {
                if (Float.isNaN(this.heights[i])) continue;
                float near = START + (float) i / PER_BLOCK;
                float far = near + 1.0F / PER_BLOCK;
                float x0 = baseX + (float) this.dir.x * near;
                float z0 = baseZ + (float) this.dir.z * near;
                float x1 = baseX + (float) this.dir.x * far;
                float z1 = baseZ + (float) this.dir.z * far;
                float y = baseY + this.heights[i];
                float u0 = (i % 4) * 0.25F;
                float u1 = u0 + 0.25F;
                int argb = i < filled ? full : empty;
                VfxDraw.vertex(pose, buffer, x0 - sideX, y, z0 - sideZ, u0, 0.0F, argb);
                VfxDraw.vertex(pose, buffer, x0 + sideX, y, z0 + sideZ, u0, 1.0F, argb);
                VfxDraw.vertex(pose, buffer, x1 + sideX, y, z1 + sideZ, u1, 1.0F, argb);
                VfxDraw.vertex(pose, buffer, x1 - sideX, y, z1 - sideZ, u1, 0.0F, argb);
            }
        }

        @Override
        AABB bounds() {
            return new AABB(this.origin, this.origin).inflate(START + this.heights.length / (float) PER_BLOCK + WIDTH);
        }

        @Override
        boolean isWarning() {
            return true;
        }
    }

    /** Aparece en 3 ticks y parpadea en los ultimos 4 (si los destellos estan activos). */
    static float warningAlpha(int age, int duration, float partialTick) {
        if (duration - age <= 4) return VfxConfig.FLASHES.get() && (duration - age) % 2 == 0 ? 0.4F : 1.0F;
        return 0.8F * Mth.clamp((age + partialTick) / 3.0F, 0.0F, 1.0F);
    }
}
