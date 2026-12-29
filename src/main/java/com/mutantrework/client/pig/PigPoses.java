package com.mutantrework.client.pig;

import com.mutantrework.pig.PigAction;
import com.mutantrework.pig.ReworkedPig;
import com.mutantrework.pig.RiderRole;
import fuzs.mutantmonsters.world.entity.mutant.SpiderPig;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

import static com.mutantrework.client.creeper.CreeperPoses.key;

/** Poses del cerdo cazador y de su jinete. Curvas de pares tick, valor. */
public final class PigPoses {
    private PigPoses() {
    }

    /** @param bones base, body2, body1, head, inner_head y butt */
    public static void pig(ModelPart[] bones, ModelPart right, ModelPart left, SpiderPig pig, float ageInTicks) {
        // El original no recoloca la base
        bones[0].resetPose();
        ReworkedPig state = ReworkedPig.of(pig);
        if (state.mutantrework$role() == RiderRole.NONE || pig.deathTime > 0) return;
        float t = state.mutantrework$actionTick() + Mth.clamp(ageInTicks - pig.tickCount, 0.0F, 1.0F);
        ModelPart base = bones[0];
        ModelPart front = bones[2];
        ModelPart head = bones[3];
        if (state.mutantrework$has(ReworkedPig.WEAK) && !pig.isTame()) {
            // Agotado: cabeza baja y respiracion pesada
            float breath = Mth.sin(ageInTicks * 0.28F);
            head.xRot += 0.45F + breath * 0.06F;
            base.y += 1.5F + breath * 0.5F;
            return;
        }
        switch (state.mutantrework$action()) {
            case SPIT -> {
                float back = key(t, 0, 0, 9, 1, 12, -1, 22, 0);
                head.xRot -= 0.6F * back;
                front.xRot -= 0.25F * back;
            }
            case TUSK -> {
                float down = key(t, 0, 0, 8, 1, 11, -1.4F, 15, -1.2F, 22, 0);
                head.xRot += 0.6F * down;
                front.xRot += 0.35F * down;
            }
            case LANCE -> {
                // Escarba antes de cargar
                float ready = key(t, 0, 0, 4, 1, 16, 1, 18, 0);
                front.xRot += 0.2F * ready;
                right.xRot += Mth.sin(t * 1.3F) * 0.7F * ready;
                head.xRot += key(t, 0, 0, 16, 0.4F, 55, 0.4F, 60, 0);
            }
            case STOMP, AMBUSH -> base.y += key(t, 0, 0, 8, 4, 12, 0);
            case SILK -> {
                float pull = key(t, 0, 0, 6, -0.5F, 10, 0.3F, 34, 0.5F, 40, 0);
                head.xRot += pull;
                base.z += 2.0F * pull;
            }
            case KICK -> {
                base.xRot += key(t, 0, 0, 10, 0.5F, 13, -0.6F, 24, 0);
                base.yRot += key(t, 0, 0, 8, 0.6F, 13, 0, 24, 0);
            }
            case STUNNED -> {
                head.zRot += Mth.sin(t * 0.5F) * 0.35F;
                base.zRot += Mth.sin(t * 0.5F + 1.0F) * 0.08F;
                base.y += key(t, 0, 0, 5, 3, 52, 3, 60, 0);
            }
            default -> {
            }
        }
        if (state.mutantrework$has(ReworkedPig.HIDING)) base.y += Mth.sin(ageInTicks * 0.06F) * 0.4F;
    }

    static void rider(RiderModel rider, RiderRole role, PigAction action, float t, float yaw, float pitch, float ageInTicks) {
        // Ballesta en guardia: la derecha sujeta y la izquierda apoya
        float aim = -Mth.HALF_PI + pitch;
        float low = 0.45F;
        float up = switch (action) {
            case MARK, EXPLOSIVE, BOUNCE -> key(t, 0, 0, 6, 1, action.duration - 6, 1, action.duration, 0);
            case CHARGED -> key(t, 0, 0, 8, 1, 38, 1, 44, 0);
            case LANCE -> key(t, 0, 0, 10, 1, 52, 1, 60, 0);
            case HUNT -> key(t, 0, 0, 24, 0, 30, 1, 150, 1, 160, 0);
            default -> 0.0F;
        };
        rider.rightArm.xRot = Mth.lerp(up, aim + low, aim);
        rider.rightArm.yRot = Mth.lerp(up, -0.25F, yaw - 0.05F);
        rider.leftArm.xRot = rider.rightArm.xRot + 0.1F;
        rider.leftArm.yRot = Mth.lerp(up, 0.55F, yaw + 0.5F);
        rider.rightArm.xRot += Mth.sin(ageInTicks * 0.08F) * 0.03F;
        switch (action) {
            case RAIN -> {
                float sky = key(t, 0, 0, 10, 1, 40, 1, 50, 0);
                rider.rightArm.xRot = Mth.lerp(sky, rider.rightArm.xRot, -2.6F);
                rider.leftArm.xRot = Mth.lerp(sky, rider.leftArm.xRot, -2.5F);
                rider.body.xRot -= 0.15F * sky;
                rider.head.xRot -= 0.5F * sky;
            }
            case TRAP, LOG, CAGE -> {
                float toss = key(t, 0, 0, 8, 1, 12, -0.6F, 22, 0);
                rider.leftArm.xRot = Mth.lerp(Math.min(1.0F, Math.abs(toss)), rider.leftArm.xRot, -1.2F - 1.5F * toss);
                rider.leftArm.yRot *= 1.0F - Math.min(1.0F, Math.abs(toss));
                rider.body.yRot += 0.3F * toss;
            }
            case SWEEP -> {
                float turn = key(t, 0, 0, 8, -0.7F, 18, 5.58F, 26, 6.283F);
                rider.root.yRot += turn;
                rider.rightArm.xRot = -1.4F;
                rider.leftArm.xRot = -1.3F;
            }
            case STUNNED -> {
                rider.body.zRot += Mth.sin(t * 0.5F) * 0.2F;
                rider.head.zRot += Mth.sin(t * 0.5F + 0.6F) * 0.4F;
                rider.rightArm.xRot = -0.4F;
                rider.leftArm.xRot = -0.3F;
            }
            case HUNT -> {
                // La senal: ballesta en alto
                float high = key(t, 0, 0, 5, 1, 18, 1, 26, 0);
                rider.rightArm.xRot = Mth.lerp(high, rider.rightArm.xRot, -3.0F);
                rider.rightArm.yRot *= 1.0F - high;
                rider.leftArm.xRot = Mth.lerp(high, rider.leftArm.xRot, -0.4F);
                rider.head.xRot -= 0.25F * high;
            }
            case KICK -> rider.rightArm.xRot = -2.4F;
            default -> {
            }
        }
        if (role == RiderRole.LANCER && action == PigAction.LANCE) rider.body.xRot += 0.35F * up;
    }
}
