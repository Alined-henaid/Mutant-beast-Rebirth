package com.mutantrework.client.item;

import com.mutantrework.client.golem.GolemModels;
import com.mutantrework.client.pig.PigGearLayer;
import com.mutantrework.client.pig.PigModels;
import com.mutantrework.client.skeleton.CrossbowModel;
import com.mutantrework.client.skeleton.HunterModels;
import com.mutantrework.client.zombie.ZombieGearModel;
import com.mutantrework.golem.GolemItems;
import com.mutantrework.pig.PigRegistry;
import com.mutantrework.zombie.Gear;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import org.joml.Matrix3f;
import org.joml.Quaternionf;

/**
 * Hacha del zombie, ballesta con arpon, huevo mecanizado, baliza y armadura del cerdo con el mismo modelo que llevan los mobs. Aqui se centran en
 * la casilla; el giro y el tamano de cada vista estan en el {@code display} de sus json.
 */
public final class GearItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static final float AXE_SCALE = 0.4F;
    private static final float CROSSBOW_SCALE = 0.38F;
    private static final float PIG_SCALE = 0.62F;
    private static final float BEACON_SCALE = 0.8F;
    /** Como en un icono: el mango sube hacia la derecha y el filo mira abajo a la derecha. */
    private static final Quaternionf AXE_TURN = diagonal();

    private final ZombieGearModel axe;
    private final CrossbowModel crossbow;
    private final ModelPart harpoon;
    private final ModelPart egg;
    private final ModelPart pigArmor;
    private final ModelPart beacon;

    private GearItemRenderer(Minecraft game) {
        super(game.getBlockEntityRenderDispatcher(), game.getEntityModels());
        this.axe = new ZombieGearModel(game.getEntityModels(), Gear.AXE);
        this.axe.setLook(1);
        this.crossbow = new CrossbowModel(game.getEntityModels().bakeLayer(HunterModels.CROSSBOW.layer));
        this.harpoon = game.getEntityModels().bakeLayer(HunterModels.HARPOON.layer);
        this.egg = game.getEntityModels().bakeLayer(GolemModels.EGG.layer);
        this.pigArmor = PigGearLayer.forItem(game.getEntityModels());
        this.beacon = game.getEntityModels().bakeLayer(PigModels.BEACON.layer);
    }

    public static void register(RegisterClientExtensionsEvent event) {
        event.registerItem(new Extensions(), GolemItems.ZOMBIE_AXE, GolemItems.MECHANIZED_EGG, PigRegistry.PIG_ARMOR, PigRegistry.CALL_BEACON);
        event.registerItem(new Extensions() {
            @Override
            public HumanoidModel.ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
                return hand == InteractionHand.MAIN_HAND ? HumanoidModel.ArmPose.CROSSBOW_HOLD : null;
            }
        }, PigRegistry.HARPOON_CROSSBOW);
    }

    private static Quaternionf diagonal() {
        float d = (float) Math.sqrt(0.5);
        // Por columnas: a donde van la x, la y y la z del modelo
        return new Quaternionf().setFromNormalized(new Matrix3f(0.0F, 0.0F, -1.0F, d, -d, 0.0F, -d, -d, 0.0F));
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        pose.pushPose();
        pose.translate(0.5F, 0.5F, 0.5F);
        if (stack.is(GolemItems.ZOMBIE_AXE)) {
            pose.scale(AXE_SCALE, AXE_SCALE, AXE_SCALE);
            pose.mulPose(AXE_TURN);
            pose.translate(0.0F, -2.0F / 16.0F, 13.0F / 16.0F);
            this.axe.renderAxe(pose, ItemRenderer.getFoilBufferDirect(buffers, RenderType.entityCutoutNoCull(ZombieGearModel.texture(1)), false, stack.hasFoil()),
                    light, overlay, -1);
            this.axe.renderAxe(pose, buffers.getBuffer(RenderType.eyes(ZombieGearModel.glow(1))), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1);
        } else if (stack.is(PigRegistry.HARPOON_CROSSBOW)) {
            boolean loaded = !isSpent(stack, context);
            pose.scale(CROSSBOW_SCALE, CROSSBOW_SCALE, CROSSBOW_SCALE);
            // Derecha y apuntando hacia -z
            pose.mulPose(Axis.ZP.rotationDegrees(180.0F));
            pose.translate(0.0F, 2.0F / 16.0F, 8.0F / 16.0F);
            this.crossbow.pose(loaded ? 1.0F : 0.0F, false);
            this.crossbow.render(pose, buffers, light, overlay, -1, false);
            if (loaded) {
                pose.translate(0.0F, -6.5F / 16.0F, -13.0F / 16.0F);
                this.harpoon.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(HunterModels.texture(false))), light, overlay);
            }
        } else if (stack.is(PigRegistry.PIG_ARMOR)) {
            pose.scale(PIG_SCALE, PIG_SCALE, PIG_SCALE);
            pose.mulPose(Axis.XP.rotationDegrees(180.0F));
            // Su centro: algo por delante de la cadera
            pose.translate(0.0F, -13.0F / 16.0F, 4.0F / 16.0F);
            this.pigArmor.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(PigModels.TEXTURE)), light, overlay);
        } else if (stack.is(PigRegistry.CALL_BEACON)) {
            pose.scale(BEACON_SCALE, BEACON_SCALE, BEACON_SCALE);
            pose.mulPose(Axis.XP.rotationDegrees(180.0F));
            pose.translate(0.0F, -15.0F / 16.0F, 0.0F);
            this.beacon.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(PigModels.TEXTURE)), light, overlay);
            this.beacon.render(pose, buffers.getBuffer(RenderType.eyes(PigModels.GLOW)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        } else {
            pose.mulPose(Axis.XP.rotationDegrees(180.0F));
            pose.translate(0.0F, 1.0F / 16.0F, 0.0F);
            this.egg.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(GolemModels.TEXTURE)), light, overlay);
            this.egg.render(pose, buffers.getBuffer(RenderType.eyes(GolemModels.GLOW)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        }
        pose.popPose();
    }

    /** Recien disparada, en la mano del propio jugador. */
    private static boolean isSpent(ItemStack stack, ItemDisplayContext context) {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && context.firstPerson() && player.getCooldowns().isOnCooldown(stack.getItem());
    }

    private static class Extensions implements IClientItemExtensions {
        /** Uno para todos. Los modelos aun no existen cuando se registra. */
        private static GearItemRenderer renderer;

        @Override
        public BlockEntityWithoutLevelRenderer getCustomRenderer() {
            if (renderer == null) renderer = new GearItemRenderer(Minecraft.getInstance());
            return renderer;
        }
    }
}
