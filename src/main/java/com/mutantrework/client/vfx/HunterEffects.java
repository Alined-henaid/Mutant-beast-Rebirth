package com.mutantrework.client.vfx;

import net.minecraft.client.Minecraft;
import org.joml.Vector3f;
import org.joml.Quaternionf;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Efectos del esqueleto cazador. */
final class HunterEffects {
    private static final int SHADOW = 0x23282C;

    private HunterEffects() {
    }

    /** Fogonazo: destello, chispas en cono y algo de humo. */
    static void muzzle(ClientLevel level, Vec3 pos, Vec3 dir, float size, int color) {
        RandomSource random = level.random;
        if (VfxConfig.FLASHES.get()) {
            VfxManager.glow(pos, dir.scale(0.05), 0xFFFFFF, size * 0.7F, 3);
            VfxManager.glow(pos, dir.scale(0.05), color, size * 1.4F, 6);
        }
        for (int i = VfxManager.amount(size * 7.0F); i > 0; i--) {
            Vec3 motion = dir.scale(0.2 + random.nextDouble() * 0.35).add(BurstEffects.sphere(random).scale(0.09));
            VfxManager.spark(pos, motion.x, motion.y, motion.z, random.nextInt(3) == 0 ? 0xFFFFFF : color,
                    0.1F + random.nextFloat() * 0.12F, 6 + random.nextInt(7));
        }
        for (int i = VfxManager.amount(size * 1.5F); i > 0; i--) {
            VfxManager.smoke(pos, dir.x * 0.08, 0.02, dir.z * 0.08, 0x9AA0A6, 0.5F + 0.3F * size, 16);
        }
    }

    /** Camuflaje: al cubrirse quedan seis hexagonos sueltos; al reaparecer, un destello en el ojo y chispas. */
    static void cloak(ClientLevel level, Vec3 pos, float size, int color, boolean reveal) {
        RandomSource random = level.random;
        if (!reveal) {
            VfxManager.add(new Hexes(level, pos, size, color));
            return;
        }
        if (VfxConfig.FLASHES.get()) VfxManager.glow(pos.add(0.0, size * 0.7, 0.0), Vec3.ZERO, color, size * 0.6F, 6);
        for (int i = VfxManager.amount(size * 7.0F); i > 0; i--) {
            Vec3 offset = BurstEffects.sphere(random).multiply(0.6, size * 0.8, 0.6);
            VfxManager.spark(pos.add(offset), offset.x * 0.12, 0.05, offset.z * 0.12, color, 0.08F + random.nextFloat() * 0.08F, 6 + random.nextInt(6));
        }
    }

    /** Hexagonos que flotan un instante donde estaba el cuerpo. */
    static final class Hexes extends VfxEffect {
        private static final int COUNT = 6;

        private final Vec3 pos;
        private final Vec3[] offsets = new Vec3[COUNT];
        private final float size;
        private final int color;

        Hexes(ClientLevel level, Vec3 pos, float size, int color) {
            super(level, 7);
            this.pos = pos;
            this.size = size;
            this.color = color;
            for (int i = 0; i < COUNT; i++) this.offsets[i] = BurstEffects.sphere(level.random).multiply(0.7, size, 0.7);
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            VertexConsumer buffer = buffers.getBuffer(VfxDraw.HEX);
            int argb = VfxDraw.color(this.color, 1.0F - this.progress(partialTick));
            Quaternionf turn = Minecraft.getInstance().gameRenderer.getMainCamera().rotation();
            for (int i = 0; i < COUNT; i++) {
                Vec3 at = this.pos.add(this.offsets[i]).subtract(camera);
                float half = 0.09F + 0.02F * i;
                Vector3f right = turn.transform(new Vector3f(half, 0.0F, 0.0F));
                Vector3f up = turn.transform(new Vector3f(0.0F, half, 0.0F));
                for (int c = 0; c < 4; c++) {
                    float s = c == 0 || c == 3 ? -1.0F : 1.0F;
                    float t = c < 2 ? -1.0F : 1.0F;
                    VfxDraw.vertex(pose, buffer, (float) at.x + right.x * s + up.x * t, (float) at.y + right.y * s + up.y * t,
                            (float) at.z + right.z * s + up.z * t, s * 0.5F + 0.5F, 0.5F - t * 0.5F, argb);
                }
            }
        }

        @Override
        AABB bounds() {
            return AABB.ofSize(this.pos, 2.0, this.size * 2.5, 2.0);
        }
    }

    /** Mina de aturdimiento: fogonazo blanco, dos anillos y una esfera de luz que se abre. */
    static void stun(ClientLevel level, Vec3 pos, float size, int color, int duration) {
        RandomSource random = level.random;
        if (VfxConfig.FLASHES.get()) {
            VfxManager.glow(pos.add(0.0, 0.8, 0.0), Vec3.ZERO, 0xFFFFFF, size * 1.6F, 5);
            VfxManager.glow(pos.add(0.0, 0.8, 0.0), Vec3.ZERO, color, size * 2.2F, 12);
        }
        VfxManager.add(new GroundEffects.Ring(level, pos, size, color, duration, 4));
        VfxManager.add(new GroundEffects.Ring(level, pos, size * 1.35F, 0xB9A4FF, duration + 8, 4));
        for (int i = VfxManager.amount(size * 14.0F); i > 0; i--) {
            Vec3 motion = BurstEffects.sphere(random).scale(size * 0.09);
            VfxManager.glow(pos.add(0.0, 0.5, 0.0), new Vec3(motion.x, Math.abs(motion.y), motion.z),
                    random.nextInt(3) == 0 ? 0xFFFFFF : color, 0.18F + random.nextFloat() * 0.18F, 14 + random.nextInt(12));
        }
        BurstEffects.smoke(level, pos, (int) (size * 2.0F), size * 0.4, 1.4F, 0.05);
        ScreenShake.add(pos, 1.6F, size * 5.0F, 12);
    }

    /** Los pies se entierran o salen. */
    static void burrow(ClientLevel level, Vec3 pos, float size, int color) {
        BurstEffects.debris(level, pos, (int) (size * 12.0F), size * 0.6, 0.3);
        BurstEffects.smoke(level, pos, (int) (size * 5.0F), size * 0.6, 1.1F, 0.03);
        VfxManager.add(new GroundEffects.Crack(level, pos, size * 1.6F, color, 70, 3));
        ScreenShake.add(pos, 0.7F, 10.0F, 8);
    }

    /** Anillos de frente que recorren la linea del disparo, con la onda del warden detras. */
    static final class Sonic extends VfxEffect {
        private static final int TRAVEL = 5;

        private final Vec3 start;
        private final Vec3 dir;
        private final Vec3 side;
        private final Vec3 up;
        private final double length;
        private final float size;
        private final int color;

        /** {@code way}: la linea entera; no puede ser nula. */
        Sonic(ClientLevel level, Vec3 start, Vec3 way, float size, int color, int duration) {
            super(level, duration + TRAVEL);
            this.start = start;
            this.length = way.length();
            this.dir = way.scale(1.0 / this.length);
            Vec3 across = this.dir.cross(Math.abs(this.dir.y) > 0.95 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0));
            this.side = across.normalize();
            this.up = this.side.cross(this.dir);
            this.size = size;
            this.color = color;
            if (VfxConfig.FLASHES.get()) VfxManager.glow(start, Vec3.ZERO, color, size * 3.0F, 8);
            ScreenShake.add(start, 2.2F, 24.0F, 14);
        }

        @Override
        boolean tick() {
            if (this.age < TRAVEL) {
                double step = this.length / TRAVEL;
                RandomSource random = this.level.random;
                for (double at = step * this.age; at < step * (this.age + 1); at += 1.0) {
                    Vec3 pos = this.start.add(this.dir.scale(at));
                    if ((int) at % 2 == 0) this.level.addParticle(ParticleTypes.SONIC_BOOM, pos.x, pos.y, pos.z, 0.0, 0.0, 0.0);
                    for (int i = VfxManager.amount(1.5F); i > 0; i--) {
                        Vec3 out = BurstEffects.sphere(random).scale(0.12);
                        VfxManager.glow(pos, out, this.color, 0.2F + random.nextFloat() * 0.2F, 14 + random.nextInt(10));
                    }
                }
            }
            return super.tick();
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            VertexConsumer buffer = buffers.getBuffer(VfxDraw.RING);
            float time = this.age + partialTick;
            for (double at = 0.5; at < this.length; at += 2.0) {
                float t = (time - (float) (at / this.length) * TRAVEL) / (this.duration - TRAVEL);
                if (t <= 0.0F || t >= 1.0F) continue;
                float left = 1.0F - t;
                double radius = this.size * (0.5 + 1.3 * (1.0F - left * left));
                int argb = VfxDraw.color(VfxDraw.mix(0xFFFFFF, this.color, t * 2.0F), left * 0.75F);
                Vec3 center = this.start.add(this.dir.scale(at)).subtract(camera);
                Vec3 x = this.side.scale(radius);
                Vec3 y = this.up.scale(radius);
                corner(pose, buffer, center.subtract(x).subtract(y), 0.0F, 0.0F, argb);
                corner(pose, buffer, center.subtract(x).add(y), 0.0F, 1.0F, argb);
                corner(pose, buffer, center.add(x).add(y), 1.0F, 1.0F, argb);
                corner(pose, buffer, center.add(x).subtract(y), 1.0F, 0.0F, argb);
            }
        }

        private static void corner(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at, float u, float v, int argb) {
            VfxDraw.vertex(pose, buffer, (float) at.x, (float) at.y, (float) at.z, u, v, argb);
        }

        @Override
        AABB bounds() {
            return new AABB(this.start, this.start.add(this.dir.scale(this.length))).inflate(this.size * 2.0);
        }
    }

    /** Tres cintas a distintas alturas siguiendo al que salta, y el polvo que levanta. */
    static final class Dash extends VfxEffect {
        private static final int FADE = 8;
        private static final float[] HEIGHTS = {0.15F, 0.5F, 0.85F};

        private final Entity entity;
        private final TrailEffect[] ribbons = new TrailEffect[HEIGHTS.length];

        Dash(ClientLevel level, Entity entity, float size, int color, int duration) {
            super(level, duration + FADE);
            this.entity = entity;
            for (int i = 0; i < HEIGHTS.length; i++) {
                this.ribbons[i] = new TrailEffect(level, entity, 0.55F * size, color,
                        new Vec3(0.0, entity.getBbHeight() * HEIGHTS[i], 0.0), duration);
            }
            BurstEffects.debris(level, entity.position(), (int) (size * 8.0F), 0.6, 0.25);
            BurstEffects.smoke(level, entity.position(), (int) (size * 6.0F), 0.7, 1.2F, 0.05);
        }

        @Override
        boolean tick() {
            for (TrailEffect ribbon : this.ribbons) ribbon.tick();
            if (this.age < this.duration - FADE && this.entity.onGround()) {
                BurstEffects.smoke(this.level, this.entity.position().add(0.0, 0.1, 0.0), 2, 0.4, 0.9F, 0.02);
            }
            return super.tick();
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            for (TrailEffect ribbon : this.ribbons) ribbon.render(pose, buffers, camera, partialTick);
        }

        @Override
        AABB bounds() {
            return this.ribbons[1].bounds();
        }
    }

    /** Rayos quebrados que saltan alrededor de una entidad y cambian de forma cada dos ticks. */
    static final class Arcs extends VfxEffect {
        private static final int STEPS = 6;

        private final Entity entity;
        private final float size;
        private final int color;
        private Vec3[][] bolts = {};

        Arcs(ClientLevel level, Entity entity, float size, int color, int duration) {
            super(level, duration);
            this.entity = entity;
            this.size = size;
            this.color = color;
            this.shuffle();
            if (size < 1.0F) return;
            Vec3 center = entity.getBoundingBox().getCenter();
            if (VfxConfig.FLASHES.get()) {
                VfxManager.glow(center, Vec3.ZERO, 0xFFFFFF, size * 1.2F, 4);
                VfxManager.glow(center, Vec3.ZERO, color, size * 2.0F, 10);
            }
            VfxManager.add(new GroundEffects.Ring(level, entity.position(), size * 1.4F, color, 12, 4));
            ScreenShake.add(center, 1.8F, 10.0F, 14);
        }

        private void shuffle() {
            RandomSource random = this.level.random;
            double height = Math.max(this.entity.getBbHeight(), 1.8);
            this.bolts = new Vec3[this.size < 1.0F ? 3 : 9][STEPS + 1];
            for (Vec3[] bolt : this.bolts) {
                double angle = random.nextDouble() * Math.PI * 2.0;
                double turn = (random.nextDouble() - 0.5) * 3.5;
                double low = random.nextDouble() * height * 0.4;
                double high = height * (0.6 + random.nextDouble() * 0.45);
                for (int i = 0; i <= STEPS; i++) {
                    double t = (double) i / STEPS;
                    double radius = 0.75 - 0.2 * t + (random.nextDouble() - 0.5) * 0.25;
                    bolt[i] = new Vec3(Math.cos(angle + turn * t) * radius, Mth.lerp(t, low, high) + (random.nextDouble() - 0.5) * 0.3,
                            Math.sin(angle + turn * t) * radius);
                }
            }
        }

        @Override
        boolean tick() {
            if (this.entity.isRemoved()) return false;
            if (this.age % 2 == 0) {
                this.shuffle();
                RandomSource random = this.level.random;
                for (int i = VfxManager.amount(this.size * 3.0F); i > 0; i--) {
                    Vec3 at = this.bolts[random.nextInt(this.bolts.length)][random.nextInt(STEPS + 1)];
                    Vec3 out = BurstEffects.sphere(random).scale(0.12);
                    VfxManager.spark(this.entity.position().add(at), out.x, out.y + 0.05, out.z, random.nextInt(3) == 0 ? 0xFFFFFF : this.color,
                            0.08F + random.nextFloat() * 0.08F, 6 + random.nextInt(6));
                }
            }
            return super.tick();
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            VertexConsumer buffer = buffers.getBuffer(VfxDraw.TRAIL);
            Vec3 origin = this.entity.getPosition(partialTick).subtract(camera);
            float alpha = this.size < 1.0F ? 0.9F : 1.0F - 0.6F * this.progress(partialTick);
            float width = 0.05F + 0.04F * this.size;
            for (Vec3[] bolt : this.bolts) {
                line(pose, buffer, origin, bolt, width * 2.4F, VfxDraw.color(this.color, alpha * 0.6F));
                line(pose, buffer, origin, bolt, width, VfxDraw.color(VfxDraw.mix(this.color, 0xFFFFFF, 0.8F), alpha));
            }
        }

        private static void line(PoseStack.Pose pose, VertexConsumer buffer, Vec3 origin, Vec3[] bolt, float width, int argb) {
            for (int i = 0; i < STEPS; i++) {
                Vec3 from = origin.add(bolt[i]);
                Vec3 to = origin.add(bolt[i + 1]);
                Vec3 side = to.subtract(from).cross(from);
                double length = side.length();
                if (length < 1.0E-4) continue;
                side = side.scale(width * 0.5 / length);
                // Solo la parte opaca de la textura: el rayo no se afina
                corner(pose, buffer, from.subtract(side), 0.0F, argb);
                corner(pose, buffer, from.add(side), 1.0F, argb);
                corner(pose, buffer, to.add(side), 1.0F, argb);
                corner(pose, buffer, to.subtract(side), 0.0F, argb);
            }
        }

        private static void corner(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at, float v, int argb) {
            VfxDraw.vertex(pose, buffer, (float) at.x, (float) at.y, (float) at.z, 0.1F, v, argb);
        }

        @Override
        AABB bounds() {
            return this.entity.getBoundingBox().inflate(1.5);
        }

        @Override
        boolean isWarning() {
            return this.size < 1.0F;
        }
    }
}
