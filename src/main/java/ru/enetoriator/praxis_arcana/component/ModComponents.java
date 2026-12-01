package ru.enetoriator.praxis_arcana.component;

import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import ru.enetoriator.praxis_arcana.PraxisArcana;
import ru.enetoriator.praxis_arcana.gem.GemData;

public final class ModComponents {

    public static final DataComponentType<GemData> GEM_DATA = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            PraxisArcana.id("gem_data"),
            DataComponentType.<GemData>builder()
                    .persistent(GemData.CODEC)
                    .networkSynchronized(GemData.STREAM_CODEC)
                    .build()
    );

    private ModComponents() {}

    public static void initialize() {
        PraxisArcana.LOGGER.info("[ModComponents] Praxis Arcana Components are registered.");
    }
}
