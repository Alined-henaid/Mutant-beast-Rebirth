package com.mutantrework.stage;

import com.mutantrework.MutantsConfig;
import com.mutantrework.skeleton.SkeletonBrain;
import com.mutantrework.coop.Boon;
import com.mutantrework.MutantRework;
import com.mutantrework.ReworkConfig;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import fuzs.mutantmonsters.world.entity.mutant.MutantEnderman;
import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.Locale;

/** Sube la etapa del mundo y prepara a cada mutante al aparecer: etapa, ataques y vida. */
@EventBusSubscriber(modid = MutantRework.MOD_ID)
public final class StageEvents {
    private StageEvents() {
    }

    // --- Etapa del mundo ---

    @SubscribeEvent
    static void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) reach(player, event.getTo());
    }

    /** Mundos empezados antes de que existieran las etapas: cuentan los logros. */
    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        reach(player, player.level().dimension());
        if (hasDone(player, "story/enter_the_end")) reach(player, Level.END);
        else if (hasDone(player, "story/enter_the_nether")) reach(player, Level.NETHER);
    }

    private static boolean hasDone(ServerPlayer player, String name) {
        AdvancementHolder advancement = player.server.getAdvancements().get(ResourceLocation.withDefaultNamespace(name));
        return advancement != null && player.getAdvancements().getOrStartProgress(advancement).isDone();
    }

    private static void reach(ServerPlayer player, ResourceKey<Level> dimension) {
        if (dimension == Level.END) WorldStage.reach(player.server, Stage.END);
        else if (dimension == Level.NETHER) WorldStage.reach(player.server, Stage.NETHER);
    }

    // --- Cada mutante ---

    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof Staged staged)) return;
        LivingEntity mob = (LivingEntity) event.getEntity();
        // Los guardados sin etapa son anteriores a ellas: siguen igual
        if (!mob.getPersistentData().contains(Staged.TAG)) {
            Stage stage = event.loadedFromDisk() ? Stage.NETHER : WorldStage.get(level.getServer());
            mob.getPersistentData().putInt(Staged.TAG, stage.ordinal());
        }
        staged.mutantrework$syncTraits(mob.getPersistentData().getInt(Staged.TAG));
        staged.mutantrework$applyStage();
        refresh(mob);
        if (mob instanceof MutantSkeleton skeleton) SkeletonBrain.recallArm(skeleton);
    }

    /** Vida y armadura que le tocan por su etapa y sus mejoras. */
    public static void refresh(LivingEntity mob) {
        applyHealth(mob);
        if (mob instanceof MutantSkeleton && ReworkConfig.SKELETON_REWORK.get()) {
            double extra = (Boon.PAULDRONS.in(mob) ? 2.0 : 0.0) + (Boon.KNEES.in(mob) ? 2.0 : 0.0) + (Boon.ARROWS.in(mob) ? 1.0 : 0.0);
            StageArmor.set(mob, StageArmor.of(mob, 8.0, 14.0) + extra);
        }
    }

    /** Vida maxima de la configuracion. Los que estaban sanos quedan sanos; los heridos conservan sus heridas. */
    @SuppressWarnings("unchecked")
    public static void applyHealth(LivingEntity mob) {
        ModConfigSpec.DoubleValue base;
        ModConfigSpec.BooleanValue rework;
        if (mob instanceof MutantSkeleton) {
            base = ReworkConfig.SKELETON_HEALTH;
            rework = ReworkConfig.SKELETON_REWORK;
        } else if (mob instanceof MutantCreeper) {
            base = ReworkConfig.CREEPER_HEALTH;
            rework = ReworkConfig.CREEPER_REWORK;
        } else if (mob instanceof MutantEnderman) {
            base = ReworkConfig.ENDERMAN_HEALTH;
            rework = ReworkConfig.ENDERMAN_REWORK;
        } else {
            base = ReworkConfig.ZOMBIE_HEALTH;
            rework = ReworkConfig.ZOMBIE_REWORK;
        }
        AttributeInstance health = mob.getAttribute(Attributes.MAX_HEALTH);
        double extra = (Boon.GREAVES.in(mob) ? 50.0 : 0.0) + (Boon.HELMET.in(mob) ? 50.0 : 0.0);
        MutantsConfig.Mutant mutant = MutantsConfig.of(mob);
        double share = mutant == null ? 1.0 : mutant.healthShare();
        // Sin el rework se respeta la vida del original, salvo por el porcentaje
        if (health == null || !rework.get() && share == 1.0) return;
        double normal = rework.get() ? base.get() * ReworkConfig.HEALTH_MULTIPLIER.get()
                : DefaultAttributes.getSupplier((EntityType<? extends LivingEntity>) mob.getType()).getBaseValue(Attributes.MAX_HEALTH);
        double wanted = Math.min(1024.0, normal * share + extra);
        if (health.getBaseValue() == wanted) return;
        boolean healthy = mob.getHealth() >= mob.getMaxHealth();
        // Una pieza que llega en plena pelea trae su vida consigo; al recargar el mundo ya la tiene
        double gained = extra > 0.0 && mob.tickCount > 0 ? Math.max(0.0, wanted - health.getBaseValue()) : 0.0;
        health.setBaseValue(wanted);
        if (healthy) mob.setHealth(mob.getMaxHealth());
        else if (gained > 0.0) mob.setHealth((float) (mob.getHealth() + gained));
    }

    // --- /mutantrework etapa [inicio|nether|end] ---

    @SubscribeEvent
    static void onCommands(RegisterCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> command = Commands.literal("etapa").executes(context -> {
            tell(context.getSource(), WorldStage.get(context.getSource().getServer()));
            return 1;
        });
        for (Stage stage : Stage.values()) {
            command.then(Commands.literal(stage == Stage.START ? "inicio" : stage.name().toLowerCase(Locale.ROOT)).executes(context -> {
                WorldStage.set(context.getSource().getServer(), stage);
                tell(context.getSource(), stage);
                return 1;
            }));
        }
        event.getDispatcher().register(Commands.literal(MutantRework.MOD_ID).requires(source -> source.hasPermission(2)).then(command));
    }

    private static void tell(CommandSourceStack source, Stage stage) {
        source.sendSuccess(() -> Component.translatable("mutantrework.stage.show", stage.ordinal() + 1), false);
    }
}
