package com.mutantrework.client.vfx;

import com.mutantrework.vfx.Vfx;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Efectos del creeper mutante. */
final class CreeperEffects {
    private static final int HOT = 0xFFD9C2;
    private static final int ORANGE = 0xFF8A3A;
    private static final int BLUE = 0x7FC8FF;
    private static final int SOOT = 0x232326;
    private static final int SLIME = 0x9BD42A;

    private CreeperEffects() {
    }

    // --- En el suelo ---

    /** Marca que se cierra del borde al centro. */
    static final class Mark extends VfxEffect {
        private final Vec3 pos;
        private final GroundMap ground;
        private final float radius;
        private final int color;
        private final RenderType texture;
        @Nullable
        private final Entity owner;

        Mark(ClientLevel level, Vec3 pos, float radius, int color, int duration, @Nullable Entity owner, RenderType texture) {
            super(level, duration);
            this.pos = pos;
            this.radius = Math.min(radius, GroundMap.MAX_RADIUS);
            this.color = color;
            this.owner = owner;
            this.texture = texture;
            this.ground = new GroundMap(level, pos, this.radius, 4);
        }

        @Override
        boolean tick() {
            if (this.texture == VfxDraw.CIRCUIT) {
                // La luz del centro late cada vez mas rapido
                int period = Math.max(6, (int) Mth.lerp(this.progress(0.0F), 20.0F, 6.0F));
                if (this.age % period == 0) VfxManager.glow(this.pos.add(0.0, 0.35, 0.0), Vec3.ZERO, this.color, 0.9F, period / 2 + 2);
            }
            return super.tick() && (this.owner == null || !this.owner.isRemoved());
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            float t = this.progress(partialTick);
            float alpha = GroundEffects.warningAlpha(this.age, this.duration, partialTick);
            float spin = this.texture == VfxDraw.MARK ? (this.age + partialTick) * 0.02F : 0.0F;
            this.ground.draw(pose, buffers.getBuffer(this.texture), camera, this.radius, spin, 0.03F,
                    VfxDraw.color(VfxDraw.mix(this.color, 0xFFFFFF, 0.15F * t), alpha * (0.6F + 0.4F * t)));
            this.ground.draw(pose, buffers.getBuffer(VfxDraw.RING), camera, this.radius * (1.0F - t), 0.0F, 0.04F,
                    VfxDraw.color(VfxDraw.mix(this.color, HOT, 0.5F), alpha));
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

    /** Franja con flechas que avanzan. */
    static final class Line extends VfxEffect {
        private static final int PER_BLOCK = 2;
        private static final int MAX = 48 * PER_BLOCK;

        private final Vec3 start;
        private final Vec3 dir;
        private final float width;
        private final int color;
        private final float[] heights;
        @Nullable
        private final Entity owner;

        Line(ClientLevel level, Vec3 start, Vec3 way, float width, int color, int duration, @Nullable Entity owner) {
            super(level, duration);
            this.start = start;
            this.width = width;
            this.color = color;
            this.owner = owner;
            double length = Math.max(0.5, way.horizontalDistance());
            this.dir = new Vec3(way.x / length, way.y / length, way.z / length);
            this.heights = new float[Mth.clamp((int) (length * PER_BLOCK), 1, MAX)];
            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
            for (int i = 0; i < this.heights.length; i++) {
                Vec3 at = start.add(this.dir.scale((i + 0.5) / PER_BLOCK));
                float ground = GroundMap.heightAt(level, cursor, Mth.floor(at.x), at.y, Mth.floor(at.z), 4);
                this.heights[i] = (float) (at.y - start.y) + (Float.isNaN(ground) ? 0.0F : ground);
            }
        }

        @Override
        boolean tick() {
            return super.tick() && (this.owner == null || !this.owner.isRemoved());
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            float time = this.age + partialTick;
            float alpha = GroundEffects.warningAlpha(this.age, this.duration, partialTick);
            // Se extiende desde el origen en los primeros ticks
            int shown = Math.min(this.heights.length, (int) (time / 6.0F * this.heights.length) + 1);
            Vec3 base = this.start.subtract(camera);
            Vec3 side = new Vec3(-this.dir.z, 0.0, this.dir.x).scale(this.width);
            VertexConsumer buffer = buffers.getBuffer(VfxDraw.LANE);
            float scroll = Mth.frac(-time * 0.06F);
            int argb = VfxDraw.color(VfxDraw.mix(this.color, 0xFFFFFF, 0.2F * this.progress(partialTick)), alpha);
            for (int i = 0; i < shown; i++) {
                Vec3 near = base.add(this.dir.x * i / PER_BLOCK, this.heights[i] + 0.04, this.dir.z * i / PER_BLOCK);
                Vec3 far = near.add(this.dir.x / PER_BLOCK, 0.0, this.dir.z / PER_BLOCK);
                float u0 = scroll + i * 0.25F;
                Shapes.corner(pose, buffer, near.subtract(side), u0, 0.0F, argb);
                Shapes.corner(pose, buffer, near.add(side), u0, 1.0F, argb);
                Shapes.corner(pose, buffer, far.add(side), u0 + 0.25F, 1.0F, argb);
                Shapes.corner(pose, buffer, far.subtract(side), u0 + 0.25F, 0.0F, argb);
            }
        }

        @Override
        AABB bounds() {
            return new AABB(this.start, this.start.add(this.dir.scale((double) this.heights.length / PER_BLOCK))).inflate(3.0);
        }

        @Override
        boolean isWarning() {
            return true;
        }
    }

    /** Dibujo quieto en el suelo que se desvanece: pisadas, quemaduras y manchas. */
    static final class Decal extends VfxEffect {
        private final GroundMap ground;
        private final float radius;
        private final float rotation;
        private final int color;
        private final RenderType texture;

        Decal(ClientLevel level, Vec3 pos, float radius, float rotation, int color, int duration, RenderType texture) {
            super(level, duration);
            this.radius = radius;
            this.rotation = rotation;
            this.color = color;
            this.texture = texture;
            this.ground = new GroundMap(level, pos, radius, 2);
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            float t = this.progress(partialTick);
            this.ground.draw(pose, buffers.getBuffer(this.texture), camera, this.radius, this.rotation, 0.015F,
                    VfxDraw.color(this.color, 0.75F * (1.0F - t * t)));
        }

        @Override
        AABB bounds() {
            return this.ground.bounds();
        }
    }

    static void scorch(ClientLevel level, Vec3 pos, Vec3 dir, float size, int color, int duration) {
        VfxManager.add(new Decal(level, pos, size, (float) Mth.atan2(dir.x, dir.z), color, duration, VfxDraw.SCORCH));
    }

    // --- En el aire ---

    /** Esfera que crece frenando y se apaga. */
    static final class Shell extends VfxEffect {
        private final Vec3 pos;
        private final float radius;
        private final int color;

        Shell(ClientLevel level, Vec3 pos, float radius, int color, int duration) {
            super(level, duration);
            this.pos = pos;
            this.radius = radius;
            this.color = color;
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            float t = this.progress(partialTick);
            float left = 1.0F - t;
            float size = this.radius * (1.0F - left * left * left);
            float power = VfxConfig.FLASHES.get() ? 1.0F : 0.5F;
            Shapes.sphere(pose, buffers.getBuffer(VfxDraw.SOLID), this.pos.subtract(camera), size,
                    VfxDraw.mix(HOT, this.color, t * 2.0F), 0.35F * left * power, 0.95F * left * power);
        }

        @Override
        AABB bounds() {
            return AABB.ofSize(this.pos, this.radius * 2.0, this.radius * 2.0, this.radius * 2.0);
        }
    }

    /** Dibujo plano orientado: onda de placa, anillo de perforacion o destello en cruz. */
    static final class Stamp extends VfxEffect {
        private final Vec3 pos;
        /** Nula: mira a la camara. */
        @Nullable
        private final Vec3 normal;
        private final float from;
        private final float to;
        private final int color;
        private final int end;
        private final RenderType texture;

        Stamp(ClientLevel level, Vec3 pos, @Nullable Vec3 normal, float from, float to, int color, int end, int duration, RenderType texture) {
            super(level, duration);
            this.pos = pos;
            this.normal = normal == null || normal.lengthSqr() < 1.0E-4 ? null : normal.normalize();
            this.from = from;
            this.to = to;
            this.color = color;
            this.end = end;
            this.texture = texture;
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            float t = this.progress(partialTick);
            float left = 1.0F - t;
            float size = Mth.lerp(1.0F - left * left, this.from, this.to);
            Vec3 at = this.pos.subtract(camera);
            if (at.lengthSqr() < 1.0E-4) return;
            Vec3 facing = this.normal == null ? at.normalize() : this.normal;
            Shapes.disc(pose, buffers.getBuffer(this.texture), at, facing, size, VfxDraw.color(VfxDraw.mix(this.color, this.end, t), 1.0F - t * t));
        }

        @Override
        AABB bounds() {
            return AABB.ofSize(this.pos, this.to * 2.0 + 1.0, this.to * 2.0 + 1.0, this.to * 2.0 + 1.0);
        }
    }

    static void plateHit(ClientLevel level, Vec3 pos, Vec3 normal, float size, int color, int duration) {
        Vec3 out = normal.lengthSqr() < 1.0E-4 ? new Vec3(0.0, 1.0, 0.0) : normal.normalize();
        VfxManager.add(new Stamp(level, pos.add(out.scale(0.08)), out, size * 0.3F, size, color, color, duration, VfxDraw.HEX));
        VfxManager.add(new Stamp(level, pos.add(out.scale(0.1)), out, size * 0.1F, size * 0.5F, HOT, color, duration, VfxDraw.HEX));
        sparks(level, pos, out, 9, 0.22, ORANGE);
    }

    static void pierce(ClientLevel level, Vec3 pos, Vec3 normal, float size, int color, int duration) {
        // El corto y blanco es el anillo de aire del cabezazo
        boolean air = duration < 15;
        VfxManager.add(new Stamp(level, pos, normal, air ? size * 0.4F : size, air ? size * 2.0F : size, color, air ? color : 0x3A0A06, duration, VfxDraw.RING));
        if (air || normal.lengthSqr() < 1.0E-4) return;
        sparks(level, pos, normal.normalize(), 12, 0.25, ORANGE);
        BurstEffects.debris(level, pos, 10, 0.4, 0.2);
        BurstEffects.smoke(level, pos, 4, 0.3, 0.8F, 0.02);
    }

    static void clash(ClientLevel level, Vec3 pos, float size, int color, int duration) {
        VfxManager.add(new Stamp(level, pos, null, size * 0.6F, size, color, color, duration, VfxDraw.CROSS));
        VfxManager.add(new Stamp(level, pos, null, size * 0.4F, size * 0.7F, 0xFFFFFF, HOT, duration, VfxDraw.CROSS));
        sparks(level, pos, new Vec3(0.0, 1.0, 0.0), 8, 0.35, 0xE8ECF0);
    }

    static void sparks(ClientLevel level, Vec3 pos, Vec3 dir, int count, double force, int color) {
        RandomSource random = level.random;
        for (int i = VfxManager.amount(count); i > 0; i--) {
            Vec3 way = dir.scale(0.6).add(BurstEffects.sphere(random)).scale(force * (0.5 + random.nextDouble()));
            VfxManager.spark(pos, way.x, way.y + 0.06, way.z, random.nextInt(3) == 0 ? HOT : color,
                    0.09F + random.nextFloat() * 0.09F, 10 + random.nextInt(12));
        }
    }

    static void fizzle(ClientLevel level, Vec3 pos) {
        sparks(level, pos, new Vec3(0.0, 1.0, 0.0), 14, 0.16, BLUE);
        for (int i = VfxManager.amount(6); i > 0; i--) {
            Vec3 out = BurstEffects.sphere(level.random).scale(0.04);
            VfxManager.smoke(pos.add(out.scale(4.0)), out.x, 0.05 + level.random.nextDouble() * 0.04, out.z, SOOT, 0.7F, 30);
        }
    }

    /** Linea fina a traves de las paredes. */
    static final class SightLine extends VfxEffect {
        private final Entity owner;
        private final int targetId;
        private final float width;
        private final int color;

        SightLine(ClientLevel level, Entity owner, int targetId, float width, int color, int duration) {
            super(level, duration);
            this.owner = owner;
            this.targetId = targetId;
            this.width = width;
            this.color = color;
        }

        @Override
        boolean tick() {
            return super.tick() && this.owner.isAlive() && this.level.getEntity(this.targetId) != null;
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            Entity target = this.level.getEntity(this.targetId);
            if (target == null) return;
            Vec3 from = this.owner.getPosition(partialTick).add(0.0, 2.5, 0.0).subtract(camera);
            // Por debajo de los ojos, para que el propio jugador la vea llegar
            Vec3 to = target.getPosition(partialTick).add(0.0, target.getBbHeight() * 0.55, 0.0).subtract(camera);
            float t = this.progress(partialTick);
            float blink = this.duration - this.age < 14 && this.age % 4 < 2 ? 0.4F : 1.0F;
            int argb = VfxDraw.color(this.color, (0.35F + 0.5F * t) * blink * Math.min(1.0F, (this.age + partialTick) / 4.0F));
            VertexConsumer buffer = buffers.getBuffer(VfxDraw.SEE_THROUGH);
            Vec3 side = to.subtract(from).cross(from);
            if (side.lengthSqr() < 1.0E-4) return;
            side = side.normalize().scale(this.width * 0.5);
            for (Vec3 at : new Vec3[]{from.subtract(side), from.add(side), to.add(side), to.subtract(side)}) {
                buffer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z).setColor(argb).setUv(0.5F, 0.5F).setLight(LightTexture.FULL_BRIGHT);
            }
        }

        @Override
        AABB bounds() {
            Entity target = this.level.getEntity(this.targetId);
            return target == null ? null : this.owner.getBoundingBox().minmax(target.getBoundingBox()).inflate(1.0);
        }

        @Override
        boolean isWarning() {
            return true;
        }
    }

    /** Rayo suelto que cambia de forma cada dos ticks. */
    static final class Arc extends VfxEffect {
        private final Vec3 from;
        private final Vec3 to;
        private final float size;
        private final int color;
        private final long seed;

        Arc(ClientLevel level, Vec3 from, Vec3 way, float size, int color, int duration) {
            super(level, duration);
            this.from = from;
            this.to = from.add(way);
            this.size = size;
            this.color = color;
            this.seed = level.random.nextLong();
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            Shapes.bolt(pose, buffers.getBuffer(VfxDraw.BEAM), this.from.subtract(camera), this.to.subtract(camera), this.size * 0.4F, this.color,
                    1.0F - 0.6F * this.progress(partialTick), this.seed + this.age / 2);
        }

        @Override
        AABB bounds() {
            return new AABB(this.from, this.to).inflate(0.5);
        }
    }

    /** {@code burst}: la TNT pegada estalla y las gotas llegan mas lejos. */
    static void splat(ClientLevel level, Vec3 pos, float size, boolean burst) {
        RandomSource random = level.random;
        for (int i = VfxManager.amount(burst ? 34 : 14); i > 0; i--) {
            Vec3 out = BurstEffects.sphere(random).scale(burst ? 0.4 : 0.18);
            VfxManager.debris(pos, out.x, Math.abs(out.y) + 0.12, out.z, VfxDraw.mix(SLIME, 0x4E7A12, random.nextFloat()), 0.1F + random.nextFloat() * 0.12F, 40);
        }
        if (!burst) {
            VfxManager.add(new Stamp(level, pos, null, size * 0.3F, size * 0.8F, SLIME, SLIME, 7, VfxDraw.SPLAT));
            return;
        }
        for (int i = 0; i < 4; i++) {
            Vec3 at = pos.add(random.nextGaussian() * size * 0.6, 0.0, random.nextGaussian() * size * 0.6);
            VfxManager.add(new Decal(level, at, 0.5F + random.nextFloat() * 0.5F, random.nextFloat() * Mth.TWO_PI, SLIME, 60, VfxDraw.SPLAT));
        }
    }

    static void cone(ClientLevel level, Vec3 pos, Vec3 dir, float length, int color, int duration) {
        if (dir.lengthSqr() < 1.0E-4) return;
        Vec3 way = dir.normalize();
        RandomSource random = level.random;
        for (int i = VfxManager.amount(34); i > 0; i--) {
            Vec3 motion = way.add(BurstEffects.sphere(random).scale(0.45)).scale(length * (0.05 + random.nextDouble() * 0.09));
            VfxManager.spark(pos, motion.x, motion.y, motion.z, random.nextInt(3) == 0 ? HOT : color, 0.16F + random.nextFloat() * 0.16F, 12 + random.nextInt(12));
        }
        for (int i = VfxManager.amount(12); i > 0; i--) {
            Vec3 motion = way.add(BurstEffects.sphere(random).scale(0.4)).scale(0.12 + random.nextDouble() * 0.14);
            VfxManager.smoke(pos, motion.x, motion.y, motion.z, 0x77777A, 1.2F, 26);
        }
        for (int i = 1; i <= 3; i++) {
            VfxManager.add(new Stamp(level, pos.add(way.scale(length * 0.25 * i)), way, 0.2F * i, 0.6F * i, HOT, color, duration + i * 2, VfxDraw.RING));
        }
        for (int i = 0; i < 2; i++) VfxManager.add(new PartEffect(level, pos, BurstEffects.sphere(random).scale(0.2).add(0.0, 0.3, 0.0), PartEffect.COG, 60));
        if (VfxConfig.FLASHES.get()) VfxManager.glow(pos, Vec3.ZERO, color, 3.0F, 6);
        ScreenShake.add(pos, 1.2F, 12.0F, 8);
    }

    static void launch(ClientLevel level, Vec3 pos, float size, int color, int duration) {
        VfxManager.add(new GroundEffects.Ring(level, pos, size, 0xC8C2B8, duration, 2));
        if (VfxConfig.FLASHES.get()) VfxManager.glow(pos.add(0.0, 0.5, 0.0), Vec3.ZERO, color, 2.0F, 4);
        for (int i = VfxManager.amount(14); i > 0; i--) {
            double angle = level.random.nextDouble() * Mth.TWO_PI;
            VfxManager.smoke(pos.add(0.0, 0.15, 0.0), Math.cos(angle) * 0.14, 0.02, Math.sin(angle) * 0.14, 0x9A968F, 0.9F, 24);
        }
        sparks(level, pos.add(0.0, 0.2, 0.0), new Vec3(0.0, 1.0, 0.0), 10, 0.25, color);
    }

    /** Cristales rojos que caen desde toda la superficie. */
    static void shatter(ClientLevel level, Vec3 pos, float radius, int color) {
        RandomSource random = level.random;
        for (int i = VfxManager.amount(60); i > 0; i--) {
            Vec3 out = BurstEffects.sphere(random);
            Vec3 at = pos.add(out.scale(radius));
            VfxManager.debris(at, out.x * 0.08, 0.05, out.z * 0.08, VfxDraw.mix(color, HOT, random.nextFloat() * 0.6F), 0.14F + random.nextFloat() * 0.18F, 30 + random.nextInt(15));
        }
        VfxManager.add(new Shell(level, pos, radius * 1.1F, color, 6));
        VfxManager.add(new GroundEffects.Ring(level, pos, radius, color, 12, 4));
        sparks(level, pos, new Vec3(0.0, 1.0, 0.0), 14, 0.3, color);
    }

    /** Explosion final: esfera blanca, bola roja, anillo ancho, columna de humo y lluvia de piezas. */
    static final class Nova extends VfxEffect {
        private final Vec3 pos;
        private final float size;
        private final int color;

        Nova(ClientLevel level, Vec3 pos, float size, int color, int duration) {
            super(level, duration);
            this.pos = pos;
            this.size = size;
            this.color = color;
            Vec3 center = pos.add(0.0, 1.4, 0.0);
            VfxManager.add(new Shell(level, center, size * 0.6F, 0xFFFFFF, 7));
            VfxManager.add(new Shell(level, center, size, color, 16));
            VfxManager.add(new BurstEffects.Blast(level, pos, size * 0.8F, ORANGE));
            VfxManager.add(new GroundEffects.Ring(level, pos, 12.0F, color, 22, 8));
            ScreenShake.add(pos, 5.0F, 48.0F, 26);
        }

        @Override
        boolean tick() {
            RandomSource random = this.level.random;
            if (this.age == 2) {
                for (int i = 0; i < 9; i++) {
                    Vec3 out = BurstEffects.sphere(random).scale(0.35);
                    VfxManager.add(new PartEffect(this.level, this.pos.add(0.0, 1.5, 0.0), new Vec3(out.x, 0.45 + random.nextDouble() * 0.35, out.z),
                            i % 3 == 0 ? PartEffect.NUT : PartEffect.COG, 70 + random.nextInt(20)));
                }
            }
            if (this.age < 24) {
                for (int i = VfxManager.amount(3); i > 0; i--) {
                    VfxManager.smoke(this.pos.add(random.nextGaussian() * 0.8, 0.5 + this.age * 0.22, random.nextGaussian() * 0.8),
                            random.nextGaussian() * 0.02, 0.13, random.nextGaussian() * 0.02, SOOT, 2.6F, 50);
                }
            }
            for (int i = VfxManager.amount(1.5F); i > 0; i--) {
                Vec3 out = BurstEffects.sphere(random).scale(this.size * 0.6);
                VfxManager.glow(this.pos.add(out.x, 4.0 + random.nextDouble() * 2.0, out.z), new Vec3(0.0, -0.09, 0.0), this.color, 0.14F, 34);
            }
            return super.tick();
        }
    }
}
