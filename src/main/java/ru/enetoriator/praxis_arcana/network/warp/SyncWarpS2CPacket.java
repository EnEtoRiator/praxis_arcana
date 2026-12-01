package ru.enetoriator.praxis_arcana.network.warp;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import ru.enetoriator.praxis_arcana.PraxisArcana;

public record SyncWarpS2CPacket(float warp) implements CustomPacketPayload {

    public static final Type<SyncWarpS2CPacket> TYPE = new Type<>(PraxisArcana.id("sync_warp"));

    public static final StreamCodec<ByteBuf, SyncWarpS2CPacket> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, SyncWarpS2CPacket::warp,
            SyncWarpS2CPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}