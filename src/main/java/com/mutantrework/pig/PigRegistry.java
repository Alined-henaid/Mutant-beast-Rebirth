package com.mutantrework.pig;

import com.mutantrework.MutantRework;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

/** Efecto Presa herida, ballesta con arpon, baliza y armadura del cerdo. */
public final class PigRegistry {
    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, MutantRework.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MutantRework.MOD_ID);

    /** Recibe mas dano. La leche lo quita, como cualquier efecto. */
    public static final DeferredHolder<MobEffect, MobEffect> WOUND = EFFECTS.register("wound",
            () -> new MobEffect(MobEffectCategory.HARMFUL, 0xFF8A2A) {
            });
    public static final DeferredItem<HarpoonCrossbow> HARPOON_CROSSBOW = ITEMS.registerItem("harpoon_crossbow", HarpoonCrossbow::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant());

    public static final DeferredItem<BeaconItem> CALL_BEACON = ITEMS.registerItem("call_beacon", BeaconItem::new,
            new Item.Properties().stacksTo(16).rarity(Rarity.RARE));

    /** La sueltan los jinetes del End. Va en la ranura de armadura de animal del cerdo, que ya se guarda, se ve y cae al morir. */
    public static final DeferredItem<Item> PIG_ARMOR = ITEMS.registerItem("spider_pig_armor", properties -> new Item(properties) {
        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("item.mutantrework.spider_pig_armor.tip").withStyle(ChatFormatting.GRAY));
        }
    }, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant().attributes(ItemAttributeModifiers.builder()
            .add(Attributes.ARMOR, armor(12.0), EquipmentSlotGroup.BODY)
            .add(Attributes.ARMOR_TOUGHNESS, armor(3.0), EquipmentSlotGroup.BODY)
            .add(Attributes.KNOCKBACK_RESISTANCE, armor(0.3), EquipmentSlotGroup.BODY).build()));

    private static AttributeModifier armor(double amount) {
        return new AttributeModifier(MutantRework.id("spider_pig_armor"), amount, AttributeModifier.Operation.ADD_VALUE);
    }

    private PigRegistry() {
    }

    public static void register(IEventBus modBus) {
        EFFECTS.register(modBus);
        ITEMS.register(modBus);
    }
}
