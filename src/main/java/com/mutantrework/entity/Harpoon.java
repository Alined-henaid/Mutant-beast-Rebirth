package com.mutantrework.entity;

import org.jetbrains.annotations.Nullable;
import com.mutantrework.ReworkConfig;
import com.mutantrework.skeleton.SkeletonCombat;
import com.mutantrework.skeleton.Hover;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Arpon con cable. Si el objetivo se cubre, le arranca el escudo y lo deja a los pies del esqueleto. */
public class Harpoon extends Projectile {
    private static final int REACH_TICKS = 14;
    private static final EntityDataAccessor<ItemStack> SHIELD = SynchedEntityData.defineId(Harpoon.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Boolean> LANDED = SynchedEntityData.defineId(Harpoon.class, EntityDataSerializers.BOOLEAN);

    /** Buscando a un mensajero, en bloques por tick: ida y vuelta caben en la animacion. */
    public static final double FETCH_SPEED = 3.2;
    /** Mensajero al que va a buscar, en vez de a un escudo. Solo en el servidor. */
    @Nullable
    private Courier courier;
    private boolean returning;
    private int landedTicks;

    public Harpoon(EntityType<? extends Harpoon> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public Harpoon(MutantSkeleton owner, Vec3 pos, Vec3 motion) {
        this(ModEntities.HARPOON.get(), owner.level());
        this.setOwner(owner);
        this.setPos(pos);
        this.setDeltaMovement(motion);
        this.setYRot((float) (Mth.atan2(motion.x, motion.z) * Mth.RAD_TO_DEG));
        this.setXRot((float) (Mth.atan2(motion.y, motion.horizontalDistance()) * Mth.RAD_TO_DEG));
    }

    public Harpoon fetching(Courier courier) {
        this.courier = courier;
        return this;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(SHIELD, ItemStack.EMPTY);
        builder.define(LANDED, false);
    }

    public ItemStack shield() {
        return this.entityData.get(SHIELD);
    }

    /** El escudo ya esta en el suelo junto a sus pies. */
    public boolean hasLanded() {
        return this.entityData.get(LANDED);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level() instanceof ServerLevel level) {
            if (!(this.getOwner() instanceof MutantSkeleton mob) || !mob.isAlive()) {
                this.letGo();
                return;
            }
            if (this.courier != null) {
                if (this.fetch(level, mob, this.courier)) return;
                this.setPos(this.position().add(this.getDeltaMovement()));
                if (this.returning) this.courier.drag(this.position());
                return;
            }
            if (this.hasLanded()) {
                if (++this.landedTicks > 40) this.letGo();
                return;
            }
            if (this.returning) {
                if (this.flyBack(mob)) return;
            } else {
                HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
                if (hit instanceof EntityHitResult entityHit && entityHit.getEntity() instanceof LivingEntity living) {
                    this.catchShield(level, mob, living);
                    return;
                }
                if (hit.getType() != HitResult.Type.MISS || this.tickCount > REACH_TICKS) {
                    this.returning = true;
                    this.playSound(SoundEvents.CHAIN_PLACE, 1.2F, 0.7F);
                    return;
                }
            }
        } else if (this.hasLanded()) {
            return;
        }
        this.setPos(this.position().add(this.getDeltaMovement()));
    }

    /** Va derecho al mensajero y lo trae a rastras. @return si termino */
    private boolean fetch(ServerLevel level, MutantSkeleton mob, Courier parcel) {
        if (!parcel.isAlive()) {
            // Lo mataron por el camino: se pierde la pieza
            this.discard();
            return true;
        }
        Vec3 way = (this.returning ? mob.position().add(0.0, 1.6, 0.0) : parcel.getBoundingBox().getCenter()).subtract(this.position());
        double distance = way.length();
        if (this.returning && (distance < 2.0 || this.tickCount > 80)) {
            parcel.deliver(level, mob);
            this.discard();
            return true;
        }
        if (!this.returning && distance < FETCH_SPEED) {
            this.returning = true;
            this.setPos(parcel.getBoundingBox().getCenter());
            this.setDeltaMovement(Vec3.ZERO);
            this.playSound(SoundEvents.TRIDENT_HIT, 1.5F, 0.7F);
            this.playSound(SoundEvents.CHAIN_PLACE, 1.5F, 0.6F);
            Vfx.send(level, VfxType.FORGE, this.position(), 1.0F, Vfx.HUNTER, 1);
            return false;
        }
        if (!this.returning && this.tickCount > 40) {
            this.discard();
            return true;
        }
        if (distance > 1.0E-4) this.setDeltaMovement(way.scale(Math.min(distance, FETCH_SPEED) / distance));
        return false;
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        return target != this.getOwner() && SkeletonCombat.canHarm(this.getOwner(), target);
    }

    private void catchShield(ServerLevel level, MutantSkeleton mob, LivingEntity living) {
        this.returning = true;
        this.setPos(living.getBoundingBox().getCenter());
        // Vale cualquier objeto con el que se este cubriendo, tambien de otros mods. Cuenta de donde viene el tirador:
        // el arpon ya esta encima del objetivo
        if (living.isBlocking() && living.isDamageSourceBlocked(mob.damageSources().mobAttack(mob))) {
            ItemStack stack = living.getUseItem();
            this.entityData.set(SHIELD, stack.split(1));
            living.stopUsingItem();
            this.playSound(SoundEvents.SHIELD_BLOCK, 1.5F, 0.6F);
            this.playSound(SoundEvents.TRIDENT_HIT, 1.5F, 0.7F);
            Vfx.send(level, VfxType.FORGE, this.position(), 1.2F, Vfx.HUNTER, 1);
        } else {
            Vec3 pull = ZombieCombat.flat(living.position(), mob.position(), mob).scale(0.6).add(0.0, 0.2, 0.0);
            SkeletonCombat.hit(mob, this, living, ReworkConfig.HARPOON.damage(1.0), pull);
        }
    }

    /** @return si termino el viaje */
    private boolean flyBack(MutantSkeleton mob) {
        boolean loaded = !this.shield().isEmpty();
        Vec3 feet = mob.position().add(ZombieCombat.facing(mob).scale(1.3));
        Vec3 goal = loaded ? feet : mob.position().add(0.0, 2.6 + Hover.lift(mob), 0.0);
        Vec3 way = goal.subtract(this.position());
        double distance = way.length();
        if (distance < 1.2 || this.tickCount > 80) {
            if (!loaded) {
                this.discard();
                return true;
            }
            double ground = ZombieCombat.ground(this.level(), feet.x, feet.y, feet.z, 1, 3);
            this.setPos(feet.x, Double.isNaN(ground) ? feet.y : ground, feet.z);
            this.setDeltaMovement(Vec3.ZERO);
            this.entityData.set(LANDED, true);
            this.playSound(SoundEvents.SHIELD_BLOCK, 1.0F, 0.5F);
            return true;
        }
        this.setDeltaMovement(way.scale(Math.min(distance, 1.5) / distance));
        return false;
    }

    /** El pisoton. Rompe el escudo para siempre, o solo lo suelta si asi se configuro. */
    public void crush(ServerLevel level) {
        ItemStack stack = this.shield();
        if (!ReworkConfig.SKELETON_BREAK_SHIELD.get()) {
            this.letGo();
            return;
        }
        if (!stack.isEmpty()) {
            level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, stack.copy()), this.getX(), this.getY() + 0.3, this.getZ(), 45, 0.3, 0.2, 0.3, 0.18);
            this.playSound(SoundEvents.SHIELD_BREAK, 2.0F, 0.7F);
            this.playSound(SoundEvents.ITEM_BREAK, 2.0F, 0.6F);
        }
        this.entityData.set(SHIELD, ItemStack.EMPTY);
        this.discard();
    }

    /** Desaparece devolviendo el escudo al suelo. */
    public void letGo() {
        if (this.isRemoved()) return;
        if (!this.shield().isEmpty()) this.spawnAtLocation(this.shield().copy());
        this.entityData.set(SHIELD, ItemStack.EMPTY);
        this.discard();
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        Entity owner = this.getOwner();
        return owner == null ? super.getBoundingBoxForCulling() : super.getBoundingBoxForCulling().minmax(owner.getBoundingBox());
    }
}
