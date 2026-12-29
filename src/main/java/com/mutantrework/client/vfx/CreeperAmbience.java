package com.mutantrework.client.vfx;

import com.mutantrework.MutantRework;
import com.mutantrework.creeper.CreeperAction;
import com.mutantrework.creeper.CreeperDeath;
import com.mutantrework.creeper.ReworkedCreeper;
import com.mutantrework.entity.EnergySphere;
import com.mutantrework.entity.RepairTorch;
import com.mutantrework.vfx.Vfx;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Vapor, chispas, pisadas y piezas sueltas del creeper mutante y sus aparatos. Solo cliente. */
@EventBusSubscriber(modid = MutantRework.MOD_ID, value = Dist.CLIENT)
public final class CreeperAmbience {
    private static final double RANGE_SQR = 40.0 * 40.0;
    private static final int STEAM = 0xDADADA;
    private static final int SOOT = 0x232326;

    private CreeperAmbience() {
    }

    @SubscribeEvent
    static void onTick(EntityTickEvent.Post event) {
        Entity entity = event.getEntity();
        if (!(entity.level() instanceof ClientLevel level)) return;
        if (entity instanceof MutantCreeper mob) {
            MinigunSound.update(mob);
            if (isNear(mob)) creeper(level, mob);
        } else if (entity instanceof EnergySphere sphere) {
            spiral(level, sphere.center(), EnergySphere.RADIUS, 3.0F, 0.0F);
        } else if (entity instanceof RepairTorch torch) {
            torch(level, torch);
        }
    }

    private static boolean isNear(Entity entity) {
        return net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(entity.position()) < RANGE_SQR;
    }

    private static void creeper(ClientLevel level, MutantCreeper mob) {
        ReworkedCreeper creeper = ReworkedCreeper.of(mob);
        int phase = creeper.mutantrework$phase();
        if (phase == 0) return;
        RandomSource random = level.random;
        if (mob.deathTime > 0) {
            dying(level, mob, random);
            return;
        }
        // Al recibir un golpe: chispas y a veces un tornillo
        if (mob.hurtTime == mob.hurtDuration - 1 && mob.hurtTime > 0) {
            CreeperEffects.sparks(level, at(mob, random.nextGaussian() * 0.4, random.nextGaussian() * 0.4, 1.8), new Vec3(0.0, 1.0, 0.0), phase == 1 ? 5 : 12, 0.2, 0xFF9A3A);
            if (phase > 1 && random.nextInt(3) == 0) nut(level, at(mob, 0.3, 0.0, 2.0), random);
        }
        footsteps(level, mob, phase, random);
        CreeperAction action = creeper.mutantrework$action();
        action(level, mob, action, creeper.mutantrework$actionTick(), random);
        if (phase < 2) return;

        // Con placas rotas, chispas azules en el punto debil
        if (mob.tickCount % 12 == 0) {
            int side = random.nextInt(4);
            if (creeper.mutantrework$plate(side) == 0) {
                Vec3 weak = side == 0 ? at(mob, 0.7, 0.0, 1.9) : side == 1 ? at(mob, -0.8, 0.0, 2.0) : at(mob, 0.0, side == 2 ? 0.6 : -0.6, 2.0);
                CreeperEffects.sparks(level, weak, Vec3.ZERO, 3, 0.1, 0x7FC8FF);
            }
        }
        if (phase < 3) return;
        if (mob.tickCount % 4 == 0) {
            float side = mob.tickCount % 8 == 0 ? 0.35F : -0.35F;
            steam(at(mob, -0.55, side, 3.2), 0.07, 0.6F, random);
        }
        if (random.nextInt(60) == 0) {
            VfxManager.add(new HunterEffects.Arcs(level, mob, 0.7F, Vfx.REDSTONE, 8));
        }
        if (random.nextInt(500) == 0) nut(level, at(mob, 0.6, 0.2, 3.1), random);
        if (mob.getHealth() < mob.getMaxHealth() * 0.15F) {
            if (mob.tickCount % 3 == 0) VfxManager.smoke(at(mob, -0.3, 0.0, 2.6), 0.0, 0.07, 0.0, SOOT, 1.1F, 32);
            if (mob.tickCount % 8 == 0) VfxManager.debris(at(mob, 0.1, 0.4, 1.0), 0.0, 0.0, 0.0, 0x0C0C0E, 0.1F, 24);
        }
    }

    private static void action(ClientLevel level, MutantCreeper mob, CreeperAction action, int tick, RandomSource random) {
        switch (action) {
            case SILO, STICKY, DRILL, DRONES, TORCHES -> {
                if (tick > 2 && tick < 14) steam(at(mob, -0.8, random.nextGaussian() * 0.25, 2.5), 0.1, 0.7F, random);
            }
            case PISTON -> {
                if (tick < 10) {
                    for (int side = -1; side <= 1; side += 2) steam(at(mob, 0.3, side * 0.4, 2.7), 0.02, 0.5F, random);
                }
                if (tick == 6) VfxManager.add(new CreeperEffects.Stamp(level, at(mob, 1.5, 0.0, 2.9), null, 0.2F, 0.7F, 0xFFFFFF, 0xFFD9C2, 6, VfxDraw.CROSS));
            }
            case DIZZY -> {
                // Tuercas y estrellas en circulo
                double angle = tick * 0.55;
                Vec3 head = at(mob, 0.7, 0.0, 3.5);
                for (int i = 0; i < 3; i++) {
                    double turn = angle + i * Mth.TWO_PI / 3.0;
                    VfxManager.glow(head.add(Math.cos(turn) * 0.7, 0.0, Math.sin(turn) * 0.7), Vec3.ZERO, i == 0 ? 0xC98A5A : 0xFFE27A, 0.28F, 3);
                }
                if (tick == 21) CreeperEffects.sparks(level, head, new Vec3(0.0, 1.0, 0.0), 6, 0.15, 0xE8ECF0);
            }
            case CROUCH, AIRBORNE -> {
                if (action == CreeperAction.AIRBORNE && mob.getDeltaMovement().y < -0.1 || random.nextBoolean()) {
                    for (int i = 0; i < 4; i++) {
                        Vec3 foot = at(mob, i < 2 ? 1.3 : -1.2, i % 2 == 0 ? 0.8 : -0.8, 0.15);
                        VfxManager.glow(foot, new Vec3(0.0, -0.08, 0.0), i % 2 == 0 ? 0xFF5A1A : Vfx.REDSTONE, 0.35F, 8);
                    }
                }
            }
            case ROLL -> {
                if (tick < 28) {
                    steam(at(mob, 0.7, random.nextGaussian() * 0.4, 1.8), 0.03, 0.6F, random);
                    VfxManager.glow(at(mob, 0.6, 0.0, 1.9), Vec3.ZERO, Vfx.REDSTONE, 0.5F + tick * 0.03F, 3);
                }
            }
            case REVEAL, OVERLOAD -> {
                // Trozos de piel que caen ardiendo
                if (tick < CreeperAction.TEAR_START || tick > CreeperAction.TEAR_START + CreeperAction.TEAR_TICKS) return;
                for (int i = VfxManager.amount(2.5F); i > 0; i--) {
                    Vec3 from = at(mob, 0.2 + random.nextGaussian() * 0.5, -0.3 + random.nextGaussian() * 0.5, 0.8 + random.nextDouble() * 2.2);
                    VfxManager.debris(from, random.nextGaussian() * 0.03, 0.02, random.nextGaussian() * 0.03,
                            VfxDraw.mix(0x3F7A2E, 0x1A1410, random.nextFloat()), 0.12F + random.nextFloat() * 0.12F, 34);
                    VfxManager.spark(from, random.nextGaussian() * 0.03, 0.05, random.nextGaussian() * 0.03, 0xFF8A2A, 0.12F, 16);
                }
                if (tick % 3 == 0) VfxManager.smoke(at(mob, 0.0, random.nextGaussian() * 0.4, 2.0), 0.0, 0.06, 0.0, SOOT, 0.9F, 26);
            }
            case NONE -> {
                // Si lleva un rato quieto se le escapa el vapor
                if ((mob.tickCount + mob.getId() * 37) % 260 == 205 && mob.walkAnimation.speed() < 0.1F && !mob.isAggressive()) {
                    for (int i = 0; i < 6; i++) steam(at(mob, 0.2, -0.5, 2.6), 0.03, 0.6F, random);
                    level.playLocalSound(mob, SoundEvents.FIRE_EXTINGUISH, mob.getSoundSource(), 0.4F, 1.6F);
                }
            }
            default -> {
            }
        }
    }

    /** Cada apoyo de las patas de delante deja una huella. */
    private static void footsteps(ClientLevel level, MutantCreeper mob, int phase, RandomSource random) {
        if (!mob.onGround() || mob.walkAnimation.speed() < 0.25F) return;
        float now = mob.walkAnimation.position() * Mth.PI / 4.0F;
        int step = Mth.floor(now / Mth.PI);
        if (step == Mth.floor((now - mob.walkAnimation.speed() * Mth.PI / 4.0F) / Mth.PI)) return;
        double side = step % 2 == 0 ? 0.85 : -0.85;
        Vec3 foot = at(mob, 1.4, side, 0.1);
        CreeperEffects.scorch(level, foot, Vec3.directionFromRotation(0.0F, mob.yBodyRot), 0.38F, 0x1A1614, 60);
        BurstEffects.smoke(level, foot, 3, 0.4, 0.6F, 0.01);
        if (phase < 2) return;
        steam(at(mob, 1.2, side, 1.2), 0.02, 0.45F, random);
        level.playLocalSound(foot.x, foot.y, foot.z, SoundEvents.PISTON_CONTRACT, mob.getSoundSource(), 0.25F, 1.5F, false);
    }

    private static void dying(ClientLevel level, MutantCreeper mob, RandomSource random) {
        float t = (float) mob.deathTime / CreeperDeath.TICKS;
        if (mob.deathTime > CreeperDeath.TICKS - CreeperDeath.HUSH) return;
        Vec3 core = at(mob, 0.5, 0.0, 1.9);
        spiral(level, core, 9.0F, 3.0F + 4.0F * t, 0.5F);
        VfxManager.glow(core, Vec3.ZERO, VfxDraw.mix(Vfx.REDSTONE, 0xFFFFFF, t), 0.8F + 1.8F * t, 3);
        // Anillos que se cierran
        if (mob.deathTime % 14 == 1) {
            VfxManager.add(new CreeperEffects.Stamp(level, core, new Vec3(random.nextGaussian() * 0.3, 1.0, random.nextGaussian() * 0.3), 6.0F, 0.3F,
                    0x5A0A08, 0xFFD9C2, 14, VfxDraw.RING));
        }
        if (mob.deathTime % 9 == 0) CreeperEffects.sparks(level, core, new Vec3(0.0, 1.0, 0.0), 8, 0.25, 0xFF9A3A);
        if (mob.deathTime % 6 == 0) VfxManager.add(new CreeperEffects.Arc(level, core, BurstEffects.sphere(random).scale(1.4), 0.2F, Vfx.REDSTONE, 5));
    }

    /** Polvo que entra girando hacia un punto: muestra hacia donde tira. */
    private static void spiral(ClientLevel level, Vec3 center, float radius, float count, float white) {
        RandomSource random = level.random;
        for (int i = VfxManager.amount(count); i > 0; i--) {
            double angle = random.nextDouble() * Mth.TWO_PI;
            double distance = radius * (0.5 + random.nextDouble() * 0.5);
            Vec3 out = new Vec3(Math.cos(angle) * distance, random.nextDouble() * 1.5 - 1.2, Math.sin(angle) * distance);
            Vec3 turn = new Vec3(-out.z, 0.0, out.x).scale(0.035);
            Vec3 motion = out.scale(-0.075).add(turn);
            VfxManager.glow(center.add(out), motion, VfxDraw.mix(Vfx.REDSTONE, 0xFFD9C2, random.nextFloat() * (0.4F + white)), 0.16F, 13);
        }
    }

    private static void torch(ClientLevel level, RepairTorch torch) {
        if (torch.light(0.0F) < 0.5F || torch.owner() == null) return;
        RandomSource random = level.random;
        Vec3 from = torch.getBoundingBox().getCenter();
        Vec3 to = torch.owner().position().add(0.0, torch.owner().getBbHeight() * 0.55, 0.0);
        if (torch.tickCount % 2 == 0) {
            Vec3 at = from.lerp(to, 0.2 + random.nextDouble() * 0.7).add(BurstEffects.sphere(random).scale(0.3));
            VfxManager.glow(at, new Vec3(0.0, 0.01, 0.0), 0xFFC04D, 0.12F, 14);
        }
        if (torch.tickCount % 14 == torch.getId() % 14) {
            Vec3 at = to.add(from.subtract(to).normalize().scale(0.9)).add(0.0, random.nextGaussian() * 0.4, 0.0);
            VfxManager.add(new CreeperEffects.Stamp(level, at, null, 0.25F, 0.4F, 0xFFC04D, 0xFFE2A0, 14, VfxDraw.CROSS));
        }
    }

    private static void nut(ClientLevel level, Vec3 pos, RandomSource random) {
        VfxManager.add(new PartEffect(level, pos, new Vec3(random.nextGaussian() * 0.08, 0.2, random.nextGaussian() * 0.08), PartEffect.NUT, 60));
    }

    private static void steam(Vec3 pos, double rise, float size, RandomSource random) {
        VfxManager.smoke(pos, random.nextGaussian() * 0.02, rise + random.nextDouble() * 0.03, random.nextGaussian() * 0.02, STEAM, size, 16);
    }

    /** Punto relativo al cuerpo: adelante, derecha y arriba, en bloques. */
    private static Vec3 at(MutantCreeper mob, double forward, double right, double up) {
        float yaw = mob.yBodyRot * Mth.DEG_TO_RAD;
        double sin = Mth.sin(yaw);
        double cos = Mth.cos(yaw);
        return mob.position().add(-sin * forward - cos * right, up, cos * forward - sin * right);
    }
}
