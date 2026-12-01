package ru.enetoriator.praxis_arcana.aspect;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import ru.enetoriator.praxis_arcana.attachment.ModAttachments;
import ru.enetoriator.praxis_arcana.attachment.PlayerArcanaData;
import ru.enetoriator.praxis_arcana.modifier.ModModifiers;
import ru.enetoriator.praxis_arcana.modifier.ModifierHelper;
import ru.enetoriator.praxis_arcana.network.aspect.SpawnAspectOrbS2CPacket;
import ru.enetoriator.praxis_arcana.network.SyncArcanaDataS2CPacket;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;

public final class ArcanaHelper {

    private ArcanaHelper() {}

    private static final Map<UUID, Map<Aspect, Long>> LAST_ORB_TICK = new ConcurrentHashMap<>();
    private static final Map<UUID, Double> ASPECT_FRACTIONAL_BUFFER = new ConcurrentHashMap<>();
    private static final long ORB_COOLDOWN_TICKS = 4L;

    public static PlayerArcanaData getData(ServerPlayer player) {
        return player.getAttachedOrCreate(ModAttachments.ARCANA_DATA);
    }

    public static void syncToClient(ServerPlayer player) {
        syncToClient(player, getData(player));
    }

    private static void syncToClient(ServerPlayer player, PlayerArcanaData data) {
        ServerPlayNetworking.send(player, new SyncArcanaDataS2CPacket(data));
    }

    public static void updateData(ServerPlayer player, UnaryOperator<PlayerArcanaData> updater) {
        PlayerArcanaData current = getData(player);
        PlayerArcanaData updated = updater.apply(current);
        if (!updated.equals(current)) {
            player.setAttached(ModAttachments.ARCANA_DATA, updated);
            syncToClient(player, updated);
        }
    }

    /**
     * Adds and aspect to player, update soul maturity, and send visual orb packet.
     */
    public static void grantAspect(ServerPlayer player, Aspect aspect, int amount, Vec3 sourcePos) {
        if (amount <= 0) return;

        double scaled = ModifierHelper.apply(player, ModModifiers.ASPECT_GAIN, amount);
        double buffered = ASPECT_FRACTIONAL_BUFFER.getOrDefault(player.getUUID(), 0.0) + scaled;
        final int finalAmount = (int) Math.floor(buffered);
        ASPECT_FRACTIONAL_BUFFER.put(player.getUUID(), buffered - finalAmount);

        if (finalAmount <= 0) return;

        updateData(player, data -> {
            PlayerArcanaData next = data.withAspectAdded(aspect, finalAmount);

            if (aspect != ModAspects.MORTUUS) {
                float maturityGain = Math.min(0.05f, finalAmount * 0.005f);
                next = next.withSoulMaturity(next.soulMaturity() + maturityGain);
            }
            return next;
        });

        long now = player.level().getGameTime();
        Map<Aspect, Long> playerCooldowns = LAST_ORB_TICK.computeIfAbsent(player.getUUID(), id -> new ConcurrentHashMap<>());
        Long lastTick = playerCooldowns.get(aspect);
        if (lastTick == null || now - lastTick >= ORB_COOLDOWN_TICKS) {
            playerCooldowns.put(aspect, now);
            ServerPlayNetworking.send(player, new SpawnAspectOrbS2CPacket(sourcePos, aspect, finalAmount));
        }
    }

    /**
     * Try to spent map of aspects. If success return true else false.
     */
    public static boolean trySpendAspects(ServerPlayer player, Map<Aspect, Integer> cost) {
        PlayerArcanaData current = getData(player);
        if (!current.canAfford(cost)) return false;

        updateData(player, data -> data.withAspectSpent(cost));
        return true;
    }

    /**
     * If first created item return true else false.
     */
    public static boolean tryDiscoverItem(ServerPlayer player, Identifier itemId) {
        PlayerArcanaData current = getData(player);
        if (current.discoveredItems().contains(itemId)) return false;

        updateData(player, data -> data.withItemDiscovered(itemId));
        return true;
    }
}
