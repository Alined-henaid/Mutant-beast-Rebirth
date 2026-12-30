package com.mutantrework.pig;

import com.mutantrework.entity.CallBeacon;
import com.mutantrework.entity.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** La baliza de los cazadores, para ponerla a mano. */
public final class BeaconItem extends Item {
    public BeaconItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos clicked = context.getClickedPos();
        BlockPos pos = level.getBlockState(clicked).getCollisionShape(level, clicked).isEmpty() ? clicked : clicked.relative(context.getClickedFace());
        Vec3 spot = context.getClickedFace() == Direction.UP ? context.getClickLocation() : Vec3.atBottomCenterOf(pos);
        if (!level.noCollision(ModEntities.CALL_BEACON.get().getDimensions().makeBoundingBox(spot).deflate(1.0E-3))) return InteractionResult.FAIL;
        if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
        CallBeacon beacon = new CallBeacon(server, spot);
        server.addFreshEntity(beacon);
        beacon.playSound(SoundEvents.ANVIL_PLACE, 0.6F, 1.5F);
        server.gameEvent(context.getPlayer(), GameEvent.ENTITY_PLACE, spot);
        context.getItemInHand().consume(1, context.getPlayer());
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.mutantrework.call_beacon.tip").withStyle(ChatFormatting.GRAY));
    }
}
