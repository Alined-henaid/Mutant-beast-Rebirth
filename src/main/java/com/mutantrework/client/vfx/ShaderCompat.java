package com.mutantrework.client.vfx;

import com.mutantrework.MutantRework;
import net.neoforged.fml.ModList;

import java.util.function.BooleanSupplier;

/** Lo poco que hace falta saber de Iris. Por reflexion: sin Iris el mod funciona igual. */
public final class ShaderCompat {
    private static final BooleanSupplier SHADOWS = find();

    private ShaderCompat() {
    }

    /** Si se esta dibujando el mapa de sombras y no lo que ve el jugador. */
    public static boolean isShadowPass() {
        return SHADOWS.getAsBoolean();
    }

    private static BooleanSupplier find() {
        if (!ModList.get().isLoaded("iris")) return () -> false;
        try {
            Class<?> type = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object api = type.getMethod("getInstance").invoke(null);
            var method = type.getMethod("isRenderingShadowPass");
            return () -> {
                try {
                    return (boolean) method.invoke(api);
                } catch (ReflectiveOperationException e) {
                    return false;
                }
            };
        } catch (ReflectiveOperationException e) {
            MutantRework.LOGGER.warn("No se pudo leer la API de Iris: lo invisible puede proyectar sombra", e);
            return () -> false;
        }
    }
}
