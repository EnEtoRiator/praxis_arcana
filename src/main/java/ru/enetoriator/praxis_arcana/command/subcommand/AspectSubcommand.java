package ru.enetoriator.praxis_arcana.command.subcommand;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import ru.enetoriator.praxis_arcana.aspect.ArcanaHelper;
import ru.enetoriator.praxis_arcana.aspect.Aspect;
import ru.enetoriator.praxis_arcana.aspect.ModAspects;
import ru.enetoriator.praxis_arcana.attachment.PlayerArcanaData;
import ru.enetoriator.praxis_arcana.command.PraxisCommand;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

public final class AspectSubcommand {

    private AspectSubcommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("aspects")
                .then(Commands.literal("add")
                        .then(Commands.argument("targets", EntityArgument.players())
                                .then(Commands.argument("aspect", IdentifierArgument.id())
                                        .suggests(PraxisCommand.ASPECT_SUGGESTIONS)
                                        .then(Commands.argument("amount", IntegerArgumentType.integer(1))
                                                .executes(ctx -> addAspect(
                                                        ctx,
                                                        EntityArgument.getPlayers(ctx, "targets"),
                                                        IdentifierArgument.getId(ctx, "aspect"),
                                                        IntegerArgumentType.getInteger(ctx, "amount")
                                                ))
                                        )
                                )
                        )
                )
                .then(Commands.literal("add_all")
                        .then(Commands.argument("targets", EntityArgument.players())
                                .then(Commands.argument("amount", IntegerArgumentType.integer(1))
                                        .executes(ctx -> addAllAspects(
                                                ctx,
                                                EntityArgument.getPlayers(ctx, "targets"),
                                                IntegerArgumentType.getInteger(ctx, "amount")
                                        ))
                                )
                        )
                )
                .then(Commands.literal("set")
                        .then(Commands.argument("targets", EntityArgument.players())
                                .then(Commands.argument("aspect", IdentifierArgument.id())
                                        .suggests(PraxisCommand.ASPECT_SUGGESTIONS)
                                        .then(Commands.argument("amount", IntegerArgumentType.integer(0))
                                                .executes(ctx -> setAspect(
                                                        ctx,
                                                        EntityArgument.getPlayers(ctx, "targets"),
                                                        IdentifierArgument.getId(ctx, "aspect"),
                                                        IntegerArgumentType.getInteger(ctx, "amount")
                                                ))
                                        )
                                )
                        )
                )
                .then(Commands.literal("set_all")
                        .then(Commands.argument("targets", EntityArgument.players())
                                .then(Commands.argument("amount", IntegerArgumentType.integer(0))
                                        .executes(ctx -> setAllAspects(
                                                ctx,
                                                EntityArgument.getPlayers(ctx, "targets"),
                                                IntegerArgumentType.getInteger(ctx, "amount")
                                        ))
                                )
                        )
                )
                .then(Commands.literal("remove")
                        .then(Commands.argument("targets", EntityArgument.players())
                                .then(Commands.argument("aspect", IdentifierArgument.id())
                                        .suggests(PraxisCommand.ASPECT_SUGGESTIONS)
                                        .executes(ctx -> setAspect(
                                                ctx,
                                                EntityArgument.getPlayers(ctx, "targets"),
                                                IdentifierArgument.getId(ctx, "aspect"),
                                                0
                                        ))
                                )
                        )
                )
                .then(Commands.literal("clear")
                        .then(Commands.argument("targets", EntityArgument.players())
                                .executes(ctx -> clearAspects(
                                        ctx,
                                        EntityArgument.getPlayers(ctx, "targets")
                                ))
                        )
                );
    }

    private static int addAspect(
            CommandContext<CommandSourceStack> ctx,
            Collection<ServerPlayer> targets,
            Identifier aspectId,
            int amount
    ) throws CommandSyntaxException {
        Aspect aspect = PraxisCommand.resolveAspect(aspectId);
        for (ServerPlayer player : targets) {
            ArcanaHelper.grantAspect(player, aspect, amount, player.position().add(0.0, 1.0, 0.0));
        }
        ctx.getSource().sendSuccess(
                () -> Component.literal("Выдано " + amount + " ").append(Component.translatable(aspect.translationKey())),
                true
        );
        return targets.size();
    }

    private static int addAllAspects(
            CommandContext<CommandSourceStack> ctx,
            Collection<ServerPlayer> targets,
            int amount
    ) {
        for (ServerPlayer player : targets) {
            PraxisCommand.mutateData(player, data -> {
                Map<Aspect, Integer> updated = new HashMap<>(data.aspects());
                for (Aspect aspect : ModAspects.REGISTRY) {
                    updated.merge(aspect, amount, Integer::sum);
                }
                return new PlayerArcanaData(
                        updated.isEmpty() ? Map.of() : Map.copyOf(updated),
                        data.unlockedNodes(),
                        data.socketedGems(),
                        data.unlockedRecipes(),
                        data.discoveredItems(),
                        data.visitedBiomes(),
                        data.soulMaturity(),
                        data.warp()
                );
            });
        }
        int totalTypes = ModAspects.REGISTRY.size();
        ctx.getSource().sendSuccess(
                () -> Component.literal("Выдано по " + amount + " ед. каждого аспекта (всего видов: " + totalTypes + ")."),
                true
        );
        return targets.size();
    }

    private static int setAspect(
            CommandContext<CommandSourceStack> ctx,
            Collection<ServerPlayer> targets,
            Identifier aspectId,
            int amount
    ) throws CommandSyntaxException {
        Aspect aspect = PraxisCommand.resolveAspect(aspectId);
        for (ServerPlayer player : targets) {
            PraxisCommand.mutateData(player, data -> {
                Map<Aspect, Integer> updated = new HashMap<>(data.aspects());
                if (amount > 0) {
                    updated.put(aspect, amount);
                } else {
                    updated.remove(aspect);
                }
                return new PlayerArcanaData(
                        updated.isEmpty() ? Map.of() : Map.copyOf(updated),
                        data.unlockedNodes(),
                        data.socketedGems(),
                        data.unlockedRecipes(),
                        data.discoveredItems(),
                        data.visitedBiomes(),
                        data.soulMaturity(),
                        data.warp()
                );
            });
        }
        ctx.getSource().sendSuccess(
                () -> Component.literal("Установлено значение ")
                        .append(Component.translatable(aspect.translationKey()))
                        .append(": " + amount),
                true
        );
        return targets.size();
    }

    private static int setAllAspects(
            CommandContext<CommandSourceStack> ctx,
            Collection<ServerPlayer> targets,
            int amount
    ) {
        for (ServerPlayer player : targets) {
            PraxisCommand.mutateData(player, data -> {
                Map<Aspect, Integer> updated = new HashMap<>();
                if (amount > 0) {
                    for (Aspect aspect : ModAspects.REGISTRY) {
                        updated.put(aspect, amount);
                    }
                }
                return new PlayerArcanaData(
                        updated.isEmpty() ? Map.of() : Map.copyOf(updated),
                        data.unlockedNodes(),
                        data.socketedGems(),
                        data.unlockedRecipes(),
                        data.discoveredItems(),
                        data.visitedBiomes(),
                        data.soulMaturity(),
                        data.warp()
                );
            });
        }
        int totalTypes = ModAspects.REGISTRY.size();
        ctx.getSource().sendSuccess(
                () -> Component.literal("Установлено значение " + amount + " для всех аспектов (" + totalTypes + ")."),
                true
        );
        return targets.size();
    }

    private static int clearAspects(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> targets) {
        for (ServerPlayer player : targets) {
            PraxisCommand.mutateData(player, data -> new PlayerArcanaData(
                    Map.of(),
                    data.unlockedNodes(),
                    data.socketedGems(),
                    data.unlockedRecipes(),
                    data.discoveredItems(),
                    data.visitedBiomes(),
                    data.soulMaturity(),
                    data.warp()
            ));
        }
        ctx.getSource().sendSuccess(() -> Component.literal("Список аспектов очищен."), true);
        return targets.size();
    }
}