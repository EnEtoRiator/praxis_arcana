package ru.enetoriator.praxis_arcana.skill;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jspecify.annotations.Nullable;
import ru.enetoriator.praxis_arcana.PraxisArcana;
import ru.enetoriator.praxis_arcana.attachment.PlayerArcanaData;
import ru.enetoriator.praxis_arcana.network.skill.SyncSkillTreeS2CPacket;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class SkillTreeManager {

    private static Map<Identifier, SkillNode> nodes = Map.of();

    private SkillTreeManager() {}

    public static void initialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> reload(server.getResourceManager()));
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resourceManager, success) -> {
            if (success) {
                reload(resourceManager);
                syncToAll(server);
                for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                    SkillAttributeHandler.recalculate(player);
                }
            }
        });
    }

    public static @Nullable SkillNode getNode(Identifier id) {
        return nodes.get(id);
    }

    public static Collection<SkillNode> getAllNodes() {
        return nodes.values();
    }

    public static void syncToPlayer(ServerPlayer player) {
        ServerPlayNetworking.send(player, new SyncSkillTreeS2CPacket(List.copyOf(nodes.values())));
    }

    public static void syncToAll(MinecraftServer server) {
        SyncSkillTreeS2CPacket packet = new SyncSkillTreeS2CPacket(List.copyOf(nodes.values()));
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(player, packet);
        }
    }

    /**
     * Проверяет все условия открытия узла:
     * 1) Узел ещё не открыт;
     * 2) Не занята взаимоисключающая группа (mutex_group);
     * 3) Это START-узел ИЛИ открыт хотя бы один соседний узел;
     * 4) У игрока хватает требуемых аспектов.
     */
    public static boolean canUnlock(PlayerArcanaData data, SkillNode node) {
        if (data.hasNode(node.id())) {
            return false;
        }

        if (node.mutexGroup().isPresent()) {
            String targetGroup = node.mutexGroup().get();
            for (Identifier unlockedId : data.unlockedNodes()) {
                SkillNode unlocked = nodes.get(unlockedId);
                if (unlocked != null && unlocked.mutexGroup().filter(targetGroup::equals).isPresent()) {
                    return false;
                }
            }
        }

        boolean reachable = node.nodeType() == SkillNode.NodeType.START;
        if (!reachable) {
            for (Identifier neighborId : node.connections()) {
                if (data.hasNode(neighborId)) {
                    reachable = true;
                    break;
                }
            }
        }
        if (!reachable) {
            return false;
        }

        return data.canAfford(node.cost());
    }

    public static void reload(ResourceManager resourceManager) {
        Map<Identifier, SkillNode> rawNodes = new LinkedHashMap<>();

        Map<Identifier, Resource> resources = resourceManager.listResources(
                "skill_nodes",
                id -> id.getPath().endsWith(".json")
        );

        for (Map.Entry<Identifier, Resource> entry : resources.entrySet()) {
            Identifier fileId = entry.getKey();
            Identifier defaultId = resolveNodeIdFromFile(fileId);
            if (defaultId == null) continue;

            try (var reader = new InputStreamReader(entry.getValue().open(), StandardCharsets.UTF_8)) {
                JsonElement json = JsonParser.parseReader(reader);
                SkillNode parsed = SkillNode.fileCodec(defaultId)
                        .parse(JsonOps.INSTANCE, json)
                        .resultOrPartial(err ->
                                PraxisArcana.LOGGER.error("[SkillTreeManager] Ошибка парсинга {}: {}", fileId, err)
                        )
                        .orElse(null);

                if (parsed != null) {
                    rawNodes.put(parsed.id(), parsed);
                }
            } catch (Exception e) {
                PraxisArcana.LOGGER.error("[SkillTreeManager] Не удалось прочитать {}: {}", fileId, e.getMessage());
            }
        }

        // Строим симметричный граф связей (поддерживает и полные пути, и короткие имена из подпапок)
        Map<Identifier, Set<Identifier>> adjacency = new LinkedHashMap<>();
        for (Identifier id : rawNodes.keySet()) {
            adjacency.put(id, new LinkedHashSet<>());
        }

        for (SkillNode node : rawNodes.values()) {
            for (Identifier rawTargetId : node.connections()) {
                Identifier targetId = resolveConnectionTarget(rawNodes.keySet(), node.id(), rawTargetId);
                if (targetId == null || targetId.equals(node.id())) continue;

                adjacency.get(node.id()).add(targetId);
                adjacency.get(targetId).add(node.id());
            }
        }

        Map<Identifier, SkillNode> built = new LinkedHashMap<>(rawNodes.size());
        for (SkillNode node : rawNodes.values()) {
            List<Identifier> resolvedLinks = List.copyOf(adjacency.get(node.id()));
            built.put(node.id(), node.withConnections(resolvedLinks));
        }

        nodes = Map.copyOf(built);
        PraxisArcana.LOGGER.info("[SkillTreeManager] Загружено узлов древа навыков: {}", nodes.size());
    }

    private static @Nullable Identifier resolveNodeIdFromFile(Identifier fileId) {
        String path = fileId.getPath();
        if (path.startsWith("skill_nodes/")) {
            path = path.substring("skill_nodes/".length());
        }
        if (path.endsWith(".json")) {
            path = path.substring(0, path.length() - ".json".length());
        }
        return Identifier.tryBuild(fileId.getNamespace(), path);
    }

    private static @Nullable Identifier resolveConnectionTarget(
            Set<Identifier> allIds,
            Identifier sourceId,
            Identifier rawTargetId
    ) {
        if (allIds.contains(rawTargetId)) {
            return rawTargetId;
        }

        // Если в JSON не указан префикс пространства имён, Identifier.CODEC подставляет "minecraft" —
        // заменяем его на пространство имён текущего узла ("praxis_arcana")
        String effectiveNamespace = rawTargetId.getNamespace();
        if ("minecraft".equals(effectiveNamespace)) {
            effectiveNamespace = sourceId.getNamespace();
            Identifier modScoped = Identifier.tryBuild(effectiveNamespace, rawTargetId.getPath());
            if (modScoped != null && allIds.contains(modScoped)) {
                return modScoped;
            }
        }

        String shortSuffix = "/" + rawTargetId.getPath();
        Identifier matched = null;

        for (Identifier candidate : allIds) {
            if (candidate.getNamespace().equals(effectiveNamespace)
                    && candidate.getPath().endsWith(shortSuffix)) {
                if (matched != null) {
                    PraxisArcana.LOGGER.warn(
                            "[SkillTreeManager] Неоднозначная короткая ссылка '{}' в узле '{}' (найдены {} и {}). Укажите путь с подпапкой.",
                            rawTargetId, sourceId, matched, candidate
                    );
                    return null;
                }
                matched = candidate;
            }
        }

        if (matched == null) {
            PraxisArcana.LOGGER.warn(
                    "[SkillTreeManager] Узел '{}' ссылается на несуществующий узел '{}'",
                    sourceId, rawTargetId
            );
        }
        return matched;
    }
}