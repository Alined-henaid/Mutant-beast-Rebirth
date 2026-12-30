package com.mutantrework.enderman;

import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.init.ModSoundEvents;
import com.mutantrework.coop.Truce;
import fuzs.mutantmonsters.world.entity.mutant.MutantEnderman;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Muerte: empuja todo lejos, su imagen se separa en colores, se vuelve cristal y se rompe. No levanta a nadie. */
public final class EndermanDeath {
    /** Empieza a separarse la imagen. */
    public static final int SPLIT = 20;
    /** Las imagenes se juntan de golpe: ya es cristal. */
    public static final int SNAP = 80;
    /** El cristal se rompe. Desde aqui ya no se dibuja. */
    public static final int BREAK = 100;
    public static final int TICKS = 200;
    private static final int PUSH_EVERY = 20;
    private static final double PUSH_RADIUS = 9.0;

    private EndermanDeath() {
    }

    /** Solo en el servidor. {@code deathTime} lo lleva el original con su animacion de muerte. */
    public static void tick(ServerLevel level, MutantEnderman mob) {
        int time = mob.deathTime;
        if (time < SNAP && time % PUSH_EVERY == 1) {
            Vfx.send(level, VfxType.FORCE, mob.position(), Vec3.ZERO, (float) PUSH_RADIUS, Vfx.ENDERMAN, 24, mob);
            mob.playSound(SoundEvents.WARDEN_HEARTBEAT, 3.0F, 0.6F + time * 0.005F);
            mob.playSound(SoundEvents.BEACON_POWER_SELECT, 1.5F, 0.5F);
            push(level, mob);
        }
        if (time == SPLIT) mob.playSound(ModSoundEvents.ENTITY_MUTANT_ENDERMAN_DEATH_SOUND_EVENT.value(), 4.0F, 0.8F);
        if (time == SNAP) {
            Vfx.send(level, VfxType.CLASH, mob.position().add(0.0, 2.2, 0.0), 2.5F, Vfx.ENDERMAN, 5);
            mob.playSound(SoundEvents.AMETHYST_CLUSTER_PLACE, 3.0F, 0.5F);
            mob.playSound(SoundEvents.END_PORTAL_FRAME_FILL, 3.0F, 0.6F);
        }
        if (time == BREAK) {
            Vec3 way = Vec3.directionFromRotation(0.0F, mob.yBodyRot);
            Vfx.send(level, VfxType.CRYSTAL, mob.position(), way, 1.0F, Vfx.ENDERMAN, 100, null);
            mob.playSound(SoundEvents.GLASS_BREAK, 4.0F, 0.5F);
            mob.playSound(SoundEvents.AMETHYST_CLUSTER_BREAK, 4.0F, 0.6F);
        }
        if (time > BREAK && time < BREAK + 40 && time % 5 == 0) {
            mob.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, 1.0F + mob.getRandom().nextFloat() * 0.8F);
        }
    }

    private static void push(ServerLevel level, MutantEnderman mob) {
        for (Entity entity : level.getEntities(mob, mob.getBoundingBox().inflate(PUSH_RADIUS, 3.0, PUSH_RADIUS), EntitySelector.NO_CREATIVE_OR_SPECTATOR)) {
            double distance = entity.distanceTo(mob);
            if (entity.noPhysics || entity instanceof MutantEnderman || Truce.spares(mob, entity) || distance > PUSH_RADIUS) continue;
            double force = 0.5 + 0.9 * (1.0 - distance / PUSH_RADIUS);
            if (entity instanceof LivingEntity living) force *= Math.max(0.0, 1.0 - ZombieCombat.resistance(living));
            Vec3 way = ZombieCombat.flat(mob.position(), entity.position(), mob);
            entity.setDeltaMovement(entity.getDeltaMovement().scale(0.4).add(way.x * force, 0.12, way.z * force));
            entity.hurtMarked = true;
        }
    }
}
