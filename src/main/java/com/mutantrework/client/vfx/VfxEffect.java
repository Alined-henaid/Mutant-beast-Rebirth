package com.mutantrework.client.vfx;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Efecto activo en el cliente. {@link VfxManager} lo actualiza cada tick y lo dibuja cada cuadro. */
abstract class VfxEffect {
    protected final ClientLevel level;
    protected final int duration;
    protected int age;

    protected VfxEffect(ClientLevel level, int duration) {
        this.level = level;
        this.duration = Math.max(1, duration);
    }

    /** Devuelve false cuando el efecto termina. */
    boolean tick() {
        return ++this.age < this.duration;
    }

    void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
    }

    /** Zona que ocupa, para no dibujar fuera de la vista. Nulo si no dibuja nada. */
    @Nullable
    AABB bounds() {
        return null;
    }

    /** Los avisos son parte del combate: se ven siempre y no los descarta el limite. */
    boolean isWarning() {
        return false;
    }

    protected float progress(float partialTick) {
        return Mth.clamp((this.age + partialTick) / this.duration, 0.0F, 1.0F);
    }
}
