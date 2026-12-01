package ru.enetoriator.praxis_arcana.client.network;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import ru.enetoriator.praxis_arcana.client.ClientArcanaCache;
import ru.enetoriator.praxis_arcana.network.skill.SyncSkillTreeS2CPacket;

public final class SkillClientNetwork {

    private SkillClientNetwork() {}

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(SyncSkillTreeS2CPacket.TYPE, (payload, context) ->
                context.client().execute(() -> ClientArcanaCache.setSkilltree(payload.nodes()))
        );
    }
}