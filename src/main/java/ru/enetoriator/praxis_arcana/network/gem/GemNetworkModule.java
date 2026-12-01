package ru.enetoriator.praxis_arcana.network.gem;

import ru.enetoriator.praxis_arcana.network.NetworkChannels;
import ru.enetoriator.praxis_arcana.network.gem.SyncGemsS2CPacket;

public final class GemNetworkModule {

    private GemNetworkModule() {}

    public static void register() {
        NetworkChannels.registerS2C(SyncGemsS2CPacket.TYPE, SyncGemsS2CPacket.STREAM_CODEC);

        NetworkChannels.registerC2SWithHandler(
                SocketGemC2SPacket.TYPE,
                SocketGemC2SPacket.STREAM_CODEC,
                SocketGemC2SPacket::handleServer
        );
    }
}