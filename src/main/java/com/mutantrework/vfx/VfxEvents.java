package com.mutantrework.vfx;

import com.mutantrework.stage.Stage;
import com.mutantrework.MutantRework;
import com.mutantrework.creeper.ReworkedCreeper;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import fuzs.mutantmonsters.world.entity.mutant.MutantCreeper;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

import java.util.Locale;

@EventBusSubscriber(modid = MutantRework.MOD_ID)
public final class VfxEvents {
    private VfxEvents() {
    }

    @SubscribeEvent
    static void onExplosion(ExplosionEvent.Detonate event) {
        if (event.getLevel() instanceof ServerLevel level
                && event.getExplosion().getDirectSourceEntity() instanceof MutantCreeper creeper
                && (ReworkedCreeper.of(creeper).mutantrework$phase() == 0 || Stage.isStart(creeper) && creeper.isAlive())) {
            Vfx.send(level, VfxType.BLAST, event.getExplosion().center(), event.getExplosion().radius(),
                    creeper.isCharged() ? Vfx.CREEPER_CHARGED : Vfx.CREEPER, 12);
        }
    }

    /** /mutantrework vfx tipo [tamano]: muestra un efecto donde se ejecuta. Para probar sin pelear. */
    @SubscribeEvent
    static void onCommands(RegisterCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> vfx = Commands.literal("vfx");
        for (VfxType type : VfxType.values()) {
            vfx.then(Commands.literal(type.name().toLowerCase(Locale.ROOT))
                    .executes(context -> show(context.getSource(), type, 4.0F))
                    .then(Commands.argument("size", FloatArgumentType.floatArg(0.5F, 12.0F))
                            .executes(context -> show(context.getSource(), type,
                                    FloatArgumentType.getFloat(context, "size")))));
        }
        event.getDispatcher().register(Commands.literal(MutantRework.MOD_ID)
                .requires(source -> source.hasPermission(2)).then(vfx));
    }

    private static int show(CommandSourceStack source, VfxType type, float size) {
        Vec3 look = Vec3.directionFromRotation(0.0F, source.getRotation().y);
        Vec3 dir = switch (type) {
            case SHOCKWAVE, SLASH, MUZZLE, PIERCE, PLATE_HIT, CONE, CLASH, SCORCH,
                 PORTAL, RETURN_PORTAL, LAVA_SPLASH, SHIELD_CRACK, RIPPLE, CRYSTAL -> look;
            case VOID_CRACK -> new Vec3(0.0, 1.0, 0.0);
            case KINESIS_BEAM -> look.scale(size * 4.0);
            case LINE, ARC -> look.scale(size * 2.0);
            case PART -> look.scale(0.25).add(0.0, 0.4, 0.0);
            case SONIC -> look.scale(size * 4.0);
            case FIRE_CRACK -> look.scale(size * 2.5);
            default -> Vec3.ZERO;
        };
        int color = switch (type) {
            case WARNING, WARNING_LANE -> Vfx.DANGER;
            case FIRE_CRACK, SLASH, FORGE -> Vfx.LAVA;
            case MUZZLE, CLOAK, STUN -> Vfx.HUNTER;
            case SONIC -> Vfx.SCULK;
            case BURROW -> Vfx.DUST;
            case SPLAT -> Vfx.SLIME;
            case MARK, CIRCUIT, CROSSHAIR, LINE, SHELL, PLATE_HIT, PIERCE, ARC, SHATTER, CLASH, NOVA -> Vfx.REDSTONE;
            case PORTAL, RETURN_PORTAL, LAVA_SPLASH, VOID_CRACK, PIXELS, CUT, SHIELD_CRACK, RIPPLE, KINESIS_CHARGE, KINESIS_BEAM,
                 KINESIS_FREE, ROAR_WAVE, TUNNEL, RIFT_CLOSE, FORCE, CRYSTAL -> Vfx.ENDERMAN;
            default -> Vfx.CREEPER;
        };
        if (type == VfxType.FIRE_CRACK) size = 1.4F;
        Vfx.send(source.getLevel(), type, source.getPosition(), dir, size, color, 40, source.getEntity());
        return 1;
    }
}
