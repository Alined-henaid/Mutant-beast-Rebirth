package com.mutantrework.entity;

import com.mutantrework.vfx.Trailed;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;

/** La cabeza que el creeper se arranca: se clava en el suelo, lanza TNT y al rato vuelve a su cuello. */
public class CreeperHead extends CreeperGadget implements Trailed {
    public static final int FLYING = 0;
    public static final int PLANTED = 1;
    public static final int RETURNING = 2;
    /** Entre TNT y TNT; los ultimos ticks se ve cargar. */
    public static final int EVERY = 45;
    public static final int CHARGE = 14;
    private static final int STAY = 380;
    private static final double GRAVITY = 0.06;
    private static final double RANGE = 30.0;
    private static final int FLIGHT = 28;

    private boolean back;

    public CreeperHead(EntityType<? extends CreeperHead> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public CreeperHead(MutantCreeper owner, Vec3 from, Vec3 goal) {
        this(ModEntities.CREEPER_HEAD.get(), owner.level());
        this.setup(owner, from);
        this.setYRot(owner.yBodyRot);
        this.yRotO = this.getYRot();
        this.health = 40.0F;
        Vec3 way = goal.subtract(from);
        double count = Mth.clamp(way.horizontalDistance() * 1.4, 12.0, 26.0);
        this.setDeltaMovement(way.x / count, way.y / count + GRAVITY * (count + 1.0) * 0.5, way.z / count);
    }

    /** Volvio al cuello por su cuenta. */
    public boolean isBack() {
        return this.back;
    }

    @Override
    protected boolean breakable() {
        return true;
    }

    /** Cuanto lleva cargada la siguiente TNT, de 0 a 1. */
    public float charge(float partialTick) {
        if (this.state() != PLANTED) return 0.0F;
        return Mth.clamp(((this.stateTicks + partialTick) % EVERY - (EVERY - CHARGE)) / CHARGE, 0.0F, 1.0F);
    }

    @Override
    protected void serverTick(ServerLevel level, MutantCreeper mob) {
        switch (this.state()) {
            case FLYING -> this.fly(level);
            case PLANTED -> this.stand(level, mob);
            default -> this.goBack(level, mob);
        }
    }

    private void fly(ServerLevel level) {
        Vec3 motion = this.getDeltaMovement().add(0.0, -GRAVITY, 0.0);
        this.setDeltaMovement(motion);
        HitResult hit = level.clip(new ClipContext(this.position(), this.position().add(motion), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (hit.getType() == HitResult.Type.MISS) {
            this.setPos(this.position().add(motion));
            if (this.stateTicks > 100) this.setState(RETURNING);
            return;
        }
        Vec3 spot = hit.getLocation();
        // Contra una pared: cae al pie
        double ground = ZombieCombat.ground(level, spot.x - motion.x * 0.5, spot.y, spot.z - motion.z * 0.5, 1, 12);
        if (Double.isNaN(ground)) {
            this.setState(RETURNING);
            return;
        }
        this.setPos(spot.x - (ground < spot.y - 0.1 ? motion.x * 0.5 : 0.0), ground, spot.z - (ground < spot.y - 0.1 ? motion.z * 0.5 : 0.0));
        this.setDeltaMovement(Vec3.ZERO);
        this.setState(PLANTED);
        Vfx.send(level, VfxType.BURROW, this.position(), 1.4F, Vfx.DUST, 1);
        this.playSound(SoundEvents.ANVIL_LAND, 1.2F, 0.7F);
        this.playSound(SoundEvents.ROOTED_DIRT_BREAK, 2.0F, 0.6F);
    }

    private void stand(ServerLevel level, MutantCreeper mob) {
        LivingEntity target = mob.getTarget();
        if (this.stateTicks > STAY || this.distanceToSqr(mob) > 60.0 * 60.0) {
            this.setState(RETURNING);
            this.playSound(SoundEvents.FIREWORK_ROCKET_LAUNCH, 1.5F, 0.8F);
            return;
        }
        if (target == null || !CreeperCombat.canHarm(mob, target) || target.distanceToSqr(this) > RANGE * RANGE) return;
        Vec3 way = target.position().subtract(this.position());
        this.setYRot(Mth.approachDegrees(this.getYRot(), (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90.0F, 9.0F));
        int step = this.stateTicks % EVERY;
        if (step == EVERY - CHARGE) this.playSound(SoundEvents.TNT_PRIMED, 1.2F, 1.4F);
        if (step != 0 || this.stateTicks == 0) return;
        Vec3 from = this.position().add(0.0, 1.0, 0.0);
        Vec3 lead = target.getKnownMovement().multiply(10.0, 0.0, 10.0);
        if (lead.lengthSqr() > 16.0) lead = lead.scale(4.0 / lead.length());
        Vec3 goal = target.position().add(lead);
        double ground = ZombieCombat.ground(level, goal.x, goal.y, goal.z, 2, 6);
        if (!Double.isNaN(ground)) goal = new Vec3(goal.x, ground, goal.z);
        Vec3 path = goal.subtract(from);
        CreeperBomb bomb = new CreeperBomb(mob, CreeperBomb.HEAD, from,
                new Vec3(path.x / FLIGHT, path.y / FLIGHT + CreeperBomb.GRAVITY * (FLIGHT + 1.0) * 0.5, path.z / FLIGHT), target);
        level.addFreshEntity(bomb);
        Vfx.send(level, VfxType.MARK, goal, Vec3.ZERO, (float) CreeperBomb.HEAD_RADIUS, Vfx.REDSTONE, FLIGHT, bomb);
        Vfx.send(level, VfxType.SMOKE_BURST, from, 0.7F, Vfx.DUST, 1);
        this.playSound(SoundEvents.DISPENSER_LAUNCH, 1.5F, 0.6F);
    }

    private void goBack(ServerLevel level, MutantCreeper mob) {
        Vec3 way = mob.position().add(0.0, 2.6, 0.0).subtract(this.position());
        double distance = way.length();
        if (distance < 1.0 || this.stateTicks > 200) {
            this.back = true;
            this.discard();
            Vfx.send(level, VfxType.FORGE, this.position(), 1.0F, Vfx.REDSTONE, 1);
            return;
        }
        this.setDeltaMovement(way.scale(Math.min(0.75, 0.15 + this.stateTicks * 0.03) / distance));
        this.setPos(this.position().add(this.getDeltaMovement()));
    }

    @Override
    protected void broken(ServerLevel level) {
        Vfx.send(level, VfxType.FORGE, this.position(), 1.8F, Vfx.REDSTONE, 1);
        this.playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.2F, 1.3F);
        this.fizzle(level);
    }

    @Override
    public float trailWidth() {
        return this.state() == PLANTED ? 0.0F : 0.6F;
    }

    @Override
    public int trailColor() {
        return Vfx.REDSTONE;
    }
}
