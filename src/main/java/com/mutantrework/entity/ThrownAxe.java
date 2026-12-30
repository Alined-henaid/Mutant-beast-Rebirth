package com.mutantrework.entity;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import com.mutantrework.zombie.ReworkedZombie;
import com.mutantrework.skeleton.SkeletonCombat;
import com.mutantrework.skeleton.Hover;
import com.mutantrework.skeleton.SkeletonBrain;
import com.mutantrework.vfx.Trailed;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.EntityDataAccessor;
import com.mutantrework.stage.Stage;
import com.mutantrework.ReworkConfig;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.Gear;
import com.mutantrework.zombie.ZombieBrain;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Hacha en vuelo. Siempre vuelve a la mano: en curva como un bumeran, o directa tras golpear en el combo. */
public class ThrownAxe extends Projectile implements Trailed {
    private static final EntityDataAccessor<Byte> LOOK = SynchedEntityData.defineId(ThrownAxe.class, EntityDataSerializers.BYTE);
    /** Sigue un vuelo de bumeran y deja copias. */
    private static final EntityDataAccessor<Boolean> ECHOES = SynchedEntityData.defineId(ThrownAxe.class, EntityDataSerializers.BOOLEAN);
    /** Copias que la siguen, y ticks entre una y otra. */
    public static final int COPIES = 4;
    public static final int GAP = 2;
    private static final double COPY_SHARE = 0.25;
    /** Copias que pueden herir a la misma victima en cada trayecto. */
    private static final int COPY_HITS = 2;
    private static final int MAX_AGE = 60;
    private static final int MAX_GLIDE = 160;
    private static final double GLIDE_SPEED = 1.5;

    /** Solo servidor. */
    @Nullable
    private LivingEntity prey;
    private boolean returning;
    /** Vuelo de bumeran: atraviesa los bloques, golpea a la ida y a la vuelta y acaba con {@code catcher} o con su dueno. */
    private boolean gliding;
    @Nullable
    private MutantSkeleton catcher;
    /** De donde sale el dano del bumeran. */
    private ReworkConfig.Attack attack = ReworkConfig.AXE_PASS;
    private final Set<Integer> struck = new HashSet<>();
    /** Por victima, un bit por cada copia que ya le dio en este trayecto. */
    private final Map<Integer, Integer> echoed = new HashMap<>();
    /** Tick en que dio la vuelta. */
    private int turned;
    /** Donde estuvo en los ultimos ticks, en ambos lados. El indice 0 es ahora. */
    private final Vec3[] past = new Vec3[COPIES * GAP + 2];

    public ThrownAxe(EntityType<? extends ThrownAxe> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public ThrownAxe(MutantZombie owner, Vec3 pos, Vec3 motion, @Nullable LivingEntity prey) {
        this(ModEntities.THROWN_AXE.get(), owner.level());
        this.setOwner(owner);
        this.entityData.set(LOOK, (byte) Gear.look(owner));
        this.setPos(pos);
        this.setDeltaMovement(motion);
        this.setYRot((float) (Mth.atan2(motion.x, motion.z) * Mth.RAD_TO_DEG));
        this.prey = prey;
    }

    public ThrownAxe boomerang(LivingEntity prey, @Nullable MutantSkeleton catcher) {
        return this.boomerang(prey, catcher, ReworkConfig.AXE_PASS);
    }

    public ThrownAxe boomerang(LivingEntity prey, @Nullable MutantSkeleton catcher, ReworkConfig.Attack attack) {
        this.attack = attack;
        this.gliding = true;
        // Solo la del Hulkbuster: es cosa de su nucleo
        this.entityData.set(ECHOES, this.look() == Gear.ROBOT && ReworkConfig.ZOMBIE_AXE_ECHOES.get());
        this.prey = prey;
        this.catcher = catcher;
        this.setDeltaMovement(SkeletonCombat.aim(this.position(), prey.getBoundingBox().getCenter(), this).scale(GLIDE_SPEED));
        return this;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(LOOK, (byte) 1);
        builder.define(ECHOES, false);
    }

    /** Aspecto, como en {@link Gear#look}. */
    public int look() {
        return this.entityData.get(LOOK);
    }

    @Override
    public float trailWidth() {
        return 1.2F;
    }

    @Override
    public int trailColor() {
        return this.look() == Gear.ROBOT ? Vfx.CREEPER_CHARGED : this.look() == Stage.END.ordinal() ? Vfx.PURPLE_FIRE : Vfx.LAVA;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.entityData.get(ECHOES)) {
            System.arraycopy(this.past, 0, this.past, 1, this.past.length - 1);
            this.past[0] = this.position();
        }
        if (this.level() instanceof ServerLevel level) {
            if (!(this.getOwner() instanceof MutantZombie mob) || !mob.isAlive()) {
                this.discard();
                return;
            }
            if (this.tickCount % 4 == 1) this.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.5F, 0.5F);
            if (this.gliding) {
                if (this.glide(level, mob)) return;
            } else if (this.returning) {
                if (this.flyBack(mob)) return;
            } else if (this.prey != null) {
                this.chase(level, mob, this.prey);
            } else {
                this.returning = true;
            }
        }
        this.setPos(this.position().add(this.getDeltaMovement()));
    }

    /** Donde va la copia {@code index}, de 1 a {@link #COPIES}. Nulo si aun no ha salido. */
    @Nullable
    public Vec3 echo(int index, float partialTick) {
        // Al dibujar, la posicion actual ya es la del final del tick: la guardada va uno por detras
        Vec3 to = this.past[index * GAP - 1];
        Vec3 from = this.past[index * GAP];
        return from == null || !this.entityData.get(ECHOES) ? null : from.lerp(to, partialTick);
    }

    /** Las copias hieren al pasar, con menos fuerza cada una que el hacha. */
    private void strikeEchoes(ServerLevel level, MutantZombie mob) {
        if (this.echo(1, 1.0F) == null) return;
        // La vuelta cuenta aparte, pero solo cuando la ultima copia ya ha terminado la ida
        if (this.turned > 0 && this.tickCount == this.turned + COPIES * GAP) this.echoed.clear();
        AABB area = null;
        AABB[] boxes = new AABB[COPIES];
        for (int i = 0; i < COPIES; i++) {
            Vec3 from = this.echo(i + 1, 0.0F);
            if (from == null) break;
            Vec3 way = this.echo(i + 1, 1.0F).subtract(from);
            boxes[i] = this.getBoundingBox().move(from.subtract(this.position())).expandTowards(way).inflate(0.3);
            area = area == null ? boxes[i] : area.minmax(boxes[i]);
        }
        if (area == null) return;
        for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, area, other -> ZombieCombat.canHarm(this.getOwner(), other))) {
            for (int i = 0; i < COPIES && boxes[i] != null; i++) {
                int hits = this.echoed.getOrDefault(living.getId(), 0);
                if (Integer.bitCount(hits) >= COPY_HITS) break;
                if ((hits & 1 << i) != 0 || !boxes[i].intersects(living.getBoundingBox())) continue;
                this.echoed.put(living.getId(), hits | 1 << i);
                // Llegan pegadas al hacha: sin esto las taparia la invulnerabilidad de su golpe
                int safe = living.invulnerableTime;
                living.invulnerableTime = 0;
                ZombieCombat.hit(mob, this, living, this.attack.damage(COPY_SHARE), Vec3.ZERO);
                living.invulnerableTime = Math.max(safe, living.invulnerableTime);
                break;
            }
        }
    }

    /** @return si ya la atrapo alguien */
    private boolean glide(ServerLevel level, MutantZombie mob) {
        Vec3 motion = this.getDeltaMovement();
        for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().expandTowards(motion).inflate(0.5), other -> ZombieCombat.canHarm(this.getOwner(), other))) {
            if (!this.struck.add(living.getId())) continue;
            Vec3 push = ZombieCombat.flat(Vec3.ZERO, motion, mob).scale(0.8).add(0.0, 0.3, 0.0);
            // El hachazo de enojo es el mas fuerte: de vuelta pega la mitad
            double share = this.returning && this.attack == ReworkConfig.AXE_THROW ? 0.5 : 1.0;
            if (ZombieCombat.hit(mob, this, living, this.attack.damage(share), push)) living.igniteForSeconds(3.0F);
            Vfx.send(level, VfxType.FORGE, living.getBoundingBox().getCenter(), 1.6F, ZombieCombat.fire(mob), 1);
            this.playSound(SoundEvents.PLAYER_ATTACK_CRIT, 2.0F, 0.6F);
        }
        this.strikeEchoes(level, mob);
        Vec3 dir = SkeletonCombat.aim(Vec3.ZERO, motion, mob);
        if (!this.returning) {
            Vec3 way = this.prey == null ? Vec3.ZERO : this.prey.getBoundingBox().getCenter().subtract(this.position());
            // Corrige poco el rumbo: un paso a un lado la esquiva
            if (way.lengthSqr() > 9.0 && way.dot(dir) > 0.0) dir = SkeletonCombat.aim(Vec3.ZERO, dir.add(way.normalize().scale(0.12)), mob);
            this.setDeltaMovement(dir.scale(GLIDE_SPEED));
            if (way.dot(dir) < -4.0 * GLIDE_SPEED || this.prey == null || !this.prey.isAlive() || this.tickCount > MAX_GLIDE / 3) {
                this.returning = true;
                this.struck.clear();
                this.turned = this.tickCount;
            }
            return false;
        }
        MutantSkeleton skeleton = this.catcher != null && this.catcher.isAlive() ? this.catcher : null;
        LivingEntity hand = skeleton == null ? mob : skeleton;
        Vec3 way = hand.position().add(0.0, Hover.lift(hand) + hand.getBbHeight() * 0.65, 0.0).subtract(this.position());
        double distance = way.length();
        if (distance < 2.4 || this.tickCount > MAX_GLIDE) {
            if (skeleton == null || distance > 6.0 || !SkeletonBrain.takeAxe(skeleton, mob)) this.giveBack(mob);
            else this.discard();
            return true;
        }
        // Media vuelta en curva y luego directa a la mano
        double turn = distance < 7.0 ? 0.6 : 0.2;
        this.setDeltaMovement(motion.scale(1.0 - turn).add(way.scale(Math.min(distance, 1.8) / distance * turn)));
        return false;
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        return target != this.getOwner() && ZombieCombat.canHarm(this.getOwner(), target);
    }

    private void chase(ServerLevel level, MutantZombie mob, LivingEntity prey) {
        Vec3 way = prey.getBoundingBox().getCenter().subtract(this.position());
        double distance = way.length();
        if (!prey.isAlive() || prey.isRemoved() || this.tickCount > MAX_AGE / 2) {
            this.returning = true;
        } else if (distance < 1.7) {
            this.returning = true;
            prey.invulnerableTime = 0;
            ZombieCombat.hit(mob, this, prey, ReworkConfig.COMBO.damage(0.5), new Vec3(0.0, 0.62, 0.0));
            prey.fallDistance = 0.0F;
            Vfx.send(level, VfxType.FORGE, prey.getBoundingBox().getCenter(), 2.0F, ZombieCombat.fire(mob), 1);
            this.playSound(SoundEvents.PLAYER_ATTACK_CRIT, 2.0F, 0.6F);
        } else {
            this.setDeltaMovement(way.scale(Math.min(distance, 1.9) / distance));
        }
    }

    /** @return si ya llego a la mano y desaparecio */
    private boolean flyBack(MutantZombie mob) {
        Vec3 way = mob.position().add(0.0, mob.getBbHeight() * 0.7, 0.0).subtract(this.position());
        double distance = way.length();
        if (distance < 2.4 || this.tickCount > MAX_AGE) {
            this.giveBack(mob);
            return true;
        }
        this.setDeltaMovement(way.scale(Math.min(distance, 2.0) / distance));
        return false;
    }

    /** Devuelve el hacha a la mano ya mismo. */
    public void giveBack(MutantZombie mob) {
        if (this.isRemoved()) return;
        ZombieBrain.setGear(mob, Gear.AXE, true);
        ZombieBrain brain = ReworkedZombie.of(mob).mutantrework$brain();
        if (brain != null) brain.endLoan();
        mob.playSound(SoundEvents.TRIDENT_RETURN, 2.0F, 0.6F);
        this.discard();
    }

    /** Con las copias dentro. */
    @Override
    public AABB getBoundingBoxForCulling() {
        AABB box = this.getBoundingBox().inflate(1.0);
        for (Vec3 pos : this.past) if (pos != null) box = box.minmax(new AABB(pos, pos).inflate(1.6));
        return box;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 128.0 * 128.0;
    }
}
