package com.mutantrework.client.vfx;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Efectos hechos de particulas repartidas en varios ticks. */
final class BurstEffects {
    private static final int DUST = 0xB8AFA0;

    private BurstEffects() {
    }

    /** Frente que avanza un bloque por tick levantando polvo, escombro y grietas. */
    static final class WaveFront extends VfxEffect {
        private final Vec3 start;
        private final Vec3 dir;
        private final int color;
        private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        WaveFront(ClientLevel level, Vec3 start, Vec3 dir, int length, int color) {
            super(level, length);
            this.start = start;
            this.dir = dir;
            this.color = color;
        }

        @Override
        boolean tick() {
            Vec3 pos = this.start.add(this.dir.scale(this.age + 1));
            float height = GroundMap.heightAt(this.level, this.cursor, Mth.floor(pos.x), pos.y, Mth.floor(pos.z), 4);
            if (!Float.isNaN(height)) {
                pos = pos.add(0.0, height + 0.05, 0.0);
                debris(this.level, pos, 5, 0.6, 0.28);
                smoke(this.level, pos, 2, 0.5, 1.1F, 0.03);
                VfxManager.spark(pos, this.level.random.nextGaussian() * 0.08, 0.25, this.level.random.nextGaussian() * 0.08,
                        this.color, 0.2F, 12);
                if (this.age % 2 == 1) {
                    VfxManager.add(new GroundEffects.Crack(this.level, pos, 1.6F, this.color, 45, 2));
                }
            }
            return super.tick();
        }
    }

    /** Luz que cae hacia una entidad, o hacia un punto fijo, cada vez con mas fuerza. */
    static final class Implosion extends VfxEffect {
        private final Vec3 pos;
        @Nullable
        private final Entity owner;
        private final float radius;
        private final int color;

        Implosion(ClientLevel level, Vec3 pos, @Nullable Entity owner, float radius, int color, int duration) {
            super(level, duration);
            this.pos = pos;
            this.owner = owner;
            this.radius = radius;
            this.color = color;
        }

        @Override
        boolean tick() {
            if (this.owner != null && this.owner.isRemoved()) return false;
            RandomSource random = this.level.random;
            float t = this.progress(0.0F);
            Vec3 center = this.owner == null ? this.pos : this.owner.position().add(0.0, this.owner.getBbHeight() * 0.5, 0.0);
            int amount = VfxManager.amount(1.0F + 3.0F * t);
            for (int i = 0; i < amount; i++) {
                Vec3 offset = sphere(random).scale(this.radius);
                Vec3 motion = offset.scale(-0.12);
                VfxManager.glow(center.add(offset), motion, this.color, 0.25F + 0.25F * t, 9);
            }
            if (this.age % 10 == 0) {
                VfxManager.glow(center, Vec3.ZERO, this.color, 2.0F + 3.0F * t, 12);
            }
            return super.tick();
        }
    }

    /** Explosion. Las marcas del suelo esperan 2 ticks: antes, el crater todavia no existe en el cliente. */
    static final class Blast extends VfxEffect {
        private final Vec3 pos;
        private final float size;
        private final int color;
        private final boolean underwater;

        Blast(ClientLevel level, Vec3 pos, float size, int color) {
            super(level, 8);
            this.pos = pos;
            this.size = size;
            this.color = color;
            this.underwater = level.getFluidState(BlockPos.containing(pos)).is(FluidTags.WATER);
            if (this.underwater) this.water();
            else this.fire();
        }

        private void fire() {
            RandomSource random = this.level.random;
            Vec3 center = this.pos.add(0.0, 0.6, 0.0);
            if (VfxConfig.FLASHES.get()) {
                // Mas alto que el centro: el suelo cortaria la mitad inferior
                Vec3 flash = this.pos.add(0.0, this.size * 0.6, 0.0);
                VfxManager.glow(flash, Vec3.ZERO, 0xFFFFFF, this.size * 1.8F, 4);
                VfxManager.glow(flash, Vec3.ZERO, this.color, this.size * 2.6F, 9);
            }
            for (int i = VfxManager.amount(this.size * 7.0F); i > 0; i--) {
                Vec3 motion = sphere(random).scale(0.25 + random.nextDouble() * 0.12 * this.size);
                VfxManager.spark(center, motion.x, Math.abs(motion.y) + 0.15, motion.z,
                        random.nextInt(3) == 0 ? FireEffects.ember(this.color) : this.color, 0.22F + random.nextFloat() * 0.2F,
                        18 + random.nextInt(16));
            }
            debris(this.level, this.pos.add(0.0, 0.3, 0.0), (int) (this.size * 5.0F), this.size * 0.4, 0.45);
        }

        private void water() {
            RandomSource random = this.level.random;
            for (int i = VfxManager.amount(this.size * 14.0F); i > 0; i--) {
                Vec3 motion = sphere(random).scale(0.2 + random.nextDouble() * 0.1 * this.size);
                this.level.addParticle(ParticleTypes.BUBBLE, this.pos.x + motion.x, this.pos.y + 0.5 + motion.y,
                        this.pos.z + motion.z, motion.x, motion.y, motion.z);
            }
            BlockPos.MutableBlockPos surface = BlockPos.containing(this.pos).mutable();
            for (int i = 0; i < 12 && this.level.getFluidState(surface).is(FluidTags.WATER); i++) surface.move(0, 1, 0);
            if (this.level.getFluidState(surface).isEmpty()) {
                for (int i = VfxManager.amount(this.size * 12.0F); i > 0; i--) {
                    double angle = random.nextDouble() * Mth.TWO_PI;
                    double distance = Math.sqrt(random.nextDouble()) * this.size * 0.6;
                    this.level.addParticle(ParticleTypes.SPLASH, this.pos.x + Math.cos(angle) * distance,
                            surface.getY() + 0.1, this.pos.z + Math.sin(angle) * distance, 0.0, 0.6, 0.0);
                    if (i % 3 == 0) {
                        this.level.addParticle(ParticleTypes.CLOUD, this.pos.x + Math.cos(angle) * distance * 0.5,
                                surface.getY() + 0.2, this.pos.z + Math.sin(angle) * distance * 0.5,
                                0.0, 0.25 + random.nextDouble() * 0.3, 0.0);
                    }
                }
            }
        }

        @Override
        boolean tick() {
            if (!this.underwater) {
                if (this.age == 2) {
                    int depth = Mth.ceil(this.size) + 2;
                    VfxManager.add(new GroundEffects.Ring(this.level, this.pos, this.size * 1.6F, this.color, 14, depth));
                    VfxManager.add(new GroundEffects.Crack(this.level, this.pos, this.size, this.color, 80, depth));
                }
                // El humo sale por tandas: primero ancho y bajo, luego una columna que sube
                float t = this.age / 8.0F;
                smoke(this.level, this.pos.add(0.0, 0.4 + t * this.size * 0.5, 0.0), (int) (this.size * 0.9F),
                        this.size * (0.5 - 0.3 * t), 1.4F + this.size * 0.2F, 0.05 + 0.06 * t);
            }
            return super.tick();
        }
    }

    static void debris(ClientLevel level, Vec3 pos, int count, double spread, double force) {
        int color = groundColor(level, pos);
        RandomSource random = level.random;
        for (int i = VfxManager.amount(count); i > 0; i--) {
            double x = random.nextGaussian() * 0.5;
            double z = random.nextGaussian() * 0.5;
            VfxManager.debris(pos.add(x * spread, 0.1, z * spread), x * force * 0.6,
                    force * (0.7 + random.nextDouble()), z * force * 0.6,
                    VfxDraw.mix(color, 0x000000, random.nextFloat() * 0.35F), 0.12F + random.nextFloat() * 0.16F,
                    30 + random.nextInt(25));
        }
    }

    static void smoke(ClientLevel level, Vec3 pos, int count, double spread, float size, double rise) {
        int color = VfxDraw.mix(groundColor(level, pos), DUST, 0.8F);
        RandomSource random = level.random;
        for (int i = VfxManager.amount(count); i > 0; i--) {
            double x = random.nextGaussian() * 0.6;
            double z = random.nextGaussian() * 0.6;
            VfxManager.smoke(pos.add(x * spread, random.nextDouble() * 0.4, z * spread), x * 0.09,
                    rise * (0.6 + random.nextDouble() * 0.8), z * 0.09, color, size * (0.7F + random.nextFloat() * 0.6F),
                    25 + random.nextInt(16));
        }
    }

    /** Color de mapa del bloque pisado; tierra si no tiene. */
    private static int groundColor(ClientLevel level, Vec3 pos) {
        BlockPos.MutableBlockPos cursor = BlockPos.containing(pos).mutable();
        for (int i = 0; i < 4; i++) {
            int color = level.getBlockState(cursor).getMapColor(level, cursor).col;
            if (color != 0) return color;
            cursor.move(0, -1, 0);
        }
        return 0x8A6B4A;
    }

    static Vec3 sphere(RandomSource random) {
        double y = random.nextDouble() * 2.0 - 1.0;
        double angle = random.nextDouble() * Mth.TWO_PI;
        double flat = Math.sqrt(1.0 - y * y);
        return new Vec3(Math.cos(angle) * flat, y, Math.sin(angle) * flat);
    }
}
