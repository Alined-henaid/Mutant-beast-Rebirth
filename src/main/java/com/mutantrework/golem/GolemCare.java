package com.mutantrework.golem;

import com.mutantrework.MutantRework;
import com.mutantrework.ReworkConfig;
import com.mutantrework.pig.PigRegistry;
import com.mutantrework.vfx.Vfx;
import com.mutantrework.vfx.VfxType;
import fuzs.mutantmonsters.init.ModItems;
import fuzs.mutantmonsters.init.ModRegistry;
import fuzs.mutantmonsters.world.entity.mutant.MutantSnowGolem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Lo que hace un jugador con el golem de nieve: ordenes, inventario, equipo, mejoras y reanimarlo. */
public final class GolemCare {
    private GolemCare() {
    }

    /** Aviso corto al dueno, encima de la barra. */
    static void tell(MutantSnowGolem mob, String key, Object... args) {
        if (mob.getOwner() != null) say(mob.getOwner(), key, args);
    }

    private static void say(Player player, String key, Object... args) {
        player.displayClientMessage(Component.translatable("mutantrework.golem." + key, args), true);
    }

    // --- Morir ---

    /** @return si en vez de morir queda derribado */
    public static boolean fall(MutantSnowGolem mob, DamageSource source) {
        GolemBrain brain = ReworkedGolem.of(mob).mutantrework$brain();
        if (!ReworkedGolem.enabled() || mob.level().isClientSide() || !ReworkConfig.GOLEM_DOWNED.get() && !brain.revivesAlone()
                || brain.isDying() || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        if (!ReworkedGolem.isDowned(mob)) brain.fall();
        return true;
    }

    public static boolean isChemicalX(ItemStack stack) {
        return stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(ModRegistry.CHEMICAL_X_POTION);
    }

    // --- Clic derecho ---

    /** Corre en ambos lados. PASS deja que actue el objeto. */
    public static InteractionResult interact(MutantSnowGolem mob, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        ReworkedGolem state = ReworkedGolem.of(mob);
        if (ReworkedGolem.isDowned(mob)) return revive(mob, state, player, hand, stack);
        boolean owned = mob.getOwnerId().isPresent();
        if (stack.isEmpty()) {
            if (hand != InteractionHand.MAIN_HAND || !ReworkConfig.GOLEM_ORDERS.get() && !ReworkConfig.GOLEM_INVENTORY.get() && owned) return InteractionResult.PASS;
            if (owned && !isOwner(mob, player)) return InteractionResult.PASS;
            // Agachado sigue siendo el atajo para que se quede quieto
            if (owned && ReworkConfig.GOLEM_INVENTORY.get() && !(player.isShiftKeyDown() && ReworkConfig.GOLEM_ORDERS.get())) {
                GolemMenu.open(mob, player);
            } else if (!mob.level().isClientSide()) {
                order(mob, state, player, owned);
            }
            return InteractionResult.sidedSuccess(mob.level().isClientSide());
        }
        // Sin dueno, cualquiera puede armarlo; subirlo de nivel es cosa de su dueno
        if (owned && !isOwner(mob, player)) return InteractionResult.PASS;
        return feed(mob, state, player, stack, owned);
    }

    static boolean isOwner(MutantSnowGolem mob, Player player) {
        return mob.getOwnerId().filter(player.getUUID()::equals).isPresent();
    }

    private static void order(MutantSnowGolem mob, ReworkedGolem state, Player player, boolean owned) {
        GolemBrain brain = state.mutantrework$brain();
        if (!owned) {
            mob.setOwnerId(player.getUUID());
            brain.order(GolemOrder.FOLLOW);
            say(player, "claimed");
            return;
        }
        GolemOrder old = state.mutantrework$order();
        GolemOrder next = old == GolemOrder.STAY ? GolemOrder.FOLLOW : player.isShiftKeyDown() ? GolemOrder.STAY
                : old == GolemOrder.FOLLOW ? GolemOrder.WANDER : GolemOrder.FOLLOW;
        order(mob, player, next);
    }

    static void order(MutantSnowGolem mob, Player player, GolemOrder next) {
        ReworkedGolem state = ReworkedGolem.of(mob);
        state.mutantrework$brain().order(next);
        mob.playSound(SoundEvents.SNOW_HIT, 1.0F, next == GolemOrder.FOLLOW ? 1.2F : 0.8F);
        say(player, switch (next) {
            case FOLLOW -> "follow";
            case WANDER -> "wander";
            case STAY -> "stay";
        }, state.mutantrework$level(), state.mutantrework$brain().progress());
    }

    private static InteractionResult revive(MutantSnowGolem mob, ReworkedGolem state, Player player, InteractionHand hand, ItemStack stack) {
        boolean ice = stack.is(Items.ICE) || stack.is(Items.PACKED_ICE) || stack.is(Items.BLUE_ICE);
        // La arrojadiza sigue su curso y le llega al romperse
        boolean potion = stack.is(Items.POTION) && isChemicalX(stack);
        int shift = ice ? 14 : 15;
        if (!ice && !potion || state.mutantrework$bits(shift, 1) == 1) return InteractionResult.PASS;
        if (!mob.level().isClientSide()) {
            if (ice) stack.consume(1, player);
            else player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Items.GLASS_BOTTLE)));
            mob.playSound(ice ? SoundEvents.GLASS_PLACE : SoundEvents.BREWING_STAND_BREW, 1.2F, 1.0F);
            cure(mob, shift);
            if (ReworkedGolem.isDowned(mob)) say(player, ice ? "needs_potion" : "needs_ice");
        }
        return InteractionResult.sidedSuccess(mob.level().isClientSide());
    }

    static void cure(MutantSnowGolem mob, int shift) {
        if (mob.level() instanceof ServerLevel level) {
            Vfx.send(level, VfxType.ICE_SHATTER, mob.position().add(0.0, 1.0, 0.0), 1.2F, shift == 14 ? Vfx.ICE : Vfx.VOID, 12);
        }
        ReworkedGolem.of(mob).mutantrework$brain().give(shift);
    }

    // --- Equipo y mejoras ---

    /** Pieza del esqueleto que es el objeto, o -1. */
    static int piece(ItemStack stack) {
        return pieces().indexOf(stack.getItem());
    }

    static List<Item> pieces() {
        return List.of(ModItems.MUTANT_SKELETON_SKULL_ITEM.value(), ModItems.MUTANT_SKELETON_CHESTPLATE_ITEM.value(),
                ModItems.MUTANT_SKELETON_LEGGINGS_ITEM.value(), ModItems.MUTANT_SKELETON_BOOTS_ITEM.value(), PigRegistry.HARPOON_CROSSBOW.get());
    }

    /** Lo que cabe en el hueco del arma. */
    static boolean isWeapon(ItemStack stack) {
        return gear(stack) != GolemGear.NONE || piece(stack) == GolemBrain.BOW_SLOT;
    }

    static ItemStack item(GolemGear gear) {
        return switch (gear) {
            case AXE -> new ItemStack(GolemItems.ZOMBIE_AXE.get());
            case CREEPER -> new ItemStack(GolemItems.MECHANIZED_EGG.get());
            case ENDER -> new ItemStack(ModItems.ENDERSOUL_HAND_ITEM.value());
            default -> ItemStack.EMPTY;
        };
    }

    static GolemGear gear(ItemStack stack) {
        if (stack.is(GolemItems.ZOMBIE_AXE.get())) return GolemGear.AXE;
        if (stack.is(GolemItems.MECHANIZED_EGG.get())) return GolemGear.CREEPER;
        if (stack.is(ModItems.ENDERSOUL_HAND_ITEM.value())) return GolemGear.ENDER;
        return GolemGear.NONE;
    }

    /** Cuartos de nivel que da como material. */
    private static int quarters(ItemStack stack) {
        if (stack.is(ModItems.HULK_HAMMER_ITEM.value()) || stack.is(ModItems.CREEPER_SHARD_ITEM.value())) return 4;
        for (Item bone : new Item[]{ModItems.MUTANT_SKELETON_ARMS_ITEM.value(), ModItems.MUTANT_SKELETON_LIMB_ITEM.value(),
                ModItems.MUTANT_SKELETON_PELVIS_ITEM.value(), ModItems.MUTANT_SKELETON_RIB_ITEM.value(),
                ModItems.MUTANT_SKELETON_RIB_CAGE_ITEM.value(), ModItems.MUTANT_SKELETON_SHOULDER_PAD_ITEM.value()}) {
            if (stack.is(bone)) return 1;
        }
        return 0;
    }

    private static InteractionResult feed(MutantSnowGolem mob, ReworkedGolem state, Player player, ItemStack stack, boolean owned) {
        boolean client = mob.level().isClientSide();
        int piece = piece(stack);
        GolemGear gear = gear(stack);
        int quarters = quarters(stack);
        if (piece < 0 && gear == GolemGear.NONE && quarters == 0) return InteractionResult.PASS;
        if (ReworkConfig.GOLEM_GEAR.get()) {
            if (piece >= 0 && (state.mutantrework$pieces() & 1 << piece) == 0) {
                if (!client) wear(mob, state, player, piece, stack);
                return InteractionResult.sidedSuccess(client);
            }
            if (gear != GolemGear.NONE && gear != state.mutantrework$gear()) {
                if (!client) equip(mob, state, player, stack.consumeAndReturn(1, player));
                return InteractionResult.sidedSuccess(client);
            }
        }
        // Repetido o material: sube de nivel
        if (!owned) return InteractionResult.PASS;
        if (quarters == 0) quarters = 4;
        if (!ReworkConfig.GOLEM_LEVELS.get()) return InteractionResult.PASS;
        if (state.mutantrework$level() >= ReworkedGolem.MAX_LEVEL) {
            if (!client) say(player, "max_level");
            // Sin esto se usaria el objeto que lleva en la mano
            return InteractionResult.sidedSuccess(client);
        }
        if (!client) {
            stack.consume(1, player);
            GolemBrain brain = state.mutantrework$brain();
            int before = state.mutantrework$level();
            brain.addXp(Math.ceilDiv(brain.needed() * quarters, 4));
            mob.playSound(SoundEvents.GENERIC_EAT, 1.0F, 0.7F);
            if (state.mutantrework$level() == before) say(player, "progress", before, brain.xp() * 100 / brain.needed());
        }
        return InteractionResult.sidedSuccess(client);
    }

    private static void wear(MutantSnowGolem mob, ReworkedGolem state, Player player, int piece, ItemStack stack) {
        GolemBrain brain = state.mutantrework$brain();
        // Un equipo a la vez: la otra arma vuelve con el jugador
        if (state.mutantrework$gear() != GolemGear.NONE) {
            giveBack(mob, player, brain.items.set(GolemBrain.GEAR_SLOT, ItemStack.EMPTY));
            dress(mob, state, GolemGear.NONE);
        }
        brain.items.set(piece, stack.consumeAndReturn(1, player));
        state.mutantrework$setBits(3, 5, state.mutantrework$pieces() | 1 << piece);
        mob.playSound(SoundEvents.ARMOR_EQUIP_TURTLE.value(), 1.4F, 0.8F);
        if (state.mutantrework$pieces() == ReworkedGolem.ALL_PIECES) {
            dress(mob, state, GolemGear.SKELETON);
            say(player, "equipped");
        } else {
            say(player, "piece", Integer.bitCount(state.mutantrework$pieces()), 5);
        }
    }

    private static void equip(MutantSnowGolem mob, ReworkedGolem state, Player player, ItemStack stack) {
        GolemBrain brain = state.mutantrework$brain();
        giveBack(mob, player, brain.weapon());
        brain.setWeapon(stack, spare -> giveBack(mob, player, spare));
        say(player, "equipped");
    }

    static void dress(MutantSnowGolem mob, ReworkedGolem state, GolemGear gear) {
        state.mutantrework$setBits(0, 3, gear.ordinal());
        state.mutantrework$setAction(GolemAction.NONE);
        state.mutantrework$brain().refresh();
        mob.playSound(SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 1.5F, 0.8F);
        if (mob.level() instanceof ServerLevel level) {
            Vfx.send(level, VfxType.SPIRAL, mob.position(), Vec3.ZERO, 1.6F, Vfx.ICE, 30, mob);
            Vfx.send(level, VfxType.ICE_SHATTER, mob.getBoundingBox().getCenter(), 1.8F, gear.color, 14);
        }
    }

    static void giveBack(MutantSnowGolem mob, Player player, ItemStack stack) {
        if (stack.isEmpty()) return;
        MutantRework.LOGGER.debug("El golem {} devuelve {}", mob.getId(), stack);
        if (!player.getInventory().add(stack)) player.drop(stack, false);
    }
}
