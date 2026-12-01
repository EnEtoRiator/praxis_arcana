package ru.enetoriator.praxis_arcana.aspect;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

public record Aspect(Identifier id, int color) {
    public static final Codec<Aspect> CODEC = ModAspects.REGISTRY.byNameCodec();
    public static final StreamCodec<ByteBuf, Aspect> STREAM_CODEC = ByteBufCodecs.idMapper(ModAspects.REGISTRY);

    public String translationKey() {
        return "aspect." + this.id.getNamespace() + "." + this.id.getPath();
    }
}