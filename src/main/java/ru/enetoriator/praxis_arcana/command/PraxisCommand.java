package ru.enetoriator.praxis_arcana.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import ru.enetoriator.praxis_arcana.PraxisArcana;
import ru.enetoriator.praxis_arcana.aspect.ArcanaHelper;
import ru.enetoriator.praxis_arcana.aspect.Aspect;
import ru.enetoriator.praxis_arcana.aspect.ModAspects;
import ru.enetoriator.praxis_arcana.attachment.PlayerArcanaData;
import ru.enetoriator.praxis_arcana.skill.SkillAttributeHandler;
import ru.enetoriator.praxis_arcana.skill.SkillNode;
import ru.enetoriator.praxis_arcana.skill.SkillTreeManager;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public final class PraxisCommand {

    private static final DynamicCommandExceptionType UNKNOWN_ASPECT = new DynamicCommandExceptionType(
            id -> Component.literal("Неизвестный аспект: " + id)
    );

    private static final DynamicCommandExceptionType UNKNOWN_NODE = new DynamicCommandExceptionType(
            id -> Component.literal("Неизвестный узел древа: " + id)
    );

    private static final SuggestionProvider<CommandSourceStack> ASPECT_SUGGESTIONS = (context, builder) ->
            SharedSuggestionProvider.suggestResource(ModAspects.REGISTRY.keySet(), builder);

    private static final SuggestionProvider<CommandSourceStack> NODE_SUGGESTIONS = (context, builder) ->
            SharedSuggestionProvider.suggestResource(
                    SkillTreeManager.getAllNodes().stream().map(SkillNode::id),
                    builder
            );

    private PraxisCommand() {}

    public static void initialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                register(dispatcher)
        );
        PraxisArcana.LOGGER.info("[PraxisCommand] Команды /praxis зарегистрированы.");
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("praxis")
                .requires(source -> source.checkPermission(
                        PraxisArcana.id("command.praxis_arcana.admin"),
                        PermissionLevel.GAMEMASTERS
                ))
                // --- Управление аспектами ---
                .then(Commands.literal("aspects")
                        .then(Commands.literal("add")
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .then(Commands.argument("aspect", IdentifierArgument.id())
                                                .suggests(ASPECT_SUGGESTIONS)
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
                        .then(Commands.literal("set")
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .then(Commands.argument("aspect", IdentifierArgument.id())
                                                .suggests(ASPECT_SUGGESTIONS)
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
                        .then(Commands.literal("remove")
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .then(Commands.argument("aspect", IdentifierArgument.id())
                                                .suggests(ASPECT_SUGGESTIONS)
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
                )
                // --- Управление древом навыков ---
                .then(Commands.literal("skills")
                        .then(Commands.literal("unlock")
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .then(Commands.argument("node", IdentifierArgument.id())
                                                .suggests(NODE_SUGGESTIONS)
                                                .executes(ctx -> unlockNode(
                                                        ctx,
                                                        EntityArgument.getPlayers(ctx, "targets"),
                                                        IdentifierArgument.getId(ctx, "node")
                                                ))
                                        )
                                )
                        )
                        .then(Commands.literal("unlock_all")
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .executes(ctx -> unlockAllNodes(
                                                ctx,
                                                EntityArgument.getPlayers(ctx, "targets")
                                        ))
                                )
                        )
                        .then(Commands.literal("reset")
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .executes(ctx -> resetSkills(
                                                ctx,
                                                EntityArgument.getPlayers(ctx, "targets")
                                        ))
                                )
                        )
                )
        );
    }

    private static Aspect resolveAspect(Identifier id) throws CommandSyntaxException {
        Aspect aspect = ModAspects.REGISTRY.getValue(id);
        if (aspect == null) {
            throw UNKNOWN_ASPECT.create(id);
        }
        return aspect;
    }

    private static int addAspect(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> targets, Identifier aspectId, int amount) throws CommandSyntaxException {
        Aspect aspect = resolveAspect(aspectId);
        for (ServerPlayer player : targets) {
            ArcanaHelper.grantAspect(player, aspect, amount, player.position().add(0.0, 1.0, 0.0));
        }
        ctx.getSource().sendSuccess(
                () -> Component.literal("Выдано " + amount + " ").append(Component.translatable(aspect.translationKey())),
                true
        );
        return targets.size();
    }

    private static int setAspect(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> targets, Identifier aspectId, int amount) throws CommandSyntaxException {
        Aspect aspect = resolveAspect(aspectId);
        for (ServerPlayer player : targets) {
            ArcanaHelper.updateData(player, data -> {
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

    private static int clearAspects(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> targets) {
        for (ServerPlayer player : targets) {
            ArcanaHelper.updateData(player, data -> new PlayerArcanaData(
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

    private static int unlockNode(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> targets, Identifier nodeId) throws CommandSyntaxException {
        SkillNode node = SkillTreeManager.getNode(nodeId);
        if (node == null) {
            throw UNKNOWN_NODE.create(nodeId);
        }
        for (ServerPlayer player : targets) {
            ArcanaHelper.updateData(player, data -> data.withNodeUnlocked(node.id()));
            SkillAttributeHandler.recalculate(player);
        }
        ctx.getSource().sendSuccess(
                () -> Component.literal("Изучен узел: ").append(Component.translatable(node.titleKey())),
                true
        );
        return targets.size();
    }

    private static int unlockAllNodes(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> targets) {
        Set<Identifier> allIds = new HashSet<>();
        for (SkillNode node : SkillTreeManager.getAllNodes()) {
            allIds.add(node.id());
        }
        Set<Identifier> immutableAll = Set.copyOf(allIds);

        for (ServerPlayer player : targets) {
            ArcanaHelper.updateData(player, data -> new PlayerArcanaData(
                    data.aspects(),
                    immutableAll,
                    data.socketedGems(),
                    data.unlockedRecipes(),
                    data.discoveredItems(),
                    data.visitedBiomes(),
                    data.soulMaturity(),
                    data.warp()
            ));
            SkillAttributeHandler.recalculate(player);
        }
        ctx.getSource().sendSuccess(
                () -> Component.literal("Изучены все узлы древа (" + immutableAll.size() + ")."),
                true
        );
        return targets.size();
    }

    private static int resetSkills(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> targets) {
        for (ServerPlayer player : targets) {
            PlayerArcanaData current = ArcanaHelper.getData(player);
            for (ItemStack gem : current.socketedGems().values()) {
                if (!gem.isEmpty()) {
                    ItemStack copy = gem.copy();
                    if (!player.getInventory().add(copy) && !copy.isEmpty()) {
                        ItemEntity drop = new ItemEntity(
                                player.level(),
                                player.getX(),
                                player.getEyeY() - 0.3,
                                player.getZ(),
                                copy
                        );
                        drop.setPickUpDelay(40);
                        player.level().addFreshEntity(drop);
                    }
                }
            }

            ArcanaHelper.updateData(player, data -> new PlayerArcanaData(
                    data.aspects(),
                    Set.of(),
                    Map.of(),
                    data.unlockedRecipes(),
                    data.discoveredItems(),
                    data.visitedBiomes(),
                    data.soulMaturity(),
                    data.warp()
            ));
            SkillAttributeHandler.recalculate(player);
        }
        ctx.getSource().sendSuccess(() -> Component.literal("Древо навыков сброшено."), true);
        return targets.size();
    }

    private static int addAllAspects(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> targets, int amount) {
        for (ServerPlayer player : targets) {
            ArcanaHelper.updateData(player, data -> {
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

    private static int setAllAspects(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> targets, int amount) {
        for (ServerPlayer player : targets) {
            ArcanaHelper.updateData(player, data -> {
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
}