package com.mutantrework.vfx;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/** Lado servidor: pide efectos a los jugadores cercanos. */
public final class Vfx {
    public static final int ZOMBIE = 0x7BC24A;
    public static final int SKELETON = 0xE8E2CF;
    /** Celeste del ojo y las flechas del esqueleto cazador. */
    public static final int HUNTER = 0x5FD8FF;
    /** Hielo del golem de nieve. */
    public static final int ICE = 0xA8E4FF;
    public static final int SCULK = 0x1FC8C0;
    public static final int ENDERMAN = 0xB026FF;
    /** Lava morada. */
    public static final int VOID = 0xE79BFF;
    public static final int CREEPER = 0x5CFF6B;
    public static final int CREEPER_CHARGED = 0x6FD8FF;
    public static final int DANGER = 0xFF5A3C;
    public static final int LAVA = 0xFF7A1E;
    /** Fuego del zombie en la ultima etapa. */
    public static final int PURPLE_FIRE = 0x9A3CFF;
    public static final int DUST = 0xC9B79A;
    public static final int REDSTONE = 0xFF2A1A;
    public static final int SLIME = 0x9BD42A;
    /** Ambar: solo para curar. */
    public static final int REPAIR = 0xFFC04D;

    /** Desde este indice, las piezas sueltas de PART son armadura del zombie: pieza mas etapa por numero de piezas. */
    public static final int GEAR_PART = 16;
    /** Se suma a una pieza del creeper para verla con los colores de la etapa End. */
    public static final int END_PART = 64;
    /** Escudo de los que rodean al creeper. */
    public static final int SHIELD_PART = 128;

    private static final double RANGE = 64.0;

    private Vfx() {
    }

    public static void send(ServerLevel level, VfxType type, Vec3 pos, Vec3 dir, float size, int color, int duration,
                            @Nullable Entity entity) {
        PacketDistributor.sendToPlayersNear(level, null, pos.x, pos.y, pos.z, RANGE,
                new VfxPayload(type, pos, dir, size, color, duration, entity == null ? -1 : entity.getId()));
    }

    public static void send(ServerLevel level, VfxType type, Vec3 pos, float size, int color, int duration) {
        send(level, type, pos, Vec3.ZERO, size, color, duration, null);
    }

    /** Circulo de peligro. Si {@code owner} no es nulo, el aviso se cancela cuando esa entidad desaparece. */
    public static void warning(ServerLevel level, Vec3 pos, float radius, int duration, @Nullable Entity owner) {
        send(level, VfxType.WARNING, pos, Vec3.ZERO, radius, DANGER, duration, owner);
    }

    /** Golpe al suelo cuya onda avanza en linea recta. {@code dir} horizontal; si es casi nula, solo el impacto. */
    public static void slam(ServerLevel level, Vec3 pos, double dirX, double dirZ, float size, int color) {
        slam(level, pos, dirX, dirZ, 6, size, color);
    }

    /** Igual, con los bloques que recorre la onda. */
    public static void slam(ServerLevel level, Vec3 pos, double dirX, double dirZ, int blocks, float size, int color) {
        double length = Math.sqrt(dirX * dirX + dirZ * dirZ);
        // La longitud de la direccion lleva los bloques recorridos
        Vec3 dir = length > 1.0E-4 ? new Vec3(dirX / length, 0.0, dirZ / length).scale(blocks) : Vec3.ZERO;
        send(level, VfxType.SHOCKWAVE, pos, dir, size, color, 12, null);
    }
}
