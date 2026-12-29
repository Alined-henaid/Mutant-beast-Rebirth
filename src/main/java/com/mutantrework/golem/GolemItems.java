package com.mutantrework.golem;

import com.mutantrework.MutantRework;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

/** Hacha del zombie, huevo mecanizado, inventario y el efecto que resta armadura. */
public final class GolemItems {
    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, MutantRework.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MutantRework.MOD_ID);

    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, MutantRework.MOD_ID);
    public static final DeferredHolder<MenuType<?>, MenuType<GolemMenu>> MENU = MENUS.register("snow_golem", () -> IMenuTypeExtension.create(GolemMenu::new));

    /** Dos puntos de armadura menos por nivel. */
    public static final DeferredHolder<MobEffect, MobEffect> BRITTLE = EFFECTS.register("brittle",
            () -> new MobEffect(MobEffectCategory.HARMFUL, 0x9FE6FF) {
            }.addAttributeModifier(Attributes.ARMOR, MutantRework.id("brittle"), -2.0, AttributeModifier.Operation.ADD_VALUE));
    public static final DeferredItem<ZombieAxe> ZOMBIE_AXE = ITEMS.registerItem("zombie_axe", ZombieAxe::new,
            new Item.Properties().rarity(Rarity.EPIC).fireResistant().durability(1561)
                    .attributes(AxeItem.createAttributes(Tiers.NETHERITE, 8.0F, -3.2F)));
    public static final DeferredItem<Item> MECHANIZED_EGG = ITEMS.registerItem("mechanized_egg", properties -> new Item(properties) {
        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("item.mutantrework.mechanized_egg.tip").withStyle(ChatFormatting.GRAY));
        }
    }, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());

    private GolemItems() {
    }

    public static void register(IEventBus modBus) {
        EFFECTS.register(modBus);
        ITEMS.register(modBus);
        MENUS.register(modBus);
    }
}
