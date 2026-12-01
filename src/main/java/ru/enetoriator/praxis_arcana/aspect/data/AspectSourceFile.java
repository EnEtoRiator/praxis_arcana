package ru.enetoriator.praxis_arcana.aspect.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import ru.enetoriator.praxis_arcana.aspect.Aspect;

import java.util.Map;
import java.util.Optional;

public record AspectSourceFile(
        Optional<Aspect> aspect,
        boolean replace,
        Map<String, AspectSourceRule> blocks,
        Map<String, AspectSourceRule> entities
) {
    public static final Codec<AspectSourceFile> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Aspect.CODEC.optionalFieldOf("aspect")
                    .forGetter(AspectSourceFile::aspect),
            Codec.BOOL.optionalFieldOf("replace", false)
                    .forGetter(AspectSourceFile::replace),
            Codec.unboundedMap(Codec.STRING, AspectSourceRule.CODEC)
                    .optionalFieldOf("blocks", Map.of())
                    .forGetter(AspectSourceFile::blocks),
            Codec.unboundedMap(Codec.STRING, AspectSourceRule.CODEC)
                    .optionalFieldOf("entities", Map.of())
                    .forGetter(AspectSourceFile::entities)
    ).apply(instance, AspectSourceFile::new));
}
