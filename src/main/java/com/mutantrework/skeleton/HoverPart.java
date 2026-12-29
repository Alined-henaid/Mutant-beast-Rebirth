package com.mutantrework.skeleton;

import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.entity.PartEntity;
import org.jetbrains.annotations.Nullable;

/**
 * El juego busca a quien da un proyectil desde 4 bloques por debajo de el, en tramos de 16. Con las botas en alto la posicion
 * del esqueleto puede caer en el tramo de abajo y las flechas lo atravesarian. Solo entonces esta parte recibe el golpe por el.
 * Solo existe en el servidor.
 */
public final class HoverPart extends PartEntity<MutantSkeleton> {
    public HoverPart(MutantSkeleton mob) {
        super(mob);
        this.noPhysics = true;
        this.blocksBuilding = false;
    }

    /** Cada tick, con la caja del cuerpo ya elevada. */
    public void follow() {
        MutantSkeleton mob = this.getParent();
        this.setPosRaw(mob.getX(), mob.getY() + Hover.lift(mob), mob.getZ());
        this.setBoundingBox(mob.getBoundingBox());
        this.setOldPosAndRot();
    }

    /** El esqueleto entero, si es su parte. */
    @Nullable
    public static Entity whole(@Nullable Entity entity) {
        return entity instanceof HoverPart part ? part.getParent() : entity;
    }

    @Override
    public boolean isPickable() {
        MutantSkeleton mob = this.getParent();
        AABB box = mob.getBoundingBox();
        return mob.isPickable() && Hover.lift(mob) > 0.0
                && SectionPos.posToSectionCoord(mob.getY()) < SectionPos.posToSectionCoord(box.maxY - 4.0);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return this.getParent().hurt(source, amount);
    }

    @Override
    public boolean is(Entity entity) {
        return this == entity || this.getParent() == entity;
    }

    /** El cuerpo ya la recibe. */
    @Override
    public boolean ignoreExplosion(Explosion explosion) {
        return true;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
}
