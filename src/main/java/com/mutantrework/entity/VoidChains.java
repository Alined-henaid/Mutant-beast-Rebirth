package com.mutantrework.entity;

import com.mutantrework.MutantRework;
import com.mutantrework.ReworkConfig;
import com.mutantrework.enderman.EndermanCombat;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import fuzs.mutantmonsters.world.entity.mutant.MutantEnderman;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Cinco cadenas que salen de una marca fija y se cruzan arriba. */
public class VoidChains extends EndermanGadget {
    /** Ticks de aviso. */
    public static final int MARK = 20;
    public static final int HOLD = 20;
    /** Ticks que tardan en hundirse al fallar. */
    public static final int SINK = 14;
    public static final float RADIUS = 1.5F;
    // Estados
    public static final int WARNING = 0;
    public static final int CAUGHT = 1;
    public static final int MISSED = 2;
    private static final ResourceLocation MODIFIER = MutantRework.id("void_chains");

    @Nullable
    private LivingEntity victim;
    private Vec3 pin = Vec3.ZERO;

    public VoidChains(EntityType<? extends VoidChains> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public VoidChains(MutantEnderman owner, Vec3 pos) {
        this(ModEntities.VOID_CHAINS.get(), owner.level());
        this.setup(owner, pos);
    }

    public boolean hasCaught() {
        return this.victim != null;
    }

    @Override
    protected void serverTick(ServerLevel level, MutantEnderman mob) {
        switch (this.state()) {
            case WARNING -> {
                if (this.stateTicks == 1) Vfx.send(level, VfxType.MARK, this.position(), Vec3.ZERO, RADIUS, Vfx.ENDERMAN, MARK, this);
                if (this.stateTicks >= MARK) this.snap(level);
            }
            case CAUGHT -> {
                if (this.victim == null || !this.victim.isAlive() || this.victim.isRemoved()) {
                    this.discard();
                    return;
                }
                Grip.pin(this.victim, this.pin);
                if (this.stateTicks % 5 == 0) this.playSound(SoundEvents.CHAIN_HIT, 1.5F, 0.6F + this.stateTicks * 0.04F);
                if (this.stateTicks >= HOLD) this.burst(level, mob, this.victim);
            }
            default -> {
                if (this.stateTicks == 5) {
                    Vec3 top = this.position().add(0.0, 2.0, 0.0);
                    Vfx.send(level, VfxType.CLASH, top, 0.8F, Vfx.ENDERMAN, 6);
                    this.playSound(SoundEvents.CHAIN_BREAK, 2.0F, 0.7F);
                }
                if (this.stateTicks >= SINK) this.discard();
            }
        }
    }

    private void snap(ServerLevel level) {
        this.playSound(SoundEvents.CHAIN_PLACE, 2.0F, 0.7F);
        double best = Double.MAX_VALUE;
        AABB zone = new AABB(this.position(), this.position()).inflate(RADIUS, 0.0, RADIUS).expandTowards(0.0, 2.4, 0.0);
        for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, zone, other -> EndermanCombat.canHarm(this.owner(), other))) {
            double x = living.getX() - this.getX();
            double z = living.getZ() - this.getZ();
            double reach = RADIUS + living.getBbWidth() * 0.25;
            double distance = x * x + z * z;
            if (distance > reach * reach || distance >= best) continue;
            best = distance;
            this.victim = living;
        }
        if (this.victim == null) {
            this.setState(MISSED);
            return;
        }
        this.victim.stopRiding();
        this.pin = this.victim.position();
        Grip.set(this.victim, MODIFIER, true);
        this.setState(CAUGHT);
    }

    private void burst(ServerLevel level, MutantEnderman mob, LivingEntity victim) {
        Vec3 center = victim.getBoundingBox().getCenter();
        Vfx.send(level, VfxType.SHATTER, center, 1.1F, Vfx.ENDERMAN, 1);
        Vfx.send(level, VfxType.SHAKE, center, 0.8F, Vfx.ENDERMAN, 8);
        this.playSound(SoundEvents.CHAIN_BREAK, 2.5F, 0.5F);
        this.playSound(SoundEvents.AMETHYST_CLUSTER_BREAK, 2.5F, 0.5F);
        this.discard();
        EndermanCombat.hit(mob, victim, ReworkConfig.VOID_CHAINS.damage(1.0), new Vec3(0.0, 0.3, 0.0));
    }

    @Override
    public void remove(RemovalReason reason) {
        if (this.victim != null && !this.isRemoved()) Grip.set(this.victim, MODIFIER, false);
        super.remove(reason);
    }
}
