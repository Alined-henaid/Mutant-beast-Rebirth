package com.mutantrework.client.vfx;

import com.mutantrework.zombie.ZombieCombat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Efectos del golem de nieve mutante. */
final class IceEffects {
    private static final int SNOW = 0xEAF6FF;

    private IceEffects() {
    }

    static void shatter(ClientLevel level, Vec3 pos, float size, int color, int duration) {
        VfxManager.add(new Shards(level, pos, size, color, duration));
        RandomSource random = level.random;
        for (int i = VfxManager.amount(size * 7.0F); i > 0; i--) {
            Vec3 way = BurstEffects.sphere(random).scale(size * 0.09);
            VfxManager.smoke(pos.add(way.scale(3.0)), way.x, way.y + 0.02, way.z, SNOW, size * (0.5F + random.nextFloat() * 0.4F), 14 + random.nextInt(12));
        }
        CreeperEffects.sparks(level, pos, new Vec3(0.0, 0.4, 0.0), (int) (size * 8.0F), 0.16 * size, color);
    }

    /** Pinchos que brotan en olas desde el golem. */
    static final class Spikes extends VfxEffect {
        private record Spike(Vec3 base, Vec3 dir, double length, double width, float turn, int delay) {
        }

        private final List<Spike> spikes = new ArrayList<>();
        private final Vec3 pos;
        private final float radius;
        private final int color;

        Spikes(ClientLevel level, Vec3 pos, Vec3 dir, float radius, int color, int duration) {
            super(level, duration);
            this.pos = pos;
            this.radius = radius;
            this.color = color;
            RandomSource random = level.random;
            boolean ring = dir.lengthSqr() < 1.0E-4;
            double middle = Mth.atan2(dir.z, dir.x);
            double spread = ring ? Mth.TWO_PI : 2.0;
            for (int row = 0; row < 4; row++) {
                double far = 1.5 + row * (radius - 1.5) / 3.0;
                int count = Math.max(3, (int) (spread * far * (ring ? 0.65 : 0.8)));
                for (int i = 0; i < count; i++) {
                    double angle = middle + (((i + 0.2 + random.nextDouble() * 0.6) / count) - 0.5) * spread;
                    Vec3 out = new Vec3(Math.cos(angle), 0.0, Math.sin(angle));
                    Vec3 at = pos.add(out.scale(far + random.nextDouble() * 0.5 - 0.25));
                    double ground = ZombieCombat.ground(level, at.x, at.y, at.z, 2, 3);
                    if (Double.isNaN(ground)) continue;
                    this.spikes.add(new Spike(new Vec3(at.x, ground - 0.15, at.z), out.scale(0.35 + random.nextDouble() * 0.3).add(0.0, 1.0, 0.0).normalize(),
                            0.9 + random.nextDouble() * 0.6 + row * 0.25, 0.14 + random.nextDouble() * 0.12, random.nextFloat() * Mth.TWO_PI, row * 2));
                }
            }
        }

        @Override
        boolean tick() {
            for (Spike spike : this.spikes) {
                if (spike.delay == this.age) CreeperEffects.sparks(this.level, spike.base.add(0.0, 0.3, 0.0), new Vec3(0.0, 0.6, 0.0), 2, 0.2, SNOW);
            }
            if (this.age == 1) ScreenShake.add(this.pos, this.radius * 0.35F, this.radius * 5.0F, 10);
            return super.tick();
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            float time = this.age + partialTick;
            float down = Mth.square(Mth.clamp((time - this.duration + 8.0F) / 8.0F, 0.0F, 1.0F));
            IceShapes.frost(buffers, (buffer, alpha) -> {
                for (Spike spike : this.spikes) {
                    float up = Mth.clamp((time - spike.delay) / 2.5F, 0.0F, 1.0F) * (1.0F - down);
                    if (up > 0.01F) IceShapes.crystal(pose, buffer, spike.base.subtract(camera), spike.dir, spike.length * up, spike.width, spike.turn, this.color, 0.92F * alpha);
                }
            });
        }

        @Override
        AABB bounds() {
            return new AABB(this.pos, this.pos).inflate(this.radius + 1.0, 4.0, this.radius + 1.0);
        }
    }

    /** Un soplo: escarcha y copos en cono. */
    static final class Breath extends VfxEffect {
        private final Vec3 pos;
        private final Vec3 dir;
        private final float length;
        private final int color;

        Breath(ClientLevel level, Vec3 pos, Vec3 dir, float length, int color, int duration) {
            super(level, duration);
            this.pos = pos;
            this.dir = dir;
            this.length = length;
            this.color = color;
        }

        @Override
        boolean tick() {
            RandomSource random = this.level.random;
            double speed = this.length / 16.0;
            for (int i = VfxManager.amount(6.0F); i > 0; i--) {
                Vec3 way = this.dir.add(BurstEffects.sphere(random).scale(0.32 * random.nextDouble())).scale(speed * (0.7 + random.nextDouble() * 0.5));
                Vec3 at = this.pos.add(this.dir.scale(random.nextDouble() * 0.8));
                VfxManager.smoke(at, way.x, way.y, way.z, VfxDraw.mix(this.color, SNOW, random.nextFloat()), 0.5F + random.nextFloat() * 0.6F, 14 + random.nextInt(8));
            }
            for (int i = VfxManager.amount(4.0F); i > 0; i--) {
                Vec3 way = this.dir.add(BurstEffects.sphere(random).scale(0.38)).scale(speed * (0.9 + random.nextDouble() * 0.6));
                VfxManager.glow(this.pos, way, random.nextInt(3) == 0 ? 0xFFFFFF : this.color, 0.12F + random.nextFloat() * 0.1F, 12 + random.nextInt(8));
            }
            return super.tick();
        }
    }

    /** Trozos que saltan y caen. */
    private static final class Shards extends VfxEffect {
        private final Vec3 pos;
        private final Vec3[] ways;
        private final float size;
        private final int color;

        Shards(ClientLevel level, Vec3 pos, float size, int color, int duration) {
            super(level, duration);
            this.pos = pos;
            this.size = size;
            this.color = color;
            this.ways = new Vec3[Math.max(4, (int) (6 + size * 5.0F))];
            for (int i = 0; i < this.ways.length; i++) {
                this.ways[i] = BurstEffects.sphere(level.random).add(0.0, 0.5, 0.0).scale(size * (0.1 + level.random.nextDouble() * 0.08));
            }
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            float time = this.age + partialTick;
            float left = 1.0F - this.progress(partialTick);
            Vec3 center = this.pos.subtract(camera);
            IceShapes.frost(buffers, (buffer, alpha) -> {
                for (int i = 0; i < this.ways.length; i++) {
                    Vec3 at = center.add(this.ways[i].scale(time)).add(0.0, -0.012 * time * time, 0.0);
                    float spin = time * 0.35F + i * 2.4F;
                    Vec3 dir = new Vec3(Mth.cos(spin), Mth.sin(spin * 0.7F), Mth.sin(spin));
                    IceShapes.crystal(pose, buffer, at, dir.normalize(), this.size * 0.3 * Math.sqrt(left), this.size * 0.06 * left, spin, this.color, 0.95F * alpha);
                }
            });
        }

        @Override
        AABB bounds() {
            return new AABB(this.pos, this.pos).inflate(this.size * 3.0 + 1.0);
        }
    }
}
