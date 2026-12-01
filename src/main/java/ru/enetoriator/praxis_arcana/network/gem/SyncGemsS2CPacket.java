package ru.enetoriator.praxis_arcana.network.gem;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import ru.enetoriator.praxis_arcana.PraxisArcana;
import ru.enetoriator.praxis_arcana.gem.GemDefinition;

import java.util.LinkedHashMap;
import java.util.Map;

public record SyncGemsS2CPacket(Map<Identifier, GemDefinition> gems) implements CustomPacketPayload {

    public static final Type<SyncGemsS2CPacket> TYPE = new Type<>(PraxisArcana.id("sync_gems"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SyncGemsS2CPacket> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.map(LinkedHashMap::new, Identifier.STREAM_CODEC, GemDefinition.STREAM_CODEC),
                    SyncGemsS2CPacket::gems,
                    SyncGemsS2CPacket::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
