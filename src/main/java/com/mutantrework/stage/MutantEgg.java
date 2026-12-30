package com.mutantrework.stage;

import com.mutantrework.MutantRework;
import com.mutantrework.ReworkConfig;
import com.mutantrework.entity.Rift;
import com.mutantrework.golem.GolemItems;
import com.mutantrework.pig.PigRegistry;
import fuzs.mutantmonsters.MutantMonsters;
import fuzs.mutantmonsters.init.ModEntityTypes;
import fuzs.mutantmonsters.init.ModItems;
import fuzs.mutantmonsters.world.entity.mutant.SpiderPig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * Huevo de un mutante en una etapa concreta, o de un cerdo arana ya domesticado.
 * No extiende SpawnEggItem: ese se apunta como el huevo de su especie y taparia los del original.
 */
public final class MutantEgg extends Item {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MutantRework.MOD_ID);
    public static final List<DeferredItem<MutantEgg>> ALL = new ArrayList<>();

    /** Nula en el cerdo domesticado. */
    @Nullable
    private final Stage stage;
    private final Supplier<? extends EntityType<?>> type;
    private final int shell;
    private final int spots;

    static {
        for (Stage stage : Stage.values()) {
            egg("mutant_zombie", stage, () -> ModEntityTypes.MUTANT_ZOMBIE_ENTITY_TYPE.value(), 0x5C8C4A, 0x8B5A2B, 0x3A3D45, 0x8A3CFF);
        }
        for (Stage stage : Stage.values()) {
            egg("mutant_skeleton", stage, () -> ModEntityTypes.MUTANT_SKELETON_ENTITY_TYPE.value(), 0xC1C1C1, 0x6B6B6B, 0x39D7E8, 0x25272E);
        }
        for (Stage stage : Stage.values()) {
            egg("mutant_creeper", stage, () -> ModEntityTypes.MUTANT_CREEPER_ENTITY_TYPE.value(), 0x3FA63A, 0x1C1C1C, 0xFF2A1A, 0x8A3CFF);
        }
        for (Stage stage : Stage.values()) {
            egg("mutant_enderman", stage, () -> ModEntityTypes.MUTANT_ENDERMAN_ENTITY_TYPE.value(), 0x161616, 0x5A5A5A, 0xC45CFF, 0xFFFFFF);
        }
        ALL.add(ITEMS.register("tamed_spider_pig_egg", () -> new MutantEgg(null,
                () -> ModEntityTypes.SPIDER_PIG_ENTITY_TYPE.value(), 0xE79A9A, 0x7A4A22)));
    }

    private MutantEgg(@Nullable Stage stage, Supplier<? extends EntityType<?>> type, int shell, int spots) {
        super(new Properties());
        this.stage = stage;
        this.type = type;
        this.shell = 0xFF000000 | shell;
        this.spots = 0xFF000000 | spots;
    }

    private static void egg(String name, Stage stage, Supplier<? extends EntityType<?>> type, int shell, int... spots) {
        ALL.add(ITEMS.register(name + "_" + stage.name().toLowerCase(Locale.ROOT) + "_egg",
                () -> new MutantEgg(stage, type, shell, spots[stage.ordinal()])));
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (!event.getTabKey().location().getNamespace().equals(MutantMonsters.MOD_ID)) return;
            List<DeferredItem<? extends Item>> items = new ArrayList<>(ALL);
            Collections.addAll(items, GolemItems.ZOMBIE_AXE, PigRegistry.HARPOON_CROSSBOW, GolemItems.MECHANIZED_EGG, PigRegistry.PIG_ARMOR, PigRegistry.CALL_BEACON);
            // Detras de los huevos del original, que van antes de las pociones
            ItemStack last = new ItemStack(ModItems.SPIDER_PIG_SPAWN_EGG_ITEM.value());
            if (!event.getParentEntries().contains(last)) {
                items.forEach(event::accept);
                return;
            }
            for (DeferredItem<? extends Item> item : items) {
                ItemStack stack = item.toStack();
                event.insertAfter(last, stack, CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
                last = stack;
            }
        });
    }

    public int color(int layer) {
        return layer == 0 ? this.shell : this.spots;
    }

    /** El Enderman del Nether llega como en la naturaleza: dentro de un agujero negro. */
    private boolean opensRift() {
        return this.stage == Stage.NETHER && this.type.get() == ModEntityTypes.MUTANT_ENDERMAN_ENTITY_TYPE.value()
                && ReworkConfig.ENDERMAN_REWORK.get() && ReworkConfig.ENDERMAN_RIFT.get();
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        ItemStack stack = context.getItemInHand();
        BlockPos clicked = context.getClickedPos();
        Direction face = context.getClickedFace();
        BlockPos pos = level.getBlockState(clicked).getCollisionShape(level, clicked).isEmpty() ? clicked : clicked.relative(face);
        Player player = context.getPlayer();
        Entity entity = this.opensRift() ? new Rift(level, Vec3.atBottomCenterOf(pos), this.stage) : this.type.get().create(level, null, pos, MobSpawnType.SPAWN_EGG, true, !clicked.equals(pos) && face == Direction.UP);
        if (entity == null) return InteractionResult.PASS;
        if (this.stage != null && !(entity instanceof Rift)) entity.getPersistentData().putInt(Staged.TAG, this.stage.ordinal());
        if (stack.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME)) entity.setCustomName(stack.getHoverName());
        level.addFreshEntityWithPassengers(entity);
        if (entity instanceof SpiderPig pig && player != null) {
            pig.tame(player);
            pig.equipSaddle(new ItemStack(Items.SADDLE), SoundSource.NEUTRAL);
        }
        if (entity instanceof Mob mob) mob.playAmbientSound();
        stack.consume(1, player);
        level.gameEvent(player, GameEvent.ENTITY_PLACE, pos);
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        if (this.stage != null) {
            lines.add(Component.translatable("mutantrework.stage.tip", this.stage.ordinal() + 1).withStyle(net.minecraft.ChatFormatting.GRAY));
        }
    }
}
