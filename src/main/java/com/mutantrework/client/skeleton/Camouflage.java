package com.mutantrework.client.skeleton;

import com.mutantrework.MutantRework;
import com.mutantrework.skeleton.MasterArrival;
import com.mutantrework.skeleton.ReworkedSkeleton;
import com.mutantrework.skeleton.SkeletonAnimations;
import com.mutantrework.vfx.Vfx;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fuzs.mutantmonsters.client.model.MutantSkeletonModel;
import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import org.joml.Vector3f;

/**
 * Camuflaje del cazador. Vuelve a dibujar al esqueleto partiendo cada cara en placas que se apagan una a una,
 * con hexagonos celestes en el borde. Del todo invisible no se dibuja nada.
 * Sin shaders propios: solo decide que placas se dibujan.
 */
@EventBusSubscriber(modid = MutantRework.MOD_ID, value = Dist.CLIENT)
public final class Camouflage {
    private static final RenderType HEXES =
            RenderType.entityTranslucentEmissive(MutantRework.id("textures/vfx/hexes.png"));
    /** Cuanto se desordena el borde, respecto al recorrido entero. */
    private static final float JITTER = 0.16F;
    private static final float EDGE = 0.09F;
    private static final float PLATE = 0.2F;
    private static final int MAX_CUTS = 8;
    /** Al llegar con la bengala, la capucha es lo ultimo en verse y despues prende el ojo. */
    private static final int EYE_IN_CATCH = MasterArrival.REVEAL + 10;

    private static boolean drawing;

    private Camouflage() {
    }

    /** Buffers originales, para lo que no debe camuflarse. */
    static MultiBufferSource raw(MultiBufferSource buffers) {
        return buffers instanceof Plates plates ? plates.source : buffers;
    }

    /** Brillo del ojo, de 0 a 1 y algo mas en el destello: se apaga antes que el cuerpo y se enciende antes. */
    static float eye(MutantSkeleton mob, ReworkedSkeleton skeleton, float partialTick) {
        if (skeleton.mutantrework$camo(partialTick) >= 1.0F) return 0.0F;
        float t = mob.getAnimationTick() + partialTick;
        if (mob.getAnimation() == SkeletonAnimations.VANISH) return 1.0F - Mth.clamp((t - 4.0F) / 5.0F, 0.0F, 1.0F);
        if (mob.getAnimation() == SkeletonAnimations.CATCH) return flash(t - EYE_IN_CATCH);
        if (!skeleton.mutantrework$flag(ReworkedSkeleton.CLOAKED)) return 1.0F;
        float lit = mob.getAnimation() == SkeletonAnimations.CLING ? t - SkeletonAnimations.EYE_IN_CLING
                : mob.getAnimation() == SkeletonAnimations.REATTACH ? t - SkeletonAnimations.EYE_IN_REATTACH : -1.0F;
        if (lit > 0.0F) return flash(lit);
        return Math.max(0.0F, 1.0F - skeleton.mutantrework$camo(partialTick) * 5.0F);
    }

    /** Se enciende con un destello y se queda en 1. */
    private static float flash(float lit) {
        if (lit <= 0.0F) return 0.0F;
        return lit < 4.0F ? lit * 0.4F : Math.max(1.0F, 1.6F - (lit - 4.0F) * 0.15F);
    }

    @SubscribeEvent
    static void onRender(RenderLivingEvent.Pre<?, ?> event) {
        if (drawing || !(event.getEntity() instanceof MutantSkeleton mob) || mob.deathTime > 0) return;
        ReworkedSkeleton skeleton = ReworkedSkeleton.of(mob);
        float camo = skeleton.mutantrework$camo(event.getPartialTick());
        boolean cloaked = skeleton.mutantrework$flag(ReworkedSkeleton.CLOAKED);
        if (camo <= 0.0F) return;
        event.setCanceled(true);
        // Invisible del todo: ni silueta, ni ropa, ni ojo, ni sombra
        if (camo >= 1.0F) return;
        @SuppressWarnings("unchecked")
        LivingEntityRenderer<MutantSkeleton, MutantSkeletonModel> renderer =
                (LivingEntityRenderer<MutantSkeleton, MutantSkeletonModel>) (Object) event.getRenderer();
        Plates plates = new Plates(event.getMultiBufferSource(), mob, camo, cloaked,
                event.getPoseStack().last().pose().getTranslation(new Vector3f()), event.getPartialTick());
        drawing = true;
        skeleton.mutantrework$setGhost(true);
        try {
            renderer.render(mob, Mth.rotLerp(event.getPartialTick(), mob.yRotO, mob.getYRot()), event.getPartialTick(),
                    event.getPoseStack(), plates, event.getPackedLight());
        } finally {
            skeleton.mutantrework$setGhost(false);
            drawing = false;
        }
        plates.drawEdges();
    }

    private static final class Plates implements MultiBufferSource {
        private final MultiBufferSource source;
        /** Entrando baja de la cabeza a los pies; saliendo se abre desde el arma. */
        private final boolean entering;
        private final float front;
        private final Vector3f feet;
        private final float height;
        private final boolean upsideDown;
        private final Vector3f weapon;
        /** Atrapo una bengala: se revela desde esa mano. */
        private final boolean arriving;
        /** x, y, z, u, v, alfa por vertice. Se dibujan al final: el BufferSource solo deja un lote abierto. */
        private final FloatArrayList edges = new FloatArrayList();

        Plates(MultiBufferSource source, MutantSkeleton mob, float camo, boolean cloaked, Vector3f feet, float partialTick) {
            this.source = source;
            this.entering = cloaked;
            this.front = (cloaked ? camo : 1.0F - camo) * (1.0F + JITTER + EDGE) - EDGE * 0.5F;
            this.feet = feet;
            this.height = mob.getBbHeight() * 1.1F;
            this.upsideDown = ReworkedSkeleton.of(mob).mutantrework$flag(ReworkedSkeleton.ON_CEILING);
            Vec3 look = Vec3.directionFromRotation(0.0F, Mth.rotLerp(partialTick, mob.yBodyRotO, mob.yBodyRot));
            this.weapon = new Vector3f(feet).add((float) look.x, this.height * (this.upsideDown ? 0.35F : 0.65F), (float) look.z);
            this.arriving = mob.getAnimation() == SkeletonAnimations.CATCH;
            if (this.arriving) {
                this.weapon.set(feet).add((float) (look.x * MasterArrival.HAND_AHEAD + look.z * MasterArrival.HAND_SIDE),
                        (float) MasterArrival.HAND_UP, (float) (look.z * MasterArrival.HAND_AHEAD - look.x * MasterArrival.HAND_SIDE));
            }
        }

        @Override
        public VertexConsumer getBuffer(RenderType type) {
            if (type.format() != DefaultVertexFormat.NEW_ENTITY) return this.source.getBuffer(type);
            boolean glow = type == RenderType.eyes(HunterModels.GLOW);
            return new Cutter(this, this.source.getBuffer(type), !glow);
        }

        /** Positivo: el camuflaje ya paso por ahi (entrando) o ya se retiro (saliendo). */
        float passed(float x, float y, float z, int plate) {
            float order;
            if (this.entering) {
                order = Mth.clamp((y - this.feet.y) / this.height, 0.0F, 1.0F);
                if (!this.upsideDown) order = 1.0F - order;
            } else {
                float dx = x - this.weapon.x;
                float dy = y - this.weapon.y;
                float dz = z - this.weapon.z;
                order = Math.min(1.0F, Mth.sqrt(dx * dx + dy * dy + dz * dz) / (this.height * 0.75F));
                if (this.arriving) {
                    float hx = x - this.feet.x;
                    float hz = z - this.feet.z;
                    boolean hood = y - this.feet.y > 2.8F && hx * hx + hz * hz < 0.6F;
                    order = hood ? 1.0F : order * 0.85F;
                }
            }
            int hash = plate * 0x9E3779B9;
            hash ^= hash >>> 15;
            return this.front - order - JITTER * ((hash & 255) / 255.0F);
        }

        void drawEdges() {
            if (this.edges.isEmpty()) return;
            VertexConsumer buffer = this.source.getBuffer(HEXES);
            for (int i = 0; i < this.edges.size(); i += 6) {
                buffer.addVertex(this.edges.getFloat(i), this.edges.getFloat(i + 1), this.edges.getFloat(i + 2))
                        .setColor((int) (this.edges.getFloat(i + 5) * 255.0F) << 24 | Vfx.HUNTER)
                        .setUv(this.edges.getFloat(i + 3), this.edges.getFloat(i + 4))
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 1.0F, 0.0F);
            }
        }
    }

    /** Junta los cuatro vertices de cada cara y la reparte en placas. */
    private static final class Cutter implements VertexConsumer {
        private final Plates plates;
        private final VertexConsumer out;
        private final boolean edge;
        // x, y, z, u, v por vertice
        private final float[] quad = new float[20];
        private int count;
        private int plate;
        private int color = -1;
        private int overlayU;
        private int overlayV;
        private int lightU;
        private int lightV;

        Cutter(Plates plates, VertexConsumer out, boolean edge) {
            this.plates = plates;
            this.out = out;
            this.edge = edge;
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            this.quad[this.count * 5] = x;
            this.quad[this.count * 5 + 1] = y;
            this.quad[this.count * 5 + 2] = z;
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            this.color = alpha << 24 | red << 16 | green << 8 | blue;
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            this.quad[this.count * 5 + 3] = u;
            this.quad[this.count * 5 + 4] = v;
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            this.overlayU = u;
            this.overlayV = v;
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            this.lightU = u;
            this.lightV = v;
            return this;
        }

        /** Siempre es lo ultimo que se pone en un vertice de entidad. */
        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            if (++this.count == 4) {
                this.count = 0;
                this.cut(x, y, z);
            }
            return this;
        }

        private void cut(float nx, float ny, float nz) {
            int across = cuts(this.length(0, 1));
            int down = cuts(this.length(1, 2));
            for (int i = 0; i < across; i++) {
                for (int j = 0; j < down; j++) {
                    float s = (i + 0.5F) / across;
                    float t = (j + 0.5F) / down;
                    float passed = this.plates.passed(this.at(0, s, t), this.at(1, s, t), this.at(2, s, t), this.plate++);
                    boolean visible = this.plates.entering ? passed < 0.0F : passed > 0.0F;
                    if (visible) this.piece(i, j, across, down, nx, ny, nz);
                    float glow = 1.0F - Math.abs(passed) / EDGE;
                    if (this.edge && glow > 0.0F) this.glow(i, j, across, down, nx, ny, nz, glow);
                }
            }
        }

        private void piece(int i, int j, int across, int down, float nx, float ny, float nz) {
            for (int c = 0; c < 4; c++) {
                float s = (float) (i + (c == 1 || c == 2 ? 1 : 0)) / across;
                float t = (float) (j + (c >= 2 ? 1 : 0)) / down;
                this.put(this.at(0, s, t), this.at(1, s, t), this.at(2, s, t), this.at(3, s, t), this.at(4, s, t), this.color, nx, ny, nz);
            }
        }

        private void glow(int i, int j, int across, int down, float nx, float ny, float nz, float alpha) {
            float ax = Math.abs(nx);
            float ay = Math.abs(ny);
            float az = Math.abs(nz);
            for (int c = 0; c < 4; c++) {
                float s = (float) (i + (c == 1 || c == 2 ? 1 : 0)) / across;
                float t = (float) (j + (c >= 2 ? 1 : 0)) / down;
                float x = this.at(0, s, t) + nx * 0.012F;
                float y = this.at(1, s, t) + ny * 0.012F;
                float z = this.at(2, s, t) + nz * 0.012F;
                float px = x - this.plates.feet.x;
                float py = y - this.plates.feet.y;
                float pz = z - this.plates.feet.z;
                float u = ax > ay && ax > az ? pz : px;
                float v = ay >= ax && ay >= az ? pz : py;
                this.plates.edges.add(x);
                this.plates.edges.add(y);
                this.plates.edges.add(z);
                this.plates.edges.add(u * 1.6F);
                this.plates.edges.add(v * 1.6F);
                this.plates.edges.add(alpha);
            }
        }

        private void put(float x, float y, float z, float u, float v, int argb, float nx, float ny, float nz) {
            this.out.addVertex(x, y, z).setColor(argb).setUv(u, v).setUv1(this.overlayU, this.overlayV)
                    .setUv2(this.lightU, this.lightV).setNormal(nx, ny, nz);
        }

        /** Dato {@code part} del punto (s, t) de la cara: s va del vertice 0 al 1 y t del 1 al 2. */
        private float at(int part, float s, float t) {
            return Mth.lerp(t, Mth.lerp(s, this.quad[part], this.quad[5 + part]), Mth.lerp(s, this.quad[15 + part], this.quad[10 + part]));
        }

        private float length(int from, int to) {
            float x = this.quad[to * 5] - this.quad[from * 5];
            float y = this.quad[to * 5 + 1] - this.quad[from * 5 + 1];
            float z = this.quad[to * 5 + 2] - this.quad[from * 5 + 2];
            return Mth.sqrt(x * x + y * y + z * z);
        }

        private static int cuts(float length) {
            return Mth.clamp(Mth.ceil(length / PLATE), 1, MAX_CUTS);
        }
    }
}
