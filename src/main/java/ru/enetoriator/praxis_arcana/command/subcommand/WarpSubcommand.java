package ru.enetoriator.praxis_arcana.command.subcommand;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import ru.enetoriator.praxis_arcana.warp.WarpManager;

import java.util.Collection;
import java.util.Locale;

public final class WarpSubcommand {

    private WarpSubcommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("warp")
                .then(Commands.literal("get")
                        .then(Commands.argument("target", EntityArgument.player())
                                .executes(ctx -> getWarp(ctx, EntityArgument.getPlayer(ctx, "target")))
                        )
                )
                .then(Commands.literal("add")
                        .then(Commands.argument("targets", EntityArgument.players())
                                .then(Commands.argument("amount", FloatArgumentType.floatArg(0.1f, 100.0f))
                                        .executes(ctx -> addWarp(
                                                ctx,
                                                EntityArgument.getPlayers(ctx, "targets"),
                                                FloatArgumentType.getFloat(ctx, "amount")
                                        ))
                                )
                        )
                )
                .then(Commands.literal("set")
                        .then(Commands.argument("targets", EntityArgument.players())
                                .then(Commands.argument("amount", FloatArgumentType.floatArg(0.0f, 100.0f))
                                        .executes(ctx -> setWarp(
                                                ctx,
                                                EntityArgument.getPlayers(ctx, "targets"),
                                                FloatArgumentType.getFloat(ctx, "amount")
                                        ))
                                )
                        )
                )
                .then(Commands.literal("clear")
                        .then(Commands.argument("targets", EntityArgument.players())
                                .executes(ctx -> setWarp(
                                        ctx,
                                        EntityArgument.getPlayers(ctx, "targets"),
                                        0.0f
                                ))
                        )
                );
    }

    private static int getWarp(CommandContext<CommandSourceStack> ctx, ServerPlayer target) {
        float warp = WarpManager.getWarp(target);
        ctx.getSource().sendSuccess(
                () -> Component.literal("Искажение игрока " + target.getName().getString() + ": "
                        + String.format(Locale.ROOT, "%.1f", warp)),
                false
        );
        return Math.round(warp);
    }

    private static int addWarp(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> targets, float amount) {
        for (ServerPlayer player : targets) {
            WarpManager.setWarp(player, WarpManager.getWarp(player) + amount);
        }
        ctx.getSource().sendSuccess(
                () -> Component.literal("Добавлено Искажение: +" + String.format(Locale.ROOT, "%.1f", amount)),
                true
        );
        return targets.size();
    }

    private static int setWarp(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> targets, float amount) {
        for (ServerPlayer player : targets) {
            WarpManager.setWarp(player, amount);
        }
        ctx.getSource().sendSuccess(
                () -> Component.literal("Установлено Искажение: " + String.format(Locale.ROOT, "%.1f", amount)),
                true
        );
        return targets.size();
    }
}