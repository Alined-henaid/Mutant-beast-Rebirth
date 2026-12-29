package com.mutantrework.entity;

import com.mutantrework.MutantRework;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Entidades propias. Salvo el jinete, ninguna se guarda en disco: solo existen mientras dura la pelea. */
public final class ModEntities {
    private static final DeferredRegister<EntityType<?>> REGISTRY =
            DeferredRegister.create(Registries.ENTITY_TYPE, MutantRework.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<ZombieRock>> ZOMBIE_ROCK = register("zombie_rock",
            EntityType.Builder.<ZombieRock>of(ZombieRock::new, MobCategory.MISC).sized(1.4F, 1.4F).fireImmune()
                    .clientTrackingRange(8).updateInterval(1));
    public static final DeferredHolder<EntityType<?>, EntityType<ThrownAxe>> THROWN_AXE = register("thrown_axe",
            EntityType.Builder.<ThrownAxe>of(ThrownAxe::new, MobCategory.MISC).sized(1.2F, 1.2F).fireImmune()
                    .clientTrackingRange(8).updateInterval(1));
    public static final DeferredHolder<EntityType<?>, EntityType<ArmorBearer>> ARMOR_BEARER = register("armor_bearer",
            EntityType.Builder.<ArmorBearer>of(ArmorBearer::new, MobCategory.MONSTER).sized(0.6F, 1.95F)
                    .eyeHeight(1.74F).fireImmune().clientTrackingRange(8));

    public static final DeferredHolder<EntityType<?>, EntityType<ZombieGrip>> ZOMBIE_GRIP = register("zombie_grip",
            EntityType.Builder.<ZombieGrip>of(ZombieGrip::new, MobCategory.MISC).sized(0.6F, 1.8F).fireImmune()
                    .clientTrackingRange(6).updateInterval(2));

    public static final DeferredHolder<EntityType<?>, EntityType<HunterBolt>> HUNTER_BOLT = register("hunter_bolt",
            EntityType.Builder.<HunterBolt>of(HunterBolt::new, MobCategory.MISC).sized(0.4F, 0.4F).fireImmune()
                    .clientTrackingRange(8).updateInterval(1));
    public static final DeferredHolder<EntityType<?>, EntityType<HunterGrenade>> HUNTER_GRENADE = register("hunter_grenade",
            EntityType.Builder.<HunterGrenade>of(HunterGrenade::new, MobCategory.MISC).sized(0.35F, 0.35F).fireImmune()
                    .clientTrackingRange(6).updateInterval(4));
    public static final DeferredHolder<EntityType<?>, EntityType<Harpoon>> HARPOON = register("harpoon",
            EntityType.Builder.<Harpoon>of(Harpoon::new, MobCategory.MISC).sized(0.5F, 0.5F).fireImmune()
                    .clientTrackingRange(8).updateInterval(1));
    public static final DeferredHolder<EntityType<?>, EntityType<SkeletonTrap>> SKELETON_TRAP = register("skeleton_trap",
            EntityType.Builder.<SkeletonTrap>of(SkeletonTrap::new, MobCategory.MISC).sized(0.7F, 0.25F).fireImmune()
                    .clientTrackingRange(6).updateInterval(1));
    public static final DeferredHolder<EntityType<?>, EntityType<NetTrap>> NET_TRAP = register("net_trap",
            EntityType.Builder.<NetTrap>of(NetTrap::new, MobCategory.MISC).sized(1.0F, 1.8F).fireImmune()
                    .clientTrackingRange(6).updateInterval(1));
    public static final DeferredHolder<EntityType<?>, EntityType<SeveredArm>> SEVERED_ARM = register("severed_arm",
            EntityType.Builder.<SeveredArm>of(SeveredArm::new, MobCategory.MONSTER).sized(0.8F, 1.7F).eyeHeight(1.25F)
                    .fireImmune().clientTrackingRange(8).updateInterval(1));

    public static final DeferredHolder<EntityType<?>, EntityType<Courier>> COURIER = register("courier",
            EntityType.Builder.<Courier>of(Courier::new, MobCategory.MONSTER).sized(0.6F, 1.95F)
                    .eyeHeight(1.74F).clientTrackingRange(8));
    public static final DeferredHolder<EntityType<?>, EntityType<Anchor>> ANCHOR = register("anchor",
            EntityType.Builder.<Anchor>of(Anchor::new, MobCategory.MISC).sized(0.8F, 0.8F).fireImmune()
                    .clientTrackingRange(8).updateInterval(1));

    public static final DeferredHolder<EntityType<?>, EntityType<SiloCreeper>> SILO_CREEPER = register("silo_creeper",
            EntityType.Builder.<SiloCreeper>of(SiloCreeper::new, MobCategory.MISC).sized(0.5F, 0.8F).fireImmune()
                    .clientTrackingRange(8).updateInterval(1));
    public static final DeferredHolder<EntityType<?>, EntityType<StickyBomb>> STICKY_BOMB = register("sticky_bomb",
            EntityType.Builder.<StickyBomb>of(StickyBomb::new, MobCategory.MISC).sized(0.6F, 0.6F).fireImmune()
                    .clientTrackingRange(8).updateInterval(1));
    public static final DeferredHolder<EntityType<?>, EntityType<CreeperDrill>> CREEPER_DRILL = register("creeper_drill",
            EntityType.Builder.<CreeperDrill>of(CreeperDrill::new, MobCategory.MISC).sized(0.5F, 0.5F).fireImmune()
                    .clientTrackingRange(8).updateInterval(1));
    public static final DeferredHolder<EntityType<?>, EntityType<CreeperDrone>> CREEPER_DRONE = register("creeper_drone",
            EntityType.Builder.<CreeperDrone>of(CreeperDrone::new, MobCategory.MISC).sized(0.9F, 0.5F).fireImmune()
                    .clientTrackingRange(8).updateInterval(1));
    public static final DeferredHolder<EntityType<?>, EntityType<GiftDrone>> GIFT_DRONE = register("gift_drone",
            EntityType.Builder.<GiftDrone>of(GiftDrone::new, MobCategory.MISC).sized(0.9F, 0.6F).fireImmune()
                    .clientTrackingRange(8).updateInterval(1));
    public static final DeferredHolder<EntityType<?>, EntityType<CrossbowDrone>> CROSSBOW_DRONE = register("crossbow_drone",
            EntityType.Builder.<CrossbowDrone>of(CrossbowDrone::new, MobCategory.MISC).sized(1.0F, 0.8F).fireImmune()
                    .clientTrackingRange(8).updateInterval(1));
    public static final DeferredHolder<EntityType<?>, EntityType<CreeperHead>> CREEPER_HEAD = register("creeper_head",
            EntityType.Builder.<CreeperHead>of(CreeperHead::new, MobCategory.MISC).sized(1.1F, 1.0F).fireImmune()
                    .clientTrackingRange(8).updateInterval(1));
    public static final DeferredHolder<EntityType<?>, EntityType<CreeperBomb>> CREEPER_BOMB = register("creeper_bomb",
            EntityType.Builder.<CreeperBomb>of(CreeperBomb::new, MobCategory.MISC).sized(0.5F, 0.5F).fireImmune()
                    .clientTrackingRange(8).updateInterval(1));
    public static final DeferredHolder<EntityType<?>, EntityType<RollingTnt>> ROLLING_TNT = register("rolling_tnt",
            EntityType.Builder.<RollingTnt>of(RollingTnt::new, MobCategory.MISC).sized(1.95F, 1.95F).fireImmune()
                    .clientTrackingRange(8).updateInterval(1));
    public static final DeferredHolder<EntityType<?>, EntityType<EnergySphere>> ENERGY_SPHERE = register("energy_sphere",
            EntityType.Builder.<EnergySphere>of(EnergySphere::new, MobCategory.MISC).sized(1.0F, 1.0F).fireImmune()
                    .clientTrackingRange(8).updateInterval(20));
    public static final DeferredHolder<EntityType<?>, EntityType<RepairTorch>> REPAIR_TORCH = register("repair_torch",
            EntityType.Builder.<RepairTorch>of(RepairTorch::new, MobCategory.MISC).sized(0.6F, 1.0F).fireImmune()
                    .clientTrackingRange(8).updateInterval(1));
    public static final DeferredHolder<EntityType<?>, EntityType<GunBullet>> GUN_BULLET = register("gun_bullet",
            EntityType.Builder.<GunBullet>of(GunBullet::new, MobCategory.MISC).sized(0.15F, 0.15F).fireImmune()
                    .clientTrackingRange(6).updateInterval(20));
    public static final DeferredHolder<EntityType<?>, EntityType<BusterShot>> BUSTER_SHOT = register("buster_shot",
            EntityType.Builder.<BusterShot>of(BusterShot::new, MobCategory.MISC).sized(1.7F, 1.7F).fireImmune()
                    .clientTrackingRange(8).updateInterval(20));
    public static final DeferredHolder<EntityType<?>, EntityType<DraggedBlock>> DRAGGED_BLOCK = register("dragged_block",
            EntityType.Builder.<DraggedBlock>of(DraggedBlock::new, MobCategory.MISC).sized(0.95F, 0.95F).fireImmune()
                    .clientTrackingRange(8).updateInterval(1));

    /** Un agujero negro con el Enderman mutante dentro. */
    public static final DeferredHolder<EntityType<?>, EntityType<Rift>> RIFT = register("rift",
            EntityType.Builder.<Rift>of(Rift::new, MobCategory.MISC).sized(1.0F, 1.0F).fireImmune()
                    .clientTrackingRange(8).updateInterval(20));
    public static final DeferredHolder<EntityType<?>, EntityType<VoidArm>> VOID_ARM = register("void_arm",
            EntityType.Builder.<VoidArm>of(VoidArm::new, MobCategory.MISC).sized(0.6F, 0.6F).fireImmune()
                    .clientTrackingRange(8).updateInterval(1));
    public static final DeferredHolder<EntityType<?>, EntityType<EnderDecoy>> ENDER_DECOY = register("ender_decoy",
            EntityType.Builder.<EnderDecoy>of(EnderDecoy::new, MobCategory.MISC).sized(0.7F, 2.9F).fireImmune()
                    .clientTrackingRange(8).updateInterval(1));
    public static final DeferredHolder<EntityType<?>, EntityType<VoidChains>> VOID_CHAINS = register("void_chains",
            EntityType.Builder.<VoidChains>of(VoidChains::new, MobCategory.MISC).sized(3.0F, 2.5F).fireImmune()
                    .clientTrackingRange(8).updateInterval(1));
    public static final DeferredHolder<EntityType<?>, EntityType<KinesisHold>> KINESIS_HOLD = register("kinesis_hold",
            EntityType.Builder.<KinesisHold>of(KinesisHold::new, MobCategory.MISC).sized(1.0F, 1.8F).fireImmune()
                    .clientTrackingRange(8).updateInterval(1));
    public static final DeferredHolder<EntityType<?>, EntityType<VoidBlocks>> VOID_BLOCKS = register("void_blocks",
            EntityType.Builder.<VoidBlocks>of(VoidBlocks::new, MobCategory.MISC).sized(1.6F, 1.6F).fireImmune()
                    .clientTrackingRange(8).updateInterval(1));
    public static final DeferredHolder<EntityType<?>, EntityType<Impostor>> IMPOSTOR = register("impostor",
            EntityType.Builder.<Impostor>of(Impostor::new, MobCategory.MISC).sized(0.6F, 1.8F).eyeHeight(1.62F).fireImmune()
                    .clientTrackingRange(8));

    // Cerdos arana cazadores
    public static final DeferredHolder<EntityType<?>, EntityType<RiderBolt>> RIDER_BOLT = register("rider_bolt",
            EntityType.Builder.<RiderBolt>of(RiderBolt::new, MobCategory.MISC).sized(0.3F, 0.3F).fireImmune()
                    .clientTrackingRange(8).updateInterval(1));
    public static final DeferredHolder<EntityType<?>, EntityType<VenomPool>> VENOM_POOL = register("venom_pool",
            EntityType.Builder.<VenomPool>of(VenomPool::new, MobCategory.MISC).sized(0.5F, 0.3F).fireImmune()
                    .clientTrackingRange(8).updateInterval(20));
    public static final DeferredHolder<EntityType<?>, EntityType<PigTrap>> PIG_TRAP = register("pig_trap",
            EntityType.Builder.<PigTrap>of(PigTrap::new, MobCategory.MISC).sized(0.9F, 0.3F).fireImmune()
                    .clientTrackingRange(8).updateInterval(10));
    public static final DeferredHolder<EntityType<?>, EntityType<CallBeacon>> CALL_BEACON = register("call_beacon",
            EntityType.Builder.<CallBeacon>of(CallBeacon::new, MobCategory.MISC).sized(0.8F, 1.5F).fireImmune()
                    .clientTrackingRange(8).updateInterval(2));
    public static final DeferredHolder<EntityType<?>, EntityType<Flare>> FLARE = register("flare",
            EntityType.Builder.<Flare>of(Flare::new, MobCategory.MISC).sized(0.3F, 0.3F).fireImmune()
                    .clientTrackingRange(12).updateInterval(1));
    public static final DeferredHolder<EntityType<?>, EntityType<HookShot>> HOOK_SHOT = register("hook_shot",
            EntityType.Builder.<HookShot>of(HookShot::new, MobCategory.MISC).sized(0.35F, 0.35F).fireImmune()
                    .clientTrackingRange(8).updateInterval(1));

    // Golem de nieve
    public static final DeferredHolder<EntityType<?>, EntityType<GolemShot>> GOLEM_SHOT = register("golem_shot",
            EntityType.Builder.<GolemShot>of(GolemShot::new, MobCategory.MISC).sized(0.6F, 0.6F).fireImmune()
                    .clientTrackingRange(8).updateInterval(1));
    public static final DeferredHolder<EntityType<?>, EntityType<FrostHold>> FROST_HOLD = register("frost_hold",
            EntityType.Builder.<FrostHold>of(FrostHold::new, MobCategory.MISC).sized(2.0F, 2.5F).fireImmune()
                    .clientTrackingRange(8).updateInterval(5));
    public static final DeferredHolder<EntityType<?>, EntityType<MiniGolem>> MINI_GOLEM = register("mini_golem",
            EntityType.Builder.<MiniGolem>of(MiniGolem::new, MobCategory.MISC).sized(0.8F, 1.3F).fireImmune()
                    .clientTrackingRange(8).updateInterval(2));
    /** Lleva dentro el hacha del jugador: se guarda en disco. */
    public static final DeferredHolder<EntityType<?>, EntityType<PlayerAxe>> PLAYER_AXE = REGISTRY.register("player_axe",
            () -> EntityType.Builder.<PlayerAxe>of(PlayerAxe::new, MobCategory.MISC).sized(0.6F, 0.6F).fireImmune()
                    .clientTrackingRange(8).updateInterval(2).noSummon().build(MutantRework.id("player_axe").toString()));

    /** Se guarda en disco con su cerdo. */
    public static final DeferredHolder<EntityType<?>, EntityType<PigHunter>> PIG_HUNTER = REGISTRY.register("pig_hunter",
            () -> EntityType.Builder.<PigHunter>of(PigHunter::new, MobCategory.MONSTER).sized(0.6F, 1.9F).eyeHeight(1.7F)
                    .ridingOffset(-0.6F).clientTrackingRange(8).noSummon().build(MutantRework.id("pig_hunter").toString()));

    private ModEntities() {
    }

    private static <T extends Entity> DeferredHolder<EntityType<?>, EntityType<T>> register(
            String name, EntityType.Builder<T> builder) {
        return REGISTRY.register(name, () -> builder.noSave().noSummon().build(MutantRework.id(name).toString()));
    }

    public static void register(IEventBus modBus) {
        REGISTRY.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent event) -> {
            event.put(ARMOR_BEARER.get(), Zombie.createAttributes().build());
            event.put(COURIER.get(), Zombie.createAttributes().build());
            event.put(SEVERED_ARM.get(), Mob.createMobAttributes().build());
            event.put(IMPOSTOR.get(), Impostor.createAttributes().build());
            event.put(PIG_HUNTER.get(), PigHunter.createAttributes().build());
        });
    }
}
