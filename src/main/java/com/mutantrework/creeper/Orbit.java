package com.mutantrework.creeper;

import com.mutantrework.ReworkConfig;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Los cuatro escudos que lo rodean mientras dispara las ametralladoras. Son vida extra de todo el cuerpo, de donde venga
 * el golpe: cada cuarto que pierde cae uno. Solo en el servidor; el cliente ve cuantos quedan.
 */
public final class Orbit {
    public static final int COUNT = 4;
    public static final double RADIUS = 2.1;
    public static final double HEIGHT = 1.45;
    public static final int COLOR = 0xFF4DFF;

    private final MutantCreeper mob;
    private float health;
    private int hitAt = -100;
    private float hit;

    Orbit(MutantCreeper mob) {
        this.mob = mob;
    }

    /** Angulo del escudo {@code index}, en radianes. Sale de la hora del mundo para que coincida en ambos lados. */
    public static double angle(double time, int index) {
        return time % 72000.0 * 0.09 + index * Math.PI * 2.0 / COUNT;
    }

    private Vec3 at(int index) {
        double angle = angle(this.mob.level().getGameTime(), index);
        return this.mob.position().add(Math.cos(angle) * RADIUS, HEIGHT, Math.sin(angle) * RADIUS);
    }

    private static float full() {
        return ReworkConfig.ORBIT_SHIELDS.get().floatValue();
    }

    private int count() {
        return this.health <= 0.0F ? 0 : Mth.clamp(Mth.ceil(this.health / full() * COUNT), 1, COUNT);
    }

    private void show(int count) {
        ReworkedCreeper.of(this.mob).mutantrework$setShields(count);
    }

    void raise() {
        if (full() <= 0.0F) return;
        this.health = full();
        this.hitAt = -100;
        this.show(COUNT);
        this.mob.playSound(SoundEvents.BEACON_ACTIVATE, 2.0F, 1.4F);
        this.mob.playSound(SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 2.0F, 0.6F);
    }

    /** Deja de disparar: se desactivan los que queden. */
    void lower() {
        int left = this.count();
        this.health = 0.0F;
        if (left == 0) return;
        this.show(0);
        if (!(this.mob.level() instanceof ServerLevel level)) return;
        for (int i = 0; i < left; i++) Vfx.send(level, VfxType.SHATTER, this.at(i), 0.6F, COLOR, 1);
        this.mob.playSound(SoundEvents.BEACON_DEACTIVATE, 2.0F, 1.4F);
    }

    /** @return el dano que pasa al cuerpo */
    float absorb(ServerLevel level, float amount) {
        if (this.health <= 0.0F || amount <= 0.0F) return amount;
        // La misma tregua de medio segundo que da el juego entre dos golpes: el fuego y las zonas pegan cada tick
        boolean repeated = this.mob.tickCount - this.hitAt < 10;
        float fresh = repeated ? Math.max(0.0F, amount - this.hit) : amount;
        if (fresh <= 0.0F) return 0.0F;
        if (!repeated) this.hitAt = this.mob.tickCount;
        this.hit = amount;
        int before = this.count();
        float through = Math.max(0.0F, fresh - this.health);
        this.health = Math.max(0.0F, this.health - fresh);
        int after = this.count();
        for (int i = after; i < before; i++) {
            Vec3 at = this.at(i);
            Vec3 out = at.subtract(this.mob.position()).multiply(0.09, 0.0, 0.09);
            Vfx.send(level, VfxType.PART, at, out.add(0.0, 0.3, 0.0), Vfx.SHIELD_PART, 0xFFFFFF, 100, null);
            Vfx.send(level, VfxType.SHATTER, at, 0.9F, COLOR, 1);
        }
        this.show(after);
        if (after < before) {
            this.mob.playSound(SoundEvents.SHIELD_BREAK, 2.5F, 0.6F);
            this.mob.playSound(SoundEvents.GLASS_BREAK, 2.0F, 0.7F);
        } else {
            for (int i = 0; i < after; i++) {
                Vec3 at = this.at(i);
                Vec3 way = at.subtract(this.mob.position()).multiply(1.0, 0.0, 1.0).scale(1.0 / RADIUS);
                Vfx.send(level, VfxType.PLATE_HIT, at.add(way.scale(0.1)), way, 0.8F, COLOR, 7, null);
            }
            this.mob.playSound(SoundEvents.SHIELD_BLOCK, 1.6F, 0.8F);
        }
        return through;
    }
}
