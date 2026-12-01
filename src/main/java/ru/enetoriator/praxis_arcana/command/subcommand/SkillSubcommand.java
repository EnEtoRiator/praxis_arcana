package ru.enetoriator.praxis_arcana.command.subcommand;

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
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import ru.enetoriator.praxis_arcana.aspect.ArcanaHelper;
import ru.enetoriator.praxis_arcana.attachment.PlayerArcanaData;
import ru.enetoriator.praxis_arcana.command.PraxisCommand;
import ru.enetoriator.praxis_arcana.skill.SkillAttributeHandler;
import ru.enetoriator.praxis_arcana.skill.SkillNode;
import ru.enetoriator.praxis_arcana.skill.SkillTreeManager;

import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public final class SkillSubcommand {

    private SkillSubcommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("skills")
                .then(Commands.literal("unlock")
                        .then(Commands.argument("targets", EntityArgument.players())
                                .then(Commands.argument("node", IdentifierArgument.id())
                                        .suggests(PraxisCommand.NODE_SUGGESTIONS)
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
                );
    }

    private static int unlockNode(
            CommandContext<CommandSourceStack> ctx,
            Collection<ServerPlayer> targets,
            Identifier nodeId
    ) throws CommandSyntaxException {
        SkillNode node = PraxisCommand.resolveNode(nodeId);
        for (ServerPlayer player : targets) {
            PraxisCommand.mutateData(player, data -> data.withNodeUnlocked(node.id()));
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
            PraxisCommand.mutateData(player, data -> new PlayerArcanaData(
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

            PraxisCommand.mutateData(player, data -> new PlayerArcanaData(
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
}