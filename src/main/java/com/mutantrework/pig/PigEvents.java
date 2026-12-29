package com.mutantrework.pig;

import com.mutantrework.MutantsConfig;
import com.mutantrework.golem.GolemEvents;
import com.mutantrework.stage.WorldStage;
import com.mutantrework.stage.Stage;
import com.mutantrework.MutantRework;
import com.mutantrework.ReworkConfig;
import com.mutantrework.entity.PigHunter;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import com.mutantrework.zombie.ZombieCombat;
import com.mojang.brigadier.Command;
import fuzs.mutantmonsters.init.ModEntityTypes;
import fuzs.mutantmonsters.world.entity.mutant.MutantSkeleton;
import fuzs.mutantmonsters.world.entity.mutant.SpiderPig;
import net.minecraft.commands.Commands;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.UUID;

@EventBusSubscriber(modid = MutantRework.MOD_ID)
public final class PigEvents {
    private static final double SPACING = 128.0;

    private PigEvents() {
    }

    // --- Dano ---

    @SubscribeEvent
    static void onIncoming(LivingIncomingDamageEvent event) {
        if (event.getEntity().hasEffect(PigRegistry.WOUND)) {
            event.setAmount(event.getAmount() * (1.0F + ReworkConfig.PIG_WOUND.get().floatValue() / 100.0F));
        }
    }

    @SubscribeEvent
    static void onHurt(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof SpiderPig pig) || !(pig.level() instanceof ServerLevel level) || !pig.isAlive()) return;
        PigBrain brain = ReworkedPig.of(pig).mutantrework$brain();
        if (brain != null) brain.onHurt(level, event.getSource());
    }

    /** Debil no le interesa a nadie, y el tampoco ataca. */
    @SubscribeEvent
    static void onTarget(LivingChangeTargetEvent event) {
        if (isWeak(event.getNewAboutToBeSetTarget()) || isWeak(event.getEntity()) && event.getNewAboutToBeSetTarget() != null) event.setCanceled(true);
    }

    private static boolean isWeak(Entity entity) {
        return entity instanceof SpiderPig pig && !pig.isTame() && ReworkedPig.of(pig).mutantrework$has(ReworkedPig.WEAK);
    }

    // --- Domesticar: pocion, chuleta y silla ---

    @SubscribeEvent
    static void onPotion(ProjectileImpactEvent event) {
        if (!(event.getProjectile() instanceof ThrownPotion potion) || !(potion.level() instanceof ServerLevel level)) return;
        PotionContents contents = potion.getItem().getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
        boolean heals = false;
        for (var effect : contents.getAllEffects()) heals |= effect.is(MobEffects.HEAL);
        if (!heals) return;
        for (SpiderPig pig : level.getEntitiesOfClass(SpiderPig.class, new AABB(event.getRayTraceResult().getLocation(),
                event.getRayTraceResult().getLocation()).inflate(4.0, 2.0, 4.0), PigEvents::isWeak)) {
            if (ReworkedPig.of(pig).mutantrework$has(ReworkedPig.CURED)) continue;
            ReworkedPig.of(pig).mutantrework$set(ReworkedPig.CURED, true);
            Vfx.send(level, VfxType.SPIRAL, pig.position(), Vec3.ZERO, 1.3F, 0xFF7FB0, 30, pig);
        }
    }

    @SubscribeEvent
    static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (!isWeak(event.getTarget())) return;
        SpiderPig pig = (SpiderPig) event.getTarget();
        ReworkedPig state = ReworkedPig.of(pig);
        ItemStack stack = event.getItemStack();
        boolean feeds = stack.is(Items.PORKCHOP) && state.mutantrework$has(ReworkedPig.CURED) && !state.mutantrework$has(ReworkedPig.FED);
        boolean saddles = stack.is(Items.SADDLE) && state.mutantrework$has(ReworkedPig.FED);
        // Nada mas funciona con el mientras esta debil
        event.setCanceled(true);
        event.setCancellationResult(feeds || saddles ? InteractionResult.sidedSuccess(pig.level().isClientSide()) : InteractionResult.PASS);
        if (!(pig.level() instanceof ServerLevel level) || !feeds && !saddles) return;
        Player player = event.getEntity();
        stack.consume(1, player);
        if (feeds) {
            state.mutantrework$set(ReworkedPig.FED, true);
            pig.heal(10.0F);
            pig.playSound(SoundEvents.GENERIC_EAT, 1.0F, 0.9F);
            Vfx.send(level, VfxType.HEARTS, pig.position().add(0.0, 1.4, 0.0), Vec3.ZERO, 0.9F, 0xFF5A78, 30, pig);
            return;
        }
        state.mutantrework$setRole(RiderRole.NONE);
        for (int flag : new int[]{ReworkedPig.WEAK, ReworkedPig.CURED, ReworkedPig.FED}) state.mutantrework$set(flag, false);
        pig.tame(player);
        pig.equipSaddle(new ItemStack(Items.SADDLE), player.getSoundSource());
        pig.playSound(SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1.4F, 0.8F);
        Vfx.send(level, VfxType.HEARTS, pig.position().add(0.0, 1.4, 0.0), Vec3.ZERO, 1.2F, 0xF4F4F0, 24, pig);
    }

    // --- Armadura del domado ---

    public static boolean isArmored(SpiderPig pig) {
        return pig.getBodyArmorItem().is(PigRegistry.PIG_ARMOR.get());
    }

    /** Se la pone su dueno, y se la quita con tijeras como la del lobo. */
    @SubscribeEvent
    static void onArmor(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof SpiderPig pig) || !pig.isAlive() || !pig.isOwnedBy(event.getEntity())) return;
        ItemStack stack = event.getItemStack();
        boolean wears = stack.is(PigRegistry.PIG_ARMOR.get()) && !pig.isBaby() && pig.getBodyArmorItem().isEmpty();
        boolean shears = stack.canPerformAction(ItemAbilities.SHEARS_REMOVE_ARMOR) && isArmored(pig);
        if (!wears && !shears) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(pig.level().isClientSide()));
        if (!(pig.level() instanceof ServerLevel level)) return;
        Player player = event.getEntity();
        if (wears) {
            pig.setBodyArmorItem(stack.consumeAndReturn(1, player));
            pig.playSound(SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 1.4F, 0.8F);
            Vfx.send(level, VfxType.SPIRAL, pig.position(), Vec3.ZERO, 1.3F, 0xC4D0DA, 24, pig);
            return;
        }
        stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(event.getHand()));
        pig.playSound(SoundEvents.ARMOR_UNEQUIP_WOLF, 1.2F, 0.8F);
        ItemStack armor = pig.getBodyArmorItem();
        pig.setBodyArmorItem(ItemStack.EMPTY);
        pig.spawnAtLocation(armor, 0.5F);
    }

    // --- Botin ---

    /** Muera montado o a pie: cada jinete tira una vez. */
    @SubscribeEvent
    static void onRiderDrops(LivingDropsEvent event) {
        if (event.getEntity() instanceof PigHunter rider && rider.isSteel() && rider.level() instanceof ServerLevel level
                && rider.getRandom().nextDouble() * 100.0 < ReworkConfig.PIG_ARMOR_DROP.get()) {
            GolemEvents.prize(level, event, PigRegistry.PIG_ARMOR.get());
        }
    }

    @SubscribeEvent
    static void onDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof MutantSkeleton mob) || !(mob.level() instanceof ServerLevel level) || !ReworkConfig.HARPOON_DROP.get()) return;
        if (Stage.isStart(mob)) return;
        GolemEvents.prize(level, event, PigRegistry.HARPOON_CROSSBOW.get());
    }

    // --- Aparicion ---

    @SubscribeEvent
    static void onSpawn(FinalizeSpawnEvent event) {
        if (event.getSpawnType() != MobSpawnType.NATURAL || event.getEntity().getType() != EntityType.SKELETON || !ReworkConfig.PIG_REWORK.get()) return;
        ServerLevel level = event.getLevel().getLevel();
        if (WorldStage.get(level.getServer()) == Stage.START) return;
        if (level.dimension() != Level.OVERWORLD || level.random.nextDouble() * 100.0 >= ReworkConfig.PIG_SPAWN_CHANCE.get() * MutantsConfig.HUNTERS.spawn().get() / 100.0) return;
        if (!level.getEntitiesOfClass(PigHunter.class, event.getEntity().getBoundingBox().inflate(SPACING)).isEmpty()) return;
        if (spawnTrio(level, event.getEntity().position(), true)) event.setSpawnCancelled(true);
    }

    /** Los tres, colgados si hay techo encima. */
    public static boolean spawnTrio(ServerLevel level, Vec3 center, boolean hidden) {
        UUID pack = UUID.randomUUID();
        RiderRole[] roles = {RiderRole.SHOOTER, RiderRole.TRAPPER, RiderRole.LANCER};
        int count = 0;
        for (RiderRole role : roles) {
            SpiderPig pig = ModEntityTypes.SPIDER_PIG_ENTITY_TYPE.value().create(level);
            if (pig == null) continue;
            Vec3 spot = null;
            for (int i = 0; i < 12 && spot == null; i++) {
                Vec3 at = center.add(Vec3.directionFromRotation(0.0F, count * 120.0F + i * 77.0F).scale(count == 0 && i == 0 ? 0.0 : 2.5 + i * 0.4));
                double ground = ZombieCombat.ground(level, at.x, at.y, at.z, 3, 4);
                if (Double.isNaN(ground)) continue;
                pig.setPos(at.x, ground, at.z);
                if (level.noCollision(pig, pig.getBoundingBox().expandTowards(0.0, 1.0, 0.0))) spot = pig.position();
            }
            if (spot == null) continue;
            float yaw = level.random.nextFloat() * 360.0F;
            ReworkedPig state = ReworkedPig.of(pig);
            state.mutantrework$setRole(role);
            state.mutantrework$setPack(pack);
            if (WorldStage.get(level.getServer()) == Stage.END) {
                state.mutantrework$set(ReworkedPig.STEEL, true);
                PigCombat.hasten(pig);
            }
            if (hidden) {
                state.mutantrework$set(ReworkedPig.HIDING, true);
                double roof = PigBrain.roof(pig, spot, 16.0);
                // La cuerda deja 1,5 bloques o mas y al jinete no le toca el techo
                if (roof - spot.y > 5.0) {
                    state.mutantrework$set(ReworkedPig.HANGING, true);
                    spot = new Vec3(spot.x, roof - 3.6, spot.z);
                }
            }
            pig.moveTo(spot.x, spot.y, spot.z, yaw, 0.0F);
            pig.setYHeadRot(yaw);
            pig.yBodyRot = yaw;
            level.addFreshEntity(pig);
            PigHunter rider = new PigHunter(pig, role);
            rider.setPack(pack);
            level.addFreshEntity(rider);
            rider.startRiding(pig, true);
            HuntPack.of(pack).seen(pig);
            HuntPack.of(pack).seen(rider);
            count++;
        }
        return count > 0;
    }

    /** Para probar sin esperar a que aparezcan: /mutantrework cazadores. */
    @SubscribeEvent
    static void onCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("mutantrework").requires(source -> source.hasPermission(2))
                .then(Commands.literal("cazadores").executes(context ->
                        spawnTrio(context.getSource().getLevel(), context.getSource().getPosition(), true) ? Command.SINGLE_SUCCESS : 0)));
    }

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 1200 == 0) HuntPack.prune(event.getServer().overworld().getGameTime());
    }

    @SubscribeEvent
    static void onStop(ServerStoppedEvent event) {
        HuntPack.clear();
    }

    /** Un esqueleto mutante ha rugido: el cerdo que alguien monte en plena pelea huye. */
    public static void roar(ServerLevel level, LivingEntity mob) {
        for (SpiderPig pig : level.getEntitiesOfClass(SpiderPig.class, mob.getBoundingBox().inflate(48.0))) {
            ReworkedPig state = ReworkedPig.of(pig);
            if (!(pig.getFirstPassenger() instanceof Player) || state.mutantrework$pack() == null
                    || HuntPack.of(state.mutantrework$pack()).isOver(level.getGameTime()) || state.mutantrework$brain() == null) continue;
            Vfx.send(level, VfxType.SHELL, pig.getBoundingBox().getCenter(), 2.0F, Vfx.REDSTONE, 12);
            state.mutantrework$brain().scare(false);
        }
    }
}
