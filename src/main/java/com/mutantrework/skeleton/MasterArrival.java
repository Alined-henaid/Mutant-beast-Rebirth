package com.mutantrework.skeleton;

import com.mutantrework.entity.Flare;
import com.mutantrework.pig.PigEvents;
import com.mutantrework.stage.Stage;
import com.mutantrework.stage.Staged;
import com.mutantrework.stage.WorldStage;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.init.ModEntityTypes;
import fuzs.mutantmonsters.init.ModSoundEvents;
import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** El maestro atrapa la bengala siendo invisible, la apaga, se revela y ruge. */
public final class MasterArrival extends SkeletonAttack {
    /** Mano levantada respecto a los pies, igual que en la pose. */
    public static final double HAND_UP = 4.6;
    public static final double HAND_SIDE = 0.75;
    public static final double HAND_AHEAD = 0.35;
    /** Momentos de CATCH y de HOWL. */
    public static final int FIST = 20;
    public static final int REVEAL = 30;
    public static final int SHOUT = 12;

    @Nullable
    private Flare flare;

    MasterArrival(MutantSkeleton mob, SkeletonBrain brain) {
        super(mob, brain, null, SkeletonAnimations.CATCH);
    }

    /** @return si cabia debajo de la bengala */
    public static boolean arrive(ServerLevel level, Flare flare, Player prey) {
        MutantSkeleton mob = ModEntityTypes.MUTANT_SKELETON_ENTITY_TYPE.value().create(level);
        if (mob == null) return false;
        Vec3 way = ZombieCombat.flat(flare.position(), prey.position(), flare);
        Vec3 left = new Vec3(way.z, 0.0, -way.x);
        Vec3 feet = flare.position().subtract(left.scale(HAND_SIDE)).subtract(way.scale(HAND_AHEAD));
        double ground = ZombieCombat.ground(level, feet.x, flare.getY(), feet.z, 0, 8);
        if (Double.isNaN(ground)) return false;
        float yaw = (float) (Mth.atan2(-way.x, way.z) * Mth.RAD_TO_DEG);
        mob.moveTo(feet.x, ground, feet.z, yaw, 0.0F);
        mob.setYHeadRot(yaw);
        mob.yBodyRot = yaw;
        if (!level.noCollision(mob)) return false;
        // En la primera etapa pelea como el original, que no sabe atrapar la bengala
        if (WorldStage.get(level.getServer()) == Stage.START) mob.getPersistentData().putInt(Staged.TAG, Stage.NETHER.ordinal());
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(mob.blockPosition()), MobSpawnType.EVENT, null);
        SkeletonBrain brain = ReworkedSkeleton.of(mob).mutantrework$brain();
        if (brain != null) {
            brain.caught = flare;
            ReworkedSkeleton.of(mob).mutantrework$setFlag(ReworkedSkeleton.CLOAKED, true);
        }
        level.addFreshEntity(mob);
        if (brain == null) {
            // Con el esqueleto original no hay animacion
            mob.setTarget(prey);
            PigEvents.roar(level, mob);
            return true;
        }
        SkeletonBrain.alert(mob, prey);
        brain.surprised = false;
        Vfx.send(level, VfxType.FLARE_GRIP, flare.position(), left.scale(-0.35).add(0.0, -1.5, 0.0), 0.3F, Vfx.REDSTONE, FIST + 2, null);
        mob.playSound(SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1.6F, 0.6F);
        return true;
    }

    @Override
    int weight(LivingEntity target, double distance) {
        return this.brain.caught != null ? URGENT * 10 : 0;
    }

    @Override
    boolean needsSight() {
        return false;
    }

    @Override
    void start(ServerLevel level) {
        this.flare = this.brain.caught;
        this.brain.caught = null;
        this.brain.surprised = false;
    }

    @Override
    void tick(ServerLevel level, int tick) {
        if (this.animation() == SkeletonAnimations.CATCH) {
            if (tick == FIST) {
                if (this.flare != null) this.flare.snuff();
                this.sound(SoundEvents.ARMOR_EQUIP_CHAIN.value(), 1.6F, 0.6F);
            }
            if (tick == REVEAL) {
                ReworkedSkeleton.of(this.mob).mutantrework$setFlag(ReworkedSkeleton.CLOAKED, false);
                this.sound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.2F, 0.7F);
            }
            if (tick >= SkeletonAnimations.CATCH.duration() - 2) this.play(SkeletonAnimations.HOWL);
            return;
        }
        this.track(tick, 99, 0.0);
        if (tick == SHOUT - 2) {
            this.sound(ModSoundEvents.ENTITY_MUTANT_SKELETON_AMBIENT_SOUND_EVENT.value(), 4.0F, 0.4F);
            this.sound(SoundEvents.RAVAGER_ROAR, 2.5F, 0.6F);
        }
        if (tick == SHOUT || tick == SHOUT + 6 || tick == SHOUT + 12) {
            Vec3 mouth = this.mob.position().add(this.mob.getLookAngle().scale(0.6)).add(0.0, 3.2, 0.0);
            Vfx.send(level, VfxType.HOWL, mouth, this.mob.position().subtract(mouth), 9.0F, Vfx.SKELETON, 16, this.mob);
        }
        if (tick == SHOUT) PigEvents.roar(level, this.mob);
    }

    @Override
    void stop() {
        if (this.flare != null) this.flare.snuff();
        this.flare = null;
        ReworkedSkeleton.of(this.mob).mutantrework$setFlag(ReworkedSkeleton.CLOAKED, false);
    }
}
