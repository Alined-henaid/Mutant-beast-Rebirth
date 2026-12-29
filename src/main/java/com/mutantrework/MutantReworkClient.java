package com.mutantrework;

import com.mutantrework.client.zombie.BusterRenderer;
import com.mutantrework.client.zombie.CourierRenderer;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import com.mutantrework.stage.MutantEgg;
import com.mutantrework.client.creeper.CreeperBodyLayer;
import com.mutantrework.client.creeper.CreeperModels;
import com.mutantrework.client.creeper.CreeperOverlay;
import com.mutantrework.client.creeper.CreeperRenderers;
import com.mutantrework.client.enderman.EndermanBodyLayer;
import com.mutantrework.client.enderman.EndermanOverlay;
import com.mutantrework.client.enderman.EndermanRenderers;
import com.mutantrework.client.golem.GolemGearLayer;
import com.mutantrework.client.golem.GolemModels;
import com.mutantrework.client.golem.GolemRenderers;
import com.mutantrework.client.golem.GolemScreen;
import com.mutantrework.client.item.GearItemRenderer;
import com.mutantrework.client.pig.PigGearLayer;
import com.mutantrework.client.pig.PigModels;
import com.mutantrework.client.pig.PigOverlay;
import com.mutantrework.client.pig.PigRenderers;
import com.mutantrework.client.pig.RiderRenderer;
import com.mutantrework.client.skeleton.HunterModels;
import com.mutantrework.client.skeleton.HunterRenderers;
import com.mutantrework.client.skeleton.NetRenderer;
import com.mutantrework.client.skeleton.NetStruggle;
import com.mutantrework.client.skeleton.SkeletonGearLayer;
import com.mutantrework.client.vfx.VfxConfig;
import com.mutantrework.client.vfx.particle.VfxParticle;
import com.mutantrework.client.zombie.AxeRenderer;
import com.mutantrework.client.zombie.BearerRenderer;
import com.mutantrework.client.zombie.RockRenderer;
import com.mutantrework.client.zombie.ZombieGearLayer;
import com.mutantrework.client.zombie.ZombieGearModel;
import com.mutantrework.entity.ModEntities;
import com.mutantrework.golem.GolemItems;
import com.mutantrework.vfx.ModParticles;
import com.mutantrework.zombie.Gear;
import fuzs.mutantmonsters.client.renderer.entity.MutantCreeperRenderer;
import fuzs.mutantmonsters.client.renderer.entity.MutantEndermanRenderer;
import fuzs.mutantmonsters.client.renderer.entity.MutantSkeletonRenderer;
import fuzs.mutantmonsters.client.renderer.entity.MutantSnowGolemRenderer;
import fuzs.mutantmonsters.client.renderer.entity.MutantZombieRenderer;
import fuzs.mutantmonsters.client.renderer.entity.SpiderPigRenderer;
import fuzs.mutantmonsters.init.ModEntityTypes;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/** Solo cliente: configuracion visual, boton en la lista de mods y particulas. */
@Mod(value = MutantRework.MOD_ID, dist = Dist.CLIENT)
public class MutantReworkClient {
    public MutantReworkClient(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, VfxConfig.SPEC);
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        modBus.addListener(MutantReworkClient::registerParticles);
        modBus.addListener(MutantReworkClient::registerModels);
        modBus.addListener(MutantReworkClient::registerRenderers);
        modBus.addListener(MutantReworkClient::addLayers);
        modBus.addListener(MutantReworkClient::registerGui);
        modBus.addListener(MutantReworkClient::registerColors);
        modBus.addListener(GearItemRenderer::register);
        modBus.addListener(RegisterMenuScreensEvent.class, event -> event.register(GolemItems.MENU.get(), GolemScreen::new));
    }

    private static void registerModels(EntityRenderersEvent.RegisterLayerDefinitions event) {
        for (Gear gear : Gear.values()) {
            event.registerLayerDefinition(ZombieGearModel.layer(gear), () -> ZombieGearModel.create(gear));
        }
        event.registerLayerDefinition(ZombieGearModel.CANNON, ZombieGearModel::createCannon);
        event.registerLayerDefinition(ZombieGearModel.SHIELD, ZombieGearModel::createShield);
        for (HunterModels model : HunterModels.values()) event.registerLayerDefinition(model.layer, model::create);
        for (PigModels model : PigModels.values()) event.registerLayerDefinition(model.layer, model::create);
        for (GolemModels model : GolemModels.values()) event.registerLayerDefinition(model.layer, model::create);
        for (CreeperModels model : CreeperModels.values()) event.registerLayerDefinition(model.layer, model::create);
    }

    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.ZOMBIE_ROCK.get(), RockRenderer::new);
        event.registerEntityRenderer(ModEntities.THROWN_AXE.get(), AxeRenderer::new);
        event.registerEntityRenderer(ModEntities.BUSTER_SHOT.get(), BusterRenderer::new);
        event.registerEntityRenderer(ModEntities.ARMOR_BEARER.get(), BearerRenderer::new);
        event.registerEntityRenderer(ModEntities.COURIER.get(), CourierRenderer::new);
        event.registerEntityRenderer(ModEntities.ANCHOR.get(), HunterRenderers.AnchorRenderer::new);
        event.registerEntityRenderer(ModEntities.HUNTER_BOLT.get(), HunterRenderers.Bolt::new);
        event.registerEntityRenderer(ModEntities.HUNTER_GRENADE.get(), HunterRenderers.Grenade::new);
        event.registerEntityRenderer(ModEntities.HARPOON.get(), HunterRenderers.HarpoonRenderer::new);
        event.registerEntityRenderer(ModEntities.SKELETON_TRAP.get(), HunterRenderers.Trap::new);
        event.registerEntityRenderer(ModEntities.SEVERED_ARM.get(), HunterRenderers.Arm::new);
        event.registerEntityRenderer(ModEntities.NET_TRAP.get(), NetRenderer::new);
        event.registerEntityRenderer(ModEntities.SILO_CREEPER.get(), CreeperRenderers.Silo::new);
        event.registerEntityRenderer(ModEntities.STICKY_BOMB.get(), CreeperRenderers.Sticky::new);
        event.registerEntityRenderer(ModEntities.CREEPER_DRILL.get(), CreeperRenderers.Drill::new);
        event.registerEntityRenderer(ModEntities.CREEPER_DRONE.get(), CreeperRenderers.Drone::new);
        event.registerEntityRenderer(ModEntities.GIFT_DRONE.get(), CreeperRenderers.Gift::new);
        event.registerEntityRenderer(ModEntities.CROSSBOW_DRONE.get(), CreeperRenderers.Crossbow::new);
        event.registerEntityRenderer(ModEntities.CREEPER_HEAD.get(), CreeperRenderers.Head::new);
        event.registerEntityRenderer(ModEntities.CREEPER_BOMB.get(), CreeperRenderers.Bomb::new);
        event.registerEntityRenderer(ModEntities.ROLLING_TNT.get(), CreeperRenderers.Rolling::new);
        event.registerEntityRenderer(ModEntities.ENERGY_SPHERE.get(), CreeperRenderers.Sphere::new);
        event.registerEntityRenderer(ModEntities.REPAIR_TORCH.get(), CreeperRenderers.Torch::new);
        event.registerEntityRenderer(ModEntities.DRAGGED_BLOCK.get(), CreeperRenderers.Dragged::new);
        event.registerEntityRenderer(ModEntities.RIFT.get(), EndermanRenderers.RiftRenderer::new);
        event.registerEntityRenderer(ModEntities.VOID_ARM.get(), EndermanRenderers.ArmRenderer::new);
        event.registerEntityRenderer(ModEntities.ENDER_DECOY.get(), EndermanRenderers.DecoyRenderer::new);
        event.registerEntityRenderer(ModEntities.VOID_CHAINS.get(), EndermanRenderers.ChainsRenderer::new);
        event.registerEntityRenderer(ModEntities.KINESIS_HOLD.get(), EndermanRenderers.HoldRenderer::new);
        event.registerEntityRenderer(ModEntities.VOID_BLOCKS.get(), EndermanRenderers.BlocksRenderer::new);
        event.registerEntityRenderer(ModEntities.IMPOSTOR.get(), EndermanRenderers.CopyRenderer::new);
        event.registerEntityRenderer(ModEntities.PIG_HUNTER.get(), RiderRenderer::new);
        event.registerEntityRenderer(ModEntities.RIDER_BOLT.get(), PigRenderers.Bolt::new);
        event.registerEntityRenderer(ModEntities.ZOMBIE_GRIP.get(), PigRenderers.Nothing::new);
        event.registerEntityRenderer(ModEntities.GUN_BULLET.get(), PigRenderers.Nothing::new);
        event.registerEntityRenderer(ModEntities.VENOM_POOL.get(), PigRenderers.Nothing::new);
        event.registerEntityRenderer(ModEntities.PIG_TRAP.get(), PigRenderers.Trap::new);
        event.registerEntityRenderer(ModEntities.CALL_BEACON.get(), PigRenderers.Beacon::new);
        event.registerEntityRenderer(ModEntities.FLARE.get(), PigRenderers.FlareRenderer::new);
        event.registerEntityRenderer(ModEntities.HOOK_SHOT.get(), PigRenderers.Hook::new);
        event.registerEntityRenderer(ModEntities.GOLEM_SHOT.get(), GolemRenderers.Shot::new);
        event.registerEntityRenderer(ModEntities.FROST_HOLD.get(), GolemRenderers.Hold::new);
        event.registerEntityRenderer(ModEntities.MINI_GOLEM.get(), GolemRenderers.Mini::new);
        event.registerEntityRenderer(ModEntities.PLAYER_AXE.get(), GolemRenderers.Axe::new);
    }

    private static void addLayers(EntityRenderersEvent.AddLayers event) {
        if (event.getRenderer(ModEntityTypes.MUTANT_ZOMBIE_ENTITY_TYPE.value()) instanceof MutantZombieRenderer renderer) {
            renderer.addLayer(new ZombieGearLayer(renderer, event.getEntityModels(), event.getContext().getBlockRenderDispatcher()));
        }
        if (event.getRenderer(ModEntityTypes.MUTANT_SKELETON_ENTITY_TYPE.value()) instanceof MutantSkeletonRenderer renderer) {
            renderer.addLayer(new SkeletonGearLayer(renderer, event.getEntityModels()));
        }
        if (event.getRenderer(ModEntityTypes.MUTANT_CREEPER_ENTITY_TYPE.value()) instanceof MutantCreeperRenderer renderer) {
            renderer.addLayer(new CreeperBodyLayer(renderer, event.getEntityModels()));
        }
        if (event.getRenderer(ModEntityTypes.MUTANT_ENDERMAN_ENTITY_TYPE.value()) instanceof MutantEndermanRenderer renderer) {
            renderer.addLayer(new EndermanBodyLayer(renderer));
        }
        if (event.getRenderer(ModEntityTypes.SPIDER_PIG_ENTITY_TYPE.value()) instanceof SpiderPigRenderer renderer) {
            renderer.addLayer(new PigGearLayer(renderer, event.getEntityModels()));
        }
        if (event.getRenderer(ModEntityTypes.MUTANT_SNOW_GOLEM_ENTITY_TYPE.value()) instanceof MutantSnowGolemRenderer renderer) {
            renderer.addLayer(new GolemGearLayer(renderer, event.getEntityModels(), event.getContext().getBlockRenderDispatcher()));
        }
    }

    private static void registerColors(RegisterColorHandlersEvent.Item event) {
        MutantEgg.ALL.forEach(egg -> event.register((stack, layer) -> egg.get().color(layer), egg.get()));
    }

    private static void registerGui(RegisterGuiLayersEvent event) {
        event.registerAboveAll(MutantRework.id("net"), NetStruggle::draw);
        event.registerAboveAll(MutantRework.id("creeper"), CreeperOverlay::draw);
        event.registerAboveAll(MutantRework.id("enderman"), EndermanOverlay::draw);
        event.registerAboveAll(MutantRework.id("pig"), PigOverlay::draw);
    }

    private static void registerParticles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(ModParticles.SMOKE.get(), sprites -> VfxParticle.provider(VfxParticle.Style.SMOKE, sprites));
        event.registerSpriteSet(ModParticles.GLOW.get(), sprites -> VfxParticle.provider(VfxParticle.Style.GLOW, sprites));
        event.registerSpriteSet(ModParticles.SPARK.get(), sprites -> VfxParticle.provider(VfxParticle.Style.SPARK, sprites));
        event.registerSpriteSet(ModParticles.DEBRIS.get(), sprites -> VfxParticle.provider(VfxParticle.Style.DEBRIS, sprites));
    }
}
