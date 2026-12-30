package com.mutantrework.creeper;

import com.mutantrework.ModSounds;
import com.mutantrework.MutantRework;
import com.mutantrework.ReworkConfig;
import com.mutantrework.entity.GunBullet;
import com.mutantrework.stage.Stage;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/** Se planta, saca una ametralladora de cada pata delantera y otra de cada hombro, y barre la zona. Cubrirse sirve, salvo tras madera. */
public final class Guns extends CreeperAttack {
    private static final TagKey<Block> BREAKABLE = TagKey.create(Registries.BLOCK, MutantRework.id("gun_breakable"));
    /** La de una flecha de vanilla con el arco tensado del todo. */
    private static final double SPEED = 3.0;
    private static final double SPREAD = 0.055;
    /** Boca de las de los hombros, ya agachado. */
    private static final double SHOULDER_FRONT = 1.35;
    private static final double SHOULDER_UP = 2.0;
    private static final double SHOULDER_SIDE = 0.75;
    private static final int COLOR = 0xD08CFF;

    /** Balas recibidas por cada bloque de madera en esta rafaga. */
    private final Map<BlockPos, Integer> wood = new HashMap<>();

    /** Ha disparado y aun no ha sonado el final de la rafaga. */
    private boolean firing;

    Guns(MutantCreeper mob, CreeperBrain brain) {
        super(mob, brain, ReworkConfig.GUNS, CreeperAction.GUNS);
    }

    @Override
    boolean allowed(Stage stage) {
        return stage == Stage.END;
    }

    @Override
    int weight(@Nullable LivingEntity target, double distance, boolean sight) {
        return this.brain.phase() >= 2 && distance > 5.0 && distance < 36.0 && sight ? 26 : 0;
    }

    @Override
    void start(ServerLevel level) {
        this.wood.clear();
        this.brain.orbit.raise();
        this.sound(SoundEvents.PISTON_EXTEND, 2.0F, 0.6F);
        this.sound(SoundEvents.IRON_DOOR_OPEN, 1.6F, 0.6F);
        if (this.target != null) {
            Vfx.send(level, VfxType.SIGHT_LINE, this.mob.position(), new Vec3(this.target.getId(), 0.0, 0.0), 0.05F, Vfx.REDSTONE,
                    CreeperAction.GUNS_FIRE, this.mob);
        }
    }

    @Override
    void tick(ServerLevel level, int tick) {
        // El cambio de fase no espera a que se vacien los cargadores
        if (this.brain.wantedPhase() > this.brain.phase() || !CreeperCombat.canHarm(this.mob, this.target) && tick < CreeperAction.GUNS_END) {
            this.finish();
            return;
        }
        this.mob.setDeltaMovement(0.0, Math.min(0.0, this.mob.getDeltaMovement().y), 0.0);
        this.face(tick < CreeperAction.GUNS_FIRE ? 12.0 : 5.0);
        if (tick == 12) this.sound(SoundEvents.CROSSBOW_LOADING_END.value(), 2.0F, 0.6F);
        if (tick == CreeperAction.GUNS_END) this.brain.orbit.lower();
        if (tick == CreeperAction.GUNS_END) this.cease();
        if (tick == CreeperAction.GUNS_END) this.sound(SoundEvents.FIRE_EXTINGUISH, 1.4F, 0.8F);
        if (tick < CreeperAction.GUNS_FIRE || tick >= CreeperAction.GUNS_END || tick % 2 != 0) return;
        // Por turnos y en diagonal: una pata y el hombro contrario
        int side = tick % 4 == 0 ? 1 : -1;
        this.shoot(level, this.at(1.45, 0.85), 0.42 * side);
        this.shoot(level, this.at(SHOULDER_FRONT, SHOULDER_UP), -SHOULDER_SIDE * side);
    }

    /** @param side bloques a su derecha o a su izquierda */
    private void shoot(ServerLevel level, Vec3 middle, double side) {
        Vec3 front = Vec3.directionFromRotation(0.0F, this.mob.yBodyRot);
        Vec3 from = middle.add(front.z * side, 0.0, -front.x * side);
        Vec3 center = this.target.getBoundingBox().getCenter();
        // Apunta por donde mira el cuerpo: correr de lado lo deja atras
        double flat = Math.max(1.0, center.subtract(from).horizontalDistance());
        Vec3 way = new Vec3(front.x * flat, center.y - from.y, front.z * flat).normalize();
        RandomSource random = this.mob.getRandom();
        way = way.add(random.nextGaussian() * SPREAD, random.nextGaussian() * SPREAD * 0.7, random.nextGaussian() * SPREAD).normalize();
        level.addFreshEntity(new GunBullet(this.mob, this, from, way.scale(SPEED), this.config.damage(1.0)));
        Vfx.send(level, VfxType.MUZZLE, from, way, 0.35F, COLOR, 1, null);
        this.firing = true;
    }

    /** Una bala ha dado en ese bloque. */
    public void chip(ServerLevel level, BlockPos pos) {
        int limit = ReworkConfig.GUN_WOOD_HITS.get();
        BlockState state = level.getBlockState(pos);
        if (limit <= 0 || !state.is(BREAKABLE) || state.hasBlockEntity() || !level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)
                || !CommonHooks.canEntityDestroy(level, pos, this.mob)) return;
        int hits = this.wood.merge(pos, 1, Integer::sum);
        if (hits >= limit) {
            this.wood.remove(pos);
            level.destroyBlockProgress(id(pos), pos, -1);
            level.destroyBlock(pos, false, this.mob);
        } else {
            level.destroyBlockProgress(id(pos), pos, hits * 10 / limit);
        }
    }

    /** Las grietas van por entidad: cada bloque necesita un numero propio que no sea el de ninguna. */
    private static int id(BlockPos pos) {
        return pos.hashCode() | Integer.MIN_VALUE;
    }

    private void cease() {
        if (!this.firing) return;
        this.firing = false;
        this.mob.playSound(ModSounds.MINIGUN_FINISH.get(), 2.0F, 1.0F);
    }

    @Override
    void stop() {
        this.cease();
        this.brain.orbit.lower();
        if (this.mob.level() instanceof ServerLevel level) {
            for (BlockPos pos : this.wood.keySet()) level.destroyBlockProgress(id(pos), pos, -1);
        }
        this.wood.clear();
    }
}
