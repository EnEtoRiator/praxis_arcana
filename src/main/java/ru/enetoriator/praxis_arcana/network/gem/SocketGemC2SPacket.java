package ru.enetoriator.praxis_arcana.network.gem;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import ru.enetoriator.praxis_arcana.PraxisArcana;
import ru.enetoriator.praxis_arcana.aspect.ArcanaHelper;
import ru.enetoriator.praxis_arcana.attachment.PlayerArcanaData;
import ru.enetoriator.praxis_arcana.item.ArcanaGemItem;
import ru.enetoriator.praxis_arcana.skill.SkillAttributeHandler;
import ru.enetoriator.praxis_arcana.skill.SkillNode;
import ru.enetoriator.praxis_arcana.skill.SkillTreeManager;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public record SocketGemC2SPacket(Identifier nodeId, int inventorySlot) implements CustomPacketPayload {

    public static final Type<SocketGemC2SPacket> TYPE = new Type<>(PraxisArcana.id("socket_gem"));

    public static final StreamCodec<ByteBuf, SocketGemC2SPacket> STREAM_CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC, SocketGemC2SPacket::nodeId,
            ByteBufCodecs.VAR_INT, SocketGemC2SPacket::inventorySlot,
            SocketGemC2SPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(SocketGemC2SPacket payload, ServerPlayer player) {
        SkillNode node = SkillTreeManager.getNode(payload.nodeId());
        if (node == null || node.nodeType() != SkillNode.NodeType.SOCKET) {
            return;
        }

        PlayerArcanaData data = ArcanaHelper.getData(player);
        if (!data.unlockedNodes().contains(node.id())) {
            return;
        }

        ItemStack existingGem = data.socketedGems().getOrDefault(node.id(), ItemStack.EMPTY);

        // Режим извлечения камня из гнезда
        if (payload.inventorySlot() < 0) {
            if (existingGem.isEmpty()) return;

            returnGemToPlayer(player, existingGem.copy());
            updateSocketMap(player, node.id(), ItemStack.EMPTY);
            SkillAttributeHandler.recalculate(player);
            return;
        }

        // Режим вставки / замены камня из инвентаря
        int slot = payload.inventorySlot();
        if (slot >= player.getInventory().getContainerSize()) return;

        ItemStack stackInSlot = player.getInventory().getItem(slot);
        if (stackInSlot.isEmpty() || !(stackInSlot.getItem() instanceof ArcanaGemItem)) {
            return;
        }

        ItemStack toSocket = stackInSlot.copyWithCount(1);
        stackInSlot.shrink(1);

        if (!existingGem.isEmpty()) {
            returnGemToPlayer(player, existingGem.copy());
        }

        updateSocketMap(player, node.id(), toSocket);
        SkillAttributeHandler.recalculate(player);
    }

    private static void updateSocketMap(ServerPlayer player, Identifier nodeId, ItemStack newGem) {
        ArcanaHelper.updateData(player, data -> {
            Map<Identifier, ItemStack> updated = new HashMap<>(data.socketedGems());
            if (newGem.isEmpty()) {
                updated.remove(nodeId);
            } else {
                updated.put(nodeId, newGem);
            }
            return new PlayerArcanaData(
                    data.aspects(),
                    data.unlockedNodes(),
                    updated.isEmpty() ? Map.of() : Collections.unmodifiableMap(updated),
                    data.unlockedRecipes(),
                    data.discoveredItems(),
                    data.visitedBiomes(),
                    data.soulMaturity(),
                    data.warp()
            );
        });
    }

    private static void returnGemToPlayer(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty()) return;
        if (!player.getInventory().add(stack) && !stack.isEmpty()) {
            ItemEntity drop = new ItemEntity(
                    player.level(),
                    player.getX(),
                    player.getEyeY() - 0.3,
                    player.getZ(),
                    stack
            );
            drop.setPickUpDelay(20);
            player.level().addFreshEntity(drop);
        }
    }
}