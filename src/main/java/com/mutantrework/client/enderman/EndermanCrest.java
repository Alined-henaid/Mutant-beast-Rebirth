package com.mutantrework.client.enderman;

import com.mutantrework.MutantRework;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Lo que le crece en la etapa End: cuernos, corona flotante, coraza y puas de obsidiana con cristal. */
final class EndermanCrest {
    private static final ResourceLocation TEXTURE = MutantRework.id("textures/entity/enderman_crest.png");
    private static final ResourceLocation GLOW = MutantRework.id("textures/entity/enderman_crest_glow.png");
    private static final int SIZE = 64;
    /** Mitad de arriba de la textura: obsidiana. Mitad de abajo: cristal. */
    private static final int CRYSTAL = 32;
    private static final int CROWN = 5;

    private final ModelPart head = head().bakeRoot();
    private final ModelPart chest = chest().bakeRoot();
    private final ModelPart arm = arm().bakeRoot();

    private static LayerDefinition bake(MeshDefinition mesh) {
        return LayerDefinition.create(mesh, SIZE, SIZE);
    }

    private static CubeListBuilder cube(int v, float x, float y, float z, float w, float h, float d, float grow) {
        return CubeListBuilder.create().texOffs(0, v).addBox(x, y, z, w, h, d, new CubeDeformation(grow));
    }

    private static LayerDefinition head() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        for (int i = 0; i < 2; i++) {
            float side = i == 0 ? -1.0F : 1.0F;
            // Tres tramos que salen, suben y se curvan hacia delante
            PartDefinition low = root.addOrReplaceChild("horn" + i, cube(0, -1.0F, -5.0F, -1.0F, 2, 5, 2, 0.45F),
                    PartPose.offsetAndRotation(3.6F * side, -3.6F, -3.0F, -0.35F, 0.0F, 0.95F * side));
            PartDefinition mid = low.addOrReplaceChild("mid", cube(0, -1.0F, -5.0F, -1.0F, 2, 5, 2, 0.1F),
                    PartPose.offsetAndRotation(0.0F, -4.8F, 0.0F, 0.15F, 0.0F, -0.7F * side));
            mid.addOrReplaceChild("tip", cube(CRYSTAL, -0.5F, -5.0F, -0.5F, 1, 5, 1, 0.2F),
                    PartPose.offsetAndRotation(0.0F, -4.8F, 0.0F, 0.55F, 0.0F, -0.35F * side));
        }
        root.addOrReplaceChild("brow", cube(0, -4.0F, -1.0F, -1.0F, 8, 2, 2, 0.3F), PartPose.offsetAndRotation(0.0F, -4.0F, -7.6F, 0.3F, 0.0F, 0.0F));
        for (int i = 0; i < CROWN; i++) {
            root.addOrReplaceChild("crown" + i, cube(CRYSTAL, -0.5F, -2.0F, -0.5F, 1, 4, 1, 0.3F), PartPose.ZERO);
        }
        return bake(mesh);
    }

    private static LayerDefinition chest() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("plate", cube(0, -4.5F, -14.5F, -3.6F, 9, 8, 1, 0.1F), PartPose.ZERO);
        root.addOrReplaceChild("core", cube(CRYSTAL, -1.5F, -1.5F, -0.5F, 3, 3, 1, 0.0F),
                PartPose.offsetAndRotation(0.0F, -10.5F, -4.0F, 0.0F, 0.0F, Mth.PI / 4.0F));
        for (int i = 0; i < 4; i++) {
            float size = 7.0F - i * 1.2F;
            root.addOrReplaceChild("spine" + i, cube(i % 2 == 0 ? CRYSTAL : 0, -0.5F, -size, -0.5F, 1, size, 1, 0.35F),
                    PartPose.offsetAndRotation(0.0F, -14.0F + i * 3.6F, 2.6F, -1.0F - i * 0.15F, 0.0F, 0.0F));
        }
        for (int i = 0; i < 2; i++) {
            float side = i == 0 ? -1.0F : 1.0F;
            PartDefinition pad = root.addOrReplaceChild("pad" + i, cube(0, -2.5F, -2.0F, -3.0F, 5, 3, 6, 0.2F),
                    PartPose.offsetAndRotation(5.6F * side, -15.2F, 0.0F, 0.0F, 0.0F, 0.3F * side));
            pad.addOrReplaceChild("spike0", cube(CRYSTAL, -0.5F, -5.0F, -0.5F, 1, 5, 1, 0.3F), PartPose.offsetAndRotation(1.2F * side, -1.6F, -1.4F, 0.25F, 0.0F, 0.5F * side));
            pad.addOrReplaceChild("spike1", cube(CRYSTAL, -0.5F, -3.5F, -0.5F, 1, 4, 1, 0.2F), PartPose.offsetAndRotation(1.4F * side, -1.6F, 1.4F, -0.35F, 0.0F, 0.7F * side));
        }
        return bake(mesh);
    }

    /** Pua del antebrazo. */
    private static LayerDefinition arm() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("guard", cube(0, -1.5F, 3.0F, 1.0F, 3, 8, 1, 0.25F), PartPose.ZERO)
                .addOrReplaceChild("blade", cube(CRYSTAL, -0.5F, -5.0F, -0.5F, 1, 5, 1, 0.2F), PartPose.offsetAndRotation(0.0F, 6.0F, 1.8F, -0.6F, 0.0F, 0.0F));
        return bake(mesh);
    }

    void render(EndermanRig rig, PoseStack pose, MultiBufferSource buffers, int light, int overlay, float age) {
        for (int i = 0; i < CROWN; i++) {
            // Giran despacio sobre la cabeza
            ModelPart shard = this.head.getChild("crown" + i);
            float turn = age * 0.035F + i * Mth.TWO_PI / CROWN;
            shard.setPos(6.0F * Mth.sin(turn), -10.5F + 0.7F * Mth.sin(age * 0.09F + i * 1.7F), -4.0F + 6.0F * Mth.cos(turn));
            shard.setRotation(0.25F * Mth.cos(turn), turn, -0.25F * Mth.sin(turn));
        }
        float pulse = 0.6F + 0.4F * Mth.sin(age * 0.12F);
        int shade = (int) (255.0F * pulse);
        int glow = 0xFF000000 | shade * 0x010101;
        pose.pushPose();
        rig.toHead(pose);
        draw(this.head, pose, buffers, light, overlay, glow);
        pose.popPose();
        pose.pushPose();
        rig.toChest(pose);
        draw(this.chest, pose, buffers, light, overlay, glow);
        for (EndermanRig.Arm arm : rig.arms) {
            if (!arm.arm.visible) continue;
            pose.pushPose();
            arm.arm.translateAndRotate(pose);
            arm.fore.translateAndRotate(pose);
            draw(this.arm, pose, buffers, light, overlay, glow);
            pose.popPose();
        }
        pose.popPose();
    }

    private static void draw(ModelPart part, PoseStack pose, MultiBufferSource buffers, int light, int overlay, int glow) {
        part.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light, overlay);
        part.render(pose, buffers.getBuffer(RenderType.eyes(GLOW)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, glow);
    }
}
