package com.mutantrework.mixin;

import net.minecraft.world.phys.AABB;
import com.mutantrework.stage.Staged;
import com.mutantrework.stage.Stage;
import com.mutantrework.stage.OldGoals;
import com.mutantrework.ReworkConfig;
import com.mutantrework.creeper.CreeperAction;
import com.mutantrework.creeper.CreeperAttackGoal;
import com.mutantrework.creeper.CreeperBrain;
import com.mutantrework.creeper.CreeperChaseGoal;
import com.mutantrework.creeper.CreeperDeath;
import com.mutantrework.creeper.ReworkedCreeper;
import fuzs.mutantmonsters.world.entity.ai.goal.MutantMeleeAttackGoal;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Fases, placas y ataques nuevos del creeper mutante. La logica esta en el paquete creeper. */
@Mixin(MutantCreeper.class)
abstract class MutantCreeperMixin extends Monster implements ReworkedCreeper, Staged {
    @Unique
    private static final EntityDataAccessor<Integer> mutantrework$TRAITS =
            SynchedEntityData.defineId(MutantCreeper.class, EntityDataSerializers.INT);
    /** Numero de orden y accion: repetir la misma accion tambien se nota. */
    @Unique
    private static final EntityDataAccessor<Integer> mutantrework$ACTION =
            SynchedEntityData.defineId(MutantCreeper.class, EntityDataSerializers.INT);
    /** Dos bits para la fase, dos por cada placa, uno si le falta la cabeza y tres para los escudos que lo rodean. */
    @Unique
    private static final EntityDataAccessor<Integer> mutantrework$BODY =
            SynchedEntityData.defineId(MutantCreeper.class, EntityDataSerializers.INT);

    // Sin inicializador: se asigna en registerGoals, que corre antes que los inicializadores
    @Unique
    @Nullable
    private CreeperBrain mutantrework$brain;
    @Unique
    @Nullable
    private OldGoals mutantrework$old;
    @Unique
    private int mutantrework$actionTick;
    @Unique
    private int mutantrework$actionSeen;
    /** Hora del mundo en que empezo la accion. Solo en el cliente. */
    @Unique
    private long mutantrework$actionStart;

    private MutantCreeperMixin(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Inject(method = "registerGoals", at = @At("TAIL"))
    private void mutantrework$replaceAttacks(CallbackInfo ci) {
        if (!ReworkConfig.CREEPER_REWORK.get()) return;
        MutantCreeper self = (MutantCreeper) (Object) this;
        this.mutantrework$brain = new CreeperBrain(self);
        this.mutantrework$setPhase(1);
        this.mutantrework$old = new OldGoals(this.goalSelector, MutantCreeperMixin::mutantrework$isOldAttack);
        this.goalSelector.addGoal(0, new CreeperAttackGoal(self, this.mutantrework$brain));
        this.goalSelector.addGoal(2, new CreeperChaseGoal(self, this.mutantrework$brain));
    }

    /** JumpAttackGoal, SpawnMinionsGoal y ChargeAttackGoal son clases internas suyas. */
    @Unique
    private static boolean mutantrework$isOldAttack(Goal goal) {
        return goal instanceof MutantMeleeAttackGoal || goal.getClass().getEnclosingClass() == MutantCreeper.class;
    }

    @Inject(method = "defineSynchedData", at = @At("TAIL"))
    private void mutantrework$defineData(SynchedEntityData.Builder builder, CallbackInfo ci) {
        builder.define(mutantrework$TRAITS, Stage.NETHER.ordinal());
        builder.define(mutantrework$ACTION, 0);
        builder.define(mutantrework$BODY, 0);
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void mutantrework$count(CallbackInfo ci) {
        this.mutantrework$actionTick++;
        int action = this.entityData.get(mutantrework$ACTION);
        if (action != this.mutantrework$actionSeen) {
            this.mutantrework$actionSeen = action;
            this.mutantrework$actionTick = 0;
        }
        // EntityCulling no actualiza lo que no se ve: al volver a verse hay que ponerse al dia
        if (!this.level().isClientSide()) return;
        int real = (int) Math.min(this.level().getGameTime() - this.mutantrework$actionStart, 1000000L);
        if (Math.abs(real - this.mutantrework$actionTick) > 3) this.mutantrework$actionTick = Math.max(real, 0);
    }

    // El original no lo sobrescribe: se anade entero, no hay donde inyectar
    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (mutantrework$ACTION.equals(key) && this.level().isClientSide()) this.mutantrework$actionStart = this.level().getGameTime();
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void mutantrework$think(CallbackInfo ci) {
        if (this.mutantrework$brain != null && this.isAlive() && !this.level().isClientSide()) this.mutantrework$brain.think();
    }

    @Inject(method = "doHurtTarget", at = @At("HEAD"), cancellable = true)
    private void mutantrework$noOldAttack(Entity target, CallbackInfoReturnable<Boolean> cir) {
        if (this.mutantrework$brain != null && !Stage.isStart(this)) cir.setReturnValue(true);
    }

    @Inject(method = "die", at = @At("HEAD"))
    private void mutantrework$onDie(DamageSource source, CallbackInfo ci) {
        if (this.mutantrework$brain == null || this.level().isClientSide()) return;
        this.mutantrework$setAction(CreeperAction.NONE);
        this.mutantrework$setHeadless(false);
        this.mutantrework$setShields(0);
        for (int i = 0; i < 4; i++) this.mutantrework$setPlate(i, 0);
        if (!Stage.isStart(this)) this.mutantrework$setPhase(3);
    }

    @Inject(method = "tickDeath", at = @At("HEAD"), cancellable = true)
    private void mutantrework$death(CallbackInfo ci) {
        if (this.mutantrework$phase() == 0) return;
        MutantCreeper self = (MutantCreeper) (Object) this;
        if (this.deathTime >= CreeperDeath.TICKS - 1) {
            CreeperDeath.finish(self);
            return;
        }
        this.deathTime++;
        CreeperDeath.tick(self);
        ci.cancel();
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void mutantrework$save(CompoundTag tag, CallbackInfo ci) {
        if (this.mutantrework$brain != null) this.mutantrework$brain.save(tag);
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void mutantrework$load(CompoundTag tag, CallbackInfo ci) {
        if (this.mutantrework$brain != null) this.mutantrework$brain.load(tag);
    }

    @Override
    public int mutantrework$phase() {
        return this.entityData.get(mutantrework$BODY) & 3;
    }

    @Override
    public void mutantrework$setPhase(int phase) {
        this.entityData.set(mutantrework$BODY, this.entityData.get(mutantrework$BODY) & ~3 | phase);
    }

    @Override
    public int mutantrework$plate(int side) {
        return this.entityData.get(mutantrework$BODY) >> 2 + side * 2 & 3;
    }

    @Override
    public void mutantrework$setPlate(int side, int stage) {
        int shift = 2 + side * 2;
        this.entityData.set(mutantrework$BODY, this.entityData.get(mutantrework$BODY) & ~(3 << shift) | stage << shift);
    }

    @Override
    public boolean mutantrework$isHeadless() {
        return (this.entityData.get(mutantrework$BODY) & 1 << 10) != 0;
    }

    @Override
    public void mutantrework$setHeadless(boolean headless) {
        int body = this.entityData.get(mutantrework$BODY);
        this.entityData.set(mutantrework$BODY, headless ? body | 1 << 10 : body & ~(1 << 10));
    }

    @Override
    public int mutantrework$shields() {
        return this.entityData.get(mutantrework$BODY) >> 11 & 7;
    }

    @Override
    public void mutantrework$setShields(int count) {
        this.entityData.set(mutantrework$BODY, this.entityData.get(mutantrework$BODY) & ~(7 << 11) | count << 11);
    }

    /** Los escudos giran por fuera de su caja. */
    @Override
    public AABB getBoundingBoxForCulling() {
        AABB box = super.getBoundingBoxForCulling();
        return this.mutantrework$shields() > 0 ? box.inflate(1.8, 0.3, 1.8) : box;
    }

    @Override
    public CreeperAction mutantrework$action() {
        return CreeperAction.byId(this.entityData.get(mutantrework$ACTION) & 255);
    }

    @Override
    public void mutantrework$setAction(CreeperAction action) {
        int serial = (this.entityData.get(mutantrework$ACTION) >> 8) + 1 & 0xFFFF;
        this.mutantrework$actionSeen = serial << 8 | action.ordinal();
        this.mutantrework$actionTick = 0;
        this.entityData.set(mutantrework$ACTION, this.mutantrework$actionSeen);
    }

    @Override
    public int mutantrework$actionTick() {
        return this.mutantrework$actionTick;
    }

    @Override
    @Nullable
    public CreeperBrain mutantrework$brain() {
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

    /** Al principio es solo un soldado: ataques del original, TNT pegajosa y silo. */
    @Override
    public void mutantrework$applyStage() {
        if (this.mutantrework$brain == null || !Stage.isStart(this) || this.mutantrework$old == null) return;
        this.goalSelector.removeAllGoals(goal -> goal instanceof CreeperChaseGoal);
        this.mutantrework$old.restore();
    }
}
