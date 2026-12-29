package com.mutantrework.client.enderman;

import com.mutantrework.client.vfx.Shapes;
import com.mutantrework.client.vfx.VfxDraw;
import com.mutantrework.enderman.EndermanAction;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fuzs.mutantmonsters.world.entity.mutant.MutantEnderman;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.WeakHashMap;

/** Lo que el cliente recuerda de cada Enderman mutante entre cuadros. */
public final class EndermanMemory {
    private static final Map<MutantEnderman, EndermanMemory> ALL = new WeakHashMap<>();

    /** Posiciones en el mundo del ultimo cuadro dibujado. */
    public final Vec3[] hands = new Vec3[4];
    @Nullable
    public Vec3 mouth;
    @Nullable
    public Vec3 front;

    // Transicion entre acciones
    EndermanAction action = EndermanAction.NONE;
    int actionTick;
    @Nullable
    float[] pose;
    @Nullable
    float[] from;
    float blendStart;

    final Ribbon fist = new Ribbon(7.0F);
    final Ribbon[] eyes = {new Ribbon(12.0F), new Ribbon(12.0F)};
    final Deque<Ghost> ghosts = new ArrayDeque<>();

    record Ghost(float[] pose, Vec3 at, float yaw, float time) {
    }

    private EndermanMemory() {
    }

    public static EndermanMemory of(MutantEnderman mob) {
        return ALL.computeIfAbsent(mob, key -> new EndermanMemory());
    }

    /** Cinta que pasa por las ultimas posiciones de un punto. */
    static final class Ribbon {
        private record Point(Vec3 at, float time) {
        }

        private final float life;
        private final Deque<Point> points = new ArrayDeque<>();

        Ribbon(float life) {
            this.life = life;
        }

        void push(Vec3 at, float time) {
            Point last = this.points.peekFirst();
            // Un salto largo es un teletransporte: cinta nueva
            if (last != null && (time < last.time || last.at.distanceToSqr(at) > 9.0)) this.points.clear();
            else if (last != null && time - last.time < 0.4F) return;
            this.points.addFirst(new Point(at, time));
        }

        void draw(PoseStack.Pose pose, VertexConsumer buffer, Vec3 camera, float time, float width, int rgb, float alpha) {
            this.points.removeIf(point -> time - point.time > this.life || time < point.time);
            Point last = null;
            for (Point point : this.points) {
                if (last != null) {
                    float near = 1.0F - (time - last.time) / this.life;
                    float far = 1.0F - (time - point.time) / this.life;
                    Shapes.beam(pose, buffer, last.at.subtract(camera), point.at.subtract(camera), width * near, width * far,
                            VfxDraw.color(rgb, alpha * near), VfxDraw.color(rgb, alpha * far));
                }
                last = point;
            }
        }
    }
}
