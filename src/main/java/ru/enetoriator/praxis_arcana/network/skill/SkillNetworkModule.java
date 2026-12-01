package ru.enetoriator.praxis_arcana.network.skill;

import ru.enetoriator.praxis_arcana.network.NetworkChannels;
import ru.enetoriator.praxis_arcana.network.skill.SyncSkillTreeS2CPacket;

public final class SkillNetworkModule {

    private SkillNetworkModule() {}

    public static void register() {
        NetworkChannels.registerS2C(SyncSkillTreeS2CPacket.TYPE, SyncSkillTreeS2CPacket.STREAM_CODEC);

        NetworkChannels.registerC2SWithHandler(
                UnlockSkillNodeC2SPacket.TYPE,
                UnlockSkillNodeC2SPacket.STREAM_CODEC,
                UnlockSkillNodeC2SPacket::handleServer
        );
    }
}