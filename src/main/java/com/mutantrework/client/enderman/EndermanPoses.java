package com.mutantrework.client.enderman;

import com.mutantrework.enderman.EndermanAction;
import com.mutantrework.enderman.EndermanDeath;
import com.mutantrework.enderman.ReworkedEnderman;
import com.mutantrework.entity.VoidChains;
import fuzs.mutantmonsters.world.entity.mutant.MutantEnderman;
import net.minecraft.util.Mth;

import static com.mutantrework.client.creeper.CreeperPoses.key;

/** Poses de los ataques del Enderman mutante. Curvas de pares tick, valor. */
public final class EndermanPoses {
    private static final float BLEND = 5.0F;

    private EndermanPoses() {
    }

    public static void apply(EndermanRig rig, MutantEnderman mob, float ageInTicks) {
        rig.reset();
        ReworkedEnderman enderman = ReworkedEnderman.of(mob);
        if (!enderman.mutantrework$has(ReworkedEnderman.ACTIVE)) return;
        EndermanMemory memory = EndermanMemory.of(mob);
        float partial = Mth.clamp(ageInTicks - mob.tickCount, 0.0F, 1.0F);
        if (mob.deathTime > 0) {
            die(rig, memory, mob.deathTime + partial, ageInTicks);
            return;
        }
        EndermanAction action = enderman.mutantrework$action();
        int tick = enderman.mutantrework$actionTick();
        if (action != memory.action || tick < memory.actionTick) {
            memory.from = memory.pose;
            memory.blendStart = ageInTicks;
        }
        memory.action = action;
        memory.actionTick = tick;
        act(rig, action, tick + partial, enderman.mutantrework$arm(), ageInTicks);
        float left = 1.0F - (ageInTicks - memory.blendStart) / BLEND;
        if (memory.from != null && left > 0.0F && left <= 1.0F && action != EndermanAction.EMERGE) rig.load(memory.from, left * left * (3.0F - 2.0F * left));
        memory.pose = rig.save();
    }

    private static void act(EndermanRig rig, EndermanAction action, float t, int side, float age) {
        switch (action) {
            case EMERGE -> {
                // Los brazos agarran el borde; despues tira del cuerpo
                float size = key(t, 6, 0.02F, 14, 0.75F, 28, 1);
                rig.pelvis.xScale = rig.pelvis.yScale = rig.pelvis.zScale = size;
                float inside = key(t, 0, 1, 16, 1, 30, 0);
                rig.pelvis.z += 14.0F * inside;
                rig.pelvis.y -= 6.0F * inside;
                rig.chest.xRot += 0.5F * inside;
                float grab = key(t, 5, 0, 13, 1, 26, 1, 38, 0);
                for (int i = 0; i < 4; i++) {
                    float up = i < 2 ? -2.9F : -1.7F;
                    rig.arms[i].to(grab, up, 0.95F, -0.5F);
                    rig.arms[i].grip(0.6F * grab);
                }
                float tuck = key(t, 0, 1, 20, 1, 33, 0);
                for (int i = 0; i < 2; i++) {
                    rig.leg[i].xRot -= 0.8F * tuck;
                    rig.foreLeg[i].xRot += 1.2F * tuck;
                }
                rig.mouth.xRot += key(t, 24, 0, 30, 0.6F, 40, 0);
            }
            case FIST -> {
                EndermanRig.Arm arm = rig.arms[side];
                arm.add(key(t, 0, 0, 9, -2.1F, 11, -2.2F, 14, -0.95F, 17, -0.7F, 26, 0), key(t, 0, 0, 9, 0.35F, 14, -0.45F, 26, 0),
                        key(t, 0, 0, 9, -0.9F, 14, 0.45F, 18, 0.35F, 26, 0));
                arm.grip(key(t, 0, 0, 6, -0.7F, 11, -0.6F, 13, 0.9F, 18, 0.8F, 26, 0));
                rig.chest.yRot += arm.side * key(t, 0, 0, 9, 0.5F, 14, -0.55F, 18, -0.5F, 26, 0);
                rig.chest.xRot += key(t, 0, 0, 9, -0.25F, 14, 0.4F, 18, 0.35F, 26, 0);
                rig.head.xRot -= key(t, 0, 0, 14, 0.3F, 26, 0);
                rig.arms[side ^ 1].add(key(t, 0, 0, 9, -0.5F, 14, 0.4F, 26, 0), 0.25F * key(t, 0, 0, 9, 1, 26, 0), 0.0F);
            }
            case PORTALS -> {
                float up = key(t, 0, 0, 7, 1, 74, 1, 84, 0);
                for (int i = 0; i < 4; i++) {
                    rig.arms[i].to(up, i < 2 ? -1.75F : -1.1F, 0.75F, -0.9F);
                    rig.arms[i].grip(0.5F * up);
                }
                for (int i = 0; i < 5; i++) {
                    float punch = punch(t, i);
                    if (punch <= 0.0F) continue;
                    EndermanRig.Arm arm = rig.arms[i % 4];
                    arm.add(-0.25F * punch, 0.45F * punch, 0.95F * punch);
                    rig.chest.yRot -= arm.side * 0.3F * punch;
                }
                rig.chest.xRot += 0.12F * up;
            }
            case DECOYS -> {
                float cross = key(t, 0, 0, 9, 1, 11, 1, 14, 0);
                float open = key(t, 11, 0, 15, 1, 22, 1, 30, 0);
                cross(rig, cross);
                for (EndermanRig.Arm arm : rig.arms) arm.add(-0.5F * open, 0.95F * open, 0.3F * open);
                rig.chest.xRot -= 0.35F * open;
                rig.head.xRot -= 0.25F * open;
                shake(rig, 0.5F * cross, age);
            }
            case CHAINS -> {
                int index = (int) ((t - EndermanAction.CHAINS_START) / EndermanAction.CHAINS_EVERY);
                float down = key(t, 0, 0, 8, 1, 182, 1, 194, 0);
                rig.crouch(9.0F * down);
                rig.chest.xRot += 0.3F * down;
                rig.head.xRot -= 0.5F * down;
                for (int i = 0; i < 4; i++) {
                    float local = t - EndermanAction.CHAINS_START - i * EndermanAction.CHAINS_EVERY;
                    float sunk = key(local, -7, 0, 2, 1, VoidChains.MARK + 16, 1, VoidChains.MARK + 22, 0);
                    rig.arms[i].to(sunk, i < 2 ? -1.55F : -1.35F, 0.12F, 0.1F);
                    rig.arms[i].grip(-0.6F * sunk);
                    // Tiron cuando se cierran
                    float pull = key(local, VoidChains.MARK - 3, 0, VoidChains.MARK, 1, VoidChains.MARK + 5, 0);
                    rig.arms[i].fore.xRot -= 0.35F * pull;
                    rig.pelvis.y += pull;
                    if (i < index) rig.arms[i].add(0.0F, 0.0F, 0.35F);
                }
            }
            case KINESIS -> {
                float gather = key(t, 0, 0, 10, 1, EndermanAction.KINESIS_FIRE, 1, EndermanAction.KINESIS_FIRE + 8, 0);
                for (int i = 0; i < 4; i++) {
                    rig.arms[i].to(gather, i < 2 ? -2.0F : -1.85F, -0.08F, i < 2 ? -0.7F : -0.75F);
                    rig.arms[i].grip(-0.5F * gather);
                }
                float kick = key(t, EndermanAction.KINESIS_FIRE - 1, 0, EndermanAction.KINESIS_FIRE + 1, 1, EndermanAction.KINESIS_FIRE + 10, 0);
                rig.pelvis.z += 3.0F * kick;
                rig.chest.xRot -= 0.45F * kick;
                // Despues sostiene a la victima con una mano
                float hold = key(t, EndermanAction.KINESIS_FIRE + 3, 0, EndermanAction.KINESIS_FIRE + 10, 1);
                rig.arms[0].to(hold, -2.25F, 0.1F, -0.15F);
                rig.arms[0].grip(hold * (0.4F + 0.15F * Mth.sin(age * 0.9F)));
                rig.arms[1].add(-0.2F * hold, 0.3F * hold, 0.0F);
                shake(rig, 0.35F * gather * Mth.clamp(t / EndermanAction.KINESIS_FIRE, 0.0F, 1.0F), age);
            }
            case ROAR -> roar(rig, t, age);
            case KIDNAP -> {
                float reach = key(t, 2, 0, 12, 1, EndermanAction.KIDNAP_GRAB + 10, 1, EndermanAction.KIDNAP_GRAB + 15, 0);
                rig.arms[0].to(reach, -2.15F, 0.25F, -0.05F);
                float pull = key(t, EndermanAction.KIDNAP_GRAB, 0, EndermanAction.KIDNAP_GRAB + 10, 1, EndermanAction.KIDNAP_GRAB + 18, 0);
                rig.arms[0].fore.xRot -= 1.1F * pull;
                rig.arms[0].grip(pull);
                rig.chest.yRot += 0.4F * pull - 0.3F * reach;
                rig.head.zRot += 0.3F * reach;
            }
            case BLOCKS -> {
                float up = key(t, 0, 0, 8, 1, 46, 1, 60, 0);
                float swing = 0.0F;
                for (int i = 0; i < 3; i++) {
                    float at = EndermanAction.BLOCKS_FIRST + i * EndermanAction.BLOCKS_EVERY;
                    swing = Math.max(swing, key(t, at - 2, 0, at + 2, 1, at + 8, 0));
                }
                for (int i = 0; i < 2; i++) {
                    rig.arms[i].to(up, -3.45F + 1.7F * swing, 0.15F, -0.2F);
                    rig.arms[i].grip(0.8F * up * (1.0F - swing));
                }
                rig.chest.xRot += -0.2F * up + 0.4F * swing;
                rig.head.xRot -= 0.3F * swing;
            }
            case IMPOSTOR -> {
                float reach = key(t, 0, 0, 9, 1, 22, 1, 36, 0);
                rig.arms[0].to(reach, -2.2F, 0.15F, -0.15F);
                rig.arms[0].hand.yRot += 1.2F * reach;
                rig.arms[0].grip(-0.8F * reach);
                rig.head.zRot += 0.44F * reach;
                rig.neck.zRot += 0.2F * reach;
            }
            default -> {
            }
        }
    }

    /** Avance del punetazo de ese numero en los golpes por portales. */
    static float punch(float t, int index) {
        float at = 6.0F + index * 11.0F + 14.0F;
        return key(t, at - 3, 0, at + 2, 1, at + 5, 1, at + 10, 0);
    }

    private static void cross(EndermanRig rig, float amount) {
        for (int i = 0; i < 4; i++) {
            rig.arms[i].to(amount, i < 2 ? -1.15F : -0.85F, -0.55F, -1.75F);
            rig.arms[i].grip(0.4F * amount);
        }
        rig.chest.xRot += 0.45F * amount;
        rig.neck.xRot += 0.25F * amount;
    }

    private static void shake(EndermanRig rig, float amount, float age) {
        if (amount <= 0.0F) return;
        rig.pelvis.x += Mth.sin(age * 5.1F) * amount;
        rig.pelvis.z += Mth.sin(age * 4.3F + 1.0F) * amount * 0.6F;
        rig.head.zRot += Mth.sin(age * 6.7F) * amount * 0.06F;
    }

    private static void roar(EndermanRig rig, float t, float age) {
        // El corte: la imagen se congela
        boolean cut = t >= EndermanAction.ROAR_CUT && t < EndermanAction.ROAR_SCREAM;
        float cross = key(t, 0, 0, 12, 1, EndermanAction.ROAR_SCREAM, 1, EndermanAction.ROAR_SCREAM + 3, 0);
        cross(rig, cross);
        rig.crouch(5.0F * cross);
        if (!cut) shake(rig, 0.8F * cross * Mth.clamp(t / 20.0F, 0.0F, 1.0F), age);

        float open = key(t, EndermanAction.ROAR_SCREAM, 0, EndermanAction.ROAR_SCREAM + 3, 1, EndermanAction.ROAR_END - 1, 1, EndermanAction.ROAR_END + 6, 0);
        float beat = 0.5F + 0.5F * Mth.sin(age * 2.3F);
        for (int i = 0; i < 4; i++) {
            rig.arms[i].to(open, i < 2 ? -1.35F : -0.75F, i < 2 ? 1.25F : 0.95F, -0.45F - 0.12F * beat);
            rig.arms[i].grip(-0.9F * open);
        }
        rig.chest.xRot -= 0.55F * open;
        rig.neck.xRot -= 0.25F * open;
        rig.head.xRot += (0.25F + 0.05F * beat) * open;
        // Dos tirones de mandibula, y se cierra de golpe
        rig.mouth.xRot += key(t, EndermanAction.ROAR_SCREAM, 0, EndermanAction.ROAR_SCREAM + 2, 0.45F, EndermanAction.ROAR_SCREAM + 7, 0.5F,
                EndermanAction.ROAR_SCREAM + 9, 1.05F, EndermanAction.ROAR_END - 1, 1.05F, EndermanAction.ROAR_END + 2, 0) + 0.06F * beat * open;
        shake(rig, 0.45F * open, age);

        float pant = key(t, EndermanAction.ROAR_END + 2, 0, EndermanAction.ROAR_END + 6, 1, 123, 0);
        rig.chest.xRot += pant * (0.2F + 0.14F * Mth.sin(t * 0.9F));
        rig.mouth.xRot += pant * 0.15F;
    }

    private static void die(EndermanRig rig, EndermanMemory memory, float t, float age) {
        // Ya es cristal: su ultima pose
        if (t >= EndermanDeath.SNAP && memory.pose != null) {
            rig.load(memory.pose, 1.0F);
            return;
        }
        float open = key(t, EndermanDeath.SPLIT, 0, EndermanDeath.SPLIT + 15, 1);
        for (int i = 0; i < 4; i++) {
            rig.arms[i].add(-0.35F * open, 0.55F * open, 0.6F * open);
            rig.arms[i].grip(-0.6F * open);
        }
        rig.head.xRot -= 0.9F * open;
        rig.chest.xRot -= 0.4F * open;
        rig.mouth.xRot += 0.5F * open;
        shake(rig, 0.3F + 0.5F * open, age);
        memory.pose = rig.save();
    }
}
