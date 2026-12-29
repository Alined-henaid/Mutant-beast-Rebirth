package com.mutantrework.entity;

import com.mutantrework.ReworkConfig;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.world.entity.mutant.MutantEnderman;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Enderman transparente que da vueltas alrededor del jefe. Mientras quede uno, el jefe es invulnerable. */
public class EnderDecoy extends EndermanGadget {
    private static final double MAX_DISTANCE = 16.0;
    private static final double SPEED = 0.16;
    private float angle;
    private double radius = 6.0;

    public EnderDecoy(EntityType<? extends EnderDecoy> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    /** Sale del cuerpo del jefe hacia ese lado. */
    public EnderDecoy(MutantEnderman owner, float yaw) {
        this(ModEntities.ENDER_DECOY.get(), owner.level());
        this.angle = yaw;
        this.health = 8.0F;
        this.radius = 5.0 + owner.getRandom().nextFloat() * 4.0;
        this.setYRot(yaw);
        this.setup(owner, owner.position());
    }

    @Override
    protected void serverTick(ServerLevel level, MutantEnderman mob) {
        if (this.tickCount > ReworkConfig.ENDERMAN_DECOY_TICKS.get()) {
            this.fizzle(level);
            return;
        }
        this.angle += 0.7F;
        if (this.tickCount % 80 == 0) this.radius = 4.0 + this.random.nextDouble() * 7.0;
        Vec3 goal = mob.position().add(Vec3.directionFromRotation(0.0F, this.angle).scale(this.radius));
        Vec3 way = goal.subtract(this.position()).multiply(1.0, 0.0, 1.0);
        double length = way.length();
        double speed = this.tickCount < 14 ? 0.5 : SPEED;
        Vec3 next = length < speed ? new Vec3(goal.x, this.getY(), goal.z) : this.position().add(way.scale(speed / length));
        double ground = ZombieCombat.ground(level, next.x, this.getY(), next.z, 2, 6);
        if (Double.isNaN(ground)) {
            // No hay suelo por ahi: prueba por otro lado
            this.angle += 15.0F;
        } else {
            this.setPos(next.x, Mth.lerp(0.35, this.getY(), ground), next.z);
        }
        if (this.distanceToSqr(mob) > MAX_DISTANCE * MAX_DISTANCE) this.setPos(mob.position());
        LivingEntity target = mob.getTarget();
        Vec3 look = target == null ? way : target.position().subtract(this.position());
        if (look.horizontalDistanceSqr() > 1.0E-4) {
            float yaw = (float) (Mth.atan2(look.z, look.x) * Mth.RAD_TO_DEG) - 90.0F;
            this.setYRot(Mth.approachDegrees(this.getYRot(), yaw, 12.0F));
        }
        if (this.random.nextInt(160) == 0) this.playSound(SoundEvents.ENDERMAN_AMBIENT, 0.8F, 0.5F);
    }

    @Override
    protected boolean breakable() {
        return true;
    }

    @Override
    protected void broken(ServerLevel level) {
        Vec3 center = this.getBoundingBox().getCenter();
        Vfx.send(level, VfxType.PIXELS, center, 1.4F, 0x1A0026, 22);
        Vfx.send(level, VfxType.SHATTER, center.add(0.0, 0.5, 0.0), 0.5F, 0x2FD8A0, 1);
        this.playSound(SoundEvents.ENDER_EYE_DEATH, 2.0F, 0.8F);
        this.playSound(SoundEvents.ENDERMAN_DEATH, 1.0F, 0.6F);
        this.discard();
    }
}
