package com.mutantrework.entity;

import com.mutantrework.ReworkConfig;
import com.mutantrework.pig.PigAction;
import com.mutantrework.pig.PigBrain;
import com.mutantrework.pig.PigCombat;
import com.mutantrework.pig.PigRegistry;
import com.mutantrework.pig.ReworkedPig;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.world.entity.mutant.SpiderPig;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.Nullable;

/** Arpon del jugador: jala mobs, o empieza el forcejeo por el jinete de un cerdo arana. */
public class HookShot extends Projectile {
    public enum State {
        FLYING,
        /** Trae a un mob. */
        PULLING,
        /** Forcejeo con un jinete. */
        TUG,
        /** El cerdo lo atrapo y trae al jugador. */
        LOST,
        BACK
    }

    public static final int TUG_TICKS = 100;
    private static final int REACH = 14;
    private static final int KICK_AT = 13;
    private static final double SNAP = 40.0;

    private static final EntityDataAccessor<Byte> STATE = SynchedEntityData.defineId(HookShot.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(HookShot.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> PROGRESS = SynchedEntityData.defineId(HookShot.class, EntityDataSerializers.FLOAT);

    /** Ticks en el estado actual, en los dos lados. */
    public int stateTicks;
    /** Ultimo tick en que subio el progreso: la cuerda vibra. */
    public int tuggedAt = -99;
    @Nullable
    private PigBrain brain;
    private int presses;
    private int slot;
    private int lastPress = -1;
    private boolean kicking;

    public HookShot(EntityType<? extends HookShot> type, Level level) {
        super(type, level);
    }

    public HookShot(Player player, Vec3 from, Vec3 motion) {
        this(ModEntities.HOOK_SHOT.get(), player.level());
        this.setOwner(player);
        this.setPos(from);
        this.setDeltaMovement(motion);
        this.setYRot((float) (Mth.atan2(motion.x, motion.z) * Mth.RAD_TO_DEG));
        this.setXRot((float) (Mth.atan2(motion.y, motion.horizontalDistance()) * Mth.RAD_TO_DEG));
        this.yRotO = this.getYRot();
        this.xRotO = this.getXRot();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(STATE, (byte) 0);
        builder.define(TARGET, -1);
        builder.define(PROGRESS, 0.0F);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (STATE.equals(key)) this.stateTicks = 0;
        if (PROGRESS.equals(key)) this.tuggedAt = this.tickCount;
    }

    public State state() {
        return State.values()[this.entityData.get(STATE)];
    }

    private void setState(State state) {
        this.entityData.set(STATE, (byte) state.ordinal());
        this.stateTicks = 0;
    }

    /** Lo que tiene enganchado, o nulo. */
    @Nullable
    public Entity hooked() {
        int id = this.entityData.get(TARGET);
        return id < 0 ? null : this.level().getEntity(id);
    }

    /** Del forcejeo, de 0 a 1. */
    public float progress() {
        return this.entityData.get(PROGRESS);
    }

    public boolean isTugOf(Player player) {
        return this.state() == State.TUG && !this.isRemoved() && this.getOwner() == player;
    }

    @Override
    public void tick() {
        super.tick();
        this.stateTicks++;
        if (!(this.level() instanceof ServerLevel level)) return;
        if (!(this.getOwner() instanceof Player player) || !player.isAlive() || player.level() != level || player.distanceToSqr(this) > SNAP * SNAP) {
            this.release();
            this.discard();
            return;
        }
        switch (this.state()) {
            case FLYING -> this.fly(level, player);
            case PULLING -> this.pull(level, player);
            case TUG -> this.tug(level, player);
            case LOST -> this.lost(level, player);
            case BACK -> {
                Vec3 hand = player.position().add(0.0, 1.2, 0.0);
                if (this.stateTicks > 7 || hand.distanceToSqr(this.position()) < 1.5) this.discard();
                else this.setPos(this.position().lerp(hand, this.stateTicks / 7.0));
            }
        }
    }

    private void release() {
        if (this.brain != null) this.brain.setHook(null);
        this.brain = null;
    }

    private void goBack() {
        this.release();
        this.entityData.set(TARGET, -1);
        this.setState(State.BACK);
    }

    // --- Vuelo ---

    private void fly(ServerLevel level, Player player) {
        HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        if (hit instanceof EntityHitResult entityHit && entityHit.getEntity() instanceof LivingEntity living) {
            this.setPos(entityHit.getLocation());
            this.hook(level, player, living);
        } else if (hit instanceof BlockHitResult && hit.getType() == HitResult.Type.BLOCK) {
            this.setPos(hit.getLocation());
            this.bounce(level);
        } else {
            this.setPos(this.position().add(this.getDeltaMovement()));
            if (this.stateTicks > REACH) this.goBack();
        }
    }

    private void bounce(ServerLevel level) {
        Vec3 way = this.getDeltaMovement();
        Vfx.send(level, VfxType.CLASH, this.position(), 0.7F, 0xB8BCC2, 6);
        Vfx.send(level, VfxType.SPARKS, this.position(), way.lengthSqr() < 1.0E-4 ? new Vec3(0.0, 1.0, 0.0) : way.normalize().scale(-1.0), 0.4F, 0xB8BCC2, 10, null);
        this.playSound(SoundEvents.ANVIL_LAND, 0.7F, 1.7F);
        this.goBack();
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        return target instanceof LivingEntity && !(target instanceof Player) && !(target instanceof ArmorStand)
                && target.isAlive() && target.isPickable() && target != this.getOwner() && !target.hasPassenger(this.getOwner());
    }

    private void hook(ServerLevel level, Player player, LivingEntity living) {
        SpiderPig pig = living instanceof PigHunter hunter ? hunter.pig() : living instanceof SpiderPig spider ? spider : null;
        PigBrain found = pig == null ? null : ReworkedPig.of(pig).mutantrework$brain();
        if (pig != null && found != null && ReworkedPig.of(pig).mutantrework$has(ReworkedPig.HIDING)) {
            found.onHurt(level, this.damageSources().mobProjectile(this, player));
            this.bounce(level);
            return;
        }
        PigHunter rider = pig == null ? null : ReworkedPig.of(pig).mutantrework$hunter();
        if (found != null && rider != null && !found.isHooked()) {
            this.brain = found;
            found.setHook(this);
            this.entityData.set(TARGET, rider.getId());
            Vfx.send(level, VfxType.CLASH, rider.position().add(0.0, 1.1, 0.0), 1.0F, 0xFFFFFF, 6);
            this.playSound(SoundEvents.TRIDENT_HIT, 1.5F, 0.8F);
            if (pig.getHealth() <= pig.getMaxHealth() * ReworkConfig.PIG_HARPOON_LIFE.get() / 100.0) {
                this.slot = player.getInventory().selected;
                this.setState(State.TUG);
            } else {
                this.lose(level, pig);
            }
            return;
        }
        if (isImmune(living)) {
            this.bounce(level);
            return;
        }
        this.entityData.set(TARGET, living.getId());
        this.setState(State.PULLING);
        this.playSound(SoundEvents.TRIDENT_HIT, 1.2F, 1.1F);
    }

    /** Jefes, mutantes y lo que nada empuja. */
    private static boolean isImmune(LivingEntity living) {
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(living.getType());
        return living.getType().is(Tags.EntityTypes.BOSSES) || living instanceof SpiderPig || living instanceof PigHunter
                || id.getNamespace().equals("mutantmonsters") && id.getPath().startsWith("mutant_")
                || living.getMaxHealth() >= 150.0F || ZombieCombat.resistance(living) >= 1.0;
    }

    // --- Mob ---

    private void pull(ServerLevel level, Player player) {
        if (!(this.hooked() instanceof LivingEntity living) || !living.isAlive()) {
            this.goBack();
            return;
        }
        this.setPos(living.position().add(0.0, living.getBbHeight() * 0.6, 0.0));
        Vec3 way = player.position().subtract(living.position());
        double length = way.length();
        if (length < 2.4 || this.stateTicks > 40) {
            living.setDeltaMovement(living.getDeltaMovement().scale(0.2));
            living.hurtMarked = true;
            Vfx.send(level, VfxType.CLASH, this.position(), 0.5F, 0xF4F4F0, 5);
            this.playSound(SoundEvents.LEASH_KNOT_BREAK, 1.6F, 1.3F);
            this.goBack();
            return;
        }
        // Primero se tensa
        if (this.stateTicks < 4) return;
        Vec3 pull = way.scale(Math.min(1.1, 0.35 + length * 0.06) / length);
        living.setDeltaMovement(pull.x, Math.max(pull.y, way.y > 1.0 ? 0.45 : living.getDeltaMovement().y * 0.5 + 0.02), pull.z);
        living.hurtMarked = true;
        living.fallDistance = 0.0F;
        if (this.stateTicks % 3 == 0 && living.onGround()) Vfx.send(level, VfxType.BURROW, living.position(), 0.5F, Vfx.DUST, 1);
    }

    // --- Forcejeo ---

    /** Un clic del jugador. */
    public void press(Player player) {
        if (!this.isTugOf(player) || this.lastPress == this.tickCount || this.stateTicks < 4) return;
        this.lastPress = this.tickCount;
        this.presses++;
        this.entityData.set(PROGRESS, Math.min(1.0F, (float) this.presses / ReworkConfig.PIG_HARPOON_PRESSES.get()));
        this.playSound(SoundEvents.LEASH_KNOT_PLACE, 1.2F, 0.7F + this.progress() * 0.7F);
    }

    private void tug(ServerLevel level, Player player) {
        if (this.brain == null || !(this.hooked() instanceof PigHunter rider) || rider.pig() == null || !rider.isAlive()) {
            this.goBack();
            return;
        }
        SpiderPig pig = rider.pig();
        this.setPos(rider.position().add(0.0, 1.1, 0.0));
        // La ballesta no se suelta mientras dure
        if (player.getInventory().selected != this.slot && player instanceof ServerPlayer server) {
            player.getInventory().selected = this.slot;
            server.connection.send(new ClientboundSetCarriedItemPacket(this.slot));
        }
        Vec3 toPlayer = ZombieCombat.flat(pig.position(), player.position(), pig);
        if (this.progress() >= 1.0F) {
            PigBrain won = this.brain;
            this.brain = null;
            won.tearOff(level, toPlayer);
            this.goBack();
        } else if (this.stateTicks > TUG_TICKS || !player.getMainHandItem().is(PigRegistry.HARPOON_CROSSBOW.get())) {
            this.lose(level, pig);
        } else {
            // El cerdo aguanta clavando las patas
            float yaw = (float) (Mth.atan2(-toPlayer.x, toPlayer.z) * Mth.RAD_TO_DEG);
            pig.setYRot(Mth.approachDegrees(pig.getYRot(), yaw, 12.0F));
            pig.yBodyRot = pig.getYRot();
            pig.setYHeadRot(pig.getYRot());
            if (this.stateTicks % 6 == 0) Vfx.send(level, VfxType.BURROW, pig.position(), 0.7F, Vfx.DUST, 1);
        }
    }

    // --- El cerdo gana ---

    private void lose(ServerLevel level, SpiderPig pig) {
        this.entityData.set(TARGET, pig.getId());
        this.setState(State.LOST);
        this.kicking = false;
        Vec3 mouth = pig.position().add(Vec3.directionFromRotation(0.0F, pig.getYRot()).scale(1.3)).add(0.0, 0.8, 0.0);
        Vfx.send(level, VfxType.SPARKS, mouth, new Vec3(0.0, 1.0, 0.0), 0.5F, PigCombat.ORANGE, 14, null);
        this.playSound(SoundEvents.ANVIL_LAND, 1.0F, 1.3F);
        pig.playSound(SoundEvents.PIG_HURT, 1.6F, 0.5F);
    }

    private void lost(ServerLevel level, Player player) {
        if (this.brain == null || !(this.hooked() instanceof SpiderPig pig) || !pig.isAlive()) {
            this.goBack();
            return;
        }
        Vec3 way = ZombieCombat.flat(pig.position(), player.position(), pig);
        if (this.stateTicks == 8) {
            Vec3 nail = PigCombat.floor(pig, pig.position().add(way.scale(1.7)));
            this.setPos(nail);
            Vfx.send(level, VfxType.CRACK, nail, 1.6F, PigCombat.ORANGE, 60);
            this.playSound(SoundEvents.TRIDENT_HIT_GROUND, 1.8F, 0.6F);
        }
        if (this.stateTicks < 12) return;
        ReworkedPig state = ReworkedPig.of(pig);
        double distance = player.distanceTo(pig);
        // De espaldas, para dar la coz
        float back = (float) (Mth.atan2(way.x, -way.z) * Mth.RAD_TO_DEG);
        pig.setYRot(Mth.approachDegrees(pig.getYRot(), back, 25.0F));
        pig.yBodyRot = pig.getYRot();
        pig.setYHeadRot(pig.getYRot());
        if (!this.kicking) {
            if (distance > 3.2 && this.stateTicks < 60) {
                double pull = Math.min(1.0, 0.3 + distance * 0.06);
                player.setDeltaMovement(-way.x * pull, pig.getY() > player.getY() + 1.0 ? 0.42 : Math.min(player.getDeltaMovement().y, 0.1), -way.z * pull);
                player.hurtMarked = true;
                if (this.stateTicks % 3 == 0 && player.onGround()) Vfx.send(level, VfxType.BURROW, player.position(), 0.6F, Vfx.DUST, 1);
                return;
            }
            this.kicking = true;
            state.mutantrework$setAction(PigAction.KICK);
            pig.playSound(SoundEvents.PIG_AMBIENT, 1.6F, 0.5F);
            return;
        }
        if (state.mutantrework$actionTick() < KICK_AT) return;
        if (distance < 5.0 && ReworkConfig.PIG_KICK.enabled().get()) {
            Vec3 at = player.getBoundingBox().getCenter();
            PigCombat.hit(pig, null, player, ReworkConfig.PIG_KICK.damage(1.0), way.scale(2.4).add(0.0, 0.65, 0.0));
            Vfx.send(level, VfxType.PIERCE, at, way, 1.1F, 0xF2F4F6, 10, null);
            Vfx.send(level, VfxType.KICK, at, way, 1.6F, 0xFFFFFF, 7, null);
            pig.playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 2.0F, 0.5F);
            pig.playSound(SoundEvents.GENERIC_EXPLODE.value(), 0.6F, 1.6F);
        }
        this.goBack();
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!this.level().isClientSide()) this.release();
        super.remove(reason);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96.0 * 96.0;
    }
}
