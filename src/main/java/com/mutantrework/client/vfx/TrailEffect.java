package com.mutantrework.client.vfx;

import com.mutantrework.vfx.Trailed;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fuzs.mutantmonsters.world.entity.projectile.MutantArrow;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Cinta que une las ultimas posiciones de una entidad, girada hacia la camara y mas fina en la cola. */
final class TrailEffect extends VfxEffect {
    private static final int POINTS = 10;

    private final Entity entity;
    private final float width;
    private final int color;
    private final Vec3 offset;
    /** El indice 0 es la cabeza. Se desplaza cada tick. */
    private final Vec3[] points = new Vec3[POINTS];
    private int count;

    TrailEffect(ClientLevel level, Entity entity, float width, int color) {
        this(level, entity, width, color, entity instanceof MutantArrow ? arrowTail(entity.getYRot(), entity.getXRot()) : Vec3.ZERO,
                Integer.MAX_VALUE);
    }

    /** @param duration ticks siguiendo a la entidad; despues se recoge */
    TrailEffect(ClientLevel level, Entity entity, float width, int color, Vec3 offset, int duration) {
        super(level, duration);
        this.entity = entity;
        this.width = width;
        this.color = color;
        this.offset = offset;
        this.push(entity.position());
    }

    /** El modelo de la flecha mutante se dibuja lejos de su posicion real; esto da la cola visible. No rota en vuelo. */
    private static Vec3 arrowTail(float yRot, float xRot) {
        float yaw = yRot * Mth.DEG_TO_RAD;
        float pitch = xRot * Mth.DEG_TO_RAD;
        double up = 1.8 * Mth.cos(pitch) - 0.9 * Mth.sin(pitch);
        double back = 1.8 * Mth.sin(pitch) + 0.9 * Mth.cos(pitch);
        return new Vec3(back * Mth.sin(yaw), up - 2.35, back * Mth.cos(yaw) + 0.5);
    }

    boolean follows(Entity other) {
        return this.entity == other;
    }

    private void push(Vec3 point) {
        System.arraycopy(this.points, 0, this.points, 1, POINTS - 1);
        this.points[0] = point;
        this.count = Math.min(this.count + 1, POINTS);
    }

    @Override
    boolean tick() {
        boolean following = super.tick();
        if (!following || this.entity.isRemoved()) {
            this.count -= 2;
            this.count = Math.max(this.count, 0);
            return this.count >= 2;
        }
        this.push(this.entity.position());
        return true;
    }

    @Override
    void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
        if (this.count < 2) return;
        // La cabeza sigue al modelo entre ticks para que la cinta no vaya a saltos
        Vec3 head = this.age >= this.duration || this.entity.isRemoved() ? this.points[0] : this.entity.getPosition(partialTick);
        head = head.add(this.offset);
        float width = this.entity instanceof Trailed trailed ? trailed.trailWidth() : this.width;
        int color = this.entity instanceof Trailed trailed ? trailed.trailColor() : this.color;
        if (width <= 0.0F) return;
        VertexConsumer buffer = buffers.getBuffer(VfxDraw.TRAIL);
        this.ribbon(pose, buffer, camera, head, width, VfxDraw.color(color, 0.55F));
        this.ribbon(pose, buffer, camera, head, width * 0.4F,
                VfxDraw.color(VfxDraw.mix(color, 0xFFFFFF, 0.7F), 0.9F));
    }

    private void ribbon(PoseStack.Pose pose, VertexConsumer buffer, Vec3 camera, Vec3 head, float width, int argb) {
        Vec3 from = head;
        Vec3 fromSide = null;
        float fromU = 0.0F;
        for (int i = 1; i < this.count; i++) {
            Vec3 to = this.points[i].add(this.offset);
            Vec3 side = to.subtract(from).cross(from.subtract(camera));
            double length = side.length();
            if (length < 1.0E-4) continue;
            float u = (float) i / (this.count - 1);
            side = side.scale(1.0 / length);
            if (fromSide == null) fromSide = side.scale(width * 0.5);
            Vec3 toSide = side.scale(width * 0.5 * (1.0F - u));
            put(pose, buffer, camera, from, fromSide, -1.0, fromU, 0.0F, argb);
            put(pose, buffer, camera, from, fromSide, 1.0, fromU, 1.0F, argb);
            put(pose, buffer, camera, to, toSide, 1.0, u, 1.0F, argb);
            put(pose, buffer, camera, to, toSide, -1.0, u, 0.0F, argb);
            from = to;
            fromSide = toSide;
            fromU = u;
        }
    }

    private static void put(PoseStack.Pose pose, VertexConsumer buffer, Vec3 camera, Vec3 point, Vec3 side, double sign,
                            float u, float v, int argb) {
        VfxDraw.vertex(pose, buffer, (float) (point.x + side.x * sign - camera.x),
                (float) (point.y + side.y * sign - camera.y), (float) (point.z + side.z * sign - camera.z), u, v, argb);
    }

    @Override
    AABB bounds() {
        return new AABB(this.points[0], this.points[Math.max(0, this.count - 1)]).inflate(4.0);
    }
}
