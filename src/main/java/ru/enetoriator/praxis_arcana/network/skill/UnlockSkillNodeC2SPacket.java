package ru.enetoriator.praxis_arcana.network.skill;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import ru.enetoriator.praxis_arcana.PraxisArcana;
import ru.enetoriator.praxis_arcana.aspect.ArcanaHelper;
import ru.enetoriator.praxis_arcana.attachment.PlayerArcanaData;
import ru.enetoriator.praxis_arcana.skill.SkillAttributeHandler;
import ru.enetoriator.praxis_arcana.skill.SkillNode;
import ru.enetoriator.praxis_arcana.skill.SkillTreeManager;

public record UnlockSkillNodeC2SPacket(Identifier nodeId) implements CustomPacketPayload {

    public static final Type<UnlockSkillNodeC2SPacket> TYPE = new Type<>(PraxisArcana.id("unlock_skill_node"));

    public static final StreamCodec<RegistryFriendlyByteBuf, UnlockSkillNodeC2SPacket> STREAM_CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC,
            UnlockSkillNodeC2SPacket::nodeId,
            UnlockSkillNodeC2SPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(UnlockSkillNodeC2SPacket packet, ServerPlayer player) {
        PraxisArcana.LOGGER.info("[UnlockSkillNode] Сервер получил запрос на узел {} от {}",
                packet.nodeId(), player.getName().getString());
        SkillNode node = SkillTreeManager.getNode(packet.nodeId());
        if (node == null) return;

        PlayerArcanaData data = ArcanaHelper.getData(player);
        if (!SkillTreeManager.canUnlock(data, node)) return;

        if (!ArcanaHelper.trySpendAspects(player, node.cost())) return;

        ArcanaHelper.updateData(player, d -> d.withNodeUnlocked(node.id()));
        SkillAttributeHandler.recalculate(player);

        player.level().playSound(
                null,
                player.getX(), player.getY(), player.getZ(),
                SoundEvents.ENCHANTMENT_TABLE_USE,
                SoundSource.PLAYERS,
                0.7f,
                1.2f
        );
    }
}
