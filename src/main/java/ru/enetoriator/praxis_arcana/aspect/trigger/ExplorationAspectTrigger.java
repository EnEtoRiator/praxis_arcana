package ru.enetoriator.praxis_arcana.aspect.trigger;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import ru.enetoriator.praxis_arcana.aspect.ArcanaHelper;
import ru.enetoriator.praxis_arcana.aspect.ModAspects;
import ru.enetoriator.praxis_arcana.attachment.PlayerArcanaData;
import ru.enetoriator.praxis_arcana.entity.RiftEntity;
import ru.enetoriator.praxis_arcana.warp.WarpManager;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class ExplorationAspectTrigger {

    private static final class PlayerTravelState {
        @Nullable Vec3 lastPos;
        int idleIntervals = 0;
    }

    private static final Map<UUID, PlayerTravelState> TRAVEL_STATES = new HashMap<>();

    private ExplorationAspectTrigger() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(ExplorationAspectTrigger::onServerTick);
    }

    public static void clearPlayer(UUID playerId) {
        TRAVEL_STATES.remove(playerId);
    }

    private static void onServerTick(MinecraftServer server) {
        if (server.getTickCount() % 100 != 0) return;

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.isCreative() || player.isSpectator() || !player.isAlive()) continue;

            ServerLevel level = player.level();
            RandomSource random = player.getRandom();
            BlockPos blockPos = player.blockPosition();

            // 1. Открытие нового биома -> Iter + Sensus + стихия биома
            level.getBiome(blockPos).unwrapKey().map(ResourceKey::identifier).ifPresent(biomeId -> {
                PlayerArcanaData data = ArcanaHelper.getData(player);
                if (!data.visitedBiomes().contains(biomeId)) {
                    ArcanaHelper.updateData(player, d -> d.withBiomeVisited(biomeId));
                    ArcanaHelper.grantAspect(player, ModAspects.ITER, 2, player.position());
                    ArcanaHelper.grantAspect(player, ModAspects.SENSUS, 1, player.position());
                    grantBiomeThemeAspect(player, biomeId);
                }
            });

            // 2. Перемещение, полёт на элитрах, транспорт и бездействие
            PlayerTravelState state = TRAVEL_STATES.computeIfAbsent(player.getUUID(), id -> new PlayerTravelState());
            Vec3 currentPos = player.position();
            if (state.lastPos != null) {
                double distSq = currentPos.distanceToSqr(state.lastPos);

                if (distSq < 0.04) {
                    state.idleIntervals++;
                    if (state.idleIntervals >= 4 && random.nextFloat() < 0.25f) {
                        ArcanaHelper.grantAspect(player, ModAspects.ACEDIA, 1, currentPos);
                        state.idleIntervals = 0;
                    }
                } else {
                    state.idleIntervals = 0;

                    if (player.isFallFlying() && distSq > 400.0 && random.nextFloat() < 0.45f) {
                        ArcanaHelper.grantAspect(player, ModAspects.VOLATUS, 1, currentPos);
                        if (random.nextFloat() < 0.35f) {
                            ArcanaHelper.grantAspect(player, ModAspects.AER, 1, currentPos);
                        }
                    } else if (player.isPassenger() && distSq > 225.0 && random.nextFloat() < 0.35f) {
                        ArcanaHelper.grantAspect(player, ModAspects.MOTUS, 1, currentPos);
                    } else if (distSq > 400.0 && random.nextFloat() < 0.22f) {
                        ArcanaHelper.grantAspect(player, ModAspects.ITER, 1, currentPos);
                    }
                }
            }
            state.lastPos = currentPos;

            // 3. Гроза под открытым небом -> Tempestas
            if (level.isThundering() && level.canSeeSky(blockPos) && random.nextFloat() < 0.20f) {
                ArcanaHelper.grantAspect(player, ModAspects.TEMPESTAS, 1, currentPos);
            }

            // 4. Внешние Земли и Искажение -> Vitium + Alienis + Vacuos
            if (level.dimension().equals(RiftEntity.OUTER_LANDS_KEY)) {
                float warp = WarpManager.getWarp(player);
                if (warp >= 35.0f && random.nextFloat() < 0.35f) {
                    ArcanaHelper.grantAspect(player, ModAspects.VITIUM, 1, currentPos);
                }
                if (random.nextFloat() < 0.20f) {
                    ArcanaHelper.grantAspect(player, ModAspects.ALIENIS, 1, currentPos);
                }
                if (warp >= 65.0f && random.nextFloat() < 0.25f) {
                    ArcanaHelper.grantAspect(player, ModAspects.VACUOS, 1, currentPos);
                }
            }
        }
    }

    private static void grantBiomeThemeAspect(ServerPlayer player, Identifier biomeId) {
        String path = biomeId.getPath();
        if (path.contains("snow") || path.contains("ice") || path.contains("frozen") || path.contains("grove")) {
            ArcanaHelper.grantAspect(player, ModAspects.GELUM, 1, player.position());
        } else if (path.contains("ocean") || path.contains("river") || path.contains("beach")) {
            ArcanaHelper.grantAspect(player, ModAspects.AQUA, 1, player.position());
        } else if (path.contains("swamp") || path.contains("mangrove")) {
            ArcanaHelper.grantAspect(player, ModAspects.LIMUS, 1, player.position());
        } else if (path.contains("nether") || path.contains("basalt") || path.contains("crimson") || path.contains("warped") || path.contains("soul")) {
            ArcanaHelper.grantAspect(player, ModAspects.INFERNUS, 1, player.position());
        } else if (path.contains("end") || path.contains("outer") || path.contains("shattered") || path.contains("obsidian_bastion") || path.contains("ashen_dunes")) {
            ArcanaHelper.grantAspect(player, ModAspects.ALIENIS, 1, player.position());
        } else if (path.contains("dark") || path.contains("deep_dark")) {
            ArcanaHelper.grantAspect(player, ModAspects.TENEBRAE, 1, player.position());
        }
    }
}