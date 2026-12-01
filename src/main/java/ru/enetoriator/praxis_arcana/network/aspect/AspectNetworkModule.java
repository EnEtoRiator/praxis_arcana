package ru.enetoriator.praxis_arcana.network.aspect;

import ru.enetoriator.praxis_arcana.network.NetworkChannels;
import ru.enetoriator.praxis_arcana.network.aspect.SpawnAspectOrbS2CPacket;
import ru.enetoriator.praxis_arcana.network.SyncArcanaDataS2CPacket;
import ru.enetoriator.praxis_arcana.network.warp.SyncWarpS2CPacket;

public final class AspectNetworkModule {

    private AspectNetworkModule() {}

    public static void register() {
        NetworkChannels.registerS2C(SyncArcanaDataS2CPacket.TYPE, SyncArcanaDataS2CPacket.STREAM_CODEC);
        NetworkChannels.registerS2C(SpawnAspectOrbS2CPacket.TYPE, SpawnAspectOrbS2CPacket.STREAM_CODEC);
        NetworkChannels.registerS2C(SyncWarpS2CPacket.TYPE, SyncWarpS2CPacket.STREAM_CODEC);
    }
}