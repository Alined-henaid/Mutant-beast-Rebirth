package com.mutantrework.client.golem;

import com.mutantrework.golem.GolemAction;
import com.mutantrework.golem.GolemGear;
import com.mutantrework.golem.ReworkedGolem;
import fuzs.mutantmonsters.world.entity.mutant.MutantSnowGolem;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

import static com.mutantrework.client.golem.GolemModels.ABDOMEN;
import static com.mutantrework.client.golem.GolemModels.CHEST;
import static com.mutantrework.client.golem.GolemModels.HEAD;
import static com.mutantrework.client.golem.GolemModels.LEFT_ARM;
import static com.mutantrework.client.golem.GolemModels.LEFT_LEG;
import static com.mutantrework.client.golem.GolemModels.PELVIS;
import static com.mutantrework.client.golem.GolemModels.RIGHT_ARM;
import static com.mutantrework.client.golem.GolemModels.RIGHT_LEG;

/** Poses del golem de nieve. Los tiempos son los de GolemBrain. */
public final class GolemPoses {
    /** El torso ya va inclinado: sin esto el brazo apuntaria al suelo. */
    private static final float LEVEL = -Mth.HALF_PI - 0.26F;

    private GolemPoses() {
    }

    public static void apply(ModelPart[] bones, MutantSnowGolem golem, float partialTick) {
        ReworkedGolem state = ReworkedGolem.of(golem);
        float t = state.mutantrework$actionTick() + partialTick;
        if (state.mutantrework$downed() > 0) {
            downed(bones, curve(t, 0, 0, 5, 1.12F, 9, 1), t);
            return;
        }
        GolemAction action = state.mutantrework$action();
        GolemGear gear = state.mutantrework$gear();
        // En reposo, el peso del equipo se nota
        if (gear == GolemGear.CREEPER && action != GolemAction.PLANT) {
            straight(bones, RIGHT_ARM, 0.45F, -0.35F, 0.12F);
            straight(bones, LEFT_ARM, 0.45F, -0.35F, 0.12F);
        }
        switch (action) {
            case THROW_LEFT -> {
                bones[CHEST].yRot += curve(t, 0, 0, 6, -0.5F, 9, 0.45F, 13, 0.4F, 20, 0);
                straight(bones, LEFT_ARM, curve(t, 0, 0, 3, 1, 14, 1, 20, 0), curve(t, 0, -0.4F, 6, -2.9F, 9, -1.2F, 14, -0.9F, 20, -0.4F), 0.15F);
            }
            case SPIKES -> {
                float up = curve(t, 0, 0, 3, 1, 17, 1, 24, 0);
                float swing = curve(t, 0, -0.4F, 7, -3.0F, 10, -0.75F, 16, -0.7F, 24, -0.4F);
                straight(bones, RIGHT_ARM, up, swing, -0.1F);
                straight(bones, LEFT_ARM, up, swing, -0.1F);
                bones[ABDOMEN].xRot += curve(t, 0, 0, 7, -0.25F, 10, 0.75F, 16, 0.7F, 24, 0);
                bones[HEAD].xRot -= curve(t, 0, 0, 7, 0, 10, 0.5F, 16, 0.5F, 24, 0);
                crouch(bones, curve(t, 0, 0, 7, 0, 10, 1, 16, 0.9F, 24, 0));
            }
            case CLEAVE -> {
                bones[CHEST].yRot += curve(t, 0, 0, 5, 1.0F, 8, -0.95F, 12, -1.1F, 14, -1.1F, 18, 0.85F, 21, 0.8F, 26, 0);
                bones[ABDOMEN].xRot += curve(t, 0, 0, 5, 0.05F, 8, 0.25F, 18, 0.25F, 26, 0);
                straight(bones, RIGHT_ARM, curve(t, 0, 0, 4, 1, 21, 1, 26, 0), curve(t, 0, -0.5F, 5, -1.7F, 8, -1.45F, 18, -1.5F, 26, -0.4F),
                        curve(t, 0, 0.2F, 5, 0.7F, 8, -0.3F, 13, -0.4F, 18, 0.7F, 26, 0.2F));
            }
            case BREATH -> {
                float push = curve(t, 0, 0, 7, -1, 11, 1, 48, 1, 56, 0);
                float shiver = push > 0.9F ? Mth.sin(t * 2.7F) * 0.02F : 0.0F;
                bones[CHEST].xRot += push * 0.3F + shiver;
                bones[HEAD].xRot += push * 0.1F + shiver * 2.0F;
                // De lado a lado, para que barra el cono
                bones[HEAD].yRot = curve(t, 0, 0, 11, 0, 48, 1, 56, 0) == 0.0F ? 0.0F : Mth.sin((t - 11.0F) * 0.25F) * 0.35F * Math.max(0.0F, push);
                bones[RIGHT_ARM].xRot += Math.max(0.0F, push) * 0.8F;
                bones[LEFT_ARM].xRot += Math.max(0.0F, push) * 0.8F;
            }
            case VOLLEY -> aim(bones, RIGHT_ARM, curve(t, 0, 0, 5, 1, 18, 1, 24, 0), LEVEL + kick(t, 8) + kick(t, 12) + kick(t, 16));
            case RAIN -> {
                float up = curve(t, 0, 0, 8, 1, 47, 1, 52, 0);
                aim(bones, RIGHT_ARM, up, LEVEL - 1.15F + (t > 14.0F && t < 47.0F ? Math.abs(Mth.sin(t * Mth.HALF_PI)) * 0.12F : 0.0F));
                bones[HEAD].xRot -= up * 0.4F;
                bones[ABDOMEN].xRot -= up * 0.15F;
            }
            case NET -> aim(bones, RIGHT_ARM, curve(t, 0, 0, 5, 1, 12, 1, 18, 0), LEVEL - 0.15F + kick(t, 8) * 2.0F);
            case PLANT -> {
                float down = curve(t, 0, 0, 7, 0.2F, 10, 1, 38, 1, 46, 0);
                crouch(bones, down);
                bones[ABDOMEN].xRot += down * 0.15F;
                aim(bones, RIGHT_ARM, curve(t, 0, 0, 10, 1, 38, 1, 46, 0), LEVEL - 0.25F + (kick(t, 16) + kick(t, 28)) * 1.8F);
                aim(bones, LEFT_ARM, curve(t, 0, 0, 10, 1, 38, 1, 46, 0), LEVEL - 0.25F + (kick(t, 22) + kick(t, 34)) * 1.8F);
            }
            case MINI -> {
                bones[ABDOMEN].xRot += curve(t, 0, 0, 5, -0.1F, 9, 0.45F, 13, 0.4F, 18, 0);
                bones[CHEST].yRot += curve(t, 0, 0, 9, 0.5F, 13, 0.5F, 18, 0);
                straight(bones, RIGHT_ARM, curve(t, 0, 0, 4, 1, 13, 1, 18, 0), curve(t, 0, -0.4F, 5, -2.0F, 9, -0.5F, 18, -0.4F), 0.5F);
            }
            case KINESIS -> {
                float up = curve(t, 0, 0, 10, 1, 17, 1, 22, 0);
                float grip = curve(t, 0, 0, 9, 0, 11, 1, 17, 1, 22, 0);
                float tremble = Mth.sin(t * 3.1F) * 0.03F * up;
                straight(bones, RIGHT_ARM, up, LEVEL - 0.2F - grip * 0.6F + tremble, 0.25F);
                straight(bones, LEFT_ARM, up, LEVEL - 0.2F - grip * 0.6F - tremble, 0.25F);
                bones[CHEST].xRot -= grip * 0.2F;
            }
            case CHAINS -> {
                float lean = curve(t, 0, 0, 5, -0.15F, 10, 0.75F, 13, 0.7F, 17, -0.2F, 22, 0);
                bones[ABDOMEN].xRot += lean;
                bones[HEAD].xRot -= lean * 0.6F;
                crouch(bones, curve(t, 0, 0, 5, 0, 10, 0.8F, 13, 0.8F, 17, 0));
                straight(bones, RIGHT_ARM, curve(t, 0, 0, 4, 1, 18, 1, 22, 0), curve(t, 0, -0.4F, 5, -2.9F, 10, -0.75F, 13, -0.7F, 17, -2.4F, 22, -0.4F), -0.1F);
            }
            default -> {
            }
        }
    }

    private static void downed(ModelPart[] bones, float w, float t) {
        // Respira a duras penas
        float breath = Mth.sin(t * 0.12F) * 0.03F;
        crouch(bones, w * 2.0F);
        bones[ABDOMEN].xRot = Mth.lerp(w, bones[ABDOMEN].xRot, 0.75F + breath);
        bones[CHEST].xRot = Mth.lerp(w, bones[CHEST].xRot, 0.55F + breath);
        bones[HEAD].xRot = Mth.lerp(w, bones[HEAD].xRot, 0.35F);
        straight(bones, RIGHT_ARM, w, -1.25F, 0.15F);
        straight(bones, LEFT_ARM, w, -1.05F, 0.25F);
    }

    /** Brazo estirado. {@code pitch}: 0 abajo y negativo hacia delante; {@code out}: cuanto se abre. */
    private static void straight(ModelPart[] bones, int arm, float w, float pitch, float out) {
        float side = arm == RIGHT_ARM ? 1.0F : -1.0F;
        blend(bones[arm], w, pitch, 0.0F, out * side);
        blend(bones[arm + 1], w, 0.0F, 0.0F, 0.0F);
        blend(bones[arm + 2], w, 0.0F, 0.0F, 0.0F);
        blend(bones[arm + 3], w, -0.08F, 0.0F, 0.0F);
    }

    private static void aim(ModelPart[] bones, int arm, float w, float pitch) {
        straight(bones, arm, w, pitch, 0.0F);
    }

    private static void blend(ModelPart part, float w, float x, float y, float z) {
        part.xRot = Mth.lerp(w, part.xRot, x);
        part.yRot = Mth.lerp(w, part.yRot, y);
        part.zRot = Mth.lerp(w, part.zRot, z);
    }

    /** 1: agachado. 2: de rodillas. */
    private static void crouch(ModelPart[] bones, float w) {
        bones[PELVIS].y += w * 2.4F;
        for (int leg : new int[]{RIGHT_LEG, LEFT_LEG}) {
            bones[leg].xRot -= w * 0.36F;
            bones[leg + 3].xRot += w * 0.62F;
        }
    }

    /** Retroceso: sube de golpe y baja en seis ticks. */
    private static float kick(float t, float at) {
        return t < at ? 0.0F : -0.3F * Mth.clamp((t - at) * 2.0F, 0.0F, 1.0F) * Mth.clamp(1.0F - (t - at) / 6.0F, 0.0F, 1.0F);
    }

    /** Pares tiempo, valor. Suaviza entre uno y otro. */
    private static float curve(float t, float... keys) {
        if (t <= keys[0]) return keys[1];
        for (int i = 2; i < keys.length; i += 2) {
            if (t > keys[i]) continue;
            float p = (t - keys[i - 2]) / (keys[i] - keys[i - 2]);
            return Mth.lerp(p * p * (3.0F - 2.0F * p), keys[i - 1], keys[i + 1]);
        }
        return keys[keys.length - 1];
    }
}
