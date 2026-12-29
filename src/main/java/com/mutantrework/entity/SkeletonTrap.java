package com.mutantrework.entity;

import com.mutantrework.ReworkConfig;
import com.mutantrework.skeleton.SkeletonBrain;
import com.mutantrework.skeleton.SkeletonCombat;
import com.mutantrework.vfx.Trailed;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Mina, trampa para osos o carga clavada en una cara de un bloque. Solo la activan los jugadores. */
public class SkeletonTrap extends Entity implements Trailed {
    public enum Kind {
        MINE, BEAR, STUN, PROXIMITY
    }

    public enum State {
        FLYING, ARMED, SPRUNG, RETURNING
    }

    public static final double CABLE = 10.0;
    private static final int PROXIMITY_TICKS = 400;

    private static final EntityDataAccessor<Byte> KIND = SynchedEntityData.defineId(SkeletonTrap.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> STATE = SynchedEntityData.defineId(SkeletonTrap.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Direction> FACE = SynchedEntityData.defineId(SkeletonTrap.class, EntityDataSerializers.DIRECTION);
    private static final EntityDataAccessor<Integer> PARTNER = SynchedEntityData.defineId(SkeletonTrap.class, EntityDataSerializers.INT);

    /** Solo servidor. */
    @Nullable
    private MutantSkeleton owner;
    private Vec3 home = Vec3.ZERO;
    private float damage;
    private int armed;
    /** Ticks desde que se cerro. En ambos lados. */
    public int sprung;
    /** Solo cliente: color del bloque donde esta enterrada; 0 si aun no se ha mirado. */
    public int groundColor;

    public SkeletonTrap(EntityType<? extends SkeletonTrap> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.blocksBuilding = false;
    }

    /** Colocada ya en {@code point}, sobre la cara {@code face} de un bloque. */
    public SkeletonTrap(MutantSkeleton owner, Kind kind, Vec3 point, Direction face, float damage) {
        this(ModEntities.SKELETON_TRAP.get(), owner.level());
        this.owner = owner;
        this.damage = damage;
        this.home = anchor(point, face);
        this.entityData.set(KIND, (byte) kind.ordinal());
        this.entityData.set(FACE, face);
        this.setState(State.ARMED);
        this.setPos(this.home);
    }

    /** Sale de la mano y vuela hasta su sitio. */
    public void throwFrom(Vec3 hand) {
        this.setPos(hand);
        this.setState(State.FLYING);
    }

    /** Posicion de la entidad para que el centro de su caja quede pegado a la cara. */
    private static Vec3 anchor(Vec3 point, Direction face) {
        return point.add(face.getStepX() * 0.125, face.getStepY() * 0.125 - 0.125, face.getStepZ() * 0.125);
    }

    /** Punto de la cara donde esta clavada. */
    public Vec3 point() {
        Direction face = this.face();
        return this.position().add(-face.getStepX() * 0.125, 0.125 - face.getStepY() * 0.125, -face.getStepZ() * 0.125);
    }

    /** Donde se engancha el cable. */
    public Vec3 cableEnd() {
        Direction face = this.face();
        return this.point().add(face.getStepX() * 0.14, face.getStepY() * 0.14, face.getStepZ() * 0.14);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(KIND, (byte) 0);
        builder.define(STATE, (byte) State.ARMED.ordinal());
        builder.define(FACE, Direction.UP);
        builder.define(PARTNER, -1);
    }

    public Kind kind() {
        return Kind.values()[this.entityData.get(KIND)];
    }

    public State state() {
        return State.values()[this.entityData.get(STATE)];
    }

    private void setState(State state) {
        this.entityData.set(STATE, (byte) state.ordinal());
    }

    public Direction face() {
        return this.entityData.get(FACE);
    }

    /** Une dos minas con un cable. */
    public static void link(SkeletonTrap a, SkeletonTrap b) {
        a.entityData.set(PARTNER, b.getId());
        b.entityData.set(PARTNER, a.getId());
    }

    @Nullable
    public SkeletonTrap partner() {
        int id = this.entityData.get(PARTNER);
        return id >= 0 && this.level().getEntity(id) instanceof SkeletonTrap trap && !trap.isRemoved() ? trap : null;
    }

    @Override
    public float trailWidth() {
        return this.state() == State.RETURNING || this.state() == State.FLYING ? 0.25F : 0.0F;
    }

    @Override
    public int trailColor() {
        return Vfx.HUNTER;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.state() == State.SPRUNG) this.sprung++;
        if (!(this.level() instanceof ServerLevel level)) return;
        if (this.owner == null || !this.owner.isAlive() || this.owner.level() != level) {
            this.discard();
            return;
        }
        switch (this.state()) {
            case FLYING -> {
                if (this.fly(this.home, 1.4)) {
                    this.setPos(this.home);
                    this.setState(State.ARMED);
                    this.playSound(this.kind() == Kind.BEAR ? SoundEvents.CHAIN_PLACE : SoundEvents.TRIPWIRE_ATTACH, 0.8F, 0.8F);
                }
            }
            case ARMED -> this.watch(level);
            case SPRUNG -> {
                if (this.sprung > 30) this.discard();
            }
            case RETURNING -> {
                if (this.fly(this.owner.position().add(0.0, 1.8, 0.0), 1.1)) {
                    this.owner.playSound(SoundEvents.ITEM_PICKUP, 0.8F, 0.6F);
                    this.discard();
                }
            }
        }
    }

    private boolean fly(Vec3 goal, double speed) {
        Vec3 way = goal.subtract(this.position());
        double distance = way.length();
        if (distance <= speed) return true;
        this.setPos(this.position().add(way.scale(speed / distance)));
        return false;
    }

    private void watch(ServerLevel level) {
        this.armed++;
        if (this.kind() == Kind.PROXIMITY && this.armed > PROXIMITY_TICKS) {
            Vfx.send(level, VfxType.SMOKE_BURST, this.position(), 0.8F, Vfx.DUST, 1);
            this.discard();
            return;
        }
        if (this.armed % 10 == 0) {
            BlockPos support = BlockPos.containing(this.point().subtract(Vec3.atLowerCornerOf(this.face().getNormal()).scale(0.05)));
            if (level.getBlockState(support).getCollisionShape(level, support).isEmpty()) {
                this.discard();
                return;
            }
        }
        if (this.armed < 20) return;
        for (Player player : level.players()) {
            if (player.distanceToSqr(this) < 200.0 && SkeletonCombat.canHarm(player) && this.touches(player)) {
                this.trigger(level, player);
                return;
            }
        }
    }

    private boolean touches(Player player) {
        AABB body = player.getBoundingBox();
        if (this.kind() == Kind.PROXIMITY) return body.distanceToSqr(this.position()) < 2.2 * 2.2;
        if (body.intersects(this.getBoundingBox().inflate(0.15, 0.05, 0.15))) return true;
        SkeletonTrap other = this.kind() == Kind.MINE ? this.partner() : null;
        // La de id menor vigila el cable de las dos
        if (other == null || other.state() != State.ARMED || other.getId() < this.getId()) return false;
        AABB reach = body.inflate(0.08);
        Vec3 from = this.cableEnd();
        return reach.contains(from) || reach.clip(from, other.cableEnd()).isPresent();
    }

    /** Se activa. {@code player} es quien la piso o le disparo, si se sabe. */
    private void trigger(ServerLevel level, @Nullable Player player) {
        MutantSkeleton mob = this.owner;
        if (mob == null || this.state() == State.SPRUNG || this.isRemoved()) return;
        Vec3 pos = this.cableEnd();
        switch (this.kind()) {
            case MINE, PROXIMITY -> {
                this.discard();
                SkeletonCombat.blast(level, mob, this, pos, this.kind() == Kind.MINE ? 3.6 : 3.0, this.damage, Vfx.LAVA);
                SkeletonTrap other = this.partner();
                if (other != null) other.trigger(level, player);
            }
            case STUN -> {
                this.discard();
                this.stun(level, mob, pos);
            }
            case BEAR -> {
                this.setState(State.SPRUNG);
                this.playSound(SoundEvents.IRON_TRAPDOOR_CLOSE, 1.5F, 1.4F);
                this.playSound(SoundEvents.ANVIL_LAND, 0.5F, 1.6F);
                if (player != null && player.getBoundingBox().intersects(this.getBoundingBox().inflate(0.3))) {
                    SkeletonCombat.hit(mob, this, player, this.damage, Vec3.ZERO);
                }
            }
        }
        if (player != null) SkeletonBrain.alert(mob, player);
    }

    private void stun(ServerLevel level, MutantSkeleton mob, Vec3 pos) {
        Vfx.send(level, VfxType.STUN, pos, 3.5F, Vfx.HUNTER, 14);
        this.playSound(SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 2.5F, 0.6F);
        this.playSound(SoundEvents.ILLUSIONER_CAST_SPELL, 1.5F, 0.6F);
        SkeletonCombat.burst(level, pos, 4.0, this, living -> {
            SkeletonCombat.hit(mob, this, living, this.damage, Vec3.ZERO);
            living.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 120), mob);
            living.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 160), mob);
            living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 2), mob);
        });
    }

    /** Vuelve al esqueleto. Las cargas de proximidad y las que ya saltaron se quedan. */
    public void recall() {
        if (this.kind() == Kind.PROXIMITY || this.state() == State.SPRUNG || this.isRemoved()) return;
        this.setState(State.RETURNING);
        this.playSound(SoundEvents.TRIDENT_RETURN, 0.8F, 1.4F);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!(this.level() instanceof ServerLevel level) || this.state() == State.RETURNING
                || source.getEntity() instanceof MutantSkeleton) return false;
        this.trigger(level, source.getEntity() instanceof Player player && SkeletonCombat.canHarm(player) ? player : null);
        return true;
    }

    @Override
    public boolean isPickable() {
        return !this.isRemoved() && this.state() != State.SPRUNG;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        AABB box = super.getBoundingBoxForCulling().inflate(0.5);
        SkeletonTrap other = this.partner();
        return other == null ? box : box.minmax(other.getBoundingBox());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
}
