package ru.enetoriator.praxis_arcana.warp;

import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import ru.enetoriator.praxis_arcana.PraxisArcana;
import ru.enetoriator.praxis_arcana.aspect.ArcanaHelper;
import ru.enetoriator.praxis_arcana.entity.RiftEntity;
import ru.enetoriator.praxis_arcana.modifier.ModModifiers;
import ru.enetoriator.praxis_arcana.modifier.ModifierHelper;
import ru.enetoriator.praxis_arcana.network.warp.SyncWarpS2CPacket;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class WarpManager {

    public static final float MAX_WARP = 100.0f;
    private static final float BASE_WARP_PER_SECOND = 1.25f;
    private static final float SYNC_EPSILON = 0.25f;

    // Храним только лёгкие счётчики тиков эффектов в памяти
    private static final Map<UUID, Integer> EFFECT_TICKS = new ConcurrentHashMap<>();

    private WarpManager() {}

    public static void initialize() {
        ServerTickEvents.END_SERVER_TICK.register(WarpManager::onServerTick);

        // Сброс при выходе из измерения (разлом, /tp, команды)
        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) ->
                resetPlayer(player)
        );

        // Сброс при смерти и возрождении
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayer player) {
                resetPlayer(player);
            }
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) ->
                resetPlayer(newPlayer)
        );

        // При входе в мир восстанавливаем сохранённое искажение, если игрок остался в Outer Lands
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer player = handler.getPlayer();
            if (player.level().dimension().equals(RiftEntity.OUTER_LANDS_KEY)) {
                float savedWarp = ArcanaHelper.getData(player).warp();
                ServerPlayNetworking.send(player, new SyncWarpS2CPacket(savedWarp));
            } else if (ArcanaHelper.getData(player).warp() > 0.0f) {
                resetPlayer(player);
            }
        });

        // При выходе чистим только счётчик эффектов, само искажение сохраняется в PlayerArcanaData
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                EFFECT_TICKS.remove(handler.getPlayer().getUUID())
        );

        PraxisArcana.LOGGER.info("[WarpManager] Система искажения Внешних Земель инициализирована.");
    }

    private static void onServerTick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            RiftEntity.updatePlayerExitState(player);
        }

        if (server.getTickCount() % 20 != 0) return;

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            boolean inOuterLands = player.level().dimension().equals(RiftEntity.OUTER_LANDS_KEY);
            float currentWarp = ArcanaHelper.getData(player).warp();

            if (!inOuterLands) {
                if (currentWarp > 0.0f) {
                    resetPlayer(player);
                }
                continue;
            }

            if (!player.isAlive()) continue;

            if (!player.isCreative() && !player.isSpectator()) {
                ModifierHelper.StatTotals resTotals = ModifierHelper.getTotals(player, ModModifiers.WARP_RESISTANCE);
                double resistance = Mth.clamp(resTotals.flat() + resTotals.percent(), 0.0, 0.90);
                float gain = (float) (BASE_WARP_PER_SECOND * (1.0 - resistance));
                float nextWarp = Mth.clamp(currentWarp + gain, 0.0f, MAX_WARP);

                if (Math.abs(nextWarp - currentWarp) >= 0.001f) {
                    ArcanaHelper.updateData(player, data -> data.withWarp(nextWarp));
                    if (Math.abs(nextWarp - currentWarp) >= SYNC_EPSILON || nextWarp >= MAX_WARP) {
                        ServerPlayNetworking.send(player, new SyncWarpS2CPacket(nextWarp));
                    }
                    currentWarp = nextWarp;
                }

                tickWarpEffects(player, currentWarp);
            }
        }
    }

    private static void tickWarpEffects(ServerPlayer player, float warp) {
        if (warp < 25.0f) return;

        ServerLevel level = player.level();
        int step = EFFECT_TICKS.merge(player.getUUID(), 1, Integer::sum);

        if (step % 12 == 0) {
            level.playSound(
                    null,
                    player.getX(), player.getY(), player.getZ(),
                    SoundEvents.AMBIENT_CAVE.value(),
                    SoundSource.AMBIENT,
                    0.6f,
                    0.65f
            );
            level.sendParticles(
                    ParticleTypes.REVERSE_PORTAL,
                    player.getX(), player.getY() + 1.0, player.getZ(),
                    10, 0.8, 0.8, 0.8, 0.02
            );
        }

        if (warp >= 50.0f && step % 18 == 0) {
            player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 80, 0, true, false, true));
        }

        if (warp >= 75.0f && step % 25 == 0) {
            int nearbyEndermen = level.getEntitiesOfClass(
                    Enderman.class,
                    new AABB(player.blockPosition()).inflate(24.0)
            ).size();

            if (nearbyEndermen < 2) {
                spawnShadowEntity(level, player);
            }
        }

        if (warp >= 95.0f && step % 3 == 0) {
            player.hurtServer(level, level.damageSources().magic(), 1.0f);
        }
    }

    private static void spawnShadowEntity(ServerLevel level, ServerPlayer player) {
        int offsetX = level.getRandom().nextIntBetweenInclusive(-10, 10);
        int offsetZ = level.getRandom().nextIntBetweenInclusive(-10, 10);
        if (Math.abs(offsetX) < 4 && Math.abs(offsetZ) < 4) offsetX += 6;

        int spawnX = player.getBlockX() + offsetX;
        int spawnZ = player.getBlockZ() + offsetZ;
        int topY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spawnX, spawnZ);
        if (topY <= level.getMinY() + 1) return;

        BlockPos pos = new BlockPos(spawnX, topY, spawnZ);
        Enderman shadow = EntityTypes.ENDERMAN.spawn(level, pos, EntitySpawnReason.EVENT);
        if (shadow != null) {
            shadow.setPos(spawnX + 0.5, topY, spawnZ + 0.5);
            shadow.setTarget(player);
            level.addFreshEntity(shadow);
        }
    }

    public static float getWarp(ServerPlayer player) {
        return ArcanaHelper.getData(player).warp();
    }

    public static void setWarp(ServerPlayer player, float value) {
        if (!player.level().dimension().equals(RiftEntity.OUTER_LANDS_KEY)) {
            resetPlayer(player);
            return;
        }
        float clamped = Mth.clamp(value, 0.0f, MAX_WARP);
        ArcanaHelper.updateData(player, data -> data.withWarp(clamped));
        ServerPlayNetworking.send(player, new SyncWarpS2CPacket(clamped));
    }

    public static void resetPlayer(ServerPlayer player) {
        EFFECT_TICKS.remove(player.getUUID());
        if (ArcanaHelper.getData(player).warp() != 0.0f) {
            ArcanaHelper.updateData(player, data -> data.withWarp(0.0f));
        }
        ServerPlayNetworking.send(player, new SyncWarpS2CPacket(0.0f));
    }
}