package ru.enetoriator.praxis_arcana.attribute;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import ru.enetoriator.praxis_arcana.PraxisArcana;

import java.util.ArrayList;
import java.util.List;

public final class ModAttributes {
    private static final List<Holder<Attribute>> ALL_ATTRIBUTES = new ArrayList<>();

    private ModAttributes() {}

    // --- Типы урона ---
    public static final Holder<Attribute> PHYSICAL_DAMAGE = register("physical_damage", 0.0, 0.0, 1024.0);
    public static final Holder<Attribute> MAGIC_DAMAGE = register("magic_damage", 0.0, 0.0, 1024.0);
    public static final Holder<Attribute> DIVINE_DAMAGE = register("divine_damage", 0.0, 0.0, 1024.0);
    public static final Holder<Attribute> VOID_DAMAGE = register("void_damage", 0.0, 0.0, 1024.0);

    // --- Сопротивления по типам урона ---
    public static final Holder<Attribute> PHYSICAL_RESISTANCE = register("physical_resistance", 0.0, -100.0, 100.0);
    public static final Holder<Attribute> MAGIC_RESISTANCE = register("magic_resistance", 0.0, -100.0, 100.0);
    public static final Holder<Attribute> DIVINE_RESISTANCE = register("divine_resistance", 0.0, -100.0, 100.0);
    public static final Holder<Attribute> VOID_RESISTANCE = register("void_resistance", 0.0, -100.0, 100.0);

    // --- Боевые характеристики ---
    public static final Holder<Attribute> ARMOR_PENETRATION = register("armor_penetration", 0.0, 0.0, 1024.0);
    public static final Holder<Attribute> CRIT_CHANCE = register("crit_chance", 0.05, 0.0, 1.0);
    public static final Holder<Attribute> CRIT_DAMAGE = register("crit_damage", 1.5, 1.0, 10.0);
    public static final Holder<Attribute> LIFESTEAL = register("lifesteal", 0.0, 0.0, 1.0);
    public static final Holder<Attribute> DODGE_CHANCE = register("dodge_chance", 0.0, 0.0, 0.80);
    public static final Holder<Attribute> COOLDOWN_REDUCTION = register("cooldown_reduction", 0.0, 0.0, 0.75);

    private static Holder<Attribute> register(String path, double defaultValue, double minValue, double maxValue) {
        Attribute attribute = new RangedAttribute(
                "attribute.name." + PraxisArcana.MOD_ID + "." + path,
                defaultValue,
                minValue,
                maxValue
        ).setSyncable(true);

        Holder<Attribute> holder = Registry.registerForHolder(
                BuiltInRegistries.ATTRIBUTE,
                PraxisArcana.id(path),
                attribute
        );
        ALL_ATTRIBUTES.add(holder);
        return holder;
    }

    public static void registerToBuilder(AttributeSupplier.Builder builder) {
        for (Holder<Attribute> attibute : ALL_ATTRIBUTES) {
            builder.add(attibute);
        }
    }

    public static void initialize() {
        PraxisArcana.LOGGER.info("[ModAttributes] Зарегистрировано {} боевых атрибутов.", ALL_ATTRIBUTES.size());
    }
}
