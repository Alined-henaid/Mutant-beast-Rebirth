package com.mutantrework.client.vfx;

import net.neoforged.neoforge.common.ModConfigSpec;

/** config/mutantrework-client.toml. Solo cambia lo que ve cada jugador. */
public final class VfxConfig {
    public enum Quality {
        LOW(0.5F), MEDIUM(1.0F), HIGH(1.6F);

        final float particles;

        Quality(float particles) {
            this.particles = particles;
        }
    }

    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    static {
        BUILDER.push("vfx");
    }

    public static final ModConfigSpec.EnumValue<Quality> QUALITY = BUILDER
            .comment("Cantidad de particulas de los efectos.")
            .defineEnum("vfxQuality", Quality.MEDIUM);
    public static final ModConfigSpec.IntValue SHAKE = BUILDER
            .comment("Fuerza del temblor de camara en porcentaje. 0 lo apaga.")
            .defineInRange("vfxShake", 60, 0, 100);
    public static final ModConfigSpec.BooleanValue PIG_CAMERA = BUILDER
            .comment("Al montar un cerdo arana, la camara y el raton giran con el por paredes y techos. Apagado: la camara queda siempre derecha.")
            .define("vfxPigCamera", false);
    public static final ModConfigSpec.BooleanValue FLASHES = BUILDER
            .comment("Destellos y parpadeos. Desactivar en caso de fotosensibilidad.")
            .define("vfxFlashes", true);
    public static final ModConfigSpec.BooleanValue TRAILS = BUILDER
            .comment("Estelas de los proyectiles de los mutantes.")
            .define("vfxTrails", true);
    public static final ModConfigSpec.BooleanValue SMOKE = BUILDER
            .comment("Humo y polvo.")
            .define("vfxSmoke", true);

    public static final ModConfigSpec.BooleanValue INVERT_CAMERA = BUILDER
            .comment("El rugido del Enderman mutante invierte tambien la camara. Desactivar en caso de mareo.")
            .define("vfxInvertCamera", true);

    static {
        BUILDER.pop();
    }

    public static final ModConfigSpec SPEC = BUILDER.build();

    private VfxConfig() {
    }
}
