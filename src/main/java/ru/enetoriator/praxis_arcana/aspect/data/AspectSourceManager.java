package ru.enetoriator.praxis_arcana.aspect.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import org.jspecify.annotations.Nullable;
import ru.enetoriator.praxis_arcana.PraxisArcana;
import ru.enetoriator.praxis_arcana.aspect.Aspect;
import ru.enetoriator.praxis_arcana.aspect.ModAspects;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class AspectSourceManager {

    public record CompiledRule(Aspect aspect, AspectSourceRule rule) {}

    private static Map<Block, List<CompiledRule>> blockRules = Map.of();
    private static Map<EntityType<?>, List<CompiledRule>> entityRules = Map.of();

    private AspectSourceManager() {}

    public static void initialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> reload(server.getResourceManager()));
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resourceManager, success) -> {
            if (success) {
                reload(resourceManager);
            }
        });
    }

    public static List<CompiledRule> getBlockRules(Block block) {
        return blockRules.getOrDefault(block, List.of());
    }

    public static List<CompiledRule> getEntityRules(EntityType<?> entityType) {
        return entityRules.getOrDefault(entityType, List.of());
    }

    public static void reload(ResourceManager resourceManager) {
        Map<Aspect, RawAccumulator> accumulators = new LinkedHashMap<>();

        // listResourceStacks возвращает стопку файлов по приоритету датапаков (снизу вверх)
        Map<Identifier, List<Resource>> resourceStacks = resourceManager.listResourceStacks(
                "aspect_sources",
                id -> id.getPath().endsWith(".json")
        );

        for (Map.Entry<Identifier, List<Resource>> entry : resourceStacks.entrySet()) {
            Identifier fileId = entry.getKey();

            for (Resource resource : entry.getValue()) {
                try (var reader = new InputStreamReader(resource.open(), StandardCharsets.UTF_8)) {
                    JsonElement json = JsonParser.parseReader(reader);
                    var parseResult = AspectSourceFile.CODEC.parse(JsonOps.INSTANCE, json);

                    AspectSourceFile parsed = parseResult.resultOrPartial(err ->
                            PraxisArcana.LOGGER.error("[AspectSourceManager] Ошибка парсинга {}: {}", fileId, err)
                    ).orElse(null);

                    if (parsed == null) continue;

                    Aspect targetAspect = parsed.aspect().orElseGet(() -> resolveAspectFromFileId(fileId));
                    if (targetAspect == null) {
                        PraxisArcana.LOGGER.warn("[AspectSourceManager] Неизвестный аспект для файла {}", fileId);
                        continue;
                    }

                    RawAccumulator acc = accumulators.computeIfAbsent(targetAspect, a -> new RawAccumulator());
                    if (parsed.replace()) {
                        acc.blocks.clear();
                        acc.entities.clear();
                    }
                    acc.blocks.putAll(parsed.blocks());
                    acc.entities.putAll(parsed.entities());
                } catch (Exception e) {
                    PraxisArcana.LOGGER.error("[AspectSourceManager] Не удалось прочитать {}: {}", fileId, e.getMessage());
                }
            }
        }

        // Компилируем теги и точные ID в плоские быстрые таблицы
        Map<Block, List<CompiledRule>> compiledBlocks = new HashMap<>();
        Map<EntityType<?>, List<CompiledRule>> compiledEntities = new HashMap<>();

        for (Map.Entry<Aspect, RawAccumulator> entry : accumulators.entrySet()) {
            Aspect aspect = entry.getKey();
            RawAccumulator raw = entry.getValue();

            Map<Block, AspectSourceRule> resolvedBlocks = resolveBlocks(raw.blocks, aspect);
            for (var blockEntry : resolvedBlocks.entrySet()) {
                compiledBlocks.computeIfAbsent(blockEntry.getKey(), b -> new ArrayList<>())
                        .add(new CompiledRule(aspect, blockEntry.getValue()));
            }

            Map<EntityType<?>, AspectSourceRule> resolvedEntities = resolveEntities(raw.entities, aspect);
            for (var entityEntry : resolvedEntities.entrySet()) {
                compiledEntities.computeIfAbsent(entityEntry.getKey(), e -> new ArrayList<>())
                        .add(new CompiledRule(aspect, entityEntry.getValue()));
            }
        }

        // Замораживаем списки
        Map<Block, List<CompiledRule>> frozenBlocks = new HashMap<>(compiledBlocks.size());
        compiledBlocks.forEach((k, v) -> frozenBlocks.put(k, List.copyOf(v)));

        Map<EntityType<?>, List<CompiledRule>> frozenEntities = new HashMap<>(compiledEntities.size());
        compiledEntities.forEach((k, v) -> frozenEntities.put(k, List.copyOf(v)));

        blockRules = Map.copyOf(frozenBlocks);
        entityRules = Map.copyOf(frozenEntities);

        PraxisArcana.LOGGER.info(
                "[AspectSourceManager] Загружено правил: {} блоков, {} сущностей (для {} аспектов).",
                blockRules.size(), entityRules.size(), accumulators.size()
        );
    }

    private static @Nullable Aspect resolveAspectFromFileId(Identifier fileId) {
        String path = fileId.getPath();
        if (path.startsWith("aspect_sources/")) {
            path = path.substring("aspect_sources/".length());
        }
        if (path.endsWith(".json")) {
            path = path.substring(0, path.length() - ".json".length());
        }

        // 1. Сначала пробуем полный относительный путь (на случай аддонов с подпапками в ID)
        Identifier fullId = Identifier.tryBuild(fileId.getNamespace(), path);
        if (fullId != null) {
            Optional<Aspect> direct = ModAspects.REGISTRY.getOptional(fullId);
            if (direct.isPresent()) {
                return direct.get();
            }
        }

        // 2. Если файл лежит в подпапке (primal/ignis.json -> ignis), берём имя файла после последнего '/'
        int lastSlash = path.lastIndexOf('/');
        if (lastSlash >= 0 && lastSlash + 1 < path.length()) {
            String fileName = path.substring(lastSlash + 1);
            Identifier shortId = Identifier.tryBuild(fileId.getNamespace(), fileName);
            if (shortId != null) {
                return ModAspects.REGISTRY.getOptional(shortId).orElse(null);
            }
        }

        return null;
    }

    private static Map<Block, AspectSourceRule> resolveBlocks(Map<String, AspectSourceRule> rawEntries, Aspect aspect) {
        Map<Block, AspectSourceRule> result = new HashMap<>();

        // Проход 1: разворачиваем теги (#...)
        for (var entry : rawEntries.entrySet()) {
            String key = entry.getKey();
            if (!key.startsWith("#")) continue;

            Identifier tagId = Identifier.tryParse(key.substring(1));
            if (tagId == null) {
                PraxisArcana.LOGGER.warn("[AspectSourceManager] Некорректный тег блока '{}' в {}", key, aspect.id());
                continue;
            }

            TagKey<Block> tagKey = TagKey.create(Registries.BLOCK, tagId);
            Optional<HolderSet.Named<Block>> holders = BuiltInRegistries.BLOCK.get(tagKey);
            if (holders.isPresent()) {
                for (Holder<Block> holder : holders.get()) {
                    result.put(holder.value(), entry.getValue());
                }
            }
        }

        // Проход 2: точные ID перекрывают значения из тегов
        for (var entry : rawEntries.entrySet()) {
            String key = entry.getKey();
            if (key.startsWith("#")) continue;

            Identifier blockId = Identifier.tryParse(key);
            if (blockId == null) {
                PraxisArcana.LOGGER.warn("[AspectSourceManager] Некорректный ID блока '{}' в {}", key, aspect.id());
                continue;
            }

            BuiltInRegistries.BLOCK.getOptional(blockId).ifPresentOrElse(
                    block -> result.put(block, entry.getValue()),
                    () -> PraxisArcana.LOGGER.warn("[AspectSourceManager] Блок '{}' не найден в реестре (аспект {})", key, aspect.id())
            );
        }

        return result;
    }

    private static Map<EntityType<?>, AspectSourceRule> resolveEntities(Map<String, AspectSourceRule> rawEntries, Aspect aspect) {
        Map<EntityType<?>, AspectSourceRule> result = new HashMap<>();

        // Проход 1: теги сущностей (#...)
        for (var entry : rawEntries.entrySet()) {
            String key = entry.getKey();
            if (!key.startsWith("#")) continue;

            Identifier tagId = Identifier.tryParse(key.substring(1));
            if (tagId == null) {
                PraxisArcana.LOGGER.warn("[AspectSourceManager] Некорректный тег сущности '{}' в {}", key, aspect.id());
                continue;
            }

            TagKey<EntityType<?>> tagKey = TagKey.create(Registries.ENTITY_TYPE, tagId);
            Optional<HolderSet.Named<EntityType<?>>> holders = BuiltInRegistries.ENTITY_TYPE.get(tagKey);
            if (holders.isPresent()) {
                for (Holder<EntityType<?>> holder : holders.get()) {
                    result.put(holder.value(), entry.getValue());
                }
            }
        }

        // Проход 2: точные ID сущностей
        for (var entry : rawEntries.entrySet()) {
            String key = entry.getKey();
            if (key.startsWith("#")) continue;

            Identifier entityId = Identifier.tryParse(key);
            if (entityId == null) {
                PraxisArcana.LOGGER.warn("[AspectSourceManager] Некорректный ID сущности '{}' в {}", key, aspect.id());
                continue;
            }

            BuiltInRegistries.ENTITY_TYPE.getOptional(entityId).ifPresentOrElse(
                    type -> result.put(type, entry.getValue()),
                    () -> PraxisArcana.LOGGER.warn("[AspectSourceManager] Сущность '{}' не найдена в реестре (аспект {})", key, aspect.id())
            );
        }

        return result;
    }

    private static final class RawAccumulator {
        final Map<String, AspectSourceRule> blocks = new LinkedHashMap<>();
        final Map<String, AspectSourceRule> entities = new LinkedHashMap<>();
    }
}