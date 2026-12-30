package com.mutantrework.entity;

import com.mutantrework.ReworkConfig;
import com.mutantrework.enderman.EndermanAction;
import com.mutantrework.enderman.EndermanCombat;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.world.entity.mutant.MutantEnderman;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** Brazo que asoma por un portal o una grieta, golpea y se retira. El de secuestro solo agarra: el dano lo pone el ataque. */
public class VoidArm extends EndermanGadget {
    public static final int PORTAL = 0;
    public static final int CRACK = 1;
    public static final int KIDNAP = 2;
    /** Ticks que tarda en estirarse y en recogerse. */
    public static final int REACH = 3;
    public static final int STAY = 3;
    public static final int BACK = 5;
    private static final double LENGTH = 4.6;

    private static final EntityDataAccessor<Byte> KIND = SynchedEntityData.defineId(VoidArm.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Vector3f> NORMAL = SynchedEntityData.defineId(VoidArm.class, EntityDataSerializers.VECTOR3);
    /** Punta del golpe respecto a su posicion. Cero hasta que se decide. */
    private static final EntityDataAccessor<Vector3f> TIP = SynchedEntityData.defineId(VoidArm.class, EntityDataSerializers.VECTOR3);

    @Nullable
    private LivingEntity target;

    public VoidArm(EntityType<? extends VoidArm> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    /** @param normal hacia donde mira el portal o la cara del bloque agrietado, de longitud 1 */
    public VoidArm(MutantEnderman owner, LivingEntity target, int kind, Vec3 pos, Vec3 normal) {
        this(ModEntities.VOID_ARM.get(), owner.level());
        this.target = target;
        this.entityData.set(KIND, (byte) kind);
        this.entityData.set(NORMAL, normal.toVector3f());
        this.setup(owner, pos);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(KIND, (byte) 0);
        builder.define(NORMAL, new Vector3f(0.0F, 0.0F, 1.0F));
        builder.define(TIP, new Vector3f());
    }

    public int kind() {
        return this.entityData.get(KIND);
    }

    public Vec3 normal() {
        return new Vec3(this.entityData.get(NORMAL));
    }

    public Vec3 tip() {
        return new Vec3(this.entityData.get(TIP));
    }

    /** Tick en que empieza a estirarse. */
    public int strikeAt() {
        return this.kind() == KIDNAP ? EndermanAction.KIDNAP_GRAB - 2 - REACH : 14;
    }

    private int stay() {
        return this.kind() == KIDNAP ? 12 : STAY;
    }

    /** Cuanto asoma, de 0 a 1. Antes del golpe ya se ven los dedos. */
    public float extension(float partialTick) {
        float t = this.tickCount + partialTick - this.strikeAt();
        if (t < 0.0F) return 0.0F;
        if (t < REACH) return t / REACH;
        if (t < REACH + this.stay()) return 1.0F;
        return Math.max(0.0F, 1.0F - (t - REACH - this.stay()) / BACK);
    }

    @Override
    protected void serverTick(ServerLevel level, MutantEnderman mob) {
        int strike = this.strikeAt();
        int end = strike + REACH + this.stay() + BACK;
        if (this.tickCount == 1) {
            boolean crack = this.kind() == CRACK;
            Vfx.send(level, crack ? VfxType.VOID_CRACK : VfxType.PORTAL, this.position(), this.normal(), crack ? 1.6F : this.kind() == KIDNAP ? 1.0F : 0.75F,
                    Vfx.ENDERMAN, end + 4, null);
        }
        // Fija el golpe un momento antes: se puede esquivar
        if (this.tickCount == strike - 3 && this.target != null) this.aim(this.target);
        if (this.kind() == KIDNAP) {
            if (this.tickCount > strike && this.tickCount <= strike + REACH + this.stay() && this.target != null) this.aim(this.target);
        } else if (this.tickCount == strike + REACH) {
            this.strike(level, mob);
        }
        if (this.tickCount >= end) this.discard();
    }

    private void aim(LivingEntity target) {
        Vec3 way = target.getBoundingBox().getCenter().subtract(this.position());
        double length = way.length();
        if (length < 1.0E-4) return;
        double reach = this.kind() == KIDNAP ? length : Math.min(LENGTH, length + 0.7);
        this.entityData.set(TIP, way.scale(reach / length).toVector3f());
    }

    private void strike(ServerLevel level, MutantEnderman mob) {
        Vec3 from = this.position().add(this.normal().scale(0.1));
        Vec3 to = level.clip(new ClipContext(from, this.position().add(this.tip()), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getLocation();
        this.playSound(SoundEvents.PLAYER_ATTACK_STRONG, 1.5F, 0.6F);
        Vec3 way = ZombieCombat.flat(from, to, mob);
        for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(0.6), other -> EndermanCombat.canHarm(mob, other))) {
            if (living.getBoundingBox().inflate(0.35).clip(from, to).isEmpty()) continue;
            EndermanCombat.hit(mob, living, ReworkConfig.PORTAL_FISTS.damage(1.0), way.scale(0.5).add(0.0, 0.2, 0.0));
            Vfx.send(level, VfxType.RIPPLE, to, way, 0.7F, Vfx.ENDERMAN, 7, null);
        }
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 64.0 * 64.0;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return this.getBoundingBox().inflate(LENGTH);
    }
}
