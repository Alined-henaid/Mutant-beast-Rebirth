package com.mutantrework.client.vfx;

import com.mutantrework.vfx.Vfx;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Efectos del zombie mutante con armadura: grieta en llamas, corte, chispas de forja y rugido. */
final class FireEffects {
    private static final int EMBER = 0xFFD27A;

    private FireEffects() {
    }

    /** Chispa clara del fuego de ese color. */
    static int ember(int color) {
        return color == Vfx.PURPLE_FIRE ? 0xD9A8FF : EMBER;
    }

    /** Lo mas caliente: casi blanco. */
    static int core(int color) {
        return color == Vfx.PURPLE_FIRE ? 0xF3E4FF : 0xFFF1C8;
    }

    /** Llama suelta. La morada es propia: el juego no tiene una de ese color. */
    private static void flame(ClientLevel level, double x, double y, double z, double up, int color) {
        if (color != Vfx.PURPLE_FIRE) level.addParticle(ParticleTypes.FLAME, x, y, z, 0.0, up, 0.0);
        else VfxManager.glow(new Vec3(x, y + 0.1, z), new Vec3(0.0, up, 0.0), level.random.nextInt(3) == 0 ? 0xC98AFF : color, 0.28F, 16);
    }

    /** Franja de lava que se abre un bloque por tick, arde y se enfria. */
    static final class Fissure extends VfxEffect {
        private static final int PER_BLOCK = 2;
        private static final int CRUST = 0x140A06;

        private final Vec3 start;
        private final Vec3 dir;
        private final float width;
        private final int color;
        private final float[] heights;

        Fissure(ClientLevel level, Vec3 start, Vec3 path, float width, int color, int duration) {
            super(level, duration + 20);
            this.start = start;
            this.dir = path.normalize();
            this.width = width;
            this.color = color;
            this.heights = new float[Mth.clamp((int) (path.length() * PER_BLOCK), 1, 64)];
            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
            double y = start.y;
            boolean open = true;
            for (int i = 0; i < this.heights.length; i++) {
                Vec3 pos = this.at(i + 0.5F);
                float height = open ? GroundMap.heightAt(level, cursor, Mth.floor(pos.x), y, Mth.floor(pos.z), 3) : Float.NaN;
                // Se corta donde se corta el dano: en una pared o un precipicio
                open = !Float.isNaN(height) && height < 1.2F;
                if (open) y += height;
                this.heights[i] = open ? (float) (y - start.y) : Float.NaN;
            }
        }

        private Vec3 at(float segment) {
            return this.start.add(this.dir.scale(segment / PER_BLOCK));
        }

        @Override
        boolean tick() {
            RandomSource random = this.level.random;
            int front = this.age * PER_BLOCK;
            for (int i = front; i < front + PER_BLOCK && i < this.heights.length; i++) this.open(i, random);
            int burning = this.duration - 30;
            if (this.age < burning) {
                int reached = Math.min(front, this.heights.length);
                float fade = 1.0F - 0.6F * this.age / burning;
                for (int i = VfxManager.amount(reached * 0.16F * fade); i > 0; i--) this.burn(random.nextInt(reached), random);
            }
            return super.tick();
        }

        private void open(int i, RandomSource random) {
            if (Float.isNaN(this.heights[i])) return;
            Vec3 pos = this.at(i).add(0.0, this.heights[i] + 0.1, 0.0);
            if (i % 2 == 0) BurstEffects.debris(this.level, pos, 4, 0.8, 0.34);
            if (i % 4 == 0) ScreenShake.add(pos, 0.7F, 14.0F, 5);
            for (int n = VfxManager.amount(5.0F); n > 0; n--) {
                VfxManager.spark(pos, random.nextGaussian() * 0.12, 0.25 + random.nextDouble() * 0.35, random.nextGaussian() * 0.12,
                        random.nextBoolean() ? ember(this.color) : this.color, 0.18F + random.nextFloat() * 0.14F, 16 + random.nextInt(14));
            }
            for (int n = VfxManager.amount(2.0F); n > 0; n--) {
                flame(this.level, pos.x + random.nextGaussian() * 0.3, pos.y, pos.z + random.nextGaussian() * 0.3,
                        0.08 + random.nextDouble() * 0.12, this.color);
            }
            if (VfxConfig.FLASHES.get()) VfxManager.glow(pos.add(0.0, 0.3, 0.0), new Vec3(0.0, 0.03, 0.0), this.color, 1.3F, 8);
        }

        private void burn(int i, RandomSource random) {
            if (Float.isNaN(this.heights[i])) return;
            double side = (random.nextDouble() - 0.5) * this.width;
            Vec3 pos = this.at(i + random.nextFloat()).add(-this.dir.z * side, this.heights[i] + 0.08, this.dir.x * side);
            switch (random.nextInt(6)) {
                case 0, 1, 2 -> flame(this.level, pos.x, pos.y, pos.z, 0.03 + random.nextDouble() * 0.05, this.color);
                case 3, 4 -> VfxManager.spark(pos, random.nextGaussian() * 0.05, 0.18 + random.nextDouble() * 0.2,
                        random.nextGaussian() * 0.05, ember(this.color), 0.16F, 18 + random.nextInt(12));
                default -> {
                    if (this.color != Vfx.PURPLE_FIRE && random.nextInt(3) == 0) this.level.addParticle(ParticleTypes.LAVA, pos.x, pos.y, pos.z, 0.0, 0.0, 0.0);
                    VfxManager.smoke(pos, 0.0, 0.04, 0.0, 0x3A3532, 0.8F, 30);
                }
            }
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            float time = this.age + partialTick;
            // Los ultimos 30 ticks se enfria y desaparece
            float cold = Mth.clamp((time - (this.duration - 30)) / 30.0F, 0.0F, 1.0F);
            float pulse = 0.9F + 0.1F * Mth.sin(time * 0.35F);
            VertexConsumer buffer = buffers.getBuffer(VfxDraw.FISSURE);
            this.strip(pose, buffer, camera, time, this.width, 0.02F, VfxDraw.color(this.color == Vfx.PURPLE_FIRE ? 0x0C0614 : CRUST, 0.95F * (1.0F - cold * cold)));
            float heat = (1.0F - cold) * pulse;
            this.strip(pose, buffer, camera, time, this.width * 0.68F, 0.03F, VfxDraw.color(this.color, heat));
            this.strip(pose, buffer, camera, time, this.width * 0.34F, 0.04F, VfxDraw.color(this.color == Vfx.PURPLE_FIRE ? 0xE6C4FF : 0xFFE9A8, heat * 0.95F));
        }

        private void strip(PoseStack.Pose pose, VertexConsumer buffer, Vec3 camera, float time, float width, float lift, int argb) {
            if (argb >>> 24 < 4) return;
            float baseX = (float) (this.start.x - camera.x);
            float baseY = (float) (this.start.y - camera.y) + lift;
            float baseZ = (float) (this.start.z - camera.z);
            float dx = (float) this.dir.x;
            float dz = (float) this.dir.z;
            float reached = Math.min(time * PER_BLOCK, this.heights.length);
            for (int i = 0; i < reached; i++) {
                if (Float.isNaN(this.heights[i])) return;
                float near = (float) i / PER_BLOCK;
                float far = near + 1.0F / PER_BLOCK;
                // Se estrecha en la punta
                float w0 = width * this.taper(i, reached);
                float w1 = width * this.taper(i + 1, reached);
                float y = baseY + this.heights[i];
                float u0 = (i % 8) * 0.125F;
                float u1 = u0 + 0.125F;
                VfxDraw.vertex(pose, buffer, baseX + dx * near + dz * w0, y, baseZ + dz * near - dx * w0, u0, 0.0F, argb);
                VfxDraw.vertex(pose, buffer, baseX + dx * near - dz * w0, y, baseZ + dz * near + dx * w0, u0, 1.0F, argb);
                VfxDraw.vertex(pose, buffer, baseX + dx * far - dz * w1, y, baseZ + dz * far + dx * w1, u1, 1.0F, argb);
                VfxDraw.vertex(pose, buffer, baseX + dx * far + dz * w1, y, baseZ + dz * far - dx * w1, u1, 0.0F, argb);
            }
        }

        private float taper(int i, float reached) {
            return Mth.clamp((reached - i) / 6.0F, 0.0F, 1.0F);
        }

        @Override
        AABB bounds() {
            return new AABB(this.start, this.at(this.heights.length)).inflate(this.width, 6.0, this.width);
        }
    }

    /** Media luna que barre el aire siguiendo el hacha. */
    static final class Slash extends VfxEffect {
        private static final int SEGMENTS = 28;
        private static final float HALF = 1.75F;
        private static final float TAIL = 2.4F;

        private final Vec3 pos;
        private final Vec3 dir;
        private final float radius;
        /** 1 de derecha a izquierda, -1 al reves. */
        private final float side;
        private final int color;

        Slash(ClientLevel level, Vec3 pos, Vec3 dir, float size, int color, int duration) {
            super(level, duration);
            this.pos = pos;
            this.dir = dir;
            this.radius = Math.abs(size);
            this.side = Math.signum(size);
            this.color = color;
        }

        private float head(float time) {
            float t = Mth.clamp(time / (this.duration * 0.5F), 0.0F, 1.0F);
            return Mth.lerp(1.0F - (1.0F - t) * (1.0F - t), HALF, -HALF);
        }

        private Vec3 edge(float angle, float distance, float tilt) {
            float cos = Mth.cos(angle) * distance;
            float sin = Mth.sin(angle * this.side) * distance;
            // La derecha de dir es (-z, x)
            return new Vec3(this.dir.x * cos - this.dir.z * sin, tilt * angle * 0.12, this.dir.z * cos + this.dir.x * sin);
        }

        @Override
        boolean tick() {
            float angle = this.head(this.age);
            if (this.age * 2 <= this.duration) {
                RandomSource random = this.level.random;
                Vec3 tangent = this.edge(angle - Mth.HALF_PI, 0.28F, 0.0F);
                for (int i = VfxManager.amount(7.0F); i > 0; i--) {
                    Vec3 at = this.pos.add(this.edge(angle + random.nextFloat() * 0.5F, this.radius * (0.7F + 0.3F * random.nextFloat()), 1.0F));
                    VfxManager.spark(at, tangent.x + random.nextGaussian() * 0.05, random.nextDouble() * 0.12,
                            tangent.z + random.nextGaussian() * 0.05, random.nextBoolean() ? ember(this.color) : this.color, 0.17F, 12 + random.nextInt(8));
                }
            }
            return super.tick();
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            float t = this.progress(partialTick);
            float head = this.head(this.age + partialTick);
            float alpha = 1.0F - Mth.clamp((t - 0.45F) / 0.55F, 0.0F, 1.0F);
            float length = Math.min(TAIL, HALF - head);
            if (length < 0.02F) return;
            Vec3 base = this.pos.subtract(camera);
            VertexConsumer buffer = buffers.getBuffer(VfxDraw.SLASH);
            this.arc(pose, buffer, base, head, length, 0.42F, 1.0F, VfxDraw.color(this.color, alpha * 0.85F));
            this.arc(pose, buffer, base.add(0.0, 0.03, 0.0), head, length * 0.8F, 0.78F, 1.0F, VfxDraw.color(core(this.color), alpha));
        }

        private void arc(PoseStack.Pose pose, VertexConsumer buffer, Vec3 base, float head, float length, float inner, float outer, int argb) {
            for (int i = 0; i < SEGMENTS; i++) {
                float u0 = (float) i / SEGMENTS;
                float u1 = (float) (i + 1) / SEGMENTS;
                Vec3 in0 = base.add(this.edge(head + length * u0, this.radius * inner, 1.0F));
                Vec3 out0 = base.add(this.edge(head + length * u0, this.radius * outer, 1.0F));
                Vec3 in1 = base.add(this.edge(head + length * u1, this.radius * inner, 1.0F));
                Vec3 out1 = base.add(this.edge(head + length * u1, this.radius * outer, 1.0F));
                vertex(pose, buffer, in0, u0, 1.0F, argb);
                vertex(pose, buffer, out0, u0, 0.0F, argb);
                vertex(pose, buffer, out1, u1, 0.0F, argb);
                vertex(pose, buffer, in1, u1, 1.0F, argb);
            }
        }

        private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at, float u, float v, int argb) {
            VfxDraw.vertex(pose, buffer, (float) at.x, (float) at.y, (float) at.z, u, v, argb);
        }

        @Override
        AABB bounds() {
            return new AABB(this.pos, this.pos).inflate(this.radius, 1.0, this.radius);
        }
    }

    /** Anillos seguidos y temblor mientras dura el rugido. */
    static final class Roar extends VfxEffect {
        private final Entity owner;
        private final float radius;
        private final int color;

        Roar(ClientLevel level, Entity owner, float radius, int color, int duration) {
            super(level, duration);
            this.owner = owner;
            this.radius = radius;
            this.color = color;
        }

        @Override
        boolean tick() {
            if (this.owner.isRemoved()) return false;
            Vec3 pos = this.owner.position();
            if (this.age % 8 == 0) {
                VfxManager.add(new GroundEffects.Ring(this.level, pos, this.radius, this.color, 16, 3));
                ScreenShake.add(pos, 1.6F, this.radius * 2.5F, 12);
                BurstEffects.smoke(this.level, pos.add(0.0, 0.1, 0.0), 6, 1.6, 1.4F, 0.03);
            }
            // Aliento que sale de la boca
            RandomSource random = this.level.random;
            Vec3 look = Vec3.directionFromRotation(this.owner.getXRot(), this.owner.getYHeadRot());
            Vec3 mouth = pos.add(look.x * 1.2, this.owner.getBbHeight() * 0.95, look.z * 1.2);
            for (int i = VfxManager.amount(1.5F); i > 0; i--) {
                VfxManager.smoke(mouth, look.x * 0.25 + random.nextGaussian() * 0.05, 0.02 + random.nextGaussian() * 0.04,
                        look.z * 0.25 + random.nextGaussian() * 0.05, VfxDraw.mix(this.color, 0xFFFFFF, 0.5F), 0.8F, 18);
            }
            return super.tick();
        }
    }

    /** Metal recien golpeado: destello corto y lluvia de chispas. */
    static void forge(ClientLevel level, Vec3 pos, float size, int color) {
        RandomSource random = level.random;
        if (VfxConfig.FLASHES.get()) {
            VfxManager.glow(pos, Vec3.ZERO, core(color), size * 0.9F, 4);
            VfxManager.glow(pos, Vec3.ZERO, color, size * 1.6F, 9);
        }
        for (int i = VfxManager.amount(size * 11.0F); i > 0; i--) {
            Vec3 motion = BurstEffects.sphere(random).scale(0.1 + random.nextDouble() * 0.09 * size);
            VfxManager.spark(pos, motion.x, motion.y + 0.12, motion.z, random.nextInt(3) == 0 ? core(color) : random.nextBoolean() ? ember(color) : color,
                    0.14F + random.nextFloat() * 0.14F, 14 + random.nextInt(16));
        }
        for (int i = VfxManager.amount(size); i > 0; i--) {
            VfxManager.smoke(pos, random.nextGaussian() * 0.03, 0.05, random.nextGaussian() * 0.03, 0x4A443F, 0.8F, 24);
        }
    }
}
