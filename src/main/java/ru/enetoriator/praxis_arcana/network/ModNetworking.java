package ru.enetoriator.praxis_arcana.network;

import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import ru.enetoriator.praxis_arcana.PraxisArcana;
import ru.enetoriator.praxis_arcana.aspect.ArcanaHelper;
import ru.enetoriator.praxis_arcana.attachment.ModAttachments;
import ru.enetoriator.praxis_arcana.attachment.PlayerArcanaData;
import ru.enetoriator.praxis_arcana.gem.GemManager;
import ru.enetoriator.praxis_arcana.network.aspect.SpawnAspectOrbS2CPacket;
import ru.enetoriator.praxis_arcana.network.gem.SyncGemsS2CPacket;
import ru.enetoriator.praxis_arcana.network.gem.SocketGemC2SPacket;
import ru.enetoriator.praxis_arcana.network.skill.SyncSkillTreeS2CPacket;
import ru.enetoriator.praxis_arcana.network.skill.UnlockSkillNodeC2SPacket;
import ru.enetoriator.praxis_arcana.network.warp.SyncWarpS2CPacket;
import ru.enetoriator.praxis_arcana.skill.SkillAttributeHandler;
import ru.enetoriator.praxis_arcana.skill.SkillTreeManager;

public final class ModNetworking {

    private ModNetworking() {}

    public static void initialize() {

        // S2C packets
        PayloadTypeRegistry.clientboundPlay().register(SyncArcanaDataS2CPacket.TYPE, SyncArcanaDataS2CPacket.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SpawnAspectOrbS2CPacket.TYPE, SpawnAspectOrbS2CPacket.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SyncSkillTreeS2CPacket.TYPE, SyncSkillTreeS2CPacket.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SyncGemsS2CPacket.TYPE, SyncGemsS2CPacket.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SyncWarpS2CPacket.TYPE, SyncWarpS2CPacket.STREAM_CODEC);
        // C2S packets
        PayloadTypeRegistry.serverboundPlay().register(UnlockSkillNodeC2SPacket.TYPE, UnlockSkillNodeC2SPacket.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SocketGemC2SPacket.TYPE, SocketGemC2SPacket.STREAM_CODEC);

        ServerPlayerEvents.COPY_FROM.register((oldPlayer, newPlayer, alive) -> {
            PlayerArcanaData oldData = ArcanaHelper.getData(oldPlayer);
            PlayerArcanaData transferred = alive ? oldData : oldData.withWarp(0.0f);
            newPlayer.setAttached(ModAttachments.ARCANA_DATA, transferred);
        });

        ServerPlayConnectionEvents.JOIN.register((listener, sender, server) -> {
            ServerPlayer player = listener.getPlayer();

            SkillTreeManager.syncToPlayer(player);
            SkillAttributeHandler.recalculate(player);
            ArcanaHelper.syncToClient(player);
            GemManager.syncToPlayer(player);
        });

        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            if (!alive) {
                ArcanaHelper.updateData(newPlayer, data -> data.withWarp(0.0f));
            }
            SkillAttributeHandler.recalculate(newPlayer);
            ArcanaHelper.syncToClient(newPlayer);
            if (!alive) {
                newPlayer.setHealth(newPlayer.getMaxHealth());
            } else {
                newPlayer.setHealth(Math.min(oldPlayer.getHealth(), newPlayer.getMaxHealth()));
            }
        });

        ServerPlayNetworking.registerGlobalReceiver(
                UnlockSkillNodeC2SPacket.TYPE,
                (payload, context) -> context.server().execute(() ->  UnlockSkillNodeC2SPacket.handleServer(payload, context.player()) )

        );

        ServerPlayNetworking.registerGlobalReceiver(
                SocketGemC2SPacket.TYPE,
                (payload, context) -> context.server().execute(() ->
                        SocketGemC2SPacket.handleServer(payload, context.player())
                )
        );

        PraxisArcana.LOGGER.info("[ModNetworking] Network channels of Praxis Arcana registered.");
    }
}
