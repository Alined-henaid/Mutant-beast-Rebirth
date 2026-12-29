package com.mutantrework.entity;

import com.mutantrework.MutantRework;
import com.mutantrework.ReworkConfig;
import com.mutantrework.skeleton.SkeletonCombat;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Red que sujeta a un jugador contra el suelo o una pared. Lo inmoviliza con modificadores temporales de atributos,
 * que no se guardan: salir del mundo nunca deja a nadie atascado.
 */
public class NetTrap extends Entity implements Struggle {
    private static final int FLING = 6;
    /** Ticks que chisporrotea antes de la descarga. */
    private static final int CRACKLE = 20;
    private static final ResourceLocation MODIFIER = MutantRework.id("net");
    private static final List<Holder<Attribute>> HELD = List.of(Attributes.MOVEMENT_SPEED, Attributes.JUMP_STRENGTH, Attributes.GRAVITY,
            Attributes.KNOCKBACK_RESISTANCE);

    private static final EntityDataAccessor<Integer> VICTIM = SynchedEntityData.defineId(NetTrap.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PRESSES = SynchedEntityData.defineId(NetTrap.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> NEEDED = SynchedEntityData.defineId(NetTrap.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DURATION = SynchedEntityData.defineId(NetTrap.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Direction> FACE = SynchedEntityData.defineId(NetTrap.class, EntityDataSerializers.DIRECTION);

    @Nullable
    private ServerPlayer player;
    @Nullable
    private MutantSkeleton owner;
    private Vec3 pin = Vec3.ZERO;
    private int lastKey = -1;
    private int lastPress;
    private boolean crackling;

    public NetTrap(EntityType<? extends NetTrap> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    /** @param pin donde quedan los pies  @param face cara del bloque contra el que queda */
    public NetTrap(MutantSkeleton owner, ServerPlayer player, Vec3 pin, Direction face) {
        this(ModEntities.NET_TRAP.get(), owner.level());
        this.owner = owner;
        this.player = player;
        this.pin = pin;
        this.entityData.set(VICTIM, player.getId());
        this.entityData.set(FACE, face);
        this.entityData.set(NEEDED, ReworkConfig.SKELETON_NET_PRESSES.get());
        this.entityData.set(DURATION, ReworkConfig.SKELETON_NET_TICKS.get());
        this.setPos(player.position());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(VICTIM, -1);
        builder.define(PRESSES, 0);
        builder.define(NEEDED, 14);
        builder.define(DURATION, 100);
        builder.define(FACE, Direction.UP);
    }

    @Override
    public boolean holds(Entity entity) {
        return this.entityData.get(VICTIM) == entity.getId();
    }

    @Override
    public int color() {
        return Vfx.HUNTER;
    }

    @Nullable
    public Entity victim() {
        return this.level().getEntity(this.entityData.get(VICTIM));
    }

    public Direction face() {
        return this.entityData.get(FACE);
    }

    /** Avance para soltarse, de 0 a 1. */
    @Override
    public float progress() {
        return (float) this.entityData.get(PRESSES) / this.entityData.get(NEEDED);
    }

    /** Tiempo que le queda a la red, de 1 a 0. */
    @Override
    public float timeLeft(float partialTick) {
        return Math.max(0.0F, 1.0F - (this.tickCount + partialTick) / this.entityData.get(DURATION));
    }

    /** Una tecla de movimiento. Solo cuenta si es distinta de la anterior. */
    @Override
    public void struggle(int key) {
        if (key == this.lastKey || this.tickCount == this.lastPress || this.tickCount < FLING) return;
        this.lastKey = key;
        this.lastPress = this.tickCount;
        int presses = this.entityData.get(PRESSES) + 1;
        this.entityData.set(PRESSES, presses);
        this.playSound(SoundEvents.WOOL_HIT, 0.8F, 0.8F + 0.8F * this.progress());
        if (presses >= this.entityData.get(NEEDED)) this.discard();
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) return;
        ServerPlayer player = this.player;
        if (player == null || this.owner == null || !this.owner.isAlive() || !SkeletonCombat.canHarm(player) || player.isRemoved()
                || player.level() != level) {
            this.discard();
            return;
        }
        int left = this.entityData.get(DURATION) - this.tickCount;
        if (left < 0) {
            if (ReworkConfig.SKELETON_NET_SHOCK.get()) this.shock(level, player, this.owner);
            this.discard();
            return;
        }
        if (this.tickCount < FLING) {
            player.setDeltaMovement(this.pin.subtract(player.position()).scale(1.0 / (FLING - this.tickCount)));
            player.hurtMarked = true;
            player.resetFallDistance();
        } else if (this.tickCount == FLING) {
            player.stopRiding();
            player.setDeltaMovement(Vec3.ZERO);
            player.hurtMarked = true;
            player.teleportTo(this.pin.x, this.pin.y, this.pin.z);
            this.hold(player, true);
            Vec3 center = player.getBoundingBox().getCenter();
            SkeletonCombat.hit(this.owner, this, player, ReworkConfig.NET.damage(1.0), Vec3.ZERO);
            this.playSound(SoundEvents.COBWEB_PLACE, 2.0F, 0.6F);
            this.playSound(SoundEvents.LEASH_KNOT_PLACE, 2.0F, 0.6F);
            Vfx.send(level, VfxType.SMOKE_BURST, center, 1.2F, Vfx.DUST, 1);
        } else if (player.distanceToSqr(this.pin) > 9.0) {
            this.discard(); // escapo con una perla o un teletransporte
            return;
        } else if (player.distanceToSqr(this.pin.x, player.getY(), this.pin.z) > 0.09) {
            // Venia lanzado o lo empujaron: la red tira de el
            player.teleportTo(this.pin.x, this.face() == Direction.UP ? player.getY() : this.pin.y, this.pin.z);
        }
        this.setPos(player.position());
        if (left <= CRACKLE && this.tickCount > FLING && ReworkConfig.SKELETON_NET_SHOCK.get()) this.crackle(level, left);
    }

    /** Aviso: chispas y zumbido cada vez mas agudo. */
    private void crackle(ServerLevel level, int left) {
        if (!this.crackling) {
            this.crackling = true;
            Vfx.send(level, VfxType.ELECTRIC, this.position(), Vec3.ZERO, 0.5F, Vfx.HUNTER, left + 1, this);
        }
        if (left % 4 == 0) this.playSound(SoundEvents.REDSTONE_TORCH_BURNOUT, 0.8F, 2.0F - 0.05F * left);
    }

    /** No se solto a tiempo. Atraviesa la armadura. */
    private void shock(ServerLevel level, ServerPlayer player, MutantSkeleton owner) {
        Vfx.send(level, VfxType.ELECTRIC, player.position(), Vec3.ZERO, 1.5F, Vfx.HUNTER, 16, player);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.HOSTILE, 1.2F, 1.5F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FIREWORK_ROCKET_TWINKLE, SoundSource.HOSTILE, 1.5F, 1.4F);
        player.invulnerableTime = 0;
        if (!player.hurt(player.damageSources().indirectMagic(this, owner), ReworkConfig.SKELETON_NET_SHOCK_DAMAGE.get().floatValue())) return;
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1), owner);
        player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0), owner);
    }

    private void hold(ServerPlayer player, boolean on) {
        for (Holder<Attribute> attribute : HELD) {
            AttributeInstance instance = player.getAttribute(attribute);
            if (instance == null) continue;
            instance.removeModifier(MODIFIER);
            if (attribute == Attributes.KNOCKBACK_RESISTANCE) {
                if (on) instance.addTransientModifier(new AttributeModifier(MODIFIER, 1.0, AttributeModifier.Operation.ADD_VALUE));
                continue;
            }
            // Sin gravedad solo si cuelga de una pared
            if (on && (attribute != Attributes.GRAVITY || this.face() != Direction.UP)) {
                instance.addTransientModifier(new AttributeModifier(MODIFIER, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (this.player != null && !this.isRemoved()) {
            this.hold(this.player, false);
            this.playSound(SoundEvents.WOOL_BREAK, 1.5F, 0.7F);
        }
        super.remove(reason);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
}
