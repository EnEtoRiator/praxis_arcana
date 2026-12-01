package ru.enetoriator.praxis_arcana.network.skill;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import ru.enetoriator.praxis_arcana.PraxisArcana;
import ru.enetoriator.praxis_arcana.skill.SkillNode;

import java.util.List;

public record SyncSkillTreeS2CPacket(List<SkillNode> nodes) implements CustomPacketPayload {

    public static final Type<SyncSkillTreeS2CPacket> TYPE = new Type<>(PraxisArcana.id("sync_skill_tree"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SyncSkillTreeS2CPacket> STREAM_CODEC = StreamCodec.composite(
            SkillNode.STREAM_CODEC.apply(ByteBufCodecs.list()),
            SyncSkillTreeS2CPacket::nodes,
            SyncSkillTreeS2CPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
