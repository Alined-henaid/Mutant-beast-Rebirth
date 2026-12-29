package com.mutantrework.client.vfx;

import com.mutantrework.client.pig.PigModels;
import com.mutantrework.pig.PigAction;
import com.mutantrework.pig.ReworkedPig;
import com.mutantrework.vfx.Vfx;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import fuzs.mutantmonsters.world.entity.mutant.SpiderPig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Efectos de los cerdos arana cazadores, sus jinetes y la bengala. */
public final class PigEffects {
    static final int SILK = 0xF4F4F0;
    static final int PINK = 0xFF8FA6;
    static final int LEATHER = 0x6B4226;
    static final int STEEL = 0x8A9096;
    private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);

    private PigEffects() {
    }

    // --- Piezas comunes ---

    /** Dos hebras cruzadas de {@code from} a {@code to}, relativas a la camara. {@code sag}: cuanto cuelga; {@code shake}: vibracion. */
    public static void braid(PoseStack.Pose pose, VertexConsumer buffer, Vec3 from, Vec3 to, float width, float sag, float shake,
                             float time, int light, int dark, float alpha) {
        Vec3 way = to.subtract(from);
        double length = way.length();
        if (length < 1.0E-2) return;
        Vec3 side = way.cross(Math.abs(way.y) > length * 0.95 ? new Vec3(1.0, 0.0, 0.0) : UP).normalize();
        Vec3 up = side.cross(way).scale(1.0 / length);
        int steps = Mth.clamp((int) (length * 5.0), 6, 64);
        for (int strand = 0; strand < 2; strand++) {
            int argb = VfxDraw.color(strand == 0 ? light : dark, alpha);
            Vec3 last = null;
            for (int i = 0; i <= steps; i++) {
                float t = (float) i / steps;
                float bend = Mth.sin(t * Mth.PI);
                float twist = (float) length * t * 3.5F + strand * Mth.PI;
                double wave = shake * bend * Mth.sin(time * 2.4F + t * 9.0F);
                Vec3 at = from.add(way.scale(t)).add(side.scale(Mth.cos(twist) * width * 0.35 + wave)).add(up.scale(Mth.sin(twist) * width * 0.35))
                        .subtract(0.0, sag * bend, 0.0);
                if (last != null) Shapes.beam(pose, buffer, last, at, width, width, argb, argb);
                last = at;
            }
        }
    }

    private static Vec3 middle(Entity entity, float partialTick, double part) {
        return entity.getPosition(partialTick).add(0.0, entity.getBbHeight() * part, 0.0);
    }

    /** Sigue a una entidad y termina con ella. */
    private abstract static class Follow extends VfxEffect {
        final Entity entity;

        Follow(ClientLevel level, Entity entity, int duration) {
            super(level, duration);
            this.entity = entity;
        }

        @Override
        boolean tick() {
            return super.tick() && !this.entity.isRemoved();
        }

        /** Es el propio jugador en primera persona: taparia la vista. */
        final boolean isOwnView() {
            Minecraft minecraft = Minecraft.getInstance();
            return this.entity == minecraft.cameraEntity && minecraft.options.getCameraType().isFirstPerson();
        }

        @Override
        AABB bounds() {
            return this.entity.getBoundingBox().inflate(3.0);
        }
    }

    /** Raya de luz que se apaga. */
    static final class Streak extends VfxEffect {
        private final Vec3 from;
        private final Vec3 way;
        private final float width;
        private final int color;

        Streak(ClientLevel level, Vec3 from, Vec3 way, float width, int color, int duration) {
            super(level, duration);
            this.from = from;
            this.way = way;
            this.width = width;
            this.color = color;
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            float left = 1.0F - this.progress(partialTick);
            Vec3 at = this.from.subtract(camera);
            Shapes.beam(pose, buffers.getBuffer(VfxDraw.BEAM), at, at.add(this.way), this.width, this.width * 0.3F,
                    VfxDraw.color(this.color, left), VfxDraw.color(this.color, left * 0.2F));
        }

        @Override
        AABB bounds() {
            return new AABB(this.from, this.from.add(this.way)).inflate(0.5);
        }
    }

    // --- Presa herida ---

    static final class Claws extends Follow {
        private final int color;
        private Vec3 last;

        Claws(ClientLevel level, Entity entity, int color, int duration) {
            super(level, entity, duration);
            this.color = color;
            this.last = entity.position();
        }

        @Override
        boolean tick() {
            Vec3 now = this.entity.position();
            if (now.distanceToSqr(this.last) > 0.004 && this.age % 2 == 0) {
                RandomSource random = this.level.random;
                Vec3 at = middle(this.entity, 1.0F, 0.6).add(random.nextGaussian() * 0.2, 0.0, random.nextGaussian() * 0.2);
                VfxManager.spark(at, 0.0, -0.03, 0.0, this.color, 0.11F, 16);
            }
            this.last = now;
            return super.tick();
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            if (this.isOwnView()) return;
            float time = this.age + partialTick;
            Vec3 center = middle(this.entity, partialTick, 0.6).subtract(camera);
            if (center.lengthSqr() < 0.3) return;
            Vec3 toCamera = center.normalize().scale(-1.0);
            Vec3 side = toCamera.cross(UP).lengthSqr() < 1.0E-4 ? new Vec3(1.0, 0.0, 0.0) : toCamera.cross(UP).normalize();
            center = center.add(toCamera.scale(this.entity.getBbWidth() * 0.65));
            float fade = Math.min(1.0F, (this.duration - time) / 10.0F);
            VertexConsumer buffer = buffers.getBuffer(VfxDraw.BEAM);
            for (int i = 0; i < 3; i++) {
                float open = Mth.clamp((time - i * 2.0F) / 3.0F, 0.0F, 1.0F);
                Vec3 top = center.add(side.scale((i - 1) * 0.2 + 0.1)).add(0.0, 0.32, 0.0);
                Vec3 way = side.scale(-0.2).add(0.0, -0.64, 0.0).scale(open);
                float alpha = fade * (0.55F + 0.35F * Math.max(0.0F, 1.0F - time / 14.0F) + 0.1F * Mth.sin(time * 0.25F + i));
                Shapes.beam(pose, buffer, top, top.add(way), 0.14F, 0.03F, VfxDraw.color(this.color, alpha), VfxDraw.color(this.color, alpha));
            }
        }
    }

    /** Mira de caza alrededor de la presa. */
    static final class HuntMark extends Follow {
        private final float size;
        private final int color;

        HuntMark(ClientLevel level, Entity entity, float size, int color, int duration) {
            super(level, entity, duration);
            this.size = size;
            this.color = color;
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            float time = this.age + partialTick;
            float close = Mth.clamp(time / 8.0F, 0.0F, 1.0F);
            float alpha = 0.8F * Math.min(close, Math.min(1.0F, (this.duration - time) / 10.0F));
            double radius = this.size * (2.6F - 1.6F * close) + this.entity.getBbWidth() * 0.4;
            float turn = time * 0.09F;
            Vec3 x = new Vec3(Mth.cos(turn) * radius, 0.0, Mth.sin(turn) * radius);
            Vec3 z = new Vec3(-x.z, 0.0, x.x);
            VertexConsumer buffer = buffers.getBuffer(VfxDraw.CROSSHAIR);
            int argb = VfxDraw.color(this.color, alpha);
            Shapes.quad(pose, buffer, middle(this.entity, partialTick, 0.03).subtract(camera).add(0.0, 0.03, 0.0), x, z, argb);
            if (!this.isOwnView()) Shapes.quad(pose, buffer, middle(this.entity, partialTick, 1.0).subtract(camera).add(0.0, 0.35, 0.0), x.scale(0.6), z.scale(0.6), argb);
        }
    }

    // --- Seda ---

    /** Hilos de un cerdo a otro en la caceria. */
    static final class Threads extends Follow {
        private final int other;
        private final boolean signal;
        private final float width;
        private final int color;
        /** Tick en que empezo a quemarse, y si arde desde esta punta. */
        private int burnedAt = -1;
        private boolean fromHere;

        Threads(ClientLevel level, Entity entity, int other, boolean signal, float width, int color, int duration) {
            super(level, entity, duration);
            this.other = other;
            this.signal = signal;
            this.width = width;
            this.color = color;
        }

        static void burn(Entity from) {
            while (true) {
                Threads next = VfxManager.find(Threads.class, threads -> threads.burnedAt < 0 && threads.entity.distanceToSqr(from) < 48.0 * 48.0);
                if (next == null) return;
                next.burnedAt = next.age;
                next.fromHere = next.entity == from || next.other != from.getId();
            }
        }

        @Override
        boolean tick() {
            Entity to = this.level.getEntity(this.other);
            if (this.burnedAt >= 0 && to != null) {
                Vec3 at = this.edge(to, 1.0F, this.signal ? 2.2 : 0.9);
                VfxManager.spark(at, 0.0, 0.03, 0.0, this.color, 0.2F, 12);
                VfxManager.smoke(at, 0.0, 0.03, 0.0, 0x4A4038, 0.4F, 16);
            }
            return super.tick() && to != null && (this.burnedAt < 0 || this.age - this.burnedAt < 14);
        }

        private Vec3 edge(Entity to, float partialTick, double height) {
            float t = (this.age - this.burnedAt + partialTick - 1.0F) / 14.0F;
            Vec3 a = this.entity.getPosition(partialTick).add(0.0, height, 0.0);
            Vec3 b = to.getPosition(partialTick).add(0.0, height, 0.0);
            return a.lerp(b, Mth.clamp(this.fromHere ? t : 1.0F - t, 0.0F, 1.0F));
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            Entity to = this.level.getEntity(this.other);
            if (to == null) return;
            float time = this.age + partialTick;
            float alpha = Math.min(1.0F, Math.min(time / 5.0F, (this.duration - time) / 5.0F));
            double[] heights = this.signal ? new double[]{2.6} : new double[]{0.5, 1.3};
            VertexConsumer buffer = buffers.getBuffer(VfxDraw.SOLID);
            for (double height : heights) {
                Vec3 a = this.entity.getPosition(partialTick).add(0.0, height, 0.0);
                Vec3 b = to.getPosition(partialTick).add(0.0, height, 0.0);
                if (this.burnedAt >= 0) {
                    if (this.fromHere) a = this.edge(to, partialTick, height);
                    else b = this.edge(to, partialTick, height);
                }
                a = a.subtract(camera);
                b = b.subtract(camera);
                if (!this.signal) braid(pose, buffer, a, b, this.width, 0.12F, 0.02F, time, SILK, 0xC9CBC4, alpha * 0.9F);
                // Brillo que recorre el hilo
                Vec3 way = b.subtract(a);
                int glow = VfxDraw.color(this.color, alpha);
                int none = VfxDraw.color(this.color, 0.0F);
                if (this.signal) Shapes.beam(pose, buffer, a, b, this.width, this.width, VfxDraw.color(this.color, alpha * 0.8F), VfxDraw.color(this.color, alpha * 0.8F));
                for (int i = 0; i < 3; i++) {
                    float t = Mth.frac(time * 0.045F + i / 3.0F);
                    Vec3 head = a.add(way.scale(t)).subtract(0.0, this.signal ? 0.0 : 0.12 * Mth.sin(t * Mth.PI), 0.0);
                    Shapes.beam(pose, buffer, head, a.add(way.scale(Math.max(0.0F, t - 0.12F))).subtract(0.0, this.signal ? 0.0 : 0.12 * Mth.sin(Math.max(0.0F, t - 0.12F) * Mth.PI), 0.0),
                            this.width * 1.8F, this.width, glow, none);
                }
            }
        }

        @Override
        AABB bounds() {
            Entity to = this.level.getEntity(this.other);
            return to == null ? null : this.entity.getBoundingBox().minmax(to.getBoundingBox()).inflate(2.0);
        }
    }

    /** Hilo que tira de alguien. Desaparece si el cerdo deja de tirar. */
    static final class Pull extends Follow {
        private final int other;
        private final float width;

        Pull(ClientLevel level, Entity entity, int other, float width, int duration) {
            super(level, entity, duration);
            this.other = other;
            this.width = width;
        }

        @Override
        boolean tick() {
            boolean pulling = !(this.entity instanceof SpiderPig pig) || this.age < 3 || ReworkedPig.of(pig).mutantrework$action() == PigAction.SILK;
            return super.tick() && pulling && this.level.getEntity(this.other) != null;
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            Entity to = this.level.getEntity(this.other);
            if (to == null) return;
            float time = this.age + partialTick;
            Vec3 mouth = this.entity.getPosition(partialTick).add(Vec3.directionFromRotation(0.0F, this.entity.getViewYRot(partialTick)).scale(1.2)).add(0.0, 0.8, 0.0);
            // Sale, cuelga y luego se tensa
            float reach = Math.min(1.0F, time / 4.0F);
            float tight = Mth.clamp((time - 4.0F) / 5.0F, 0.0F, 1.0F);
            Vec3 end = mouth.lerp(middle(to, partialTick, 0.55), reach);
            braid(pose, buffers.getBuffer(VfxDraw.SOLID), mouth.subtract(camera), end.subtract(camera), this.width, 0.7F * (1.0F - tight), 0.07F * tight,
                    time, SILK, 0xCFD2CA, 0.95F);
        }

        @Override
        AABB bounds() {
            Entity to = this.level.getEntity(this.other);
            return to == null ? null : this.entity.getBoundingBox().minmax(to.getBoundingBox()).inflate(2.0);
        }
    }

    /** Las dos puntas de un hilo cortado se enrollan hacia sus extremos. */
    static final class Cut extends VfxEffect {
        private final Vec3 pos;
        private final Vec3 way;
        private final int color;

        Cut(ClientLevel level, Vec3 pos, Vec3 way, int color, int duration) {
            super(level, duration);
            this.pos = pos;
            this.way = way;
            this.color = color;
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            float t = this.progress(partialTick);
            VertexConsumer buffer = buffers.getBuffer(VfxDraw.SOLID);
            int argb = VfxDraw.color(this.color, 1.0F - t * t);
            Vec3 along = this.way.normalize();
            Vec3 side = along.cross(Math.abs(along.y) > 0.95 ? new Vec3(1.0, 0.0, 0.0) : UP).normalize();
            Vec3 up = side.cross(along);
            for (int sign = -1; sign <= 1; sign += 2) {
                Vec3 end = this.pos.subtract(camera).add(this.way.scale(0.5 * sign));
                Vec3 tip = end.subtract(this.way.scale(0.5 * sign * (1.0F - t)));
                Shapes.beam(pose, buffer, end, tip, 0.05F, 0.05F, argb, argb);
                Vec3 last = tip;
                for (int i = 1; i <= 8; i++) {
                    float angle = i * 0.75F;
                    double radius = 0.08 + 0.22 * t;
                    Vec3 next = tip.add(along.scale(-sign * Mth.sin(angle) * radius)).add(up.scale((1.0F - Mth.cos(angle)) * radius)).add(side.scale(i * 0.02));
                    Shapes.beam(pose, buffer, last, next, 0.05F, 0.04F, argb, argb);
                    last = next;
                }
            }
        }

        @Override
        AABB bounds() {
            return new AABB(this.pos, this.pos).inflate(this.way.length() * 0.5 + 1.0);
        }
    }

    static void silkCut(ClientLevel level, Vec3 pos, Vec3 way, int color, int duration) {
        if (way.lengthSqr() < 1.0E-4) return;
        // De un hilo larguisimo solo se ve el corte
        Vec3 shown = way.length() > 5.0 ? way.normalize().scale(5.0) : way;
        VfxManager.add(new Cut(level, pos, shown, SILK, duration));
        CreeperEffects.sparks(level, pos, UP, 10, 0.16, color);
        RandomSource random = level.random;
        for (int i = VfxManager.amount(8); i > 0; i--) {
            VfxManager.smoke(pos.add(shown.scale(random.nextDouble() - 0.5)), random.nextGaussian() * 0.03, -0.01, random.nextGaussian() * 0.03, SILK, 0.18F, 22);
        }
    }

    // --- Golpes ---

    /** Estaca de hueso. */
    static final class Spike extends VfxEffect {
        private final ModelPart model;
        private final Vec3 pos;
        private final float yaw;
        private final float size;

        Spike(ClientLevel level, Vec3 pos, Vec3 dir, float size, int duration) {
            super(level, duration);
            this.model = Minecraft.getInstance().getEntityModels().bakeLayer(PigModels.SPIKE.layer);
            this.pos = pos;
            this.size = size;
            this.yaw = (float) Mth.atan2(dir.x, dir.z);
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            float time = this.age + partialTick;
            float up = Math.min(1.0F, time / 2.0F);
            float down = Mth.clamp((time - this.duration + 7.0F) / 7.0F, 0.0F, 1.0F);
            PoseStack stack = new PoseStack();
            stack.last().pose().set(pose.pose());
            stack.last().normal().set(pose.normal());
            stack.translate(this.pos.x - camera.x, this.pos.y - camera.y - this.size * 0.95F * (1.0F - up + down * down), this.pos.z - camera.z);
            stack.mulPose(Axis.YP.rotation(this.yaw));
            stack.mulPose(Axis.XP.rotation(0.35F));
            float scale = this.size * 0.8F;
            stack.scale(-scale, -scale, scale);
            int light = LevelRenderer.getLightColor(this.level, BlockPos.containing(this.pos.x, this.pos.y + 0.5, this.pos.z));
            this.model.render(stack, buffers.getBuffer(RenderType.entityCutoutNoCull(PigModels.TEXTURE)), light, OverlayTexture.NO_OVERLAY);
        }

        @Override
        AABB bounds() {
            return new AABB(this.pos, this.pos).inflate(this.size + 0.5);
        }
    }

    /** Cinta curva que recorre un arco. {@code x} e {@code y}: ejes unitarios del plano. */
    static final class Ribbon extends VfxEffect {
        private static final int STEPS = 48;
        private final Vec3 pos;
        private final Vec3 x;
        private final Vec3 y;
        private final float radius;
        private final float from;
        private final float total;
        private final int color;

        Ribbon(ClientLevel level, Vec3 pos, Vec3 x, Vec3 y, float radius, float from, float total, int color, int duration) {
            super(level, duration);
            this.pos = pos;
            this.x = x;
            this.y = y;
            this.radius = radius;
            this.from = from;
            this.total = total;
            this.color = color;
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            float t = this.progress(partialTick);
            float head = this.total * Math.min(1.0F, t * 1.8F);
            float fade = 1.0F - Mth.clamp((t - 0.5F) * 2.0F, 0.0F, 1.0F);
            Vec3 center = this.pos.subtract(camera);
            float cos = Mth.cos(this.from);
            float sin = Mth.sin(this.from);
            Vec3 a = this.x.scale(cos).add(this.y.scale(sin));
            Vec3 b = this.y.scale(cos).subtract(this.x.scale(sin));
            VertexConsumer buffer = buffers.getBuffer(VfxDraw.SOLID);
            this.layer(pose, buffer, center, a, b, 0.72, 1.0, head, this.color, 0.65F * fade);
            this.layer(pose, buffer, center, a, b, 0.88, 0.98, head, 0xFFFFFF, 0.95F * fade);
        }

        private void layer(PoseStack.Pose pose, VertexConsumer buffer, Vec3 center, Vec3 a, Vec3 b, double inner, double outer, float head, int rgb, float alpha) {
            Shapes.band(pose, buffer, center, a, b, this.radius * inner, this.radius * outer, STEPS, i -> {
                float angle = i * Mth.TWO_PI / STEPS;
                if (angle > head) return 0;
                return VfxDraw.color(rgb, alpha * Math.max(0.0F, 1.0F - (head - angle) / Math.min(5.0F, this.total)));
            });
        }

        @Override
        AABB bounds() {
            return new AABB(this.pos, this.pos).inflate(this.radius);
        }
    }

    static void sweep(ClientLevel level, Vec3 pos, float size, int color, int duration) {
        Vec3 x = new Vec3(1.0, 0.0, 0.0);
        Vec3 z = new Vec3(0.0, 0.0, 1.0);
        VfxManager.add(new Ribbon(level, pos.add(0.0, 1.1, 0.0), x, z, size, 0.0F, Mth.TWO_PI, color, duration));
        VfxManager.add(new GroundEffects.Ring(level, pos, size * 1.15F, Vfx.DUST, duration + 2, 3));
        for (int i = VfxManager.amount(20); i > 0; i--) {
            float angle = level.random.nextFloat() * Mth.TWO_PI;
            VfxManager.smoke(pos.add(Mth.cos(angle) * size * 0.5, 0.15, Mth.sin(angle) * size * 0.5), Mth.cos(angle) * 0.18, 0.03, Mth.sin(angle) * 0.18, Vfx.DUST, 0.8F, 20);
        }
    }

    static void hook(ClientLevel level, Vec3 pos, Vec3 dir, float size, int color, int duration) {
        if (dir.horizontalDistanceSqr() < 1.0E-4) return;
        Vec3 way = new Vec3(dir.x, 0.0, dir.z).normalize();
        VfxManager.add(new Ribbon(level, pos, way, UP, size, -1.4F, 3.0F, color, duration));
        if (VfxConfig.FLASHES.get()) VfxManager.glow(pos, Vec3.ZERO, color, 0.9F, 4);
        CreeperEffects.sparks(level, pos, UP, 10, 0.25, color);
    }

    static void kick(ClientLevel level, Vec3 pos, float size, int color, int duration) {
        CreeperEffects.clash(level, pos, size, color, duration);
        BurstEffects.smoke(level, pos, 10, 0.6, 1.0F, 0.03);
        ScreenShake.add(pos, 3.0F, 14.0F, 10);
    }

    // --- Avisos y estados ---

    static void pebbles(ClientLevel level, Vec3 pos, Vec3 down, float size, int color, int duration) {
        Vec3 floor = pos.add(down);
        VfxManager.add(new CreeperEffects.Mark(level, floor, size, color, duration, null, VfxDraw.MARK));
        VfxManager.add(new Streak(level, pos.add(down.scale(0.85)), down.scale(-0.85), 0.07F, SILK, duration));
        for (int i = VfxManager.amount(22); i > 0; i--) {
            Vec3 at = pos.add(level.random.nextGaussian() * size * 0.35, -0.1, level.random.nextGaussian() * size * 0.35);
            VfxManager.debris(at, 0.0, -0.05 - level.random.nextDouble() * 0.15, 0.0, 0x7E7A74, 0.09F + level.random.nextFloat() * 0.07F, 30);
        }
    }

    static final class Dizzy extends Follow {
        private final float size;
        private final int color;

        Dizzy(ClientLevel level, Entity entity, float size, int color, int duration) {
            super(level, entity, duration);
            this.size = size;
            this.color = color;
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            float time = this.age + partialTick;
            float alpha = Math.min(1.0F, (this.duration - time) / 8.0F);
            VertexConsumer buffer = buffers.getBuffer(VfxDraw.CROSS);
            // Una corona sobre el cerdo y otra sobre el jinete
            for (int ring = 0; ring < 2; ring++) {
                Vec3 center = this.entity.getPosition(partialTick).add(0.0, ring == 0 ? 1.75 : 3.0, 0.0).subtract(camera);
                double radius = this.size * (ring == 0 ? 1.0 : 0.6);
                for (int i = 0; i < 4; i++) {
                    float angle = time * (ring == 0 ? 0.22F : -0.28F) + i * Mth.HALF_PI;
                    Vec3 at = center.add(Mth.cos(angle) * radius, Mth.sin(time * 0.3F + i * 2.0F) * 0.08, Mth.sin(angle) * radius);
                    if (at.lengthSqr() < 0.1) continue;
                    Shapes.disc(pose, buffer, at, at.normalize(), 0.24, VfxDraw.color(this.color, alpha));
                }
            }
        }
    }

    static void saddleBreak(ClientLevel level, Vec3 pos, Vec3 dir) {
        RandomSource random = level.random;
        for (int i = VfxManager.amount(34); i > 0; i--) {
            Vec3 way = dir.scale(0.16).add(BurstEffects.sphere(random).scale(0.22)).add(0.0, 0.16, 0.0);
            VfxManager.debris(pos.add(random.nextGaussian() * 0.4, 0.0, random.nextGaussian() * 0.4), way.x, way.y, way.z,
                    i % 4 == 0 ? STEEL : i % 4 == 1 ? 0x8A5A36 : LEATHER, 0.14F + random.nextFloat() * 0.14F, 40);
        }
        // Las correas saltan una tras otra
        for (int i = 0; i < 5; i++) {
            Vec3 at = pos.add(random.nextGaussian() * 0.5, random.nextGaussian() * 0.3, random.nextGaussian() * 0.5);
            VfxManager.add(new Streak(level, at, BurstEffects.sphere(random).add(0.0, 0.6, 0.0), 0.1F, 0xC08A58, 8 + i * 3));
        }
        CreeperEffects.sparks(level, pos, UP, 14, 0.3, 0xF2F4F6);
        CreeperEffects.clash(level, pos, 1.3F, 0xFFFFFF, 6);
    }

    static void mound(ClientLevel level, Vec3 pos, float size, int duration) {
        BurstEffects.debris(level, pos.add(0.0, 0.1, 0.0), 24, size * 0.5, 0.3);
        BurstEffects.smoke(level, pos.add(0.0, 0.1, 0.0), 10, size * 0.6, 1.2F, 0.03);
        VfxManager.add(new CreeperEffects.Decal(level, pos, size, level.random.nextFloat() * Mth.TWO_PI, 0x4A3828, duration, VfxDraw.SCORCH));
    }

    /** Sube girando por el cuerpo. */
    static final class Spiral extends Follow {
        private final float size;
        private final int color;

        Spiral(ClientLevel level, Entity entity, float size, int color, int duration) {
            super(level, entity, duration);
            this.size = size;
            this.color = color;
        }

        private Vec3 at(float t, int arm) {
            float angle = t * 9.0F + arm * Mth.PI;
            double radius = this.size * (1.0F - 0.35F * t);
            return new Vec3(Mth.cos(angle) * radius, 0.1 + t * 1.7, Mth.sin(angle) * radius);
        }

        @Override
        boolean tick() {
            float t = (float) this.age / this.duration;
            for (int arm = 0; arm < 2; arm++) VfxManager.spark(this.entity.position().add(this.at(t, arm)), 0.0, 0.02, 0.0, arm == 0 ? this.color : 0xFFE0EA, 0.2F, 14);
            if (this.age == this.duration - 1) VfxManager.glow(middle(this.entity, 1.0F, 0.6), Vec3.ZERO, this.color, 2.4F, 10);
            return super.tick();
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            float head = this.progress(partialTick);
            Vec3 base = this.entity.getPosition(partialTick).subtract(camera);
            VertexConsumer buffer = buffers.getBuffer(VfxDraw.SOLID);
            for (int arm = 0; arm < 2; arm++) {
                for (int i = 0; i < 12; i++) {
                    float a = head - i * 0.025F;
                    float b = a - 0.025F;
                    if (b < 0.0F) break;
                    float alpha = 0.8F * (1.0F - i / 12.0F);
                    Shapes.beam(pose, buffer, base.add(this.at(a, arm)), base.add(this.at(b, arm)), 0.16F, 0.14F, VfxDraw.color(this.color, alpha), VfxDraw.color(this.color, alpha));
                }
            }
        }
    }

    /** Corazones de cuadritos que suben. */
    static final class Hearts extends VfxEffect {
        private static final String[] SHAPE = {".##.##.", "#######", "#######", ".#####.", "..###..", "...#..."};
        private final Vec3 pos;
        private final float size;
        private final int color;

        Hearts(ClientLevel level, Vec3 pos, float size, int color, int duration) {
            super(level, duration);
            this.pos = pos;
            this.size = size;
            this.color = color;
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            float time = this.age + partialTick;
            // Material sin brillo: con shaders el rosa se quedaria en blanco
            VertexConsumer buffer = buffers.getBuffer(VfxDraw.DARK);
            for (int i = 0; i < 4; i++) {
                float t = Mth.clamp((time - i * 3.0F) / (this.duration - 9.0F), 0.0F, 1.0F);
                if (t <= 0.0F || t >= 1.0F) continue;
                float angle = i * 1.7F + 0.4F;
                Vec3 at = this.pos.subtract(camera).add(Mth.cos(angle) * 0.8 + Mth.sin(time * 0.2F + i) * 0.08, t * 1.1, Mth.sin(angle) * 0.8);
                if (at.lengthSqr() < 0.1) continue;
                Vec3 look = at.normalize();
                Vec3 side = look.cross(UP).lengthSqr() < 1.0E-4 ? new Vec3(1.0, 0.0, 0.0) : look.cross(UP).normalize();
                Vec3 up = side.cross(look);
                double cell = this.size * 0.055 * Math.min(1.0F, Math.min(t * 6.0F, (1.0F - t) * 5.0F));
                int argb = VfxDraw.color(this.color, 1.0F);
                for (int row = 0; row < SHAPE.length; row++) {
                    for (int column = 0; column < 7; column++) {
                        if (SHAPE[row].charAt(column) != '#') continue;
                        Shapes.quad(pose, buffer, at.add(side.scale((column - 3) * cell * 2.0)).add(up.scale((2.5 - row) * cell * 2.0)),
                                side.scale(cell * 0.85), up.scale(cell * 0.85), argb);
                    }
                }
            }
        }

        @Override
        AABB bounds() {
            return new AABB(this.pos, this.pos).inflate(2.5);
        }
    }

    /** Haz suave sobre un objeto. */
    static final class LootBeam extends Follow {
        private final float height;
        private final int color;

        LootBeam(ClientLevel level, Entity entity, float height, int color, int duration) {
            super(level, entity, duration);
            this.height = height;
            this.color = color;
        }

        @Override
        boolean tick() {
            if (this.age % 30 == 0) VfxManager.glow(this.entity.position().add(0.0, 0.5, 0.0), Vec3.ZERO, 0xFFFFFF, 0.5F, 8);
            return super.tick();
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            Vec3 at = this.entity.getPosition(partialTick).subtract(camera);
            float alpha = 0.4F + 0.08F * Mth.sin((this.age + partialTick) * 0.1F);
            VertexConsumer buffer = buffers.getBuffer(VfxDraw.SOLID);
            Shapes.beam(pose, buffer, at, at.add(0.0, this.height, 0.0), 0.5F, 0.3F, VfxDraw.color(this.color, alpha * 0.5F), VfxDraw.color(this.color, 0.0F));
            Shapes.beam(pose, buffer, at, at.add(0.0, this.height, 0.0), 0.14F, 0.1F, VfxDraw.color(0xFFFFFF, alpha), VfxDraw.color(0xFFFFFF, 0.0F));
        }

        @Override
        AABB bounds() {
            return this.entity.getBoundingBox().inflate(1.0).expandTowards(0.0, this.height, 0.0);
        }
    }

    /** Charco de veneno. */
    static final class Venom extends VfxEffect {
        private final Vec3 pos;
        private final GroundMap ground;
        private final float radius;
        private final int color;

        Venom(ClientLevel level, Vec3 pos, float radius, int color, int duration) {
            super(level, duration);
            this.pos = pos;
            this.radius = radius;
            this.color = color;
            this.ground = new GroundMap(level, pos, radius, 3);
        }

        @Override
        boolean tick() {
            RandomSource random = this.level.random;
            if (this.age % 3 == 0 && this.age < this.duration - 12) {
                double angle = random.nextDouble() * Math.PI * 2.0;
                double distance = Math.sqrt(random.nextDouble()) * this.radius * 0.8;
                Vec3 at = this.pos.add(Math.cos(angle) * distance, 0.08, Math.sin(angle) * distance);
                VfxManager.glow(at, new Vec3(0.0, 0.025, 0.0), this.color, 0.16F + random.nextFloat() * 0.14F, 14);
            }
            return super.tick();
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            float time = this.age + partialTick;
            float open = Math.min(1.0F, time / 5.0F);
            float alpha = Math.min(1.0F, (this.duration - time) / 20.0F);
            this.ground.draw(pose, buffers.getBuffer(VfxDraw.SPLAT), camera, this.radius * open, 0.7F, 0.02F, VfxDraw.color(this.color, 0.8F * alpha));
            this.ground.draw(pose, buffers.getBuffer(VfxDraw.MARK), camera, this.radius * open, time * 0.01F, 0.035F, VfxDraw.color(this.color, 0.4F * alpha));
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

    static void bounce(ClientLevel level, Vec3 pos, Vec3 way, float width, int color, int duration) {
        CreeperEffects.sparks(level, pos, UP, 10, 0.22, color);
        VfxManager.add(new Streak(level, pos, way, width, color, duration));
        VfxManager.glow(pos, Vec3.ZERO, color, 0.5F, 4);
    }

    static void chips(ClientLevel level, Vec3 pos, float size, int color, int count) {
        for (int i = VfxManager.amount(count); i > 0; i--) {
            Vec3 way = BurstEffects.sphere(level.random).scale(size * 0.4);
            VfxManager.debris(pos, way.x, Math.abs(way.y) + 0.12, way.z, color, 0.1F + level.random.nextFloat() * 0.1F, 28);
        }
    }

    // --- Bengala y baliza ---

    /** Luz roja en el suelo bajo la bengala. Se cierra y se aviva al bajar. */
    static final class RedLight extends VfxEffect {
        private final Entity flare;
        private final GroundMap ground;
        private final Vec3 pos;

        RedLight(ClientLevel level, Entity flare, Vec3 floor) {
            super(level, 700);
            this.flare = flare;
            this.pos = floor;
            this.ground = new GroundMap(level, floor, GroundMap.MAX_RADIUS, 6);
        }

        boolean follows(Entity entity) {
            return this.flare == entity;
        }

        @Override
        boolean tick() {
            return super.tick() && !this.flare.isRemoved();
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            float time = this.age + partialTick;
            float near = 1.0F - Mth.clamp((float) (this.flare.getPosition(partialTick).y - this.pos.y) / 45.0F, 0.0F, 0.75F);
            float alpha = Math.min(1.0F, time / 10.0F) * (0.3F + 0.35F * near) * (0.94F + 0.06F * Mth.sin(time * 0.9F));
            this.ground.draw(pose, buffers.getBuffer(VfxDraw.HALO), camera, GroundMap.MAX_RADIUS, 0.0F, 0.025F, VfxDraw.color(Vfx.REDSTONE, alpha));
        }

        @Override
        AABB bounds() {
            return this.ground.bounds();
        }
    }

    static void flareBurst(ClientLevel level, Vec3 pos, float size, int color, int duration) {
        VfxManager.glow(pos, Vec3.ZERO, color, size * 3.0F, 16);
        VfxManager.add(new CreeperEffects.Shell(level, pos, size * 1.4F, color, duration));
        CreeperEffects.sparks(level, pos, Vec3.ZERO, 46, 0.55, color);
        for (int i = VfxManager.amount(18); i > 0; i--) {
            Vec3 way = BurstEffects.sphere(level.random).scale(0.18);
            VfxManager.smoke(pos, way.x, way.y, way.z, PINK, 1.8F, 40);
        }
    }

    /** El humo no atraviesa una mano que no se ve: la rodea y dibuja dedos y brazo. */
    static final class Grip extends VfxEffect {
        private static final int FINGERS = 4;
        private final Vec3 pos;
        private final Vec3 arm;
        private final int color;

        Grip(ClientLevel level, Vec3 pos, Vec3 arm, int color, int duration) {
            super(level, duration);
            this.pos = pos;
            this.arm = arm;
            this.color = color;
        }

        @Override
        boolean tick() {
            RandomSource random = this.level.random;
            Vec3 way = this.arm.normalize();
            Vec3 side = way.cross(Math.abs(way.x) > 0.8 ? new Vec3(0.0, 0.0, 1.0) : new Vec3(1.0, 0.0, 0.0)).normalize();
            Vec3 front = side.cross(way);
            int rgb = random.nextInt(3) == 0 ? this.color : PINK;
            for (int i = VfxManager.amount(5); i > 0; i--) {
                double angle = random.nextDouble() * Math.PI * 2.0;
                Vec3 ring = side.scale(Math.cos(angle)).add(front.scale(Math.sin(angle)));
                Vec3 at = this.pos.add(this.arm.scale(0.15 + random.nextDouble() * 0.85)).add(ring.scale(0.17));
                VfxManager.smoke(at, ring.x * 0.004, 0.008, ring.z * 0.004, rgb, 0.24F, 11);
            }
            for (int i = 0; i < FINGERS; i++) {
                double curl = random.nextDouble() * 2.4;
                Vec3 at = this.pos.add(side.scale((i - 1.5) * 0.13)).add(front.scale(Math.cos(curl) * 0.22)).add(way.scale(-Math.sin(curl) * 0.22 + 0.05));
                VfxManager.smoke(at, 0.0, 0.004, 0.0, rgb, 0.13F, 9);
            }
            return super.tick();
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
        }

        @Override
        AABB bounds() {
            return null;
        }
    }

    static final class BeaconCut extends VfxEffect {
        private final Vec3 pos;
        private final float width;
        private final int color;

        BeaconCut(ClientLevel level, Vec3 pos, float width, int color, int duration) {
            super(level, duration);
            this.pos = pos;
            this.width = width;
            this.color = color;
        }

        @Override
        void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
            float left = 1.0F - this.progress(partialTick);
            Vec3 at = this.pos.subtract(camera);
            int argb = VfxDraw.color(this.color, 0.8F);
            Shapes.beam(pose, buffers.getBuffer(VfxDraw.SOLID), at, at.add(0.0, 60.0 * left * left, 0.0), this.width, this.width, argb, argb);
        }

        @Override
        AABB bounds() {
            return new AABB(this.pos, this.pos).inflate(0.5).expandTowards(0.0, 60.0, 0.0);
        }
    }

    // --- Rugido del maestro ---

    static void howl(ClientLevel level, Vec3 mouth, Vec3 toFeet, float size, int color, int duration) {
        Vec3 feet = mouth.add(toFeet);
        VfxManager.add(new EndermanEffects.Mesh(level, mouth, null, size, color, duration, 0.8F));
        VfxManager.add(new GroundEffects.Ring(level, feet, size, Vfx.DUST, duration, 4));
        RandomSource random = level.random;
        for (int i = VfxManager.amount(20); i > 0; i--) {
            float angle = random.nextFloat() * Mth.TWO_PI;
            double x = Mth.cos(angle);
            double z = Mth.sin(angle);
            VfxManager.smoke(feet.add(x * 1.5, 0.15, z * 1.5), x * 0.3, 0.02, z * 0.3, Vfx.DUST, 0.9F, 22);
            // Hojas
            if (i % 2 == 0) VfxManager.debris(feet.add(x * 2.0, 0.3 + random.nextDouble(), z * 2.0), x * 0.3, 0.18 + random.nextDouble() * 0.15, z * 0.3, i % 4 == 0 ? 0x5E8A3A : 0x7A6A34, 0.13F, 44);
        }
        ScreenShake.add(mouth, 2.0F, 28.0F, 8);
    }
}
