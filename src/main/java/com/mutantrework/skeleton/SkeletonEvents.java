package com.mutantrework.skeleton;

import com.mutantrework.stage.Stage;
import com.mutantrework.MutantRework;
import com.mutantrework.ReworkConfig;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

@EventBusSubscriber(modid = MutantRework.MOD_ID)
public final class SkeletonEvents {
    private SkeletonEvents() {
    }

    /** A veces aparta el proyectil de un golpe. Escondido no puede: ahi un disparo certero lo descubre. */
    @SubscribeEvent
    static void onImpact(ProjectileImpactEvent event) {
        Projectile projectile = event.getProjectile();
        if (!(projectile.level() instanceof ServerLevel level) || !(event.getRayTraceResult() instanceof EntityHitResult hit)
                || !(HoverPart.whole(hit.getEntity()) instanceof MutantSkeleton mob) || projectile.getOwner() == mob) return;
        SkeletonBrain brain = ReworkedSkeleton.of(mob).mutantrework$brain();
        if (brain == null || Stage.isStart(mob) || brain.stalking || !mob.isAlive()
                || mob.getRandom().nextInt(100) >= ReworkConfig.SKELETON_BLOCK_CHANCE.get()) return;
        event.setCanceled(true);
        projectile.deflect(ProjectileDeflection.REVERSE, mob, projectile.getOwner(), false);
        ReworkedSkeleton.of(mob).mutantrework$parry();
        Vfx.send(level, VfxType.FORGE, hit.getLocation(), 0.8F, Vfx.SKELETON, 1);
        mob.playSound(SoundEvents.SHIELD_BLOCK, 1.5F, 1.2F);
    }

    @SubscribeEvent
    static void onHurt(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof MutantSkeleton mob) || mob.level().isClientSide()) return;
        SkeletonBrain brain = ReworkedSkeleton.of(mob).mutantrework$brain();
        if (brain != null && event.getSource().getEntity() != null) brain.onHurt();
    }
}
