package ru.enetoriator.praxis_arcana.gem;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import ru.enetoriator.praxis_arcana.PraxisArcana;
import ru.enetoriator.praxis_arcana.aspect.Aspect;
import ru.enetoriator.praxis_arcana.modifier.ModifierAmount;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public record GemData(
        Identifier id,
        GemQuality quality,
        GemCutTier cutTier,
        Map<Aspect, Integer> infusedAspects,
        Map<Identifier, ModifierAmount> customBuffs,
        Optional<Integer> customColor
) {

    public static final Identifier MIXED_GEM_ID = PraxisArcana.id("mixed");
    public static final GemData DEFAULT = new GemData(PraxisArcana.id("ignis"), GemQuality.CRUDE);

    public GemData(Identifier id, GemQuality quality) {
        this(id, quality, GemCutTier.RAW, Map.of(), Map.of(), Optional.empty());
    }

    public static final Codec<GemData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.fieldOf("gem")
                    .forGetter(GemData::id),
            GemQuality.CODEC.optionalFieldOf("quality", GemQuality.CRUDE)
                    .forGetter(GemData::quality),
            GemCutTier.CODEC.optionalFieldOf("cut_tier", GemCutTier.RAW)
                    .forGetter(GemData::cutTier),
            Codec.unboundedMap(Aspect.CODEC, Codec.INT).optionalFieldOf("infused_aspects", Map.of())
                    .forGetter(GemData::infusedAspects),
            Codec.unboundedMap(Identifier.CODEC, ModifierAmount.CODEC).optionalFieldOf("custom_buffs", Map.of())
                    .forGetter(GemData::customBuffs),
            Codec.INT.optionalFieldOf("custom_color")
                    .forGetter(GemData::customColor)
    ).apply(instance, GemData::fromCodec));

    public static final StreamCodec<RegistryFriendlyByteBuf, GemData> STREAM_CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC, GemData::id,
            GemQuality.STREAM_CODEC, GemData::quality,
            GemCutTier.STREAM_CODEC, GemData::cutTier,
            ByteBufCodecs.map(HashMap::new, Aspect.STREAM_CODEC, ByteBufCodecs.VAR_INT), GemData::infusedAspects,
            ByteBufCodecs.map(HashMap::new, Identifier.STREAM_CODEC, ModifierAmount.STREAM_CODEC), GemData::customBuffs,
            ByteBufCodecs.optional(ByteBufCodecs.INT), GemData::customColor,
            GemData::fromCodec
    );

    private static GemData fromCodec(
            Identifier id,
            GemQuality quality,
            GemCutTier cutTier,
            Map<Aspect, Integer> infusedAspects,
            Map<Identifier, ModifierAmount> customBuffs,
            Optional<Integer> customColor
    ) {
        return new GemData(
                id,
                quality,
                cutTier,
                infusedAspects.isEmpty() ? Map.of() : Collections.unmodifiableMap(new HashMap<>(infusedAspects)),
                customBuffs.isEmpty() ? Map.of() : Collections.unmodifiableMap(new HashMap<>(customBuffs)),
                customColor
        );
    }

    public boolean isMixed() {
        return MIXED_GEM_ID.equals(this.id) || !this.customBuffs.isEmpty() || !this.infusedAspects.isEmpty();
    }

    public int resolveColor(int fallbackColor) {
        if (this.customColor.isPresent()) {
            return this.customColor.get() & 0xFFFFFF;
        }
        if (!this.infusedAspects.isEmpty()) {
            return blendAspectColors(this.infusedAspects);
        }
        return fallbackColor & 0xFFFFFF;
    }

    public static int blendAspectColors(Map<Aspect, Integer> aspects) {
        if (aspects.isEmpty()) return 0xA855F7;
        long r = 0;
        long g = 0;
        long b = 0;
        long totalWeight = 0;

        for (Map.Entry<Aspect, Integer> entry : aspects.entrySet()) {
            int weight = Math.max(1, entry.getValue());
            int rgb = entry.getKey().color();
            r += (long) ((rgb >> 16) & 0xFF) * weight;
            g += (long) ((rgb >> 8) & 0xFF) * weight;
            b += (long) (rgb & 0xFF) * weight;
            totalWeight += weight;
        }

        if (totalWeight <= 0) return 0xA855F7;
        int avgR = (int) (r / totalWeight);
        int avgG = (int) (g / totalWeight);
        int avgB = (int) (b / totalWeight);
        return (avgR << 16) | (avgG << 8) | avgB;
    }
}