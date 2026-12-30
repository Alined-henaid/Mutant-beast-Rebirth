package com.mutantrework.entity;

import net.minecraft.sounds.SoundSource;
import com.mutantrework.enderman.EndermanCombat;
import com.mutantrework.creeper.ReworkedCreeper;
import com.mutantrework.creeper.CreeperBrain;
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
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** TNT de 2 x 2 que rueda en linea recta. Al chocar explota y se divide en cuatro. */
public class RollingTnt extends CreeperGadget {
    public static final int LIFE = 160;
    public static final double SPEED = 0.5;

    /** Entre dos portales: ni se ve ni toca nada. */
    public static final int HIDDEN = 1;
    private static final int HIDDEN_TICKS = 16;

    /** Portales que aun puede cruzar. */
    private int hops = 2;
    private Vec3 dir = new Vec3(0.0, 0.0, 1.0);
    /** Distancia rodada, para girar el modelo. Solo cliente. */
    public float rolled;
    public float rolledOld;

    public RollingTnt(EntityType<? extends RollingTnt> type, Level level) {
        super(type, level);
    }

    public RollingTnt(MutantCreeper owner, Vec3 pos, Vec3 dir) {
        this(ModEntities.ROLLING_TNT.get(), owner.level());
        this.setup(owner, pos);
        this.dir = dir;
        this.setYRot((float) (Mth.atan2(-dir.x, dir.z) * Mth.RAD_TO_DEG));
        this.yRotO = this.getYRot();
    }

    @Override
    protected boolean breakable() {
        return false;
    }

    @Override
    public float maxUpStep() {
        return 1.1F;
    }

    @Override
    protected void serverTick(ServerLevel level, MutantCreeper mob) {
        if (this.state() == HIDDEN) {
            if (this.stateTicks >= HIDDEN_TICKS) this.emerge(level, mob);
            return;
        }
        double fall = this.onGround() ? -0.08 : this.getDeltaMovement().y - 0.06;
        Vec3 motion = new Vec3(this.dir.x * SPEED, fall, this.dir.z * SPEED);
        Vec3 before = this.position();
        this.setDeltaMovement(motion);
        this.move(MoverType.SELF, motion);
        Vec3 moved = this.position().subtract(before);
        // Contra una esquina resbalaria de lado: cuenta como choque
        boolean blocked = moved.x * this.dir.x + moved.z * this.dir.z < SPEED * 0.4;
        this.setDeltaMovement(motion.x, this.onGround() ? 0.0 : motion.y, motion.z);
        boolean touched = !level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(0.15), other -> CreeperCombat.canHarm(mob, other)).isEmpty();
        boolean ended = blocked && this.stateTicks > 2 || this.stateTicks > LIFE;
        if (!touched && this.hops > 0 && (ended || this.stateTicks % 5 == 0 && this.isPast(mob)) && this.hop(level, mob)) return;
        if (ended || touched) {
            this.split(level, mob);
            return;
        }
        if (this.stateTicks % 4 == 0 && this.onGround()) {
            this.playSound(SoundEvents.WOOD_HIT, 1.6F, 0.5F);
            Vfx.send(level, VfxType.SCORCH, this.position(), this.dir, 0.9F, 0x1A1210, 80, null);
        }
        if (this.stateTicks % 20 == 0) this.playSound(SoundEvents.TNT_PRIMED, 1.0F, 1.0F);
    }

    /** El jugador ya quedo atras. */
    private boolean isPast(MutantCreeper mob) {
        LivingEntity target = mob.getTarget();
        return target != null && target.position().subtract(this.position()).dot(this.dir) < -4.0;
    }

    /** Un Enderman aliado le abre un portal. */
    private boolean hop(ServerLevel level, MutantCreeper mob) {
        CreeperBrain brain = ReworkedCreeper.of(mob).mutantrework$brain();
        LivingEntity target = mob.getTarget();
        if (!ReworkConfig.TNT_PORTALS.get() || brain == null || brain.allies.enderman() == null || !CreeperCombat.canHarm(mob, target)) return false;
        Vec3 exit = EndermanCombat.room(level, this, target.position(), 8.0, 12.0, this.random.nextFloat() * 360.0F);
        if (exit == null) return false;
        this.hops--;
        this.portal(level, this.position(), this.dir.scale(-1.0));
        this.portal(level, exit, ZombieCombat.flat(exit, target.position(), this));
        this.setPos(exit);
        this.setOldPosAndRot();
        this.setDeltaMovement(Vec3.ZERO);
        this.setState(HIDDEN);
        return true;
    }

    private void portal(ServerLevel level, Vec3 pos, Vec3 way) {
        Vfx.send(level, VfxType.PORTAL, pos.add(0.0, 1.1, 0.0), way, 1.9F, Vfx.ENDERMAN, HIDDEN_TICKS + 12, null);
        level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.PORTAL_TRIGGER, SoundSource.HOSTILE, 1.2F, 1.8F);
    }

    /** Sale apuntando a donde este ahora el jugador. */
    private void emerge(ServerLevel level, MutantCreeper mob) {
        LivingEntity target = mob.getTarget();
        if (target != null) this.dir = ZombieCombat.flat(this.position(), target.position(), this);
        this.setYRot((float) (Mth.atan2(-this.dir.x, this.dir.z) * Mth.RAD_TO_DEG));
        this.setState(0);
        this.playSound(SoundEvents.ENDERMAN_TELEPORT, 2.0F, 0.6F);
    }

    private void split(ServerLevel level, MutantCreeper mob) {
        Vec3 pos = this.position().add(0.0, 0.6, 0.0);
        this.explode(level, mob, 4.5, ReworkConfig.ROLLING_TNT.damage(1.0), true);
        Vfx.send(level, VfxType.SHAKE, pos, 4.0F, Vfx.LAVA, 10);
        for (int i = 0; i < 4; i++) {
            Vec3 way = Vec3.directionFromRotation(0.0F, this.getYRot() + 45.0F + i * 90.0F);
            Vec3 motion = way.scale(0.2).add(0.0, 0.55, 0.0);
            CreeperBomb bomb = new CreeperBomb(mob, CreeperBomb.CLUSTER, pos, motion, null);
            level.addFreshEntity(bomb);
            // Sube y baja: 22 ticks hasta la misma altura
            Vec3 landing = pos.add(way.scale(0.2 * 23.0));
            double ground = ZombieCombat.ground(level, landing.x, landing.y, landing.z, 2, 6);
            Vfx.send(level, VfxType.MARK, new Vec3(landing.x, Double.isNaN(ground) ? this.getY() : ground, landing.z), Vec3.ZERO,
                    2.8F, Vfx.REDSTONE, 24, bomb);
        }
    }

    @Override
    protected void clientTick() {
        this.rolledOld = this.rolled;
        if (this.state() == HIDDEN) return;
        double x = this.getX() - this.xo;
        double z = this.getZ() - this.zo;
        this.rolled += (float) Math.sqrt(x * x + z * z);
    }
}
