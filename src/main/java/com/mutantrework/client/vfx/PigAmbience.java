package com.mutantrework.client.vfx;

import com.mutantrework.MutantRework;
import com.mutantrework.entity.CallBeacon;
import com.mutantrework.entity.Flare;
import com.mutantrework.entity.PigHunter;
import com.mutantrework.entity.PigTrap;
import com.mutantrework.entity.RiderBolt;
import com.mutantrework.pig.PigAction;
import com.mutantrework.pig.PigCombat;
import com.mutantrework.pig.ReworkedPig;
import com.mutantrework.pig.RiderRole;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.zombie.ZombieCombat;
import fuzs.mutantmonsters.world.entity.mutant.SpiderPig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Huellas, humo y brillos continuos de los cerdos cazadores y sus cosas. Solo cliente. */
@EventBusSubscriber(modid = MutantRework.MOD_ID, value = Dist.CLIENT)
public final class PigAmbience {
    private PigAmbience() {
    }

    @SubscribeEvent
    static void onTick(EntityTickEvent.Post event) {
        Entity entity = event.getEntity();
        if (!(entity.level() instanceof ClientLevel level)) return;
        RandomSource random = level.random;
        if (entity instanceof SpiderPig pig) {
            if (isNear(pig, 40.0)) pig(level, pig, ReworkedPig.of(pig), random);
        } else if (entity instanceof PigHunter rider) {
            if (rider.getVehicle() == null && isNear(rider, 48.0)) runner(rider, random);
        } else if (entity instanceof Flare flare) {
            if (isNear(flare, 128.0)) flare(level, flare, random);
        } else if (entity instanceof RiderBolt bolt) {
            if (isNear(bolt, 64.0)) bolt(level, bolt, random);
        } else if (entity instanceof PigTrap trap) {
            if (isNear(trap, 32.0)) trap(trap, random);
        } else if (entity instanceof CallBeacon beacon) {
            if (isNear(beacon, 48.0)) beacon(beacon, random);
        }
    }

    private static boolean isNear(Entity entity, double range) {
        return Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(entity.position()) < range * range;
    }

    private static void pig(ClientLevel level, SpiderPig pig, ReworkedPig state, RandomSource random) {
        boolean tame = pig.isTame();
        if (state.mutantrework$role() == RiderRole.NONE && !tame) return;
        Vec3 moved = pig.position().subtract(pig.xo, pig.yo, pig.zo);
        Direction surface = state.mutantrework$surface();
        if (surface != Direction.DOWN) {
            if (moved.lengthSqr() > 1.0E-3 && pig.tickCount % 2 == 0) {
                // Pisadas de seda blanca contra la pared o el techo
                Vec3 wall = Vec3.atLowerCornerOf(surface.getNormal());
                Vec3 at = surface == Direction.UP ? pig.position().add(0.0, pig.getBbHeight(), 0.0)
                        : pig.position().add(wall.scale(pig.getBbWidth() * 0.5)).add(0.0, 0.4, 0.0);
                at = at.add(random.nextGaussian() * 0.5 * (1.0 - Math.abs(wall.x)), random.nextGaussian() * 0.4 * (1.0 - Math.abs(wall.y)), random.nextGaussian() * 0.5 * (1.0 - Math.abs(wall.z)));
                VfxManager.glow(at, Vec3.ZERO, PigEffects.SILK, 0.28F, 12);
                if (random.nextInt(3) == 0) VfxManager.debris(at.subtract(wall.scale(0.15)), 0.0, -0.05, 0.0, 0x7E7A74, 0.08F, 24);
            }
            return;
        }
        if (tame) {
            // Al saltar con alguien encima deja una cinta
            if (pig.isVehicle() && !pig.onGround() && moved.y > 0.25 && pig.tickCount % 12 == 0) {
                VfxManager.add(new TrailEffect(level, pig, 0.3F, PigEffects.SILK, new Vec3(0.0, 0.6, 0.0), 16));
            }
            return;
        }
        Vec3 look = Vec3.directionFromRotation(0.0F, pig.yBodyRot);
        Vec3 snout = pig.position().add(look.scale(1.5)).add(0.0, 0.7, 0.0);
        if (state.mutantrework$has(ReworkedPig.SCARED)) {
            if (pig.tickCount % 2 == 0) VfxManager.spark(snout.add(random.nextGaussian() * 0.3, 0.5, random.nextGaussian() * 0.3), random.nextGaussian() * 0.05, 0.12, random.nextGaussian() * 0.05, 0xBFE6FF, 0.12F, 12);
            if (moved.lengthSqr() > 0.02 && pig.tickCount % 4 == 0) VfxManager.smoke(pig.position().add(0.0, 0.5, 0.0), 0.0, 0.0, 0.0, PigEffects.SILK, 0.22F, 40);
            return;
        }
        if (state.mutantrework$has(ReworkedPig.WEAK)) {
            if (pig.tickCount % 26 == 0) {
                for (int i = 0; i < 3; i++) VfxManager.smoke(snout.add(0.0, -0.4, 0.0), look.x * 0.05 + random.nextGaussian() * 0.015, 0.01, look.z * 0.05 + random.nextGaussian() * 0.015, Vfx.DUST, 0.45F, 18);
            }
            if (!state.mutantrework$has(ReworkedPig.CURED) && pig.tickCount % 14 == 0) VfxManager.glow(pig.position().add(0.0, 0.8, 0.0), Vec3.ZERO, 0xFF7FB0, 1.5F, 20);
            return;
        }
        PigAction action = state.mutantrework$action();
        if (action == PigAction.LANCE) {
            boolean running = moved.horizontalDistanceSqr() > 0.06;
            // Primero raspa el suelo y luego levanta polvo a los lados
            for (int i = VfxManager.amount(running ? 4 : 1); i > 0; i--) {
                VfxManager.smoke(pig.position().add(random.nextGaussian() * 0.5, 0.15, random.nextGaussian() * 0.5), -look.x * 0.12 + random.nextGaussian() * 0.05, 0.05, -look.z * 0.12 + random.nextGaussian() * 0.05, Vfx.DUST, 0.9F, 18);
            }
            if (running && pig.tickCount % 2 == 0) {
                Vec3 tip = pig.position().add(look.scale(2.4)).add(0.0, 1.6, 0.0);
                VfxManager.add(new CreeperEffects.Stamp(level, tip, look, 0.25F, 1.5F, 0xF2F4F6, 0xF2F4F6, 6, VfxDraw.RING));
            }
        } else if (action == PigAction.KICK && state.mutantrework$actionTick() < 13) {
            Vec3 legs = pig.position().subtract(look.scale(0.9)).add(random.nextGaussian() * 0.4, 0.4, random.nextGaussian() * 0.4);
            VfxManager.glow(legs, Vec3.ZERO, PigCombat.ORANGE, 0.6F, 6);
        }
        float life = pig.getHealth() / pig.getMaxHealth();
        if (life < 0.5F && pig.tickCount % (life < 0.15F ? 7 : 16) == 0) {
            VfxManager.debris(pig.position().add(random.nextGaussian() * 0.5, 1.0, random.nextGaussian() * 0.5), 0.0, 0.05, 0.0, PigEffects.STEEL, 0.1F, 24);
        }
    }

    /** Huye a pie: polvo, huellas y placas que se le caen. */
    private static void runner(PigHunter rider, RandomSource random) {
        Vec3 moved = rider.position().subtract(rider.xo, rider.yo, rider.zo);
        if (rider.onGround() && moved.horizontalDistanceSqr() > 0.01) {
            if (rider.tickCount % 2 == 0) VfxManager.smoke(rider.position().add(0.0, 0.1, 0.0), -moved.x * 0.3, 0.03, -moved.z * 0.3, Vfx.DUST, 0.6F, 16);
            if (rider.tickCount % 6 == 0) {
                double side = rider.tickCount % 12 == 0 ? 0.6 : -0.6;
                VfxManager.glow(rider.position().add(-moved.z * side, 0.04, moved.x * side), Vec3.ZERO, Vfx.REDSTONE, 0.22F, 60);
            }
        }
        if (rider.hasBeacon() && rider.tickCount % 18 == 0) {
            VfxManager.debris(rider.position().add(0.0, 1.2, 0.0), random.nextGaussian() * 0.08, 0.15, random.nextGaussian() * 0.08, PigEffects.STEEL, 0.2F, 60);
        }
    }

    private static void flare(ClientLevel level, Flare flare, RandomSource random) {
        Vec3 at = flare.position();
        switch (flare.state()) {
            case RISING -> {
                for (int i = VfxManager.amount(2); i > 0; i--) VfxManager.smoke(at.add(0.0, -i * 0.6, 0.0), random.nextGaussian() * 0.02, -0.02, random.nextGaussian() * 0.02, PigEffects.PINK, 0.9F, 44);
            }
            case FALLING, CAUGHT, GROUND -> {
                if (flare.state() != Flare.State.CAUGHT) VfxManager.smoke(at, random.nextGaussian() * 0.015, 0.05, random.nextGaussian() * 0.015, random.nextInt(3) == 0 ? PigEffects.PINK : 0xC2403A, 0.6F, 40);
                VfxManager.spark(at, random.nextGaussian() * 0.06, random.nextGaussian() * 0.06, random.nextGaussian() * 0.06, Vfx.REDSTONE, 0.14F, 10);
                if (flare.tickCount % 4 == 0) VfxManager.glow(at, Vec3.ZERO, Vfx.REDSTONE, 1.6F, 7);
                if (flare.tickCount % 10 == 0 && VfxManager.find(PigEffects.RedLight.class, light -> light.follows(flare)) == null) {
                    double ground = ZombieCombat.ground(level, at.x, at.y, at.z, 0, 60);
                    if (!Double.isNaN(ground)) VfxManager.add(new PigEffects.RedLight(level, flare, new Vec3(at.x, ground, at.z)));
                }
            }
        }
    }

    private static void bolt(ClientLevel level, RiderBolt bolt, RandomSource random) {
        Vec3 at = bolt.position().add(0.0, bolt.getBbHeight() * 0.5, 0.0);
        switch (bolt.kind()) {
            case SPIT -> VfxManager.spark(at, random.nextGaussian() * 0.03, -0.04, random.nextGaussian() * 0.03, PigCombat.VENOM, 0.17F, 14);
            case HEAVY -> {
                Vec3 way = bolt.getDeltaMovement();
                if (!bolt.isStuck() && way.lengthSqr() > 1.0E-2) VfxManager.add(new CreeperEffects.Stamp(level, at, way, 0.15F, 0.9F, 0xF2F4F6, 0xF2F4F6, 9, VfxDraw.RING));
            }
            case EXPLOSIVE -> {
                if (bolt.isStuck() && bolt.tickCount % 4 == 0) VfxManager.glow(at, Vec3.ZERO, Vfx.REDSTONE, 0.7F, 3);
                else if (!bolt.isStuck()) VfxManager.spark(at, 0.0, 0.02, 0.0, Vfx.REDSTONE, 0.16F, 10);
            }
            default -> {
            }
        }
    }

    private static void trap(PigTrap trap, RandomSource random) {
        if (!trap.isLog()) {
            if (!trap.isSprung() && trap.tickCount % 40 == 0) VfxManager.glow(trap.position().add(random.nextGaussian() * 0.25, 0.3, random.nextGaussian() * 0.25), Vec3.ZERO, 0xFFFFFF, 0.45F, 6);
            return;
        }
        if (!trap.isSprung() || trap.sprung <= PigTrap.CREAK || trap.sprung > PigTrap.CREAK + PigTrap.SWING) return;
        Vec3 way = trap.way();
        Vec3 at = trap.position().add(PigTrap.logAt(way, PigTrap.angle(trap.sprung)));
        for (int i = -1; i <= 1; i++) {
            VfxManager.smoke(at.add(-way.z * i * 1.1, 0.0, way.x * i * 1.1), way.x * 0.05, 0.0, way.z * 0.05, 0xE8ECEF, 0.5F, 9);
        }
    }

    private static void beacon(CallBeacon beacon, RandomSource random) {
        Vec3 lamp = beacon.position().add(0.0, 1.1, 0.0);
        if (beacon.isBroken()) {
            if (beacon.tickCount % 2 == 0) VfxManager.smoke(lamp.add(0.0, -0.4, 0.0), random.nextGaussian() * 0.015, 0.05, random.nextGaussian() * 0.015, 0xDADADA, 0.7F, 30);
            return;
        }
        // Mas deprisa segun se encienden las luces, y a trompicones si esta danada
        int every = Math.max(3, 12 - beacon.lights());
        if (beacon.tickCount % every == 0 && random.nextFloat() < 0.4F + 0.6F * beacon.health()) VfxManager.glow(lamp, Vec3.ZERO, Vfx.REDSTONE, 1.1F, Math.max(2, every - 1));
        if (beacon.health() < 0.8F && random.nextInt(12) == 0) VfxManager.spark(lamp.add(0.0, -0.4, 0.0), random.nextGaussian() * 0.06, 0.1, random.nextGaussian() * 0.06, 0xFFD0A0, 0.12F, 10);
    }
}
