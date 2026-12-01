package ru.enetoriator.praxis_arcana.modifier;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.function.Function;

public record ModifierAmount(double value, ModifierMode mode) {

    private static final Codec<ModifierAmount> OBJECT_CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.DOUBLE.fieldOf("value").forGetter(ModifierAmount::value),
            ModifierMode.CODEC.optionalFieldOf("mode", ModifierMode.FLAT).forGetter(ModifierAmount::mode)
    ).apply(instance, ModifierAmount::new));

    private static final Codec<ModifierAmount> FLAT_NUMBER_CODEC = Codec.DOUBLE.xmap(
            v -> new ModifierAmount(v, ModifierMode.FLAT),
            ModifierAmount::value
    );

    private static final Codec<ModifierAmount> STRING_CODEC = Codec.STRING.comapFlatMap(
            ModifierAmount::parseString,
            amount -> amount.mode == ModifierMode.PERCENT
                    // Сиси писи (Java)
                ? (amount.value * 100.0) + "%"
                : String.valueOf(amount.value)
    );

    public static final Codec<ModifierAmount> CODEC = Codec.either(
            OBJECT_CODEC,
            Codec.either(STRING_CODEC, FLAT_NUMBER_CODEC)
    ).xmap(
            either -> either.map(Function.identity(), inner -> inner.map(Function.identity(), Function.identity())),
            Either::left
    );

    public static final StreamCodec<ByteBuf, ModifierAmount> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, ModifierAmount::value,
            ModifierMode.STREAM_CODEC, ModifierAmount::mode,
            ModifierAmount::new
    );

    public static ModifierAmount flat(double value) {
        return new ModifierAmount(value, ModifierMode.FLAT);
    }

    public static ModifierAmount percent(double fraction) {
        return new ModifierAmount(fraction, ModifierMode.PERCENT);
    }

    public ModifierAmount scaled(double multiplier) {
        return new ModifierAmount(this.value * multiplier, this.mode);
    }

    private static DataResult<ModifierAmount> parseString(String raw) {
        String trimmed = raw.trim();
        try {
            if (trimmed.endsWith("%")) {
                String numPart = trimmed.substring(0, trimmed.length() - 1).trim();
                double pct = Double.parseDouble(numPart);
                return DataResult.success(new ModifierAmount(pct / 100.0, ModifierMode.PERCENT));
            }
            return DataResult.success(new ModifierAmount(Double.parseDouble(trimmed), ModifierMode.FLAT));
        } catch (NumberFormatException e) {
            return DataResult.error(() -> "Incorrect modifier value: '" +  raw + "'");
        }
    }
}
