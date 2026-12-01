package ru.enetoriator.praxis_arcana.client.network;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import ru.enetoriator.praxis_arcana.client.ClientArcanaCache;
import ru.enetoriator.praxis_arcana.network.aspect.SpawnAspectOrbS2CPacket;
import ru.enetoriator.praxis_arcana.network.SyncArcanaDataS2CPacket;
import ru.enetoriator.praxis_arcana.network.warp.SyncWarpS2CPacket;

public final class AspectClientNetwork {

    private AspectClientNetwork() {}

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(SyncArcanaDataS2CPacket.TYPE, (payload, context) ->
                context.client().execute(() -> ClientArcanaCache.setCachedData(payload.data()))
        );

        ClientPlayNetworking.registerGlobalReceiver(SpawnAspectOrbS2CPacket.TYPE, (payload, context) ->
                context.client().execute(() -> handleAspectOrb(context.client(), payload))
        );

        ClientPlayNetworking.registerGlobalReceiver(SyncWarpS2CPacket.TYPE, (payload, context) ->
                context.client().execute(() -> ClientArcanaCache.setWarp(payload.warp()))
        );
    }

    private static void handleAspectOrb(Minecraft client, SpawnAspectOrbS2CPacket packet) {
        ClientArcanaCache.addToast(packet.aspect(), packet.amount());

        ClientLevel level = client.level;
        LocalPlayer player = client.player;
        if (level == null || player == null) return;

        Vec3 start = new Vec3(packet.x(), packet.y(), packet.z());
        Vec3 end = player.position().add(0.0, player.getBbHeight() * 0.6, 0.0);
        DustParticleOptions particle = new DustParticleOptions(packet.aspect().color(), 1.15f);

        int steps = 10;
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            double x = start.x + (end.x - start.x) * t;
            double y = start.y + (end.y - start.y) * t + Math.sin(t * Math.PI) * 0.35;
            double z = start.z + (end.z - start.z) * t;
            level.addParticle(particle, x, y, z, 0.0, 0.02, 0.0);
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