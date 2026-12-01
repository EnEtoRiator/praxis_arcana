package ru.enetoriator.praxis_arcana.aspect.data;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public record AspectSourceRule(
        float chance,
        int minAmount,
        int maxAmount,
        boolean allowSilkTouch
) {

    private static final Codec<AspectSourceRule> FULL_CODEC = RecordCodecBuilder.create(
            instance -> instance.group(
                    Codec.floatRange(0.0f, 1.0f)
                            .fieldOf("chance")
                            .forGetter(AspectSourceRule::chance),
                    Codec.intRange(1, 64)
                            .optionalFieldOf("amount", 1)
                            .forGetter(AspectSourceRule::minAmount),
                    Codec.intRange(1, 64)
                            .optionalFieldOf("max_amount", -1)
                            .forGetter(rule -> rule.maxAmount == rule.minAmount ? -1 : rule.maxAmount),
                    Codec.BOOL
                            .optionalFieldOf("allow_silk_touch", false)
                            .forGetter(AspectSourceRule::allowSilkTouch)
            ).apply(instance, AspectSourceRule::fromCodec)
    );

    public static final Codec<AspectSourceRule> CODEC = Codec.either(
            Codec.floatRange(0.0f, 1.0f),
            FULL_CODEC
    ).xmap(
            either -> either.map(
                    chance -> new AspectSourceRule(chance, 1, 1, false),
                    rule -> rule
            ),
            rule -> (rule.minAmount == 1 && rule.maxAmount == 1 && !rule.allowSilkTouch)
                ? Either.left(rule.chance)
                : Either.right(rule)
    );

    private static AspectSourceRule fromCodec(float chance, int amount, int maxAmount, boolean allowSilkTouch) {
        int resolvedMax = Math.max(maxAmount, amount);
        return new AspectSourceRule(chance, amount, resolvedMax, allowSilkTouch);
    }

}
