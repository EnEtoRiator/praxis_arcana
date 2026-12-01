package ru.enetoriator.praxis_arcana.modifier;

import net.fabricmc.fabric.api.event.registry.FabricRegistryBuilder;
import net.fabricmc.fabric.api.event.registry.RegistryAttribute;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import ru.enetoriator.praxis_arcana.PraxisArcana;
import ru.enetoriator.praxis_arcana.attribute.ModAttributes;

public final class ModModifiers {

    public static final ResourceKey<Registry<ArcanaModifier>> REGISTRY_RESOURCE_KEY =
            ResourceKey.createRegistryKey(PraxisArcana.id("modifiers"));

    public static final Registry<ArcanaModifier> REGISTRY =
            FabricRegistryBuilder.create(REGISTRY_RESOURCE_KEY)
                    .attribute(RegistryAttribute.SYNCED)
                    .buildAndRegister();

    // --- 1. Ванильные боевые и защитные атрибуты ---
    public static final ArcanaModifier ATTACK_DAMAGE = registerAttr("attack_damage", Attributes.ATTACK_DAMAGE);
    public static final ArcanaModifier ATTACK_SPEED = registerAttr("attack_speed", Attributes.ATTACK_SPEED);
    public static final ArcanaModifier MAX_HEALTH = registerAttr("max_health", Attributes.MAX_HEALTH);
    public static final ArcanaModifier ARMOR = registerAttr("armor", Attributes.ARMOR);
    public static final ArcanaModifier ARMOR_TOUGHNESS = registerAttr("armor_toughness", Attributes.ARMOR_TOUGHNESS);
    public static final ArcanaModifier KNOCKBACK_RESISTANCE = registerAttr("knockback_resistance", Attributes.KNOCKBACK_RESISTANCE);
    public static final ArcanaModifier SWEEPING_DAMAGE_RATIO = registerAttr("sweeping_damage_ratio", Attributes.SWEEPING_DAMAGE_RATIO);
    public static final ArcanaModifier EXPLOSION_KNOCKBACK_RESISTANCE = registerAttr("explosion_knockback_resistance", Attributes.EXPLOSION_KNOCKBACK_RESISTANCE);
    public static final ArcanaModifier BURNING_TIME = registerAttr("burning_time", Attributes.BURNING_TIME);

    // --- 2. Ванильные атрибуты инструментов, движения и исследования ---
    public static final ArcanaModifier MOVEMENT_SPEED = registerAttr("movement_speed", Attributes.MOVEMENT_SPEED);
    public static final ArcanaModifier BLOCK_BREAK_SPEED = registerAttr("block_break_speed", Attributes.BLOCK_BREAK_SPEED);
    public static final ArcanaModifier MINING_EFFICIENCY = registerAttr("mining_efficiency", Attributes.MINING_EFFICIENCY);
    public static final ArcanaModifier SUBMERGED_MINING_SPEED = registerAttr("submerged_mining_speed", Attributes.SUBMERGED_MINING_SPEED);
    public static final ArcanaModifier LUCK = registerAttr("luck", Attributes.LUCK);
    public static final ArcanaModifier BLOCK_REACH = registerAttr("block_interaction_range", Attributes.BLOCK_INTERACTION_RANGE);
    public static final ArcanaModifier ENTITY_REACH = registerAttr("entity_interaction_range", Attributes.ENTITY_INTERACTION_RANGE);
    public static final ArcanaModifier SAFE_FALL_DISTANCE = registerAttr("safe_fall_distance", Attributes.SAFE_FALL_DISTANCE);
    public static final ArcanaModifier FALL_DAMAGE_MULTIPLIER = registerAttr("fall_damage_multiplier", Attributes.FALL_DAMAGE_MULTIPLIER);
    public static final ArcanaModifier JUMP_STRENGTH = registerAttr("jump_strength", Attributes.JUMP_STRENGTH);
    public static final ArcanaModifier STEP_HEIGHT = registerAttr("step_height", Attributes.STEP_HEIGHT);
    public static final ArcanaModifier OXYGEN_BONUS = registerAttr("oxygen_bonus", Attributes.OXYGEN_BONUS);
    public static final ArcanaModifier WATER_MOVEMENT_EFFICIENCY = registerAttr("water_movement_efficiency", Attributes.WATER_MOVEMENT_EFFICIENCY);
    public static final ArcanaModifier SNEAKING_SPEED = registerAttr("sneaking_speed", Attributes.SNEAKING_SPEED);

    // --- 3. Новые боевые атрибуты Praxis Arcana ---
    public static final ArcanaModifier PHYSICAL_DAMAGE = registerAttr("physical_damage", ModAttributes.PHYSICAL_DAMAGE);
    public static final ArcanaModifier PHYSICAL_RESISTANCE = registerAttr("physical_resistance", ModAttributes.PHYSICAL_RESISTANCE);
    public static final ArcanaModifier MAGIC_DAMAGE = registerAttr("magic_damage", ModAttributes.MAGIC_DAMAGE);
    public static final ArcanaModifier MAGIC_RESISTANCE = registerAttr("magic_resistance", ModAttributes.MAGIC_RESISTANCE);
    public static final ArcanaModifier DIVINE_DAMAGE = registerAttr("divine_damage", ModAttributes.DIVINE_DAMAGE);
    public static final ArcanaModifier DIVINE_RESISTANCE = registerAttr("divine_resistance", ModAttributes.DIVINE_RESISTANCE);
    public static final ArcanaModifier VOID_DAMAGE = registerAttr("void_damage", ModAttributes.VOID_DAMAGE);
    public static final ArcanaModifier VOID_RESISTANCE = registerAttr("void_resistance", ModAttributes.VOID_RESISTANCE);
    public static final ArcanaModifier ARMOR_PENETRATION = registerAttr("armor_penetration", ModAttributes.ARMOR_PENETRATION);
    public static final ArcanaModifier CRIT_CHANCE = registerAttr("crit_chance", ModAttributes.CRIT_CHANCE);
    public static final ArcanaModifier CRIT_DAMAGE = registerAttr("crit_damage", ModAttributes.CRIT_DAMAGE);
    public static final ArcanaModifier LIFESTEAL = registerAttr("lifesteal", ModAttributes.LIFESTEAL);
    public static final ArcanaModifier DODGE_CHANCE = registerAttr("dodge_chance", ModAttributes.DODGE_CHANCE);
    public static final ArcanaModifier COOLDOWN_REDUCTION = registerAttr("cooldown_reduction", ModAttributes.COOLDOWN_REDUCTION);

    // --- 4. Специальные модификаторы прогрессии и ремесла ---
    public static final ArcanaModifier ASPECT_GAIN = registerCustom("aspect_gain");
    public static final ArcanaModifier WARP_RESISTANCE = registerCustom("warp_resistance");
    public static final ArcanaModifier AURA_RADIUS = registerCustom("aura_radius");
    public static final ArcanaModifier AURA_POWER = registerCustom("aura_power");
    public static final ArcanaModifier RESONANCE_BONUS = registerCustom("resonance_bonus");
    public static final ArcanaModifier EXPERIENCE_BONUS = registerCustom("experience_bonus");
    public static final ArcanaModifier DOUBLE_ORE_CHANCE = registerCustom("double_ore_chance");
    public static final ArcanaModifier POTION_DURATION = registerCustom("potion_duration");
    public static final ArcanaModifier POTION_PRESERVE_CHANCE = registerCustom("potion_preserve_chance");

    // --- 5. Ключевые перки-преобразователи (Keystones, активны при значении > 0) ---
    public static final ArcanaModifier ARCANE_SWORDSMAN = registerCustom("arcane_swordsman");
    public static final ArcanaModifier DIVINE_INQUISITOR = registerCustom("divine_inquisitor");
    public static final ArcanaModifier VOID_CHANNELER = registerCustom("void_channeler");
    public static final ArcanaModifier ARCANE_AEGIS = registerCustom("arcane_aegis");
    public static final ArcanaModifier AUTO_SMELT = registerCustom("auto_smelt");

    private ModModifiers() {}

    public static ArcanaModifier registerAttr(String path, Holder<Attribute> attributeHolder) {
        Identifier id = PraxisArcana.id(path);
        return Registry.register(REGISTRY, id, ArcanaModifier.ofAttribute(id, attributeHolder));
    }

    public static ArcanaModifier registerCustom(String path) {
        Identifier id = PraxisArcana.id(path);
        return Registry.register(REGISTRY, id, ArcanaModifier.custom(id));
    }

    public static void initialize() {
        PraxisArcana.LOGGER.info("[ModModifiers] registered {} global modifiers", REGISTRY.size());
    }
}
