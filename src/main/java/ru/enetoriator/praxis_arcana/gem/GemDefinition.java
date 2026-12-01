package ru.enetoriator.praxis_arcana.gem;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.StringRepresentable;
import ru.enetoriator.praxis_arcana.modifier.ModifierAmount;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.IntFunction;

public record GemDefinition(
        Identifier id,
        GemCategory category,
        int color,
        boolean ancient,
        Map<Identifier, ModifierAmount> buffs,
        Map<Identifier, ModifierAmount> debuffs
) {

    public static Codec<GemDefinition> fileCodec(Identifier defaultId) {
        return RecordCodecBuilder.create(instance -> instance.group(
                Identifier.CODEC.optionalFieldOf("id", defaultId)
                        .forGetter(GemDefinition::id),
                GemCategory.CODEC.optionalFieldOf("category", GemCategory.PRIMAL)
                        .forGetter(GemDefinition::category),
                Codec.INT.optionalFieldOf("color", 0xFFFFFF)
                        .forGetter(GemDefinition::color),
                Codec.BOOL.optionalFieldOf("ancient")
                        .forGetter(def -> Optional.of(def.ancient())),
                Codec.unboundedMap(Identifier.CODEC, ModifierAmount.CODEC).optionalFieldOf("buffs", Map.of())
                        .forGetter(GemDefinition::buffs),
                Codec.unboundedMap(Identifier.CODEC, ModifierAmount.CODEC).optionalFieldOf("debuffs", Map.of())
                        .forGetter(GemDefinition::debuffs)
        ).apply(instance, (id, category, color, ancientOpt, buffs, debuffs) ->
                new GemDefinition(
                        id,
                        category,
                        color,
                        ancientOpt.orElse(category != GemCategory.MIXED),
                        buffs,
                        debuffs
                )
        ));
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, GemDefinition> STREAM_CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC, GemDefinition::id,
            GemCategory.STREAM_CODEC, GemDefinition::category,
            ByteBufCodecs.INT, GemDefinition::color,
            ByteBufCodecs.BOOL, GemDefinition::ancient,
            ByteBufCodecs.map(HashMap::new, Identifier.STREAM_CODEC, ModifierAmount.STREAM_CODEC), GemDefinition::buffs,
            ByteBufCodecs.map(HashMap::new, Identifier.STREAM_CODEC, ModifierAmount.STREAM_CODEC), GemDefinition::debuffs,
            GemDefinition::new
    );

    public ModifierAmount computeBuff(ModifierAmount base, GemQuality quality, double resonanceBonus) {
        return computeBuff(base, quality, GemCutTier.RAW, resonanceBonus);
    }

    public ModifierAmount computeBuff(ModifierAmount base, GemQuality quality, GemCutTier cutTier, double resonanceBonus) {
        double mult = quality.getBuffMultiplier() * cutTier.getEfficiencyMultiplier() * (1.0 + resonanceBonus);
        return new ModifierAmount(Math.abs(base.value()) * mult, base.mode());
    }

    public ModifierAmount computeDebuff(ModifierAmount base, GemQuality quality) {
        return new ModifierAmount(Math.abs(base.value()) * quality.getDebuffMultiplier(), base.mode());
    }

    public enum GemCategory implements StringRepresentable {
        PRIMAL,
        SIN,
        MIXED;

        public static final Codec<GemCategory> CODEC = StringRepresentable.fromEnum(GemCategory::values);
        private static final IntFunction<GemCategory> BY_ID = ByIdMap.continuous(
                GemCategory::ordinal,
                values(),
                ByIdMap.OutOfBoundsStrategy.ZERO
        );

        public static final StreamCodec<ByteBuf, GemCategory> STREAM_CODEC =
                ByteBufCodecs.idMapper(BY_ID, GemCategory::ordinal);

        private final String serializedName;

        GemCategory() {
            this.serializedName = this.name().toLowerCase(Locale.ROOT);
        }

        @Override
        public String getSerializedName() {
            return this.serializedName;
        }
    }
}