package ru.enetoriator.praxis_arcana.aspect;

import net.minecraft.resources.Identifier;
import ru.enetoriator.praxis_arcana.modifier.ArcanaModifier;
import ru.enetoriator.praxis_arcana.modifier.ModModifiers;
import ru.enetoriator.praxis_arcana.modifier.ModifierAmount;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

public final class AspectModifierPool {

    public record AspectStat(ArcanaModifier modifier, ModifierAmount baseAmount) {}

    private static final Map<Aspect, AspectStat> POOL;
    private static final Map<Aspect, Identifier> MODIFIER_IDS;

    static {
        Map<Aspect, AspectStat> map = new LinkedHashMap<>();

        // --- Первоэлементы ---
        put(map, ModAspects.TERRA, ModModifiers.ARMOR, ModifierAmount.flat(0.6));
        put(map, ModAspects.PERDITIO, ModModifiers.ARMOR_PENETRATION, ModifierAmount.flat(0.8));
        put(map, ModAspects.IGNIS, ModModifiers.PHYSICAL_DAMAGE, ModifierAmount.flat(0.5));
        put(map, ModAspects.AQUA, ModModifiers.MAX_HEALTH, ModifierAmount.flat(1.0));
        put(map, ModAspects.AER, ModModifiers.MOVEMENT_SPEED, ModifierAmount.percent(0.025));
        put(map, ModAspects.ORDO, ModModifiers.DIVINE_DAMAGE, ModifierAmount.flat(0.5));

        // --- Материя, природа и разум ---
        put(map, ModAspects.METALLUM, ModModifiers.ARMOR_TOUGHNESS, ModifierAmount.flat(0.5));
        put(map, ModAspects.FABRICO, ModModifiers.BLOCK_BREAK_SPEED, ModifierAmount.percent(0.04));
        put(map, ModAspects.HERBA, ModModifiers.POTION_DURATION, ModifierAmount.percent(0.05));
        put(map, ModAspects.ARBOR, ModModifiers.JUMP_STRENGTH, ModifierAmount.percent(0.04));
        put(map, ModAspects.VICTUS, ModModifiers.LIFESTEAL, ModifierAmount.percent(0.015));
        put(map, ModAspects.BESTIA, ModModifiers.CRIT_CHANCE, ModifierAmount.percent(0.02));
        put(map, ModAspects.COGNITIO, ModModifiers.EXPERIENCE_BONUS, ModifierAmount.percent(0.05));
        put(map, ModAspects.PRAECANTATIO, ModModifiers.MAGIC_DAMAGE, ModifierAmount.flat(0.6));
        put(map, ModAspects.ITER, ModModifiers.COOLDOWN_REDUCTION, ModifierAmount.percent(0.025));
        put(map, ModAspects.EXANIMIS, ModModifiers.VOID_RESISTANCE, ModifierAmount.flat(2.0));
        put(map, ModAspects.MORTUUS, ModModifiers.VOID_DAMAGE, ModifierAmount.flat(0.6));

        // --- Составные аспекты ---
        put(map, ModAspects.METO, ModModifiers.DOUBLE_ORE_CHANCE, ModifierAmount.percent(0.03));
        put(map, ModAspects.MESSIS, ModModifiers.LUCK, ModifierAmount.flat(0.35));
        put(map, ModAspects.VITIUM, ModModifiers.VOID_DAMAGE, ModifierAmount.flat(0.75));
        put(map, ModAspects.VACUOS, ModModifiers.DODGE_CHANCE, ModifierAmount.percent(0.02));
        put(map, ModAspects.INSTRUMENTUM, ModModifiers.MINING_EFFICIENCY, ModifierAmount.flat(0.8));
        put(map, ModAspects.TELUM, ModModifiers.ATTACK_DAMAGE, ModifierAmount.flat(0.5));
        put(map, ModAspects.GELUM, ModModifiers.MAGIC_RESISTANCE, ModifierAmount.flat(2.0));
        put(map, ModAspects.LUX, ModModifiers.DIVINE_RESISTANCE, ModifierAmount.flat(2.0));
        put(map, ModAspects.MOTUS, ModModifiers.ATTACK_SPEED, ModifierAmount.percent(0.03));
        put(map, ModAspects.PERMUTATIO, ModModifiers.POTION_PRESERVE_CHANCE, ModifierAmount.percent(0.03));
        put(map, ModAspects.POTENTIA, ModModifiers.CRIT_DAMAGE, ModifierAmount.percent(0.06));
        put(map, ModAspects.TEMPESTAS, ModModifiers.SUBMERGED_MINING_SPEED, ModifierAmount.percent(0.06));
        put(map, ModAspects.VENENUM, ModModifiers.ARMOR_PENETRATION, ModifierAmount.flat(1.0));
        put(map, ModAspects.VITREUS, ModModifiers.RESONANCE_BONUS, ModifierAmount.percent(0.04));
        put(map, ModAspects.FAMES, ModModifiers.LIFESTEAL, ModifierAmount.percent(0.02));
        put(map, ModAspects.LIMUS, ModModifiers.KNOCKBACK_RESISTANCE, ModifierAmount.percent(0.04));
        put(map, ModAspects.SANO, ModModifiers.MAX_HEALTH, ModifierAmount.flat(1.2));
        put(map, ModAspects.TENEBRAE, ModModifiers.SNEAKING_SPEED, ModifierAmount.percent(0.06));
        put(map, ModAspects.VINCULUM, ModModifiers.PHYSICAL_RESISTANCE, ModifierAmount.flat(2.0));
        put(map, ModAspects.VOLATUS, ModModifiers.SAFE_FALL_DISTANCE, ModifierAmount.flat(1.0));
        put(map, ModAspects.ALIENIS, ModModifiers.WARP_RESISTANCE, ModifierAmount.percent(0.04));
        put(map, ModAspects.AURAM, ModModifiers.AURA_POWER, ModifierAmount.percent(0.04));
        put(map, ModAspects.CORPUS, ModModifiers.MAX_HEALTH, ModifierAmount.flat(1.5));
        put(map, ModAspects.SPIRITUS, ModModifiers.AURA_RADIUS, ModifierAmount.flat(0.5));
        put(map, ModAspects.SENSUS, ModModifiers.ENTITY_REACH, ModifierAmount.flat(0.25));
        put(map, ModAspects.HUMANUS, ModModifiers.ASPECT_GAIN, ModifierAmount.percent(0.03));
        put(map, ModAspects.PERFODIO, ModModifiers.MINING_EFFICIENCY, ModifierAmount.flat(1.0));
        put(map, ModAspects.MACHINA, ModModifiers.BLOCK_REACH, ModifierAmount.flat(0.3));
        put(map, ModAspects.PANNUS, ModModifiers.DODGE_CHANCE, ModifierAmount.percent(0.025));
        put(map, ModAspects.TUTAMEN, ModModifiers.ARMOR, ModifierAmount.flat(0.8));
        put(map, ModAspects.INFERNUS, ModModifiers.BURNING_TIME, ModifierAmount.percent(-0.08));

        // --- Аспекты 7 Смертных Грехов (если встречаются в редких смесях) ---
        put(map, ModAspects.AVARITIA, ModModifiers.DOUBLE_ORE_CHANCE, ModifierAmount.percent(0.045));
        put(map, ModAspects.GULA, ModModifiers.MAX_HEALTH, ModifierAmount.flat(1.8));
        put(map, ModAspects.SUPERBIA, ModModifiers.DIVINE_DAMAGE, ModifierAmount.flat(0.85));
        put(map, ModAspects.ACEDIA, ModModifiers.PHYSICAL_RESISTANCE, ModifierAmount.flat(3.0));
        put(map, ModAspects.LUXURIA, ModModifiers.LIFESTEAL, ModifierAmount.percent(0.025));
        put(map, ModAspects.INVIDIA, ModModifiers.ASPECT_GAIN, ModifierAmount.percent(0.045));
        put(map, ModAspects.IRA, ModModifiers.CRIT_DAMAGE, ModifierAmount.percent(0.09));

        POOL = Collections.unmodifiableMap(map);

        Map<Aspect, Identifier> idMap = new LinkedHashMap<>();
        for (Map.Entry<Aspect, AspectStat> entry : POOL.entrySet()) {
            idMap.put(entry.getKey(), entry.getValue().modifier().id());
        }
        MODIFIER_IDS = Collections.unmodifiableMap(idMap);
    }

    private AspectModifierPool() {}

    private static void put(Map<Aspect, AspectStat> map, Aspect aspect, ArcanaModifier modifier, ModifierAmount amount) {
        map.put(aspect, new AspectStat(modifier, amount));
    }

    public static Optional<AspectStat> get(Aspect aspect) {
        return Optional.ofNullable(POOL.get(aspect));
    }

    public static Map<Aspect, AspectStat> all() {
        return POOL;
    }

    /**
     * Карта соответствия «Аспект -> ID модификатора» для передачи в GemCuttingRule.applyCut(...).
     */
    public static Map<Aspect, Identifier> getModifierIdMap() {
        return MODIFIER_IDS;
    }
}