package com.mutantrework.pig;

import com.mutantrework.ReworkConfig;
import com.mutantrework.entity.HookShot;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Botin del esqueleto mutante. Jala mobs y es lo unico que separa a un jinete de su cerdo. */
public class HarpoonCrossbow extends Item {
    public HarpoonCrossbow(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        // El forcejeo exige tenerla en la mano principal
        if (hand != InteractionHand.MAIN_HAND) return InteractionResultHolder.pass(stack);
        player.getCooldowns().addCooldown(this, ReworkConfig.HARPOON_COOLDOWN.get());
        if (level instanceof ServerLevel server) {
            Vec3 look = player.getLookAngle();
            Vec3 from = player.getEyePosition().add(look.scale(0.6)).subtract(0.0, 0.15, 0.0);
            server.addFreshEntity(new HookShot(player, from, look.scale(2.2)));
            Vfx.send(server, VfxType.PIERCE, from.add(look.scale(0.5)), look, 0.35F, 0xF2F4F6, 8, null);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.CROSSBOW_SHOOT, SoundSource.PLAYERS, 1.2F, 0.7F);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.mutantrework.harpoon_crossbow.tip").withStyle(ChatFormatting.GRAY));
    }
}
