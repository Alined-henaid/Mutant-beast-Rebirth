package com.mutantrework.entity;

import com.mutantrework.ReworkConfig;
import com.mutantrework.creeper.CreeperCombat;
import com.mutantrework.vfx.Trailed;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.world.entity.CreeperMinion;
import fuzs.mutantmonsters.init.ModEntityTypes;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Cargas que caen: TNT de dron, mini creeper en paracaidas y los trozos de la TNT rodante. */
public class CreeperBomb extends CreeperGadget implements Trailed {
    public static final int DRONE = 0;
    public static final int PARACHUTE = 1;
    public static final int CLUSTER = 2;
    /** La que lanza la cabeza clavada. */
    public static final int HEAD = 3;
    public static final double HEAD_RADIUS = 2.6;
    public static final double GRAVITY = 0.05;

    @Nullable
    private LivingEntity target;

    public CreeperBomb(EntityType<? extends CreeperBomb> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public CreeperBomb(MutantCreeper owner, int kind, Vec3 pos, Vec3 motion, @Nullable LivingEntity target) {
        this(ModEntities.CREEPER_BOMB.get(), owner.level());
        this.setup(owner, pos);
        this.setState(kind);
        this.target = target;
        this.setDeltaMovement(motion);
    }

    /** Ticks que tarda en caer esa altura desde parada. */
    public static int fallTicks(double height) {
        return Math.max(4, Mth.ceil(Math.sqrt(2.0 * Math.max(0.0, height) / GRAVITY)));
    }

    @Override
    protected boolean breakable() {
        return false;
    }

    @Override
    protected void serverTick(ServerLevel level, MutantCreeper mob) {
        boolean parachute = this.state() == PARACHUTE;
        Vec3 motion = this.getDeltaMovement();
        if (parachute) {
            Vec3 drift = this.target == null ? Vec3.ZERO : ZombieCombat.flat(this.position(), this.target.position(), this).scale(0.05);
            motion = new Vec3(drift.x, Math.max(-0.14, motion.y - 0.03), drift.z);
        } else {
            motion = motion.add(0.0, -GRAVITY, 0.0);
        }
        this.setDeltaMovement(motion);
        HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, entity -> !parachute && CreeperCombat.canHarm(mob, entity));
        if (hit.getType() == HitResult.Type.MISS && this.stateTicks < 160) {
            this.setPos(this.position().add(motion));
            return;
        }
        this.setPos(hit.getLocation());
        switch (this.state()) {
            case PARACHUTE -> this.hatch(level);
            case CLUSTER -> this.explode(level, mob, 2.8, ReworkConfig.ROLLING_TNT.damage(0.5), true);
            case HEAD -> this.explode(level, mob, HEAD_RADIUS, ReworkConfig.HEAD_THROW.damage(1.0), true);
            default -> this.explode(level, mob, 2.4, ReworkConfig.DRONES.damage(1.0), false);
        }
    }

    private void hatch(ServerLevel level) {
        this.discard();
        CreeperMinion minion = ModEntityTypes.CREEPER_MINION_ENTITY_TYPE.value().create(level);
        if (minion == null) return;
        minion.moveTo(this.getX(), this.getY() + 0.05, this.getZ(), this.random.nextFloat() * 360.0F, 0.0F);
        minion.setDestroyBlocks(false);
        minion.setTarget(this.target);
        level.addFreshEntity(minion);
        Vfx.send(level, VfxType.SMOKE_BURST, this.position(), 0.7F, Vfx.DUST, 1);
    }

    @Override
    public float trailWidth() {
        return this.state() == CLUSTER || this.state() == HEAD ? 0.45F : 0.0F;
    }

    @Override
    public int trailColor() {
        return Vfx.LAVA;
    }
}
