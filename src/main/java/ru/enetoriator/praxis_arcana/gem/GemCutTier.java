package ru.enetoriator.praxis_arcana.gem;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;
import java.util.function.IntFunction;

public enum GemCutTier implements StringRepresentable {
    RAW(1.0, 4, 4),
    PLAYER(0.72, 2, 1),
    MASTER(1.0, 3, 2);

    public static final Codec<GemCutTier> CODEC = StringRepresentable.fromEnum(GemCutTier::values);

    private static final IntFunction<GemCutTier> BY_ID = ByIdMap.continuous(
            GemCutTier::ordinal,
            values(),
            ByIdMap.OutOfBoundsStrategy.ZERO
    );

    public static final StreamCodec<ByteBuf, GemCutTier> STREAM_CODEC =
            ByteBufCodecs.idMapper(BY_ID, GemCutTier::ordinal);

    private final String serializedName;
    private final double efficiencyMultiplier;
    private final int maxFacetedBuffs;
    private final int maxJeweledBuffs;

    GemCutTier(double efficiencyMultiplier, int maxFacetedBuffs, int maxJeweledBuffs) {
        this.serializedName = this.name().toLowerCase(Locale.ROOT);
        this.efficiencyMultiplier = efficiencyMultiplier;
        this.maxFacetedBuffs = maxFacetedBuffs;
        this.maxJeweledBuffs = maxJeweledBuffs;
    }

    public double getEfficiencyMultiplier() {
        return this.efficiencyMultiplier;
    }

    public int getMaxSurvivingBuffs(GemQuality targetQuality) {
        return switch (targetQuality) {
            case CRUDE -> 4;
            case FACETED -> this.maxFacetedBuffs;
            case JEWELED -> this.maxJeweledBuffs;
        };
    }

    @Override
    public String getSerializedName() {
        return this.serializedName;
    }
}