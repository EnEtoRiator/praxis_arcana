package ru.enetoriator.praxis_arcana.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionLevel;
import ru.enetoriator.praxis_arcana.PraxisArcana;
import ru.enetoriator.praxis_arcana.aspect.ArcanaHelper;
import ru.enetoriator.praxis_arcana.aspect.Aspect;
import ru.enetoriator.praxis_arcana.aspect.ModAspects;
import ru.enetoriator.praxis_arcana.attachment.PlayerArcanaData;
import ru.enetoriator.praxis_arcana.command.subcommand.AspectSubcommand;
import ru.enetoriator.praxis_arcana.command.subcommand.GemSubcommand;
import ru.enetoriator.praxis_arcana.command.subcommand.SkillSubcommand;
import ru.enetoriator.praxis_arcana.command.subcommand.WarpSubcommand;
import ru.enetoriator.praxis_arcana.gem.GemDefinition;
import ru.enetoriator.praxis_arcana.gem.GemManager;
import ru.enetoriator.praxis_arcana.gem.GemQuality;
import ru.enetoriator.praxis_arcana.skill.SkillNode;
import ru.enetoriator.praxis_arcana.skill.SkillTreeManager;

import java.util.Arrays;
import java.util.Locale;
import java.util.function.UnaryOperator;

public final class PraxisCommand {

    private static final DynamicCommandExceptionType UNKNOWN_ASPECT = new DynamicCommandExceptionType(
            id -> Component.literal("Неизвестный аспект: " + id)
    );

    private static final DynamicCommandExceptionType UNKNOWN_NODE = new DynamicCommandExceptionType(
            id -> Component.literal("Неизвестный узел древа: " + id)
    );

    private static final DynamicCommandExceptionType UNKNOWN_GEM = new DynamicCommandExceptionType(
            id -> Component.literal("Неизвестный самоцвет: " + id)
    );

    private static final DynamicCommandExceptionType UNKNOWN_QUALITY = new DynamicCommandExceptionType(
            q -> Component.literal("Неизвестное качество огранки: " + q + " (ожидалось crude, faceted, jeweled)")
    );

    public static final SuggestionProvider<CommandSourceStack> ASPECT_SUGGESTIONS = (context, builder) ->
            SharedSuggestionProvider.suggestResource(ModAspects.REGISTRY.keySet(), builder);

    public static final SuggestionProvider<CommandSourceStack> NODE_SUGGESTIONS = (context, builder) ->
            SharedSuggestionProvider.suggestResource(
                    SkillTreeManager.getAllNodes().stream().map(SkillNode::id),
                    builder
            );

    public static final SuggestionProvider<CommandSourceStack> GEM_SUGGESTIONS = (context, builder) ->
            SharedSuggestionProvider.suggestResource(GemManager.getGemMap().keySet(), builder);

    public static final SuggestionProvider<CommandSourceStack> QUALITY_SUGGESTIONS = (context, builder) ->
            SharedSuggestionProvider.suggest(
                    Arrays.stream(GemQuality.values()).map(GemQuality::getSerializedName),
                    builder
            );

    private PraxisCommand() {}

    public static void initialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                register(dispatcher)
        );
        PraxisArcana.LOGGER.info("[PraxisCommand] Подкоманды /praxis зарегистрированы.");
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("praxis")
                .requires(source -> source.checkPermission(
                        PraxisArcana.id("command.praxis_arcana.admin"),
                        PermissionLevel.GAMEMASTERS
                ))
                .then(AspectSubcommand.build())
                .then(SkillSubcommand.build())
                .then(GemSubcommand.build())
                .then(WarpSubcommand.build())
        );
    }

    public static Aspect resolveAspect(Identifier id) throws CommandSyntaxException {
        Aspect aspect = ModAspects.REGISTRY.getValue(id);
        if (aspect == null) {
            throw UNKNOWN_ASPECT.create(id);
        }
        return aspect;
    }

    public static SkillNode resolveNode(Identifier id) throws CommandSyntaxException {
        SkillNode node = SkillTreeManager.getNode(id);
        if (node == null) {
            throw UNKNOWN_NODE.create(id);
        }
        return node;
    }

    public static GemDefinition resolveGem(Identifier id) throws CommandSyntaxException {
        GemDefinition def = GemManager.getGem(id);
        if (def == null) {
            throw UNKNOWN_GEM.create(id);
        }
        return def;
    }

    public static GemQuality resolveQuality(String raw) throws CommandSyntaxException {
        String normalized = raw.toLowerCase(Locale.ROOT);
        for (GemQuality q : GemQuality.values()) {
            if (q.getSerializedName().equals(normalized)) {
                return q;
            }
        }
        throw UNKNOWN_QUALITY.create(raw);
    }

    public static void mutateData(ServerPlayer player, UnaryOperator<PlayerArcanaData> transform) {
        ArcanaHelper.updateData(player, transform);
    }
}