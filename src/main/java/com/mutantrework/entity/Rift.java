package com.mutantrework.entity;

import com.mutantrework.ReworkConfig;
import com.mutantrework.enderman.EndermanAction;
import com.mutantrework.enderman.EndermanBrain;
import com.mutantrework.enderman.EndermanCombat;
import com.mutantrework.enderman.ReworkedEnderman;
import com.mutantrework.stage.Stage;
import com.mutantrework.stage.Staged;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import fuzs.mutantmonsters.init.ModEntityTypes;
import fuzs.mutantmonsters.init.ModSoundEvents;
import fuzs.mutantmonsters.world.entity.mutant.MutantEnderman;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Agujero negro que crece al mirarlo. Si se le mira demasiado, o se le golpea, sale el Enderman mutante. */
public class Rift extends Entity {
    /** Altura del centro sobre el suelo. */
    public static final double HEIGHT = 2.2;
    /** Parte de la mirada con la que se abre el ojo. */
    public static final float EYE_AT = 0.4F;
    /** Radio en que apaga los sonidos. */
    public static final double SILENCE = 16.0;
    /** Ticks abierto mientras sale. */
    public static final int OPEN = EndermanAction.EMERGE.duration + 8;
    private static final double SIGHT = 32.0;
    private static final int LIFE = 12000;

    private static final EntityDataAccessor<Integer> GAZE = SynchedEntityData.defineId(Rift.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> NEEDED = SynchedEntityData.defineId(Rift.class, EntityDataSerializers.INT);
    /** Quien lo mira, o -1. */
    private static final EntityDataAccessor<Integer> WATCHER = SynchedEntityData.defineId(Rift.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> OPENED = SynchedEntityData.defineId(Rift.class, EntityDataSerializers.BOOLEAN);

    /** Etapa del Enderman que saldra. Nula: la que toque en ese momento. */
    @Nullable
    private Stage stage;
    private int openTicks;
    // Suavizados, solo cliente
    public float gaze;
    public float gazeO;
    /** Brillo y giro del anillo, de 0 a 1. */
    public float spin;
    public float angle;
    public float angleO;
    /** Ticks desde que se abrio el ojo, y desde que empezo a salir. */
    public int eyeTicks;

    public Rift(EntityType<? extends Rift> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.blocksBuilding = false;
    }

    /** @param ground punto del suelo donde iba a aparecer */
    public Rift(Level level, Vec3 ground) {
        this(ModEntities.RIFT.get(), level);
        this.entityData.set(NEEDED, ReworkConfig.ENDERMAN_GAZE_TICKS.get());
        this.setPos(ground.add(0.0, HEIGHT, 0.0));
    }

    /** De un huevo: sale en esa etapa. */
    public Rift(Level level, Vec3 ground, Stage stage) {
        this(level, ground);
        this.stage = stage;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(GAZE, 0);
        builder.define(NEEDED, 100);
        builder.define(WATCHER, -1);
        builder.define(OPENED, false);
    }

    public boolean isOpen() {
        return this.entityData.get(OPENED);
    }

    public int openTicks() {
        return this.openTicks;
    }

    @Nullable
    public Entity watcher() {
        return this.level().getEntity(this.entityData.get(WATCHER));
    }

    /** Cuanto lo han mirado, de 0 a 1. */
    public float gaze(float partialTick) {
        return Mth.lerp(partialTick, this.gazeO, this.gaze);
    }

    /** Asi se oye aunque apague todo lo demas. */
    @Override
    public SoundSource getSoundSource() {
        return SoundSource.VOICE;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.isOpen()) this.openTicks++;
        if (this.level() instanceof ServerLevel level) {
            this.serverTick(level);
            return;
        }
        float real = Math.min(1.0F, (float) this.entityData.get(GAZE) / this.entityData.get(NEEDED));
        this.gazeO = this.gaze;
        this.gaze = this.tickCount <= 1 ? real : Mth.lerp(0.2F, this.gaze, this.isOpen() ? 1.0F : real);
        this.spin = Mth.lerp(0.08F, this.spin, this.isOpen() || this.entityData.get(WATCHER) >= 0 ? 1.0F : 0.12F);
        this.angleO = this.angle;
        this.angle += 0.02F + 0.16F * this.spin;
        this.eyeTicks = this.gaze > EYE_AT ? this.eyeTicks + 1 : 0;
    }

    private void serverTick(ServerLevel level) {
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            this.discard();
            return;
        }
        if (this.isOpen()) {
            if (this.openTicks == 12) this.playSound(SoundEvents.ENDER_EYE_DEATH, 4.0F, 0.4F);
            if (this.openTicks >= OPEN) this.close(level);
            return;
        }
        if (this.tickCount % 100 == 0 && (this.tickCount > LIFE || !level.hasNearbyAlivePlayer(this.getX(), this.getY(), this.getZ(), 128.0))) {
            this.discard();
            return;
        }
        if (this.tickCount % 2 != 0) return;
        Player watcher = null;
        for (Player player : level.players()) {
            if (!player.isSpectator() && player.distanceToSqr(this) < SIGHT * SIGHT && this.isWatchedBy(player)) {
                watcher = player;
                break;
            }
        }
        this.entityData.set(WATCHER, watcher == null ? -1 : watcher.getId());
        if (watcher == null) return;
        int gaze = this.entityData.get(GAZE) + 2;
        this.entityData.set(GAZE, gaze);
        if (gaze % 20 == 0) this.playSound(SoundEvents.WARDEN_HEARTBEAT, 1.5F, 0.5F + 0.6F * gaze / this.entityData.get(NEEDED));
        if (gaze >= this.entityData.get(NEEDED)) this.release(level, watcher);
    }

    private boolean isWatchedBy(Player player) {
        Vec3 way = this.position().subtract(player.getEyePosition());
        double distance = way.length();
        if (distance < 1.0E-3) return true;
        // El mismo margen que un enderman, mas lo que ocupa el agujero
        double radius = 0.4 + 1.6 * this.entityData.get(GAZE) / this.entityData.get(NEEDED);
        double facing = player.getViewVector(1.0F).dot(way.scale(1.0 / distance));
        return facing > Math.cos(Math.atan2(radius, distance)) - 0.01 && player.hasLineOfSight(this);
    }

    /** Suelta al Enderman mutante contra quien lo provoco. */
    private void release(ServerLevel level, @Nullable LivingEntity guilty) {
        if (this.isOpen()) return;
        MutantEnderman mob = ModEntityTypes.MUTANT_ENDERMAN_ENTITY_TYPE.value().create(level);
        if (mob == null) {
            this.discard();
            return;
        }
        this.entityData.set(OPENED, true);
        float yaw = guilty == null ? this.random.nextFloat() * 360.0F
                : (float) (Mth.atan2(guilty.getZ() - this.getZ(), guilty.getX() - this.getX()) * Mth.RAD_TO_DEG) - 90.0F;
        mob.moveTo(this.getX(), this.getY() - HEIGHT, this.getZ(), yaw, 0.0F);
        mob.yBodyRot = mob.yHeadRot = yaw;
        // Fuera de la pelea no ataca a nadie: solo a quien lo saco
        if (EndermanCombat.canHarm(mob, guilty)) {
            mob.setTarget(guilty);
            mob.setPersistentAngerTarget(guilty.getUUID());
            mob.startPersistentAngerTimer();
        }
        if (this.stage != null) mob.getPersistentData().putInt(Staged.TAG, this.stage.ordinal());
        if (this.hasCustomName()) mob.setCustomName(this.getCustomName());
        level.addFreshEntity(mob);
        EndermanBrain brain = ReworkedEnderman.of(mob).mutantrework$brain();
        if (brain != null) brain.emerge();
        this.playSound(ModSoundEvents.ENTITY_MUTANT_ENDERMAN_STARE_SOUND_EVENT.value(), 4.0F, 0.6F);
        this.playSound(SoundEvents.PORTAL_TRIGGER, 1.0F, 0.6F);
    }

    private void close(ServerLevel level) {
        Vfx.send(level, VfxType.RIFT_CLOSE, this.position(), 6.0F, Vfx.ENDERMAN, 14);
        this.playSound(SoundEvents.BEACON_DEACTIVATE, 3.0F, 0.5F);
        this.playSound(SoundEvents.ENDER_DRAGON_FLAP, 3.0F, 0.5F);
        this.discard();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!(this.level() instanceof ServerLevel level) || this.isOpen() || !(source.getEntity() instanceof LivingEntity guilty)) return false;
        this.release(level, guilty);
        return true;
    }

    @Override
    public boolean isPickable() {
        return !this.isRemoved() && !this.isOpen();
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return this.getBoundingBox().inflate(3.5);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96.0 * 96.0;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("Stage")) this.stage = Stage.values()[Mth.clamp(tag.getInt("Stage"), 0, Stage.values().length - 1)];
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (this.stage != null) tag.putInt("Stage", this.stage.ordinal());
    }
}
