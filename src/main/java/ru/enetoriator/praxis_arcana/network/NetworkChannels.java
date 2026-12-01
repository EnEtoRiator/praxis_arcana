package ru.enetoriator.praxis_arcana.network;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

public final class NetworkChannels {

    @FunctionalInterface
    public interface ServerPacketHandler<T extends CustomPacketPayload> {
        void handle(T payload, ServerPlayer player);
    }

    private NetworkChannels() {}

    public static <T extends CustomPacketPayload> void registerS2C(
            CustomPacketPayload.Type<T> type,
            StreamCodec<? super RegistryFriendlyByteBuf, T> codec
    ) {
        PayloadTypeRegistry.clientboundPlay().register(type, codec);
    }

    public static <T extends CustomPacketPayload> void registerC2S(
            CustomPacketPayload.Type<T> type,
            StreamCodec<? super RegistryFriendlyByteBuf, T> codec
    ) {
        PayloadTypeRegistry.serverboundPlay().register(type, codec);
    }

    public static <T extends CustomPacketPayload> void registerC2SWithHandler(
            CustomPacketPayload.Type<T> type,
            StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
            ServerPacketHandler<T> handler
    ) {
        registerC2S(type, codec);
        ServerPlayNetworking.registerGlobalReceiver(
                type,
                (payload, context) -> context.server().execute(() ->
                        handler.handle(payload, context.player())
                )
        );
    }
}