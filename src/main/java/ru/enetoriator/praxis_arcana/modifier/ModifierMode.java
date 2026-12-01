package ru.enetoriator.praxis_arcana.modifier;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

import java.util.Locale;
import java.util.function.IntFunction;

public enum ModifierMode implements StringRepresentable {
    FLAT(AttributeModifier.Operation.ADD_VALUE),
    PERCENT(AttributeModifier.Operation.ADD_MULTIPLIED_BASE)
    ;

    public static final Codec<ModifierMode> CODEC = StringRepresentable.fromEnum(ModifierMode::values);

    private static final IntFunction<ModifierMode> BY_ID = ByIdMap.continuous(
            ModifierMode::ordinal,
            values(),
            ByIdMap.OutOfBoundsStrategy.ZERO
    );

    public static final StreamCodec<ByteBuf, ModifierMode> STREAM_CODEC =
            ByteBufCodecs.idMapper(BY_ID, ModifierMode::ordinal);

    private final String serializedName;
    private final AttributeModifier.Operation operation;

    ModifierMode(AttributeModifier.Operation operation) {
        this.serializedName = this.name().toLowerCase(Locale.ROOT);
        this.operation = operation;
    }

    @Override
    public String getSerializedName() {
        return this.serializedName;
    }

    public AttributeModifier.Operation getOperation() {
        return this.operation;
    }
}
