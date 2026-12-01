package ru.enetoriator.praxis_arcana.network.aspect;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;
import ru.enetoriator.praxis_arcana.PraxisArcana;
import ru.enetoriator.praxis_arcana.aspect.Aspect;

public record SpawnAspectOrbS2CPacket(
        double x,
        double y,
        double z,
        Aspect aspect,
        int amount
    ) implements CustomPacketPayload
{
    public static final Type<SpawnAspectOrbS2CPacket> TYPE = new Type<>(PraxisArcana.id("spawn_aspect_orb"));

    public static final StreamCodec<ByteBuf, SpawnAspectOrbS2CPacket> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, SpawnAspectOrbS2CPacket::x,
            ByteBufCodecs.DOUBLE, SpawnAspectOrbS2CPacket::y,
            ByteBufCodecs.DOUBLE, SpawnAspectOrbS2CPacket::z,
            Aspect.STREAM_CODEC, SpawnAspectOrbS2CPacket::aspect,
            ByteBufCodecs.VAR_INT, SpawnAspectOrbS2CPacket::amount,
            SpawnAspectOrbS2CPacket::new
    );

    public SpawnAspectOrbS2CPacket(Vec3 pos, Aspect aspect, int amount) {
        this(pos.x, pos.y, pos.z, aspect, amount);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
