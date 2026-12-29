package com.mutantrework.client.vfx;

import com.mutantrework.MutantRework;
import com.mutantrework.client.enderman.EndermanMemory;
import com.mutantrework.enderman.EndermanAction;
import com.mutantrework.enderman.EndermanDeath;
import com.mutantrework.enderman.ReworkedEnderman;
import com.mutantrework.entity.Impostor;
import com.mutantrework.entity.Rift;
import com.mutantrework.entity.VoidArm;
import com.mutantrework.vfx.Vfx;
import fuzs.mutantmonsters.world.entity.mutant.MutantEnderman;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Gotas, humo, pixeles y lo que se tragan la boca y el agujero negro del Enderman mutante. Solo cliente. */
@EventBusSubscriber(modid = MutantRework.MOD_ID, value = Dist.CLIENT)
public final class EndermanAmbience {
    private static final double RANGE_SQR = 40.0 * 40.0;
    private static final int DARK = 0x1A0026;
    private static final int LEAF = 0x4E7A35;
    private static final int DUST = 0x9A8F80;

    private EndermanAmbience() {
    }

    @SubscribeEvent
    static void onTick(EntityTickEvent.Post event) {
        Entity entity = event.getEntity();
        if (!(entity.level() instanceof ClientLevel level)) return;
        if (entity instanceof MutantEnderman mob) {
            if (isNear(mob)) enderman(level, mob, level.random);
        } else if (entity instanceof Rift rift) {
            if (isNear(rift)) rift(rift, level.random);
        } else if (entity instanceof Impostor copy) {
            if (isNear(copy)) copy(copy, level.random);
        } else if (entity instanceof VoidArm arm && arm.kind() == VoidArm.KIDNAP && arm.isInWater()) {
            RandomSource random = level.random;
            for (int i = 0; i < 4; i++) {
                double angle = arm.tickCount * 0.5 + i * Mth.HALF_PI;
                level.addParticle(ParticleTypes.BUBBLE, arm.getX() + Math.cos(angle) * 1.2, arm.getY() + random.nextGaussian() * 0.5, arm.getZ() + Math.sin(angle) * 1.2,
                        -Math.sin(angle) * 0.2, 0.1, Math.cos(angle) * 0.2);
            }
        }
    }

    private static boolean isNear(Entity entity) {
        return Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(entity.position()) < RANGE_SQR;
    }

    private static void enderman(ClientLevel level, MutantEnderman mob, RandomSource random) {
        ReworkedEnderman enderman = ReworkedEnderman.of(mob);
        if (!enderman.mutantrework$has(ReworkedEnderman.ACTIVE)) return;
        EndermanMemory memory = EndermanMemory.of(mob);
        if (mob.deathTime > 0) {
            if (mob.deathTime < EndermanDeath.SNAP) loose(mob, 1.0F, random);
            return;
        }
        int tick = enderman.mutantrework$actionTick();
        switch (enderman.mutantrework$action()) {
            case EMERGE -> {
                // Jirones negros que se despegan
                for (int i = VfxManager.amount(2.0F); i > 0; i--) {
                    Vec3 at = mob.position().add(random.nextGaussian() * 0.8, 1.0 + random.nextDouble() * 3.0, random.nextGaussian() * 0.8);
                    VfxManager.smoke(at, random.nextGaussian() * 0.03, -0.02, random.nextGaussian() * 0.03, DARK, 0.8F, 18);
                }
            }
            case FIST -> {
                if (tick > 4 && tick < 20) drip(memory.hands[enderman.mutantrework$arm()], random);
            }
            case PORTALS -> drip(memory.hands[random.nextInt(4)], random);
            case CHAINS -> {
                if (tick % 3 != 0) return;
                int arm = Mth.clamp((tick - EndermanAction.CHAINS_START) / EndermanAction.CHAINS_EVERY, 0, 3);
                Vec3 hand = memory.hands[arm];
                if (hand != null) VfxManager.smoke(new Vec3(hand.x, mob.getY() + 0.1, hand.z), 0.0, 0.03, 0.0, Vfx.ENDERMAN, 0.5F, 14);
            }
            case ROAR -> roar(level, mob, memory, tick, random);
            default -> {
            }
        }
        if (enderman.mutantrework$has(ReworkedEnderman.SHIELDED) && mob.tickCount % 3 == 0) loose(mob, 0.5F, random);
    }

    private static void drip(Vec3 hand, RandomSource random) {
        if (hand == null) return;
        VfxManager.spark(hand.add(random.nextGaussian() * 0.12, -0.1, random.nextGaussian() * 0.12), 0.0, -0.05, 0.0,
                random.nextInt(3) == 0 ? Vfx.VOID : Vfx.ENDERMAN, 0.16F, 16);
    }

    private static void roar(ClientLevel level, MutantEnderman mob, EndermanMemory memory, int tick, RandomSource random) {
        Vec3 mouth = memory.mouth == null ? mob.getEyePosition() : memory.mouth;
        if (tick < EndermanAction.ROAR_CUT) {
            for (int i = VfxManager.amount(4.0F); i > 0; i--) pull(mouth, 5.0, i % 3 == 0 ? DUST : i % 3 == 1 ? Vfx.VOID : Vfx.ENDERMAN, 0.2F, 11, random);
            return;
        }
        if (tick < EndermanAction.ROAR_SCREAM) return;
        if (tick < EndermanAction.ROAR_END) {
            loose(mob, 1.5F, random);
            // Entre onda y onda, anillos en cono desde la boca
            int since = (tick - EndermanAction.ROAR_SCREAM) % EndermanAction.ROAR_WAVE;
            if (since > 5 && since % 5 == 0 && memory.front != null) {
                Vec3 way = memory.front.subtract(mouth);
                if (way.lengthSqr() < 1.0E-4) return;
                way = way.normalize();
                for (int i = 0; i < 3; i++) {
                    VfxManager.add(new CreeperEffects.Stamp(level, mouth.add(way.scale(0.8 + i * 1.3)), way, 0.3F + 0.4F * i, 0.8F + 0.8F * i, Vfx.VOID, Vfx.ENDERMAN, 7, VfxDraw.RING));
                }
            }
            return;
        }
        if (tick % 2 == 0) VfxManager.smoke(mouth, random.nextGaussian() * 0.02, 0.04, random.nextGaussian() * 0.02, 0x6A2A9A, 0.7F, 22);
    }

    /** Pixeles que se despegan del aire alrededor. */
    private static void loose(MutantEnderman mob, float count, RandomSource random) {
        for (int i = VfxManager.amount(count); i > 0; i--) {
            Vec3 out = new Vec3(random.nextGaussian(), random.nextGaussian() * 0.8, random.nextGaussian());
            if (out.lengthSqr() < 1.0E-4) continue;
            out = out.normalize();
            Vec3 at = mob.position().add(0.0, 2.0, 0.0).add(out.scale(1.4));
            VfxManager.debris(at, out.x * 0.05, 0.04 + out.y * 0.03, out.z * 0.05, random.nextBoolean() ? DARK : Vfx.ENDERMAN, 0.14F, 16);
        }
    }

    /** Algo que cae girando hacia ese punto. */
    private static void pull(Vec3 center, double radius, int color, float size, int life, RandomSource random) {
        double angle = random.nextDouble() * Mth.TWO_PI;
        double distance = radius * (0.5 + random.nextDouble() * 0.5);
        Vec3 out = new Vec3(Math.cos(angle) * distance, (random.nextDouble() - 0.6) * radius * 0.6, Math.sin(angle) * distance);
        Vec3 motion = out.scale(-1.0 / life).add(new Vec3(-out.z, 0.0, out.x).scale(0.03));
        VfxManager.glow(center.add(out), motion, color, size, life);
    }

    private static void rift(Rift rift, RandomSource random) {
        if (rift.isOpen() || rift.gaze < 0.08F) return;
        float power = rift.gaze * (0.25F + 0.75F * rift.spin);
        for (int i = VfxManager.amount(3.0F * power); i > 0; i--) {
            pull(rift.position(), 2.5 + 4.0 * rift.gaze, i % 3 == 0 ? LEAF : i % 3 == 1 ? DUST : Vfx.ENDERMAN, 0.18F, 16, random);
        }
    }

    private static void copy(Impostor copy, RandomSource random) {
        if (copy.swingTime == 1) {
            Vec3 at = copy.getEyePosition().add(copy.getViewVector(1.0F).scale(0.8)).add(0.0, -0.4, 0.0);
            for (int i = 0; i < 5; i++) VfxManager.glow(at.add(random.nextGaussian() * 0.3, random.nextGaussian() * 0.2, random.nextGaussian() * 0.3), Vec3.ZERO, i % 2 == 0 ? 0x9A96A4 : Vfx.ENDERMAN, 0.2F, 7);
        }
        if (copy.onGround() && copy.tickCount % 6 == 0 && copy.walkAnimation.speed() > 0.15F) {
            for (int i = 0; i < 3; i++) {
                VfxManager.debris(copy.position().add(random.nextGaussian() * 0.12, 0.05, random.nextGaussian() * 0.12), 0.0, 0.03, 0.0, Vfx.ENDERMAN, 0.12F, 20);
            }
        }
    }
}
