package ru.enetoriator.praxis_arcana.command.subcommand;

import com.mojang.brigadier.arguments.StringArgumentType;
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
import ru.enetoriator.praxis_arcana.command.PraxisCommand;
import ru.enetoriator.praxis_arcana.gem.GemDefinition;
import ru.enetoriator.praxis_arcana.gem.GemQuality;
import ru.enetoriator.praxis_arcana.item.ArcanaGemItem;

import java.util.Collection;

public final class GemSubcommand {

    private GemSubcommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("gems")
                .then(Commands.literal("give")
                        .then(Commands.argument("targets", EntityArgument.players())
                                .then(Commands.argument("gem", IdentifierArgument.id())
                                        .suggests(PraxisCommand.GEM_SUGGESTIONS)
                                        .then(Commands.argument("quality", StringArgumentType.word())
                                                .suggests(PraxisCommand.QUALITY_SUGGESTIONS)
                                                .executes(ctx -> giveGem(
                                                        ctx,
                                                        EntityArgument.getPlayers(ctx, "targets"),
                                                        IdentifierArgument.getId(ctx, "gem"),
                                                        StringArgumentType.getString(ctx, "quality")
                                                ))
                                        )
                                )
                        )
                );
    }

    private static int giveGem(
            CommandContext<CommandSourceStack> ctx,
            Collection<ServerPlayer> targets,
            Identifier gemId,
            String qualityRaw
    ) throws CommandSyntaxException {
        GemDefinition def = PraxisCommand.resolveGem(gemId);
        GemQuality quality = PraxisCommand.resolveQuality(qualityRaw);

        for (ServerPlayer player : targets) {
            ItemStack stack = ArcanaGemItem.createStack(def.id(), quality);
            if (!player.getInventory().add(stack) && !stack.isEmpty()) {
                ItemEntity drop = new ItemEntity(
                        player.level(),
                        player.getX(),
                        player.getEyeY() - 0.3,
                        player.getZ(),
                        stack
                );
                drop.setPickUpDelay(20);
                player.level().addFreshEntity(drop);
            }
        }

        Component gemName = Component.translatable(
                "gem." + def.id().getNamespace() + "." + def.id().getPath().replace('/', '.')
        );
        ctx.getSource().sendSuccess(
                () -> Component.literal("Выдан ")
                        .append(Component.translatable(quality.translationKey()))
                        .append(" ")
                        .append(gemName),
                true
        );
        return targets.size();
    }
}