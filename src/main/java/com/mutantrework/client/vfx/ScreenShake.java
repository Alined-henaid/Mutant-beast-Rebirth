package com.mutantrework.client.vfx;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ViewportEvent;

import java.util.ArrayList;
import java.util.List;

/** Temblor de camara. Suma los golpes activos, con tope. Solo gira la vista: nunca mueve al jugador. */
final class ScreenShake {
    private static final float MAX_DEGREES = 3.0F;
    private static final List<Shake> SHAKES = new ArrayList<>();
    private static int clock;

    private ScreenShake() {
    }

    static void add(Vec3 pos, float degrees, float reach, int duration) {
        if (SHAKES.size() < 16) SHAKES.add(new Shake(pos, degrees, reach, duration, clock));
    }

    static void tick() {
        clock++;
        SHAKES.removeIf(shake -> clock - shake.start >= shake.duration);
    }

    static void clear() {
        SHAKES.clear();
    }

    static void apply(ViewportEvent.ComputeCameraAngles event) {
        int percent = VfxConfig.SHAKE.get();
        if (SHAKES.isEmpty() || percent == 0) return;
        float time = clock + (float) event.getPartialTick();
        Vec3 camera = event.getCamera().getPosition();
        float force = 0.0F;
        for (Shake shake : SHAKES) {
            float left = 1.0F - Mth.clamp((time - shake.start) / shake.duration, 0.0F, 1.0F);
            float near = 1.0F - Mth.clamp((float) camera.distanceTo(shake.pos) / shake.reach, 0.0F, 1.0F);
            force += shake.degrees * left * left * near;
        }
        force = Math.min(force, MAX_DEGREES) * percent / 100.0F;
        if (force < 0.01F) return;
        // Frecuencias sin multiplos comunes: el movimiento no se ve repetido
        event.setPitch(event.getPitch() + force * wave(time, 1.93F, 0.0F));
        event.setYaw(event.getYaw() + force * 0.7F * wave(time, 1.61F, 2.1F));
        event.setRoll(event.getRoll() + force * 0.8F * wave(time, 1.27F, 4.4F));
    }

    private static float wave(float time, float speed, float phase) {
        return 0.65F * Mth.sin(time * speed + phase) + 0.35F * Mth.sin(time * speed * 2.37F + phase * 1.7F);
    }

    private record Shake(Vec3 pos, float degrees, float reach, int duration, int start) {
    }
}
