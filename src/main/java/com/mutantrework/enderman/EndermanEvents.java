package com.mutantrework.enderman;

import com.mutantrework.stage.WorldStage;
import com.mutantrework.stage.Stage;
import com.mutantrework.MutantRework;
import com.mutantrework.ReworkConfig;
import com.mutantrework.entity.Rift;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import fuzs.mutantmonsters.world.entity.mutant.MutantEnderman;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrownEnderpearl;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.Map;
import java.util.WeakHashMap;

@EventBusSubscriber(modid = MutantRework.MOD_ID)
public final class EndermanEvents {
    private static final double RIFT_SPACING = 96.0;
    /** Desde donde se disparo cada proyectil. Solo hilo del servidor. */
    private static final Map<Projectile, Vec3> SHOT_FROM = new WeakHashMap<>();
    /** Ya devueltos: el portal no los vuelve a tocar al salir. */
    private static final Map<Projectile, Boolean> RETURNED = new WeakHashMap<>();

    private EndermanEvents() {
    }

    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        if (event.getEntity() instanceof Projectile projectile && !event.loadedFromDisk() && projectile.getOwner() != null) {
            SHOT_FROM.put(projectile, projectile.getOwner().getBoundingBox().getCenter());
        }
    }

    /** Con senuelos en pie no le afecta nada. */
    @SubscribeEvent
    static void onIncoming(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof MutantEnderman mob) || !mob.isAlive() || !(mob.level() instanceof ServerLevel level)) return;
        ReworkedEnderman state = ReworkedEnderman.of(mob);
        EndermanBrain brain = state.mutantrework$brain();
        if (brain == null || !state.mutantrework$has(ReworkedEnderman.SHIELDED)
                || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        event.setCanceled(true);
        Entity direct = event.getSource().getDirectEntity();
        if (direct != null) brain.showShield(level, direct.getEyePosition());
    }

    // --- Portal de regreso ---

    @SubscribeEvent(priority = EventPriority.LOW)
    static void onImpact(ProjectileImpactEvent event) {
        if (!ReworkConfig.ENDERMAN_RETURN.get() || !(event.getRayTraceResult() instanceof EntityHitResult hit)
                || !(hit.getEntity() instanceof MutantEnderman mob) || !mob.isAlive() || !(mob.level() instanceof ServerLevel level)
                || ReworkedEnderman.of(mob).mutantrework$brain() == null) return;
        Projectile projectile = event.getProjectile();
        if (RETURNED.containsKey(projectile)) {
            event.setCanceled(true);
            return;
        }
        if (projectile.getOwner() == mob) return;
        event.setCanceled(true);
        giveBack(level, mob, projectile);
    }

    /** El mismo proyectil, con su dano y sus efectos, hacia donde estaba quien lo disparo. */
    private static void giveBack(ServerLevel level, MutantEnderman mob, Projectile projectile) {
        RETURNED.put(projectile, true);
        Vec3 motion = projectile.getDeltaMovement();
        Vec3 goal = SHOT_FROM.get(projectile);
        if (goal == null) goal = projectile.getOwner() != null ? projectile.getOwner().getBoundingBox().getCenter() : projectile.position().subtract(motion.scale(10.0));
        // Sale justo delante del cuerpo
        Vec3 center = new Vec3(mob.getX(), projectile.getY(), mob.getZ());
        Vec3 way = goal.subtract(center);
        double length = way.length();
        if (length < 1.0E-4) return;
        way = way.scale(1.0 / length);
        Vec3 exit = center.add(way.scale(mob.getBbWidth() * 0.5 + 0.5));
        double speed = Math.max(0.6, motion.length());
        double time = goal.distanceTo(exit) / speed;
        projectile.setPos(exit);
        projectile.setDeltaMovement(way.scale(speed).add(0.0, 0.5 * projectile.getGravity() * time, 0.0));
        projectile.hasImpulse = true;
        projectile.hurtMarked = true;
        // El tridente y la perla siguen siendo de su dueno
        if (!(projectile instanceof ThrownTrident) && !(projectile instanceof ThrownEnderpearl)) projectile.setOwner(mob);
        Vfx.send(level, VfxType.RETURN_PORTAL, exit, way, 0.5F, Vfx.ENDERMAN, 24, projectile);
        mob.playSound(SoundEvents.ENDER_EYE_DEATH, 1.2F, 1.4F);
    }

    // --- Aparicion ---

    /** El que aparece solo llega por un agujero negro. Con quimico X o comando aparece como siempre; el huevo del Nether tambien abre uno (MutantEgg). */
    @SubscribeEvent
    static void onSpawn(FinalizeSpawnEvent event) {
        if (event.getSpawnType() != MobSpawnType.NATURAL || !(event.getEntity() instanceof MutantEnderman mob)
                || !ReworkConfig.ENDERMAN_REWORK.get() || !ReworkConfig.ENDERMAN_RIFT.get()
                || WorldStage.get(event.getLevel().getLevel().getServer()) == Stage.START) return;
        event.setSpawnCancelled(true);
        ServerLevel level = event.getLevel().getLevel();
        if (!level.getEntitiesOfClass(Rift.class, mob.getBoundingBox().inflate(RIFT_SPACING)).isEmpty()) return;
        level.addFreshEntity(new Rift(level, mob.position()));
    }
}
