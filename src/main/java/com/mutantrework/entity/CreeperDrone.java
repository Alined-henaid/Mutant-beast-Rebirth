package com.mutantrework.entity;

import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Dron que ronda sobre el jugador y suelta TNT. Se derriba a flechazos o a golpes. */
public class CreeperDrone extends CreeperGadget {
    public static final int FLYING = 0;
    public static final int FALLING = 1;
    private static final int LIFE = 240;
    private static final int DROP = 40;

    @Nullable
    private LivingEntity target;
    private int index;

    public CreeperDrone(EntityType<? extends CreeperDrone> type, Level level) {
        super(type, level);
    }

    public CreeperDrone(MutantCreeper owner, LivingEntity target, Vec3 from, int index) {
        this(ModEntities.CREEPER_DRONE.get(), owner.level());
        this.setup(owner, from);
        this.target = target;
        this.index = index;
        this.health = 5.0F;
        this.setDeltaMovement(0.0, 0.5, 0.0);
    }

    @Override
    protected boolean breakable() {
        return this.state() == FLYING;
    }

    @Override
    protected void serverTick(ServerLevel level, MutantCreeper mob) {
        if (this.state() == FALLING) {
            this.setDeltaMovement(this.getDeltaMovement().scale(0.96).add(0.0, -0.045, 0.0));
            this.move(MoverType.SELF, this.getDeltaMovement());
            if (this.onGround() || this.stateTicks > 60) {
                Vfx.send(level, VfxType.SHELL, this.position(), 1.2F, 0xFF8A3C, 6);
                this.playSound(SoundEvents.GENERIC_EXPLODE.value(), 0.8F, 1.6F);
                this.fizzle(level);
            }
            return;
        }
        if (this.target == null || !this.target.isAlive() || this.stateTicks > LIFE) {
            this.broken(level);
            return;
        }
        this.hover(level, this.target);
        if (this.stateTicks % 16 == 0) this.playSound(SoundEvents.BEE_LOOP, 0.6F, 1.7F);
        int beat = this.stateTicks + this.index * 13;
        if (this.stateTicks < 30 || beat % DROP != 0) return;
        double x = this.target.getX() - this.getX();
        double z = this.target.getZ() - this.getZ();
        if (x * x + z * z > 36.0) return;
        boolean creeper = beat / DROP == 3;
        CreeperBomb bomb = new CreeperBomb(mob, creeper ? CreeperBomb.PARACHUTE : CreeperBomb.DRONE,
                this.position().add(0.0, -0.5, 0.0), Vec3.ZERO, this.target);
        level.addFreshEntity(bomb);
        this.playSound(SoundEvents.DISPENSER_LAUNCH, 1.0F, creeper ? 0.8F : 1.4F);
        if (!creeper) {
            double ground = ZombieCombat.ground(level, this.getX(), this.getY(), this.getZ(), 0, 16);
            if (!Double.isNaN(ground)) {
                Vfx.send(level, VfxType.CROSSHAIR, new Vec3(this.getX(), ground, this.getZ()), Vec3.ZERO, 2.0F, Vfx.REDSTONE,
                        CreeperBomb.fallTicks(this.getY() - 0.5 - ground), bomb);
            }
        }
    }

    private void hover(ServerLevel level, LivingEntity prey) {
        double angle = this.tickCount * 0.05 + this.index * Mth.TWO_PI / 3.0;
        Vec3 head = prey.getEyePosition();
        HitResult roof = level.clip(new ClipContext(head, head.add(0.0, 5.0, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        double height = Math.max(1.0, roof.getLocation().y - head.y - 0.6);
        // Se va cerrando sobre el jugador justo antes de soltar la carga
        double radius = 0.8 + 1.8 * Math.abs(Math.sin((this.stateTicks + this.index * 13) * Math.PI / DROP));
        Vec3 goal = head.add(Math.cos(angle) * radius, height, Math.sin(angle) * radius);
        Vec3 way = goal.subtract(this.position());
        double distance = way.length();
        Vec3 want = distance > 1.0E-4 ? way.scale(Math.min(0.42, distance * 0.2) / distance) : Vec3.ZERO;
        this.setDeltaMovement(this.getDeltaMovement().lerp(want, 0.25));
        this.move(MoverType.SELF, this.getDeltaMovement());
    }

    @Override
    protected void broken(ServerLevel level) {
        if (this.state() == FALLING) return;
        this.health = 0.0F;
        this.setState(FALLING);
        this.playSound(SoundEvents.BEACON_DEACTIVATE, 1.0F, 1.8F);
        Vfx.send(level, VfxType.FORGE, this.position(), 0.8F, Vfx.LAVA, 1);
    }
}
