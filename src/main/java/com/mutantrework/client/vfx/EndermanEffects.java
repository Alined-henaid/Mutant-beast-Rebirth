package com.mutantrework.client.vfx;

import com.mutantrework.vfx.Vfx;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Efectos del Enderman mutante: agujeros al vacio, pixeles, ondas de malla y cristal. */
final class EndermanEffects {
    private static final int DARK = 0x1A0026;
    private static final int[] SPLIT = {0xFF3048, 0x30FF70, 0x3870FF};
    private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);

    private EndermanEffects() {
    }

    private static Vec3 unit(Vec3 way) {
        return way.lengthSqr() < 1.0E-4 ? UP : way.normalize();
    }

    /** Eje horizontal de un plano con esa normal. */
    private static Vec3 across(Vec3 normal) {
        return normal.cross(Math.abs(normal.y) > 0.95 ? new Vec3(1.0, 0.0, 0.0) : UP).normalize();
    }

    // --- Agujeros ---

    /** Portal: se abre desde un punto y se cierra como un parpado. */
    static final class Portal extends VfxEffect {
        private static final int OPEN = 6;
        private static final int CLOSE = 5;

        private final Vec3 pos;
        private final Vec3 normal;
        private final Vec3 side;
        private final Vec3 up;
        private final float radius;
        private final int color;
        private final float seed;

        Portal(ClientLevel level, Vec3 pos, Vec3 normal, float radius, int color, int duration) {
            super(level, duration);
            this.pos = pos;
            this.normal = unit(normal);
            this.side = across(this.normal);
            this.up = this.side.cross(this.normal);
            this.radius = radius;
            this.color = color;
            this.seed = level.random.nextFloat() * 6.0F;
        }

        @Override
        boolean tick() {
            // Del borde hacia quien lo tiene delante
            if (this.age > 3 && this.age < this.duration - CLOSE) {
                for (int i = VfxManager.amount(1.2F); i > 0; i--) {
                    float a = this.level.random.nextFloat() * Mth.TWO_PI;
                    Vec3 at = this.pos.add(this.side.scale(Mth.cos(a) * this.radius * 0.8)).add(this.up.scale(Mth.sin(a) * this.radius * 1.1));
                    VfxManager.glow(at, this.normal.scale(0.08 + this.level.random.nextDouble() * 0.06), this.color, 0.18F, 14);
                }
            }
            return super.tick();
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            float time = this.age + partialTick;
            float open = Mth.clamp(time / OPEN, 0.0F, 1.0F);
            open = 1.0F - (1.0F - open) * (1.0F - open);
            float lid = Mth.clamp((this.duration - time) / CLOSE, 0.0F, 1.0F);
            Shapes.hole(pose, buffers, this.pos.subtract(camera), this.side.scale(this.radius * 0.8 * open),
                    this.up.scale(this.radius * 1.1 * open * lid), time, this.seed, this.color, 1.0F);
        }

        @Override
        AABB bounds() {
            return AABB.ofSize(this.pos, this.radius * 3.0, this.radius * 3.0, this.radius * 3.0);
        }

        @Override
        boolean isWarning() {
            return true;
        }
    }

    /** Disco que devuelve proyectiles. Uno solo para todos los que llegan juntos. */
    static final class ReturnPortal extends VfxEffect {
        private static final float MAX = 2.0F;
        private final Vec3 normal;
        private final int color;
        private Vec3 pos;
        private float radius;
        private float size;
        private float sizeO;
        private int end;

        ReturnPortal(ClientLevel level, Vec3 pos, Vec3 normal, float radius, int color, int duration) {
            super(level, Integer.MAX_VALUE);
            this.pos = pos;
            this.normal = unit(normal);
            this.radius = radius;
            this.color = color;
            this.end = duration;
        }

        boolean accepts(Vec3 at, Vec3 way) {
            return this.age < this.end - 4 && at.distanceToSqr(this.pos) < 4.0 && this.normal.dot(unit(way)) > 0.7;
        }

        void widen(Vec3 at) {
            this.pos = this.pos.lerp(at, 0.3);
            this.radius = Math.min(MAX, this.radius + 0.18F);
            this.end = this.age + 20;
        }

        @Override
        boolean tick() {
            this.sizeO = this.size;
            boolean closing = this.age >= this.end - 4;
            this.size = closing ? Math.max(0.0F, this.size - this.radius / 4.0F) : Mth.lerp(0.5F, this.size, this.radius);
            super.tick();
            return this.age < this.end;
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            float now = Mth.lerp(partialTick, this.sizeO, this.size);
            Vec3 side = across(this.normal);
            Shapes.hole(pose, buffers, this.pos.subtract(camera), side.scale(now), side.cross(this.normal).scale(now), this.age + partialTick, 2.0F, this.color, 0.95F);
        }

        @Override
        AABB bounds() {
            return AABB.ofSize(this.pos, 5.0, 5.0, 5.0);
        }
    }

    static void returned(ClientLevel level, Vec3 pos, Vec3 way, float size, int color, int duration, @Nullable Entity projectile) {
        ReturnPortal shared = VfxManager.find(ReturnPortal.class, portal -> portal.accepts(pos, way));
        if (shared == null) VfxManager.add(new ReturnPortal(level, pos, way, size, color, duration));
        else shared.widen(pos);
        ripple(level, pos.add(unit(way).scale(0.05)), way, 0.8F, Vfx.VOID, 10);
        if (projectile != null) VfxManager.addTrail(level, projectile, 0.3F, color);
    }

    // --- Marcas ---

    /** Dibujo en el suelo o en una pared que brota desde el centro y al final se recoge. */
    static final class Stain extends VfxEffect {
        private final Vec3 pos;
        /** Nulo si esta en una pared. */
        @Nullable
        private final GroundMap ground;
        private final Vec3 normal;
        private final float radius;
        private final float rotation;
        private final int from;
        private final int to;
        private final boolean retracts;
        private final RenderType texture;

        Stain(ClientLevel level, Vec3 pos, Vec3 normal, float radius, int from, int to, boolean retracts, int duration, RenderType texture) {
            super(level, duration);
            this.pos = pos;
            this.normal = unit(normal);
            this.radius = Math.min(radius, GroundMap.MAX_RADIUS);
            this.ground = this.normal.y > 0.9 ? new GroundMap(level, pos, this.radius, 3) : null;
            this.rotation = level.random.nextFloat() * Mth.TWO_PI;
            this.from = from;
            this.to = to;
            this.retracts = retracts;
            this.texture = texture;
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            float time = this.age + partialTick;
            float t = this.progress(partialTick);
            float grow = Mth.clamp(time / (3.0F + this.radius), 0.0F, 1.0F);
            grow = 1.0F - (1.0F - grow) * (1.0F - grow);
            float left = Mth.clamp((this.duration - time) / 10.0F, 0.0F, 1.0F);
            float size = this.radius * grow * (this.retracts ? left : 1.0F);
            int argb = VfxDraw.color(VfxDraw.mix(this.from, this.to, t * 1.6F), this.retracts ? 1.0F : left);
            VertexConsumer buffer = buffers.getBuffer(this.texture);
            if (this.ground != null) this.ground.draw(pose, buffer, camera, size, this.rotation, 0.025F, argb);
            else Shapes.disc(pose, buffer, this.pos.add(this.normal.scale(0.03)).subtract(camera), this.normal, size, argb);
        }

        @Override
        AABB bounds() {
            return this.ground != null ? this.ground.bounds() : AABB.ofSize(this.pos, this.radius * 2.0, this.radius * 2.0, this.radius * 2.0);
        }

        @Override
        boolean isWarning() {
            return this.retracts;
        }
    }

    static void crack(ClientLevel level, Vec3 pos, Vec3 normal, float size, int duration) {
        VfxManager.add(new Stain(level, pos, normal, size, 0xFFFFFF, 0xFFFFFF, true, duration, VfxDraw.VOID_CRACK));
        // La grande es la del rugido: tambien se rompe el aire
        if (size >= 6.0F) VfxManager.add(new AirCracks(level, pos.add(0.0, 2.6, 0.0), duration - 10));
        else VfxManager.add(new Pixels(level, pos.add(unit(normal).scale(0.2)), 0.5F, Vfx.ENDERMAN, 6));
    }

    static void lava(ClientLevel level, Vec3 pos, Vec3 way, float size, int color, int duration) {
        RandomSource random = level.random;
        if (VfxConfig.FLASHES.get()) VfxManager.glow(pos, Vec3.ZERO, Vfx.ENDERMAN, size * 1.6F, 5);
        VfxManager.add(new CreeperEffects.Stamp(level, pos, null, size * 0.2F, size * 0.8F, 0xFFFFFF, Vfx.ENDERMAN, 7, VfxDraw.SPLAT));
        for (int i = VfxManager.amount(10); i > 0; i--) {
            Vec3 out = unit(way).scale(0.12).add(BurstEffects.sphere(random).scale(0.22));
            VfxManager.spark(pos, out.x, 0.16 + random.nextDouble() * 0.2, out.z, i % 3 == 0 ? 0xFFFFFF : i % 3 == 1 ? color : Vfx.ENDERMAN, 0.2F + random.nextFloat() * 0.14F, 26);
        }
        VfxManager.add(new Stain(level, pos, UP, size, color, 0x12000C, false, duration, VfxDraw.SCORCH));
        ScreenShake.add(pos, 0.7F, 9.0F, 6);
    }

    /** Vidrio roto en el aire alrededor del grito. Al final vuelve a su boca. */
    static final class AirCracks extends VfxEffect {
        private static final int COUNT = 9;
        private final Vec3 mouth;
        private final Vec3[] at = new Vec3[COUNT];
        private final Vec3[] facing = new Vec3[COUNT];
        private final float[] size = new float[COUNT];

        AirCracks(ClientLevel level, Vec3 mouth, int duration) {
            super(level, duration);
            this.mouth = mouth;
            for (int i = 0; i < COUNT; i++) {
                double angle = i * Mth.TWO_PI / COUNT + level.random.nextDouble() * 0.5;
                Vec3 out = new Vec3(Math.cos(angle), -0.1 + level.random.nextDouble() * 0.6, Math.sin(angle));
                this.at[i] = mouth.add(out.scale(2.4 + level.random.nextDouble() * 2.6));
                this.facing[i] = unit(out.add(BurstEffects.sphere(level.random).scale(0.5)));
                this.size[i] = 0.7F + level.random.nextFloat() * 0.8F;
            }
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            float time = this.age + partialTick;
            float close = Mth.clamp((this.duration - time) / 12.0F, 0.0F, 1.0F);
            VertexConsumer buffer = buffers.getBuffer(VfxDraw.VOID_CRACK);
            for (int i = 0; i < COUNT; i++) {
                float open = Mth.clamp((time - i * 3.0F) / 5.0F, 0.0F, 1.0F);
                if (open <= 0.0F || close <= 0.0F) continue;
                Vec3 at = this.mouth.lerp(this.at[i], close);
                Shapes.disc(pose, buffer, at.subtract(camera), this.facing[i], this.size[i] * open * (0.2F + 0.8F * close), 0xFFFFFFFF);
            }
        }

        @Override
        AABB bounds() {
            return AABB.ofSize(this.mouth, 12.0, 9.0, 12.0);
        }
    }

    // --- Pixeles ---

    /** Cuadros que se despegan, flotan y encogen a saltos. {@code count}: cuantos. */
    static final class Pixels extends VfxEffect {
        private final Vec3 pos;
        private final Vec3[] at;
        private final Vec3[] motion;
        private final float[] size;
        private final int[] colors;

        Pixels(ClientLevel level, Vec3 pos, float spread, int color, int count) {
            super(level, 24);
            this.pos = pos;
            int amount = Math.min(60, VfxManager.amount(count));
            this.at = new Vec3[amount];
            this.motion = new Vec3[amount];
            this.size = new float[amount];
            this.colors = new int[amount];
            RandomSource random = level.random;
            for (int i = 0; i < amount; i++) {
                Vec3 out = BurstEffects.sphere(random);
                this.at[i] = pos.add(out.x * spread * 0.45 * random.nextDouble(), out.y * spread * random.nextDouble(), out.z * spread * 0.45 * random.nextDouble());
                this.motion[i] = new Vec3(out.x * 0.07, 0.02 + out.y * 0.04, out.z * 0.07);
                this.size[i] = 0.05F + random.nextFloat() * 0.08F;
                this.colors[i] = i % 7 == 0 ? SPLIT[random.nextInt(3)] : i % 3 == 0 ? VfxDraw.mix(color, 0xFFFFFF, 0.4F) : i % 3 == 1 ? DARK : color;
            }
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            if (this.at.length == 0) return;
            // A 10 cuadros por segundo: se nota digital
            float time = (this.age / 2) * 2.0F;
            float t = Mth.clamp(time / this.duration, 0.0F, 1.0F);
            VertexConsumer buffer = buffers.getBuffer(VfxDraw.SOLID);
            Vec3 look = new Vec3(Minecraft.getInstance().gameRenderer.getMainCamera().getLookVector());
            Vec3 side = across(look);
            Vec3 up = side.cross(look);
            for (int i = 0; i < this.at.length; i++) {
                Vec3 at = this.at[i].add(this.motion[i].scale(time)).add(0.0, -0.0016 * time * time, 0.0).subtract(camera);
                float size = this.size[i] * (1.0F - t * t);
                Shapes.quad(pose, buffer, at, side.scale(size), up.scale(size), VfxDraw.color(this.colors[i], 0.95F));
            }
        }

        @Override
        AABB bounds() {
            return AABB.ofSize(this.pos, 7.0, 7.0, 7.0);
        }
    }

    /** Corte vertical en la salida y la llegada de un teletransporte. */
    static void cut(ClientLevel level, Vec3 pos, float height, int color, int duration) {
        VfxManager.add(new Cut(level, pos, height, color, duration));
        VfxManager.add(new Pixels(level, pos.add(0.0, height * 0.5, 0.0), height * 0.5F, color, 10));
    }

    static final class Cut extends VfxEffect {
        private final Vec3 pos;
        private final float height;
        private final int color;

        Cut(ClientLevel level, Vec3 pos, float height, int color, int duration) {
            super(level, duration);
            this.pos = pos;
            this.height = height;
            this.color = color;
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            float t = this.progress(partialTick);
            float wide = Mth.sin(Mth.PI * Math.min(1.0F, t * 0.85F + 0.15F)) * 0.55F;
            Vec3 middle = this.pos.add(0.0, this.height * 0.5, 0.0).subtract(camera);
            Vec3 half = new Vec3(0.0, this.height * 0.62, 0.0);
            VertexConsumer buffer = buffers.getBuffer(VfxDraw.BEAM);
            for (int i = 0; i < 2; i++) {
                float width = i == 0 ? wide : wide * 0.4F;
                int argb = VfxDraw.color(i == 0 ? this.color : 0xFFFFFF, i == 0 ? 0.9F : 1.0F);
                Shapes.beam(pose, buffer, middle, middle.add(half), width, 0.0F, argb, argb);
                Shapes.beam(pose, buffer, middle, middle.subtract(half), width, 0.0F, argb, argb);
            }
        }

        @Override
        AABB bounds() {
            return AABB.ofSize(this.pos.add(0.0, this.height * 0.5, 0.0), 2.0, this.height * 1.4, 2.0);
        }
    }

    // --- Escudo ---

    static void ripple(ClientLevel level, Vec3 pos, Vec3 normal, float size, int color, int duration) {
        for (int i = 0; i < 2; i++) {
            VfxManager.add(new CreeperEffects.Stamp(level, pos, normal, size * 0.1F, size * (1.0F - i * 0.4F), color, color, duration + i * 2, VfxDraw.RING));
        }
    }

    static void shield(ClientLevel level, Vec3 pos, Vec3 way, float size, int color, int duration, @Nullable Entity holder) {
        VfxManager.add(new CreeperEffects.Stamp(level, pos, way, size * 0.7F, size * 1.3F, Vfx.VOID, color, 6, VfxDraw.SLASH));
        CreeperEffects.sparks(level, pos, unit(way), 8, 0.2, color);
        if (holder instanceof LivingEntity living) VfxManager.add(new BrokenShield(level, living, color, duration));
    }

    /** Grietas y humo sobre el escudo inutil. Al recuperarse, un brillo blanco. */
    static final class BrokenShield extends VfxEffect {
        private final LivingEntity holder;
        private final int color;

        BrokenShield(ClientLevel level, LivingEntity holder, int color, int duration) {
            super(level, duration);
            this.holder = holder;
            this.color = color;
        }

        private Vec3 at(float partialTick) {
            float yaw = Mth.rotLerp(partialTick, this.holder.yBodyRotO, this.holder.yBodyRot);
            Vec3 front = Vec3.directionFromRotation(0.0F, yaw);
            return this.holder.getPosition(partialTick).add(front.scale(0.5)).add(front.z * 0.35, this.holder.getBbHeight() * 0.5, -front.x * 0.35);
        }

        private boolean firstPerson() {
            Minecraft minecraft = Minecraft.getInstance();
            return minecraft.getCameraEntity() == this.holder && minecraft.options.getCameraType().isFirstPerson();
        }

        @Override
        boolean tick() {
            if (this.age % 7 == 0) VfxManager.smoke(this.at(1.0F), 0.0, 0.03, 0.0, 0x4A1070, 0.4F, 20);
            if (this.age == this.duration - 4 && VfxConfig.FLASHES.get()) VfxManager.glow(this.at(1.0F), Vec3.ZERO, 0xFFFFFF, 0.8F, 5);
            return super.tick() && this.holder.isAlive();
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            if (this.firstPerson()) return;
            float left = Mth.clamp((this.duration - this.age - partialTick) / 12.0F, 0.0F, 1.0F);
            boolean skip = this.level.random.nextInt(14) == 0;
            Vec3 front = Vec3.directionFromRotation(0.0F, this.holder.yBodyRot);
            Vec3 at = this.at(partialTick).add(front.scale(skip ? 0.16 : 0.1));
            Shapes.disc(pose, buffers.getBuffer(VfxDraw.VOID_CRACK), at.subtract(camera), front, 0.5F * left, VfxDraw.color(0xFFFFFF, 0.9F));
        }

        @Override
        AABB bounds() {
            return this.holder.getBoundingBox().inflate(1.0);
        }
    }

    // --- Enderquinesis ---

    static final class Charge extends VfxEffect {
        private final Entity mob;
        private final int targetId;
        private final float size;
        private final int color;
        @Nullable
        private Vec3 locked;

        Charge(ClientLevel level, Entity mob, int targetId, float size, int color, int duration) {
            super(level, duration);
            this.mob = mob;
            this.targetId = targetId;
            this.size = size;
            this.color = color;
        }

        private Vec3 center(float partialTick) {
            float yaw = this.mob instanceof LivingEntity living ? Mth.rotLerp(partialTick, living.yBodyRotO, living.yBodyRot) : this.mob.getYRot();
            return this.mob.getPosition(partialTick).add(Vec3.directionFromRotation(0.0F, yaw).scale(2.0)).add(0.0, 2.6, 0.0);
        }

        @Override
        boolean tick() {
            Entity target = this.level.getEntity(this.targetId);
            if (this.locked == null && target != null && this.age >= this.duration - 4) this.locked = target.getBoundingBox().getCenter();
            Vec3 center = this.center(1.0F);
            for (int i = VfxManager.amount(2.5F); i > 0; i--) {
                Vec3 out = BurstEffects.sphere(this.level.random).scale(1.6 + this.level.random.nextDouble());
                VfxManager.glow(center.add(out), out.scale(-0.1), this.level.random.nextBoolean() ? this.color : Vfx.VOID, 0.2F, 10);
            }
            return super.tick() && this.mob.isAlive();
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            float t = this.progress(partialTick);
            float time = this.age + partialTick;
            Vec3 center = this.center(partialTick).subtract(camera);
            float radius = this.size * (0.15F + 0.85F * t) * (1.0F + 0.05F * Mth.sin(time * 1.4F));
            Shapes.sphere(pose, buffers.getBuffer(VfxDraw.SOLID), center, radius * 0.6F, VfxDraw.mix(this.color, 0xFFFFFF, 0.7F), 1.0F, 1.0F);
            Shapes.sphere(pose, buffers.getBuffer(VfxDraw.SOLID), center, radius, this.color, 0.35F, 1.0F);
            VertexConsumer rings = buffers.getBuffer(VfxDraw.RING);
            for (int i = 0; i < 2; i++) {
                Vec3 tilt = new Vec3(Mth.cos(time * 0.2F + i * 2.0F), 0.8, Mth.sin(time * 0.2F + i * 2.0F)).normalize();
                Shapes.disc(pose, rings, center, tilt, radius * 1.7, VfxDraw.color(Vfx.VOID, 0.8F));
            }
            Entity target = this.level.getEntity(this.targetId);
            if (target == null) return;
            Vec3 aim = (this.locked != null ? this.locked : target.getPosition(partialTick).add(0.0, target.getBbHeight() * 0.5, 0.0)).subtract(camera);
            int argb = VfxDraw.color(this.locked != null ? 0xFFFFFF : this.color, 0.3F + 0.6F * t);
            Shapes.beam(pose, buffers.getBuffer(VfxDraw.SOLID), center, aim, 0.03F, 0.03F, argb, argb);
        }

        @Override
        AABB bounds() {
            Entity target = this.level.getEntity(this.targetId);
            AABB own = this.mob.getBoundingBox().inflate(3.0);
            return target == null ? own : own.minmax(target.getBoundingBox());
        }

        @Override
        boolean isWarning() {
            return true;
        }
    }

    static void beam(ClientLevel level, Vec3 from, Vec3 way, float width, int color, int duration) {
        if (way.lengthSqr() < 1.0E-4) return;
        VfxManager.add(new Ray(level, from, from.add(way), width, color, duration));
        Vec3 end = from.add(way);
        VfxManager.add(new CreeperEffects.Stamp(level, end, null, 0.3F, 1.4F, 0xFFFFFF, color, 8, VfxDraw.RING));
        VfxManager.add(new Pixels(level, end, 0.7F, color, 14));
        ScreenShake.add(from, 1.0F, 14.0F, 8);
    }

    /** Haz blanco con borde morado y dos espirales. */
    static final class Ray extends VfxEffect {
        private final Vec3 from;
        private final Vec3 to;
        private final float width;
        private final int color;

        Ray(ClientLevel level, Vec3 from, Vec3 to, float width, int color, int duration) {
            super(level, duration);
            this.from = from;
            this.to = to;
            this.width = width;
            this.color = color;
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            float t = this.progress(partialTick);
            float left = 1.0F - t * t;
            Vec3 from = this.from.subtract(camera);
            Vec3 to = this.to.subtract(camera);
            VertexConsumer buffer = buffers.getBuffer(VfxDraw.BEAM);
            int halo = VfxDraw.color(this.color, left);
            int core = VfxDraw.color(0xFFFFFF, left);
            Shapes.beam(pose, buffer, from, to, this.width * 2.2F * left, this.width * 2.2F * left, halo, halo);
            Shapes.beam(pose, buffer, from, to, this.width * left, this.width * left, core, core);
            Vec3 way = to.subtract(from);
            double length = way.length();
            way = way.scale(1.0 / length);
            Vec3 side = across(way);
            Vec3 up = side.cross(way);
            int steps = Mth.clamp((int) (length * 2.0), 4, 60);
            int argb = VfxDraw.color(Vfx.VOID, left * 0.9F);
            for (int s = 0; s < 2; s++) {
                Vec3 last = null;
                for (int i = 0; i <= steps; i++) {
                    double d = length * i / steps;
                    float a = (float) (d * 1.8 - (this.age + partialTick) * 0.9 + s * Math.PI);
                    double r = this.width * (0.8 + t);
                    Vec3 at = from.add(way.scale(d)).add(side.scale(Mth.cos(a) * r)).add(up.scale(Mth.sin(a) * r));
                    if (last != null) Shapes.beam(pose, buffer, last, at, 0.14F, 0.14F, argb, argb);
                    last = at;
                }
            }
        }

        @Override
        AABB bounds() {
            return new AABB(this.from, this.to).inflate(1.0);
        }
    }

    static void free(ClientLevel level, Vec3 pos, float size, int color, int duration) {
        for (int i = 0; i < 3; i++) {
            Vec3 tilt = new Vec3(0.3 * (i - 1), 1.0, 0.2 * (1 - i)).normalize();
            VfxManager.add(new CreeperEffects.Stamp(level, pos.add(0.0, 0.6 * (i - 1), 0.0), tilt, size * 0.8F, size * 2.6F, 0xFFFFFF, color, duration, VfxDraw.RING));
        }
        VfxManager.add(new CreeperEffects.Shell(level, pos, size * 1.6F, color, 8));
        CreeperEffects.sparks(level, pos, Vec3.ZERO, 16, 0.3, color);
    }

    // --- Ondas ---

    /** Esfera de malla que crece. Con {@code follow} sigue a la entidad y es casi invisible. */
    static final class Mesh extends VfxEffect {
        private final Vec3 pos;
        @Nullable
        private final Entity follow;
        private final float radius;
        private final int color;
        private final float power;

        Mesh(ClientLevel level, Vec3 pos, @Nullable Entity follow, float radius, int color, int duration, float power) {
            super(level, duration);
            this.pos = pos;
            this.follow = follow;
            this.radius = radius;
            this.color = color;
            this.power = power;
        }

        private Vec3 center(float partialTick) {
            return this.follow == null ? this.pos : this.follow.getPosition(partialTick).add(0.0, 1.5, 0.0);
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            float t = this.progress(partialTick);
            float left = 1.0F - t;
            float size = this.radius * (1.0F - left * left);
            Vec3 center = this.center(partialTick).subtract(camera);
            float fade = Math.min(1.0F, left * 2.5F) * this.power;
            Shapes.mesh(pose, buffers.getBuffer(VfxDraw.MESH), center, size, this.age * 0.01F, VfxDraw.mix(this.color == Vfx.ENDERMAN ? Vfx.VOID : 0xFFFFFF, this.color, t), 0.18F * fade, 0.95F * fade);
            Shapes.sphere(pose, buffers.getBuffer(VfxDraw.SOLID), center, size * 0.985F, this.color, 0.0F, 0.4F * fade);
        }

        @Override
        AABB bounds() {
            return AABB.ofSize(this.center(1.0F), this.radius * 2.0, this.radius * 2.0, this.radius * 2.0);
        }
    }

    static void wave(ClientLevel level, Vec3 mouth, float size, int color, int duration) {
        VfxManager.add(new Mesh(level, mouth, null, size, color, duration, 1.0F));
        Vec3 feet = mouth.add(0.0, -2.6, 0.0);
        VfxManager.add(new GroundEffects.Ring(level, feet, GroundMap.MAX_RADIUS, color, duration - 6, 4));
        dust(level, feet, 3.0, 28, 0.42);
        BurstEffects.debris(level, feet.add(0.0, 0.1, 0.0), 14, 3.0, 0.4);
        VfxManager.add(new Pixels(level, mouth, 3.5F, color, 20));
    }

    static void force(ClientLevel level, Vec3 pos, float size, int color, int duration, @Nullable Entity mob) {
        VfxManager.add(new Mesh(level, pos.add(0.0, 1.5, 0.0), mob, size, color, duration, 0.45F));
        VfxManager.add(new GroundEffects.Ring(level, pos, size, color, duration - 8, 4));
        dust(level, pos, 1.5, 18, 0.3);
    }

    static void riftClose(ClientLevel level, Vec3 pos, float size, int color, int duration) {
        if (VfxConfig.FLASHES.get()) VfxManager.glow(pos, Vec3.ZERO, color, 3.0F, 6);
        VfxManager.add(new CreeperEffects.Stamp(level, pos, null, 0.2F, 2.2F, 0xFFFFFF, color, 7, VfxDraw.CROSS));
        VfxManager.add(new Mesh(level, pos, null, size, 0xE8E0F0, duration, 0.5F));
        Vec3 feet = pos.add(0.0, -2.2, 0.0);
        VfxManager.add(new GroundEffects.Ring(level, feet, size, 0xE8E0F0, duration, 4));
        dust(level, feet, 1.0, 26, 0.34);
        VfxManager.add(new Pixels(level, pos, 1.2F, color, 24));
    }

    /** Anillo de polvo que se abre a ras de suelo. */
    private static void dust(ClientLevel level, Vec3 feet, double radius, int count, double speed) {
        for (int i = VfxManager.amount(count); i > 0; i--) {
            double a = level.random.nextDouble() * Mth.TWO_PI;
            Vec3 out = new Vec3(Math.cos(a), 0.0, Math.sin(a));
            VfxManager.smoke(feet.add(out.scale(radius)).add(0.0, 0.2, 0.0), out.x * speed, 0.02 + level.random.nextDouble() * 0.04, out.z * speed, Vfx.DUST, 0.9F, 22);
        }
    }

    // --- Muerte ---

    /** Fragmentos de cristal: se sueltan de la cabeza a los pies, caen, rebotan y se apagan. */
    static final class Crystal extends VfxEffect {
        private static final int COUNT = 40;
        private static final int CRACK = 10;
        private static final double HEIGHT = 3.2;

        private final Vec3 pos;
        private final List<Shard> shards = new ArrayList<>();
        private final int color;

        private static final class Shard {
            Vec3 at;
            Vec3 old;
            Vec3 motion = Vec3.ZERO;
            Vec3 half;
            int delay;
            float yaw;
            float roll;
            float rollO;
            float spin;
        }

        Crystal(ClientLevel level, Vec3 pos, Vec3 facing, int color, int duration) {
            super(level, duration);
            this.pos = pos;
            this.color = color;
            RandomSource random = level.random;
            Vec3 front = unit(facing);
            Vec3 side = new Vec3(-front.z, 0.0, front.x);
            for (int i = 0; i < COUNT; i++) {
                Shard shard = new Shard();
                double up = HEIGHT * (i + random.nextDouble()) / COUNT;
                // Tronco al medio y brazos a los lados
                double wide = i % 3 == 0 ? (random.nextBoolean() ? 1.0 : -1.0) * (0.7 + random.nextDouble() * 0.7) : random.nextGaussian() * 0.22;
                shard.at = shard.old = pos.add(side.scale(wide)).add(front.scale(random.nextGaussian() * 0.25)).add(0.0, up + 0.1, 0.0);
                shard.half = new Vec3(0.06 + random.nextDouble() * 0.07, 0.12 + random.nextDouble() * 0.2, 0.05 + random.nextDouble() * 0.06);
                shard.delay = (int) (CRACK * (1.0 - up / HEIGHT));
                shard.yaw = random.nextFloat() * Mth.TWO_PI;
                shard.spin = (random.nextFloat() - 0.5F) * 0.7F;
                this.shards.add(shard);
            }
            // La grieta que baja
            for (int i = VfxManager.amount(16); i > 0; i--) {
                Vec3 at = pos.add(0.0, random.nextDouble() * HEIGHT, 0.0);
                VfxManager.glow(at, Vec3.ZERO, 0xFFFFFF, 0.25F, 4 + random.nextInt(8));
            }
        }

        @Override
        boolean tick() {
            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
            for (Shard shard : this.shards) {
                shard.old = shard.at;
                shard.rollO = shard.roll;
                if (this.age < shard.delay || shard.half == null) continue;
                if (this.age == shard.delay) {
                    Vec3 out = BurstEffects.sphere(this.level.random).scale(0.09);
                    shard.motion = new Vec3(out.x, 0.05, out.z);
                }
                if (shard.motion == Vec3.ZERO) continue;
                shard.motion = shard.motion.add(0.0, -0.045, 0.0).scale(0.98);
                Vec3 next = shard.at.add(shard.motion);
                float ground = GroundMap.heightAt(this.level, cursor, Mth.floor(next.x), shard.at.y, Mth.floor(next.z), 3);
                double floor = Float.isNaN(ground) ? Double.NEGATIVE_INFINITY : shard.at.y + ground + 0.07;
                if (next.y < floor && floor < shard.at.y + 0.6) {
                    next = new Vec3(next.x, floor, next.z);
                    if (shard.motion.y > -0.1) {
                        shard.motion = Vec3.ZERO;
                        shard.roll = Mth.HALF_PI;
                    } else {
                        shard.motion = new Vec3(shard.motion.x * 0.6, -shard.motion.y * 0.38, shard.motion.z * 0.6);
                    }
                }
                if (shard.motion != Vec3.ZERO) shard.roll += shard.spin;
                shard.at = next;
            }
            return super.tick();
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            float fade = Mth.clamp((this.duration - this.age - partialTick) / 30.0F, 0.0F, 1.0F);
            VertexConsumer buffer = buffers.getBuffer(VfxDraw.SHADOW);
            for (Shard shard : this.shards) {
                Vec3 at = shard.old.lerp(shard.at, partialTick).subtract(camera);
                float roll = Mth.lerp(partialTick, shard.rollO, shard.roll);
                Vec3 x = new Vec3(Mth.cos(shard.yaw), 0.0, Mth.sin(shard.yaw));
                Vec3 z = new Vec3(-x.z, 0.0, x.x);
                Vec3 y = UP.scale(Mth.cos(roll)).add(z.scale(Mth.sin(roll)));
                Vec3 w = x.cross(y);
                Shapes.box(pose, buffer, at, x.scale(shard.half.x), y.scale(shard.half.y), w.scale(shard.half.z), DARK,
                        VfxDraw.mix(this.color, 0xFFFFFF, 0.45F * fade), 0.72F * Math.min(1.0F, fade * 2.0F));
            }
        }

        @Override
        AABB bounds() {
            return AABB.ofSize(this.pos.add(0.0, 1.5, 0.0), 9.0, 9.0, 9.0);
        }
    }
}
