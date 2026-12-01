package ru.enetoriator.praxis_arcana.item;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import ru.enetoriator.praxis_arcana.PraxisArcana;

import java.util.function.Function;

public final class ModItems {

    public static final ArcanaGemItem ARCANA_GEM = registerItem(
            "arcana_gem",
            new Item.Properties(),
            ArcanaGemItem::new
    );

    private ModItems() {}

    private static <T extends Item> T registerItem(String name, Item.Properties properties, Function<Item.Properties, T> factory) {
        Identifier id = PraxisArcana.id(name);
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id);
        properties.setId(key);
        T item = factory.apply(properties);
        return Registry.register(BuiltInRegistries.ITEM, id, item);
    }

    public static void initialize() {
        PraxisArcana.LOGGER.info("[ModItems] Praxis Arcana items are registered.");
    }
}
