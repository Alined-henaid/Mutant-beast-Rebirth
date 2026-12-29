package com.mutantrework.entity;

import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Inmoviliza con modificadores temporales, que no se guardan: salir del mundo nunca deja a nadie atascado. */
final class Grip {
    private static final List<Holder<Attribute>> STOPPED = List.of(Attributes.MOVEMENT_SPEED, Attributes.JUMP_STRENGTH, Attributes.GRAVITY);

    private Grip() {
    }

    static void set(LivingEntity victim, ResourceLocation id, boolean on) {
        for (Holder<Attribute> attribute : STOPPED) change(victim, attribute, id, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, on);
        change(victim, Attributes.KNOCKBACK_RESISTANCE, id, 1.0, AttributeModifier.Operation.ADD_VALUE, on);
    }

    private static void change(LivingEntity victim, Holder<Attribute> attribute, ResourceLocation id, double amount,
                               AttributeModifier.Operation operation, boolean on) {
        AttributeInstance instance = victim.getAttribute(attribute);
        if (instance == null) return;
        instance.removeModifier(id);
        if (on) instance.addTransientModifier(new AttributeModifier(id, amount, operation));
    }

    /** Lo devuelve a su sitio si se movio. */
    static void pin(LivingEntity victim, Vec3 pin) {
        victim.resetFallDistance();
        if (victim.position().distanceToSqr(pin) < 0.04) return;
        victim.setDeltaMovement(Vec3.ZERO);
        victim.teleportTo(pin.x, pin.y, pin.z);
    }
}
