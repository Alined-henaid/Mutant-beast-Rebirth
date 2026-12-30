package com.mutantrework.entity;

import com.mutantrework.ReworkConfig;
import com.mutantrework.creeper.CreeperCombat;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Bloque de redstone que atrae y dana a su alrededor. Romperlo la apaga. La atraccion se vence corriendo. */
public class EnergySphere extends CreeperGadget {
    public static final int LIFE = 120;
    public static final float RADIUS = 6.0F;
    private static final double PULL = 0.042;

    public EnergySphere(EntityType<? extends EnergySphere> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public EnergySphere(MutantCreeper owner, Vec3 pos) {
        this(ModEntities.ENERGY_SPHERE.get(), owner.level());
        this.setup(owner, pos);
        this.health = 10.0F;
    }

    @Override
    protected boolean breakable() {
        return true;
    }

    public Vec3 center() {
        return this.position().add(0.0, 0.5, 0.0);
    }

    @Override
    protected void serverTick(ServerLevel level, MutantCreeper mob) {
        if (this.stateTicks >= LIFE) {
            Vfx.send(level, VfxType.SHOCKWAVE, this.position(), 3.0F, Vfx.REDSTONE, 10);
            this.playSound(SoundEvents.BEACON_DEACTIVATE, 1.5F, 1.0F);
            this.discard();
            return;
        }
        if (this.stateTicks % 20 == 0) this.playSound(SoundEvents.BEACON_AMBIENT, 1.5F, 1.4F);
        boolean pulse = this.stateTicks % 10 == 9;
        Vec3 center = this.center();
        for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(RADIUS), other -> CreeperCombat.canHarm(mob, other))) {
            if (living.distanceToSqr(center) > RADIUS * RADIUS) continue;
            // A los jugadores los mueve su propio cliente
            if (!(living instanceof Player)) this.pull(living);
            if (!pulse) continue;
            if (living.hurt(level.damageSources().indirectMagic(this, mob), ReworkConfig.SPHERE.damage(1.0))) {
                Vfx.send(level, VfxType.ARC, center, living.getBoundingBox().getCenter().subtract(center), 0.35F, Vfx.REDSTONE, 6, null);
            }
        }
    }

    @Override
    protected void clientTick() {
        for (Player player : this.level().players()) {
            if (player.isLocalPlayer() && CreeperCombat.canHarm(player) && player.distanceToSqr(this.center()) < RADIUS * RADIUS) this.pull(player);
        }
    }

    private void pull(LivingEntity living) {
        Vec3 way = this.center().subtract(living.position());
        double distance = Math.sqrt(way.x * way.x + way.z * way.z);
        if (distance < 0.6) return;
        // En el aire casi no hay rozamiento: la misma fuerza seria invencible
        double force = (living.onGround() ? PULL : PULL * 0.2) / distance * (1.0 - Mth.clamp(ZombieCombat.resistance(living), 0.0, 1.0));
        living.setDeltaMovement(living.getDeltaMovement().add(way.x * force, 0.0, way.z * force));
    }

    @Override
    protected void broken(ServerLevel level) {
        Vfx.send(level, VfxType.SHATTER, this.center(), RADIUS, Vfx.REDSTONE, 1);
        this.playSound(SoundEvents.GLASS_BREAK, 2.5F, 0.6F);
        this.discard();
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return super.getBoundingBoxForCulling().inflate(RADIUS);
    }
}
