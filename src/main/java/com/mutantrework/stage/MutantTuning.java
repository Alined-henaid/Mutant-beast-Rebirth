package com.mutantrework.stage;

import com.mutantrework.MutantRework;
import com.mutantrework.MutantsConfig;
import fuzs.mutantmonsters.init.ModEntityTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Aplica {@link MutantsConfig}: aparicion natural, dano y velocidad. La vida va en {@link StageEvents#applyHealth}. */
@EventBusSubscriber(modid = MutantRework.MOD_ID)
public final class MutantTuning {
    private static final ResourceLocation SPEED = MutantRework.id("mutants_speed");

    /** Por cuanto se multiplico el peso de cada uno al abrir el mundo. El resto del porcentaje se decide al aparecer. */
    private static final Map<EntityType<?>, Integer> WEIGHT = new ConcurrentHashMap<>();

    private MutantTuning() {
    }

    @Nullable
    private static MutantsConfig.Mutant of(EntityType<?> type) {
        if (type == ModEntityTypes.MUTANT_ZOMBIE_ENTITY_TYPE.value()) return MutantsConfig.ZOMBIE;
        if (type == ModEntityTypes.MUTANT_SKELETON_ENTITY_TYPE.value()) return MutantsConfig.SKELETON;
        if (type == ModEntityTypes.MUTANT_CREEPER_ENTITY_TYPE.value()) return MutantsConfig.CREEPER;
        if (type == ModEntityTypes.MUTANT_ENDERMAN_ENTITY_TYPE.value()) return MutantsConfig.ENDERMAN;
        return null;
    }

    /** Peso entero por el que se multiplica al registrarlo en los biomas (nunca 0, para poder subirlo de 0 sin reiniciar). */
    public static int weight(EntityType<?> type) {
        MutantsConfig.Mutant mutant = of(type);
        int times = mutant == null ? 1 : Math.max(1, (int) Math.ceil(mutant.spawn().get() / 100.0));
        WEIGHT.put(type, times);
        return times;
    }

    @SubscribeEvent
    static void onSpawn(MobSpawnEvent.PositionCheck event) {
        if (event.getSpawnType() != MobSpawnType.NATURAL && event.getSpawnType() != MobSpawnType.CHUNK_GENERATION) return;
        MutantsConfig.Mutant mutant = of(event.getEntity().getType());
        if (mutant == null) return;
        double chance = mutant.spawn().get() / (100.0 * WEIGHT.getOrDefault(event.getEntity().getType(), 1));
        if (chance < 1.0 && event.getEntity().getRandom().nextDouble() >= chance) event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    static void onDamage(LivingIncomingDamageEvent event) {
        MutantsConfig.Mutant mutant = MutantsConfig.of(event.getSource().getEntity());
        if (mutant != null && mutant.damage().get() != 100) event.setAmount(event.getAmount() * mutant.damage().get() / 100.0F);
    }

    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof LivingEntity mob)) return;
        MutantsConfig.Mutant mutant = MutantsConfig.of(mob);
        AttributeInstance speed = mutant == null ? null : mob.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        speed.removeModifier(SPEED);
        if (mutant.speed().get() != 100) {
            speed.addTransientModifier(new AttributeModifier(SPEED, mutant.speed().get() / 100.0 - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }
}
