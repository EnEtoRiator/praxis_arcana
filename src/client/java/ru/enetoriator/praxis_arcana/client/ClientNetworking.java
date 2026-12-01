package ru.enetoriator.praxis_arcana.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import ru.enetoriator.praxis_arcana.gem.GemManager;
import ru.enetoriator.praxis_arcana.network.aspect.SpawnAspectOrbS2CPacket;
import ru.enetoriator.praxis_arcana.network.SyncArcanaDataS2CPacket;
import ru.enetoriator.praxis_arcana.network.gem.SyncGemsS2CPacket;
import ru.enetoriator.praxis_arcana.network.skill.SyncSkillTreeS2CPacket;
import ru.enetoriator.praxis_arcana.network.warp.SyncWarpS2CPacket;

public final class ClientNetworking {

    private ClientNetworking() {}

    public static void initialize() {
        ClientPlayNetworking.registerGlobalReceiver(SyncArcanaDataS2CPacket.TYPE, (payload, context) ->
                    context.client().execute(() -> ClientArcanaCache.setCachedData(payload.data()))
                );
        ClientPlayNetworking.registerGlobalReceiver(SpawnAspectOrbS2CPacket.TYPE, (payload, context) ->
                    context.client().execute(() -> handleAspectOrb(context.client(), payload))
                );
        ClientPlayNetworking.registerGlobalReceiver(SyncSkillTreeS2CPacket.TYPE, (payload, context) ->
                    context.client().execute(() -> ClientArcanaCache.setSkilltree(payload.nodes())
                ));
        ClientPlayNetworking.registerGlobalReceiver(SyncGemsS2CPacket.TYPE, ((payload, context) ->
                    context.client().execute(() -> GemManager.applyClientSync(payload.gems()))
                ));
        ClientPlayNetworking.registerGlobalReceiver(
                SyncWarpS2CPacket.TYPE,
                (payload, context) -> context.client().execute(() ->
                        ClientArcanaCache.setWarp(payload.warp())
                )
        );

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) ->
                ClientArcanaCache.setWarp(0.0f)
        );
    }

    private static void handleAspectOrb(Minecraft client, SpawnAspectOrbS2CPacket packet) {
        ArcanaHudOverlay.pushAspectGain(packet.aspect(), packet.amount());

        ClientLevel level = client.level;
        LocalPlayer player = client.player;
        if (level == null || player == null) return;

        // build glowing arc way from loot source to player chest
        Vec3 start = new Vec3(packet.x(), packet.y(), packet.z());
        Vec3 end = player.position().add(0.0, player.getBbHeight() * 0.6, 0.0);
        DustParticleOptions particleOptions = new DustParticleOptions(packet.aspect().color(), 1.15f);

        int steps = 10;
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            double x = start.x + (end.x - start.x) * t;
            double y = start.y + (end.y - start.y) * t + Math.sin(t * Math.PI) * 0.35;
            double z = start.z + (end.z - start.z) * t;
            level.addParticle(particleOptions, x, y, z, 0.0, 0.02, 0.0);
        }

        level.playLocalSound(
                player.getX(), player.getY(), player.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME,
                SoundSource.PLAYERS,
                0.45f,
                1.15f + level.getRandom().nextFloat() * 0.25f,
                false
        );
    }
}
