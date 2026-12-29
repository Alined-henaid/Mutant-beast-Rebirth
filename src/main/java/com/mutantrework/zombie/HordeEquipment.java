package com.mutantrework.zombie;

import net.minecraft.world.entity.SpawnGroupData;
import org.jetbrains.annotations.Nullable;
import com.mutantrework.ReworkConfig;
import com.mutantrework.stage.Stage;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

/** Armadura y arma al azar de los zombies invocados. Siempre llevan un arma y al menos una pieza. */
public final class HordeEquipment {
    /** Marca de los zombies invocados, para contarlos. */
    public static final String TAG = "mutantrework_horde";

    private static final EquipmentSlot[] SLOTS =
            {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    /** Por material: cuero, malla, oro, hierro y diamante. */
    private static final Item[][] ARMOR = {
            {Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS},
            {Items.CHAINMAIL_HELMET, Items.CHAINMAIL_CHESTPLATE, Items.CHAINMAIL_LEGGINGS, Items.CHAINMAIL_BOOTS},
            {Items.GOLDEN_HELMET, Items.GOLDEN_CHESTPLATE, Items.GOLDEN_LEGGINGS, Items.GOLDEN_BOOTS},
            {Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS},
            {Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS}};
    private static final List<Item> WEAPONS = List.of(
            Items.WOODEN_SWORD, Items.WOODEN_AXE, Items.STONE_SWORD, Items.STONE_SWORD, Items.STONE_AXE,
            Items.STONE_PICKAXE, Items.GOLDEN_SWORD, Items.GOLDEN_AXE, Items.IRON_SHOVEL, Items.IRON_SWORD,
            Items.IRON_AXE);
    /** Ultima etapa. */
    private static final List<Item> STRONG_WEAPONS = List.of(
            Items.IRON_SWORD, Items.IRON_AXE, Items.IRON_SWORD, Items.DIAMOND_SWORD, Items.DIAMOND_AXE, Items.DIAMOND_PICKAXE);
    private static final float DROP_CHANCE = 0.02F;

    private HordeEquipment() {
    }

    public static EntityType<? extends Zombie> randomType(RandomSource random) {
        return switch (random.nextInt(10)) {
            case 0, 1, 2, 3 -> EntityType.ZOMBIE;
            case 4, 5 -> EntityType.HUSK;
            case 6, 7 -> EntityType.DROWNED;
            default -> EntityType.ZOMBIE_VILLAGER;
        };
    }

    /** Datos de aparicion que descartan a los bebes y sus gallinas. Nulo: como decida el juego. */
    @Nullable
    public static SpawnGroupData adults() {
        return ReworkConfig.ZOMBIE_NO_BABIES.get() ? new Zombie.ZombieGroupData(false, false) : null;
    }

    public static void equip(Zombie zombie, Stage stage) {
        if (ReworkConfig.ZOMBIE_NO_BABIES.get()) zombie.setBaby(false);
        RandomSource random = zombie.getRandom();
        boolean strong = stage == Stage.END;
        // De dia todos llevan casco: si no, arderian nada mas salir
        int sure = zombie.level().isDay() ? 0 : random.nextInt(SLOTS.length);
        for (int i = 0; i < SLOTS.length; i++) {
            boolean wears = i == sure || random.nextFloat() < (strong ? 0.85F : 0.55F);
            set(zombie, SLOTS[i], wears ? new ItemStack(ARMOR[material(random, strong)][i]) : ItemStack.EMPTY);
        }
        Item weapon = zombie.getType() == EntityType.DROWNED && random.nextInt(4) == 0 ? Items.TRIDENT
                : strong ? STRONG_WEAPONS.get(random.nextInt(STRONG_WEAPONS.size())) : WEAPONS.get(random.nextInt(WEAPONS.size()));
        set(zombie, EquipmentSlot.MAINHAND, new ItemStack(weapon));
        zombie.addTag(TAG);
    }

    /** Hierro en 1 de cada 10 piezas. En la ultima etapa, diamante en 3 de cada 4 y el resto de hierro. */
    private static int material(RandomSource random, boolean strong) {
        if (strong) return random.nextInt(4) == 0 ? 3 : 4;
        int roll = random.nextInt(10);
        return roll < 4 ? 0 : roll < 7 ? 1 : roll < 9 ? 2 : 3;
    }

    private static void set(Zombie zombie, EquipmentSlot slot, ItemStack stack) {
        zombie.setItemSlot(slot, stack);
        zombie.setDropChance(slot, DROP_CHANCE);
    }
}
