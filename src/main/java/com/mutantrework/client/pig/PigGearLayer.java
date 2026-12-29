package com.mutantrework.client.pig;

import com.mutantrework.pig.PigEvents;
import com.mutantrework.pig.ReworkedPig;
import com.mutantrework.pig.RiderRole;
import com.mojang.blaze3d.vertex.PoseStack;
import fuzs.mutantmonsters.client.model.SpiderPigModel;
import fuzs.mutantmonsters.world.entity.mutant.SpiderPig;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;

/** Armadura, correas y silla del cerdo cazador, y del domado al que se la ponen. Se estropea con la vida. */
public final class PigGearLayer extends RenderLayer<SpiderPig, SpiderPigModel> {
    private final ModelPart base;
    /** En el mismo orden que {@link PosablePig#mutantrework$bones()}. */
    private final ModelPart[] bones;
    private final ModelPart eyes;

    public PigGearLayer(RenderLayerParent<SpiderPig, SpiderPigModel> parent, EntityModelSet models) {
        super(parent);
        this.base = models.bakeLayer(PigModels.ARMOR.layer).getChild("base");
        ModelPart body2 = this.base.getChild("body2");
        ModelPart body1 = body2.getChild("body1");
        ModelPart head = body1.getChild("head");
        this.bones = new ModelPart[]{this.base, body2, body1, head, head.getChild("inner_head"), body2.getChild("butt")};
        this.eyes = this.bones[4].getChild("eyes");
    }

    /** Entera y quieta, para el objeto. */
    public static ModelPart forItem(EntityModelSet models) {
        ModelPart base = models.bakeLayer(PigModels.ARMOR.layer).getChild("base");
        ModelPart body2 = base.getChild("body2");
        for (String part : new String[]{"cracks", "loose0", "loose1"}) body2.getChild(part).visible = false;
        body2.getChild("body1").getChild("head").getChild("inner_head").getChild("eyes").visible = false;
        return base;
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, SpiderPig pig, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        ReworkedPig state = ReworkedPig.of(pig);
        boolean armored = PigEvents.isArmored(pig);
        if (!armored && state.mutantrework$role() == RiderRole.NONE || pig.isInvisible()) return;
        ModelPart[] original = ((PosablePig) this.getParentModel()).mutantrework$bones();
        for (int i = 0; i < this.bones.length; i++) this.bones[i].copyFrom(original[i]);
        boolean weak = !armored && state.mutantrework$has(ReworkedPig.WEAK);
        float life = pig.getHealth() / pig.getMaxHealth();
        ModelPart body2 = this.bones[1];
        // Con el jinete se fueron la silla y las cinchas
        body2.skipDraw = weak || armored && !pig.isSaddled();
        boolean steel = armored || state.mutantrework$has(ReworkedPig.STEEL);
        body2.getChild("steel").visible = steel && !weak;
        this.bones[4].getChild("steel").visible = steel;
        body2.getChild("cracks").visible = !weak && life < 0.5F;
        for (int i = 0; i < 2; i++) {
            ModelPart loose = body2.getChild("loose" + i);
            loose.visible = !weak && life <= 0.15F;
            loose.xRot = Mth.sin(ageInTicks * 0.2F + i) * 0.25F + limbSwingAmount * 0.6F;
        }
        this.eyes.visible = !weak && !pig.isTame();
        int overlay = OverlayTexture.pack(OverlayTexture.u(0.0F), OverlayTexture.v(pig.hurtTime > 0 || pig.deathTime > 0));
        this.base.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(PigModels.TEXTURE)), light, overlay);
        if (this.eyes.visible) this.base.render(pose, buffers.getBuffer(RenderType.eyes(PigModels.GLOW)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
    }
}
