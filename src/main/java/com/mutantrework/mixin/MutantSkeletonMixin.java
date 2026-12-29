package com.mutantrework.mixin;

import com.mutantrework.skeleton.Hover;
import com.mutantrework.skeleton.HoverPart;
import com.mutantrework.stage.Staged;
import com.mutantrework.stage.Stage;
import com.mutantrework.stage.OldGoals;
import com.mutantrework.ReworkConfig;
import com.mutantrework.skeleton.DashGoal;
import com.mutantrework.skeleton.HunterMoveGoal;
import com.mutantrework.skeleton.PatrolGoal;
import com.mutantrework.skeleton.PlaceTrapGoal;
import com.mutantrework.skeleton.ReworkedSkeleton;
import com.mutantrework.skeleton.SkeletonAnimations;
import com.mutantrework.skeleton.SkeletonAttackGoal;
import com.mutantrework.skeleton.SkeletonBrain;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import fuzs.mutantmonsters.world.entity.EntityAnimation;
import fuzs.mutantmonsters.world.entity.ai.goal.AnimationGoal;
import fuzs.mutantmonsters.world.entity.ai.goal.MutantMeleeAttackGoal;
import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Animaciones y ataques nuevos del esqueleto mutante. La logica esta en el paquete skeleton. */
@Mixin(MutantSkeleton.class)
abstract class MutantSkeletonMixin extends Monster implements ReworkedSkeleton, Staged {
    @Unique
    private static final EntityDataAccessor<Integer> mutantrework$TRAITS =
            SynchedEntityData.defineId(MutantSkeleton.class, EntityDataSerializers.INT);
    @Unique
    private static final EntityDataAccessor<Byte> mutantrework$FLAGS =
            SynchedEntityData.defineId(MutantSkeleton.class, EntityDataSerializers.BYTE);
    /** Cuenta los proyectiles desviados: cada cambio es un gesto. */
    @Unique
    private static final EntityDataAccessor<Integer> mutantrework$PARRIES =
            SynchedEntityData.defineId(MutantSkeleton.class, EntityDataSerializers.INT);

    /** Altura a la que quiere flotar con las botas. */
    @Unique
    private static final EntityDataAccessor<Float> mutantrework$HOVER =
            SynchedEntityData.defineId(MutantSkeleton.class, EntityDataSerializers.FLOAT);

    // Sin inicializador: se asigna en registerGoals, que corre antes que los inicializadores
    @Unique
    @Nullable
    private SkeletonBrain mutantrework$brain;
    @Unique
    @Nullable
    private OldGoals mutantrework$old;
    @Unique
    private int mutantrework$parrySeen;
    @Unique
    private int mutantrework$parryTicks;

    @Unique
    private float mutantrework$camo;
    @Unique
    private float mutantrework$camoOld;
    @Unique
    private boolean mutantrework$ghost;
    @Unique
    private float mutantrework$lift;
    @Unique
    private float mutantrework$liftOld;
    /** Hasta donde puede subir aqui. */
    @Unique
    private float mutantrework$room;
    /** Durante su propio tick. */
    @Unique
    private boolean mutantrework$grounded;
    @Unique
    @Nullable
    private HoverPart mutantrework$part;

    private MutantSkeletonMixin(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Inject(method = "registerGoals", at = @At("TAIL"))
    private void mutantrework$replaceAttacks(CallbackInfo ci) {
        if (!ReworkConfig.SKELETON_REWORK.get()) return;
        MutantSkeleton self = (MutantSkeleton) (Object) this;
        this.mutantrework$brain = new SkeletonBrain(self);
        this.mutantrework$setFlag(ReworkedSkeleton.REWORKED, true);
        this.mutantrework$old = new OldGoals(this.goalSelector,
                goal -> goal instanceof AnimationGoal<?> || goal instanceof MutantMeleeAttackGoal);
        this.goalSelector.addGoal(0, new SkeletonAttackGoal(self, this.mutantrework$brain));
        this.goalSelector.addGoal(0, new DashGoal(self, this.mutantrework$brain));
        this.goalSelector.addGoal(0, new PlaceTrapGoal(self, this.mutantrework$brain));
        this.goalSelector.addGoal(1, new HunterMoveGoal(self, this.mutantrework$brain));
        this.goalSelector.addGoal(3, new PatrolGoal(self, this.mutantrework$brain));
    }

    @ModifyReturnValue(method = "getAnimations", at = @At("RETURN"))
    private EntityAnimation[] mutantrework$addAnimations(EntityAnimation[] original) {
        return SkeletonAnimations.extend(original);
    }

    @Inject(method = "doHurtTarget", at = @At("HEAD"), cancellable = true)
    private void mutantrework$noOldAttack(Entity target, CallbackInfoReturnable<Boolean> cir) {
        if (this.mutantrework$brain != null && !Stage.isStart(this)) cir.setReturnValue(true);
    }

    @Inject(method = "aiStep", at = @At("TAIL"))
    private void mutantrework$think(CallbackInfo ci) {
        if (!this.level().isClientSide()) {
            if (this.mutantrework$brain != null && this.isAlive()) this.mutantrework$brain.think();
            return;
        }
        if (this.mutantrework$parryTicks > 0) this.mutantrework$parryTicks--;
        this.mutantrework$tickCamo();
        int parries = this.entityData.get(mutantrework$PARRIES);
        if (parries != this.mutantrework$parrySeen) {
            // Al aparecer ya puede llevar varios: esos no se muestran
            if (this.tickCount > 5) this.mutantrework$parryTicks = 8;
            this.mutantrework$parrySeen = parries;
        }
    }

    @Unique
    private void mutantrework$tickCamo() {
        this.mutantrework$camoOld = this.mutantrework$camo;
        boolean cloaked = this.mutantrework$flag(ReworkedSkeleton.CLOAKED);
        int ticks = !cloaked ? SkeletonAnimations.REVEAL_TICKS
                : ((MutantSkeleton) (Object) this).getAnimation() == SkeletonAnimations.VANISH ? SkeletonAnimations.CAMO_TICKS
                : SkeletonAnimations.CAMO_QUICK_TICKS;
        this.mutantrework$camo = Mth.clamp(this.mutantrework$camo + (cloaked ? 1.0F : -1.0F) / ticks, 0.0F, 1.0F);
        // Llega ya camuflado
        if (cloaked && this.tickCount < 3) this.mutantrework$camo = this.mutantrework$camoOld = 1.0F;
        // EntityCulling se salta ticks de lo que no se ve: si ya es invisible, el camuflaje esta completo
        if (cloaked && super.isInvisible()) this.mutantrework$camo = 1.0F;
    }

    /** Su tick va con la caja en el suelo: choca, anda, nada y busca sitio como sin botas. Fuera de el, la caja esta donde se le ve. */
    @Override
    public void tick() {
        this.mutantrework$grounded = true;
        this.setBoundingBox(this.makeBoundingBox());
        super.tick();
        this.mutantrework$tickLift();
        this.mutantrework$grounded = false;
        this.setBoundingBox(this.makeBoundingBox());
        if (this.mutantrework$part != null) this.mutantrework$part.follow();
    }

    /** Sube y baja poco a poco. El servidor decide la altura. */
    @Unique
    private void mutantrework$tickLift() {
        MutantSkeleton self = (MutantSkeleton) (Object) this;
        this.mutantrework$liftOld = this.mutantrework$lift;
        if (!this.level().isClientSide()) {
            float want = this.mutantrework$brain == null || !Hover.isOn(self) ? 0.0F : this.mutantrework$brain.hoverHeight();
            // Bajo un techo no sube, o meteria la cabeza dentro
            if (want <= 0.0F) this.mutantrework$room = 0.0F;
            else if (this.tickCount % 5 == 0) this.mutantrework$room = Hover.fit(self, this.getBoundingBox(), Hover.HIGH);
            this.entityData.set(mutantrework$HOVER, Math.min(want, this.mutantrework$room));
        }
        float want = this.entityData.get(mutantrework$HOVER);
        this.mutantrework$lift = this.tickCount < 3 && this.level().isClientSide() ? want
                : Mth.approach(this.mutantrework$lift, want, want > this.mutantrework$lift ? Hover.RISE : Hover.SINK);
    }

    @Override
    public float mutantrework$lift(float partialTick) {
        return Mth.lerp(partialTick, this.mutantrework$liftOld, this.mutantrework$lift);
    }

    @Override
    protected AABB makeBoundingBox() {
        AABB box = super.makeBoundingBox();
        return this.mutantrework$grounded || this.mutantrework$lift <= 0.0F ? box : box.move(0.0, this.mutantrework$lift, 0.0);
    }

    @Override
    public double getEyeY() {
        return super.getEyeY() + this.mutantrework$lift;
    }

    /** Al pasar rozando algo en alto no se ahoga: enseguida baja. */
    @Override
    public boolean isInWall() {
        return this.mutantrework$lift < 0.3F && super.isInWall();
    }

    /** Se puede pasar por debajo. */
    @Override
    protected void pushEntities() {
        if (this.mutantrework$lift < 1.0F) super.pushEntities();
    }

    @Override
    public boolean isMultipartEntity() {
        return !this.level().isClientSide();
    }

    @Override
    public PartEntity<?>[] getParts() {
        if (this.mutantrework$part == null) this.mutantrework$part = new HoverPart((MutantSkeleton) (Object) this);
        return new PartEntity<?>[]{this.mutantrework$part};
    }

    /** Invisible, ni las llamas de estar ardiendo. */
    @Override
    public boolean displayFireAnimation() {
        return !super.isInvisible() && super.displayFireAnimation();
    }

    @Inject(method = "playStepSound", at = @At("HEAD"), cancellable = true)
    private void mutantrework$noSteps(CallbackInfo ci) {
        if (Hover.isOn((MutantSkeleton) (Object) this)) ci.cancel();
    }

    @Override
    public float mutantrework$camo(float partialTick) {
        if (this.mutantrework$flag(ReworkedSkeleton.CLOAKED) && (this.tickCount < 3 || super.isInvisible())) return 1.0F;
        return Mth.lerp(partialTick, this.mutantrework$camoOld, this.mutantrework$camo);
    }

    @Override
    public void mutantrework$setGhost(boolean ghost) {
        this.mutantrework$ghost = ghost;
    }

    @Override
    public boolean isInvisible() {
        return !this.mutantrework$ghost && super.isInvisible();
    }

    // MutantSkeleton no define estos dos metodos: aqui se sobrescriben los heredados

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(mutantrework$TRAITS, Stage.NETHER.ordinal());
        builder.define(mutantrework$FLAGS, (byte) 0);
        builder.define(mutantrework$PARRIES, 0);
        builder.define(mutantrework$HOVER, 0.0F);
    }

    /** La ballesta y la capa sobresalen de la caja del original. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return super.getBoundingBoxForCulling().inflate(2.5);
    }

    @Override
    public boolean mutantrework$flag(int flag) {
        return (this.entityData.get(mutantrework$FLAGS) & flag) != 0;
    }

    @Override
    public void mutantrework$setFlag(int flag, boolean on) {
        int flags = this.entityData.get(mutantrework$FLAGS);
        this.entityData.set(mutantrework$FLAGS, (byte) (on ? flags | flag : flags & ~flag));
    }

    @Override
    public void mutantrework$parry() {
        this.entityData.set(mutantrework$PARRIES, this.entityData.get(mutantrework$PARRIES) + 1);
    }

    @Override
    public int mutantrework$parryTicks() {
        return this.mutantrework$parryTicks;
    }

    @Override
    @Nullable
    public SkeletonBrain mutantrework$brain() {
        return this.mutantrework$brain;
    }

    @Override
    public int mutantrework$traits() {
        return this.entityData.get(mutantrework$TRAITS);
    }

    @Override
    public void mutantrework$syncTraits(int traits) {
        this.entityData.set(mutantrework$TRAITS, traits);
    }

    /** Al principio pelea como el original, con trampas y alguna flecha pesada. */
    @Override
    public void mutantrework$applyStage() {
        if (this.mutantrework$brain == null || !Stage.isStart(this) || this.mutantrework$old == null) return;
        this.mutantrework$setFlag(ReworkedSkeleton.REWORKED, false);
        this.goalSelector.removeAllGoals(goal -> goal instanceof DashGoal || goal instanceof HunterMoveGoal || goal instanceof PatrolGoal);
        this.mutantrework$old.restore();
    }
}
