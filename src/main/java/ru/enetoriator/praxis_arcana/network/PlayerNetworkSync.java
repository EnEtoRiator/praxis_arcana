package ru.enetoriator.praxis_arcana.network;

import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import ru.enetoriator.praxis_arcana.aspect.ArcanaHelper;
import ru.enetoriator.praxis_arcana.gem.GemManager;
import ru.enetoriator.praxis_arcana.network.warp.SyncWarpS2CPacket;
import ru.enetoriator.praxis_arcana.skill.SkillAttributeHandler;
import ru.enetoriator.praxis_arcana.skill.SkillTreeManager;
import ru.enetoriator.praxis_arcana.warp.WarpManager;

public final class PlayerNetworkSync {

    private PlayerNetworkSync() {}

    public static void register() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                syncFullState(handler.getPlayer(), true)
        );

        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) ->
                syncFullState(newPlayer, false)
        );
    }

    public static void syncFullState(ServerPlayer player, boolean includeRegistries) {
        if (includeRegistries) {
            SkillTreeManager.syncToPlayer(player);
            GemManager.syncToPlayer(player);
        }
        SkillAttributeHandler.recalculate(player);
        ArcanaHelper.syncToClient(player);
        ServerPlayNetworking.send(player, new SyncWarpS2CPacket(WarpManager.getWarp(player)));
    }
}