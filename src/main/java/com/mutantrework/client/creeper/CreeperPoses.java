package com.mutantrework.client.creeper;

import com.mutantrework.creeper.CreeperAction;
import com.mutantrework.creeper.CreeperDeath;
import com.mutantrework.creeper.ReworkedCreeper;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import net.minecraft.util.Mth;

/** Poses de los ataques del creeper mutante. Curvas de pares tick, valor. */
public final class CreeperPoses {
    private CreeperPoses() {
    }

    public static void apply(CreeperRig rig, MutantCreeper mob, float limbSwing, float limbSwingAmount, float ageInTicks) {
        rig.reset();
        ReworkedCreeper creeper = ReworkedCreeper.of(mob);
        int phase = creeper.mutantrework$phase();
        if (phase == 0) return;
        float partial = Mth.clamp(ageInTicks - mob.tickCount, 0.0F, 1.0F);
        CreeperAction action = creeper.mutantrework$action();
        float t = creeper.mutantrework$actionTick() + partial;
        rig.torn = phase - 1.0F;
        rig.headless = creeper.mutantrework$isHeadless();
        if (mob.deathTime > 0) {
            die(rig, mob.deathTime + partial, ageInTicks);
            return;
        }
        switch (action) {
            case SILO -> {
                rig.lids = key(t, 2, 0, 9, 1, 36, 1, 43, 0);
                rig.powerBack = key(t, 0, 0, 8, 1, 34, 1, 42, 0);
                hunch(rig, key(t, 0, 0, 9, 1, 36, 1, 44, 0));
                // Un tiron con cada creeper
                if (t > 12.0F && t < 34.0F) rig.crouch(1.6F * (1.0F - (t - 12.0F) % 4.0F / 4.0F));
            }
            case STICKY -> {
                rig.lids = key(t, 2, 0, 8, 1, 20, 1, 28, 0);
                rig.powerBack = key(t, 0, 0, 10, 1, 18, 0);
                hunch(rig, key(t, 0, 0, 11, -0.7F, 15, 1.4F, 29, 0));
                rig.crouch(key(t, 0, 0, 11, 3, 15, 0));
            }
            case DRILL -> {
                rig.lids = key(t, 4, 0, 12, 1, 54, 1, 64, 0);
                rig.powerBack = key(t, 0, 0, 20, 1, 50, 1, 60, 0);
                float kick = t >= 24.0F && t < 60.0F ? Math.max(0.0F, 1.0F - (t - 24.0F) % 12.0F / 6.0F) : 0.0F;
                rig.crouch(key(t, 0, 0, 12, 3, 54, 3, 65, 0) + kick * 2.0F);
                hunch(rig, key(t, 0, 0, 14, 0.8F, 54, 0.8F, 65, 0) - kick * 0.8F);
                rig.pelvis.z += kick * 2.5F;
            }
            case DRONES -> {
                rig.lids = key(t, 10, 0, 16, 1, 34, 1, 42, 0);
                rig.powerHead = key(t, 0, 0, 5, 1, 14, 0);
                rig.powerBack = key(t, 10, 0, 16, 1, 34, 1, 42, 0);
                float up = key(t, 0, 0, 7, 1, 32, 1, 43, 0);
                rig.neck.xRot -= 0.45F * up;
                rig.head.xRot -= 0.35F * up;
                hunch(rig, -0.4F * up);
            }
            case HEADBUTT -> {
                float back = key(t, 0, 0, 6, 1, 9, -1.3F, 12, -1.1F, 19, 0);
                rig.body.xRot -= 0.35F * back;
                rig.neck.xRot -= 0.45F * back;
                rig.head.xRot -= 0.25F * back;
                rig.pelvis.z -= key(t, 6, 0, 9, 5, 12, 5, 19, 0);
                rig.crouch(key(t, 0, 0, 6, 2, 9, 0));
            }
            case PISTON -> {
                rig.powerHead = key(t, 0, 0, 8, 1.4F, 13, 1, 20, 0);
                rig.sword = key(t, 1, 0, 7, 1, 21, 1, 27, 0);
                rig.stretch = key(t, 0, 0, 8, -7, 10.5F, -8, 12.5F, 17, 16, 17, 23, -2, 27, 0);
                float back = key(t, 0, 0, 8, 1, 12, -0.8F, 16, -0.7F, 27, 0);
                rig.body.xRot -= 0.25F * back;
                rig.neck.xRot -= 0.12F * back;
                rig.crouch(key(t, 0, 0, 8, 3, 12, 0, 16, 1, 27, 0));
                if (t > 6.0F && t < 11.0F) rig.head.zRot += Mth.sin(t * 5.0F) * 0.05F;
            }
            case DIZZY -> {
                rig.sword = key(t, 0, 1, 18, 1, 25, 0);
                // Muelle: tres rebotes cada vez menores
                rig.stretch = 15.0F * Mth.cos(t * 0.95F) * (float) Math.exp(-t * 0.16F);
                float daze = key(t, 0, 0, 4, 1, 20, 1, 23, 0);
                rig.neck.zRot += Mth.sin(t * 0.75F) * 0.32F * daze;
                rig.head.zRot += Mth.cos(t * 0.75F) * 0.4F * daze;
                rig.head.xRot += 0.3F * daze;
                rig.body.zRot += Mth.sin(t * 0.75F + 0.8F) * 0.1F * daze;
                // Se la acomoda de un golpe con la pata
                float slap = key(t, 18, 0, 21, 1, 24, 1, 28, 0);
                rig.front[0].xRot -= 1.1F * slap;
                rig.front[0].yRot += 0.5F * slap;
                rig.frontFore[0].xRot -= 0.9F * slap;
                rig.head.zRot += key(t, 20, 0, 21.5F, -0.5F, 24, 0.12F, 27, 0);
            }
            case CROUCH -> {
                float down = key(t, 0, 0, 12, 1, 18, 1.1F);
                rig.crouch(7.0F * down);
                hunch(rig, 0.7F * down);
                rig.powerLegs = down * 1.4F;
                rig.jets = key(t, 8, 0, 16, 1);
                rig.pelvis.x += Mth.sin(t * 4.0F) * 0.25F * down;
            }
            case AIRBORNE -> {
                rig.powerLegs = 1.4F;
                rig.jets = 1.0F;
                float fly = key(t, 0, 0, 5, 1);
                // Sube estirado y cae con las patas por delante
                float fall = Mth.clamp((float) -mob.getDeltaMovement().y * 1.2F, -1.0F, 1.0F);
                rig.pelvis.xRot -= 0.18F * fall * fly;
                hunch(rig, 0.6F * fall * fly);
                for (int i = 0; i < 2; i++) {
                    rig.front[i].xRot += (0.5F - 0.75F * fall) * fly;
                    rig.frontFore[i].xRot += (0.45F + 0.3F * fall) * fly;
                    rig.back[i].xRot -= (0.55F - 0.35F * fall) * fly;
                    rig.backFore[i].xRot += (0.6F - 0.4F * fall) * fly;
                }
            }
            case LAND -> {
                float down = key(t, 0, 0.6F, 2, 1, 7, 0.8F, 16, 0);
                rig.crouch(8.0F * down);
                hunch(rig, 0.9F * down);
                rig.jets = key(t, 0, 0.6F, 4, 0);
            }
            case ROLL -> {
                rig.chest = key(t, 2, 0, 13, 1, 34, 1, 43, 0);
                rig.powerChest = key(t, 0, 0, 12, 1.4F, 28, 1.6F, 40, 0);
                float back = key(t, 0, 0, 14, 0.8F, 26, 1, 29, -0.7F, 34, -0.4F, 45, 0);
                hunch(rig, -0.55F * back);
                rig.neck.xRot -= 0.25F * Math.abs(back);
                rig.crouch(key(t, 0, 0, 14, 2, 26, 4, 29, 1, 45, 0));
                rig.pelvis.z += key(t, 26, 0, 29, 4, 36, 3, 45, 0);
            }
            case TORCHES -> {
                rig.lids = key(t, 3, 0, 10, 1, 22, 1, 29, 0);
                rig.powerBack = key(t, 0, 0, 10, 1, 22, 1, 29, 0);
                hunch(rig, key(t, 0, 0, 10, 1, 22, 1, 29, 0));
                rig.crouch(key(t, 0, 0, 10, 2, 22, 2, 29, 0));
            }
            case GUNS -> {
                int end = CreeperAction.GUNS_END;
                rig.guns = key(t, 4, 0, 14, 1.12F, 18, 1, end + 6, 1, end + 18, 0);
                rig.gunPitch = mob.getXRot() * Mth.DEG_TO_RAD;
                rig.firing = t >= CreeperAction.GUNS_FIRE - 6 && t < end + 4;
                rig.powerLegs = key(t, 0, 0, 14, 1.4F, end, 1.4F, end + 16, 0);
                rig.powerChest = key(t, 0, 0, 20, 1, end, 1, end + 16, 0);
                float planted = key(t, 0, 0, 8, 1, end + 6, 1, end + 19, 0);
                rig.crouch(4.5F * planted);
                hunch(rig, 0.5F * planted);
                if (t >= CreeperAction.GUNS_FIRE && t < end) {
                    rig.pelvis.z += 0.45F * Math.max(0.0F, Mth.sin(t * Mth.PI));
                    rig.pelvis.zRot += 0.012F * Mth.sin(t * Mth.HALF_PI);
                    rig.neck.xRot += 0.02F * Mth.sin(t * 4.1F);
                }
            }
            case HEAD_OFF -> {
                int out = CreeperAction.HEAD_RELEASE;
                // La afloja a tirones, la dobla hacia atras y la suelta como una catapulta
                rig.stretch = key(t, 0, 0, 8, -3, 13, 5, 18, 7, out - 3, 7, out, 14, out + 3, 0);
                float back = key(t, 0, 0, 8, 0.3F, 19, 1, out - 2, 1.1F, out + 1, -0.9F, 32, -0.4F, 39, 0);
                rig.body.xRot -= 0.4F * back;
                rig.neck.xRot -= 0.6F * back;
                rig.powerHead = key(t, 4, 0, 14, 1.4F, out, 1.6F, out + 4, 0);
                rig.crouch(key(t, 0, 0, 18, 4, out - 2, 4.5F, out + 1, 0, 32, 1, 39, 0));
                if (t > 8.0F && t < out - 3) rig.head.zRot += Mth.sin(t * 2.6F) * 0.22F;
            }
            case REVEAL, OVERLOAD -> transform(rig, action, phase, t);
            default -> idle(rig, mob, limbSwingAmount, ageInTicks);
        }
        if (rig.stretch != 0.0F) rig.head.y -= rig.stretch;
        if (phase == 3 && mob.getHealth() < mob.getMaxHealth() * 0.15F) limp(rig, limbSwing, limbSwingAmount);
    }

    /** Se inclina hacia delante sin dejar de mirar al frente. */
    private static void hunch(CreeperRig rig, float amount) {
        rig.body.xRot += 0.32F * amount;
        rig.neck.xRot -= 0.14F * amount;
        rig.head.xRot -= 0.18F * amount;
    }

    private static void transform(CreeperRig rig, CreeperAction action, int phase, float t) {
        boolean last = action == CreeperAction.OVERLOAD;
        float from = last ? 1.0F : 0.0F;
        // La fase cambia justo al empezar a rasgarse; el paquete puede llegar un tick antes o despues
        float burn = Mth.clamp((t - CreeperAction.TEAR_START) / CreeperAction.TEAR_TICKS, 0.0F, 1.0F);
        rig.torn = Math.min(from + burn, last ? 2.0F : 1.0F);
        rig.burning = burn > 0.0F && burn < 1.0F;
        if (!last && phase >= 2) rig.plates = t - 24.0F;
        float squeeze = key(t, 0, 0, 9, 1, 13, -0.7F, 34, -0.5F, 45, 0);
        rig.crouch(4.0F * Math.max(0.0F, squeeze));
        hunch(rig, squeeze);
        float shake = key(t, 0, 0, 6, 1, 34, 1, 44, 0);
        rig.pelvis.x += Mth.sin(t * 3.3F) * 0.4F * shake;
        rig.head.zRot += Mth.sin(t * 2.1F) * 0.12F * shake;
        rig.neck.yRot += Mth.sin(t * 1.3F) * 0.12F * shake;
        rig.powerChest = rig.powerHead = rig.powerBack = rig.powerLegs = key(t, 8, 0, 14, 1, 30, 1, 45, 0);
    }

    /** Quieto un rato, mira a los lados. */
    private static void idle(CreeperRig rig, MutantCreeper mob, float limbSwingAmount, float ageInTicks) {
        if (limbSwingAmount > 0.1F || mob.isAggressive()) return;
        float t = (ageInTicks + mob.getId() * 37) % 260.0F;
        float look = key(t, 200, 0, 208, 1, 222, 1, 232, -1, 246, -1, 256, 0);
        rig.neck.yRot += 0.25F * look;
        rig.head.yRot += 0.4F * look;
        rig.head.zRot += 0.1F * look;
    }

    private static void limp(CreeperRig rig, float limbSwing, float limbSwingAmount) {
        float step = Math.max(0.0F, Mth.sin(limbSwing * Mth.PI / 4.0F)) * limbSwingAmount;
        rig.pelvis.zRot += 0.05F + 0.14F * step;
        rig.pelvis.y += 1.2F * step;
        rig.front[1].xRot += 0.18F;
        rig.frontFore[1].xRot += 0.25F - 0.3F * step;
    }

    /** Rigido, con el pecho abierto y las luces apagandose. */
    private static void die(CreeperRig rig, float t, float ageInTicks) {
        rig.torn = 2.0F;
        float end = CreeperDeath.TICKS - CreeperDeath.HUSH;
        float grow = Mth.clamp(t / end, 0.0F, 1.0F);
        rig.chest = key(t, 0, 0, 10, 1);
        rig.powerChest = 1.0F + 2.0F * grow;
        rig.lights = 1.0F - Mth.clamp((t - 8.0F) / (end - 12.0F), 0.0F, 1.0F);
        float stiff = key(t, 0, 0, 7, 1);
        hunch(rig, -0.9F * stiff);
        rig.neck.xRot -= 0.35F * stiff;
        rig.crouch(2.0F * stiff + 3.0F * grow);
        float shake = 0.15F + 0.7F * grow * grow;
        rig.pelvis.x += Mth.sin(ageInTicks * 3.7F) * shake;
        rig.head.zRot += Mth.sin(ageInTicks * 2.9F) * 0.12F * shake;
        rig.sword = 0.0F;
    }

    public static float key(float t, float... frames) {
        if (t <= frames[0]) return frames[1];
        for (int i = 2; i < frames.length; i += 2) {
            if (t < frames[i]) {
                float part = (t - frames[i - 2]) / (frames[i] - frames[i - 2]);
                return Mth.lerp(part * part * (3.0F - 2.0F * part), frames[i - 1], frames[i + 1]);
            }
        }
        return frames[frames.length - 1];
    }
}
