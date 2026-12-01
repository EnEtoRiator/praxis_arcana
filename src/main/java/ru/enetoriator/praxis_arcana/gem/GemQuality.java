package ru.enetoriator.praxis_arcana.gem;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;
import java.util.function.IntFunction;

public enum GemQuality implements StringRepresentable {
    CRUDE(0.80, 1.25, ChatFormatting.GRAY),
    FACETED(1.20, 0.90, ChatFormatting.AQUA),
    JEWELED(1.60, 0.60, ChatFormatting.GOLD)
    ;

    public static final Codec<GemQuality> CODEC = StringRepresentable.fromEnum(GemQuality::values);

    private static final IntFunction<GemQuality> BY_ID = ByIdMap.continuous(
            GemQuality::ordinal,
            values(),
            ByIdMap.OutOfBoundsStrategy.ZERO
    );

    public static final StreamCodec<ByteBuf, GemQuality> STREAM_CODEC =
            ByteBufCodecs.idMapper(BY_ID, GemQuality::ordinal);

    private final String serializedName;
    private final double buffMultiplier;
    private final double debuffMultiplier;
    private final ChatFormatting textColor;

    GemQuality(double buffMultiplier, double debuffMultiplier, ChatFormatting textColor) {
        this.serializedName = this.name().toLowerCase(Locale.ROOT);
        this.buffMultiplier = buffMultiplier;
        this.debuffMultiplier = debuffMultiplier;
        this.textColor = textColor;
    }

    @Override
    public String getSerializedName() {
        return this.serializedName;
    }

    public double getBuffMultiplier() {
        return this.buffMultiplier;
    }

    public double getDebuffMultiplier() {
        return this.debuffMultiplier;
    }

    public ChatFormatting getTextColor() {
        return this.textColor;
    }

    public String translationKey() {
        return "gem_quality.praxis_arcana." + this.serializedName;
    }
}