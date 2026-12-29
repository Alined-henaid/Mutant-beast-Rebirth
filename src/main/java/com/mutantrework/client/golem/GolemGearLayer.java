package com.mutantrework.client.golem;

import com.mutantrework.ReworkConfig;
import com.mutantrework.client.zombie.ZombieGearModel;
import com.mutantrework.golem.GolemAction;
import com.mutantrework.golem.GolemGear;
import com.mutantrework.golem.ReworkedGolem;
import com.mutantrework.zombie.Gear;
import com.mojang.blaze3d.vertex.PoseStack;
import fuzs.mutantmonsters.client.model.MutantSnowGolemModel;
import fuzs.mutantmonsters.world.entity.mutant.MutantSnowGolem;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;

/** Armadura de hielo y equipo del golem de nieve. */
public final class GolemGearLayer extends RenderLayer<MutantSnowGolem, MutantSnowGolemModel> {
    private static final GolemModels[] PIECES = {GolemModels.SKULL, GolemModels.RIBS, GolemModels.GREAVES, GolemModels.BOOTS, GolemModels.CROSSBOW};

    /** Uno por modelo con huesos, en el orden del enum. */
    private final ModelPart[][] rigs = new ModelPart[GolemModels.values().length][];
    private final ZombieGearModel axe;
    private final ModelPart axeFrost;
    private final BlockRenderDispatcher blocks;

    public GolemGearLayer(RenderLayerParent<MutantSnowGolem, MutantSnowGolemModel> parent, EntityModelSet models, BlockRenderDispatcher blocks) {
        super(parent);
        for (GolemModels model : GolemModels.values()) {
            if (model.ordinal() < GolemModels.ROCKET.ordinal()) this.rigs[model.ordinal()] = GolemModels.bake(models, model);
        }
        this.axe = new ZombieGearModel(models, Gear.AXE);
        this.axe.setLook(1);
        this.axeFrost = models.bakeLayer(GolemModels.AXE_FROST.layer);
        this.blocks = blocks;
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, MutantSnowGolem golem, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        if (golem.isInvisible() || !ReworkedGolem.enabled()) return;
        ReworkedGolem state = ReworkedGolem.of(golem);
        GolemGear gear = state.mutantrework$gear();
        int overlay = OverlayTexture.pack(OverlayTexture.u(0.0F), OverlayTexture.v(golem.hurtTime > 0 || golem.deathTime > 0));
        this.heldIce(pose, buffers, light, golem, state, partialTick);
        boolean forge = gear == GolemGear.AXE && ReworkConfig.GOLEM_FORGE.get();
        // El horno respira
        float fire = forge ? 0.85F + 0.15F * Mth.sin(ageInTicks * 0.13F) : 1.0F;
        int heat = FastColor.ARGB32.colorFromFloat(1.0F, fire, fire, fire);
        if (gear == GolemGear.AXE) {
            pose.pushPose();
            this.getParentModel().translateArm(false, pose);
            pose.translate(0.0F, 11.0F / 16.0F, 0.0F);
            pose.scale(0.9F, 0.9F, 0.9F);
            this.axe.renderAxe(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(ZombieGearModel.texture(1))), light, overlay, forge ? 0xFFC4D8EC : 0xFF9CC4FF);
            if (forge) {
                this.axe.renderAxe(pose, buffers.getBuffer(RenderType.eyes(ZombieGearModel.glow(1))), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, heat);
                this.axeFrost.render(pose, buffers.getBuffer(RenderType.entityTranslucent(GolemModels.TEXTURE)), light, overlay);
                this.axeFrost.render(pose, buffers.getBuffer(RenderType.eyes(GolemModels.GLOW)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, heat);
            }
            pose.popPose();
            this.draw(forge ? GolemModels.FORGE : GolemModels.SPIKES, pose, buffers, light, overlay, -1, heat);
        }
        for (int i = 0; i < PIECES.length; i++) {
            if ((state.mutantrework$pieces() & 1 << i) != 0) this.draw(PIECES[i], pose, buffers, light, overlay, -1);
        }
        if (gear == GolemGear.CREEPER) {
            this.draw(GolemModels.LAUNCHERS, pose, buffers, light, overlay, -1);
            // La corriente late por los cables
            float power = 0.75F + 0.25F * Mth.sin(ageInTicks * 0.16F);
            this.draw(GolemModels.REDSTONE, pose, buffers, light, overlay, -1, FastColor.ARGB32.colorFromFloat(1.0F, power, power, power));
        }
        if (gear == GolemGear.ENDER) this.draw(GolemModels.ENDER, pose, buffers, light, overlay, -1);
        // La ultima: es translucida y tiene que mezclarse con lo que tapa
        if (!forge) this.draw(GolemModels.ARMOR, pose, buffers, light, overlay, 0xFF000000 | gear.color);
    }

    private void draw(GolemModels model, PoseStack pose, MultiBufferSource buffers, int light, int overlay, int color) {
        this.draw(model, pose, buffers, light, overlay, color, -1);
    }

    /** @param glow tinte de lo que brilla */
    private void draw(GolemModels model, PoseStack pose, MultiBufferSource buffers, int light, int overlay, int color, int glow) {
        ModelPart[] rig = this.rigs[model.ordinal()];
        ModelPart[] original = ((PosableGolem) this.getParentModel()).mutantrework$bones();
        for (int i = 0; i < rig.length; i++) rig[i].copyFrom(original[i]);
        rig[0].render(pose, buffers.getBuffer(RenderType.entityTranslucent(GolemModels.TEXTURE)), light, overlay, color);
        if (model != GolemModels.ARMOR) {
            rig[0].render(pose, buffers.getBuffer(RenderType.eyes(GolemModels.GLOW)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, glow);
        }
    }

    /** El original solo dibuja un bloque, en la mano buena: aqui el de la otra. */
    private void heldIce(PoseStack pose, MultiBufferSource buffers, int light, MutantSnowGolem golem, ReworkedGolem state, float partialTick) {
        boolean left;
        float tick;
        if (state.mutantrework$action() == GolemAction.THROW_LEFT) {
            left = true;
            tick = state.mutantrework$actionTick() + partialTick;
        } else if (golem.isThrowing()) {
            left = !golem.isLeftHanded();
            tick = golem.getThrowingTick() + partialTick;
        } else {
            return;
        }
        if (tick >= 8.0F) return;
        float scale = Mth.clamp(tick / 7.0F, 0.05F, 0.8F);
        pose.pushPose();
        this.getParentModel().translateArm(left, pose);
        pose.translate(0.0F, 0.95F, 0.0F);
        pose.scale(-scale, -scale, scale);
        pose.translate(-0.5F, -0.5F, -0.5F);
        this.blocks.renderSingleBlock(Blocks.ICE.defaultBlockState(), pose, buffers, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
}
