package com.mutantrework.golem;

import com.mutantrework.MutantRework;
import com.mutantrework.ReworkConfig;
import com.mutantrework.entity.FrostHold;
import com.mutantrework.stage.Stage;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import fuzs.mutantmonsters.init.ModItems;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import fuzs.mutantmonsters.world.entity.mutant.MutantEnderman;
import fuzs.mutantmonsters.world.entity.mutant.MutantSnowGolem;
import fuzs.mutantmonsters.world.entity.mutant.MutantZombie;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.Comparator;
import java.util.Locale;
import java.util.function.ToIntFunction;

@EventBusSubscriber(modid = MutantRework.MOD_ID)
public final class GolemEvents {
    private GolemEvents() {
    }

    @SubscribeEvent
    static void onDamage(LivingIncomingDamageEvent event) {
        boolean absolute = event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY);
        if (!absolute && ReworkedGolem.isDowned(event.getEntity())) event.setCanceled(true);
        // Atrapado en el hielo no pega; lo que ya habia disparado si
        Entity attacker = event.getSource().getDirectEntity();
        if (attacker != null && attacker == event.getSource().getEntity() && FrostHold.isHeld(attacker)) event.setCanceled(true);
    }

    @SubscribeEvent
    static void onTarget(LivingChangeTargetEvent event) {
        if (ReworkedGolem.isDowned(event.getNewAboutToBeSetTarget())) event.setCanceled(true);
    }

    /** Experiencia: una parte de la vida maxima de lo que mata. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDeath(LivingDeathEvent event) {
        if (!(event.getSource().getEntity() instanceof MutantSnowGolem mob) || mob.level().isClientSide() || !ReworkedGolem.enabled()) return;
        int xp = (int) Math.round(event.getEntity().getMaxHealth() * ReworkConfig.GOLEM_KILL_XP.get());
        if (event.getEntity() instanceof Enemy && xp > 0) ReworkedGolem.of(mob).mutantrework$brain().addXp(xp);
    }

    @SubscribeEvent
    static void onPotion(ProjectileImpactEvent event) {
        if (!(event.getProjectile() instanceof ThrownPotion potion) || !(potion.level() instanceof ServerLevel level) || !GolemCare.isChemicalX(potion.getItem())) return;
        Vec3 at = event.getRayTraceResult().getLocation();
        for (MutantSnowGolem mob : level.getEntitiesOfClass(MutantSnowGolem.class, new AABB(at, at).inflate(4.0, 2.0, 4.0), ReworkedGolem::isDowned)) {
            if (ReworkedGolem.of(mob).mutantrework$bits(15, 1) == 0) GolemCare.cure(mob, 15);
        }
    }

    // --- Botin de los jefes: desde la etapa Nether ---

    @SubscribeEvent
    static void onDrops(LivingDropsEvent event) {
        LivingEntity mob = event.getEntity();
        if (!(mob.level() instanceof ServerLevel level)) return;
        Item item = null;
        if (mob instanceof MutantZombie && ReworkConfig.ZOMBIE_AXE_DROP.get()) item = GolemItems.ZOMBIE_AXE.get();
        if (mob instanceof MutantCreeper && ReworkConfig.MECHANIZED_EGG_DROP.get()) item = GolemItems.MECHANIZED_EGG.get();
        if (mob instanceof MutantEnderman && ReworkConfig.ENDERSOUL_HAND_DROP.get()) item = ModItems.ENDERSOUL_HAND_ITEM.value();
        if (item != null && !Stage.isStart(mob)) prize(level, event, item);
    }

    /** Suelta el objeto con un haz de luz encima. */
    public static void prize(ServerLevel level, LivingDropsEvent event, Item prize) {
        LivingEntity mob = event.getEntity();
        ItemEntity item = new ItemEntity(level, mob.getX(), mob.getY() + 0.5, mob.getZ(), new ItemStack(prize), 0.0, 0.25, 0.0);
        item.setDefaultPickUpDelay();
        event.getDrops().add(item);
        // El objeto aun no esta en el mundo: el haz se manda cuando el cliente ya lo conoce
        level.getServer().tell(new TickTask(level.getServer().getTickCount() + 1, () -> {
            if (item.isAddedToLevel() && item.isAlive()) Vfx.send(level, VfxType.LOOT_BEAM, item.position(), Vec3.ZERO, 4.0F, 0xF4F6FF, 2400, item);
        }));
    }

    // --- /mutantrework golem nivel|equipo|ataque, sobre el golem mas cercano ---

    @SubscribeEvent
    static void onCommands(RegisterCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> gears = Commands.literal("equipo");
        for (GolemGear gear : GolemGear.values()) {
            gears.then(Commands.literal(gear.name().toLowerCase(Locale.ROOT)).executes(context -> with(context.getSource(), mob -> {
                ReworkedGolem.of(mob).mutantrework$brain().outfit(gear);
                return 1;
            })));
        }
        LiteralArgumentBuilder<CommandSourceStack> attacks = Commands.literal("ataque");
        for (GolemAction action : GolemAction.values()) {
            attacks.then(Commands.literal(action.name().toLowerCase(Locale.ROOT)).executes(context -> with(context.getSource(), mob -> {
                LivingEntity target = mob.getTarget();
                if (target == null) return 0;
                ReworkedGolem.of(mob).mutantrework$brain().begin(action, target);
                return 1;
            })));
        }
        event.getDispatcher().register(Commands.literal(MutantRework.MOD_ID).requires(source -> source.hasPermission(2))
                .then(Commands.literal("golem").then(gears).then(attacks)
                        .then(Commands.literal("nivel").then(Commands.argument("nivel", IntegerArgumentType.integer(0, ReworkedGolem.MAX_LEVEL))
                                .executes(context -> with(context.getSource(), mob -> {
                                    ReworkedGolem.of(mob).mutantrework$brain().setLevel(IntegerArgumentType.getInteger(context, "nivel"));
                                    return 1;
                                }))))));
    }

    private static int with(CommandSourceStack source, ToIntFunction<MutantSnowGolem> action) {
        Vec3 at = source.getPosition();
        return source.getLevel().getEntitiesOfClass(MutantSnowGolem.class, new AABB(at, at).inflate(32.0)).stream()
                .min(Comparator.comparingDouble(mob -> mob.distanceToSqr(at))).map(action::applyAsInt).orElse(0);
    }
}
