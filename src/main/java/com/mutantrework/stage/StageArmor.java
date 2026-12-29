package com.mutantrework.stage;

import com.mutantrework.MutantRework;
import com.mutantrework.ReworkConfig;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Puntos de armadura del esqueleto y el creeper. No se guardan: se calculan al aparecer. */
public final class StageArmor {
    private static final ResourceLocation ID = MutantRework.id("stage_armor");

    private StageArmor() {
    }

    /** @param nether puntos en la segunda etapa; {@code end} en la tercera. Al principio, ninguno. */
    public static double of(LivingEntity mob, double nether, double end) {
        return switch (Stage.of(mob)) {
            case START -> 0.0;
            case NETHER -> nether;
            case END -> end;
        };
    }

    public static void set(LivingEntity mob, double amount) {
        AttributeInstance armor = mob.getAttribute(Attributes.ARMOR);
        if (armor == null) return;
        double wanted = ReworkConfig.STAGE_ARMOR.get() ? amount : 0.0;
        AttributeModifier current = armor.getModifier(ID);
        if (current == null ? wanted == 0.0 : current.amount() == wanted) return;
        armor.addOrUpdateTransientModifier(new AttributeModifier(ID, wanted, AttributeModifier.Operation.ADD_VALUE));
    }
}
