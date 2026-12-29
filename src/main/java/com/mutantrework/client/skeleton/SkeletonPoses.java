package com.mutantrework.client.skeleton;

import com.mutantrework.skeleton.Hover;
import com.mutantrework.skeleton.ReworkedSkeleton;
import com.mutantrework.skeleton.SkeletonAnimations;
import fuzs.mutantmonsters.world.entity.EntityAnimation;
import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Poses del esqueleto cazador. Los ataques mueven el cuerpo y dicen donde va la ballesta; los brazos se doblan solos
 * hasta ella con {@link ArmReach}. Curvas de pares tick, valor.
 */
public final class SkeletonPoses {
    /** Tamano de la ballesta respecto a su modelo. */
    static final float WEAPON = 0.75F;
    /** Donde la agarra la mano, en coordenadas de la ballesta. */
    static final Vector3f GRIP = new Vector3f(0.0F, 3.0F, 2.5F);

    private final SkeletonRig rig;
    private final int main;
    private final int off;
    /** 1 si la ballesta va en la derecha, -1 si va en la izquierda. */
    private final float side;

    /** 0: ballesta cruzada delante del cuerpo; 1: culata al hombro y apuntando. */
    private float ready;
    private float draw;
    private boolean loaded;
    private int arrowColor = -1;
    /** Retroceso del disparo. */
    private float kick;
    /** Mano libre sobre el guardamanos. */
    private float support = 1.0F;
    /** Mano libre tirando de la cuerda. */
    private float pull;
    /** Cuanto obedece la mano principal a la ballesta. */
    private float hold = 1.0F;
    private float moveX;
    private float moveY;
    private float moveZ;
    private float turnYaw;
    private float turnPitch;
    private float crouch;

    private SkeletonPoses(SkeletonRig rig, boolean lost) {
        this.rig = rig;
        this.main = lost ? 1 : 0;
        this.off = 1 - this.main;
        this.side = lost ? -1.0F : 1.0F;
    }

    public static void apply(SkeletonRig rig, MutantSkeleton mob, float ageInTicks, float netHeadYaw, float headPitch, float partialTick) {
        ReworkedSkeleton skeleton = ReworkedSkeleton.of(mob);
        boolean lost = skeleton.mutantrework$flag(ReworkedSkeleton.ARM_LOST);
        rig.arm[0].visible = !lost;
        rig.base.x = rig.base.z = 0.0F;
        if (!skeleton.mutantrework$flag(ReworkedSkeleton.REWORKED)) {
            if (mob.getAnimation() == SkeletonAnimations.PLACE) new SkeletonPoses(rig, false).placeBare(mob.getAnimationTick() + partialTick);
            return;
        }
        // Con el hacha en la derecha, la ballesta pasa a la izquierda
        boolean axe = skeleton.mutantrework$flag(ReworkedSkeleton.HOLDS_AXE) || mob.getAnimation() == SkeletonAnimations.AXE_TOSS;
        new SkeletonPoses(rig, lost || axe).pose(skeleton, mob, ageInTicks, netHeadYaw * Mth.DEG_TO_RAD, headPitch * Mth.DEG_TO_RAD, partialTick);
    }

    private void pose(ReworkedSkeleton skeleton, MutantSkeleton mob, float age, float yaw, float pitch, float partialTick) {
        boolean ceiling = skeleton.mutantrework$flag(ReworkedSkeleton.ON_CEILING);
        boolean wall = skeleton.mutantrework$flag(ReworkedSkeleton.ON_WALL);
        if (skeleton.mutantrework$flag(ReworkedSkeleton.HOLDS_ARM)) this.hold = this.support = 0.0F;
        boolean axe = skeleton.mutantrework$flag(ReworkedSkeleton.HOLDS_AXE);
        if (axe) this.carryAxe();
        float lift = skeleton.mutantrework$lift(partialTick);
        if (lift > 0.0F) this.hang(Math.min(1.0F, lift / Hover.LOW), age);
        if (wall) this.onWall();
        EntityAnimation animation = mob.getAnimation();
        if (mob.deathTime == 0 && SkeletonAnimations.isNew(animation)) this.animate(animation, mob.getAnimationTick() + partialTick);
        if (skeleton.mutantrework$parryTicks() > 0) this.parry(Mth.sin(Math.max(0.0F, skeleton.mutantrework$parryTicks() - partialTick) / 8.0F * Mth.PI));

        // La derecha sigue ocupada, haga lo que haga la ballesta
        if (axe || animation == SkeletonAnimations.AXE_TOSS) this.support = this.pull = 0.0F;
        if (!ceiling) this.rig.base.y -= (lift + Hover.sway(age) * Math.min(1.0F, lift / Hover.LOW)) * 16.0F;
        if (ceiling) {
            this.rig.base.zRot = Mth.PI;
            this.rig.base.y = -12.6F - this.crouch;
            this.rig.skull.yRot -= 2.0F * yaw;
            this.rig.skull.xRot -= 2.0F * pitch;
        } else {
            this.rig.base.y += this.crouch;
        }
        boolean alert = skeleton.mutantrework$flag(ReworkedSkeleton.EYE);
        this.placeWeapon(yaw, pitch, alert, Mth.sin(age * 0.1F));
    }

    private void animate(EntityAnimation animation, float t) {
        if (animation == SkeletonAnimations.DETECT) this.detect(t);
        else if (animation == SkeletonAnimations.PLACE) this.place(t);
        else if (animation == SkeletonAnimations.SHOT) this.shot(t, 16.0F, 34.0F);
        else if (animation == SkeletonAnimations.EXPLOSIVE) {
            this.shot(t, 21.0F, 36.0F);
            this.arrowColor = 0xFFFF8A50;
        } else if (animation == SkeletonAnimations.BARRAGE) this.barrage(t, 3.0F);
        else if (animation == SkeletonAnimations.SHOT_FAST) this.shot(t * 34.0F / 25.0F, 16.0F, 34.0F);
        else if (animation == SkeletonAnimations.EXPLOSIVE_FAST) {
            this.shot(t * 36.0F / 27.0F, 21.0F, 36.0F);
            this.arrowColor = 0xFFFF8A50;
        } else if (animation == SkeletonAnimations.BARRAGE_FAST) this.barrage(t * 92.0F / 68.0F, 2.0F * 92.0F / 68.0F);
        else if (animation == SkeletonAnimations.GRENADE) this.grenade(t);
        else if (animation == SkeletonAnimations.STRIKE) this.strike(t);
        else if (animation == SkeletonAnimations.NET) this.net(t);
        else if (animation == SkeletonAnimations.HARPOON) this.harpoon(t);
        else if (animation == SkeletonAnimations.STOMP) this.stomp(t);
        else if (animation == SkeletonAnimations.SCULK) this.sculk(t);
        else if (animation == SkeletonAnimations.VANISH) this.vanish(t);
        else if (animation == SkeletonAnimations.HOP) this.hop(t);
        else if (animation == SkeletonAnimations.CLING) this.cling(t);
        else if (animation == SkeletonAnimations.CLING_SHOT) this.clingShot(t);
        else if (animation == SkeletonAnimations.DROP) this.drop(t);
        else if (animation == SkeletonAnimations.ARM_RIP) this.armRip(t);
        else if (animation == SkeletonAnimations.REATTACH) this.reattach(t);
        else if (animation == SkeletonAnimations.DASH) this.dash(t);
        else if (animation == SkeletonAnimations.LEAP) this.leap(t);
        else if (animation == SkeletonAnimations.CATCH) this.catchFlare(t);
        else if (animation == SkeletonAnimations.HOWL) this.howl(t);
        else if (animation == SkeletonAnimations.AXE_CHOP) this.axeChop(t);
        else if (animation == SkeletonAnimations.AXE_TOSS) this.axeToss(t);
        else if (animation == SkeletonAnimations.ANCHOR) this.anchor(t);
    }

    // --- Ataques ---

    private void detect(float t) {
        // Se queda quieto, ladea la cabeza y se yergue cuando prende el ojo
        torso(key(t, 0, 0, 6, 0.2F, 12, -0.35F, 26, -0.3F, 38, 0), key(t, 0, 0, 6, 0.1F, 12, -0.1F, 38, 0));
        this.rig.skull.zRot += key(t, 0, 0, 5, 0.35F, 9, 0.35F, 13, -0.12F, 28, -0.12F, 38, 0);
        this.rig.jaw.xRot += key(t, 0, 0, 9, 0, 13, 0.55F, 24, 0.5F, 32, 0);
        this.support = key(t, 0, 1, 8, 1, 13, 0, 24, 0, 32, 1);
        add(this.rig.arm[this.off], key(t, 0, 0, 8, 0, 13, -0.5F, 24, -0.5F, 34, 0), 0, -this.side * key(t, 0, 0, 8, 0, 13, 0.9F, 24, 0.9F, 34, 0));
        this.moveY = key(t, 0, 0, 13, 3, 24, 3, 36, 0);
        this.moveX = key(t, 0, 0, 13, -4, 24, -4, 36, 0);
    }

    /** Lanzar una trampa en la primera etapa: la ballesta del original se queda en su mano. */
    private void placeBare(float t) {
        this.torso(key(t, 0, 0, 7, -0.1F, 12, 0.5F, 16, 0.5F, 23, 0), key(t, 0, 0, 7, 0.4F, 12, -0.3F, 23, 0));
        add(this.rig.arm[1], key(t, 0, 0, 7, 0.9F, 12, -1.5F, 16, -1.2F, 23, 0), 0, 0);
    }

    private void place(float t) {
        torso(key(t, 0, 0, 7, -0.1F, 12, 0.5F, 16, 0.5F, 23, 0), this.side * key(t, 0, 0, 7, 0.4F, 12, -0.3F, 23, 0));
        this.crouch = key(t, 0, 0, 12, 3, 17, 3, 23, 0);
        this.legs(this.crouch);
        this.support = key(t, 0, 1, 4, 0, 17, 0, 23, 1);
        add(this.rig.arm[this.off], key(t, 0, 0, 7, 0.9F, 12, -1.5F, 16, -1.2F, 23, 0), 0, 0);
    }

    private void shot(float t, float fire, float end) {
        this.ready = key(t, 0, 0, 8, 1, end - 9, 1, end, 0);
        this.reload(t, 2, fire - 6);
        this.fire(t, fire, 1.0F);
        this.stance(this.ready);
    }

    /** @param every ticks entre disparos */
    private void barrage(float t, float every) {
        // Clava un pie en el tick 7 y el otro en el 14
        float first = key(t, 0, 0, 3, 1, 7, 0, 92, 0);
        float second = key(t, 0, 0, 7, 0, 10, 1, 14, 0, 92, 0);
        this.lift(0, first);
        this.lift(1, second);
        this.crouch = key(t, 0, 0, 5, 0, 7, 2.5F, 12, 2.5F, 14, 5, 80, 5, 85, 2, 92, 0);
        this.ready = key(t, 0, 0, 12, 0, 22, 1, 81, 1, 91, 0);
        if (t < 26.0F) {
            this.reload(t, 14, 23);
        } else if (t < 80.0F) {
            float cycle = (t - 26.0F) % every / every;
            this.draw = cycle;
            this.loaded = cycle > 0.45F;
            this.kick = 0.35F * (1.0F - cycle);
        }
        this.stance(this.ready);
    }

    private void grenade(float t) {
        this.support = key(t, 0, 1, 5, 0, 30, 0, 42, 1);
        torso(key(t, 0, 0, 7, 0.15F, 15, -0.25F, 18, 0.2F, 26, 0.35F, 32, 0.25F, 42, 0),
                this.side * key(t, 0, 0, 7, 0.2F, 15, 0.55F, 18, -0.2F, 26, -0.4F, 42, 0));
        // Tres lanzamientos seguidos: ticks 18, 21 y 24
        float raise = key(t, 0, 0, 7, 0.4F, 15, -2.9F, 18, -1.6F, 19.5F, -2.6F, 21, -1.5F, 22.5F, -2.5F, 24, -1.3F, 30, -0.6F, 42, 0);
        add(this.rig.arm[this.off], raise, 0, -this.side * key(t, 0, 0, 7, -0.3F, 15, 0.3F, 30, 0, 42, 0));
        this.rig.elbow[this.off].xRot += key(t, 0, 0, 7, -0.9F, 15, -0.9F, 18, 0.2F, 19.5F, -0.7F, 21, 0.2F, 22.5F, -0.7F, 24, 0.2F, 42, 0);
    }

    private void strike(float t) {
        float turn = key(t, 0, 0, 7, 0.8F, 11, -0.7F, 14, -0.75F, 21, 0);
        this.crouch = key(t, 0, 0, 7, 1, 11, 3, 15, 3, 21, 0);
        this.legs(this.crouch);
        if (this.main == 1) {
            // Sin el otro brazo, golpea con la ballesta
            torso(key(t, 0, 0, 7, -0.1F, 11, 0.35F, 15, 0.35F, 21, 0), turn);
            this.moveX = -key(t, 0, 0, 7, -8, 11, 12, 15, 12, 21, 0);
            this.moveY = key(t, 0, 0, 7, -10, 11, -2, 15, 0, 21, 0);
            this.moveZ = key(t, 0, 0, 7, 3, 11, -11, 15, -9, 21, 0);
            this.turnYaw = key(t, 0, 0, 7, 0.6F, 11, -0.9F, 15, -0.9F, 21, 0);
            return;
        }
        // Garra abierta de izquierda a derecha
        torso(key(t, 0, 0, 7, -0.1F, 11, 0.4F, 15, 0.4F, 21, 0), -turn);
        this.support = key(t, 0, 1, 4, 0, 15, 0, 21, 1);
        add(this.rig.arm[this.off], key(t, 0, 0, 7, -1.4F, 11, -1.7F, 15, -1.3F, 21, 0), key(t, 0, 0, 7, -0.5F, 11, 0.6F, 15, 0.9F, 21, 0),
                -key(t, 0, 0, 7, 0.9F, 11, 0.1F, 15, 0, 21, 0));
        this.rig.elbow[this.off].xRot += key(t, 0, 0, 7, -0.7F, 11, 0.35F, 15, 0.3F, 21, 0);
    }

    private void net(float t) {
        torso(key(t, 0, 0, 7, -0.15F, 12, 0.45F, 18, 0.1F, 28, 0.05F, 31, -0.2F, 45, 0), this.side * key(t, 0, 0, 7, 0.5F, 12, -0.45F, 28, -0.35F, 34, 0.1F, 45, 0));
        this.ready = key(t, 0, 0, 14, 0, 21, 1, 34, 1, 45, 0);
        this.reload(t, 2, 6);
        if (t < 28.0F) this.loaded = false;
        this.fire(t, 28.0F, 1.3F);
        this.support = key(t, 0, 1, 4, 0, 36, 0, 45, 1);
        // Sostiene al jugador delante, a la altura del pecho
        float grab = key(t, 0, 0, 7, 0, 12, 1, 27, 1, 30, 0.3F, 38, 0);
        ArmReach.reach(this.rig, this.off, new Vector3f(3.0F * this.side, -11.0F, -26.0F), new Vector3f(this.side, 1.0F, 0.3F), grab);
        this.support *= 1.0F - grab;
    }

    private void harpoon(float t) {
        this.ready = key(t, 0, 0, 8, 1, 62, 1, 69, 0);
        this.reload(t, 1, 9);
        this.fire(t, 16.0F, 1.2F);
        this.loaded = false; // lo que lleva es el arpon
        // Tira del cable
        float pulling = key(t, 0, 0, 20, 0, 26, 1, 60, 1, 68, 0);
        torso(-0.3F * pulling + Mth.sin(t * 0.9F) * 0.05F * pulling, 0);
        this.crouch = 3.0F * pulling;
        this.legs(this.crouch);
        this.stance(this.ready);
    }

    private void stomp(float t) {
        float up = key(t, 0, 0, 9, 1, 11, 1, 14, 0, 27, 0);
        this.lift(0, up * 1.5F);
        torso(key(t, 0, 0, 10, -0.3F, 14, 0.4F, 20, 0.4F, 27, 0), 0);
        this.crouch = key(t, 0, 0, 12, 0, 14, 3, 20, 3, 27, 0);
        this.rig.skull.xRot += key(t, 0, 0, 9, 0.3F, 20, 0.3F, 27, 0);
        // Hurga con el talon
        if (t > 15.0F && t < 22.0F) this.rig.leg[0].yRot += Mth.sin((t - 15.0F) * 1.8F) * 0.25F;
    }

    private void sculk(float t) {
        this.ready = key(t, 0, 0, 10, 1, 58, 1, 65, 0);
        this.reload(t, 1, 8);
        this.fire(t, 50.0F, 2.2F);
        this.arrowColor = 0xFF30E0D8;
        float charge = key(t, 0, 0, 12, 0, 44, 1, 50, 1, 51, 0);
        float shake = Mth.sin(t * 2.9F) * 0.045F * charge;
        torso(shake + 0.12F * charge, shake * 0.6F);
        this.crouch = key(t, 0, 0, 14, 4, 50, 5, 53, 2, 65, 0);
        this.legs(this.crouch);
        this.stance(this.ready);
    }

    private void vanish(float t) {
        // Rodilla al suelo, arma contra el cuerpo y dos dedos al borde de la capucha
        float kneel = key(t, 0, 0, 5, 1, 17, 1, 23, 0.4F, 26, 0.4F);
        float bend = kneel * Mth.HALF_PI;
        this.crouch = 12.0F * (1.0F - Mth.cos(bend));
        this.rig.leg[this.off].xRot -= bend;
        this.rig.shin[this.off].xRot += bend;
        this.rig.shin[this.main].xRot += bend;
        torso(0.4F * kneel, -this.side * 0.2F * kneel);
        this.rig.skull.xRot += 0.45F * kneel;
        this.moveY = 3.0F * kneel;
        this.moveZ = 4.0F * kneel;
        float hood = key(t, 0, 0, 3, 0, 7, 1, 11, 1, 16, 0);
        this.support = 1.0F - key(t, 0, 0, 3, 1, 14, 1, 20, 0);
        ArmReach.reach(this.rig, this.off, ArmReach.joint(this.rig, this.off).add(-5.0F * this.side, -7.0F, -8.0F),
                new Vector3f(this.side * 0.9F, 1.0F, 0.0F), hood);
        // Paso lateral cuando ya casi no se ve
        float step = key(t, 0, 0, 17, 0, 21, 1, 26, 0.3F);
        this.rig.leg[this.off].zRot -= this.side * 0.35F * step;
    }

    private void hop(float t) {
        torso(key(t, 0, 0.7F, 4, 0.3F), 0);
        this.tuck(key(t, 0, 0.6F, 4, 1));
    }

    private void dash(float t) {
        // Se agazapa, sale casi tumbado y frena derrapando
        this.crouch = key(t, 0, 0, 4, 6, 12, 5, 14, 5, 18, 0);
        this.legs(this.crouch);
        torso(key(t, 0, 0, 4, 0.35F, 7, 0.65F, 12, 0.5F, 14, -0.15F, 18, 0), 0);
        float stride = key(t, 0, 0, 4, 0, 6, 1, 12, 1, 15, 0);
        this.rig.leg[0].xRot -= 0.55F * stride;
        this.rig.leg[1].xRot += 0.75F * stride;
    }

    /** Mano libre en alto con la bengala; cierra el puno, la baja y se pone en guardia. */
    private void catchFlare(float t) {
        float up = key(t, 0, 1, 24, 1, 40, 0);
        this.support = 1.0F - Math.min(1.0F, up * 2.0F);
        add(this.rig.arm[this.off], -2.95F * up, 0, -this.side * 0.12F * up);
        torso(key(t, 0, -0.1F, 19, -0.1F, 21, 0.05F, 30, 0.1F, 44, 0), 0);
        this.rig.skull.xRot += key(t, 0, -0.35F, 20, -0.35F, 30, 0.35F, 38, 0.3F, 47, 0);
    }

    /** Se inclina atras, coge aire y ruge abriendo los brazos. */
    private void howl(float t) {
        float roar = key(t, 0, 0, 8, 0, 12, 1, 32, 1, 40, 0);
        float shake = roar * Mth.sin(t * 2.6F) * 0.035F;
        torso(key(t, 0, 0, 8, -0.35F, 12, 0.4F, 32, 0.35F, 41, 0), shake);
        this.rig.skull.xRot -= 0.45F * roar - shake;
        this.rig.jaw.xRot += 0.75F * roar;
        this.support = 1.0F - roar;
        add(this.rig.arm[this.off], -0.5F * roar, 0, -this.side * 1.0F * roar);
        this.moveX = -5.0F * roar;
        this.moveY = 3.0F * roar;
        this.crouch = 3.0F * roar;
        this.legs(this.crouch);
    }

    /** El hacha en la derecha, medio levantada; la izquierda lleva la ballesta. */
    private void carryAxe() {
        this.support = 0.0F;
        add(this.rig.arm[0], -0.45F, 0, 0.15F);
        this.rig.elbow[0].xRot -= 0.5F;
    }

    /** En el aire no camina: las piernas cuelgan y se mecen un poco. */
    private void hang(float amount, float age) {
        for (int i = 0; i < 2; i++) {
            ModelPart leg = this.rig.leg[i];
            leg.xRot = leg.xRot * (1.0F - 0.8F * amount) + (i == 0 ? 0.18F : -0.1F) * amount + Mth.sin(age * 0.1F + i * 1.9F) * 0.06F * amount;
            this.rig.shin[i].xRot = this.rig.shin[i].xRot * (1.0F - 0.8F * amount) + (i == 0 ? 0.4F : 0.22F) * amount;
        }
    }

    /** Levanta el hacha por encima de la cabeza y la descarga al frente en el tick 16. */
    private void axeChop(float t) {
        torso(key(t, 0, 0, 11, -0.4F, 16, 0.65F, 24, 0.6F, 38, 0), key(t, 0, 0, 11, 0.25F, 16, -0.2F, 24, -0.2F, 38, 0));
        add(this.rig.arm[0], key(t, 0, 0, 11, -2.3F, 16, -0.35F, 24, -0.3F, 38, 0), 0, 0);
        this.rig.elbow[0].xRot += key(t, 0, 0, 11, -0.5F, 16, 0.45F, 24, 0.4F, 38, 0);
        add(this.rig.arm[1], key(t, 0, 0, 11, -1.4F, 16, 0.5F, 24, 0.4F, 38, 0), 0, 0);
        this.crouch = key(t, 0, 0, 11, 0, 16, 6, 24, 6, 38, 0);
        this.legs(this.crouch);
        this.stance(key(t, 0, 0, 12, 1, 26, 1, 38, 0));
    }

    /** Gira el cuerpo con el hacha atras y la suelta en el tick 18. */
    private void axeToss(float t) {
        torso(key(t, 0, 0, 13, -0.1F, 18, 0.35F, 26, 0.3F, 39, 0), key(t, 0, 0, 13, 0.95F, 18, -0.8F, 26, -0.7F, 39, 0));
        add(this.rig.arm[0], key(t, 0, 0, 13, -0.7F, 18, -1.2F, 26, -0.7F, 39, 0), 0, key(t, 0, 0, 13, 1.2F, 18, 0.3F, 26, 0, 39, 0));
        this.crouch = key(t, 0, 0, 13, 4, 18, 2, 39, 0);
        this.legs(this.crouch);
    }

    /** Dispara el ancla en el tick 14 y, enganchado el zombie, tira de el por encima del hombro. */
    private void anchor(float t) {
        this.ready = key(t, 0, 0, 8, 1, 22, 1, 32, 0.6F, 41, 0);
        this.reload(t, 1, 8);
        this.fire(t, 14.0F, 1.4F);
        this.loaded = false;
        float pull = key(t, 0, 0, 20, 0, 27, 1, 33, 1, 41, 0);
        torso(-0.5F * pull, this.side * 0.9F * pull);
        this.crouch = 5.0F * pull;
        this.legs(this.crouch);
        this.stance(this.ready);
    }

    private void leap(float t) {
        this.crouch = key(t, 0, 0, 6, 9, 8, 0, 24, 0, 26, 8, 32, 0);
        this.legs(this.crouch);
        torso(key(t, 0, 0, 6, 0.6F, 9, -0.15F, 17, 0.3F, 24, 0.2F, 26, 0.55F, 32, 0), 0);
        this.tuck(key(t, 7, 0, 12, 0.9F, 19, 0.8F, 25, 0));
    }

    private void cling(float t) {
        this.ready = key(t, 0, 0, 10, 1);
        this.reload(t, 6, 28);
        this.grasp(1.0F);
    }

    private void clingShot(float t) {
        this.ready = 1.0F;
        this.draw = 1.0F;
        this.loaded = true;
        this.fire(t, 6.0F, 1.2F);
        this.grasp(1.0F);
    }

    private void drop(float t) {
        this.crouch = key(t, 0, 0, 4, 7, 9, 6, 20, 0);
        this.legs(this.crouch);
        torso(key(t, 0, 0, 4, 0.5F, 9, 0.45F, 20, 0), 0);
    }

    private void armRip(float t) {
        if (this.main == 0) {
            // Se agarra el brazo derecho con la izquierda y tira
            float grab = key(t, 0, 0, 5, 1, 16, 1);
            float tug = t > 5.0F ? Mth.sin(t * 2.2F) * 0.1F : 0.0F;
            torso(key(t, 0, 0, 6, 0.25F, 13, 0.4F, 16, 0.2F) + tug, key(t, 0, 0, 6, 0.3F, 13, 0.55F, 16, -0.2F));
            this.support = 0.0F;
            this.hold = 1.0F - grab;
            Vector3f joint = ArmReach.joint(this.rig, 0);
            ArmReach.reach(this.rig, 1, joint.add(-1.0F, 7.0F, -4.0F), new Vector3f(0.6F, 0.6F, -1.0F), grab);
            this.rig.jaw.xRot += 0.5F * grab;
            return;
        }
        torso(key(t, 14, 0.2F, 24, -0.4F, 32, 0.5F, 36, 0.4F, 44, 0), key(t, 14, -0.4F, 24, -0.7F, 32, 0.5F, 36, 0.4F, 44, 0));
        // El brazo arrancado va por encima de la cabeza; luego saca la otra ballesta de la espalda
        float over = key(t, 14, 0.4F, 23, 1, 26, 1, 33, 0, 45, 0);
        add(this.rig.arm[1], -2.6F * over - key(t, 26, 0, 32, 1.5F, 36, 0.5F, 44, 0), 0, 0.2F * over);
        this.hold = key(t, 32, 0, 35, 0, 40, 1);
        this.moveY = -key(t, 34, 14, 44, 0);
        this.moveZ = key(t, 34, 14, 44, 0);
    }

    private void reattach(float t) {
        float press = key(t, 0, 1, 24, 1, 32, 0);
        torso(key(t, 0, 0.5F, 18, 0.45F, 24, -0.2F, 34, 0), key(t, 0, 0.5F, 18, 0.5F, 24, -0.1F, 34, 0));
        this.support = key(t, 0, 0, 30, 0, 41, 1);
        this.hold = key(t, 0, 0, 24, 0, 36, 1);
        // Estira y sacude el brazo recien puesto
        float test = key(t, 0, 0, 22, 0, 27, 1, 31, 1, 38, 0);
        add(this.rig.arm[0], -1.3F * test, 0, 0.7F * test + Mth.sin(t * 2.0F) * 0.12F * test);
        ArmReach.reach(this.rig, 1, ArmReach.joint(this.rig, 0).add(1.0F, 3.0F, -4.0F), new Vector3f(0.6F, 0.8F, -0.8F), press);
        this.rig.jaw.xRot += 0.45F * test;
    }

    /** Aparta el proyectil de un golpe con la ballesta. */
    private void parry(float swing) {
        this.ready *= 1.0F - swing;
        this.moveY -= 13.0F * swing;
        this.moveZ -= 5.0F * swing;
        this.turnPitch -= 1.4F * swing;
        torso(-0.12F * swing, -this.side * 0.35F * swing);
    }

    // --- Piezas comunes ---

    /** Tensa la cuerda entre dos ticks y pone la flecha. */
    private void reload(float t, float from, float to) {
        this.draw = key(t, from, 0, to, 1);
        this.loaded = t > to - 1.0F;
        this.pull = key(t, from - 2.0F, 0, from, 1, to, 1, to + 3.0F, 0);
    }

    private void fire(float t, float at, float force) {
        if (t < at) return;
        this.draw = 0.0F;
        this.loaded = false;
        this.kick = force * key(t, at, 0, at + 1.2F, 1, at + 9.0F, 0);
        torso(-0.13F * this.kick, 0);
    }

    /** Piernas abiertas y cabeza pegada a la mira. */
    private void stance(float amount) {
        this.rig.leg[0].xRot += 0.25F * amount;
        this.rig.leg[1].xRot -= 0.3F * amount;
        this.rig.shin[1].xRot += 0.2F * amount;
        this.rig.skull.zRot += this.side * 0.12F * amount;
    }

    /** Dobla las rodillas para bajar {@code pixels} sin hundir los pies. */
    private void legs(float pixels) {
        float bend = (float) Math.acos(Mth.clamp(1.0F - pixels / 24.0F, 0.0F, 1.0F));
        for (int i = 0; i < 2; i++) {
            this.rig.leg[i].xRot -= bend;
            this.rig.shin[i].xRot += bend * 2.0F;
        }
    }

    private void lift(int leg, float amount) {
        this.rig.leg[leg].xRot -= 0.9F * amount;
        this.rig.shin[leg].xRot += 1.1F * amount;
    }

    private void tuck(float amount) {
        for (int i = 0; i < 2; i++) {
            this.rig.leg[i].xRot -= 1.3F * amount;
            this.rig.shin[i].xRot += 1.9F * amount;
        }
    }

    /** Pies contra la pared que tiene detras. */
    private void onWall() {
        this.tuck(0.85F);
        this.rig.base.z = 5.0F;
        torso(0.25F, 0);
    }

    /** La mano libre se agarra por encima de la cabeza. */
    private void grasp(float amount) {
        if (this.rig.base.z == 0.0F) return;
        this.support = Math.min(this.support, 1.0F - amount * (1.0F - this.pull));
        add(this.rig.arm[this.off], 2.9F * amount, 0, this.side * -0.5F * amount);
    }

    /** Inclina y gira el torso; la cabeza compensa para seguir mirando al frente. */
    private void torso(float lean, float turn) {
        for (ModelPart part : this.rig.spine) {
            part.xRot += lean / 3.0F;
            part.yRot += turn / 3.0F;
        }
        this.rig.skull.xRot -= lean * 0.8F;
        this.rig.skull.yRot -= turn * 0.8F;
    }

    private void placeWeapon(float lookYaw, float lookPitch, boolean alert, float breath) {
        this.rig.hand = this.main;
        this.rig.draw = this.draw;
        this.rig.loaded = this.loaded;
        this.rig.arrowColor = this.arrowColor;
        this.rig.arrowGlow = this.arrowColor != -1;
        this.rig.aim = this.hold;
        float r = Mth.clamp(this.ready, 0.0F, 1.0F);
        float restYaw = -this.side * (alert ? 0.7F : 1.0F);
        float restPitch = (alert ? 0.45F : 0.75F) + breath * 0.03F;
        this.rig.aimYaw = Mth.lerp(r, restYaw, lookYaw) + this.turnYaw;
        this.rig.aimPitch = Mth.lerp(r, restPitch, lookPitch) + this.turnPitch - 0.22F * this.kick;
        Quaternionf turn = new Quaternionf().rotationZYX(0.0F, this.rig.aimYaw, this.rig.aimPitch);

        Matrix4f chest = ArmReach.follow(this.rig.base, this.rig.pelvis, this.rig.waist, this.rig.spine[0], this.rig.spine[1], this.rig.spine[2]);
        Vector3f rest = chest.getTranslation(new Vector3f()).add(-5.0F * this.side, 13.0F + breath * 0.3F, -10.0F);
        // Culata contra el hombro
        Vector3f aimed = ArmReach.joint(this.rig, this.main).add(turn.transform(new Vector3f(2.0F * this.side, -1.0F, -13.0F + 3.5F * this.kick)));
        Vector3f origin = rest.lerp(aimed, r).add(this.moveX * this.side, this.moveY, this.moveZ);

        ArmReach.reach(this.rig, this.main, on(origin, turn, GRIP.x, GRIP.y, GRIP.z), new Vector3f(-this.side * 0.8F, 1.0F, 0.6F), this.hold);
        if (!this.rig.arm[this.off].visible) return;
        Vector3f fore = on(origin, turn, 0.0F, 1.0F, -11.0F);
        fore.lerp(on(origin, turn, 0.0F, -4.0F, Mth.lerp(this.draw, -10.0F, -1.0F)), this.pull);
        ArmReach.reach(this.rig, this.off, fore, new Vector3f(this.side * 0.8F, 1.0F, 0.2F), this.support);
    }

    private static Vector3f on(Vector3f origin, Quaternionf turn, float x, float y, float z) {
        return turn.transform(new Vector3f(x, y, z).mul(WEAPON)).add(origin);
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
