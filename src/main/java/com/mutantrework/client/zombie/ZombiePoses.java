package com.mutantrework.client.zombie;

import com.mutantrework.zombie.ZombieAnimations;
import fuzs.mutantmonsters.world.entity.EntityAnimation;
import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Poses de los ataques nuevos. Cada linea suma a la pose base una curva de pares tick, valor (radianes).
 * Empiezan y acaban en 0; las fases que siguen a otra empiezan donde aquella termino.
 */
public final class ZombiePoses {
    /** Hacha en alto: brazo arriba, antebrazo casi recto y mango inclinado hacia atras. */
    private static final float UP_ARM = -2.2F;
    private static final float UP_FOLD = 0.2F;
    private static final float UP_AXE = 1.0F;
    /** Hacha clavada: el filo entra unos 6 pixeles en el suelo y el mango queda a la vista. */
    private static final float HIT_ARM = -2.2F;
    private static final float HIT_FOLD = 1.0F;
    private static final float HIT_AXE = 1.1F;

    private ZombiePoses() {
    }

    public static void apply(ZombieRig rig, MutantZombie zombie, float partialTick) {
        // El original no reinicia estos giros
        rig.waist().yRot = 0.0F;
        rig.pelvis().yRot = 0.0F;
        rig.chest().zRot = 0.0F;
        rig.forearm1().yRot = rig.forearm1().zRot = 0.0F;
        rig.forearm2().yRot = rig.forearm2().zRot = 0.0F;
        rig.axe().xRot = rig.axe().zRot = 0.0F;
        if (zombie.deathTime > 0) return;
        EntityAnimation animation = zombie.getAnimation();
        if (!ZombieAnimations.isNew(animation)) return;
        float t = zombie.getAnimationTick() + partialTick;
        if (animation == ZombieAnimations.FIST_SLAM) fistSlam(rig, t);
        else if (animation == ZombieAnimations.AXE_SLAM) axeSlam(rig, t);
        else if (animation == ZombieAnimations.CLEAVE) cleave(rig, t);
        else if (animation == ZombieAnimations.ROCK) rock(rig, t);
        else if (animation == ZombieAnimations.AXE_THROW) axeThrow(rig, t);
        else if (animation == ZombieAnimations.LEAP) leap(rig, t);
        else if (animation == ZombieAnimations.LAND) land(rig, t);
        else if (animation == ZombieAnimations.GRAB) grab(rig, t);
        else if (animation == ZombieAnimations.GRAB_THROW) grabThrow(rig, t);
        else if (animation == ZombieAnimations.GRAB_AIR) grabAir(rig, t);
        else if (animation == ZombieAnimations.GRAB_STRIKE) grabStrike(rig, t);
        else if (animation == ZombieAnimations.GRAB_LAND) grabLand(rig, t);
        else if (animation == ZombieAnimations.PUNCH) punch(rig, t);
        else if (animation == ZombieAnimations.AXE_SLAM_FAST) axeSlam(rig, t * 54.0F / 47.0F);
        else if (animation == ZombieAnimations.SNATCH) snatch(rig, t);
        else if (animation == ZombieAnimations.HOLD) hold(rig, t);
        else if (animation == ZombieAnimations.SMASH) smash(rig, t);
        else if (animation == ZombieAnimations.STAGGER) stagger(rig, t);
        else if (animation == ZombieAnimations.SPIN) spin(rig, t);
        else if (animation == ZombieAnimations.BUSTER) buster(rig, t);
    }

    private static void fistSlam(ZombieRig r, float t) {
        torso(r, key(t, 0, 0, 10, -0.25F, 15, 0.7F, 23, 0.7F, 34, 0), key(t, 0, 0, 10, -0.3F, 15, 0.65F, 23, 0.65F, 34, 0),
                key(t, 0, 0, 10, -0.5F, 15, 0.35F, 23, 0.35F, 34, 0));
        add(r.arm2(), key(t, 0, 0, 10, -2.4F, 15, -2.0F, 23, -2.0F, 34, 0), 0, key(t, 0, 0, 10, 0.3F, 15, 0.4F, 23, 0.4F, 34, 0));
        r.forearm2().xRot += key(t, 0, 0, 10, 0.3F, 15, 0.7F, 23, 0.7F, 34, 0);
        add(r.arm1(), key(t, 0, 0, 10, 0.2F, 15, -0.7F, 23, -0.7F, 34, 0), 0, key(t, 0, 0, 10, 0.4F, 23, 0.4F, 34, 0));
        r.pelvis().y += key(t, 0, 0, 13, 0, 15, 1.5F, 23, 1.5F, 34, 0);
    }

    private static void axeSlam(ZombieRig r, float t) {
        // Tras el golpe tironea del hacha clavada
        float tug = t > 26 && t < 43 ? Mth.sin(t * 1.3F) * 0.05F : 0.0F;
        torso(r, key(t, 0, 0, 14, -0.35F, 20, 0.45F, 43, 0.42F, 54, 0) + tug, key(t, 0, 0, 14, -0.4F, 20, 0.35F, 43, 0.35F, 54, 0), 0);
        float raise = key(t, 0, 0, 14, UP_ARM, 20, HIT_ARM, 43, HIT_ARM, 54, 0);
        float fold = key(t, 0, 0, 14, UP_FOLD, 20, HIT_FOLD, 43, HIT_FOLD, 54, 0) - tug;
        add(r.arm1(), raise, 0, key(t, 0, 0, 14, -0.45F, 43, -0.5F, 54, 0));
        r.forearm1().xRot += fold;
        // La izquierda ayuda a sujetar el mango
        add(r.arm2(), raise, 0, key(t, 0, 0, 14, 0.8F, 43, 0.85F, 54, 0));
        r.forearm2().xRot += fold;
        r.axe().xRot = key(t, 0, 0, 14, UP_AXE, 20, HIT_AXE, 43, HIT_AXE, 54, 0);
        r.pelvis().y += key(t, 0, 0, 17, 0, 20, 2, 43, 2, 54, 0);
    }

    private static void cleave(ZombieRig r, float t) {
        float turn = key(t, 0, 0, 9, 0.85F, 15, -0.75F, 22, -0.85F, 28, 0.75F, 33, 0.7F, 42, 0);
        float up = key(t, 0, 0, 9, 1, 33, 1, 42, 0);
        torso(r, -0.05F * up, -0.2F * up, turn);
        r.waist().yRot += turn * 0.45F;
        r.head().yRot -= turn * 0.6F;
        add(r.arm1(), -1.35F * up, turn * 0.75F, -0.39F * up);
        r.forearm1().xRot += 1.0F * up;
        add(r.arm2(), -1.25F * up, turn * 0.75F + 0.35F * up, 0.39F * up);
        r.forearm2().xRot += 0.7F * up;
        // Mango en linea con el brazo y filo hacia el lado al que corta
        r.axe().xRot = 1.4F * up;
        r.axe().zRot = key(t, 0, 0, 9, -1.57F, 16, -1.57F, 21, 1.57F, 33, 1.57F, 42, 0);
    }

    private static void rock(ZombieRig r, float t) {
        torso(r, key(t, 0, 0, 9, 0.8F, 14, 0.8F, 22, -0.2F, 27, -0.35F, 31, 0.4F, 36, 0.45F, 44, 0),
                key(t, 0, 0, 9, 0.7F, 14, 0.75F, 22, -0.3F, 27, -0.4F, 31, 0.35F, 36, 0.4F, 44, 0),
                key(t, 0, 0, 9, 0.3F, 14, 0.3F, 22, -0.1F, 27, -0.45F, 31, 0.45F, 36, 0.5F, 44, 0));
        add(r.arm2(), key(t, 0, 0, 9, -1.9F, 14, -1.8F, 22, -2.6F, 27, -2.9F, 31, -1.6F, 36, -0.9F, 44, 0), 0,
                key(t, 0, 0, 9, 0.3F, 22, 0.45F, 31, 0.3F, 44, 0));
        r.forearm2().xRot += key(t, 0, 0, 9, 0.8F, 14, 0.7F, 22, 0.55F, 27, 0.2F, 31, 0.8F, 36, 0.5F, 44, 0);
        add(r.arm1(), key(t, 0, 0, 9, 0.2F, 22, 0.1F, 27, -0.5F, 31, 0.5F, 44, 0), 0, key(t, 0, 0, 9, 0.35F, 31, 0.35F, 44, 0));
        r.pelvis().y += key(t, 0, 0, 9, 2.5F, 14, 2.5F, 20, 0);
    }

    private static void axeThrow(ZombieRig r, float t) {
        // Primero se enfurece y sacude la cabeza; luego lleva el hacha atras
        torso(r, key(t, 0, 0, 5, -0.25F, 10, -0.25F, 22, -0.35F, 28, 0.5F, 35, 0.5F, 42, 0),
                key(t, 0, 0, 5, -0.3F, 10, -0.3F, 22, -0.4F, 28, 0.4F, 35, 0.4F, 42, -0.1F, 54, -0.1F, 62, 0),
                key(t, 0, 0, 10, 0, 22, 0.65F, 28, -0.5F, 35, -0.5F, 42, 0));
        if (t < 11) r.head().yRot += Mth.sin(t * 1.6F) * 0.35F * key(t, 0, 0, 3, 1, 8, 1, 11, 0);
        add(r.arm1(), key(t, 0, 0, 5, -0.7F, 10, -0.7F, 22, UP_ARM, 28, -1.5F, 35, -1.0F, 42, -1.7F, 54, -1.7F, 62, 0), 0,
                key(t, 0, 0, 5, 0.5F, 10, 0.5F, 22, 0.1F, 28, -0.3F, 42, 0, 62, 0));
        r.forearm1().xRot += key(t, 0, 0, 22, UP_FOLD, 28, 0.9F, 35, 0.6F, 42, 0.2F, 54, 0.2F, 62, 0);
        add(r.arm2(), key(t, 0, 0, 5, -0.7F, 10, -0.7F, 22, -1.2F, 28, 0.3F, 42, 0), 0, key(t, 0, 0, 5, -0.5F, 10, -0.5F, 22, 0, 62, 0));
        r.axe().xRot = key(t, 0, 0, 12, 0, 22, UP_AXE, 28, 0.5F, 40, 0, 62, 0);
    }

    private static void leap(ZombieRig r, float t) {
        torso(r, key(t, 0, 0, 11, 0.45F, 17, -0.3F, 100, -0.3F), key(t, 0, 0, 11, 0.25F, 17, -0.4F, 100, -0.4F), 0);
        float raise = key(t, 0, 0, 11, 0.5F, 18, UP_ARM, 100, UP_ARM);
        add(r.arm1(), raise, 0, key(t, 0, 0, 11, 0, 18, -0.45F, 100, -0.45F));
        add(r.arm2(), raise, 0, key(t, 0, 0, 11, 0, 18, 0.8F, 100, 0.8F));
        float fold = key(t, 0, 0, 11, 0, 18, UP_FOLD, 100, UP_FOLD);
        r.forearm1().xRot += fold;
        r.forearm2().xRot += fold;
        r.axe().xRot = key(t, 0, 0, 11, 0, 18, UP_AXE, 100, UP_AXE);
        r.pelvis().y += key(t, 0, 0, 11, 4, 14, 0, 100, 0);
        legs(r, key(t, 0, 0, 11, -0.35F, 14, 0.5F, 20, -0.4F, 100, -0.4F), key(t, 0, 0, 11, 0.6F, 14, -0.3F, 20, 0.8F, 100, 0.8F));
    }

    private static void land(ZombieRig r, float t) {
        torso(r, key(t, 0, -0.3F, 3, 0.45F, 18, 0.42F, 31, 0), key(t, 0, -0.4F, 3, 0.35F, 18, 0.35F, 31, 0), 0);
        float raise = key(t, 0, UP_ARM, 3, HIT_ARM - 0.1F, 18, HIT_ARM - 0.1F, 31, 0);
        add(r.arm1(), raise, 0, key(t, 0, -0.45F, 18, -0.5F, 31, 0));
        add(r.arm2(), raise, 0, key(t, 0, 0.8F, 18, 0.85F, 31, 0));
        float fold = key(t, 0, UP_FOLD, 3, HIT_FOLD, 18, HIT_FOLD, 31, 0);
        r.forearm1().xRot += fold;
        r.forearm2().xRot += fold;
        r.axe().xRot = key(t, 0, UP_AXE, 3, HIT_AXE, 18, HIT_AXE, 31, 0);
        r.pelvis().y += key(t, 0, 0, 3, 4, 18, 3, 31, 0);
        legs(r, key(t, 0, -0.4F, 3, -0.35F, 18, -0.3F, 31, 0), key(t, 0, 0.8F, 3, 0.6F, 18, 0.5F, 31, 0));
    }

    private static void grab(ZombieRig r, float t) {
        torso(r, key(t, 0, 0, 10, 0.45F, 15, -0.25F, 22, -0.25F, 30, 0), key(t, 0, 0, 10, 0.4F, 15, -0.35F, 22, -0.35F, 30, 0),
                key(t, 0, 0, 10, -0.6F, 15, 0.5F, 22, 0.4F, 30, 0));
        r.arm2().xRot += key(t, 0, 0, 10, 0.4F, 15, -2.7F, 22, -2.6F, 30, 0);
        r.arm2().zRot += key(t, 0, 0, 10, 0.1F, 15, 0.4F, 22, 0.4F, 30, 0);
        r.forearm2().xRot += key(t, 0, 0, 10, -0.4F, 15, 0.2F, 22, 0.2F, 30, 0);
        r.pelvis().y += key(t, 0, 0, 10, 3.5F, 15, -1, 22, 0);
        legs(r, key(t, 0, 0, 10, -0.3F, 15, 0.2F, 22, 0), key(t, 0, 0, 10, 0.5F, 15, -0.3F, 22, 0));
    }

    private static void grabThrow(ZombieRig r, float t) {
        torso(r, key(t, 0, -0.25F, 4, -0.4F, 7, 0.05F, 11, 0.3F, 14, -0.3F, 20, -0.3F),
                key(t, 0, -0.35F, 4, -0.45F, 7, -0.1F, 11, 0.2F, 14, -0.4F, 20, -0.4F), key(t, 0, 0.4F, 4, 0.5F, 7, -0.4F, 13, 0));
        add(r.arm1(), key(t, 0, 0, 4, UP_ARM, 7, -2.0F, 11, 0.2F, 15, UP_ARM, 20, UP_ARM), 0, key(t, 0, 0, 4, 0, 15, -0.45F, 20, -0.45F));
        r.forearm1().xRot += key(t, 0, 0, 4, UP_FOLD, 7, 0.8F, 11, 0, 15, UP_FOLD, 20, UP_FOLD);
        add(r.arm2(), key(t, 0, -2.6F, 7, 0.2F, 11, 0.3F, 15, UP_ARM, 20, UP_ARM), 0, key(t, 0, 0.4F, 7, 0, 15, 0.8F, 20, 0.8F));
        r.forearm2().xRot += key(t, 0, 0.2F, 7, 0, 15, UP_FOLD, 20, UP_FOLD);
        r.axe().xRot = key(t, 0, 0, 4, UP_AXE, 7, 0.4F, 15, UP_AXE, 20, UP_AXE);
        r.pelvis().y += key(t, 0, 0, 8, 0, 11, 3, 14, 0);
    }

    private static void grabAir(ZombieRig r, float t) {
        torso(r, -0.3F, -0.4F, 0);
        float sway = Mth.sin(t * 0.5F) * 0.06F;
        add(r.arm1(), UP_ARM + sway, 0, -0.45F);
        add(r.arm2(), UP_ARM + sway, 0, 0.8F);
        r.forearm1().xRot += UP_FOLD;
        r.forearm2().xRot += UP_FOLD;
        r.axe().xRot = UP_AXE;
        legs(r, key(t, 0, 0.4F, 6, -0.3F), key(t, 0, -0.3F, 6, 0.8F));
    }

    private static void grabStrike(ZombieRig r, float t) {
        torso(r, key(t, 0, -0.3F, 3, 0.6F, 10, 0.4F), key(t, 0, -0.4F, 3, 0.55F, 10, 0.35F), 0);
        float raise = key(t, 0, UP_ARM, 3, -1.4F, 10, -1.3F);
        add(r.arm1(), raise, 0, key(t, 0, -0.45F, 3, -0.45F, 10, -0.3F));
        add(r.arm2(), raise, 0, key(t, 0, 0.8F, 3, 0.8F, 10, 0.4F));
        float fold = key(t, 0, UP_FOLD, 3, 0.8F, 10, 0.5F);
        r.forearm1().xRot += fold;
        r.forearm2().xRot += fold;
        r.axe().xRot = key(t, 0, UP_AXE, 3, 0.9F, 10, 0.6F);
        legs(r, -0.3F, 0.8F);
    }

    private static void grabLand(ZombieRig r, float t) {
        float left = key(t, 0, 1, 4, 1, 21, 0);
        torso(r, 0.4F * left + key(t, 0, 0, 4, 0.3F, 21, 0), 0.35F * left, 0);
        add(r.arm1(), -1.3F * left, 0, -0.3F * left);
        add(r.arm2(), -1.3F * left, 0, 0.4F * left);
        r.forearm1().xRot += 0.5F * left;
        r.forearm2().xRot += 0.5F * left;
        r.axe().xRot = 0.6F * left;
        r.pelvis().y += key(t, 0, 0, 3, 4.5F, 8, 4, 21, 0);
        legs(r, -0.35F * left, 0.7F * left);
    }

    private static void punch(ZombieRig r, float t) {
        torso(r, key(t, 0, 0, 5, -0.05F, 8, 0.25F, 11, 0.25F, 18, 0), key(t, 0, 0, 5, -0.2F, 8, 0.05F, 11, 0.05F, 18, 0),
                key(t, 0, 0, 5, -0.75F, 8, 0.7F, 11, 0.7F, 18, 0));
        r.head().yRot -= key(t, 0, 0, 5, -0.5F, 8, 0.5F, 11, 0.5F, 18, 0);
        add(r.arm2(), key(t, 0, 0, 5, -0.8F, 8, -1.7F, 11, -1.7F, 18, 0), 0, key(t, 0, 0, 5, 0, 8, 0.35F, 11, 0.35F, 18, 0));
        r.forearm2().xRot += key(t, 0, 0, 5, -0.9F, 8, 0.95F, 11, 0.95F, 18, 0);
        r.arm1().xRot += key(t, 0, 0, 5, -0.4F, 8, 0.4F, 18, 0);
    }

    private static void snatch(ZombieRig r, float t) {
        torso(r, key(t, 0, 0, 8, -0.15F, 13, 0.35F, 18, 0.3F, 28, 0), key(t, 0, 0, 8, -0.15F, 13, 0.25F, 18, 0.2F, 28, 0),
                key(t, 0, 0, 8, -0.8F, 13, 0.5F, 18, 0.45F, 28, 0));
        add(r.arm2(), key(t, 0, 0, 8, -0.6F, 13, -1.8F, 18, -1.7F, 28, 0), 0, key(t, 0, 0, 8, -0.5F, 13, 0.25F, 18, 0.2F, 28, 0));
        r.forearm2().xRot += key(t, 0, 0, 8, -0.4F, 13, 0.8F, 18, 0.7F, 28, 0);
        r.arm1().xRot += key(t, 0, 0, 8, -0.3F, 13, 0.5F, 28, 0);
    }

    private static void hold(ZombieRig r, float t) {
        float in = key(t, 0, 0, 5, 1);
        // Aprieta cada medio segundo
        float squeeze = Mth.square(Mth.sin(t * Mth.PI / 10.0F));
        float shake = Mth.sin(t * 2.3F) * 0.03F * squeeze;
        torso(r, key(t, 0, 0.35F, 5, -0.05F), key(t, 0, 0.25F, 5, -0.1F), key(t, 0, 0.5F, 5, 0.15F) + shake);
        add(r.arm2(), key(t, 0, -1.8F, 5, -1.55F) + shake, 0, key(t, 0, 0.25F, 5, 0.3F));
        r.forearm2().xRot += key(t, 0, 0.8F, 5, 0.55F) - 0.08F * squeeze;
        add(r.arm1(), key(t, 0, 0.5F, 5, 0.25F), 0, 0.2F * in);
    }

    private static void smash(ZombieRig r, float t) {
        torso(r, key(t, 0, -0.05F, 5, -0.3F, 9, 0.6F, 20, 0.3F, 28, 0.5F, 46, 0.45F, 64, 0),
                key(t, 0, -0.1F, 5, -0.35F, 9, 0.5F, 20, 0.15F, 28, 0.45F, 46, 0.4F, 64, 0), key(t, 0, 0.15F, 5, 0, 9, 0.3F, 20, 0.45F, 28, 0, 64, 0));
        // La izquierda lo sujeta en el suelo mientras la derecha alza el hacha
        add(r.arm2(), key(t, 0, -1.55F, 5, -2.6F, 9, -1.7F, 28, -1.6F, 34, -1.0F, 46, -0.8F, 64, 0), 0, key(t, 0, 0.3F, 9, 0.3F, 46, 0.3F, 64, 0));
        r.forearm2().xRot += key(t, 0, 0.55F, 5, 0.2F, 9, 0.7F, 28, 0.7F, 46, 0.4F, 64, 0);
        add(r.arm1(), key(t, 0, 0.25F, 9, 0.2F, 21, UP_ARM, 24, UP_ARM, 28, HIT_ARM, 46, HIT_ARM, 64, 0), 0,
                key(t, 0, 0.2F, 21, 0, 28, -0.3F, 46, -0.3F, 64, 0));
        r.forearm1().xRot += key(t, 0, 0, 9, 0, 21, UP_FOLD, 28, HIT_FOLD, 46, HIT_FOLD, 64, 0);
        r.axe().xRot = key(t, 0, 0, 9, 0, 21, UP_AXE, 28, HIT_AXE, 46, HIT_AXE, 64, 0);
        r.pelvis().y += key(t, 0, 0, 6, 0, 9, 3, 28, 3, 46, 2.5F, 64, 0);
        legs(r, key(t, 0, 0, 6, 0, 9, -0.3F, 46, -0.25F, 64, 0), key(t, 0, 0, 6, 0, 9, 0.5F, 46, 0.4F, 64, 0));
    }

    private static void stagger(ZombieRig r, float t) {
        torso(r, key(t, 0, 0, 5, -0.4F, 16, -0.3F, 26, 0), key(t, 0, 0, 5, -0.35F, 16, -0.25F, 26, 0), key(t, 0, 0.15F, 5, -0.4F, 16, 0.2F, 26, 0));
        r.head().yRot += Mth.sin(t * 0.9F) * 0.3F * key(t, 0, 0, 5, 1, 18, 1, 26, 0);
        add(r.arm2(), key(t, 0, -1.55F, 5, -2.3F, 16, -0.6F, 26, 0), 0, key(t, 0, 0.3F, 5, -0.7F, 16, -0.5F, 26, 0));
        r.forearm2().xRot += key(t, 0, 0.55F, 5, -0.3F, 26, 0);
        add(r.arm1(), key(t, 0, 0.25F, 5, -0.5F, 16, -0.3F, 26, 0), 0, key(t, 0, 0.2F, 5, 0.6F, 16, 0.4F, 26, 0));
    }

    /** Cuanto ha salido el canon del antebrazo. */
    static float cannon(float t) {
        return key(t, 0, 0, 7, 1.12F, 10, 1, 38, 1, 45, 0);
    }

    /** Cuanto lleva cargado el disparo. */
    static float charge(float t) {
        return key(t, 8, 0, 28, 1, 30, 1, 32, 0) * (1.0F + 0.12F * Mth.sin(t * 2.4F));
    }

    private static void buster(ZombieRig r, float t) {
        float kick = key(t, 29.5F, 0, 31, 1, 38, 0);
        float up = key(t, 0, 0, 9, 1, 37, 1, 45, 0);
        // Adelanta el hombro izquierdo y estira el brazo hacia el objetivo
        torso(r, 0.05F * up - 0.2F * kick, 0.05F * up - 0.25F * kick, 0.4F * up - 0.25F * kick);
        r.head().yRot -= 0.35F * up;
        add(r.arm2(), -1.35F * up - 0.35F * kick, -0.35F * up, 0.1F * up);
        r.forearm2().xRot += 0.35F * up - 0.4F * kick;
        add(r.arm1(), 0.25F * up, 0, 0.3F * up);
        r.pelvis().y += 1.0F * kick;
    }

    private static void spin(ZombieRig r, float t) {
        float out = key(t, 0, 0, 10, 1, 76, 1, 84, 0.3F, 90, 0);
        // Coge impulso hacia atras y da ocho vueltas de derecha a izquierda
        float turn = t < 12.0F ? key(t, 0, 0, 10, 0.8F) : t < 76.0F ? Mth.lerp((t - 12.0F) / 64.0F, 0.8F, -16.0F * Mth.PI) : 0.0F;
        r.pelvis().yRot = turn;
        // Al parar se tambalea
        float daze = key(t, 74, 0, 79, 1, 90, 0);
        torso(r, 0.12F * out, 0.05F * out + 0.25F * daze, 0.35F * Mth.sin(t * 0.8F) * daze);
        r.chest().zRot += Mth.sin(t * 0.8F) * 0.2F * daze;
        add(r.arm1(), -0.35F * out, 0, 1.25F * out);
        r.forearm1().xRot += 0.9F * out;
        add(r.arm2(), -0.35F * out, 0, -1.25F * out);
        r.forearm2().xRot += 0.6F * out;
        r.axe().xRot = 1.4F * out;
        r.axe().zRot = -1.57F * out;
        r.pelvis().y += 1.5F * out;
        legs(r, -0.2F * out, 0.35F * out);
    }

    /** Inclina el torso y compensa con la cabeza, para que no deje de mirar al frente. */
    private static void torso(ZombieRig r, float waist, float chest, float turn) {
        r.waist().xRot += waist;
        r.chest().xRot += chest;
        r.chest().yRot += turn;
        r.head().xRot -= (waist + chest) * 0.65F;
    }

    private static void legs(ZombieRig r, float thigh, float shin) {
        r.leg1().xRot += thigh;
        r.leg2().xRot += thigh;
        r.foreleg1().xRot += shin;
        r.foreleg2().xRot += shin;
    }

    private static void add(ModelPart part, float x, float y, float z) {
        part.xRot += x;
        part.yRot += y;
        part.zRot += z;
    }

    /** Curva suave por pares tick, valor. Antes del primero y despues del ultimo se queda quieta. */
    private static float key(float t, float... frames) {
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
