package ru.enetoriator.praxis_arcana.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import ru.enetoriator.praxis_arcana.PraxisArcana;
import ru.enetoriator.praxis_arcana.attachment.PlayerArcanaData;

public record SyncArcanaDataS2CPacket(PlayerArcanaData data) implements CustomPacketPayload {

    public static final Type<SyncArcanaDataS2CPacket> TYPE = new Type<>(PraxisArcana.id("sync_arcana_data"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SyncArcanaDataS2CPacket> STREAM_CODEC = StreamCodec.composite(
            PlayerArcanaData.STREAM_CODEC,
            SyncArcanaDataS2CPacket::data,
            SyncArcanaDataS2CPacket::new
    );
    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
