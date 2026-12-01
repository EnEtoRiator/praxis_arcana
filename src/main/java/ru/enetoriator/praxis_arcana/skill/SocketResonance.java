package ru.enetoriator.praxis_arcana.skill;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

import java.util.List;

public record SocketResonance(List<Identifier> gems, double bonusMultiplier) {

    public static final Codec<SocketResonance> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.listOf().optionalFieldOf("gems", List.of()).forGetter(SocketResonance::gems),
            Codec.DOUBLE.optionalFieldOf("bonus_multiplier", 0.40).forGetter(SocketResonance::bonusMultiplier)
    ).apply(instance, SocketResonance::new));

    public static final StreamCodec<ByteBuf, SocketResonance> STREAM_CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()), SocketResonance::gems,
            ByteBufCodecs.DOUBLE, SocketResonance::bonusMultiplier,
            SocketResonance::new
    );

    public boolean matches(Identifier gemId) {
        return this.gems.contains(gemId);
    }
}
