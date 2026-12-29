package com.mutantrework.client.vfx;

import com.mutantrework.client.creeper.OrbitShields;
import org.jetbrains.annotations.Nullable;
import com.mutantrework.client.zombie.ZombieGearModel;
import com.mutantrework.stage.Stage;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.zombie.Gear;
import net.minecraft.resources.ResourceLocation;

import com.mutantrework.client.creeper.CreeperModels;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Pieza de modelo que cae, rebota, humea y desaparece. */
final class PartEffect extends VfxEffect {
    /** Indices del campo size del paquete: 0-3 placas, 4 casco, 5 mochila, 6 bota, 7 engranaje, 8 tuerca. */
    private static final CreeperModels[] KINDS = {CreeperModels.LOOSE_PLATE, CreeperModels.LOOSE_PLATE, CreeperModels.LOOSE_SIDE, CreeperModels.LOOSE_SIDE,
            CreeperModels.LOOSE_HELMET, CreeperModels.LOOSE_PACK, CreeperModels.LOOSE_BOOT, CreeperModels.LOOSE_COG, CreeperModels.LOOSE_NUT};
    static final int COG = 7;
    static final int NUT = 8;
    private static final double GRAVITY = 0.05;
    private static final int SHRINK = 12;

    /** Altura del centro de cada pieza de armadura en su modelo, en pixeles. */
    private static final float[] GEAR_CENTER = {-18.0F, -6.0F, 13.0F, 23.0F, 0.0F};

    /** Nulo: es un escudo del creeper. */
    @Nullable
    private final ModelPart model;
    private final ResourceLocation texture;
    private final float center;
    private final boolean smokes;
    private final float spin;
    private final float yaw;
    private Vec3 pos;
    private Vec3 old;
    private Vec3 motion;
    private float turn;
    private float turnOld;
    private boolean resting;

    PartEffect(ClientLevel level, Vec3 pos, Vec3 motion, int kind, int duration) {
        super(level, duration);
        boolean end = kind >= Vfx.END_PART;
        if (end && kind < Vfx.SHIELD_PART) kind -= Vfx.END_PART;
        if (kind >= Vfx.SHIELD_PART) {
            this.model = null;
            this.texture = CreeperModels.TEXTURE;
            this.center = 0.0F;
        } else if (!end && kind >= Vfx.GEAR_PART) {
            int count = Gear.values().length;
            Gear gear = Gear.values()[(kind - Vfx.GEAR_PART) % count];
            this.model = Minecraft.getInstance().getEntityModels().bakeLayer(ZombieGearModel.layer(gear));
            int look = Mth.clamp((kind - Vfx.GEAR_PART) / count, 0, Gear.ROBOT);
            this.texture = ZombieGearModel.texture(look);
            ZombieGearModel.dress(this.model, look);
            this.center = GEAR_CENTER[gear.ordinal()] / 16.0F;
        } else {
            CreeperModels model = KINDS[Mth.clamp(kind, 0, KINDS.length - 1)];
            this.model = Minecraft.getInstance().getEntityModels().bakeLayer(model.layer);
            this.texture = CreeperModels.texture(end);
            this.center = 0.0F;
        }
        this.smokes = kind < COG;
        this.pos = this.old = pos;
        this.motion = motion;
        this.spin = 0.25F + level.random.nextFloat() * 0.25F;
        this.yaw = level.random.nextFloat() * Mth.TWO_PI;
    }

    @Override
    boolean tick() {
        this.old = this.pos;
        this.turnOld = this.turn;
        if (!this.resting) this.move();
        if (this.smokes && this.age % 5 == 0 && this.age < this.duration - 20) {
            VfxManager.smoke(this.pos, 0.0, 0.04, 0.0, 0x2A2A2C, 0.45F, 24);
        }
        return super.tick();
    }

    private void move() {
        this.motion = this.motion.scale(0.98).add(0.0, -GRAVITY, 0.0);
        Vec3 next = this.pos.add(this.motion);
        double ground = this.floor(next);
        if (next.y <= ground + 0.12 && this.motion.y < 0.0) {
            next = new Vec3(next.x, ground + 0.12, next.z);
            if (this.motion.y > -0.12) {
                this.resting = true;
                // Queda tumbada
                this.turn = Math.round(this.turn / Mth.PI) * Mth.PI + Mth.HALF_PI;
            } else {
                this.motion = new Vec3(this.motion.x * 0.55, -this.motion.y * 0.4, this.motion.z * 0.55);
                VfxManager.spark(next, 0.0, 0.12, 0.0, 0xFFB060, 0.1F, 8);
            }
        } else if (ground > next.y + 0.4) {
            // Pared
            this.motion = new Vec3(-this.motion.x * 0.4, this.motion.y, -this.motion.z * 0.4);
            next = this.pos;
        }
        if (!this.resting) this.turn += this.spin;
        this.pos = next;
    }

    /** Altura del suelo en esa columna, cerca de la pieza. */
    private double floor(Vec3 at) {
        BlockPos.MutableBlockPos cursor = BlockPos.containing(at).mutable();
        for (int i = 0; i < 2; i++) {
            VoxelShape shape = this.level.getBlockState(cursor).getCollisionShape(this.level, cursor);
            if (!shape.isEmpty()) return cursor.getY() + shape.max(Direction.Axis.Y);
            cursor.move(0, -1, 0);
        }
        return Double.NEGATIVE_INFINITY;
    }

    @Override
    void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float partialTick) {
        Vec3 at = this.old.lerp(this.pos, partialTick);
        PoseStack stack = new PoseStack();
        stack.last().pose().set(pose.pose());
        stack.last().normal().set(pose.normal());
        stack.translate(at.x - camera.x, at.y - camera.y, at.z - camera.z);
        stack.mulPose(Axis.YP.rotation(this.yaw));
        stack.mulPose(Axis.XP.rotation(Mth.lerp(partialTick, this.turnOld, this.turn)));
        float size = 1.2F * Mth.clamp((this.duration - this.age - partialTick) / SHRINK, 0.0F, 1.0F);
        stack.scale(-size, -size, size);
        stack.translate(0.0F, -this.center, 0.0F);
        int light = LevelRenderer.getLightColor(this.level, BlockPos.containing(at.x, at.y + 0.3, at.z));
        if (this.model == null) {
            stack.scale(1.0F, -1.0F, 1.0F);
            OrbitShields.draw(stack, buffers, light);
            return;
        }
        this.model.render(stack, buffers.getBuffer(RenderType.entityCutoutNoCull(this.texture)), light, OverlayTexture.NO_OVERLAY);
    }

    @Override
    AABB bounds() {
        return AABB.ofSize(this.pos, 2.0, 2.0, 2.0);
    }
}
