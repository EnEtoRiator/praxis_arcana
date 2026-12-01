package ru.enetoriator.praxis_arcana.client.network;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import ru.enetoriator.praxis_arcana.gem.GemManager;
import ru.enetoriator.praxis_arcana.network.gem.SyncGemsS2CPacket;

public final class GemClientNetwork {

    private GemClientNetwork() {}

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(SyncGemsS2CPacket.TYPE, (payload, context) ->
                context.client().execute(() -> GemManager.applyClientSync(payload.gems()))
        );
    }
}