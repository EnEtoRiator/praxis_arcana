package ru.enetoriator.praxis_arcana.gem;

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
import ru.enetoriator.praxis_arcana.network.gem.SyncGemsS2CPacket;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class GemManager {

    private static Map<Identifier, GemDefinition> GEMS = Map.of();

    private GemManager() {}

    public static void initialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> reload(server.getResourceManager()));
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register(((server, resourceManager, success) -> {
            if (success) {
                reload(resourceManager);
                syncToAll(server);
            }
        }));
    }

    public static void reload(ResourceManager resourceManager) {
        Map<Identifier, GemDefinition> loaded = new LinkedHashMap<>();
        Map<Identifier, Resource> resources = resourceManager.listResources(
                "gems",
                id -> id.getPath().endsWith(".json")
        );

        for (Map.Entry<Identifier, Resource> entry : resources.entrySet()) {
            Identifier fileId = entry.getKey();
            String path = fileId.getPath();
            String cleanPath = path.substring(path.lastIndexOf('/') + 1, path.length() - ".json".length());
            Identifier defaultId = Identifier.fromNamespaceAndPath(fileId.getNamespace(), cleanPath);

            try (var reader = new InputStreamReader(entry.getValue().open(), StandardCharsets.UTF_8)) {
                JsonElement json = JsonParser.parseReader(reader);
                GemDefinition.fileCodec(defaultId)
                        .parse(JsonOps.INSTANCE, json)
                        .resultOrPartial(err -> PraxisArcana.LOGGER.error("[GemManager] error on gem reading {}: {}", fileId, err))
                        .ifPresent(def -> loaded.put(def.id(), def));
            } catch (Exception e) {
                PraxisArcana.LOGGER.error("[GemManager] unable to read {}: {}", fileId, e.getMessage());
            }
        }

        GEMS = Collections.unmodifiableMap(loaded);
        PraxisArcana.LOGGER.info("[GemManager] Loaded {} gem types.", GEMS.size());
    }

    public static @Nullable GemDefinition getGem(Identifier id) {
        return GEMS.get(id);
    }

    public static Collection<GemDefinition> getAllGems() {
        return GEMS.values();
    }

    public static Map<Identifier, GemDefinition> getGemMap() {
        return GEMS;
    }

    public static void applyClientSync(Map<Identifier, GemDefinition> synced) {
        GEMS = Map.copyOf(synced);
    }

    public static void syncToPlayer(ServerPlayer player) {
        ServerPlayNetworking.send(player, new SyncGemsS2CPacket(GEMS));
    }

    public static void syncToAll(MinecraftServer server) {
        SyncGemsS2CPacket packet = new SyncGemsS2CPacket(GEMS);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(player, packet);
        }
    }
}
